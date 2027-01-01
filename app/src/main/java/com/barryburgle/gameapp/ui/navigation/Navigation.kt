package com.barryburgle.gameapp.ui.navigation

import android.annotation.SuppressLint
import android.content.pm.PackageInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.event.GameEvent
import com.barryburgle.gameapp.event.OutputEvent
import com.barryburgle.gameapp.event.RadarEvent
import com.barryburgle.gameapp.event.StatsEvent
import com.barryburgle.gameapp.event.ToolEvent
import com.barryburgle.gameapp.ui.input.InputScreen
import com.barryburgle.gameapp.ui.input.state.InputState
import com.barryburgle.gameapp.ui.output.OutputScreen
import com.barryburgle.gameapp.ui.output.state.OutputState
import com.barryburgle.gameapp.ui.radar.RadarScreen
import com.barryburgle.gameapp.ui.radar.state.RadarState
import com.barryburgle.gameapp.ui.stats.StatsScreen
import com.barryburgle.gameapp.ui.stats.state.StatsState
import com.barryburgle.gameapp.ui.tool.ToolsScreen
import com.barryburgle.gameapp.ui.tool.isNewerVersion
import com.barryburgle.gameapp.ui.tool.state.ToolsState
import com.barryburgle.gameapp.widget.WidgetIntents

private val NavigationBarContentHeight = 75.dp

