package com.repwise.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import com.repwise.app.engine.tr

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.repwise.app.MainViewModel
import com.repwise.app.ui.theme.brandPage
import com.repwise.app.ShareSummary
import com.repwise.app.AppStage
import com.repwise.app.ProfileLoad
import com.repwise.app.stageOf
import com.repwise.app.data.ProfileEntity
import com.repwise.app.ui.theme.Brand
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import com.repwise.app.ui.theme.Focus

private enum class Tab(val route: String, private val labelEn: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    TRAIN("train", "Train", LifterIcon),
    STATS("stats", "Progress", Icons.Filled.Insights),
    TOGETHER("together", "Community", Icons.Filled.Groups),
    YOU("you", "You", Icons.Filled.Person),
    ;

    /** Read each time so it follows a language change. */
    val label: String get() = tr(labelEn)
}

private const val ROUTE_ACCOUNT = "account"
/** The live workout: full screen, not a tab (Minimize goes back; a bar above the tabs returns to it). */
private const val ROUTE_WORKOUT = "workout"
/** Today's full plan with the coach's changes (time, tired, avoid an area, swaps). */
private const val ROUTE_PLAN = "coach"
private const val ROUTE_PROGRAMS = "programs"
private const val ROUTE_ROUTINES = "routines"
private const val ROUTE_PRIVACY = "privacy"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_NOTIFICATIONS = "notifications"
private const val ROUTE_PROFILE = "profile"

private const val ROUTE_TRAINING_SETTINGS = "training-settings"
private const val ROUTE_PRO = "pro"
private const val ROUTE_HEALTH_CHECK = "health-check"
private const val ROUTE_WORKOUT_DETAIL = "workout/{id}"
private const val ROUTE_BODY = "body"
private const val ROUTE_PLATES = "plates"

