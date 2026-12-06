package app.socialpost.android.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.socialpost.android.feature.analytics.CreatorAnalyticsScreen
import app.socialpost.android.feature.auth.EmailVerificationScreen
import app.socialpost.android.feature.auth.LoginScreen
import app.socialpost.android.feature.auth.PasswordRecoveryScreen
import app.socialpost.android.feature.auth.RegisterScreen
import app.socialpost.android.feature.auth.SplashScreen
import app.socialpost.android.feature.auth.WelcomeScreen
import app.socialpost.android.feature.createpost.CreatePostScreen
import app.socialpost.android.feature.discover.DiscoverScreen
import app.socialpost.android.feature.home.HomeScreen
import app.socialpost.android.feature.notifications.NotificationsScreen
import app.socialpost.android.feature.onboarding.OnboardingScreen
import app.socialpost.android.feature.postdetails.CommentsScreen
import app.socialpost.android.feature.postdetails.PostDetailsScreen
import app.socialpost.android.feature.profile.BookmarksScreen
import app.socialpost.android.feature.profile.EditProfileScreen
import app.socialpost.android.feature.profile.FollowersListScreen
import app.socialpost.android.feature.profile.ProfileScreen
import app.socialpost.android.feature.profile.SocialLinksManagerScreen
import app.socialpost.android.feature.search.SearchScreen
import app.socialpost.android.feature.settings.AboutSocialPostScreen
import app.socialpost.android.feature.settings.BlockedAccountsScreen
import app.socialpost.android.feature.settings.HelpAndSupportScreen
import app.socialpost.android.feature.settings.PrivacySettingsScreen
import app.socialpost.android.feature.settings.ReportContentScreen
import app.socialpost.android.feature.settings.SettingsScreen

