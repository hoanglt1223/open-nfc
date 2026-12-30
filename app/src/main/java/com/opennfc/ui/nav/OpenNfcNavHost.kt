package com.opennfc.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.opennfc.R
import com.opennfc.di.AppContainer
import com.opennfc.ui.cards.CardListScreen
import com.opennfc.ui.compare.CompareScreen
import com.opennfc.ui.detail.CardDetailScreen
import com.opennfc.ui.hce.HceScreen
import com.opennfc.ui.hexeditor.HexEditorScreen
import com.opennfc.ui.ndef.NdefScreen
import com.opennfc.ui.scan.ScanScreen
import com.opennfc.ui.settings.SettingsScreen
import com.opennfc.ui.write.WriteScreen

private data class Tab(val route: String, val labelRes: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab(Routes.SCAN, R.string.tab_scan, Icons.Filled.Contactless),
    Tab(Routes.CARDS, R.string.tab_cards, Icons.Filled.CreditCard),
    Tab(Routes.NDEF, R.string.tab_ndef, Icons.Filled.Edit),
    Tab(Routes.HCE, R.string.tab_hce, Icons.Filled.Wifi),
    Tab(Routes.SETTINGS, R.string.tab_settings, Icons.Filled.Settings),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenNfcNavHost(container: AppContainer, nfcAvailable: Boolean) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        topBar = { TopAppBar(title = { Text("open-nfc") }) },
        bottomBar = {
            NavigationBar {
                TABS.forEach { tab ->
                    val selected = backStack?.destination?.hierarchy?.any { it.route == tab.route } == true
                    val label = stringResource(tab.labelRes)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = Routes.SCAN, modifier = Modifier.padding(padding)) {
            composable(Routes.SCAN) { ScanScreen(container, nfcAvailable) }
            composable(Routes.CARDS) {
                CardListScreen(
                    container,
                    onOpenDetail = { navController.navigate(Routes.detail(it)) },
                    onWrite = { navController.navigate(Routes.write(it)) },
                    onCompare = { navController.navigate(Routes.COMPARE) },
                )
            }
            composable(Routes.NDEF) { NdefScreen(container) }
            composable(Routes.COMPARE) { CompareScreen(container) }
            composable(Routes.HCE) { HceScreen(container) }
            composable(Routes.SETTINGS) { SettingsScreen(container) }
            composable(
                Routes.DETAIL,
                arguments = listOf(navArgument("cardId") { type = NavType.LongType }),
            ) { entry ->
                CardDetailScreen(
                    container, entry.arguments!!.getLong("cardId"),
                    onEditDump = { navController.navigate(Routes.hexedit(it)) },
                )
            }
            composable(
                Routes.HEXEDIT,
                arguments = listOf(navArgument("cardId") { type = NavType.LongType }),
            ) { entry ->
                HexEditorScreen(container, entry.arguments!!.getLong("cardId"))
            }
            composable(
                Routes.WRITE,
                arguments = listOf(navArgument("cardId") { type = NavType.LongType }),
            ) { entry ->
                WriteScreen(container, entry.arguments!!.getLong("cardId"))
            }
        }
    }
}
