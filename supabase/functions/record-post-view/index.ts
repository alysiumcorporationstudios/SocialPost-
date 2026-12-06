import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";
import { isValidUuid } from "../_shared/validation.ts";

interface RecordViewRequest {
  post_id: string;
  source?: "feed" | "discover" | "search" | "profile" | "direct";
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: RecordViewRequest = await req.json();
    if (!isValidUuid(body.post_id)) return errorResponse("Invalid post_id", 400);

    const source = ["feed", "discover", "search", "profile", "direct"].includes(body.source ?? "")
      ? body.source!
      : "feed";

    // Check caller can actually view this post via RLS-enforced client
    const { data: post } = await auth.userClient
      .from("posts")
      .select("id, author_id, view_count")
      .eq("id", body.post_id)
      .single();

    if (!post) return errorResponse("Post not accessible", 404);

    // Prevent self-view inflation
    if (post.author_id === auth.user.id) {
      return jsonResponse({ recorded: false, reason: "self_view_ignored" });
    }

    const admin = createAdminClient();
    const today = new Date().toISOString().slice(0, 10);

    // Deduplicate once per viewer per day
    const { error: insertError } = await admin.from("post_views").insert({
      post_id: post.id,
      viewer_id: auth.user.id,
      source,
      view_date: today,
    });

    if (insertError) {
      // Unique constraint violation means already counted today
      if (insertError.code === "23505") {
        return jsonResponse({ recorded: false, reason: "already_recorded_today" });
      }
      return errorResponse(insertError.message, 400);
    }

    await admin
      .from("posts")
      .update({ view_count: (post.view_count ?? 0) + 1 })
      .eq("id", post.id);

    return jsonResponse({ recorded: true });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
