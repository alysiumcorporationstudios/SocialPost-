-- ============================================================================
-- SocialPost — Initial PostgreSQL & Supabase Schema Migration
-- File: 001_socialpost_initial_schema.sql
-- Studio: Alysium Corp Studios
-- Execution: Copy and execute completely in Supabase SQL Editor.
-- ============================================================================

-- 1. EXTENSIONS
CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;
CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA extensions;

-- 2. UTILITY & VALIDATION FUNCTIONS
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = timezone('utc', now());
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.is_valid_http_url(input_url TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
IMMUTABLE
AS $$
BEGIN
    IF input_url IS NULL OR length(trim(input_url)) = 0 OR length(input_url) > 2048 THEN
        RETURN FALSE;
    END IF;
    -- Reject unsafe schemes (javascript:, data:, file:, intent:, etc.) and allow only http/https
    RETURN input_url ~* '^https?://[A-Za-z0-9.-]+\.[A-Za-z]{2,}(/.*)?(\?.*)?(#.*)?$';
END;
$$;

-- 3. CORE TABLES

-- 3.1 Profiles (1:1 with auth.users)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    username TEXT NOT NULL UNIQUE,
    display_name TEXT NOT NULL DEFAULT '',
    bio TEXT NOT NULL DEFAULT '',
    avatar_path TEXT,
    cover_path TEXT,
    account_type TEXT NOT NULL DEFAULT 'personal'
        CHECK (account_type IN ('personal', 'creator', 'influencer', 'business')),
    country TEXT NOT NULL DEFAULT 'South Africa',
    province TEXT NOT NULL DEFAULT '',
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verification_tier TEXT NOT NULL DEFAULT 'none'
        CHECK (verification_tier IN ('none', 'creator', 'business', 'official')),
    onboarding_completed BOOLEAN NOT NULL DEFAULT FALSE,
    popia_consent_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    popia_consent_at TIMESTAMPTZ,
    is_minor_safe_mode BOOLEAN NOT NULL DEFAULT FALSE,
    followers_count INTEGER NOT NULL DEFAULT 0 CHECK (followers_count >= 0),
    following_count INTEGER NOT NULL DEFAULT 0 CHECK (following_count >= 0),
    posts_count INTEGER NOT NULL DEFAULT 0 CHECK (posts_count >= 0),
    moderation_status TEXT NOT NULL DEFAULT 'active'
        CHECK (moderation_status IN ('active', 'warned', 'suspended', 'deleted')),
    admin_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT profiles_username_format_chk CHECK (username ~ '^[a-z0-9_]{3,30}$'),
    CONSTRAINT profiles_display_name_len_chk CHECK (char_length(display_name) <= 60),
    CONSTRAINT profiles_bio_len_chk CHECK (char_length(bio) <= 500)
);

CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_profiles_username_trgm ON public.profiles USING gin (username extensions.gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_profiles_display_name_trgm ON public.profiles USING gin (display_name extensions.gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_profiles_account_type ON public.profiles (account_type);
CREATE INDEX IF NOT EXISTS idx_profiles_country_province ON public.profiles (country, province);
CREATE INDEX IF NOT EXISTS idx_profiles_created_at_desc ON public.profiles (created_at DESC);

-- 3.2 Categories
CREATE TABLE IF NOT EXISTS public.categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL UNIQUE,
    description TEXT NOT NULL DEFAULT '',
    icon_name TEXT NOT NULL DEFAULT 'tag',
    sort_order INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 3.3 Profile Interests / Categories
CREATE TABLE IF NOT EXISTS public.profile_categories (
    profile_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES public.categories(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    PRIMARY KEY (profile_id, category_id)
);

CREATE INDEX IF NOT EXISTS idx_profile_categories_category_id ON public.profile_categories (category_id);

-- 3.4 External Social Media Links
CREATE TABLE IF NOT EXISTS public.social_links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    profile_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    platform TEXT NOT NULL
        CHECK (platform IN ('tiktok', 'instagram', 'youtube', 'facebook', 'x', 'twitch', 'linkedin', 'website', 'other')),
    url TEXT NOT NULL,
    custom_label TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    clicks_count INTEGER NOT NULL DEFAULT 0 CHECK (clicks_count >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT social_links_url_valid_chk CHECK (public.is_valid_http_url(url)),
    CONSTRAINT social_links_label_len_chk CHECK (custom_label IS NULL OR char_length(custom_label) <= 60)
);

CREATE TRIGGER trg_social_links_updated_at
    BEFORE UPDATE ON public.social_links
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_social_links_profile_order ON public.social_links (profile_id, display_order);

-- 3.5 Posts (Promotional & Normal Social Posts)
CREATE TABLE IF NOT EXISTS public.posts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    author_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    post_type TEXT NOT NULL DEFAULT 'social'
        CHECK (post_type IN ('promotional', 'social')),
    title TEXT,
    content TEXT NOT NULL DEFAULT '',
    hashtags TEXT[] NOT NULL DEFAULT '{}',
    visibility TEXT NOT NULL DEFAULT 'public'
        CHECK (visibility IN ('public', 'followers', 'private')),
    status TEXT NOT NULL DEFAULT 'draft'
        CHECK (status IN ('draft', 'pending_review', 'published', 'archived')),
    moderation_status TEXT NOT NULL DEFAULT 'approved'
        CHECK (moderation_status IN ('approved', 'flagged', 'removed')),
    moderation_reason TEXT,
    like_count INTEGER NOT NULL DEFAULT 0 CHECK (like_count >= 0),
    dislike_count INTEGER NOT NULL DEFAULT 0 CHECK (dislike_count >= 0),
    comment_count INTEGER NOT NULL DEFAULT 0 CHECK (comment_count >= 0),
    view_count INTEGER NOT NULL DEFAULT 0 CHECK (view_count >= 0),
    share_count INTEGER NOT NULL DEFAULT 0 CHECK (share_count >= 0),
    engagement_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT posts_title_len_chk CHECK (title IS NULL OR char_length(title) <= 140),
    CONSTRAINT posts_content_len_chk CHECK (char_length(content) <= 3000)
);

CREATE TRIGGER trg_posts_updated_at
    BEFORE UPDATE ON public.posts
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_posts_author_created ON public.posts (author_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_feed_published ON public.posts (status, moderation_status, visibility, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_type_published ON public.posts (post_type, status, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_posts_hashtags_gin ON public.posts USING gin (hashtags);
CREATE INDEX IF NOT EXISTS idx_posts_content_trgm ON public.posts USING gin (content extensions.gin_trgm_ops);

-- 3.6 Post Social Links (Multiple external social links per post)
CREATE TABLE IF NOT EXISTS public.post_social_links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    social_link_id UUID REFERENCES public.social_links(id) ON DELETE SET NULL,
    platform TEXT NOT NULL
        CHECK (platform IN ('tiktok', 'instagram', 'youtube', 'facebook', 'x', 'twitch', 'linkedin', 'website', 'other')),
    url TEXT NOT NULL,
    label TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    clicks_count INTEGER NOT NULL DEFAULT 0 CHECK (clicks_count >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT post_social_links_url_valid_chk CHECK (public.is_valid_http_url(url))
);

CREATE INDEX IF NOT EXISTS idx_post_social_links_post_id ON public.post_social_links (post_id, display_order);

-- 3.7 Post Media
CREATE TABLE IF NOT EXISTS public.post_media (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    uploader_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    storage_path TEXT NOT NULL,
    thumbnail_path TEXT,
    media_type TEXT NOT NULL DEFAULT 'image' CHECK (media_type IN ('image')),
    mime_type TEXT NOT NULL DEFAULT 'image/jpeg',
    width INTEGER,
    height INTEGER,
    size_bytes BIGINT CHECK (size_bytes IS NULL OR (size_bytes > 0 AND size_bytes <= 15728640)),
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE INDEX IF NOT EXISTS idx_post_media_post_order ON public.post_media (post_id, display_order);

-- 3.8 Post Categories
CREATE TABLE IF NOT EXISTS public.post_categories (
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES public.categories(id) ON DELETE CASCADE,
    PRIMARY KEY (post_id, category_id)
);

CREATE INDEX IF NOT EXISTS idx_post_categories_category_id ON public.post_categories (category_id);

-- 3.9 Post Reactions (One reaction per user per post; can switch like <-> dislike)
CREATE TABLE IF NOT EXISTS public.post_reactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    reaction_type TEXT NOT NULL CHECK (reaction_type IN ('like', 'dislike')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT post_reactions_unique_user_post UNIQUE (post_id, user_id)
);

CREATE TRIGGER trg_post_reactions_updated_at
    BEFORE UPDATE ON public.post_reactions
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_post_reactions_post_id ON public.post_reactions (post_id);
CREATE INDEX IF NOT EXISTS idx_post_reactions_user_id ON public.post_reactions (user_id);

-- 3.10 Comments (Supports nested replies via parent_comment_id)
CREATE TABLE IF NOT EXISTS public.comments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    parent_comment_id UUID REFERENCES public.comments(id) ON DELETE CASCADE,
    content TEXT NOT NULL,
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    moderation_status TEXT NOT NULL DEFAULT 'approved'
        CHECK (moderation_status IN ('approved', 'flagged', 'removed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT comments_content_nonempty_chk CHECK (char_length(trim(content)) >= 1 AND char_length(content) <= 1500)
);

CREATE TRIGGER trg_comments_updated_at
    BEFORE UPDATE ON public.comments
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_comments_post_created ON public.comments (post_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_comments_parent ON public.comments (parent_comment_id);

-- 3.11 Follows (No self-follows, no duplicates)
CREATE TABLE IF NOT EXISTS public.follows (
    follower_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    following_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    PRIMARY KEY (follower_id, following_id),
    CONSTRAINT follows_no_self_follow_chk CHECK (follower_id <> following_id)
);

CREATE INDEX IF NOT EXISTS idx_follows_following_id ON public.follows (following_id, created_at DESC);

-- 3.12 Bookmarks
CREATE TABLE IF NOT EXISTS public.bookmarks (
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    PRIMARY KEY (user_id, post_id)
);

CREATE INDEX IF NOT EXISTS idx_bookmarks_user_created ON public.bookmarks (user_id, created_at DESC);

-- 3.13 Notifications
CREATE TABLE IF NOT EXISTS public.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    actor_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    type TEXT NOT NULL CHECK (type IN ('like', 'comment', 'reply', 'follow', 'mention', 'moderation', 'system')),
    title TEXT NOT NULL,
    body TEXT NOT NULL DEFAULT '',
    entity_type TEXT CHECK (entity_type IN ('post', 'comment', 'profile', 'report', 'system')),
    entity_id UUID,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_unread ON public.notifications (recipient_id, is_read, created_at DESC);

-- 3.14 Blocks
CREATE TABLE IF NOT EXISTS public.blocks (
    blocker_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    PRIMARY KEY (blocker_id, blocked_id),
    CONSTRAINT blocks_no_self_block_chk CHECK (blocker_id <> blocked_id)
);

CREATE INDEX IF NOT EXISTS idx_blocks_blocked_id ON public.blocks (blocked_id);

-- 3.15 Reports (Privacy-protected; includes minor-safety escalation)
CREATE TABLE IF NOT EXISTS public.reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    target_type TEXT NOT NULL CHECK (target_type IN ('post', 'comment', 'profile', 'social_link')),
    target_id UUID NOT NULL,
    reason TEXT NOT NULL CHECK (reason IN (
        'spam', 'harassment', 'hate_speech', 'nudity', 'scam_fraud',
        'impersonation', 'minor_safety', 'copyright', 'other'
    )),
    details TEXT NOT NULL DEFAULT '',
    involves_minor BOOLEAN NOT NULL DEFAULT FALSE,
    priority TEXT NOT NULL DEFAULT 'normal' CHECK (priority IN ('normal', 'high', 'urgent')),
    status TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'in_review', 'resolved', 'dismissed')),
    resolution_notes TEXT,
    reviewed_by UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT reports_details_len_chk CHECK (char_length(details) <= 1500)
);

CREATE TRIGGER trg_reports_updated_at
    BEFORE UPDATE ON public.reports
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

CREATE INDEX IF NOT EXISTS idx_reports_status_priority ON public.reports (status, priority, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_reporter_id ON public.reports (reporter_id, created_at DESC);

-- 3.16 Post Views (Analytics — written via trusted Edge Function)
CREATE TABLE IF NOT EXISTS public.post_views (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id UUID NOT NULL REFERENCES public.posts(id) ON DELETE CASCADE,
    viewer_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    viewer_fingerprint_hash TEXT,
    source TEXT NOT NULL DEFAULT 'feed' CHECK (source IN ('feed', 'discover', 'search', 'profile', 'direct')),
    view_date DATE NOT NULL DEFAULT (timezone('utc', now()))::date,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_post_views_daily_user
    ON public.post_views (post_id, viewer_id, view_date)
    WHERE viewer_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_post_views_post_created ON public.post_views (post_id, created_at DESC);

-- 3.17 Link Clicks (Analytics — clearly separated from external follower counts)
CREATE TABLE IF NOT EXISTS public.link_clicks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    social_link_id UUID REFERENCES public.social_links(id) ON DELETE SET NULL,
    post_social_link_id UUID REFERENCES public.post_social_links(id) ON DELETE SET NULL,
    post_id UUID REFERENCES public.posts(id) ON DELETE SET NULL,
    creator_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    clicker_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    platform TEXT NOT NULL,
    source TEXT NOT NULL DEFAULT 'post' CHECK (source IN ('profile', 'post', 'discover')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE INDEX IF NOT EXISTS idx_link_clicks_creator_created ON public.link_clicks (creator_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_link_clicks_post_created ON public.link_clicks (post_id, created_at DESC);

-- 3.18 Profile Visits (Analytics)
CREATE TABLE IF NOT EXISTS public.profile_visits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    profile_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    visitor_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    visit_date DATE NOT NULL DEFAULT (timezone('utc', now()))::date,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_profile_visits_daily_visitor
    ON public.profile_visits (profile_id, visitor_id, visit_date)
    WHERE visitor_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_profile_visits_profile_created ON public.profile_visits (profile_id, created_at DESC);

-- 3.19 Configurable Feed Ranking Weights (Not hardcoded)
CREATE TABLE IF NOT EXISTS public.ranking_config (
    id TEXT PRIMARY KEY DEFAULT 'default',
    relevance_weight DOUBLE PRECISION NOT NULL DEFAULT 0.30,
    recency_weight DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    engagement_weight DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    quality_weight DOUBLE PRECISION NOT NULL DEFAULT 0.15,
    diversity_weight DOUBLE PRECISION NOT NULL DEFAULT 0.15,
    new_creator_boost_days INTEGER NOT NULL DEFAULT 30,
    new_creator_boost_multiplier DOUBLE PRECISION NOT NULL DEFAULT 1.35,
    max_dislike_penalty DOUBLE PRECISION NOT NULL DEFAULT 0.25,
    max_creator_posts_per_page INTEGER NOT NULL DEFAULT 2,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    CONSTRAINT ranking_weights_positive_chk CHECK (
        relevance_weight >= 0 AND recency_weight >= 0 AND
        engagement_weight >= 0 AND quality_weight >= 0 AND diversity_weight >= 0
    )
);

-- 3.20 POPIA Data Export Requests & Moderation Audit Logs
CREATE TABLE IF NOT EXISTS public.user_export_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'processing', 'ready', 'expired', 'failed')),
    requested_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now()),
    completed_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS public.moderation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    report_id UUID REFERENCES public.reports(id) ON DELETE SET NULL,
    target_type TEXT NOT NULL,
    target_id UUID NOT NULL,
    action TEXT NOT NULL,
    actor_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc', now())
);

-- 4. SECURITY & VISIBILITY HELPER FUNCTIONS

CREATE OR REPLACE FUNCTION public.is_not_blocked(user_a UUID, user_b UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT CASE
        WHEN user_a IS NULL OR user_b IS NULL THEN TRUE
        ELSE NOT EXISTS (
            SELECT 1 FROM public.blocks b
            WHERE (b.blocker_id = user_a AND b.blocked_id = user_b)
               OR (b.blocker_id = user_b AND b.blocked_id = user_a)
        )
    END;
$$;

CREATE OR REPLACE FUNCTION public.is_following(follower UUID, target UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT CASE
        WHEN follower IS NULL OR target IS NULL THEN FALSE
        ELSE EXISTS (
            SELECT 1 FROM public.follows f
            WHERE f.follower_id = follower AND f.following_id = target
        )
    END;
$$;

CREATE OR REPLACE FUNCTION public.can_view_profile(target_profile_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = target_profile_id
          AND p.moderation_status IN ('active', 'warned')
          AND public.is_not_blocked(auth.uid(), p.id)
          AND (
              p.id = auth.uid()
              OR p.is_public = TRUE
              OR public.is_following(auth.uid(), p.id)
          )
    );
$$;

CREATE OR REPLACE FUNCTION public.can_view_post(target_post_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.posts po
        JOIN public.profiles pr ON pr.id = po.author_id
        WHERE po.id = target_post_id
          AND pr.moderation_status IN ('active', 'warned')
          AND public.is_not_blocked(auth.uid(), po.author_id)
          AND (
              po.author_id = auth.uid()
              OR (
                  po.status = 'published'
                  AND po.moderation_status = 'approved'
                  AND (
                      (po.visibility = 'public' AND pr.is_public = TRUE)
                      OR (po.visibility IN ('public', 'followers') AND public.is_following(auth.uid(), po.author_id))
                  )
              )
          )
    );
$$;

-- 5. TRUSTED COUNTER & AUTH TRIGGERS (SECURITY DEFINER)

-- 5.1 Auto-create profile row when a new auth.users account is created
CREATE OR REPLACE FUNCTION public.handle_new_auth_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    base_username TEXT;
    candidate_username TEXT;
    suffix TEXT;
BEGIN
    base_username := lower(regexp_replace(
        COALESCE(NEW.raw_user_meta_data ->> 'username', split_part(COALESCE(NEW.email, 'user'), '@', 1)),
        '[^a-z0-9_]',
        '',
        'g'
    ));
    IF char_length(base_username) < 3 THEN
        base_username := 'user';
    END IF;
    base_username := left(base_username, 22);
    suffix := substr(replace(NEW.id::text, '-', ''), 1, 6);
    candidate_username := base_username || '_' || suffix;

    INSERT INTO public.profiles (
        id,
        username,
        display_name,
        account_type,
        country
    )
    VALUES (
        NEW.id,
        candidate_username,
        COALESCE(NULLIF(NEW.raw_user_meta_data ->> 'display_name', ''), initcap(base_username)),
        CASE
            WHEN (NEW.raw_user_meta_data ->> 'account_type') IN ('personal', 'creator', 'influencer', 'business')
                THEN NEW.raw_user_meta_data ->> 'account_type'
            ELSE 'personal'
        END,
        COALESCE(NULLIF(NEW.raw_user_meta_data ->> 'country', ''), 'South Africa')
    )
    ON CONFLICT (id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_auth_user();

-- 5.2 Maintain reaction counters on posts
CREATE OR REPLACE FUNCTION public.sync_post_reaction_counts()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.reaction_type = 'like' THEN
            UPDATE public.posts SET like_count = like_count + 1 WHERE id = NEW.post_id;
        ELSE
            UPDATE public.posts SET dislike_count = dislike_count + 1 WHERE id = NEW.post_id;
        END IF;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        IF OLD.reaction_type = 'like' THEN
            UPDATE public.posts SET like_count = GREATEST(0, like_count - 1) WHERE id = OLD.post_id;
        ELSE
            UPDATE public.posts SET dislike_count = GREATEST(0, dislike_count - 1) WHERE id = OLD.post_id;
        END IF;
        RETURN OLD;
    ELSIF TG_OP = 'UPDATE' AND OLD.reaction_type IS DISTINCT FROM NEW.reaction_type THEN
        IF NEW.reaction_type = 'like' THEN
            UPDATE public.posts
            SET like_count = like_count + 1,
                dislike_count = GREATEST(0, dislike_count - 1)
            WHERE id = NEW.post_id;
        ELSE
            UPDATE public.posts
            SET dislike_count = dislike_count + 1,
                like_count = GREATEST(0, like_count - 1)
            WHERE id = NEW.post_id;
        END IF;
        RETURN NEW;
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_sync_post_reaction_counts
    AFTER INSERT OR UPDATE OR DELETE ON public.post_reactions
    FOR EACH ROW EXECUTE FUNCTION public.sync_post_reaction_counts();

-- 5.3 Maintain comment_count on posts
CREATE OR REPLACE FUNCTION public.sync_post_comment_count()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' AND NEW.moderation_status = 'approved' THEN
        UPDATE public.posts SET comment_count = comment_count + 1 WHERE id = NEW.post_id;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' AND OLD.moderation_status = 'approved' THEN
        UPDATE public.posts SET comment_count = GREATEST(0, comment_count - 1) WHERE id = OLD.post_id;
        RETURN OLD;
    ELSIF TG_OP = 'UPDATE' AND OLD.moderation_status IS DISTINCT FROM NEW.moderation_status THEN
        IF NEW.moderation_status = 'approved' THEN
            UPDATE public.posts SET comment_count = comment_count + 1 WHERE id = NEW.post_id;
        ELSIF OLD.moderation_status = 'approved' THEN
            UPDATE public.posts SET comment_count = GREATEST(0, comment_count - 1) WHERE id = NEW.post_id;
        END IF;
        RETURN NEW;
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_sync_post_comment_count
    AFTER INSERT OR UPDATE OR DELETE ON public.comments
    FOR EACH ROW EXECUTE FUNCTION public.sync_post_comment_count();

-- 5.4 Maintain follower/following counts on profiles
CREATE OR REPLACE FUNCTION public.sync_follow_counts()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE public.profiles SET following_count = following_count + 1 WHERE id = NEW.follower_id;
        UPDATE public.profiles SET followers_count = followers_count + 1 WHERE id = NEW.following_id;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        UPDATE public.profiles SET following_count = GREATEST(0, following_count - 1) WHERE id = OLD.follower_id;
        UPDATE public.profiles SET followers_count = GREATEST(0, followers_count - 1) WHERE id = OLD.following_id;
        RETURN OLD;
    END IF;
    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_sync_follow_counts
    AFTER INSERT OR DELETE ON public.follows
    FOR EACH ROW EXECUTE FUNCTION public.sync_follow_counts();

-- 5.5 Maintain posts_count on profiles (published posts only)
CREATE OR REPLACE FUNCTION public.sync_profile_posts_count()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF TG_OP = 'INSERT' AND NEW.status = 'published' AND NEW.moderation_status = 'approved' THEN
        UPDATE public.profiles SET posts_count = posts_count + 1 WHERE id = NEW.author_id;
    ELSIF TG_OP = 'DELETE' AND OLD.status = 'published' AND OLD.moderation_status = 'approved' THEN
        UPDATE public.profiles SET posts_count = GREATEST(0, posts_count - 1) WHERE id = OLD.author_id;
    ELSIF TG_OP = 'UPDATE' THEN
        IF (OLD.status <> 'published' OR OLD.moderation_status <> 'approved')
           AND (NEW.status = 'published' AND NEW.moderation_status = 'approved') THEN
            UPDATE public.profiles SET posts_count = posts_count + 1 WHERE id = NEW.author_id;
        ELSIF (OLD.status = 'published' AND OLD.moderation_status = 'approved')
           AND (NEW.status <> 'published' OR NEW.moderation_status <> 'approved') THEN
            UPDATE public.profiles SET posts_count = GREATEST(0, posts_count - 1) WHERE id = NEW.author_id;
        END IF;
    END IF;
    RETURN COALESCE(NEW, OLD);
END;
$$;

CREATE TRIGGER trg_sync_profile_posts_count
    AFTER INSERT OR UPDATE OR DELETE ON public.posts
    FOR EACH ROW EXECUTE FUNCTION public.sync_profile_posts_count();

-- 5.6 Auto-remove follows when a block is created
CREATE OR REPLACE FUNCTION public.cleanup_follows_on_block()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    DELETE FROM public.follows
    WHERE (follower_id = NEW.blocker_id AND following_id = NEW.blocked_id)
       OR (follower_id = NEW.blocked_id AND following_id = NEW.blocker_id);
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_cleanup_follows_on_block
    AFTER INSERT ON public.blocks
    FOR EACH ROW EXECUTE FUNCTION public.cleanup_follows_on_block();

-- 6. ROW LEVEL SECURITY (RLS) ACTIVATION
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profile_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.social_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.posts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_social_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_reactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bookmarks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blocks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_views ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.link_clicks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profile_visits ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ranking_config ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_export_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.moderation_logs ENABLE ROW LEVEL SECURITY;

-- 7. RLS POLICIES

-- Profiles
CREATE POLICY "profiles_select_visible"
    ON public.profiles FOR SELECT
    TO anon, authenticated
    USING (
        moderation_status IN ('active', 'warned')
        AND public.is_not_blocked(auth.uid(), id)
        AND (
            id = auth.uid()
            OR is_public = TRUE
            OR public.is_following(auth.uid(), id)
        )
    );

CREATE POLICY "profiles_update_own"
    ON public.profiles FOR UPDATE
    TO authenticated
    USING (auth.uid() = id)
    WITH CHECK (auth.uid() = id);

-- Categories
CREATE POLICY "categories_select_all"
    ON public.categories FOR SELECT
    TO anon, authenticated
    USING (is_active = TRUE);

-- Profile Categories
CREATE POLICY "profile_categories_select_visible"
    ON public.profile_categories FOR SELECT
    TO authenticated
    USING (public.can_view_profile(profile_id));

CREATE POLICY "profile_categories_manage_own"
    ON public.profile_categories FOR ALL
    TO authenticated
    USING (auth.uid() = profile_id)
    WITH CHECK (auth.uid() = profile_id);

-- Social Links
CREATE POLICY "social_links_select_visible"
    ON public.social_links FOR SELECT
    TO anon, authenticated
    USING (
        (is_active = TRUE AND public.can_view_profile(profile_id))
        OR profile_id = auth.uid()
    );

CREATE POLICY "social_links_insert_own"
    ON public.social_links FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = profile_id);

CREATE POLICY "social_links_update_own"
    ON public.social_links FOR UPDATE
    TO authenticated
    USING (auth.uid() = profile_id)
    WITH CHECK (auth.uid() = profile_id);

CREATE POLICY "social_links_delete_own"
    ON public.social_links FOR DELETE
    TO authenticated
    USING (auth.uid() = profile_id);

-- Posts (Secure publishing workflow: direct inserts must start as draft or pending_review)
CREATE POLICY "posts_select_visible"
    ON public.posts FOR SELECT
    TO anon, authenticated
    USING (public.can_view_post(id));

CREATE POLICY "posts_insert_own_draft"
    ON public.posts FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() = author_id
        AND status IN ('draft', 'pending_review')
        AND moderation_status = 'approved'
        AND like_count = 0
        AND dislike_count = 0
        AND comment_count = 0
        AND view_count = 0
        AND share_count = 0
    );

CREATE POLICY "posts_update_own_safe"
    ON public.posts FOR UPDATE
    TO authenticated
    USING (auth.uid() = author_id)
    WITH CHECK (
        auth.uid() = author_id
        AND status IN ('draft', 'pending_review', 'archived')
    );

CREATE POLICY "posts_delete_own"
    ON public.posts FOR DELETE
    TO authenticated
    USING (auth.uid() = author_id);

-- Post Social Links
CREATE POLICY "post_social_links_select_visible"
    ON public.post_social_links FOR SELECT
    TO anon, authenticated
    USING (public.can_view_post(post_id));

CREATE POLICY "post_social_links_manage_own"
    ON public.post_social_links FOR ALL
    TO authenticated
    USING (
        EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    )
    WITH CHECK (
        EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    );

-- Post Media
CREATE POLICY "post_media_select_visible"
    ON public.post_media FOR SELECT
    TO authenticated
    USING (public.can_view_post(post_id));

CREATE POLICY "post_media_manage_own"
    ON public.post_media FOR ALL
    TO authenticated
    USING (auth.uid() = uploader_id)
    WITH CHECK (
        auth.uid() = uploader_id
        AND EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    );

-- Post Categories
CREATE POLICY "post_categories_select_visible"
    ON public.post_categories FOR SELECT
    TO anon, authenticated
    USING (public.can_view_post(post_id));

CREATE POLICY "post_categories_manage_own"
    ON public.post_categories FOR ALL
    TO authenticated
    USING (
        EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    )
    WITH CHECK (
        EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    );

-- Post Reactions
CREATE POLICY "post_reactions_select_visible"
    ON public.post_reactions FOR SELECT
    TO authenticated
    USING (public.can_view_post(post_id));

CREATE POLICY "post_reactions_insert_own"
    ON public.post_reactions FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id AND public.can_view_post(post_id));

CREATE POLICY "post_reactions_update_own"
    ON public.post_reactions FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

CREATE POLICY "post_reactions_delete_own"
    ON public.post_reactions FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- Comments
CREATE POLICY "comments_select_visible"
    ON public.comments FOR SELECT
    TO authenticated
    USING (
        moderation_status = 'approved'
        AND public.can_view_post(post_id)
        AND public.is_not_blocked(auth.uid(), author_id)
    );

CREATE POLICY "comments_insert_own"
    ON public.comments FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() = author_id
        AND moderation_status = 'approved'
        AND public.can_view_post(post_id)
    );

CREATE POLICY "comments_update_own"
    ON public.comments FOR UPDATE
    TO authenticated
    USING (auth.uid() = author_id)
    WITH CHECK (auth.uid() = author_id);

CREATE POLICY "comments_delete_own"
    ON public.comments FOR DELETE
    TO authenticated
    USING (auth.uid() = author_id);

-- Follows
CREATE POLICY "follows_select_visible"
    ON public.follows FOR SELECT
    TO authenticated
    USING (
        public.can_view_profile(follower_id)
        OR public.can_view_profile(following_id)
        OR follower_id = auth.uid()
        OR following_id = auth.uid()
    );

CREATE POLICY "follows_insert_own"
    ON public.follows FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() = follower_id
        AND follower_id <> following_id
        AND public.is_not_blocked(follower_id, following_id)
    );

CREATE POLICY "follows_delete_own"
    ON public.follows FOR DELETE
    TO authenticated
    USING (auth.uid() = follower_id);

-- Bookmarks
CREATE POLICY "bookmarks_manage_own"
    ON public.bookmarks FOR ALL
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id AND public.can_view_post(post_id));

-- Notifications
CREATE POLICY "notifications_select_own"
    ON public.notifications FOR SELECT
    TO authenticated
    USING (auth.uid() = recipient_id);

CREATE POLICY "notifications_update_own"
    ON public.notifications FOR UPDATE
    TO authenticated
    USING (auth.uid() = recipient_id)
    WITH CHECK (auth.uid() = recipient_id);

CREATE POLICY "notifications_delete_own"
    ON public.notifications FOR DELETE
    TO authenticated
    USING (auth.uid() = recipient_id);

-- Blocks
CREATE POLICY "blocks_manage_own"
    ON public.blocks FOR ALL
    TO authenticated
    USING (auth.uid() = blocker_id)
    WITH CHECK (auth.uid() = blocker_id AND blocker_id <> blocked_id);

-- Reports (Submit own; read only own reports)
CREATE POLICY "reports_insert_own"
    ON public.reports FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = reporter_id AND status = 'open');

CREATE POLICY "reports_select_own"
    ON public.reports FOR SELECT
    TO authenticated
    USING (auth.uid() = reporter_id);

-- Analytics Tables (Read-only for the owning creator; inserts done via trusted Edge Functions)
CREATE POLICY "post_views_select_creator"
    ON public.post_views FOR SELECT
    TO authenticated
    USING (
        EXISTS (SELECT 1 FROM public.posts p WHERE p.id = post_id AND p.author_id = auth.uid())
    );

CREATE POLICY "link_clicks_select_creator"
    ON public.link_clicks FOR SELECT
    TO authenticated
    USING (auth.uid() = creator_id);

CREATE POLICY "profile_visits_select_owner"
    ON public.profile_visits FOR SELECT
    TO authenticated
    USING (auth.uid() = profile_id);

-- Ranking Config (Readable by authenticated users / Edge Functions)
CREATE POLICY "ranking_config_select_all"
    ON public.ranking_config FOR SELECT
    TO authenticated
    USING (TRUE);

-- POPIA Data Export Requests
CREATE POLICY "user_export_requests_manage_own"
    ON public.user_export_requests FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id);

