package dev.alexjl.samazama

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.parseSignInRedirect
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.ThemeMode
import dev.alexjl.samazama.data.loadBookGrid
import dev.alexjl.samazama.data.loadThemeMode
import dev.alexjl.samazama.data.saveBookGrid
import dev.alexjl.samazama.data.saveThemeMode
import dev.alexjl.samazama.ui.AppNavigationBar
import dev.alexjl.samazama.ui.AuthorDetailsScreen
import dev.alexjl.samazama.ui.AuthorDetailsViewModel
import dev.alexjl.samazama.ui.AuthorRoute
import dev.alexjl.samazama.ui.BookDetailsScreen
import dev.alexjl.samazama.ui.BookDetailsViewModel
import dev.alexjl.samazama.ui.BookRankingScreen
import dev.alexjl.samazama.ui.BookRankingViewModel
import dev.alexjl.samazama.ui.BookRoute
import dev.alexjl.samazama.ui.BookShelfRoute
import dev.alexjl.samazama.ui.BookShelfScreen
import dev.alexjl.samazama.ui.BookShelfViewModel
import dev.alexjl.samazama.ui.HomeRoute
import dev.alexjl.samazama.ui.HomeScreen
import dev.alexjl.samazama.ui.HomeViewModel
import dev.alexjl.samazama.ui.LoginRoute
import dev.alexjl.samazama.ui.LoginScreen
import dev.alexjl.samazama.ui.NavTab
import dev.alexjl.samazama.ui.RankingsRoute
import dev.alexjl.samazama.ui.SearchRoute
import dev.alexjl.samazama.ui.SearchScreen
import dev.alexjl.samazama.ui.SearchViewModel
import dev.alexjl.samazama.ui.SessionStore
import dev.alexjl.samazama.ui.SettingsRoute
import dev.alexjl.samazama.ui.SettingsScreen
import dev.alexjl.samazama.ui.SyncStore
import dev.alexjl.samazama.ui.routeForUrl
import dev.alexjl.samazama.ui.theme.SamazamaTheme

class MainActivity : ComponentActivity() {
    private var link by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionStore.loadIfNeeded()
        SyncStore.load(this)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val context = LocalContext.current
            var themeMode by remember { mutableStateOf(loadThemeMode(context)) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }

