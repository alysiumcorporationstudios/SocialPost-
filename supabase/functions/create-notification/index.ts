import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";
import { checkRateLimit, isValidUuid } from "../_shared/validation.ts";

interface CreateNotificationRequest {
  recipient_id: string;
  type: "like" | "comment" | "reply" | "follow" | "mention";
  title: string;
  body?: string;
  entity_type?: "post" | "comment" | "profile";
  entity_id?: string | null;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: CreateNotificationRequest = await req.json();
    if (!isValidUuid(body.recipient_id)) return errorResponse("Invalid recipient_id", 400);
    if (body.recipient_id === auth.user.id) {
      return jsonResponse({ created: false, reason: "self_notification_skipped" });
    }

    if (!["like", "comment", "reply", "follow", "mention"].includes(body.type)) {
      return errorResponse("Invalid notification type", 400);
    }

    const admin = createAdminClient();
    const allowed = await checkRateLimit(admin, auth.user.id, "create_notification", 40, 300);
    if (!allowed) return errorResponse("Notification rate limit exceeded", 429);

    // Respect blocks in either direction
    const { data: blockRow } = await admin
      .from("blocks")
      .select("blocker_id")
      .or(`and(blocker_id.eq.${auth.user.id},blocked_id.eq.${body.recipient_id}),and(blocker_id.eq.${body.recipient_id},blocked_id.eq.${auth.user.id})`)
      .maybeSingle();

    if (blockRow) {
      return jsonResponse({ created: false, reason: "blocked" });
    }

    const { data: notification, error } = await admin
      .from("notifications")
      .insert({
        recipient_id: body.recipient_id,
        actor_id: auth.user.id,
        type: body.type,
        title: (body.title ?? "New activity").slice(0, 140),
        body: (body.body ?? "").slice(0, 300),
        entity_type: body.entity_type ?? "post",
        entity_id: body.entity_id && isValidUuid(body.entity_id) ? body.entity_id : null,
      })
      .select()
      .single();

    if (error) return errorResponse(error.message, 400);

    return jsonResponse({ created: true, notification });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
