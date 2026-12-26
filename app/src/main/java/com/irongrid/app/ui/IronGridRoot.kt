package com.irongrid.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.irongrid.app.IronGridApp
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.domain.Format
import com.irongrid.app.timer.RestTimerState
import com.irongrid.app.ui.screens.hypertrophy.HypertrophyScreen
import com.irongrid.app.ui.screens.machines.ExerciseEditScreen
import com.irongrid.app.ui.screens.machines.MachinesScreen
import com.irongrid.app.ui.screens.settings.SettingsScreen
import com.irongrid.app.ui.screens.training.ExerciseChartScreen
import com.irongrid.app.ui.screens.training.SessionDetailScreen
import com.irongrid.app.ui.screens.training.TemplateEditorScreen
import com.irongrid.app.ui.screens.training.TrainingScreen
import com.irongrid.app.ui.screens.training.WorkoutScreen
import com.irongrid.app.ui.screens.training.rememberElapsedSeconds
import com.irongrid.app.ui.screens.training.rememberRemainingMillis
import com.irongrid.app.ui.screens.training.remainingSeconds
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import com.irongrid.app.ui.theme.PillShape

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TRAINING("training", "Training", Icons.Rounded.FitnessCenter),
    HYPERTROPHY("hypertrophy", "Hypertrophie", Icons.Rounded.Accessibility),
    MACHINES("machines", "Geräte", Icons.Rounded.Straighten),
    SETTINGS("settings", "Einstellungen", Icons.Rounded.Settings),
}

private object Routes {
    const val ID = "id"
    const val FINISHED = "finished"
    fun workout(id: Any) = "workout/$id"
    fun template(id: Any) = "template/$id"
    fun session(id: Any, finished: Any = false) = "session/$id?$FINISHED=$finished"
    fun chart(id: Any) = "chart/$id"
    fun exercise(id: Any) = "exercise/$id"
}

@Composable
fun IronGridRoot() {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentTab = Tab.entries.firstOrNull { it.route == entry?.destination?.route }
    val container = (LocalContext.current.applicationContext as IronGridApp).container
    val active by container.workouts.activeSession.collectAsStateWithLifecycle(null)
    val timer by container.restTimer.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = IronColors.Background,
        bottomBar = {
            if (currentTab != null) {
                Column(Modifier.background(IronColors.Background)) {
                    active?.let { session ->
                        RunningWorkoutBar(session, timer) { navController.open(Routes.workout(session.id)) }
                    }
                    BottomBar(currentTab) { navController.openTab(it) }
                }
            }
        },
    ) { padding ->
        // The top bars handle the status bar themselves.
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        // Consumed, so that imePadding() further down does not add the bottom bar a second time.
        Box(Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom)) { AppNavHost(navController) }
    }
}

/** Ignores a second tap while the first navigation is still running. */
private fun NavHostController.open(route: String) {
    navigate(route) { launchSingleTop = true }
}

private fun NavHostController.openTab(tab: Tab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private val idArgument = listOf(navArgument(Routes.ID) { type = NavType.LongType })
private val NavBackStackEntry.entityId: Long get() = requireNotNull(arguments).getLong(Routes.ID)

@Composable
private fun AppNavHost(navController: NavHostController) {
    val back: () -> Unit = { navController.popBackStack() }
    val openChart: (Long) -> Unit = { navController.open(Routes.chart(it)) }
    val placeholder = "{${Routes.ID}}"
    val sessionRoute = Routes.session(placeholder, "{${Routes.FINISHED}}")
    NavHost(navController, startDestination = Tab.TRAINING.route) {
        composable(Tab.TRAINING.route) {
            TrainingScreen(
                onOpenWorkout = { navController.open(Routes.workout(it)) },
                onEditTemplate = { navController.open(Routes.template(it)) },
                onOpenSession = { navController.open(Routes.session(it)) },
            )
        }
        composable(Tab.HYPERTROPHY.route) { HypertrophyScreen(onOpenExercise = openChart) }
        composable(Tab.MACHINES.route) { MachinesScreen(onOpenExercise = { navController.open(Routes.exercise(it)) }) }
        composable(Tab.SETTINGS.route) { SettingsScreen() }

        composable(Routes.workout(placeholder), idArgument) { entry ->
            WorkoutScreen(
                sessionId = entry.entityId,
                onBack = back,
                onFinished = { id ->
                    // Replaces the workout, unless the details are already below it (editing).
                    if (!navController.popBackStack(sessionRoute, inclusive = false)) {
                        navController.navigate(Routes.session(id, finished = true)) { popUpTo(Tab.TRAINING.route) }
                    }
                },
                onOpenChart = openChart,
            )
        }
        composable(Routes.template(placeholder), idArgument) { TemplateEditorScreen(it.entityId, back) }
        composable(sessionRoute, idArgument + navArgument(Routes.FINISHED) { defaultValue = false }) { entry ->
            SessionDetailScreen(
                entry.entityId,
                back,
                onEdit = { navController.open(Routes.workout(it)) },
                onOpenChart = openChart,
                justFinished = entry.arguments?.getBoolean(Routes.FINISHED) == true,
            )
        }
        composable(Routes.chart(placeholder), idArgument) { ExerciseChartScreen(it.entityId, back) }
        composable(Routes.exercise(placeholder), idArgument) { ExerciseEditScreen(it.entityId, back, openChart) }
    }
}

@Composable
private fun RunningWorkoutBar(session: SessionEntity, timer: RestTimerState?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(IronColors.GreenPill)
            .clickable(onClickLabel = "Zum laufenden Training", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${session.name} läuft",
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = IronColors.Green,
            maxLines = 1,
        )
        val text = if (timer != null) "Pause ${Format.clock(remainingSeconds(rememberRemainingMillis(timer)))}"
        else Format.clock(rememberElapsedSeconds(session.startedAt))
        Text(text, style = NumberStyles.Medium, color = IronColors.TextPrimary)
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    HorizontalDivider(color = IronColors.Border)
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 6.dp, horizontal = 4.dp).selectableGroup()) {
        Tab.entries.forEach { tab ->
            val selected = tab == current
            val color = if (selected) IronColors.Green else IronColors.TextMuted
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected, role = Role.Tab) { onSelect(tab) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    Modifier
                        .clip(PillShape)
                        .background(if (selected) IronColors.GreenPill else IronColors.Background)
                        .padding(horizontal = 18.dp, vertical = 5.dp),
                ) { Icon(tab.icon, contentDescription = null, Modifier.size(22.dp), tint = color) }
                Text(tab.label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            }
        }
    }
}