            SamazamaTheme(darkTheme = darkTheme) {
                MyApp(
                    themeMode = themeMode,
                    onThemeModeChange = {
                        themeMode = it
                        saveThemeMode(context, it)
                    },
                    link = link,
                    onLinkOpened = { link = null },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val signInRedirect = intent?.data?.let(::parseSignInRedirect)
        if (signInRedirect != null) {
            SyncStore.completeLogIn(this, signInRedirect)
        } else {
            link = intent?.dataString
        }
    }
}

private const val TRANSITION_MILLIS = 200

@Composable
fun MyApp(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    link: String?,
    onLinkOpened: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val currentEntry by navController.currentBackStackEntryAsState()
    val selectedTab = remember(currentEntry) {
        if (currentEntry == null) NavTab.HOME else navController.selectedTab()
    }
    // The rankings and search keep their state for as long as the app is open,
    // rather than only while they are on the back stack.
    val appScope = LocalViewModelStoreOwner.current

    val goBack: () -> Unit = {
        if (navController.previousBackStackEntry != null) navController.popBackStack()
    }
    val goHome = { navController.popBackStack<HomeRoute>(inclusive = false) }
    val openTab = { route: Any ->
        navController.navigate(route) {
            popUpTo<HomeRoute>()
            launchSingleTop = true
        }
    }
    var bookGrid by remember { mutableStateOf(loadBookGrid(context)) }
    val toggleBookGrid = {
        bookGrid = !bookGrid
        saveBookGrid(context, bookGrid)
    }
    val openBook = { id: Int -> navController.navigate(BookRoute(id)) }
    val openAuthor = { name: String -> navController.navigate(AuthorRoute(name)) }
    val openShelf = { userId: Int, shelf: BookShelf ->
        navController.navigate(BookShelfRoute(userId, shelf))
    }

    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        routeForUrl(link)?.let { navController.navigate(it) }
        onLinkOpened()
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            AppNavigationBar(
                selected = selectedTab,
                onSelect = { tab ->
                    when (tab) {
                        NavTab.HOME -> goHome()
                        NavTab.DISCOVER -> openTab(RankingsRoute)
                        NavTab.SEARCH -> openTab(SearchRoute)
                        NavTab.SETTINGS -> openTab(SettingsRoute)
                    }
                }
            )
        },
        // Each screen's top bar handles the status bar itself.
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(TRANSITION_MILLIS)) },
            exitTransition = { fadeOut(tween(TRANSITION_MILLIS)) }
        ) {
            composable<HomeRoute> {
                val homeViewModel = viewModel { HomeViewModel() }
                HomeScreen(
                    loggedIn = SessionStore.loggedIn,
                    shelves = homeViewModel.shelves.mapValues { it.value.result },
                    onShelfClick = { shelf -> SessionStore.profile?.let { openShelf(it.id, shelf) } },
                    onBookClick = openBook,
                    onLogInClick = { navController.navigate(LoginRoute) },
                    onRetryProfile = SessionStore::reload,
                    onRetryShelf = { homeViewModel.shelves.getValue(it).load() },
                    refreshing = SessionStore.refreshing || homeViewModel.refreshing,
                    onRefresh = {
                        SessionStore.refresh()
                        homeViewModel.refresh()
                    }
                )
            }
            composable<RankingsRoute> {
                BookRankingScreen(
                    viewModel = viewModel(viewModelStoreOwner = checkNotNull(appScope)) {
                        BookRankingViewModel(createSavedStateHandle())
                    },
                    onBookClick = { openBook(it.id) },
                    grid = bookGrid,
                    onToggleGrid = toggleBookGrid
                )
            }
            composable<BookShelfRoute> { entry ->
                val route = entry.toRoute<BookShelfRoute>()
                BookShelfScreen(
                    viewModel = viewModel {
                        BookShelfViewModel(route.userId, route.shelf)
                    },
                    onBookClick = { openBook(it.id) },
                    grid = bookGrid,
                    onToggleGrid = toggleBookGrid
                )
            }
            composable<LoginRoute> {
                LoginScreen(
                    onLoggedIn = {
                        SessionStore.reload()
                        goBack()
                    }
                )
            }
            composable<SearchRoute> {
                SearchScreen(
                    viewModel = viewModel(viewModelStoreOwner = checkNotNull(appScope)) {
                        SearchViewModel(createSavedStateHandle())
                    },
                    onBookClick = { openBook(it.id) },
                    grid = bookGrid,
                    onToggleGrid = toggleBookGrid
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    profile = SessionStore.profile,
                    loggedIn = SessionStore.loggedIn?.getOrNull(),
                    loggingOut = SessionStore.loggingOut,
                    logOutFailed = SessionStore.logOutFailed,
                    onLogInClick = { navController.navigate(LoginRoute) },
                    onLogOutClick = SessionStore::logOut,
                    syncLoggedIn = SyncStore.loggedIn,
                    syncLoggingIn = SyncStore.loggingIn,
                    syncLogInFailed = SyncStore.logInFailed,
                    onSyncLogInClick = { SyncStore.logIn(context) },
                    onSyncLogOutClick = { SyncStore.logOut(context) }
                )
            }
            composable<BookRoute> { entry ->
                val route = entry.toRoute<BookRoute>()
                var bookId by rememberSaveable { mutableIntStateOf(route.id) }
                BookDetailsScreen(
                    viewModel = viewModel(key = "book-$bookId") { BookDetailsViewModel(bookId) },
                    onEditionClick = { bookId = it },
                    onAuthorClick = openAuthor
                )
            }
            composable<AuthorRoute> { entry ->
                val route = entry.toRoute<AuthorRoute>()
                AuthorDetailsScreen(
                    viewModel = viewModel { AuthorDetailsViewModel(route.name) },
                    onBookClick = { openBook(it.id) }
                )
            }
        }
    }
}

private fun NavController.selectedTab(): NavTab? = when {
    isOnBackStack<RankingsRoute>() -> NavTab.DISCOVER
    isOnBackStack<SearchRoute>() -> NavTab.SEARCH
    isOnBackStack<SettingsRoute>() -> NavTab.SETTINGS
    currentDestination?.hasRoute<HomeRoute>() == true -> NavTab.HOME
    else -> null
}

private inline fun <reified T : Any> NavController.isOnBackStack(): Boolean =
    try {
        getBackStackEntry<T>()
        true
    } catch (_: IllegalArgumentException) {
        false
    }

@Preview(widthDp = 320)
@Composable
fun MyAppPreview() {
    SamazamaTheme {
        MyApp(
            ThemeMode.SYSTEM,
            onThemeModeChange = {},
            link = null,
            onLinkOpened = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}
