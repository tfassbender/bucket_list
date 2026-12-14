package com.tfassbender.bucketlist.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfassbender.bucketlist.AppContainer
import com.tfassbender.bucketlist.data.repo.SessionState
import com.tfassbender.bucketlist.domain.Languages
import com.tfassbender.bucketlist.domain.Theme
import com.tfassbender.bucketlist.ui.account.AccountScreen
import com.tfassbender.bucketlist.ui.auth.ForgotPasswordScreen
import com.tfassbender.bucketlist.ui.auth.LoginScreen
import com.tfassbender.bucketlist.ui.auth.RegisterScreen
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.PageBackground
import com.tfassbender.bucketlist.ui.common.RefreshOnResume
import com.tfassbender.bucketlist.ui.home.HomeScreen
import com.tfassbender.bucketlist.ui.invite.InviteScreen
import com.tfassbender.bucketlist.ui.item.ItemScreen
import com.tfassbender.bucketlist.ui.list.ListScreen
import com.tfassbender.bucketlist.ui.navigation.NavHost
import com.tfassbender.bucketlist.ui.navigation.Navigator
import com.tfassbender.bucketlist.ui.navigation.Screen
import com.tfassbender.bucketlist.ui.navigation.rememberNavigator
import com.tfassbender.bucketlist.ui.space.SpaceSettingsScreen
import com.tfassbender.bucketlist.ui.theme.BucketListTheme
import com.tfassbender.bucketlist.ui.theme.isDarkTheme
import kotlinx.coroutines.launch

/**
 * The app: logged-out pages or the app pages (frontend/src/App.tsx, RequireAuth), in the account's theme
 * and language (AuthContext.tsx: the account's settings win over the ones remembered on this device).
 */
@Composable
fun AppRoot(container: AppContainer) {
    val session by container.auth.session.collectAsState()
    val me by container.auth.me.collectAsState()
    val deviceTheme by container.preferences.theme.collectAsState(initial = null)
    val theme = Theme.fromValue(me?.theme) ?: deviceTheme ?: Theme.SYSTEM

    LaunchedEffect(me?.theme) { Theme.fromValue(me?.theme)?.let { container.preferences.setTheme(it) } }
    LaunchedEffect(me?.language) { Languages.toSupported(me?.language)?.let(::applyLanguage) }

    CompositionLocalProvider(LocalContainer provides container) {
        BucketListTheme(theme) {
            SystemBarIcons(isDarkTheme(theme, isSystemInDarkTheme()))
            PageBackground {
                when (session) {
                    SessionState.Loading -> Unit
                    SessionState.LoggedOut -> key("logged-out") {
                        AppNavHost(rememberNavigator(listOf(Screen.Login)))
                    }
                    is SessionState.LoggedIn -> key("logged-in") {
                        val scope = rememberCoroutineScope()
                        RefreshOnResume { scope.launch { container.auth.refreshMe() } }
                        AppNavHost(rememberNavigator(listOf(Screen.Home)))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(navigator: Navigator) {
    BackHandler(enabled = navigator.canGoBack) { navigator.back() }
    NavHost(navigator) { screen ->
        when (screen) {
            Screen.Login -> LoginScreen()
            Screen.Register -> RegisterScreen()
            Screen.ForgotPassword -> ForgotPasswordScreen()
            Screen.Home -> HomeScreen()
            Screen.Account -> AccountScreen()
            is Screen.Invite -> InviteScreen(screen)
            is Screen.SpaceSettings -> SpaceSettingsScreen(screen)
            is Screen.ListPage -> ListScreen(screen)
            is Screen.ItemPage -> ItemScreen(screen)
        }
    }
}

/** Dark icons on the light theme's bars and vice versa, also when the theme differs from the device's. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/** The account's language as a per-app locale (doc/tech_stack.md); a no-op when it's already active. */
fun applyLanguage(language: String) {
    if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != language) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
    }
}

/** A ViewModel for the current page (one per back stack entry), built from the [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> pageViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = LocalContainer.current
    return viewModel { create(container) }
}
