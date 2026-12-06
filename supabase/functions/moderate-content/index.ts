import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";
import { checkRateLimit, isValidUuid } from "../_shared/validation.ts";

interface ModerateRequest {
  target_type: "post" | "comment" | "profile" | "social_link";
  target_id: string;
  reason: string;
  details?: string;
  involves_minor?: boolean;
}

const VALID_REASONS = new Set([
  "spam", "harassment", "hate_speech", "nudity", "scam_fraud",
  "impersonation", "minor_safety", "copyright", "other",
]);

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: ModerateRequest = await req.json();
    if (!["post", "comment", "profile", "social_link"].includes(body.target_type)) {
      return errorResponse("Invalid target_type", 400);
    }
    if (!isValidUuid(body.target_id)) return errorResponse("Invalid target_id", 400);
    if (!VALID_REASONS.has(body.reason)) return errorResponse("Invalid report reason", 400);

    const admin = createAdminClient();
    const allowed = await checkRateLimit(admin, auth.user.id, "submit_report", 15, 3600);
    if (!allowed) return errorResponse("Report submission limit reached", 429);

    const involvesMinor = Boolean(body.involves_minor) || body.reason === "minor_safety";
    const priority = involvesMinor ? "urgent" : (body.reason === "harassment" || body.reason === "hate_speech" ? "high" : "normal");

    const { data: report, error } = await admin
      .from("reports")
      .insert({
        reporter_id: auth.user.id,
        target_type: body.target_type,
        target_id: body.target_id,
        reason: body.reason,
        details: (body.details ?? "").slice(0, 1500),
        involves_minor: involvesMinor,
        priority,
        status: involvesMinor ? "in_review" : "open",
      })
      .select()
      .single();

    if (error) return errorResponse(error.message, 400);

    // Escalate minor safety or high report thresholds automatically
    if (involvesMinor) {
      if (body.target_type === "post") {
        await admin.from("posts").update({
          moderation_status: "flagged",
          moderation_reason: "Pending urgent minor-safety review",
        }).eq("id", body.target_id);
      } else if (body.target_type === "comment") {
        await admin.from("comments").update({
          moderation_status: "flagged",
        }).eq("id", body.target_id);
      }
    }

    await admin.from("moderation_logs").insert({
      report_id: report.id,
      target_type: body.target_type,
      target_id: body.target_id,
      action: involvesMinor ? "urgent_minor_safety_escalation" : "report_submitted",
      actor_id: auth.user.id,
      notes: body.reason,
    });

    return jsonResponse({
      report_id: report.id,
      priority: report.priority,
      status: report.status,
    });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
