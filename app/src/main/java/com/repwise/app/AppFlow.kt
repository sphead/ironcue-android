package com.repwise.app

/** Where the user is in the app lifecycle. Decided only by saved state, so it survives restarts. */
enum class AppStage { LOADING, SIGN_IN, SAFETY, HEALTH_CHECK, DETAILS, MAIN }

/**
 * App lifecycle:
 *   Splash (system) → 1 Sign in → 2 Health & safety (terms, privacy, 18+) → 3 Health check → 4 Your details → Main app.
 * Signing out returns to step 1. "Delete account and all data" returns to step 1 with everything cleared.
 * If the terms change (new version), step 2 is shown again on next launch.
 */
fun stageOf(
    loading: Boolean,
    signedIn: Boolean,
    skippedSignIn: Boolean,
    termsAccepted: Boolean,
    healthDone: Boolean,
    hasProfile: Boolean,
): AppStage = when {
    loading -> AppStage.LOADING
    !signedIn && !skippedSignIn -> AppStage.SIGN_IN
    !termsAccepted -> AppStage.SAFETY
    !healthDone -> AppStage.HEALTH_CHECK
    !hasProfile -> AppStage.DETAILS
    else -> AppStage.MAIN
}
