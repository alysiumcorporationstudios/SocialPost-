import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, getOptionalAuthUser } from "../_shared/supabaseClient.ts";

interface FeedRequest {
  tab?: "for_you" | "following" | "trending";
  page?: number;
  page_size?: number;
  category_slug?: string | null;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const body: FeedRequest = await req.json().catch(() => ({}));
    const tab = body.tab ?? "for_you";
    const page = Math.max(0, Number(body.page ?? 0));
    const pageSize = Math.min(30, Math.max(5, Number(body.page_size ?? 15)));

    const { user, userClient } = await getOptionalAuthUser(req);
    const admin = createAdminClient();

    if (tab === "following" && !user) {
      return errorResponse("Authentication required for Following feed", 401);
    }

    // Load configurable ranking weights
    const { data: configRow } = await admin
      .from("ranking_config")
      .select("*")
      .eq("id", "default")
      .single();

    const weights = {
      relevance: configRow?.relevance_weight ?? 0.30,
      recency: configRow?.recency_weight ?? 0.20,
      engagement: configRow?.engagement_weight ?? 0.20,
      quality: configRow?.quality_weight ?? 0.15,
      diversity: configRow?.diversity_weight ?? 0.15,
      newCreatorBoostDays: configRow?.new_creator_boost_days ?? 30,
      newCreatorBoostMult: configRow?.new_creator_boost_multiplier ?? 1.35,
      maxDislikePenalty: configRow?.max_dislike_penalty ?? 0.25,
      maxPerCreator: configRow?.max_creator_posts_per_page ?? 2,
    };

    // Get user interests & follows if signed in
    let interestCategoryIds = new Set<string>();
    let followingIds = new Set<string>();

    if (user) {
      const [{ data: interests }, { data: follows }] = await Promise.all([
        userClient.from("profile_categories").select("category_id").eq("profile_id", user.id),
        userClient.from("follows").select("following_id").eq("follower_id", user.id),
      ]);
      interestCategoryIds = new Set((interests ?? []).map((r: { category_id: string }) => r.category_id));
      followingIds = new Set((follows ?? []).map((r: { following_id: string }) => r.following_id));
    }

    if (tab === "following" && followingIds.size === 0) {
      return jsonResponse({ posts: [], page, has_more: false, weights_applied: weights });
    }

    // Fetch candidate published, approved posts visible to caller via RLS-scoped userClient
    const candidateLimit = Math.min(120, (page + 1) * pageSize * 3);
    let query = userClient
      .from("posts")
      .select(`
        id, author_id, post_type, title, content, hashtags, visibility, status,
        like_count, dislike_count, comment_count, view_count, share_count, published_at, created_at,
        author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, account_type, is_verified, verification_tier, followers_count, created_at),
        post_categories(category_id, category:categories(id, slug, name)),
        post_social_links(id, platform, url, label, display_order, clicks_count),
        post_media(id, storage_path, thumbnail_path, display_order, width, height)
      `)
      .eq("status", "published")
      .eq("moderation_status", "approved")
      .order("published_at", { ascending: false })
      .limit(candidateLimit);

    if (tab === "following") {
      query = query.in("author_id", Array.from(followingIds));
    }

    const { data: candidates, error } = await query;
    if (error) return errorResponse(error.message, 400);

    const nowMs = Date.now();
    const newCreatorCutoffMs = weights.newCreatorBoostDays * 86400_000;

