package org.avmedia.gshockGoogleSync

import com.kyant.backdrop.backdrops.layerBackdrop
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.CAMERA
import android.Manifest.permission.READ_CALENDAR
import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.EntryPointAccessors
import org.avmedia.gshockGoogleSync.di.GShockRepository
import org.avmedia.gshockGoogleSync.di.ApplicationContextEntryPoint
import org.avmedia.gshockGoogleSync.services.InactivityHandler
import org.avmedia.gshockGoogleSync.services.InactivityTimeout
import org.avmedia.gshockGoogleSync.ui.actions.ActionsScreen
import org.avmedia.gshockGoogleSync.ui.alarms.AlarmsScreen
import org.avmedia.gshockGoogleSync.ui.common.AppSnackbar
import org.avmedia.gshockGoogleSync.ui.events.EventsScreen
import org.avmedia.gshockGoogleSync.ui.health.HealthScreen
import org.avmedia.gshockGoogleSync.ui.settings.SettingsScreen
import org.avmedia.gshockGoogleSync.ui.time.TimeScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.NotificationSettingsScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.TideScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchFaceScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.WorkoutActivityScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.WorkoutSettingsListScreen
import org.avmedia.gshockGoogleSync.ui.watchhealth.WatchHealthSettingsScreen
import org.avmedia.gshockapi.ProgressEvents
import org.avmedia.gshockapi.EventAction
import org.avmedia.gshockGoogleSync.voice.VoiceNavigation
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first

private val NAV_SLIDE = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.9f, stiffness = 500f)

private val TAB_ORDER = listOf(Screens.Time.route, Screens.Health.route, Screens.Alarms.route, Screens.Events.route, Screens.Actions.route, Screens.Profile.route)

