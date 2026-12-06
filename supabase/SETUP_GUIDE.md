# SocialPost Supabase Backend Setup Guide

Follow these exact steps to provision and verify the SocialPost backend before connecting the Android application.

## Step 1: Open Your Supabase Project
1. Sign in to [Supabase Dashboard](https://supabase.com/dashboard) and select your project (or create a new project in a region close to South Africa, e.g., `eu-west-1` or `af-south-1` if available).
2. Open **SQL Editor** from the left sidebar.

## Step 2: Execute Migration 001 (Core Schema, Triggers, RLS & Grants)
1. Click **New query** in the SQL Editor.
2. Open `supabase/migrations/001_socialpost_initial_schema.sql` and paste the entire contents into the query editor.
3. Click **Run**.
4. Confirm the query completes with zero errors.

## Step 3: Execute Migration 002 (Storage Bucket & Security Hardening)
1. Click **New query** in the SQL Editor.
2. Open `supabase/migrations/002_socialpost_storage_and_security.sql` and paste the entire contents.
3. Click **Run**.
4. Confirm the query completes with zero errors.

## Step 4: Run Verification Queries
1. Click **New query** in the SQL Editor.
2. Paste `supabase/migrations/003_socialpost_verification_queries.sql` and click **Run**.
3. Verify:
   - All 22 public tables appear.
   - `rowsecurity = true` for every table in `public`.
   - `profiles` and `posts` column privileges only allow `authenticated` to update safe user-editable columns (never `is_verified`, `moderation_status`, or counters).
   - 12 categories and 1 `default` `ranking_config` row exist.
   - Bucket `socialpost-media` exists with `public = false`.

## Step 5: Configure Authentication Providers
1. Go to **Authentication -> Providers**:
   - Enable **Email** provider (enable **Confirm email** for email verification).
   - Optionally enable **Google** provider and add your Web Client ID.
2. Go to **Authentication -> URL Configuration**:
   - Add Redirect URL: `socialpost://auth-callback`
   - Set Site URL to your web/deep-link landing URL (e.g., `https://socialpost.app`).

## Step 6: Deploy Edge Functions
Using the Supabase CLI (`supabase functions deploy`):
```bash
supabase login
supabase link --project-ref YOUR_PROJECT_REF
supabase functions deploy get-feed
supabase functions deploy get-discover
supabase functions deploy search-creators
supabase functions deploy publish-post
supabase functions deploy record-post-view
supabase functions deploy record-link-click
supabase functions deploy create-notification
supabase functions deploy moderate-content
supabase functions deploy generate-media-url
supabase functions deploy delete-account
supabase functions deploy get-creator-analytics
```
All Edge Functions automatically receive `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `SUPABASE_SERVICE_ROLE_KEY` in the Supabase Edge runtime. Never copy `SUPABASE_SERVICE_ROLE_KEY` into the Android app.

## Step 7: Configure Android Secrets
In the AI Studio **Secrets panel**, set:
- `SUPABASE_URL` = `https://YOUR_PROJECT_REF.supabase.co`
- `SUPABASE_PUBLISHABLE_KEY` = Your Supabase `anon` / publishable key
- `GOOGLE_WEB_CLIENT_ID` = (Optional) Google OAuth Web Client ID
