import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";

interface AnalyticsRequest {
  range_days?: 7 | 30 | 90;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: AnalyticsRequest = await req.json().catch(() => ({}));
    const rangeDays = [7, 30, 90].includes(Number(body.range_days)) ? Number(body.range_days) : 30;
    const sinceIso = new Date(Date.now() - rangeDays * 86400_000).toISOString();

    const admin = createAdminClient();

    // Only expose data owned by the authenticated user
    const [
      { data: profile },
      { data: posts },
      { data: linkClicks },
      { data: profileVisits },
      { data: followersInRange },
    ] = await Promise.all([
      admin.from("profiles").select("id, followers_count, following_count, posts_count").eq("id", auth.user.id).single(),
      admin
        .from("posts")
        .select("id, title, content, post_type, like_count, dislike_count, comment_count, view_count, share_count, published_at, created_at")
        .eq("author_id", auth.user.id)
        .eq("status", "published")
        .order("view_count", { ascending: false }),
      admin
        .from("link_clicks")
        .select("id, platform, source, created_at")
        .eq("creator_id", auth.user.id)
        .gte("created_at", sinceIso),
      admin
        .from("profile_visits")
        .select("id, visitor_id, created_at")
        .eq("profile_id", auth.user.id)
        .gte("created_at", sinceIso),
      admin
        .from("follows")
        .select("follower_id, created_at")
        .eq("following_id", auth.user.id)
        .gte("created_at", sinceIso),
    ]);

    const postIds = (posts ?? []).map((p: any) => p.id);
    let postViews: any[] = [];
    if (postIds.length > 0) {
      const { data: views } = await admin
        .from("post_views")
        .select("id, post_id, viewer_id, created_at")
        .in("post_id", postIds)
        .gte("created_at", sinceIso);
      postViews = views ?? [];
    }

    const totalImpressions = (posts ?? []).reduce((sum: number, p: any) => sum + Number(p.view_count ?? 0), 0);
    const totalLikes = (posts ?? []).reduce((sum: number, p: any) => sum + Number(p.like_count ?? 0), 0);
    const totalDislikes = (posts ?? []).reduce((sum: number, p: any) => sum + Number(p.dislike_count ?? 0), 0);
    const totalComments = (posts ?? []).reduce((sum: number, p: any) => sum + Number(p.comment_count ?? 0), 0);
    const uniqueViewers = new Set(postViews.map((v: any) => v.viewer_id).filter(Boolean)).size;

    // Group daily series for charts
    const dailyMap = new Map<string, { date: string; views: number; link_clicks: number; new_followers: number }>();
    for (let i = rangeDays - 1; i >= 0; i--) {
      const d = new Date(Date.now() - i * 86400_000).toISOString().slice(0, 10);
      dailyMap.set(d, { date: d, views: 0, link_clicks: 0, new_followers: 0 });
    }
    postViews.forEach((v: any) => {
      const d = (v.created_at ?? "").slice(0, 10);
      const bucket = dailyMap.get(d);
      if (bucket) bucket.views += 1;
    });
    (linkClicks ?? []).forEach((c: any) => {
      const d = (c.created_at ?? "").slice(0, 10);
      const bucket = dailyMap.get(d);
      if (bucket) bucket.link_clicks += 1;
    });
    (followersInRange ?? []).forEach((f: any) => {
      const d = (f.created_at ?? "").slice(0, 10);
      const bucket = dailyMap.get(d);
      if (bucket) bucket.new_followers += 1;
    });

    // Breakdown clicks by platform
    const clicksByPlatform: Record<string, number> = {};
    (linkClicks ?? []).forEach((c: any) => {
      clicksByPlatform[c.platform] = (clicksByPlatform[c.platform] ?? 0) + 1;
    });

    return jsonResponse({
      range_days: rangeDays,
      summary: {
        post_impressions: totalImpressions,
        unique_viewers: uniqueViewers,
        likes: totalLikes,
        dislikes: totalDislikes,
        comments: totalComments,
        profile_visits: (profileVisits ?? []).length,
        socialpost_link_clicks: (linkClicks ?? []).length,
        socialpost_followers_total: profile?.followers_count ?? 0,
        socialpost_followers_gained_in_range: (followersInRange ?? []).length,
        external_followers_note:
          "SocialPost tracks outbound social-link clicks on this platform. External platform follower gains are not claimed unless an authorized third-party platform integration is connected.",
      },
      clicks_by_platform: clicksByPlatform,
      daily_series: Array.from(dailyMap.values()),
      top_posts: (posts ?? []).slice(0, 5),
    });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
