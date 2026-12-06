import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, requireAuthUser } from "../_shared/supabaseClient.ts";

interface DeleteAccountRequest {
  confirm_username?: string;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const auth = await requireAuthUser(req);
    if (!auth) return errorResponse("Unauthorized", 401);

    const body: DeleteAccountRequest = await req.json().catch(() => ({}));
    const admin = createAdminClient();

    const { data: profile } = await admin
      .from("profiles")
      .select("id, username")
      .eq("id", auth.user.id)
      .single();

    if (body.confirm_username && profile && body.confirm_username !== profile.username) {
      return errorResponse("Username confirmation did not match", 400);
    }

    // Remove user-owned media objects from socialpost-media bucket
    const folderPrefixes = [`${auth.user.id}/avatars`, `${auth.user.id}/covers`, `${auth.user.id}/posts`];
    for (const prefix of folderPrefixes) {
      const { data: files } = await admin.storage.from("socialpost-media").list(prefix, { limit: 100 });
      if (files && files.length > 0) {
        const paths = files.map((f: { name: string }) => `${prefix}/${f.name}`);
        await admin.storage.from("socialpost-media").remove(paths);
      }
    }

    // Delete auth user (cascades to profiles and all dependent rows)
    const { error: deleteErr } = await admin.auth.admin.deleteUser(auth.user.id);
    if (deleteErr) return errorResponse(deleteErr.message, 500);

    return jsonResponse({ deleted: true, user_id: auth.user.id });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
