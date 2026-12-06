import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { corsHeaders, errorResponse, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, getOptionalAuthUser } from "../_shared/supabaseClient.ts";
import { isValidUuid } from "../_shared/validation.ts";

interface GenerateMediaUrlRequest {
  storage_path: string;
  post_id?: string | null;
  profile_id?: string | null;
  expires_in?: number;
}

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return errorResponse("Method not allowed", 405);

  try {
    const { user, userClient } = await getOptionalAuthUser(req);
    const body: GenerateMediaUrlRequest = await req.json();
    const path = (body.storage_path ?? "").trim();

    if (!path || path.includes("..") || path.startsWith("/")) {
      return errorResponse("Invalid storage_path", 400);
    }

    // Validate caller has visibility permission before signing private URL
    const pathOwnerUuid = path.split("/")[0];
    if (!isValidUuid(pathOwnerUuid)) {
      return errorResponse("Malformed media path", 400);
    }

    const isOwner = user?.id === pathOwnerUuid;
    if (!isOwner) {
      if (body.post_id && isValidUuid(body.post_id)) {
        const { data: post } = await userClient
          .from("posts")
          .select("id")
          .eq("id", body.post_id)
          .single();
        if (!post) return errorResponse("Access denied to post media", 403);
      } else {
        const targetProfileId = body.profile_id && isValidUuid(body.profile_id) ? body.profile_id : pathOwnerUuid;
        const { data: profile } = await userClient
          .from("profiles")
          .select("id")
          .eq("id", targetProfileId)
          .single();
        if (!profile) return errorResponse("Access denied to profile media", 403);
      }
    }

    const expiresIn = Math.min(3600, Math.max(60, Number(body.expires_in ?? 1800)));
    const admin = createAdminClient();
    const { data, error } = await admin.storage
      .from("socialpost-media")
      .createSignedUrl(path, expiresIn);

    if (error || !data?.signedUrl) {
      return errorResponse(error?.message ?? "Unable to sign media URL", 400);
    }

    return jsonResponse({ signed_url: data.signedUrl, expires_in: expiresIn });
  } catch (err) {
    return errorResponse((err as Error).message ?? "Internal error", 500);
  }
});
