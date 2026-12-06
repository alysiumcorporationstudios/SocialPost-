import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { getOptionalAuthUser } from "../_shared/supabaseClient.ts";

interface SearchRequest {
  query?: string;
  account_type?: string | null;
  category_slug?: string | null;
  limit?: number;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const body: SearchRequest = await req.json().catch(() => ({}));
    const rawQuery = (body.query ?? "").trim().replace(/^[@#]/, "");
    const limit = Math.min(30, Math.max(5, Number(body.limit ?? 20)));
    const { userClient } = await getOptionalAuthUser(req);

    if (!rawQuery && !body.category_slug && !body.account_type) {
      return jsonResponse({ creators: [], posts: [], hashtags: [] });
    }

    let profileQuery = userClient
      .from("profiles")
      .select("id, username, display_name, bio, avatar_path, account_type, country, province, is_verified, followers_count, posts_count")
      .eq("is_public", true)
      .limit(limit);

    if (rawQuery) {
      const escaped = rawQuery.replace(/[%_]/g, "");
      profileQuery = profileQuery.or(`username.ilike.%${escaped}%,display_name.ilike.%${escaped}%,bio.ilike.%${escaped}%`);
    }
    if (body.account_type) {
      profileQuery = profileQuery.eq("account_type", body.account_type);
    }

    let postsQuery = userClient
      .from("posts")
      .select(`
        id, author_id, post_type, title, content, hashtags, like_count, dislike_count, comment_count, view_count, published_at,
        author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, is_verified),
        post_social_links(id, platform, url, label),
        post_categories(category:categories(id, slug, name))
      `)
      .eq("status", "published")
      .eq("moderation_status", "approved")
      .order("published_at", { ascending: false })
      .limit(limit);

    if (rawQuery) {
      const escaped = rawQuery.replace(/[%_]/g, "");
      postsQuery = postsQuery.or(`content.ilike.%${escaped}%,title.ilike.%${escaped}%`);
    }

    const [{ data: creators }, { data: textMatchedPosts }] = await Promise.all([profileQuery, postsQuery]);

    // Also match hashtags if query provided
    let hashtagPosts: any[] = [];
    if (rawQuery) {
      const { data: tagMatches } = await userClient
        .from("posts")
        .select(`
          id, author_id, post_type, title, content, hashtags, like_count, dislike_count, comment_count, view_count, published_at,
          author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, is_verified),
          post_social_links(id, platform, url, label)
        `)
        .eq("status", "published")
        .eq("moderation_status", "approved")
        .contains("hashtags", [rawQuery.toLowerCase()])
        .limit(limit);
      hashtagPosts = tagMatches ?? [];
    }

    const seenPostIds = new Set<string>();
    const combinedPosts = [...(textMatchedPosts ?? []), ...hashtagPosts].filter((p) => {
      if (seenPostIds.has(p.id)) return false;
      seenPostIds.add(p.id);
      if (body.category_slug) {
        return (p.post_categories ?? []).some((c: any) => c.category?.slug === body.category_slug);
      }
      return true;
    });

    return jsonResponse({
      creators: creators ?? [],
      posts: combinedPosts,
    });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