@SuppressLint("ComposableDestinationInComposeScope")
@Composable
fun Navigation(
    inputState: InputState,
    outputState: OutputState,
    radarState: RadarState,
    statsState: StatsState,
    toolState: ToolsState,
    inputOnEvent: (GameEvent) -> Unit,
    outputOnEvent: (OutputEvent) -> Unit,
    radarOnEvent: (RadarEvent) -> Unit,
    radarOnGameEvent: (GameEvent) -> Unit,
    statsOnEvent: (StatsEvent) -> Unit,
    toolOnEvent: (ToolEvent) -> Unit,
    deepLinkOpen: String? = null,
    deepLinkLeadId: Long? = null,
    deepLinkEventId: Int = 0,
    onDeepLinkHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val currentDeepLinkOpen = rememberUpdatedState(deepLinkOpen)
    val currentDeepLinkLeadId = rememberUpdatedState(deepLinkLeadId)
    val currentDeepLinkEventId = rememberUpdatedState(deepLinkEventId)
    val currentOnDeepLinkHandled = rememberUpdatedState(onDeepLinkHandled)
    var homeScrollToTopSignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(deepLinkOpen, deepLinkLeadId, deepLinkEventId) {
        when (deepLinkOpen) {
            WidgetIntents.OPEN_HOME -> {
                navController.navigate(Screen.InputScreen.route) {
                    popUpTo(Screen.InputScreen.route) { inclusive = false }
                    launchSingleTop = true
                    restoreState = true
                }
                homeScrollToTopSignal++
                onDeepLinkHandled()
            }
            WidgetIntents.OPEN_LEAD_HISTORY,
            WidgetIntents.OPEN_LEAD_EDIT -> {
                // RadarScreen consumes the deep link once the lead is available, then calls
                // onDeepLinkHandled(). Clearing it here would lose the selected lead.
                navController.navigate(Screen.RadarScreen.route) {
                    launchSingleTop = true
                }
            }
            WidgetIntents.OPEN_STATS -> {
                navController.navigate(Screen.OutputScreen.route) {
                    launchSingleTop = true
                }
                onDeepLinkHandled()
            }
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val packageInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val currentVersion = packageInfo.versionName
    val items = listOf(
        BottomNavigationItem(
            icon = painterResource(R.drawable.home),
            modifier = Modifier.size(22.dp),
            hasNews = false,
            destinationScreen = Screen.InputScreen.route,
            label = "Home"
        ), BottomNavigationItem(
            icon = painterResource(R.drawable.chart),
            modifier = Modifier.size(22.dp),
            hasNews = false,
            destinationScreen = Screen.OutputScreen.route,
            label = "Stats"
        ), BottomNavigationItem(
            icon = painterResource(R.drawable.radar),
            modifier = Modifier.size(22.dp),
            hasNews = false,
            destinationScreen = Screen.RadarScreen.route,
            label = "Radar"
        ), BottomNavigationItem(
            icon = painterResource(R.drawable.badge),
            modifier = Modifier.size(22.dp),
            hasNews = false,
            destinationScreen = Screen.StatsScreen.route,
            label = "Results"
        ), BottomNavigationItem(
            icon = painterResource(R.drawable.settings),
            modifier = Modifier.size(22.dp),
            hasNews = currentVersion != null && isNewerVersion(
                currentVersion, toolState.latestAvailable
            ),
            destinationScreen = Screen.ToolScreen.route,
            label = "Settings"
        )
    )

    val navBarShape = RoundedCornerShape(30.dp)

    Scaffold(
        bottomBar = {
            Surface(
                modifier = Modifier
                    .padding(start = 34.dp, end = 34.dp, bottom = 18.dp)
                    .navigationBarsPadding(),
                shape = navBarShape,
                color = MaterialTheme.colorScheme.primary,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.primary,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier
                        .clip(navBarShape)
                        .fillMaxWidth()
                        .height(NavigationBarContentHeight)
                ) {
                    items.forEach { item ->
                        val isSelected =
                            currentDestination?.hierarchy?.any { it.route == item.destinationScreen } == true
                        val selectedColor =
                            if (isSelected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                        val iconScale = remember(item.destinationScreen) { Animatable(1f) }
                        val coroutineScope = rememberCoroutineScope()
                        NavigationBarItem(
                            selected = isSelected, onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                coroutineScope.launch {
                                    iconScale.animateTo(
                                        1.18f,
                                        animationSpec = tween(90, easing = FastOutSlowInEasing)
                                    )
                                    iconScale.animateTo(
                                        0.92f,
                                        animationSpec = tween(80, easing = FastOutSlowInEasing)
                                    )
                                    iconScale.animateTo(
                                        1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                                if (!isSelected) {
                                    navController.navigate(item.destinationScreen) {
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                } else if (item.destinationScreen == Screen.InputScreen.route) {
                                    homeScrollToTopSignal++
                                }
                            },
                            label = {
                                Text(item.label, color = selectedColor)
                            },
                            icon = {
                                BadgedBox(
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale.value
                                        scaleY = iconScale.value
                                    },
                                    badge = {
                                        if (item.badgeCount != null) {
                                            Badge {
                                                Text(
                                                    text = item.badgeCount.toString()
                                                )
                                            }
                                        } else if (item.hasNews) {
                                            Badge()
                                        }
                                    }) {
                                    Icon(
                                        painter = item.icon,
                                        contentDescription = item.hashCode().toString(),
                                        tint = selectedColor,
                                        modifier = item.modifier
                                    )
                                }
                            })
                    }
                }
            }
        }) { padding ->
        val spaceFromLeft = 16.dp
        val spaceFromTop = 20.dp
        val spaceFromBottom = 80.dp
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = Screen.InputScreen.route) {
            composable(route = Screen.InputScreen.route, enterTransition = {
                screenEnterTransition()
            }, exitTransition = {
                screenExitTransition()
            }) {
                InputScreen(
                    state = inputState,
                    onEvent = inputOnEvent,
                    spaceFromLeft = spaceFromLeft,
                    spaceFromTop = spaceFromTop,
                    spaceFromBottom = spaceFromBottom,
                    bottomBarHeight = padding.calculateBottomPadding(),
                    scrollToTopSignal = homeScrollToTopSignal
                )
            }
            composable(route = Screen.OutputScreen.route, enterTransition = {
                screenEnterTransition()
            }, exitTransition = {
                screenExitTransition()
            }) {
                OutputScreen(
                    state = outputState,
                    onEvent = outputOnEvent,
                    spaceFromLeft = spaceFromLeft,
                    spaceFromTop = spaceFromTop,
                    spaceFromBottom = spaceFromBottom
                )
            }
            composable(route = Screen.RadarScreen.route, enterTransition = {
                screenEnterTransition()
            }, exitTransition = {
                screenExitTransition()
            }) {
                RadarScreen(
                    state = radarState,
                    onEvent = radarOnEvent,
                    onGameEvent = radarOnGameEvent,
                    spaceFromLeft = spaceFromLeft,
                    spaceFromTop = spaceFromTop,
                    spaceFromBottom = spaceFromBottom,
                    bottomBarHeight = padding.calculateBottomPadding(),
                    deepLinkOpen = currentDeepLinkOpen.value,
                    deepLinkLeadId = currentDeepLinkLeadId.value,
                    deepLinkEventId = currentDeepLinkEventId.value,
                    onDeepLinkHandled = currentOnDeepLinkHandled.value
                )
            }
            composable(route = Screen.StatsScreen.route, enterTransition = {
                screenEnterTransition()
            }, exitTransition = {
                screenExitTransition()
            }) {
                StatsScreen(
                    state = statsState,
                    spaceFromLeft = spaceFromLeft,
                    spaceFromTop = spaceFromTop,
                    spaceFromBottom = spaceFromBottom,
                    onEvent = statsOnEvent
                )
            }
            composable(route = Screen.ToolScreen.route, enterTransition = {
                screenEnterTransition()
            }, exitTransition = {
                screenExitTransition()
            }) {
                ToolsScreen(
                    state = toolState,
                    onEvent = toolOnEvent,
                    spaceFromLeft = spaceFromLeft,
                    spaceFromTop = spaceFromTop,
                    spaceFromBottom = spaceFromBottom
                )
            }
            }
        }
    }
}

private fun screenEnterTransition() = slideInHorizontally(
    initialOffsetX = { fullWidth -> fullWidth }, animationSpec = tween(durationMillis = 250)
)

private fun screenExitTransition() =
    slideOutHorizontally(targetOffsetX = { fullWidth -> -fullWidth }) + fadeOut(
        animationSpec = tween(durationMillis = 150)
    )