import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { getOptionalAuthUser } from "../_shared/supabaseClient.ts";

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST" && req.method !== "GET") return errorResponse("Method not allowed", 405);

  try {
    const { userClient } = await getOptionalAuthUser(req);
    const thirtyDaysAgo = new Date(Date.now() - 30 * 86400_000).toISOString();

    const [
      { data: categories },
      { data: trendingCreators },
      { data: newCreators },
      { data: risingCreators },
      { data: popularPosts },
      { data: promotionalPosts },
    ] = await Promise.all([
      userClient.from("categories").select("*").eq("is_active", true).order("sort_order", { ascending: true }),
      userClient
        .from("profiles")
        .select("id, username, display_name, bio, avatar_path, account_type, country, province, is_verified, followers_count, posts_count, created_at")
        .eq("is_public", true)
        .order("followers_count", { ascending: false })
        .limit(12),
      userClient
        .from("profiles")
        .select("id, username, display_name, bio, avatar_path, account_type, country, province, is_verified, followers_count, posts_count, created_at")
        .eq("is_public", true)
        .gte("created_at", thirtyDaysAgo)
        .order("created_at", { ascending: false })
        .limit(12),
      userClient
        .from("profiles")
        .select("id, username, display_name, bio, avatar_path, account_type, country, province, is_verified, followers_count, posts_count, created_at")
        .eq("is_public", true)
        .gte("posts_count", 1)
        .lt("followers_count", 1000)
        .order("posts_count", { ascending: false })
        .limit(12),
      userClient
        .from("posts")
        .select(`
          id, author_id, post_type, title, content, hashtags, like_count, dislike_count, comment_count, view_count, published_at,
          author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, is_verified),
          post_social_links(id, platform, url, label)
        `)
        .eq("status", "published")
        .eq("moderation_status", "approved")
        .order("like_count", { ascending: false })
        .limit(12),
      userClient
        .from("posts")
        .select(`
          id, author_id, post_type, title, content, hashtags, like_count, dislike_count, comment_count, view_count, published_at,
          author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, is_verified),
          post_social_links(id, platform, url, label)
        `)
        .eq("status", "published")
        .eq("moderation_status", "approved")
        .eq("post_type", "promotional")
        .order("published_at", { ascending: false })
        .limit(12),
    ]);

    return jsonResponse({
      categories: categories ?? [],
      trending_creators: trendingCreators ?? [],
      new_creators: newCreators ?? [],
      rising_creators: risingCreators ?? [],
      popular_posts: popularPosts ?? [],
      promotional_posts: promotionalPosts ?? [],
    });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
