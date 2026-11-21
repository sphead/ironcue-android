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
        assertEquals("Hoy evito: rodilla", tr("Avoiding my {0} today", "rodilla"))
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
}