CREATE POLICY "user_export_requests_insert_own"
    ON public.user_export_requests FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id AND status = 'pending');

-- 8. EXPLICIT POSTGRESQL GRANTS & COLUMN-LEVEL PRIVILEGES
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC, anon, authenticated;
GRANT USAGE ON SCHEMA public TO anon, authenticated, service_role;

-- Anon read-only discovery for categories & strictly public profiles/posts
GRANT SELECT ON public.categories TO anon;
GRANT SELECT (id, username, display_name, bio, avatar_path, cover_path, account_type, country, province, is_public, is_verified, verification_tier, followers_count, following_count, posts_count, created_at)
    ON public.profiles TO anon;
GRANT SELECT ON public.social_links TO anon;
GRANT SELECT ON public.posts TO anon;
GRANT SELECT ON public.post_social_links TO anon;
GRANT SELECT ON public.post_categories TO anon;

-- Authenticated least-privilege grants
GRANT SELECT ON public.categories, public.ranking_config TO authenticated;

GRANT SELECT (
    id, username, display_name, bio, avatar_path, cover_path, account_type,
    country, province, is_public, is_verified, verification_tier,
    onboarding_completed, popia_consent_accepted, popia_consent_at,
    is_minor_safe_mode, followers_count, following_count, posts_count,
    moderation_status, created_at, updated_at
) ON public.profiles TO authenticated;

