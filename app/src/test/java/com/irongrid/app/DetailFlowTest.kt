package com.irongrid.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.domain.Week
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Detail anatomy, Wochen-Check, execution and pauses in the real app. */
class DetailFlowTest : AppTest() {
    /** The settings file outlives a single test. */
    @After
    fun resetSettings() = runBlocking { container.settings.update { AppSettings() } }

    private fun lastWeek() {
        demoData()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
    }

    /** Position in the figure of the front, side by side with the back. */
    private fun tapFront(x: Float, y: Float) = rule.onNodeWithContentDescription("Muskelkarte Vorderseite").performTouchInput {
        down(Offset(width * x, height * y))
        up()
    }

    private suspend fun activeExercise(index: Int = 0) =
        container.workouts.session(container.workouts.activeSession.first()!!.id).first()!!.sortedExercises[index]

    @Test
    fun detailMapAndRegionSheet() {
        lastWeek()
        rule.onNodeWithText("Detail (36)").performClick()
        waitForText("Teilmuskeln")
        shot("90_detail_map")
        tapFront(0.4f, 0.235f)
        waitForText("Teilmuskeln & beitragende Übungen")
        shot("91_region_sheet")
        rule.onAllNodesWithText("Bankdrücken").assertCountEquals(3)
        Espresso.pressBack()
        scrollTo("Alle Teilmuskeln")
        shot("92_detail_list")
        rule.onNodeWithContentDescription("Serratus anterior", substring = true).performScrollTo().performClick()
        waitForText("Region Bauch & Rumpf")
        rule.onNodeWithText("Serratus-Press am Kabel", substring = true).performScrollTo()
        shot("93_gap_finder")
    }

    @Test
    fun regionSheetFromTheGroupList() {
        lastWeek()
        scrollTo("Alle Muskelgruppen")
        rule.onNodeWithContentDescription("Latissimus", substring = true).performScrollTo().performClick()
        waitForText("Region Rücken")
        shot("94_region_back")
        rule.onNodeWithText("Trapez / Nacken").performScrollTo().performClick()
        rule.onAllNodesWithText("Lücken-Finder").onFirst().performScrollTo()
        shot("95_region_back_gaps")
    }

    @Test
    fun weekCheck() {
        demoData()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        rule.onNodeWithText("Wochen-Check").performClick()
        waitForText("Gesamt-Status")
        waitForText("Unterversorgte Teilmuskeln")
        shot("96_week_check")
        rule.onNodeWithText("Intensität & Ausführung").performScrollTo()
        rule.onNodeWithText("Dehnung:", substring = true).performScrollTo()
        shot("97_week_check_end")
    }

    @Test
    fun emptyWeekCheck() {
        waitForText("Noch keine Vorlagen")
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithText("Wochen-Check").performClick()
        waitForText("noch keine Arbeitssätze geloggt")
        shot("98_week_check_empty")
    }

    @Test
    fun executionInTheWorkout() {
        demoData()
        waitForText("Oberkörper A")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        shot("A0_execution_collapsed")
        rule.onAllNodesWithText("Ausführung & Pausen").onFirst().performClick()
        waitForText("Fokus-Shift: keiner")
        rule.onNodeWithContentDescription("Bank-/Sitzwinkel: Schräg").performClick()
        waitForText("+Obere Brust")
        rule.onNodeWithContentDescription("Dehnung: 2 s").performClick()
        waitForText("Schräg · 2 s Dehnung")
        shot("A1_execution_open")
        assertEquals(ExecutionConfig.of(ExecutionOption.INCLINE) to 2, runBlocking { activeExercise().item.let { it.executionConfig to it.stretchHoldSec } })

        // One set differs
        rule.onNodeWithText("Satz 2").performClick()
        rule.onNodeWithContentDescription("Bank-/Sitzwinkel: Schräg").assertIsOn()
        rule.onNodeWithContentDescription("Bank-/Sitzwinkel: Flach").performClick()
        waitForText("Nur dieser Satz: Flach · 2 s Dehnung")
        shot("A2_execution_single_set")
        rule.onNodeWithText("Wieder wie alle Sätze").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Nur dieser Satz", substring = true).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Schräg · 2 s Dehnung").performClick()
        rule.onAllNodesWithText("Fokus-Shift", substring = true).assertCountEquals(0)

