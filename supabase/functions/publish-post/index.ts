import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";
import { checkRateLimit, isSafeExternalUrl, isValidUuid } from "../_shared/validation.ts";

interface PublishPostRequest {
  post_id: string;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: PublishPostRequest = await req.json();
    if (!isValidUuid(body.post_id)) {
      return errorResponse("Invalid post_id", 400);
    }

    const admin = createAdminClient();
    const allowed = await checkRateLimit(admin, auth.user.id, "publish_post", 15, 3600);
    if (!allowed) {
      return errorResponse("Rate limit reached. Please wait before publishing more posts.", 429);
    }

    // Verify ownership & account status
    const { data: profile } = await admin
      .from("profiles")
      .select("id, moderation_status")
      .eq("id", auth.user.id)
      .single();

    if (!profile || profile.moderation_status === "suspended" || profile.moderation_status === "deleted") {
      return errorResponse("Account is not eligible to publish posts", 403);
    }

    const { data: post, error: postError } = await admin
      .from("posts")
      .select("*, post_social_links(*), post_media(*)")
      .eq("id", body.post_id)
      .eq("author_id", auth.user.id)
      .single();

    if (postError || !post) {
      return errorResponse("Post not found or access denied", 404);
    }

    const trimmedContent = (post.content ?? "").trim();
    const hasMedia = (post.post_media?.length ?? 0) > 0;
    const hasLinks = (post.post_social_links?.length ?? 0) > 0;

    if (trimmedContent.length === 0 && !hasMedia) {
      return errorResponse("Post must include text content or at least one image", 400);
    }

    if (post.post_type === "promotional" && !hasLinks) {
      return errorResponse("Promotional posts must include at least one valid external social link", 400);
    }

    // Validate all attached URLs
    for (const link of post.post_social_links ?? []) {
      if (!isSafeExternalUrl(link.url)) {
        return errorResponse("Post contains an unsafe or invalid external URL", 400);
      }
    }

    // Normalize hashtags
    const normalizedTags = Array.from(
      new Set(
        (post.hashtags ?? [])
          .map((t: string) => t.trim().replace(/^#/, "").toLowerCase())
          .filter((t: string) => /^[a-z0-9_]{2,30}$/.test(t)),
      ),
    ).slice(0, 12);

    const { data: published, error: updateError } = await admin
      .from("posts")
      .update({
        status: "published",
        hashtags: normalizedTags,
        published_at: post.published_at ?? new Date().toISOString(),
      })
      .eq("id", post.id)
      .eq("author_id", auth.user.id)
      .select()
      .single();

    if (updateError) return errorResponse(updateError.message, 400);

    return jsonResponse({ post: published });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