GRANT UPDATE (
    username, display_name, bio, avatar_path, cover_path, account_type,
    country, province, is_public, onboarding_completed,
    popia_consent_accepted, popia_consent_at, is_minor_safe_mode
) ON public.profiles TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.profile_categories TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.social_links TO authenticated;
GRANT UPDATE (platform, url, custom_label, display_order, is_active) ON public.social_links TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.posts TO authenticated;
GRANT UPDATE (post_type, title, content, hashtags, visibility, status) ON public.posts TO authenticated;

GRANT SELECT, INSERT, UPDATE, DELETE ON public.post_social_links TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.post_media TO authenticated;
GRANT SELECT, INSERT, DELETE ON public.post_categories TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.post_reactions TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.comments TO authenticated;
GRANT UPDATE (content, is_edited) ON public.comments TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.follows TO authenticated;
GRANT SELECT, INSERT, DELETE ON public.bookmarks TO authenticated;

GRANT SELECT, DELETE ON public.notifications TO authenticated;
GRANT UPDATE (is_read) ON public.notifications TO authenticated;

GRANT SELECT, INSERT, DELETE ON public.blocks TO authenticated;
GRANT SELECT, INSERT ON public.reports TO authenticated;
GRANT SELECT ON public.post_views, public.link_clicks, public.profile_visits TO authenticated;
GRANT SELECT, INSERT ON public.user_export_requests TO authenticated;