    // Score candidates using configurable weights & anti-abuse safeguards
    const scored = (candidates ?? []).map((post: any) => {
      const postCategories: string[] = (post.post_categories ?? []).map((c: any) => c.category_id);
      const matchesCategorySlug = !body.category_slug ||
        (post.post_categories ?? []).some((c: any) => c.category?.slug === body.category_slug);
      if (!matchesCategorySlug) return null;

      // 1. Relevance (interest match + followed author)
      const interestMatches = postCategories.filter((id) => interestCategoryIds.has(id)).length;
      const followBonus = followingIds.has(post.author_id) ? 0.5 : 0;
      const relevanceScore = Math.min(1.0, (interestMatches * 0.4) + followBonus + 0.15);

      // 2. Recency decay (half-life ~ 36 hours)
      const publishedMs = new Date(post.published_at ?? post.created_at).getTime();
      const ageHours = Math.max(0, (nowMs - publishedMs) / 3600_000);
      const recencyScore = Math.exp(-ageHours / 36.0);

      // 3. Genuine engagement (likes + weighted comments + views; capped dislike penalty)
      const likes = Number(post.like_count ?? 0);
      const dislikes = Number(post.dislike_count ?? 0);
      const comments = Number(post.comment_count ?? 0);
      const views = Math.max(1, Number(post.view_count ?? 1));
      const positiveSignals = likes + (comments * 2.0) + Math.log10(views);
      const rawEngagement = Math.min(1.0, Math.log1p(positiveSignals) / 5.0);
      // Capped dislike influence so coordinated dislikes cannot bury legitimate posts
      const dislikeRatio = dislikes / Math.max(10, likes + dislikes + 5);
      const dislikePenalty = Math.min(weights.maxDislikePenalty, dislikeRatio * weights.maxDislikePenalty);
      const engagementScore = Math.max(0, rawEngagement - dislikePenalty);

      // 4. Content quality (caption richness, media, hashtags, valid promo structure)
      const hasMedia = (post.post_media?.length ?? 0) > 0 ? 0.35 : 0;
      const hasRichText = (post.content?.length ?? 0) >= 40 ? 0.35 : 0.15;
      const hasTagsOrLinks = ((post.hashtags?.length ?? 0) > 0 || (post.post_social_links?.length ?? 0) > 0) ? 0.30 : 0.10;
      const qualityScore = Math.min(1.0, hasMedia + hasRichText + hasTagsOrLinks);

      // 5. Creator diversity & New Creator Boost
      const authorFollowers = Number(post.author?.followers_count ?? 0);
      const authorAgeMs = nowMs - new Date(post.author?.created_at ?? nowMs).getTime();
      const isNewOrSmallCreator = authorAgeMs <= newCreatorCutoffMs || authorFollowers < 250;
      const diversityBase = authorFollowers > 5000 ? 0.55 : 0.90;

      let totalScore: number;
      if (tab === "trending") {
        totalScore = (engagementScore * 0.55) + (recencyScore * 0.35) + (qualityScore * 0.10);
      } else if (tab === "following") {
        totalScore = (recencyScore * 0.70) + (engagementScore * 0.30);
      } else {
        totalScore =
          (relevanceScore * weights.relevance) +
          (recencyScore * weights.recency) +
          (engagementScore * weights.engagement) +
          (qualityScore * weights.quality) +
          (diversityBase * weights.diversity);
        if (isNewOrSmallCreator) {
          totalScore *= weights.newCreatorBoostMult;
        }
      }

      return { ...post, _rank_score: totalScore };
    }).filter(Boolean) as any[];

    scored.sort((a, b) => b._rank_score - a._rank_score);

    // Creator diversity cap: prevent one creator from dominating a single feed page
    const diversified: any[] = [];
    const creatorCounts = new Map<string, number>();
    const overflow: any[] = [];

    for (const item of scored) {
      const count = creatorCounts.get(item.author_id) ?? 0;
      if (count < weights.maxPerCreator) {
        diversified.push(item);
        creatorCounts.set(item.author_id, count + 1);
      } else {
        overflow.push(item);
      }
    }
    const ordered = [...diversified, ...overflow];
    const start = page * pageSize;
    const paged = ordered.slice(start, start + pageSize);

    // Attach caller's reaction & bookmark state if authenticated
    let userReactions = new Map<string, string>();
    let userBookmarks = new Set<string>();
    if (user && paged.length > 0) {
      const postIds = paged.map((p) => p.id);
      const [{ data: reactions }, { data: bookmarks }] = await Promise.all([
        userClient.from("post_reactions").select("post_id, reaction_type").eq("user_id", user.id).in("post_id", postIds),
        userClient.from("bookmarks").select("post_id").eq("user_id", user.id).in("post_id", postIds),
      ]);
      (reactions ?? []).forEach((r: any) => userReactions.set(r.post_id, r.reaction_type));
      (bookmarks ?? []).forEach((b: any) => userBookmarks.add(b.post_id));
    }

    const hydrated = paged.map((p) => ({
      ...p,
      viewer_reaction: userReactions.get(p.id) ?? null,
      is_bookmarked: userBookmarks.has(p.id),
    }));

    return jsonResponse({
      posts: hydrated,
      page,
      has_more: start + pageSize < ordered.length,
    });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
