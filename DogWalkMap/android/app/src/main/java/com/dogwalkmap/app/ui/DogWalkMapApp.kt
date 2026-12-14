package com.dogwalkmap.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dogwalkmap.app.AppContainer

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("map", "Map", Icons.Filled.Map),
    Tab("walks", "Walks", Icons.Filled.DirectionsWalk),
    Tab("notes", "Notes", Icons.Filled.PushPin),
    Tab("contacts", "Contacts", Icons.Filled.Contacts),
    Tab("ask", "Ask Claude", Icons.Filled.Pets),
)

@Composable
fun DogWalkMapApp(container: AppContainer) {
    DogWalkTheme {
        val nav = rememberNavController()
        val backStack by nav.currentBackStackEntryAsState()
        val current = backStack?.destination?.route

        fun goTab(route: String) = nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }

        Scaffold(
            bottomBar = {
                if (tabs.any { it.route == current }) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = current == tab.route,
                                onClick = { goTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(nav, startDestination = "map", modifier = Modifier.padding(padding)) {
                composable("map") { MapScreen(container) }
                composable("walks") { WalksScreen(container, onShowOnMap = { goTab("map") }) }
                composable("notes") { NotesScreen(container, onShowOnMap = { goTab("map") }) }
                composable("contacts") {
                    ContactsScreen(
                        container,
                        onEdit = { id -> nav.navigate("contact/$id") },
                        onShowOnMap = { goTab("map") },
                    )
                }
                composable(
                    "contact/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    ContactEditScreen(container, entry.arguments?.getLong("id") ?: 0L, onDone = { nav.popBackStack() })
                }
                composable("ask") { AskClaudeScreen(container, onOpenSettings = { nav.navigate("settings") }) }
                composable("settings") { SettingsScreen(container, onDone = { nav.popBackStack() }) }
            }
        }
    }
}
