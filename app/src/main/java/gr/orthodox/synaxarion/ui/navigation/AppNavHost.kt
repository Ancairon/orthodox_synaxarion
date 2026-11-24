package gr.orthodox.synaxarion.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.ui.home.HomeScreen
import gr.orthodox.synaxarion.ui.reader.ReaderActivity
import gr.orthodox.synaxarion.ui.search.SearchScreen
import gr.orthodox.synaxarion.ui.settings.SettingsScreen
import kotlin.reflect.KClass

private data class TopLevelDestination(val route: Any, val routeClass: KClass<*>, val icon: ImageVector, val label: Int)

private val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, HomeRoute::class, Icons.Filled.Home, R.string.nav_today),
    TopLevelDestination(SearchRoute, SearchRoute::class, Icons.Filled.Search, R.string.nav_search),
    TopLevelDestination(SettingsRoute, SettingsRoute::class, Icons.Filled.Settings, R.string.nav_settings),
)

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val openEntry: (String) -> Unit = { id -> context.startActivity(ReaderActivity.intent(context, id)) }
    val density = LocalDensity.current
    var bottomInset by remember { mutableStateOf(0.dp) }

    // The themed background behind the NavHost keeps transitions from revealing the window
    // background, which follows the system theme rather than the app theme.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Stock navigation transitions, including the stock predictive back animation.
        NavHost(navController = navController, startDestination = HomeRoute) {
            composable<HomeRoute> { HomeScreen(onOpenEntry = openEntry, bottomInset = bottomInset) }
            composable<SearchRoute> { SearchScreen(onOpenEntry = openEntry, bottomInset = bottomInset) }
            composable<SettingsRoute> { SettingsScreen(bottomInset = bottomInset) }
        }
        // One bar for all tabs, outside the NavHost, so it never cross-fades with the screens.
        BottomBar(
            navController = navController,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomInset = with(density) { it.height.toDp() } },
        )
    }
}

@Composable
private fun BottomBar(navController: NavHostController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // No container band: content scrolls behind the bar. A fade starting above the bar keeps the
    // icons and labels readable while text underneath stays faintly visible.
    val background = MaterialTheme.colorScheme.background
    Column(modifier.fillMaxWidth()) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background.copy(alpha = 0.85f)))),
        )
        NavigationBar(
            modifier = Modifier.background(Brush.verticalGradient(listOf(background.copy(alpha = 0.85f), background))),
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            topLevelDestinations.forEach { item ->
                NavigationBarItem(
                    selected = destination?.hasRoute(item.routeClass) == true,
                    onClick = {
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(item.icon, contentDescription = null) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                    ),
                    label = { Text(stringResource(item.label)) },
                )
            }
        }
    }
}
