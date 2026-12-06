-- ============================================================================
-- SocialPost — Storage Bucket & Additional Security Hardening
-- File: 002_socialpost_storage_and_security.sql
-- Execute AFTER 001_socialpost_initial_schema.sql in Supabase SQL Editor.
-- ============================================================================

-- 1. CREATE PRIVATE STORAGE BUCKET: socialpost-media
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
    'socialpost-media',
    'socialpost-media',
    FALSE,
    15728640, -- 15 MB per object
    ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE SET
    public = FALSE,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- 2. STORAGE ACCESS POLICIES
-- Path conventions enforced:
--   USER_UUID/avatars/<filename>
--   USER_UUID/covers/<filename>
--   USER_UUID/posts/POST_UUID/<filename>

DROP POLICY IF EXISTS "socialpost_media_insert_own" ON storage.objects;
CREATE POLICY "socialpost_media_insert_own"
ON storage.objects FOR INSERT
TO authenticated
WITH CHECK (
    bucket_id = 'socialpost-media'
    AND (storage.foldername(name))[1] = auth.uid()::text
    AND (storage.foldername(name))[2] IN ('avatars', 'covers', 'posts')
);

DROP POLICY IF EXISTS "socialpost_media_update_own" ON storage.objects;
CREATE POLICY "socialpost_media_update_own"
ON storage.objects FOR UPDATE
TO authenticated
USING (
    bucket_id = 'socialpost-media'
    AND (storage.foldername(name))[1] = auth.uid()::text
)
WITH CHECK (
    bucket_id = 'socialpost-media'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

DROP POLICY IF EXISTS "socialpost_media_delete_own" ON storage.objects;
CREATE POLICY "socialpost_media_delete_own"
ON storage.objects FOR DELETE
TO authenticated
USING (
    bucket_id = 'socialpost-media'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

-- Owners can always read their own uploaded objects; other users access via
-- backend-validated signed URLs issued by the generate-media-url Edge Function.
DROP POLICY IF EXISTS "socialpost_media_select_own" ON storage.objects;
CREATE POLICY "socialpost_media_select_own"
ON storage.objects FOR SELECT
TO authenticated
USING (
    bucket_id = 'socialpost-media'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

-- 3. RATE-LIMITING & ANTI-ABUSE HELPER TABLE FOR EDGE FUNCTIONS
CREATE TABLE IF NOT EXISTS public.rate_limit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    action_type TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE INDEX IF NOT EXISTS idx_rate_limit_actor_action_time
    ON public.rate_limit_events (actor_id, action_type, created_at DESC);

ALTER TABLE public.rate_limit_events ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.rate_limit_events FROM PUBLIC, anon, authenticated;
GRANT ALL ON public.rate_limit_events TO service_role;

-- 4. OPTIONAL REALTIME PUBLICATION (Notifications only)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_publication_tables
        WHERE pubname = 'supabase_realtime'
          AND schemaname = 'public'
          AND tablename = 'notifications'
    ) THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.notifications;
    END IF;
END $$;