/** +1 when moving to a tab on the right, -1 to one on the left, 0 when either end is not a tab. */
private fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.tabDirection(): Int {
    val from = TAB_ORDER.indexOf(initialState.destination.route)
    val to = TAB_ORDER.indexOf(targetState.destination.route)
    return if (from < 0 || to < 0 || from == to) 0 else if (to > from) 1 else -1
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomNavigationBarWithPermissions(
    repository: GShockRepository,
    onOpenPlugin: (String) -> Unit = {},
    onOpenWatchList: () -> Unit = {},
    keepsLink: () -> Boolean = { false },
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // A plugin's screen opened from Settings > Plugins comes back to Settings.
    val openPluginFromSettings = { id: String -> MainTabReturn.set(Screens.Settings.route); onOpenPlugin(id) }
    // A plugin turned on from any switch (Settings > Plugins, the Actions tab) that asks for its screen: it opens, and
    // closing it comes back to the tab it was turned on from.
    val pluginsVm: org.avmedia.gshockGoogleSync.plugins.PluginsViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
    LaunchedEffect(pluginsVm) {
        pluginsVm.toOpen.collect { id -> MainTabReturn.set(navController.currentDestination?.route); onOpenPlugin(id) }
    }
    LaunchedEffect(navController) {
        MainTabReturn.take()?.let { route ->
            // The graph is set once the NavHost has composed: its first back stack entry says so.
            navController.currentBackStackEntryFlow.first()
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    val localContext = LocalContext.current.applicationContext
    val appContext = remember {
        EntryPointAccessors.fromApplication(
            localContext,
            ApplicationContextEntryPoint::class.java
        ).getApplicationContext()
    }

    val inactivityHandler = remember {
        InactivityHandler(timeout = (3 * 60).seconds) {
            InactivityTimeout.run(
                keepsLink = keepsLink(),
                goHome = {
                    navController.navigate(Screens.Time.route) {
                        popUpTo(navController.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                },
                disconnect = { repository.disconnect() },
                tellDisconnected = { AppSnackbar(appContext.getString(R.string.disconnected_due_to_inactivity)) },
            )
        }
    }

    DisposableEffect(navController) {
        val subscription = ProgressEvents.subscribe(arrayOf(
            EventAction("NavigateTo") {
                val nav = ProgressEvents.getPayload("NavigateTo") as? VoiceNavigation ?: return@EventAction
                navController.navigate(nav.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        ))
        onDispose { subscription.close() }
    }

    DisposableEffect(Unit) {
        inactivityHandler.startMonitoring()
        onDispose {
            inactivityHandler.stopMonitoring()
        }
    }

    fun Modifier.detectInactivity(handler: InactivityHandler): Modifier {
        return this.pointerInput(Unit) {
            while (true) {
                awaitPointerEventScope {
                    awaitPointerEvent()
                    handler.registerInteraction()
                }
            }
        }
    }

    // Settings opens from the gear on Profile, so Profile stays lit in the bar while it is open.
    val barRoute = if (currentDestination?.route == Screens.Settings.route) Screens.Profile.route else currentDestination?.route
    val navBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .detectInactivity(inactivityHandler),
        bottomBar = {
            if (!org.avmedia.gshockGoogleSync.theme.ThemePrefs.floatingNav) {
            androidx.compose.material3.ShortNavigationBar(
                modifier = Modifier.padding(0.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                BottomNavigationItem().bottomNavigationItems()
                    .forEachIndexed { _, navigationItem ->
                        val isSelected = navigationItem.route == barRoute
                        androidx.compose.material3.ShortNavigationBarItem(
                            selected = isSelected,
                            label = {
                                Text(navigationItem.label)
                            },
                            icon = {
                                org.avmedia.gshockGoogleSync.ui.common.MorphIcon(
                                    if (isSelected) navigationItem.selectedIcon else navigationItem.icon,
                                    navigationItem.label,
                                )
                            },
                            onClick = {
                                navController.navigate(navigationItem.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = androidx.compose.material3.ShortNavigationBarItemDefaults.colors(
                                selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
            }
        
            }
        }
    ) { paddingValues ->
        val floating = org.avmedia.gshockGoogleSync.theme.ThemePrefs.floatingNav
        val navItems = BottomNavigationItem().bottomNavigationItems()
        val onTab = navItems.any { it.route == currentDestination?.route } || currentDestination?.route == Screens.Settings.route
        // Floating bar: the four tabs run full height, beneath the bar. Other screens stop above it.
        val contentPadding = when {
            !floating -> paddingValues
            onTab -> androidx.compose.foundation.layout.PaddingValues(top = paddingValues.calculateTopPadding())
            else -> androidx.compose.foundation.layout.PaddingValues(
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding() + 92.dp,
            )
        }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(
            org.avmedia.gshockGoogleSync.ui.common.LocalBottomInset provides
                (if (floating && onTab) 92.dp + paddingValues.calculateBottomPadding() else 0.dp),
            org.avmedia.gshockGoogleSync.ui.common.LocalNavFloating provides (floating && onTab),
        ) {
        NavHost(
            navController = navController,
            startDestination = Screens.Time.route,
            // 09 Slide direction: a tab further right slides in from the right, a tab to the left from the left;
            // opening a sub-screen slides in from the right, going back slides in from the left.
            enterTransition = { val d = tabDirection().takeIf { it != 0 } ?: 1; androidx.compose.animation.slideInHorizontally(NAV_SLIDE) { it * d / 4 } + androidx.compose.animation.fadeIn(org.avmedia.gshockGoogleSync.ui.common.tw(300, 60)) },
            exitTransition = { val d = tabDirection().takeIf { it != 0 } ?: 1; androidx.compose.animation.slideOutHorizontally(NAV_SLIDE) { -it * d / 4 } + androidx.compose.animation.fadeOut(org.avmedia.gshockGoogleSync.ui.common.tw(180)) },
            popEnterTransition = { val d = tabDirection().takeIf { it != 0 } ?: -1; androidx.compose.animation.slideInHorizontally(NAV_SLIDE) { it * d / 4 } + androidx.compose.animation.fadeIn(org.avmedia.gshockGoogleSync.ui.common.tw(300, 60)) },
            popExitTransition = { val d = tabDirection().takeIf { it != 0 } ?: -1; androidx.compose.animation.slideOutHorizontally(NAV_SLIDE) { -it * d / 4 } + androidx.compose.animation.fadeOut(org.avmedia.gshockGoogleSync.ui.common.tw(180)) },
            modifier = Modifier
                .padding(contentPadding)
                .then(if (floating && org.avmedia.gshockGoogleSync.theme.ThemePrefs.liquidGlass) Modifier.layerBackdrop(navBackdrop) else Modifier)
        ) {
            composable(Screens.Time.route) {
                TimeScreen(onOpenWatchList = onOpenWatchList, onOpenProfile = { navController.navigate(Screens.Profile.route) },
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true; restoreState = true } })
            }
            composable(Screens.Profile.route) {
                org.avmedia.gshockGoogleSync.ui.profile.ProfileScreen(onOpenSettings = { navController.navigate(Screens.Settings.route) })
            }
            composable(Screens.Health.route) {
                HealthScreen(
                    onOpenActivityTracker = { navController.navigate(Screens.ActivityTracker.route) },
                )
            }
            composable(Screens.Alarms.route) {
                AlarmsScreen()
            }
            composable(Screens.Events.route) {
                NavigateWithPermissions(
                    listOf(READ_CALENDAR),
                    navController,
                    destinationScreen = { EventsScreen() },
                    stringResource(
                        R.string.calendar_permission_denied_cannot_access_events,
                    )
                )
            }
            composable(Screens.Actions.route) {

                val permissions = mutableListOf(CAMERA, CALL_PHONE).also {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                        it += WRITE_EXTERNAL_STORAGE
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        it += ACCESS_COARSE_LOCATION
                    }
                }

                NavigateWithPermissions(
                    permissions,
                    navController,
                    destinationScreen = {
                        ActionsScreen(
                            onOpenPluginSetup = openPluginFromSettings,
                        )
                    },
                    stringResource(
                        R.string.required_permissions_denied_cannot_access_actions
                    ),
                )
            }
            composable(Screens.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenPlugins = { navController.navigate(Screens.Plugins.route) },
                    onOpenAbout = { navController.navigate(Screens.About.route) },
                    onOpenWatchFace = { navController.navigate(Screens.WatchFace.route) },
                    onOpenWatchHealth = { navController.navigate(Screens.WatchHealth.route) },
                    onOpenNotifications = { navController.navigate(Screens.NotificationSettings.route) },
                    onOpenWorkouts = { navController.navigate(Screens.WorkoutSettings.route) },
                    onOpenTide = { navController.navigate(Screens.Tide.route) },
                    onOpenMoveControls = { navController.navigate(Screens.MoveControls.route) },
                    onOpenDeveloperLogs = { navController.navigate(Screens.DeveloperLogs.route) },
                    onOpenNotificationStyle = { navController.navigate(Screens.NotificationStyle.route) },
                )
            }
            composable(Screens.Plugins.route) {
                org.avmedia.gshockGoogleSync.plugins.PluginsScreen(onBack = { navController.popBackStack() }, onOpenPlugin = openPluginFromSettings)
            }
            composable(Screens.About.route) {
                org.avmedia.gshockGoogleSync.ui.settings.AboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAppLog = { navController.navigate(Screens.AppLog.route) },
                    onOpenDeveloperLogs = { navController.navigate(Screens.DeveloperLogs.route) },
                )
            }
            composable(Screens.DeveloperLogs.route) {
                org.avmedia.gshockGoogleSync.ui.settings.DeveloperLogScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAppLog = { navController.navigate(Screens.AppLog.route) },
                )
            }
            composable(Screens.WatchFace.route) {
                WatchFaceScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.AppLog.route) {
                org.avmedia.gshockGoogleSync.ui.settings.AppLogScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.Tide.route) {
                TideScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.WatchHealth.route) {
                WatchHealthSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.NotificationStyle.route) {
                org.avmedia.gshockGoogleSync.ui.settings.NotificationCustomizeScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.NotificationSettings.route) {
                NotificationSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.MoveControls.route) {
                org.avmedia.gshockGoogleSync.ui.move.MoveControlsScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.ActivityTracker.route) {
                org.avmedia.gshockGoogleSync.ui.health.FitnessTrackerScreen(onBack = { navController.popBackStack() })
            }
            composable(Screens.WorkoutSettings.route) {
                WorkoutSettingsListScreen(
                    onBack = { navController.popBackStack() },
                    onOpen = { navController.navigate(Screens.WorkoutActivity.route(it)) },
                )
            }
            composable(
                Screens.WorkoutActivity.route,
                arguments = listOf(androidx.navigation.navArgument("activity") { type = androidx.navigation.NavType.IntType }),
            ) { entry ->
                WorkoutActivityScreen(
                    activity = entry.arguments?.getInt("activity") ?: 0,
                    onBack = { navController.popBackStack() },
                )
            }
        }
        }
        if (floating) {
            FloatingNavBar(
                items = navItems,
                selectedRoute = barRoute,
                backdrop = if (org.avmedia.gshockGoogleSync.theme.ThemePrefs.liquidGlass) navBackdrop else null,
                onSelect = { navigationItem ->
                    navController.navigate(navigationItem.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .padding(bottom = paddingValues.calculateBottomPadding()),
            )
        }
        }
    }
}

/** Shows [destinationScreen] once the permissions are granted; otherwise tells why not and goes back to the Time tab. */
@Composable
fun NavigateWithPermissions(
    requiredPermissions: List<String>,
    navController: NavController,
    destinationScreen: @Composable () -> Unit,
    permissionDeniedMessage: String,
) {
    val context = LocalContext.current
    PermissionRequiredScreen(
        requiredPermissions = requiredPermissions,
        onPermissionGranted = { destinationScreen() },
        onPermissionDenied = {
            LaunchedEffect(Unit) {
                android.widget.Toast.makeText(context, permissionDeniedMessage, android.widget.Toast.LENGTH_LONG).show()
                navController.navigate(Screens.Time.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
            }
        },
    )
}

@Composable
fun PermissionRequiredScreen(
    requiredPermissions: List<String>,
    onPermissionGranted: @Composable () -> Unit,
    onPermissionDenied: @Composable () -> Unit
) {
    var permissionGranted by remember { mutableStateOf(false) }
    var permissionChecked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            permissionGranted = permissions.values.all { it }
            permissionChecked = true
        }
    )

    LaunchedEffect(Unit) {
        launcher.launch(requiredPermissions.toTypedArray())
    }

    if (permissionChecked) {
        if (permissionGranted) {
            onPermissionGranted() // Safe to call @Composable here
        } else {
            onPermissionDenied()  // Safe to call @Composable here
        }
    }
}