        // The rowing machine remembers what was used last time.
        scrollTo("gym80 Rudermaschine sitzend")
        waitForText("Neutral · Normal · 1 s Kontraktion")
        shot("A3_execution_remembered")
    }

    @Test
    fun switchedOffInTheSettings() {
        demoData()
        tab("Einstellungen")
        waitForText("Körpergewicht & Profil")
        scrollTo("Dehnung & Kontraktion")
        shot("A4_settings_training")
        rule.onNodeWithText("Dehnung & Kontraktion (Pausen) anzeigen").performScrollTo().assertIsOn().performClick()
        rule.waitUntil(5_000) { runBlocking { !container.settings.settings.first().showHolds } }
        tab("Training")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        rule.onAllNodesWithText("Ausführung").onFirst().performClick()
        waitForText("Fokus-Shift")
        rule.onAllNodesWithText("Dehnung").assertCountEquals(0)
        rule.onNodeWithContentDescription("Zurück").performClick()
        tab("Einstellungen")
        rule.onNodeWithText("Ausführung (Griff / Fußstellung) im Training anzeigen").performScrollTo().performClick()
        rule.waitUntil(5_000) { runBlocking { !container.settings.settings.first().showExecution } }
        tab("Training")
        rule.onNodeWithText("läuft", substring = true).performClick()
        waitForText("Beenden")
        rule.onAllNodesWithText("Ausführung", substring = true).assertCountEquals(0)
    }

    @Test
    fun historyShowsWhatWasSet() {
        demoData()
        waitForText("Oberkörper A")
        rule.onNodeWithText("Verlauf").performClick()
        waitForText("2 s Dehnung")
        shot("A5_history_tags")
        rule.onAllNodesWithText("Oberkörper A").onFirst().performClick()
        waitForText("Dauer")
        scrollTo("gym80 Rudermaschine sitzend")
        waitForText("1 s Kontraktion")
        shot("A6_session_tags")
        rule.onAllNodesWithText("Neutral").assertCountEquals(1)
        rule.onAllNodesWithText("Training gespeichert").assertCountEquals(0)
    }

    @Test
    fun executionInTheTemplate() {
        waitForText("Vorlage erstellen")
        rule.onNodeWithText("Vorlage erstellen").performClick()
        waitForText("Noch keine Übungen")
        rule.onNodeWithContentDescription("Name").performTextReplacement("Pull")
        rule.onNodeWithText("Übungen hinzufügen").performClick()
        waitForText("Übungen wählen")
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("rudermaschine")
        waitForText("gym80 Rudermaschine sitzend")
        rule.onNodeWithText("gym80 Rudermaschine sitzend").performClick()
        rule.onNodeWithText("1 Übung hinzufügen").performClick()
        waitForText("3 × 6–10")
        rule.onNodeWithText("gym80 Rudermaschine sitzend").performClick()
        rule.onNodeWithText("Ausführung & Pausen").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Griffweite: Breit").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Kontraktion: 1 s").performScrollTo().performClick()
        waitForText("+Hintere Schulter")
        shot("A7_template_execution")
        rule.onNodeWithText("Vorlage speichern").performClick()
        waitForText("Training starten")
        // Opening and saving again keeps it.
        val saved = runBlocking { container.templates.all.first().single().sortedExercises.single().item }
        assertEquals(ExecutionConfig.of(ExecutionOption.GRIP_WIDE) to 1, saved.executionConfig to saved.contractionHoldSec)
        rule.onNodeWithText("Training starten").performClick()
        waitForText("Breit · 1 s Kontraktion")
    }

    @Test
    fun customizeSubMuscles() {
        waitForText("Noch keine Vorlagen")
        tab("Geräte")
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("schrägbankpresse")
        waitForText("gym80 Schrägbankpresse")
        rule.onNodeWithText("gym80 Schrägbankpresse").performClick()
        waitForText("Mein Setup")
        rule.onNodeWithText("Teilmuskeln anpassen").performScrollTo()
        shot("A8_sub_muscles")
        rule.onNodeWithText("Teilmuskeln anpassen").performClick()
        waitForText("Tippen wechselt: 1 (primär)")
        rule.onNodeWithText("Serratus anterior").performScrollTo().performClick()
        rule.onNodeWithText("Serratus anterior · 1").performClick()
        rule.onNodeWithText("Serratus anterior · 0,5").assertExists()
        rule.onNodeWithText("Auf Standard zurücksetzen").assertExists()
        shot("A9_sub_muscle_sheet")
        Espresso.pressBack()
        rule.onNodeWithText("Eigene Gewichtung").assertExists()
        rule.onNodeWithText("Speichern").performClick()
        rule.waitUntil(5_000) { runBlocking { container.exercises.all.first().any { it.subMuscleWeights[SubMuscle.SERRATUS] == 0.5 && it.name == "gym80 Schrägbankpresse" } } }
        // An exercise for the serratus alone has no muscle group and still finds its place.
        rule.onNodeWithContentDescription("Übung oder Gerät suchen").performTextReplacement("serratus")
        waitForText("Serratus-Press am Kabel")
        rule.onNodeWithText("Kabelzug · Serratus anterior", substring = true).assertExists()
        rule.onNodeWithText("Serratus-Press am Kabel").performClick()
        waitForText("Mein Setup")
        rule.onAllNodesWithText("sind nötig", substring = true).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "+w360dp-h640dp")
    fun smallPhoneWithLargeText() {
        RuntimeEnvironment.setFontScale(1.5f)
        rule.activityRule.scenario.recreate()
        demoData()
        waitForText("Oberkörper A")
        rule.onAllNodesWithText("Training starten").onFirst().performClick()
        waitForText("Beenden")
        rule.onAllNodesWithText("Ausführung & Pausen").onFirst().performScrollTo().performClick()
        rule.onAllNodesWithContentDescription("Griffweite: Breit").onFirst().performScrollTo()
        shot("B0_small_execution")
        rule.onNodeWithContentDescription("Zurück").performClick()
        tab("Hypertrophie")
        waitForText("Diese Woche")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        rule.onNodeWithText("Detail (36)").performScrollTo().performClick()
        shot("B1_small_detail")
        rule.onNodeWithContentDescription("Muskelkarte Vorderseite").performScrollTo()
        tapFront(0.4f, 0.235f)
        waitForText("Teilmuskeln & beitragende Übungen")
        shot("B2_small_region")
        Espresso.pressBack()
        scrollTo("Wochen-Check")
        rule.onNode(hasText("Wochen-Check") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Gesamt-Status")
        shot("B3_small_week_check")
        assertTrue(rule.onAllNodes(hasContentDescription("Vorherige Woche")).fetchSemanticsNodes().isNotEmpty())
    }

    /** The example data behind docs/preview.png: made up, and only ever in this test. */
    @Test
    fun preview() {
        val plan = listOf(
            Triple("std_bench_press", 5, 105.0), Triple("gym80_lat_pulldown", 4, 85.0), Triple("gym80_row_seated", 4, 80.0),
            Triple("gym80_shoulder_press", 3, 60.0), Triple("std_cable_lateral_raise", 7, 12.5), Triple("std_cable_pushdown", 5, 40.0),
            Triple("std_ez_curl", 4, 35.0), Triple("gym80_leg_press_45", 5, 220.0), Triple("gym80_leg_extension", 6, 75.0),
            Triple("gym80_leg_curl_seated", 5, 60.0), Triple("std_romanian_deadlift", 2, 110.0), Triple("gym80_calf_standing", 7, 100.0),
            Triple("gym80_ab_crunch", 4, 50.0),
        )
        runBlocking {
            val ids = exercises().associate { it.seedKey to it.id }
            val dao = container.database.workoutDao()
            val start = millis(Week.relative(-1).monday, 17)
            val session = dao.insertSession(SessionEntity(name = "Ganzkörper", startedAt = start, finishedAt = start + 4_500_000))
            plan.forEachIndexed { index, (key, count, kg) ->
                val item = dao.insertSessionExercise(
                    SessionExerciseEntity(
                        sessionId = session, exerciseId = ids.getValue(key), orderIndex = index,
                        executionConfig = ExecutionConfig.of(ExecutionOption.NEUTRAL_GRIP, ExecutionOption.GRIP_NORMAL).takeIf { key == "gym80_row_seated" },
                        stretchHoldSec = 2.takeIf { key in listOf("gym80_calf_standing", "gym80_row_seated") },
                    ),
                )
                dao.insertSets(List(count) { SetEntity(sessionExerciseId = item, orderIndex = it, weightKg = kg, reps = 9 - it % 3, rir = it % 4 / 2, completed = true, completedAt = 1) })
            }
            container.templates.save(0, "Zug & Beine", listOf("gym80_row_seated", "gym80_calf_standing").map { TemplateExerciseEntity(templateId = 0, exerciseId = ids.getValue(it), orderIndex = 0) })
            container.settings.applyVolumePreset(VolumePreset.LOW_VOLUME)
        }
        waitForText("Zug & Beine")
        rule.onNodeWithText("Training starten").performClick()
        waitForText("Neutral · Normal · 2 s Dehnung")
        shot("P1_workout")
        rule.onNodeWithContentDescription("Zurück").performClick()
        // Without the bar of the running workout there is room for the whole figure.
        runBlocking { container.workouts.delete(container.workouts.activeSession.first()!!.id) }
        tab("Hypertrophie")
        rule.onNodeWithContentDescription("Vorherige Woche").performClick()
        waitForText("Letzte Woche")
        rule.onNodeWithText("Detail (36)").performScrollTo().performClick()
        scrollTo("Untrainiert")
        shot("P2_detail")
        tapFront(0.4f, 0.235f)
        waitForText("Teilmuskeln & beitragende Übungen")
        shot("P3_region")
        Espresso.pressBack()
        scrollTo("Wochen-Check")
        rule.onNodeWithText("Wochen-Check").performClick()
        waitForText("Gesamt-Status")
        shot("P4_week_check")
    }
}
