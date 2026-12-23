package com.repwise.app

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.repwise.app.ui.RepWiseRoot
import com.repwise.app.ui.theme.RepWiseTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels {
        val app = application as RepWiseApp
        viewModelFactory { initializer { MainViewModel(app.repository, app.accounts, app.legal, app.training, app.billing, app.backup, app.partner, app.friends) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash: plain near-black, held until the profile has loaded
        // so the app opens straight onto the right screen (no flicker).
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Follow the phone's (or per-app) language: English, French or Spanish. A language change recreates
        // the activity, so this runs again; the view model then rebuilds today's plan in the new language.
        val chosen = com.repwise.app.ui.theme.LanguagePrefs.get(this)
        if (chosen == "system") {
            com.repwise.app.engine.I18n.setLanguage(resources.configuration.locales[0].language)
            java.util.Locale.setDefault(resources.configuration.locales[0])
        } else {
            com.repwise.app.engine.I18n.setLanguage(chosen)
            java.util.Locale.setDefault(java.util.Locale(chosen))   // dates and numbers match the chosen language
        }
        vm.onLanguageMaybeChanged()
        splash.setKeepOnScreenCondition { vm.profile.value is ProfileLoad.Loading }
        // The system splash is plain near-black; the animated splash (SplashOverlay) takes over at once.
        splash.setOnExitAnimationListener { provider -> provider.remove(); enableEdgeToEdge() }
        com.repwise.app.ui.theme.ThemePrefs.load(this)
        com.repwise.app.ui.theme.WorkoutPrefs.load(this)
        com.repwise.app.engine.Plates.setup = com.repwise.app.ui.PlatePrefs.load(this)
        com.repwise.app.ui.theme.ThemePrefs.systemDark =
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        (application as RepWiseApp).billing.start()
        handleInvite(intent)
        handlePush(intent)
        // The workout on the lock screen: kept up to date while the app runs (also in the background).
        val ctx = applicationContext
        lifecycleScope.launch { vm.workoutNotice.collect { com.repwise.app.notify.WorkoutNotification.update(ctx, it) } }
        lifecycleScope.launch { com.repwise.app.notify.WorkoutNotification.actions.collect { vm.onWorkoutAction(it) } }
        enableEdgeToEdge()
        setContent {
            RepWiseTheme {
                var splashDone by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        androidx.compose.runtime.CompositionLocalProvider(com.repwise.app.ui.LocalSplashUp provides !splashDone) { RepWiseRoot(vm) }
                    }
                    if (!splashDone) com.repwise.app.ui.SplashOverlay { splashDone = true }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleInvite(intent)
        handlePush(intent)
    }

    /** Opened from a "friend is training" notification: show that session. */
    private fun handlePush(intent: android.content.Intent?) {
        val post = intent?.getStringExtra(com.repwise.app.push.Push.EXTRA_POST)
        val user = intent?.getStringExtra(com.repwise.app.push.Push.EXTRA_USER)
        if (post != null || user != null) {
            val comments = intent.getBooleanExtra(com.repwise.app.push.Push.EXTRA_COMMENTS, false)
            intent.removeExtra(com.repwise.app.push.Push.EXTRA_POST); intent.removeExtra(com.repwise.app.push.Push.EXTRA_USER)
            vm.openTarget(post, user, comments)
            return
        }
        val id = intent?.getStringExtra(com.repwise.app.push.Push.EXTRA_SESSION) ?: return
        intent.removeExtra(com.repwise.app.push.Push.EXTRA_SESSION)
        vm.openFriendSession(id)
    }

    /** ironcue://join/CODE, or an ironcue.app/join/?c=CODE link. */
    private fun handleInvite(intent: android.content.Intent?) {
        if (intent?.getStringExtra(com.repwise.app.notify.CommunityCheck.EXTRA_OPEN) == com.repwise.app.notify.CommunityCheck.OPEN_COMMUNITY) vm.requestCommunity()
        val uri = intent?.data ?: return
        val code = when {
            uri.scheme == "ironcue" && uri.host == "join" -> uri.lastPathSegment
            uri.host == "ironcue.app" && uri.path?.startsWith("/join") == true -> uri.getQueryParameter("c")
            else -> null
        }
        if (code != null) vm.setPendingJoinCode(code)
        // Shared routines: ironcue://routine/CODE or ironcue.app/r/?c=CODE.
        val routine = when {
            uri.scheme == "ironcue" && uri.host == "routine" -> uri.lastPathSegment
            uri.host == "ironcue.app" && uri.path?.startsWith("/r") == true -> uri.getQueryParameter("c")
            else -> null
        }
        if (routine != null) vm.setPendingRoutine(routine.uppercase())
    }

    override fun onStart() {
        super.onStart()
        com.repwise.app.telemetry.Telemetry.appOpened()
        com.repwise.app.notify.Notifier.cancelRest(this)
        (application as RepWiseApp).backup.syncSoon()   // bring in changes from other phones
        (application as RepWiseApp).partner.refreshIfStale()
        (application as RepWiseApp).partner.startPolling()
        (application as RepWiseApp).billing.refreshServerPro()
    }

    override fun onStop() {
        (application as RepWiseApp).backup.syncSoon()   // back up what was done in this visit
        (application as RepWiseApp).partner.stopPolling()
        super.onStop()
        // Leaving the app: line up reminders from the latest data, and ping when a running rest ends.
        com.repwise.app.notify.Notifier.scheduleRest(this, vm.restEndsAt.value)
        com.repwise.app.notify.Notifier.refresh(this)
        com.repwise.app.widget.WidgetData.save(this, vm.plan.value, vm.weekGoal.value, vm.activeWorkout.value != null, vm.forgeName(), vm.lastGrooves.value)
        val ctx = applicationContext
        lifecycleScope.launch { com.repwise.app.widget.WidgetData.refresh(ctx) }
    }
}
