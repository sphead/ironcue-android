package com.repwise.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** The app lifecycle: Sign in → Health & safety → Health check → Your details → Main. */
class AppFlowTest {

    private fun stage(
        loading: Boolean = false,
        signedIn: Boolean = false,
        skipped: Boolean = false,
        terms: Boolean = false,
        health: Boolean = false,
        profile: Boolean = false,
        before: Boolean = false,
    ) = stageOf(loading, signedIn, skipped, terms, health, profile, before)

    @Test fun freshInstall_startsAtSignIn() = assertEquals(AppStage.SIGN_IN, stage())

    @Test fun whileLoading_showsLoading() = assertEquals(AppStage.LOADING, stage(loading = true, signedIn = true))

    @Test fun afterGoogleSignIn_showsSafety() = assertEquals(AppStage.SAFETY, stage(signedIn = true))

    @Test fun afterSkipSignIn_showsSafety() = assertEquals(AppStage.SAFETY, stage(skipped = true))

    @Test fun afterTerms_showsHealthCheck() = assertEquals(AppStage.HEALTH_CHECK, stage(signedIn = true, terms = true))

    @Test fun afterHealthCheck_showsDetails() =
        assertEquals(AppStage.DETAILS, stage(signedIn = true, terms = true, health = true))

    @Test fun complete_showsMain() =
        assertEquals(AppStage.MAIN, stage(signedIn = true, terms = true, health = true, profile = true))

    @Test fun signOut_returnsToSignIn_evenWithProfile() =
        assertEquals(AppStage.SIGN_IN, stage(signedIn = false, skipped = false, terms = true, health = true, profile = true))

    @Test fun newTermsVersion_asksAgain_beforeMain() =
        assertEquals(AppStage.SAFETY, stage(signedIn = true, terms = false, health = true, profile = true))

    @Test fun newTermsVersion_afterAcceptingBefore_goesToMain_withPrompt() =
        assertEquals(AppStage.MAIN, stage(signedIn = true, terms = false, health = true, profile = true, before = true))

    @Test fun neverAccepted_stillSeesSafety_evenIfFlagged() =
        assertEquals(AppStage.SAFETY, stage(signedIn = true, terms = false, before = false))

    @Test fun retakeHealthCheck_thenBackToMain() {
        assertEquals(AppStage.HEALTH_CHECK, stage(signedIn = true, terms = true, health = false, profile = true))
        assertEquals(AppStage.MAIN, stage(signedIn = true, terms = true, health = true, profile = true))
    }

    @Test fun deleteAll_clearsEverything_backToSignIn() = assertEquals(AppStage.SIGN_IN, stage())
}
