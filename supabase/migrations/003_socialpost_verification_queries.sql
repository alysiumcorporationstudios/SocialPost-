-- ============================================================================
-- SocialPost — Post-Migration Verification Queries
-- File: 003_socialpost_verification_queries.sql
-- Run these read-only checks in Supabase SQL Editor after 001 & 002.
-- ============================================================================

-- 1. Verify all expected public tables exist
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
ORDER BY table_name;

-- 2. Verify Row Level Security (RLS) is enabled on EVERY public table
SELECT schemaname, tablename, rowsecurity
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- 3. Verify all RLS policies are present
SELECT tablename, policyname, cmd, roles
FROM pg_policies
WHERE schemaname = 'public'
ORDER BY tablename, policyname;

-- 4. Verify column-level UPDATE restrictions on profiles and posts
SELECT table_name, column_name, privilege_type, grantee
FROM information_schema.column_privileges
WHERE table_schema = 'public'
  AND table_name IN ('profiles', 'posts', 'social_links', 'comments', 'notifications')
  AND grantee IN ('anon', 'authenticated')
ORDER BY table_name, grantee, privilege_type, column_name;

-- 5. Verify seeded categories (should return 12 rows)
SELECT slug, name, sort_order FROM public.categories ORDER BY sort_order;

-- 6. Verify configurable ranking_config row
SELECT * FROM public.ranking_config WHERE id = 'default';

-- 7. Verify private storage bucket 'socialpost-media'
SELECT id, name, public, file_size_limit, allowed_mime_types
FROM storage.buckets
WHERE id = 'socialpost-media';

-- 8. Verify storage policies on storage.objects
SELECT policyname, cmd, roles
FROM pg_policies
WHERE schemaname = 'storage' AND tablename = 'objects'
ORDER BY policyname;
