package com.repwise.app.engine

import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class I18nTest {
    private fun <T> inLang(lang: String, block: () -> T): T {
        I18n.setLanguage(lang)
        try { return block() } finally { I18n.setLanguage("en"); Units.lbs = false }
    }

    private val profile = CoachProfile(Goal.HYPERTROPHY, Experience.BEGINNER, 3, Equipment.FULL_GYM)
    private val library = listOf(
        ExerciseInfo(1, "Barbell Bench Press", Muscle.CHEST, com.repwise.app.model.EquipType.BARBELL, true, 2.5, com.repwise.app.model.Pattern.HORIZONTAL_PUSH),
        ExerciseInfo(2, "Back Squat", Muscle.QUADS, com.repwise.app.model.EquipType.BARBELL, true, 2.5, com.repwise.app.model.Pattern.SQUAT),
        ExerciseInfo(3, "Barbell Row", Muscle.BACK, com.repwise.app.model.EquipType.BARBELL, true, 2.5, com.repwise.app.model.Pattern.HORIZONTAL_PULL),
    )

    @Test fun languageFallsBackToEnglish() {
        I18n.setLanguage("de-DE"); assertEquals("en", I18n.lang)
        I18n.setLanguage("fr-CA"); assertEquals("fr", I18n.lang)
        I18n.setLanguage("es-MX"); assertEquals("es", I18n.lang)
        I18n.setLanguage("en")
    }

    /** The number box in the workout has room for about 5 letters. */
    @Test fun shortRepsFitTheNumberBox() {
        for (l in I18n.supported) inLang(l) { assertTrue(I18n.shortReps.length <= 5) }
        inLang("fr") { assertEquals("rép.", I18n.shortReps) }
    }

    @Test fun frenchPlanNotesAndLabels() = inLang("fr") {
        val plan = ProgressionEngine.generate(profile, library, emptyMap(), now = 0)
        assertTrue(plan.notes.first(), plan.notes.first().startsWith("Première séance"))
        assertEquals("Corps complet", plan.day.label)
        assertEquals("Pectoraux", Muscle.CHEST.label)
        assertEquals("Prendre du muscle", Goal.HYPERTROPHY.label)
        assertTrue(plan.items.first().reason.isNotBlank())
    }

    @Test fun decimalCommaAndGrouping() = inLang("fr") {
        assertEquals("62,5 kg", Units.w(62.5))
        assertEquals("12 340 kg", Units.whole(12340.0))
    }

    @Test fun spanishPlaceholdersFilled() = inLang("es") {
        assertEquals("Nivel 7", tr("Level {0}", 7))
        assertEquals("12.340 kg", Units.whole(12340.0))
    }

    @Test fun exerciseNamesAndHowTosTranslate() = inLang("fr") {
        val fr = tr("Barbell Bench Press")
        assertEquals("Développé couché à la barre", fr)
        assertEquals("Barbell Bench Press", I18n.english(fr))
        val h = ExerciseHowTo.forName(fr)
        assertNotNull(h)
        assertTrue(h!!.setup, h.setup.contains("barre"))
    }

    @Test fun coachAnswersInFrench() = inLang("fr") {
        val a = CoachQA.answer("my shoulder hurts", library, emptyMap(), profile, 0)
        assertTrue(a.text, a.text.contains("professionnel de la santé"))
        assertTrue(CoachQA.starters.first().startsWith("Pourquoi"))
    }

    @Test fun everyStarterGetsARealAnswerInEachLanguage() {
        for (lang in listOf("en", "fr", "es")) inLang(lang) {
            val fallback = tr("I can answer questions about your training from your own logs. Try one of these:")
            for (q in CoachQA.starters + tr("What happens after a break?")) {
                val a = CoachQA.answer(q, library, emptyMap(), profile, 0)
                assertTrue("$lang: '$q' fell through", a.text != fallback)
            }
        }
    }

    @Test fun painIsCaughtInEveryLanguage() {
        for ((lang, q) in listOf("fr" to "j'ai mal à l'épaule", "es" to "me duele la rodilla", "fr" to "douleur au genou", "es" to "tengo dolor")) inLang(lang) {
            val a = CoachQA.answer(q, library, emptyMap(), profile, 0)
            assertTrue("$lang: $q", a.text == tr("I can't assess pain or injuries. Stop the exercise that causes it. If pain is sharp, sudden, spreading, ") +
                tr("comes with numbness, dizziness or chest pain, or doesn't go away, see a health professional. ") +
                tr("You can tap \"Avoid an area\" on the Coach screen to leave out exercises that load it today."))
        }
    }

    @Test fun frenchQuestionFindsTheLift() = inLang("fr") {
        val ex = library.map { it.copy(name = tr(it.name)) }
        assertEquals(1L, CoachQA.findExercise("pourquoi mon développé couché a baissé?", ex, emptyMap())?.id)
    }

    /** Every built-in exercise name translates to a unique phrase, so the app can map it back to English. */
    @Test fun exerciseNamesRoundTrip() {
        for (lang in listOf("fr", "es")) inLang(lang) {
            for (e in com.repwise.app.data.SeedExercises.all) {
                val shown = tr(e.name)
                assertTrue("$lang: $shown", e.name == I18n.english(shown))
            }
        }
    }
}
