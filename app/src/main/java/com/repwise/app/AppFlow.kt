package com.repwise.app

/** Where the user is in the app lifecycle. Decided only by saved state, so it survives restarts. */
enum class AppStage { LOADING, SIGN_IN, SAFETY, HEALTH_CHECK, DETAILS, MAIN }

/**
 * App lifecycle:
 *   Splash (system) → 1 Sign in → 2 Health & safety (terms, privacy, 18+) → 3 Health check → 4 Your details → Main app.
 * Signing out returns to step 1. "Delete account and all data" returns to step 1 with everything cleared.
 * If the terms change (new version) for someone who accepted before, they go straight to the app and a
 * prompt there asks them to accept the new version. Only people who never accepted see step 2.
 */
fun stageOf(
    loading: Boolean,
    signedIn: Boolean,
    skippedSignIn: Boolean,
    termsAccepted: Boolean,
    healthDone: Boolean,
    hasProfile: Boolean,
    acceptedBefore: Boolean = false,
): AppStage = when {
    loading -> AppStage.LOADING
    !signedIn && !skippedSignIn -> AppStage.SIGN_IN
    !termsAccepted && !acceptedBefore -> AppStage.SAFETY
    !healthDone -> AppStage.HEALTH_CHECK
    !hasProfile -> AppStage.DETAILS
    else -> AppStage.MAIN
}