@Composable
fun RepWiseRoot(vm: MainViewModel) {
    // Status/navigation bar icons match the theme on every screen (the live workout overrides this below).
    val rootView = LocalView.current
    val rootDark = com.repwise.app.ui.theme.ThemePrefs.isDark
    if (!rootView.isInEditMode) {
        SideEffect {
            val window = (rootView.context as Activity).window
            // The live workout sets its own (it can be dark while the app is light).
            if (!AccountInitial.workoutOwnsBars) {
                WindowCompat.getInsetsController(window, rootView).isAppearanceLightStatusBars = !rootDark
                WindowCompat.getInsetsController(window, rootView).isAppearanceLightNavigationBars = !rootDark
            }
        }
    }
    val load by vm.profile.collectAsStateWithLifecycle()
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    // The initial on every screen's top-right button, same as Home.
    val initial = ((social?.displayName ?: (load as? com.repwise.app.ProfileLoad.Ready)?.profile?.displayName)
        ?.trim()?.firstOrNull()?.uppercaseChar()?.toString()) ?: "?"
    SideEffect { AccountInitial.letter = initial }
    val account by vm.account.collectAsStateWithLifecycle()
    val authMessage by vm.authMessage.collectAsStateWithLifecycle()
    val signingIn by vm.signingIn.collectAsStateWithLifecycle()
    val loginSkipped by vm.loginSkipped.collectAsStateWithLifecycle()
    val termsAccepted by vm.termsAccepted.collectAsStateWithLifecycle()
    val termsBefore by vm.termsAcceptedBefore.collectAsStateWithLifecycle()
    val healthDone by vm.healthCheckDone.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val safeArea = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    val profile = (load as? ProfileLoad.Ready)?.profile

    val stage = stageOf(
        loading = load is ProfileLoad.Loading,
        signedIn = account != null,
        skippedSignIn = loginSkipped,
        termsAccepted = termsAccepted,
        healthDone = healthDone,
        hasProfile = profile != null,
        acceptedBefore = termsBefore,
    )

    // Signed in for the first time on this phone: ask before anything is backed up (never in the middle of a workout).
    val askBackup by vm.backupQuestion.collectAsStateWithLifecycle()
    val training by vm.activeWorkout.collectAsStateWithLifecycle()
    if (askBackup && training == null && account != null && stage in setOf(AppStage.HEALTH_CHECK, AppStage.DETAILS, AppStage.MAIN)) {
        BackupChoiceScreen(onAnswer = { vm.setBackupEnabled(it) }, modifier = Modifier.brandPage().then(safeArea))
        return
    }

    when (stage) {
        AppStage.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        AppStage.SIGN_IN -> WelcomeScreen(
            message = authMessage,
            onGoogle = { vm.signInWithGoogle(context) },
            onSkip = { vm.skipLogin() },
            modifier = safeArea,
            signingIn = signingIn,
        )
        AppStage.SAFETY -> ConsentScreen(onAccept = { vm.acceptTerms() }, onBack = { vm.backToSignIn(context) }, modifier = Modifier.brandPage().then(safeArea))
        // New user: the three questions (the health check is the last one). Retaking it later: the old screen.
        AppStage.HEALTH_CHECK -> if (profile == null) {
            QuickSetup(onDone = { answers, clearance -> vm.setQuickAnswers(answers); vm.completeHealthCheck(clearance) }, modifier = Modifier.brandPage().then(safeArea))
        } else {
            SetupFrame(2, tr("Health check"), safeArea) { m -> HealthCheckScreen(onDone = { vm.completeHealthCheck(it) }, modifier = m) }
        }
        AppStage.DETAILS -> {
            // Returning on a new or reinstalled phone: restore setup answers from the backup instead of asking again.
            val looking by vm.lookingForBackup.collectAsStateWithLifecycle()
            var gaveUp by remember { mutableStateOf(false) }
            var importOffered by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            val quick by vm.quickAnswers.collectAsStateWithLifecycle()
            LaunchedEffect(looking) { if (looking) { kotlinx.coroutines.delay(12_000); gaveUp = true } }
            if (looking && !gaveUp) {
                Column(safeArea.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(tr("Looking for your backup…"), Modifier.padding(top = 16.dp), color = Brand.Muted)
                }
            } else if (quick != null) {
                // Answered the three questions: save with sensible defaults (all editable in You → Training).
                LaunchedEffect(quick) { vm.saveQuickProfile(quick!!, account?.name) }
                Box(safeArea.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (!importOffered) {
                SetupFrame(3, tr("Your history"), safeArea) { m -> ImportOffer(vm, onContinue = { importOffered = true }, modifier = m) }
            } else {
                SetupFrame(4, tr("About you"), safeArea) { m ->
                    OnboardingDetails(suggestedName = account?.name, onSave = { vm.saveProfile(it) }, modifier = m)
                }
            }
        }
        AppStage.MAIN -> MainScaffold(vm, profile!!)
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(vm: MainViewModel, profile: ProfileEntity) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val useLbs by vm.useLbs.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val authMessage by vm.authMessage.collectAsStateWithLifecycle()
    val backupStatus by vm.backupStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The live workout uses the dark "focus mode"; everything else is light.
    val focusMode = route == ROUTE_WORKOUT && active != null
    val goToWorkout = { nav.navigate(ROUTE_WORKOUT) { launchSingleTop = true } }
    var showInvite by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf(false) }
    val showTabs = route in Tab.entries.map { it.route }
    // An invite link was opened: go to Together, where the join prompt waits.
    val pendingJoin = vm.partnerState.collectAsStateWithLifecycle().value.pendingCode
    LaunchedEffect(route) { vm.setTogetherVisible(route == Tab.TOGETHER.route) }
    LaunchedEffect(pendingJoin) { if (pendingJoin != null) nav.switchTab(Tab.TOGETHER.route) }
    val openCommunity by vm.openCommunity.collectAsStateWithLifecycle()
    LaunchedEffect(openCommunity) { if (openCommunity > 0) nav.switchTab(Tab.TOGETHER.route) }
    // The bell on every main screen: unread count, and it opens Activity (in Community).
    val unseenActivity by vm.activityUnseen.collectAsStateWithLifecycle()
    SideEffect { ActivityBell.unseen = unseenActivity; ActivityBell.signedIn = account != null; ActivityBell.open = { vm.requestCommunity() } }
    // Live banners: check for new activity every 30 seconds (push does the real-time part) while the app is open.
    val socialNow by vm.socialProfile.collectAsStateWithLifecycle()
    LaunchedEffect(socialNow?.username) { while (true) { vm.pollActivity(); kotlinx.coroutines.delay(30_000) } }
    val openSearch by vm.openSearch.collectAsStateWithLifecycle()
    LaunchedEffect(openSearch) { if (openSearch > 0) nav.switchTab(Tab.TOGETHER.route) }

    val view = LocalView.current
    val themeDark = com.repwise.app.ui.theme.ThemePrefs.isDark
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val lightBars = !focusMode && !themeDark
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightBars
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = lightBars
        }
    }

    val barScroll = remember { TabBarScroll() }
    val onTab = Tab.entries.any { it.route == route }
    LaunchedEffect(route) { barScroll.compact = false }
    val noMotion = motionOff()
    LaunchedEffect(route) { vm.checkDeleted() }
    Box(Modifier.fillMaxSize().noteTouches().background(if (focusMode) Focus.Bg else Brand.Page).tabGlow(onTab && !focusMode, Brand.Blue)) {
    Scaffold(
        modifier = if (focusMode) Modifier else Modifier.brandPage(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        bottomBar = {
            if (showTabs) Column {
                // On Home: the running workout as a bubble, and the bin you have to hold.
                if (route == Tab.HOME.route) WorkoutBubbles(vm, goToWorkout)
                FloatingTabBar(
                    tabs = Tab.entries.map { tab ->
                        BarTab(
                            key = tab.route,
                            label = tab.label,
                            icon = tab.icon,
                            selected = route == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            lift = false,
                            initial = if (tab == Tab.YOU) AccountInitial.letter else null,
                            // Long press: quick actions for that tab.
                            shortcuts = when (tab) {
                                Tab.TRAIN -> listOfNotNull(
                                    if (active == null) tr("Start today's workout") to { vm.startPlannedWorkout(goToWorkout) } else tr("Resume workout") to goToWorkout,
                                    if (active == null) tr("Empty workout") to { vm.startEmptyWorkout(); goToWorkout() } else null,
                                    tr("My routines") to { nav.navigate(ROUTE_ROUTINES) },
                                )
                                Tab.STATS -> listOf(
                                    tr("History") to { nav.switchTab(Tab.STATS.route); nav.navigate(ProgressRoutes.HISTORY) },
                                    tr("Muscle balance") to { nav.switchTab(Tab.STATS.route); nav.navigate(ProgressRoutes.MUSCLES) },
                                )
                                Tab.TOGETHER -> listOf(tr("Find people") to { vm.openCommunitySearch() })
                                Tab.YOU -> listOf(tr("Settings") to { nav.switchTab(Tab.YOU.route); nav.navigate(ROUTE_SETTINGS) })
                                else -> emptyList()
                            },
                        )
                    },
                    compact = barScroll.compact,
                    card = Brand.Card,
                    line = Brand.Line,
                    accent = Brand.Link,
                    muted = Brand.Muted,
                    selectedBg = Brand.BlueSoft,
                )
            }
        },
    ) { padding ->
        NavHost(
            nav, startDestination = Tab.HOME.route,
            modifier = Modifier.padding(padding).nestedScroll(barScroll),
            // Screens rise in a little as they open. Off with Reduce Motion.
            enterTransition = { if (noMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(260)) { it / 30 } },
            exitTransition = { if (noMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(if (targetState.destination.route == ROUTE_WORKOUT) 430 else 120)) },
            popEnterTransition = { if (noMotion) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) },
            popExitTransition = { if (noMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
        ) {
            composable(Tab.HOME.route) {
                key(useLbs) {
                    HomeScreen(
                        vm = vm,
                        onGoToWorkout = goToWorkout,
                        onOpenPlan = { nav.navigate(ROUTE_PLAN) },
                        onOpenYou = { nav.switchTab(Tab.YOU.route) },
                        onOpenCommunity = { nav.switchTab(Tab.TOGETHER.route) },
                        onOpenPro = { nav.navigate(ROUTE_PRO) },
                        onOpenPrograms = { nav.navigate(ROUTE_PROGRAMS) },
                        onOpenRoutines = { nav.navigate(ROUTE_ROUTINES) },
                        onOpenBalance = { nav.switchTab(Tab.STATS.route); nav.navigate(ProgressRoutes.MUSCLES) },
                    )
                }
            }
            composable(ROUTE_PLAN) {
                key(useLbs) {
                    CoachScreen(
                        vm = vm,
                        onGoToWorkout = goToWorkout,
                        onOpenAccount = { nav.switchTab(Tab.YOU.route) },
                        onOpenPro = { nav.navigate(ROUTE_PRO) },
                        onOpenPrograms = { nav.navigate(ROUTE_PROGRAMS) },
                        onBack = { nav.popBackStack() },
                    )
                }
            }
            composable(Tab.TRAIN.route) {
                key(useLbs) {
                    TrainScreen(
                        vm,
                        onGoToWorkout = goToWorkout,
                        onOpenPrograms = { nav.navigate(ROUTE_PROGRAMS) },
                        onOpenRoutines = { nav.navigate(ROUTE_ROUTINES) },
                        onOpenPro = { nav.navigate(ROUTE_PRO) },
                        onOpenWorkout = { nav.navigate("workout/$it") },
                    )
                }
            }
            composable(ROUTE_PROGRAMS) {
                ProgramsScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }, onStarted = { nav.switchTab(Tab.HOME.route) }, single = true)
            }
            composable(ROUTE_ROUTINES) {
                ProgramsScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }, onStarted = goToWorkout, startOnRoutines = true, single = true)
            }
            composable(
                ROUTE_WORKOUT,
                enterTransition = { androidx.compose.animation.EnterTransition.None }, popEnterTransition = { androidx.compose.animation.EnterTransition.None },
                exitTransition = { androidx.compose.animation.ExitTransition.None }, popExitTransition = { androidx.compose.animation.ExitTransition.None },
            ) {
                OutOfButton(running = active != null) {
                // key(useLbs): every number on screen re-renders in the new unit instantly
                key(useLbs) {
                    WorkoutScreen(
                        vm = vm,
                        onFinished = { nav.popBackStack(ROUTE_WORKOUT, inclusive = true); nav.switchTab(Tab.STATS.route) },
                        onGoToCoach = { nav.switchTab(Tab.HOME.route) },
                        onOpenAccount = { nav.switchTab(Tab.YOU.route) },
                        // Back to Home, where the workout waits as a bubble.
                        onMinimize = { if (!nav.popBackStack(Tab.HOME.route, inclusive = false)) nav.switchTab(Tab.HOME.route) },
                    )
                }
                }
            }
            composable(Tab.YOU.route) {
                YouScreen(
                    vm,
                    onBadges = { nav.switchTab(Tab.STATS.route); nav.navigate(ProgressRoutes.BADGES) },
                    onProfile = { if (account != null) nav.navigate(ROUTE_PROFILE) else nav.navigate(ROUTE_TRAINING_SETTINGS) },
                    onSettings = { nav.navigate(ROUTE_SETTINGS) },
                    onGoToWorkout = { nav.switchTab(Tab.HOME.route) },
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onTraining = { nav.navigate(ROUTE_TRAINING_SETTINGS) },
                    onNotifications = { nav.navigate(ROUTE_NOTIFICATIONS) },
                    onPrivacy = { nav.navigate(ROUTE_PRIVACY) },
                    onPro = { nav.navigate(ROUTE_PRO) },
                    onLook = { nav.navigate("$ROUTE_ACCOUNT?s=look") },
                    onInvite = { showInvite = true },
                    onData = { nav.navigate("$ROUTE_ACCOUNT?s=data") },
                    onHealth = { nav.navigate("$ROUTE_ACCOUNT?s=health") },
                    onHelp = { nav.navigate("$ROUTE_ACCOUNT?s=help") },
                    onAccount = { nav.navigate("$ROUTE_ACCOUNT?s=account") },
                    onPlates = { nav.navigate(ROUTE_PLATES) },
                )
            }
            composable(ROUTE_PROFILE) { ProfileEditor(vm, asPage = true) { nav.popBackStack() } }
            composable(ROUTE_PRIVACY) { PrivacyScreen(vm, onBack = { nav.popBackStack() }, onSetUpProfile = { editingProfile = true }) }
            composable(ROUTE_NOTIFICATIONS) { NotificationsScreen(vm, onBack = { nav.popBackStack() }) }
            composable(Tab.STATS.route) {
                key(useLbs) {
                    ProgressHome(
                        vm,
                        onOpen = { nav.navigate(it) },
                        onOpenBody = { nav.navigate(ROUTE_BODY) },
                        onOpenWorkout = { nav.navigate("workout/$it") },
                        onOpenAccount = { nav.switchTab(Tab.YOU.route) },
                        onStart = { if (active != null) goToWorkout() else vm.startPlannedWorkout(goToWorkout) },
                    )
                }
            }
            composable(ProgressRoutes.STRENGTH) { key(useLbs) { ProgressStrengthScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }) } }
            composable(ProgressRoutes.MUSCLES) { ProgressMusclesScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }, onOpenDetails = { nav.navigate(ProgressRoutes.MUSCLE_DETAILS) }) }
            composable(ProgressRoutes.MUSCLE_DETAILS) { MuscleDetailsScreen(vm, onBack = { nav.popBackStack() }) }
            composable(ProgressRoutes.RECORDS) {
                key(useLbs) {
                    ProgressRecordsScreen(vm, onBack = { nav.popBackStack() }, onOpenWorkout = { nav.navigate("workout/$it") }, onOpenBadges = { nav.navigate(ProgressRoutes.BADGES) })
                }
            }
            composable(ProgressRoutes.GOALS) { key(useLbs) { ProgressGoalsScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }) } }
            composable(ProgressRoutes.EXPLORE, arguments = listOf(androidx.navigation.navArgument("g") { type = androidx.navigation.NavType.StringType; defaultValue = "" })) { e ->
                MusclesExplorerScreen(vm, e.arguments?.getString("g")?.takeIf { it in com.repwise.app.engine.BodyMaps.groups }, onBack = { nav.popBackStack() })
            }
            composable(ProgressRoutes.RECOVERY) { RecoveryScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }, onOpenMuscle = { nav.navigate(ProgressRoutes.explore(it)) }) }
            composable(ProgressRoutes.MONTH) { MonthHeatScreen(vm, onBack = { nav.popBackStack() }, onOpenPro = { nav.navigate(ROUTE_PRO) }) }
            composable(ProgressRoutes.SHARE_WEEK) { key(useLbs) { ShareWeekScreen(vm, onBack = { nav.popBackStack() }) } }
            composable(ProgressRoutes.BADGES) { key(useLbs) { ProgressBadgesScreen(vm, onBack = { nav.popBackStack() }) } }
            composable(ProgressRoutes.HISTORY) { key(useLbs) { ProgressHistoryScreen(vm, onBack = { nav.popBackStack() }, onOpenWorkout = { nav.navigate("workout/$it") }) } }
            composable(ROUTE_BODY) { key(useLbs) { BodyScreen(vm, onBack = { nav.popBackStack() }) } }
            composable(ROUTE_PLATES) { key(useLbs) { PlateCalculatorScreen(onBack = { nav.popBackStack() }) } }
            composable(ROUTE_PRO) { ProScreen(vm, onBack = { nav.popBackStack() }) }
            composable(Tab.TOGETHER.route) {
                CommunityTab(
                    vm,
                    onSignIn = { vm.signInWithGoogle(context) },
                    onGoToWorkout = goToWorkout,
                    onPro = { nav.navigate(ROUTE_PRO) },
                    onOpenPrograms = { nav.navigate(ROUTE_PROGRAMS) },
                    onOpenAccount = { nav.switchTab(Tab.YOU.route) },
                )
            }
            composable(ROUTE_HEALTH_CHECK) {
                val lastAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()
                HealthCheckScreen(
                    onDone = { vm.completeHealthCheck(it); nav.popBackStack() },
                    onCancel = { nav.popBackStack() },
                    lastClearanceAdvised = lastAdvised,
                )
            }
            composable(ROUTE_WORKOUT_DETAIL) { entry ->
                val id = entry.arguments?.getString("id")?.toLongOrNull() ?: -1L
                key(useLbs) { WorkoutDetailScreen(vm, id, onStart = goToWorkout, onBack = { nav.popBackStack() }) }
            }
            composable("$ROUTE_ACCOUNT?s={s}", arguments = listOf(androidx.navigation.navArgument("s") { defaultValue = "all" })) { e ->
                val hasSamples by vm.hasSampleWorkouts.collectAsStateWithLifecycle()
                val isPro by vm.testPro.collectAsStateWithLifecycle()
                val inviteInfo by vm.invite.collectAsStateWithLifecycle()
                AccountScreen(
                    testTools = com.repwise.app.BuildConfig.TEST_TOOLS,
                    hasSampleWorkouts = hasSamples,
                    onAddSampleWorkouts = { done -> vm.addSampleWorkouts(done) },
                    onRemoveSampleWorkouts = { vm.removeSampleWorkouts() },
                    pro = isPro,
                    onSetPro = { vm.setPro(it) },
                    profile = profile,
                    account = account,
                    useLbs = useLbs,
                    authMessage = authMessage,
                    onBack = { nav.popBackStack() },
                    onToggleUnits = { vm.toggleUnits() },
                    onSignIn = { vm.signInWithGoogle(context) },
                    onSignOut = { vm.signOut(context) },
                    onSignOutOthers = { vm.signOutOthers(context) },
                    backup = backupStatus,
                    onBackupEnabled = { vm.setBackupEnabled(it) },
                    onBackupNow = { vm.backupNow() },
                    onRetakeHealthCheck = { nav.navigate(ROUTE_HEALTH_CHECK) },
                    onDeleteAll = { vm.deleteAllData(context) },
                    onOpenPro = { nav.navigate(ROUTE_PRO) },
                    cardio = { CardioRows(vm) },
                    onExportCsv = { onReady -> vm.exportCsv(onReady) },
                    onImportCsv = rememberCsvImport(vm),
                    joinExercises = joinExercisesRow(vm),
                    section = AccountSection.of(e.arguments?.getString("s")),
                )
            }
            composable(ROUTE_TRAINING_SETTINGS) {
                TrainingSettingsScreen(profile, vm.programView.collectAsStateWithLifecycle().value?.program, onSave = { vm.saveProfile(it); nav.popBackStack() }, onBack = { nav.popBackStack() })
            }
        }
    }
    // Live banners for new activity (approved Dec 19): slide down over any screen, not over the live workout.
    if (!focusMode) ActivityBanner(vm)
    OpenTargetHost(vm, onGoToWorkout = {})
    if (route == ROUTE_WORKOUT) RecordBurst(vm)
    // Emoji reactions from your crew float up over whatever screen you're on.
    LiveReactionsOverlay(vm)
    if (showInvite) InviteDialog(vm, onDismiss = { showInvite = false })
    if (editingProfile) ProfileEditor(vm) { editingProfile = false }
    // New terms for someone who accepted before: ask here, not by restarting setup.
    // Hidden only while they're in settings to export or delete their data instead.
    val termsOk by vm.termsAccepted.collectAsStateWithLifecycle()
    // Not on top of the opening animation (a moment after Home is there), and never during a workout.
    val splashUp = LocalSplashUp.current
    var atHome by remember { mutableStateOf(false) }
    LaunchedEffect(splashUp) { if (!splashUp) { kotlinx.coroutines.delay(700); atHome = true } }
    if (!termsOk && atHome && !focusMode && route?.startsWith(ROUTE_ACCOUNT) != true) {
        TermsUpdateDialog(onAccept = { vm.acceptTerms() }, onManageData = { nav.navigate(ROUTE_ACCOUNT) })
    }
    val friendsOpen by vm.friendsOpen.collectAsStateWithLifecycle()
    if (friendsOpen) FriendsScreen(vm, onDismiss = { vm.showFriends(false) }, onGoToWorkout = goToWorkout)
    val requestsOpen by vm.requestsOpen.collectAsStateWithLifecycle()
    if (requestsOpen) RequestsScreen(vm, onDismiss = { vm.showRequests(false) })
    val inviteOpen by vm.inviteOpen.collectAsStateWithLifecycle()
    LaunchedEffect(inviteOpen) { if (inviteOpen) { showInvite = true; vm.showInvite(false) } }
    val founder by vm.founderCelebration.collectAsStateWithLifecycle()
    founder?.let { n ->
        FounderCelebrationDialog(n, onOpenRewards = { vm.dismissFounderCelebration(); showInvite = true }, onDismiss = { vm.dismissFounderCelebration() })
    }
    }
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val socialProfile by vm.socialProfile.collectAsStateWithLifecycle()
    // What you earned, shown one by one after the summary (and after posting, if you post first).
    var wins by remember { mutableStateOf<List<com.repwise.app.engine.Win>>(emptyList()) }
    // The rating prompt waits until the summary and your wins are closed.
    val askReview by vm.askReview.collectAsStateWithLifecycle()
    val reviewContext = LocalContext.current
    LaunchedEffect(askReview, celebration == null && wins.isEmpty()) {
        if (askReview && celebration == null && wins.isEmpty()) {
            vm.reviewAsked()
            generateSequence(reviewContext) { (it as? android.content.ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().firstOrNull()?.let { ReviewPrompt.launch(it) }
        }
    }
    var postSummary by remember { mutableStateOf<org.json.JSONObject?>(null) }
    // No public profile yet: set it up first, then post.
    var setUpThenPost by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var lastShare by remember { mutableStateOf<ShareSummary?>(null) }
    LaunchedEffect(celebration != null) { if (celebration != null) vm.loadSocial() }
    val acctNow by vm.account.collectAsStateWithLifecycle()
    // Your profile is loaded at start, so You, Home and the coach show your name straight away.
    // Load both bodies once at start, so muscle colours show at once when a body screen opens.
    val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(acctNow != null) { if (acctNow != null) vm.warmProfile(appCtx) }
    LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { Body3DView.preload(appCtx) } } }
    var winPost by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var newLevel by remember { mutableStateOf<com.repwise.app.engine.Xp.Level?>(null) }
    celebration?.let { c ->
        CelebrationDialog(c, onPost = if (acctNow == null) null else ({
            lastShare = c.share
            if (socialProfile?.public == true) postSummary = c.post else setUpThenPost = c.post
            wins = c.wins; winPost = c.post; newLevel = c.facts?.takeIf { it.leveledUp }?.levelAfter
            vm.dismissCelebration()
        }), vm = vm) {
            // Your wins first, then the new level.
            wins = c.wins; winPost = c.post; newLevel = c.facts?.takeIf { it.leveledUp }?.levelAfter
            vm.dismissCelebration()
        }
    }
    val posting = postSummary != null || setUpThenPost != null
    val onWins = celebration == null && wins.isNotEmpty()
    if (onWins) {
        val t = vm.trophies.collectAsStateWithLifecycle().value
        val badges = remember(t) { t?.earned.orEmpty().sortedWith(compareByDescending<com.repwise.app.engine.EarnedBadge> { it.def.tier }.thenByDescending { it.earnedAt }).take(6).map { it.def.tier to it.def.medal() } }
        val records = remember { vm.winRecords() }
        WinScreen(wins, badges, records, onFeed = winPost?.takeIf { acctNow != null }?.let { p -> { if (socialProfile?.public == true) postSummary = p else setUpThenPost = p } }) { wins = emptyList(); winPost = null }
    } else if (celebration == null && !posting) newLevel?.let { l -> LevelUpDialog(l.level, l.fraction, tr("{0} XP to level {1}", l.needed - l.into, l.level + 1), onShare = null) { newLevel = null } }
    // The crew's week, once, from Sunday evening to Tuesday, when nothing else is on the screen.
    if (celebration == null && wins.isEmpty() && newLevel == null && !posting) CrewRecapMoment(vm)
    postSummary?.let { PostComposer(vm, it, share = lastShare) { postSummary = null } }
    setUpThenPost?.let { pending ->
        ProfileEditor(vm) {
            setUpThenPost = null
            if (vm.socialProfile.value?.public == true) postSummary = pending
        }
    }
    val pendingRoutine by vm.pendingRoutine.collectAsStateWithLifecycle()
    pendingRoutine?.let { code -> SharedRoutineDialog(vm, code) { vm.setPendingRoutine(null) } }

    // Android back on a tab other than Coach goes to Coach first (standard bottom-nav behaviour).
    BackHandler(enabled = showTabs && route != Tab.HOME.route) { nav.switchTab(Tab.HOME.route) }
}


/** First-time setup: one progress bar across the steps ("Step 2 of 4 · Health check"). */
@Composable
private fun SetupFrame(step: Int, title: String, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    val total = 4
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp)) {
            Text(tr("Step {0} of {1} · {2}", step, total, title), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..total).forEach { i ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                            .background(if (i <= step) Brand.Blue else Brand.Line),
                    )
                }
            }
        }
        Box(Modifier.weight(1f)) { content(Modifier.fillMaxSize()) }
    }
}
