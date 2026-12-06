import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";
import { checkRateLimit, isValidUuid } from "../_shared/validation.ts";

interface RecordLinkClickRequest {
  creator_id: string;
  social_link_id?: string | null;
  post_social_link_id?: string | null;
  post_id?: string | null;
  platform: string;
  source?: "profile" | "post" | "discover";
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: RecordLinkClickRequest = await req.json();
    if (!isValidUuid(body.creator_id)) return errorResponse("Invalid creator_id", 400);
    if (body.post_id && !isValidUuid(body.post_id)) return errorResponse("Invalid post_id", 400);
    if (body.social_link_id && !isValidUuid(body.social_link_id)) return errorResponse("Invalid social_link_id", 400);
    if (body.post_social_link_id && !isValidUuid(body.post_social_link_id)) return errorResponse("Invalid post_social_link_id", 400);

    // Ignore self-clicks from inflating analytics
    if (body.creator_id === auth.user.id) {
      return jsonResponse({ recorded: false, reason: "self_click_ignored" });
    }

    const admin = createAdminClient();
    const allowed = await checkRateLimit(admin, auth.user.id, "link_click", 60, 300);
    if (!allowed) return errorResponse("Too many link click events", 429);

    const source = ["profile", "post", "discover"].includes(body.source ?? "") ? body.source! : "post";

    const { error: insertErr } = await admin.from("link_clicks").insert({
      social_link_id: body.social_link_id ?? null,
      post_social_link_id: body.post_social_link_id ?? null,
      post_id: body.post_id ?? null,
      creator_id: body.creator_id,
      clicker_id: auth.user.id,
      platform: (body.platform ?? "website").slice(0, 32),
      source,
    });

    if (insertErr) return errorResponse(insertErr.message, 400);

    if (body.social_link_id) {
      const { data: sl } = await admin.from("social_links").select("clicks_count").eq("id", body.social_link_id).single();
      if (sl) {
        await admin.from("social_links").update({ clicks_count: (sl.clicks_count ?? 0) + 1 }).eq("id", body.social_link_id);
      }
    }

    if (body.post_social_link_id) {
      const { data: psl } = await admin.from("post_social_links").select("clicks_count").eq("id", body.post_social_link_id).single();
      if (psl) {
        await admin.from("post_social_links").update({ clicks_count: (psl.clicks_count ?? 0) + 1 }).eq("id", body.post_social_link_id);
      }
    }

    return jsonResponse({ recorded: true });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