-- Service role full access for trusted Edge Functions
GRANT ALL ON ALL TABLES IN SCHEMA public TO service_role;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO service_role;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA public TO anon, authenticated, service_role;

-- 9. SEED DATA (Categories & Default Configurable Ranking Weights)
INSERT INTO public.categories (slug, name, description, icon_name, sort_order) VALUES
    ('gaming', 'Gaming', 'Streams, esports, game clips, and gaming communities', 'sports_esports', 1),
    ('technology', 'Technology', 'Software, gadgets, AI, startups, and tech reviews', 'memory', 2),
    ('music', 'Music', 'Artists, producers, DJs, live sessions, and releases', 'music_note', 3),
    ('education', 'Education', 'Tutorials, study tips, career growth, and courses', 'school', 4),
    ('fashion', 'Fashion', 'Streetwear, styling, local brands, and lookbooks', 'checkroom', 5),
    ('lifestyle', 'Lifestyle', 'Daily vlogs, wellness, travel, and home living', 'spa', 6),
    ('comedy', 'Comedy', 'Skits, stand-up, memes, and satire', 'sentiment_very_satisfied', 7),
    ('sports', 'Sports', 'Football, rugby, athletics, fitness, and highlights', 'sports_soccer', 8),
    ('business', 'Business', 'Entrepreneurship, hustle, finance, and brand building', 'business_center', 9),
    ('art', 'Art', 'Illustration, digital art, design, and murals', 'palette', 10),
    ('photography', 'Photography', 'Portraits, street photography, presets, and shoots', 'photo_camera', 11),
    ('entertainment', 'Entertainment', 'Film, podcasts, pop culture, and events', 'movie', 12)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO public.ranking_config (
    id, relevance_weight, recency_weight, engagement_weight,
    quality_weight, diversity_weight, new_creator_boost_days,
    new_creator_boost_multiplier, max_dislike_penalty, max_creator_posts_per_page
) VALUES (
    'default', 0.30, 0.20, 0.20, 0.15, 0.15, 30, 1.35, 0.25, 2
) ON CONFLICT (id) DO NOTHING;
