package com.irongrid.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.Week
import com.irongrid.app.ui.components.NO_FILE_APP
import com.irongrid.app.ui.screens.training.REST_TIMER_TAG
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

private const val STATUS_BAR_DP = 32
private const val NAVIGATION_BAR_DP = 48

/**
 * Walks through the real app. Run with -Pscreenshots to write an image of every step to
 * app/build/screenshots.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de-rDE-w392dp-h850dp-night-420dpi")
class AppFlowTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val container get() = (rule.activity.application as IronGridApp).container

    private fun shot(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/screenshots/$name.png")
    }

    private fun waitForText(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(label: String) {
        val inBottomBar = hasAnySibling(hasText("Einstellungen") or hasText("Training"))
        rule.onNode(hasText(label) and keyIsDefined(SemanticsProperties.Selected) and inBottomBar).performClick()
        rule.waitForIdle()
    }

    private fun scrollTo(text: String) = rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true))

    private suspend fun exercises() = container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }

    private fun millis(date: LocalDate, hour: Int) =
        date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Twelve weeks with two alternating workouts, the last one yesterday or on Monday. */
    private fun demoData() = runBlocking {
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
                    val item = dao.insertSessionExercise(SessionExerciseEntity(sessionId = session, exerciseId = id(key), orderIndex = index, targetSets = 4))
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

    @Test
    fun firstStart() {
        waitForText("Noch keine Vorlagen")
        shot("01_training_empty")
        rule.onNodeWithText("Verlauf").performClick()
        waitForText("Noch keine Trainings")
        tab("Hypertrophie")
        waitForText("Diese Woche")
        shot("02_hypertrophy_empty")
        scrollTo("Relative Kraft")
        waitForText("Kraft-Index")
        tab("Geräte")
        waitForText("Bankdrücken")
        shot("03_catalog")
    }

    @Test
    fun createTemplate() {
        waitForText("Vorlage erstellen")
        rule.onNodeWithText("Vorlage erstellen").performClick()
        waitForText("Noch keine Übungen")
        rule.onNodeWithContentDescription("Name").performTextReplacement("Push")
        rule.onNodeWithText("Übungen hinzufügen").performClick()
        waitForText("Übungen wählen")
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("brust")
        waitForText("gym80 Brustpresse sitzend")
        rule.onNodeWithText("gym80 Brustpresse sitzend").performClick()
        shot("04_picker")
        rule.onNodeWithText("1 Übung hinzufügen").performClick()
        waitForText("3 × 6–10")
        rule.onNodeWithText("gym80 Brustpresse sitzend").performClick()
        waitForText("Steigerung")
        shot("05_template")
        rule.onNodeWithText("Vorlage speichern").performClick()
        waitForText("Training starten")
        rule.onNodeWithText("Push").assertIsDisplayed()
    }

    @Test
    fun hypertrophyDashboard() {
        demoData()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        shot("10_hypertrophy")
        // Left chest of the front view in the side-by-side layout
        rule.onNodeWithContentDescription("Muskelkarte Vorderseite").performTouchInput {
            down(Offset(width * 0.4f, height * 0.25f))
            up()
        }
        waitForText("Beitragende Übungen")
        shot("11_muscle_sheet")
    }

    @Test
    fun hypertrophyDetails() {
        demoData()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        scrollTo("Alle Muskelgruppen")
        shot("12_muscle_list")
        waitForText("Alle Muskelgruppen")
        scrollTo("Relative Kraft")
        shot("13_strength")
        scrollTo("e1RM pro Übung")
        shot("14_e1rm_list")
    }

    @Test
    fun workout() {
        demoData()
        waitForText("Oberkörper A")
        shot("20_templates")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        waitForText("Zuletzt")
        shot("21_workout_start")
        rule.onAllNodesWithText("übernehmen", substring = true).onFirst().performClick()
        listOf(1, 2, 3).forEach { number ->
            rule.onAllNodes(hasContentDescription("Satz $number Wiederholung mehr")).onFirst().performClick()
            rule.onAllNodes(hasContentDescription("Satz $number abhaken")).onFirst().performClick()
            rule.waitForIdle()
        }
        waitForText("Nächstes Mal")
        waitForText("Pause")
        shot("22_workout_running")
        // The third exercise pushes the second one, which has extra plates, up into view.
        scrollTo("gym80 Rudermaschine sitzend")
        waitForText("+ Extra")
        shot("23_workout_extra")
        rule.onAllNodes(hasContentDescription("Satz 1 abhaken")).onFirst().performClick()
        waitForText("= 100 kg")
        shot("28_workout_extra_done")
        rule.onAllNodesWithText("Aufwärmen").onFirst().performClick()
        waitForText("Aufwärmsätze einfügen")
        shot("24_warmup_sheet")
        rule.onNodeWithText("Aufwärmsätze einfügen").performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("W").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Beenden").performClick()
        waitForText("Training beenden?")
        rule.onNode(hasText("Beenden") and hasAnyAncestor(isDialog())).performClick()
        waitForText("Dauer")
        shot("25_session_detail")
        rule.onNodeWithText("Bankdrücken").performClick()
        waitForText("Schwerster Satz")
        shot("26_chart")
    }

    @Test
    fun plateSheetInWorkout() {
        demoData()
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Scheiben")
        rule.onAllNodesWithText("Scheiben").onFirst().performClick()
        waitForText("Erreichbar")
        shot("27_plate_sheet")
    }

    @Test
    @Config(qualifiers = "+w360dp-h640dp")
    fun smallPhone() {
        demoData()
        waitForText("Oberkörper A")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Zuletzt")
        rule.onAllNodesWithText("übernehmen", substring = true).onFirst().performClick()
        rule.onAllNodes(hasContentDescription("Satz 1 abhaken")).onFirst().performClick()
        waitForText("Skip")
        shot("70_small_workout")
        rule.onNodeWithContentDescription("Zurück").performClick()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        shot("71_small_hypertrophy")
        tab("Geräte")
        rule.onNodeWithText("Rechner").performClick()
        waitForText("Zielgewicht")
        shot("72_small_calculator")
    }

    /** Dispatches real bars and an optional keyboard, neither of which exist under Robolectric. */
    private fun insets(keyboardDp: Int) {
        rule.runOnUiThread {
            val density = rule.activity.resources.displayMetrics.density
            fun px(dp: Int) = (dp * density).toInt()
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px(STATUS_BAR_DP), 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px(NAVIGATION_BAR_DP)))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(keyboardDp)))
                .setVisible(WindowInsetsCompat.Type.ime(), keyboardDp > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, insets)
        }
        rule.waitForIdle()
    }

    @Test
    fun systemBarsAndKeyboard() {
        val screen = rule.onAllNodes(isRoot()).onFirst().getUnclippedBoundsInRoot().bottom
        waitForText("Vorlage erstellen")
        insets(keyboardDp = 0)
        shot("80_insets_tabs")
        assertTrue(rule.onNodeWithText("Einstellungen").getUnclippedBoundsInRoot().bottom <= screen - NAVIGATION_BAR_DP.dp)
        rule.onNodeWithText("Vorlage erstellen").performClick()
        waitForText("Vorlage speichern")
        assertTrue(rule.onNodeWithText("Neue Vorlage").getUnclippedBoundsInRoot().top >= STATUS_BAR_DP.dp)
        val gap = screen - NAVIGATION_BAR_DP.dp - rule.onNodeWithText("Vorlage speichern").getUnclippedBoundsInRoot().bottom
        assertTrue("Gap above the navigation bar: $gap", gap >= 0.dp && gap <= 24.dp)
        insets(keyboardDp = 300)
        shot("81_insets_keyboard")
        val gapWithKeyboard = screen - 300.dp - rule.onNodeWithText("Vorlage speichern").getUnclippedBoundsInRoot().bottom
        assertEquals("The button sits as close to the keyboard as to the bar", gap.value, gapWithKeyboard.value, 1f)
    }

    @Test
    fun missingFileAppIsExplained() {
        shadowOf(rule.activity.application).checkActivities(true)
        waitForText("Noch keine Vorlagen")
        tab("Einstellungen")
        waitForText("Körpergewicht & Profil")
        scrollTo("Daten & Backup")
        listOf("JSON-Backup exportieren", "Backup wiederherstellen", "Workouts als CSV exportieren").forEach { button ->
            ShadowToast.reset()
            rule.onNodeWithText(button).performClick()
            rule.waitForIdle()
            assertEquals(button, NO_FILE_APP, ShadowToast.getTextOfLatestToast())
        }
    }

    @Test
    fun history() {
        demoData()
        waitForText("Oberkörper A")
        rule.onNodeWithText("Verlauf").performClick()
        waitForText("Volumen")
        shot("30_history")
    }

    @Test
    fun calculators() {
        waitForText("Noch keine Vorlagen")
        tab("Geräte")
        rule.onNodeWithText("Rechner").performClick()
        waitForText("Zielgewicht")
        rule.onNodeWithContentDescription("Zielgewicht").performTextReplacement("101,2")
        waitForText("Nicht exakt")
        shot("40_plates")
        rule.onNodeWithText("Steck + Extra").performClick()
        rule.onNodeWithContentDescription("Steckgewicht").performTextReplacement("100")
        rule.onNodeWithText("+2,5").performClick()
        waitForText("102,5 kg")
        shot("41_stack")
        rule.onNodeWithText("e1RM & Ziel").performClick()
        rule.onNodeWithContentDescription("Gewicht").performTextReplacement("100")
        rule.onNodeWithContentDescription("Wiederholungen").performTextReplacement("8")
        waitForText("126,7 kg")
        shot("42_e1rm")
        rule.onNodeWithText("Aufwärmen").performClick()
        rule.onNodeWithContentDescription("Arbeitssatz-Gewicht").performTextReplacement("120")
        waitForText("W4")
        shot("43_warmup")
    }

    @Test
    fun machineSetup() {
        waitForText("Noch keine Vorlagen")
        tab("Geräte")
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("beinpresse")
        waitForText("gym80 Beinpresse 45°")
        rule.onNodeWithText("gym80 Beinpresse 45°").performClick()
        waitForText("Mein Setup")
        rule.onNodeWithContentDescription("Sitzhöhe").performScrollTo().performTextReplacement("4")
        rule.onNodeWithContentDescription("Leergewicht").performScrollTo().performTextReplacement("47,5")
        shot("50_machine")
        rule.onNodeWithText("Speichern").performClick()
        waitForText("Sitz: 4")
        waitForText("leer 47,5 kg")
        shot("51_machine_saved")
    }

    @Test
    fun volumePresets() {
        demoData()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        waitForText("Optimal 10–20")
        rule.onNodeWithText("Standard Hypertrophie").performClick()
        waitForText("Volumen-Preset")
        shot("15_preset_sheet")
        rule.onNodeWithText("Low-Volume / Intensität").performClick()
        waitForText("Optimal 5–10")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        shot("16_hypertrophy_low_volume")
        rule.onAllNodesWithText("Low-Volume / Intensität").onFirst().assertIsDisplayed()

        tab("Einstellungen")
        waitForText("Körpergewicht & Profil")
        scrollTo("Hypertrophie-Einstellungen")
        scrollTo("Rücken")
        rule.onNodeWithText("High-Volume").performScrollTo().performClick()
        rule.waitUntil(5_000) { runBlocking { container.settings.settings.first().volumePreset == VolumePreset.HIGH_VOLUME } }
        shot("63_settings_presets")
    }

    private fun assertEndIsAboveTheTimer(name: String) {
        demoData()
        waitForText("Oberkörper A")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        scrollTo("Übung hinzufügen")
        rule.onAllNodesWithText("Pause ", substring = true).onFirst().performClick()
        waitForText("Skip")
        // Without any scrolling by the user.
        rule.mainClock.advanceTimeBy(1_000)
        shot(name)
        val bar = rule.onNodeWithTag(REST_TIMER_TAG).getUnclippedBoundsInRoot()
        listOf("Übung hinzufügen", "Satz hinzufügen").forEach { button ->
            val nodes = rule.onAllNodesWithText(button)
            val bottom = nodes[nodes.fetchSemanticsNodes().lastIndex].getUnclippedBoundsInRoot().bottom
            assertTrue("$button ends at $bottom, the timer starts at ${bar.top}", bottom <= bar.top)
        }
    }

    @Test
    fun timerNeverCoversTheEndOfTheWorkout() = assertEndIsAboveTheTimer("29_workout_end_with_timer")

    @Test
    @Config(qualifiers = "+w360dp-h640dp")
    fun timerNeverCoversTheEndWithLargeText() {
        RuntimeEnvironment.setFontScale(1.6f)
        rule.activityRule.scenario.recreate()
        assertEndIsAboveTheTimer("73_large_text_with_timer")
    }

    @Test
    fun coreExerciseWithoutWeight() {
        demoData()
        tab("Geräte")
        waitForText("Bankdrücken")
        rule.onNodeWithContentDescription("Eigenes Gerät anlegen").performClick()
        waitForText("Speichern")
        rule.onNodeWithContentDescription("Name").performTextReplacement("Matrix Beinstrecker")
        rule.onAllNodesWithText("Quads").onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Körpergewicht zählt als Last").performScrollTo().assertIsOff()
        rule.onNodeWithText("Kniedominant").assertIsOn()
        shot("52_new_machine_pattern")
        rule.onNodeWithText("Keines").performScrollTo().performClick()
        rule.onNodeWithText("Keines").assertIsOn()
        rule.onNodeWithContentDescription("Name").performScrollTo().performTextReplacement("Decline ab crunch")
        rule.onNodeWithText("Quads · primär").performScrollTo().performClick()
        rule.onNodeWithText("Quads · sekundär").performScrollTo().performClick()
        rule.onAllNodesWithText("Bauch").onFirst().performScrollTo().performClick()
        rule.onAllNodesWithText("Körpergewicht").onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Körpergewicht zählt als Last").performScrollTo().assertIsOff()
        rule.onNodeWithText("Speichern").performClick()
        waitForText("Bankdrücken")

        val crunch = runBlocking {
            val exercise = container.exercises.all.first { all -> all.any { it.name == "Decline ab crunch" } }.first { it.name == "Decline ab crunch" }
            val dao = container.database.workoutDao()
            listOf(9L to 18, 2L to 20).forEach { (ago, reps) ->
                val start = millis(LocalDate.now().minusDays(ago), 12)
                val session = dao.insertSession(SessionEntity(name = "Core", startedAt = start, finishedAt = start + 900_000))
                val item = dao.insertSessionExercise(SessionExerciseEntity(sessionId = session, exerciseId = exercise.id, orderIndex = 0, targetSets = 1))
                dao.insertSets(listOf(SetEntity(sessionExerciseId = item, orderIndex = 0, weightKg = 0.0, reps = reps, rir = 0, completed = true, completedAt = 1)))
            }
            exercise
        }
        assertEquals(false, crunch.usesBodyweightLoad)
        tab("Hypertrophie")
        waitForText("Diese Woche")
        scrollTo("e1RM pro Übung")
        waitForText("gym80 Beinstrecker")
        rule.onAllNodesWithText("Decline ab crunch").assertCountEquals(0)

        tab("Training")
        rule.onNodeWithText("Verlauf").performClick()
        waitForText("Core")
        rule.onAllNodesWithText("Core").onFirst().performClick()
        waitForText("Dauer")
        rule.onNodeWithText("Decline ab crunch").performClick()
        waitForText("Meiste Wdh.")
        shot("31_chart_reps_only")
        assertTrue(rule.onAllNodesWithText("—").fetchSemanticsNodes().size >= 2)
        rule.onAllNodesWithText("e1RM").onFirst().performClick()
        waitForText("Ohne Zusatzgewicht")
    }

    @Test
    fun createExerciseInPicker() {
        demoData()
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        scrollTo("Übung hinzufügen")
        rule.onNodeWithText("Übung hinzufügen").performClick()
        waitForText("Übungen wählen")
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("Panatta Beinbeuger")
        rule.onAllNodesWithText("anlegen", substring = true).onFirst().performClick()
        waitForText("Eigene Übung")
        rule.onNodeWithText("Hüftdominant").performScrollTo().assertIsOn()
        shot("06_create_exercise")
        rule.onNodeWithText("Körpergewicht zählt als Last").performScrollTo().assertIsOff()
        shot("07_create_exercise_end")
    }

    @Test
    fun settings() {
        demoData()
        tab("Einstellungen")
        waitForText("Körpergewicht & Profil")
        shot("60_settings")
        scrollTo("Hypertrophie")
        shot("61_settings_hypertrophy")
        scrollTo("Daten & Backup")
        shot("62_settings_backup")
    }
}
