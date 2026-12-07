-- ============================================================================
-- SocialPost - Authors can read back a post they just inserted
-- File: 005_socialpost_author_readback_fix.sql
-- Execute AFTER 001, 002 and 004.
--
-- Symptom: creating a post failed in the app with
--   {"code":"42501","message":"new row violates row-level security policy for table \"posts\""}
-- even though the signed-in user's author_id matched auth.uid() and the
-- posts_insert_own WITH CHECK passed. A plain insert without a read-back
-- returned 201, so the row was accepted and only the response was rejected.
--
-- Cause: the app inserts with a read-back
--   postgrest["posts"].insert(...) { select() }
-- which PostgREST sends as INSERT ... RETURNING. PostgreSQL applies the SELECT
-- policy to the returned row. posts_select_visible used only
-- public.can_view_post(id), and that function is declared STABLE, so it
-- evaluates against the snapshot taken before the INSERT and cannot see the
-- row being created. The author therefore appeared unable to view their own
-- brand-new post and the statement was rejected.
--
-- Fix: let the SELECT policy recognise the author directly from the row
-- (author_id = auth.uid()) before falling back to the visibility function.
-- This is cheaper, needs no snapshot lookup, and does not widen access:
--   * authors see their own posts in any status (draft, pending_review, ...),
--     which the app needs for the draft -> publish flow
--   * everyone else is still gated by can_view_post(), so followers-only and
--     private posts stay hidden, blocks are respected, and only published,
--     approved posts are exposed to guests
-- ============================================================================

DROP POLICY IF EXISTS "posts_select_visible" ON public.posts;

CREATE POLICY "posts_select_visible"
    ON public.posts FOR SELECT
    TO anon, authenticated
    USING (
        author_id = auth.uid()
        OR public.can_view_post(id)
    );
