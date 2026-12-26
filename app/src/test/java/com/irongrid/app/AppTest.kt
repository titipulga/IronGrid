package com.irongrid.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.Week
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Starts the real app. Run with -Pscreenshots to write an image of every step to app/build/screenshots. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de-rDE-w392dp-h850dp-night-420dpi")
abstract class AppTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    protected val container get() = (rule.activity.application as IronGridApp).container

    protected fun shot(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/screenshots/$name.png")
    }

    protected fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    protected fun tab(label: String) {
        val inBottomBar = hasAnySibling(hasText("Einstellungen") or hasText("Training"))
        rule.onNode(hasText(label) and keyIsDefined(SemanticsProperties.Selected) and inBottomBar).performClick()
        rule.waitForIdle()
    }

    protected fun scrollTo(text: String) = rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true))

    protected suspend fun exercises() = container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }

    protected fun millis(date: LocalDate, hour: Int) =
        date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Twelve weeks with two alternating workouts, the last one yesterday or on Monday. */
    protected fun demoData() = runBlocking {
        val byKey = exercises().associateBy { it.seedKey }
        fun id(key: String) = byKey.getValue(key)!!.id
        val today = LocalDate.now()
        val upper = listOf("std_bench_press" to 95.0, "gym80_lat_pulldown" to 85.0, "gym80_row_seated" to 80.0, "gym80_shoulder_press" to 60.0, "std_cable_lateral_raise" to 12.5, "std_ez_curl" to 35.0)
        val lower = listOf("gym80_leg_press_45" to 220.0, "std_romanian_deadlift" to 110.0, "gym80_leg_extension" to 75.0, "gym80_leg_curl_seated" to 60.0, "gym80_calf_standing" to 100.0)
        container.settings.update { it.copy(sex = Sex.MALE) }
        (0..80 step 4).forEach { container.bodyweights.log(today.minusDays(it.toLong()), 82.0 + (80 - it) * 0.03 + it % 3 * 0.2) }
        for (week in 11 downTo 0) {
            val monday = Week.relative(-week, today).monday
            listOf(0L to upper, 1L to lower).forEach { (day, plan) ->
                val date = monday.plusDays(day)
                if (date.isAfter(today) || date == today) return@forEach
                val dao = container.database.workoutDao()
                val session = dao.insertSession(
                    SessionEntity(name = if (day == 0L) "Oberkörper A" else "Unterkörper A", startedAt = millis(date, 17), finishedAt = millis(date, 18) + 720_000),
                )
                plan.forEachIndexed { index, (key, base) ->
                    val item = dao.insertSessionExercise(
                        SessionExerciseEntity(
                            sessionId = session,
                            exerciseId = id(key),
                            orderIndex = index,
                            targetSets = 4,
                            executionConfig = ExecutionConfig.of(ExecutionOption.NEUTRAL_GRIP, ExecutionOption.GRIP_NORMAL).takeIf { key == "gym80_row_seated" },
                            stretchHoldSec = 2.takeIf { key == "gym80_calf_standing" },
                            contractionHoldSec = 1.takeIf { key == "gym80_row_seated" },
                        ),
                    )
                    val kg = base + ((11 - week) / 2) * if (base < 20) 0.5 else 2.5
                    val extra = if (key == "gym80_lat_pulldown") 2.5 else 0.0
                    dao.insertSets(
                        List(4) {
                            SetEntity(sessionExerciseId = item, orderIndex = it, type = if (it == 0) SetType.WARMUP else SetType.WORKING, weightKg = if (it == 0) kg / 2 else kg, extraKg = if (it == 0) 0.0 else extra, reps = if (index == 0) 10 else 10 - it, rir = if (it == 0) null else 0, completed = true, completedAt = 1)
                        },
                    )
                }
            }
        }
        container.exercises.save(byKey.getValue("gym80_lat_pulldown")!!.copy(seatHeight = "4", pinPosition = "2"))
        listOf("Oberkörper A" to upper, "Unterkörper A" to lower).forEach { (name, plan) ->
            container.templates.save(
                0,
                name,
                plan.map { (key, _) -> TemplateExerciseEntity(templateId = 0, exerciseId = id(key), orderIndex = 0, targetSets = 3, repMin = 6, repMax = 10) },
            )
        }
    }
}
