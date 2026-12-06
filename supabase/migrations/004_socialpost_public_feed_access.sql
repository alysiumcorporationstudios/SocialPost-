-- ============================================================================
-- SocialPost - Public (anon) Feed Access Fix
-- File: 004_socialpost_public_feed_access.sql
-- Execute AFTER 001 and 002.
--
-- Why: get-feed and get-discover query with the CALLER's RLS-scoped client, so
-- anonymous visitors need anon access to every table embedded in the feed
-- payload. Migration 001 granted that for posts, profiles, categories,
-- post_categories and post_social_links, but post_media was left
-- authenticated-only, so a guest request failed with
--   permission denied for table post_media (42501)
-- and the public feed returned HTTP 400.
--
-- Fix: widen the existing visibility policy to anon and grant the matching
-- table privilege. can_view_post() is SECURITY DEFINER and already handles a
-- NULL auth.uid() correctly (it falls through to the public-visibility branch
-- and is_not_blocked() returns TRUE for a NULL actor), so guest reads stay
-- limited to published, approved posts from public profiles.
-- ============================================================================

ALTER POLICY "post_media_select_visible" ON public.post_media TO anon, authenticated;

GRANT SELECT ON public.post_media TO anon;