@Composable
fun SocialPostNavHost(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = AppRoute.Splash
    ) {
        composable<AppRoute.Splash> {
            SplashScreen(
                onNavigateToWelcome = {
                    navController.navigate(AppRoute.Welcome) {
                        popUpTo(AppRoute.Splash) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(AppRoute.Splash) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(AppRoute.Onboarding) {
                        popUpTo(AppRoute.Splash) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.Welcome> {
            WelcomeScreen(
                onNavigateToRegister = { navController.navigate(AppRoute.Register) },
                onNavigateToLogin = { navController.navigate(AppRoute.Login) },
                onNavigateToAbout = { navController.navigate(AppRoute.AboutSocialPost) }
            )
        }

        composable<AppRoute.Login> {
            LoginScreen(
                onBack = { navController.popBackStack() },
                onNavigateToRegister = { navController.navigate(AppRoute.Register) },
                onNavigateToPasswordRecovery = { navController.navigate(AppRoute.PasswordRecovery) },
                onNavigateToHome = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(AppRoute.Welcome) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(AppRoute.Onboarding) {
                        popUpTo(AppRoute.Welcome) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.Register> {
            RegisterScreen(
                onBack = { navController.popBackStack() },
                onNavigateToLogin = { navController.navigate(AppRoute.Login) },
                onNavigateToVerification = { email ->
                    navController.navigate(AppRoute.EmailVerification(email))
                },
                onNavigateToOnboarding = {
                    navController.navigate(AppRoute.Onboarding) {
                        popUpTo(AppRoute.Welcome) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(AppRoute.Welcome) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.PasswordRecovery> {
            PasswordRecoveryScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.EmailVerification> { entry ->
            val route = entry.toRoute<AppRoute.EmailVerification>()
            EmailVerificationScreen(
                email = route.email,
                onNavigateToLogin = { navController.navigate(AppRoute.Login) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Onboarding> {
            OnboardingScreen(
                onComplete = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(AppRoute.Onboarding) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.Home> {
            HomeScreen(
                onOpenSearch = { navController.navigate(AppRoute.Search()) },
                onOpenPostDetails = { id -> navController.navigate(AppRoute.PostDetails(id)) },
                onOpenComments = { id -> navController.navigate(AppRoute.Comments(id)) },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onSelectDiscover = { navController.navigate(AppRoute.Discover) { launchSingleTop = true } },
                onSelectCreate = { navController.navigate(AppRoute.CreatePost) },
                onSelectNotifications = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } },
                onSelectMyProfile = { navController.navigate(AppRoute.MyProfile) { launchSingleTop = true } }
            )
        }

        composable<AppRoute.Discover> {
            DiscoverScreen(
                onOpenSearch = { catSlug -> navController.navigate(AppRoute.Search(categorySlug = catSlug)) },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) },
                onSelectHome = { navController.navigate(AppRoute.Home) { launchSingleTop = true } },
                onSelectCreate = { navController.navigate(AppRoute.CreatePost) },
                onSelectNotifications = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } },
                onSelectMyProfile = { navController.navigate(AppRoute.MyProfile) { launchSingleTop = true } }
            )
        }

        composable<AppRoute.Search> { entry ->
            val route = entry.toRoute<AppRoute.Search>()
            SearchScreen(
                initialQuery = route.initialQuery,
                categorySlug = route.categorySlug,
                onBack = { navController.popBackStack() },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) }
            )
        }

        composable<AppRoute.CreatePost> {
            CreatePostScreen(
                onBack = { navController.popBackStack() },
                onPostPublished = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(AppRoute.Home) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.PostDetails> { entry ->
            val route = entry.toRoute<AppRoute.PostDetails>()
            PostDetailsScreen(
                postId = route.postId,
                onBack = { navController.popBackStack() },
                onOpenAuthorProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onOpenComments = { pid -> navController.navigate(AppRoute.Comments(pid)) },
                onReportPost = { t, id -> navController.navigate(AppRoute.ReportContent(t, id)) }
            )
        }

        composable<AppRoute.Comments> { entry ->
            val route = entry.toRoute<AppRoute.Comments>()
            CommentsScreen(
                postId = route.postId,
                onBack = { navController.popBackStack() },
                onOpenAuthorProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onReportComment = { t, id -> navController.navigate(AppRoute.ReportContent(t, id)) }
            )
        }

        composable<AppRoute.MyProfile> {
            ProfileScreen(
                userId = null,
                showBottomBar = true,
                onBack = { navController.popBackStack() },
                onEditProfile = { navController.navigate(AppRoute.EditProfile) },
                onManageSocialLinks = { navController.navigate(AppRoute.SocialLinksManager) },
                onOpenAnalytics = { navController.navigate(AppRoute.CreatorAnalytics) },
                onOpenBookmarks = { navController.navigate(AppRoute.Bookmarks) },
                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                onOpenFollowers = { uid -> navController.navigate(AppRoute.Followers(uid)) },
                onOpenFollowing = { uid -> navController.navigate(AppRoute.Following(uid)) },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) },
                onOpenComments = { pid -> navController.navigate(AppRoute.Comments(pid)) },
                onReportProfile = { t, id -> navController.navigate(AppRoute.ReportContent(t, id)) },
                onSelectHome = { navController.navigate(AppRoute.Home) { launchSingleTop = true } },
                onSelectDiscover = { navController.navigate(AppRoute.Discover) { launchSingleTop = true } },
                onSelectCreate = { navController.navigate(AppRoute.CreatePost) },
                onSelectNotifications = { navController.navigate(AppRoute.Notifications) { launchSingleTop = true } }
            )
        }

        composable<AppRoute.UserProfile> { entry ->
            val route = entry.toRoute<AppRoute.UserProfile>()
            ProfileScreen(
                userId = route.userId,
                showBottomBar = false,
                onBack = { navController.popBackStack() },
                onEditProfile = { navController.navigate(AppRoute.EditProfile) },
                onManageSocialLinks = { navController.navigate(AppRoute.SocialLinksManager) },
                onOpenAnalytics = { navController.navigate(AppRoute.CreatorAnalytics) },
                onOpenBookmarks = { navController.navigate(AppRoute.Bookmarks) },
                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                onOpenFollowers = { uid -> navController.navigate(AppRoute.Followers(uid)) },
                onOpenFollowing = { uid -> navController.navigate(AppRoute.Following(uid)) },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) },
                onOpenComments = { pid -> navController.navigate(AppRoute.Comments(pid)) },
                onReportProfile = { t, id -> navController.navigate(AppRoute.ReportContent(t, id)) },
                onSelectHome = { navController.navigate(AppRoute.Home) },
                onSelectDiscover = { navController.navigate(AppRoute.Discover) },
                onSelectCreate = { navController.navigate(AppRoute.CreatePost) },
                onSelectNotifications = { navController.navigate(AppRoute.Notifications) }
            )
        }

        composable<AppRoute.EditProfile> {
            EditProfileScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.SocialLinksManager> {
            SocialLinksManagerScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.Followers> { entry ->
            val route = entry.toRoute<AppRoute.Followers>()
            FollowersListScreen(
                userId = route.userId,
                isFollowersTab = true,
                onBack = { navController.popBackStack() },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) }
            )
        }

        composable<AppRoute.Following> { entry ->
            val route = entry.toRoute<AppRoute.Following>()
            FollowersListScreen(
                userId = route.userId,
                isFollowersTab = false,
                onBack = { navController.popBackStack() },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) }
            )
        }

        composable<AppRoute.Notifications> {
            NotificationsScreen(
                onOpenPost = { pid -> navController.navigate(AppRoute.PostDetails(pid)) },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) },
                onSelectHome = { navController.navigate(AppRoute.Home) { launchSingleTop = true } },
                onSelectDiscover = { navController.navigate(AppRoute.Discover) { launchSingleTop = true } },
                onSelectCreate = { navController.navigate(AppRoute.CreatePost) },
                onSelectMyProfile = { navController.navigate(AppRoute.MyProfile) { launchSingleTop = true } }
            )
        }

        composable<AppRoute.Bookmarks> {
            BookmarksScreen(
                onBack = { navController.popBackStack() },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) },
                onOpenProfile = { uid -> navController.navigate(AppRoute.UserProfile(uid)) }
            )
        }

        composable<AppRoute.CreatorAnalytics> {
            CreatorAnalyticsScreen(
                onBack = { navController.popBackStack() },
                onOpenPostDetails = { pid -> navController.navigate(AppRoute.PostDetails(pid)) }
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onEditProfile = { navController.navigate(AppRoute.EditProfile) },
                onManageSocialLinks = { navController.navigate(AppRoute.SocialLinksManager) },
                onOpenAnalytics = { navController.navigate(AppRoute.CreatorAnalytics) },
                onOpenBookmarks = { navController.navigate(AppRoute.Bookmarks) },
                onOpenPrivacy = { navController.navigate(AppRoute.PrivacySettings) },
                onOpenBlocked = { navController.navigate(AppRoute.BlockedAccounts) },
                onOpenHelp = { navController.navigate(AppRoute.HelpAndSupport) },
                onOpenAbout = { navController.navigate(AppRoute.AboutSocialPost) },
                onSignedOut = {
                    navController.navigate(AppRoute.Welcome) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.PrivacySettings> {
            PrivacySettingsScreen(
                onBack = { navController.popBackStack() },
                onAccountDeleted = {
                    navController.navigate(AppRoute.Welcome) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.BlockedAccounts> {
            BlockedAccountsScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.ReportContent> { entry ->
            val route = entry.toRoute<AppRoute.ReportContent>()
            ReportContentScreen(
                targetType = route.targetType,
                targetId = route.targetId,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.HelpAndSupport> {
            HelpAndSupportScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.AboutSocialPost> {
            AboutSocialPostScreen(onBack = { navController.popBackStack() })
        }
    }
}
