package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.LumaFondoViewModel
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LumaFondoTheme

private const val ROUTE_STUDIO = "studio"
private const val ROUTE_FOLDERS = "folders"
private const val ROUTE_RULES = "rules"
private const val ROUTE_SETTINGS = "settings"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab(
        route = ROUTE_STUDIO,
        label = "Estudio",
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_studio"
    ),
    NavTab(
        route = ROUTE_FOLDERS,
        label = "Carpetas",
        selectedIcon = Icons.Rounded.Folder,
        unselectedIcon = Icons.Outlined.Folder,
        testTag = "nav_folders"
    ),
    NavTab(
        route = ROUTE_RULES,
        label = "Reglas",
        selectedIcon = Icons.Rounded.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "nav_rules"
    ),
    NavTab(
        route = ROUTE_SETTINGS,
        label = "Ajustes",
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LumaFondoViewModel = viewModel()
            val appState by viewModel.appState.collectAsStateWithLifecycle()

            LumaFondoTheme(themeMode = appState.settings.themeMode) {
                LumaFondoRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LumaFondoRoot(viewModel: LumaFondoViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val appState by viewModel.appState.collectAsStateWithLifecycle()
    val activeFolderImages by viewModel.activeFolderImages.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_STUDIO

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 2.dp
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_STUDIO) {
                        StudioScreen(
                            studioState = studioState,
                            appState = appState,
                            activeFolderImages = activeFolderImages,
                            onGalleryImagePicked = viewModel::selectGalleryUri,
                            onSelectFolderImage = { uri, title ->
                                viewModel.selectImage(uri, title, null)
                            },
                            onNavigateToFolders = { navigateTo(ROUTE_FOLDERS) },
                            onSelectPreset = viewModel::selectPreset,
                            onUpdateParams = viewModel::updateFilterParams,
                            onResetAdjustments = viewModel::resetAdjustments,
                            onSetTarget = viewModel::setTarget,
                            onSetScaleMode = viewModel::setScaleMode,
                            onSetLockPreview = viewModel::setShowLockPreview,
                            onSetCompareOriginal = viewModel::setCompareOriginal,
                            onApplyWallpaper = viewModel::applyCurrentWallpaper
                        )
                    }
                    composable(ROUTE_FOLDERS) {
                        FoldersScreen(
                            appState = appState,
                            observeFolderImages = viewModel::observeFolderImages,
                            onAddSafFolder = viewModel::addSafFolder,
                            onCreateCollection = viewModel::createCollection,
                            onToggleActiveFolder = viewModel::toggleActiveFolder,
                            onSetSeparateHomeLock = viewModel::setSeparateHomeLockFolders,
                            onToggleHomeFolder = viewModel::toggleHomeFolder,
                            onToggleLockFolder = viewModel::toggleLockFolder,
                            onSelectAllFolders = viewModel::selectAllActiveFolders,
                            onClearActiveFolders = viewModel::clearActiveFolders,
                            onSelectAllForTarget = viewModel::selectAllForTarget,
                            onClearForTarget = viewModel::clearForTarget,
                            onApplyRandomSelection = viewModel::applyRandomFromActiveSelection,
                            onRescanFolder = viewModel::rescanFolder,
                            onRenameFolder = viewModel::renameFolder,
                            onSetFolderSortOrder = viewModel::setFolderSortOrder,
                            onDeleteFolder = viewModel::deleteFolder,
                            onApplyRandomFromFolder = viewModel::applyRandomFromFolder,
                            onOpenImageInStudio = { uri, title, suggested ->
                                viewModel.selectImage(uri, title, suggested)
                                navigateTo(ROUTE_STUDIO)
                            }
                        )
                    }
                    composable(ROUTE_RULES) {
                        RulesScreen(
                            appState = appState,
                            onRefreshLocation = { callback ->
                                viewModel.refreshCurrentLocation(callback)
                            },
                            onPermissionResult = viewModel::refreshLocationPermissionState,
                            onSetZoneOverride = viewModel::setZoneOverride,
                            onSaveZone = viewModel::saveZone,
                            onDeleteZone = viewModel::deleteZone,
                            onSaveRule = viewModel::saveRule,
                            onToggleRule = viewModel::toggleRule,
                            onDeleteRule = viewModel::deleteRule,
                            onRunAutoChangeNow = viewModel::runAutomaticChangeNow
                        )
                    }
                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            appState = appState,
                            onSetAutoRotate = viewModel::setAutoRotate,
                            onSetRotationInterval = viewModel::setRotationIntervalSeconds,
                            onSetOnlyWhileScreenOn = viewModel::setOnlyWhileScreenOn,
                            onSetPowerSaverDisableGps = viewModel::setPowerSaverDisableGps,
                            onSetAvoidRepeat = viewModel::setAvoidRepeat,
                            onSetAutoTimeFilter = viewModel::setAutoTimeFilter,
                            onSetNightDim = viewModel::setNightDim,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetScaleMode = viewModel::setScaleMode,
                            onSetSizeMode = viewModel::setSizeMode,
                            onReapplyHistory = viewModel::reapplyFromHistory,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }
        }
    }
}
