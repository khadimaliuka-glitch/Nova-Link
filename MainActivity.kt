package com.novalink.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.novalink.app.ui.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { NovaTheme { Root() } }
    }

    override fun onStart() { super.onStart(); Core.appVisible = true }

    override fun onStop() {
        super.onStop()
        Core.appVisible = false
        // Location is only read while the app is visible.
        LocationHelper.stop()
        Core.liveTargets.value = emptySet()
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun Root() {
    val ctx = LocalContext.current
    var splash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1800); splash = false }
    LaunchedEffect(Unit) { Core.events.collect { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() } }

    Crossfade(splash, label = "splash") { showSplash ->
        if (showSplash) SplashScreen() else AppShell()
    }
}

@Composable
private fun AppShell() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val pairing by Core.pairing.collectAsStateWithLifecycle()
    val tabs = listOf(
        Tab("home", "Home", Icons.Default.Home),
        Tab("nearby", "Nearby", Icons.Default.Search),
        Tab("location", "Location", Icons.Default.LocationOn),
        Tab("status", "Status", Icons.Default.Face),
        Tab("settings", "Settings", Icons.Default.Settings)
    )
    fun go(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Box(Modifier.fillMaxSize().background(N.Bg)) {
        Scaffold(
            containerColor = N.Bg,
            bottomBar = {
                if (route?.startsWith("chat") != true) {
                    NavigationBar(containerColor = N.Card) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = { go(t.route) },
                                icon = { Icon(t.icon, t.label) },
                                label = { Text(t.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = N.Cyan, selectedTextColor = N.Cyan,
                                    indicatorColor = N.Card2, unselectedIconColor = N.Muted, unselectedTextColor = N.Muted
                                )
                            )
                        }
                    }
                }
            }
        ) { inner ->
            Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
                NavHost(nav, startDestination = "home") {
                    composable("home") { HomeScreen(onChat = { nav.navigate("chat/$it") }, onNearby = { go("nearby") }) }
                    composable("nearby") { NearbyScreen() }
                    composable("location") { LocationScreen() }
                    composable("status") { StatusScreen() }
                    composable("settings") { SettingsScreen() }
                    composable("chat/{fp}", arguments = listOf(navArgument("fp") { type = NavType.StringType })) {
                        ChatScreen(it.arguments?.getString("fp").orEmpty(), onBack = { nav.popBackStack() })
                    }
                }
            }
        }
        pairing?.let { PairingScreen(it) }
    }
}
