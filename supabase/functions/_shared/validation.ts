import { SupabaseClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export function isValidUuid(value: unknown): value is string {
  return typeof value === "string" && UUID_REGEX.test(value);
}

export function isSafeExternalUrl(rawUrl: unknown): rawUrl is string {
  if (typeof rawUrl !== "string" || rawUrl.length === 0 || rawUrl.length > 2048) {
    return false;
  }
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
      return false;
    }
    const host = parsed.hostname.toLowerCase();
    // Block loopback, link-local, and private network ranges
    if (
      host === "localhost" ||
      host === "127.0.0.1" ||
      host === "::1" ||
      host.startsWith("10.") ||
      host.startsWith("192.168.") ||
      host.startsWith("169.254.") ||
      /^172\.(1[6-9]|2\d|3[01])\./.test(host)
    ) {
      return false;
    }
    return host.includes(".");
  } catch {
    return false;
  }
}

export async function checkRateLimit(
  adminClient: SupabaseClient,
  actorId: string,
  actionType: string,
  maxEvents: number,
  windowSeconds: number,
): Promise<boolean> {
  const sinceIso = new Date(Date.now() - windowSeconds * 1000).toISOString();
  const { count } = await adminClient
    .from("rate_limit_events")
    .select("*", { count: "exact", head: true })
    .eq("actor_id", actorId)
    .eq("action_type", actionType)
    .gte("created_at", sinceIso);

  if ((count ?? 0) >= maxEvents) {
    return false;
  }

  await adminClient.from("rate_limit_events").insert({
    actor_id: actorId,
    action_type: actionType,
  });

  return true;
}
