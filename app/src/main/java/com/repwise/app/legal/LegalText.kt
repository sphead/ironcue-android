package com.repwise.app.legal

import com.repwise.app.engine.tr

/**
 * In-app legal and safety text. The Terms and the Privacy Policy come from the website repo (legal_pages.py), so the
 * app and ironcue.app always say the same: run shared/i18n/legal_sync.py, then build.py. A new policy_version there
 * asks people to accept again. Not reviewed by a lawyer yet.
 */
object LegalText {

    const val VERSION = LegalTextIntl.VERSION
    const val MIN_AGE = 18

    const val CONTACT = "support@ironcue.app"
    /** The website page in the app's language (French has its own). */
    val PRIVACY_URL: String get() = if (com.repwise.app.engine.I18n.lang == "fr") "https://ironcue.app/fr/privacy/" else "https://ironcue.app/privacy/"

    // ------------------------------------------------------------------ health & safety (shown first)

    val healthSafetySummary: List<Pair<String, String>> get() = listOf(
        tr("Ironcue is not medical advice.") to
            tr("It's a training log and workout planner. It doesn't diagnose, treat or prevent any condition, and it doesn't replace a doctor, physiotherapist or qualified coach."),
        tr("Check with a doctor first.") to
            tr("Talk to a doctor before starting or changing an exercise program, especially if you have a heart, lung, joint or other health condition, take medication, are pregnant or recently gave birth, have had surgery or an injury, or haven't exercised in a long time."),
        tr("Weights are suggestions, not instructions.") to
            tr("The coach's numbers are estimates from your logs and from general data about other people. They can be wrong. You decide what's safe for you. Start lighter if unsure."),
        tr("Lifting has real risks.") to
            tr("Strength training can cause injury, including strains, joint injury, fractures, and in rare cases serious or fatal events. Use good technique, a safe space, proper equipment, and safety arms or a spotter for heavy barbell lifts."),
        tr("Stop immediately if something feels wrong.") to
            tr("Stop if you feel chest pain or pressure, dizziness, fainting, unusual shortness of breath, an irregular heartbeat, or sharp or worsening pain. In an emergency, call 911 (or your local emergency number)."),
        tr("Ironcue can't assess pain or injuries.") to
            tr("\"Avoid an area today\" only leaves exercises out of one session; it is not treatment or a diagnosis. Pain that is sharp, sudden, spreading, or lasts more than a few days should be checked by a health professional."),
    )

    /** Terms in the phone's language.  */
    val terms: String get() = when (com.repwise.app.engine.I18n.lang) {
        "fr" -> LegalTextIntl.termsFr
        "es" -> LegalTextIntl.termsEs
        else -> LegalTextIntl.termsEn
    }

    val privacy: String get() = when (com.repwise.app.engine.I18n.lang) {
        "fr" -> LegalTextIntl.privacyFr
        "es" -> LegalTextIntl.privacyEs
        else -> LegalTextIntl.privacyEn
    }

    // ------------------------------------------------------------------ health check (pre-participation screening)

    /** Our own wording. Any "yes" → recommend medical clearance before training. */
    /** The same screening as [healthQuestions], as statements for the one-question health check. */
    val healthSigns: List<String> get() = listOf(
        tr("A heart condition or high blood pressure diagnosed by a doctor"),
        tr("Chest pain or pressure at rest, in daily life or when you exercise"),
        tr("Losing balance from dizziness, or fainting, in the last 12 months"),
        tr("Another long-term condition, such as diabetes, lung disease, or a bone or joint condition"),
        tr("Prescription medication for a long-term condition"),
        tr("A current injury or pain, or surgery in the last 6 months"),
        tr("Pregnancy, or giving birth in the last 6 months"),
        tr("A doctor said you should only do medically supervised exercise"),
    )

    val healthQuestions: List<String> get() = listOf(
        tr("Has a doctor ever said you have a heart condition or high blood pressure?"),
        tr("Do you get chest pain or pressure at rest, during daily activities, or when you exercise?"),
        tr("Have you lost balance because of dizziness, or lost consciousness, in the last 12 months?"),
        tr("Have you been diagnosed with another long-term condition (for example diabetes, lung disease, or a condition affecting your bones or joints)?"),
        tr("Do you take prescription medication for a long-term condition?"),
        tr("Do you have a current injury or pain, or have you had surgery in the last 6 months?"),
        tr("Are you pregnant, or have you given birth in the last 6 months?"),
        tr("Has a doctor ever said you should only do medically supervised exercise?"),
    )

    // ------------------------------------------------------------------ in-workout

    val STOP_SIGNS: String get() =
        tr("Stop right away and rest if you feel chest pain or pressure, dizziness or light-headedness, unusual shortness of breath, a racing or irregular heartbeat, nausea, or sharp, sudden or spreading pain. If symptoms don't settle quickly, or chest pain lasts more than a few minutes, call 911 (or your local emergency number).")

    val SPOTTER: String get() = tr("Heavy barbell lift: use safety arms, pins or a spotter.")
}
