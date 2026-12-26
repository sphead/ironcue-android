package com.repwise.app.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.repwise.app.MainViewModel
import com.repwise.app.ProfileLoad
import com.repwise.app.RepWiseApp
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.Achievements
import com.repwise.app.engine.CrewWeekRecap
import com.repwise.app.engine.EarnedBadge
import com.repwise.app.engine.RecapRow
import com.repwise.app.engine.Routine
import com.repwise.app.engine.RoutineItem
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Joint
import com.repwise.app.ui.theme.RepWiseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pictures of every page for checking the look: debug builds made for GitHub's emulator only (this folder is not in the
 * store build). Started once per page with "--es page <name>", with sample workouts and a pretend server.
 */
class GalleryActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        val app = application as RepWiseApp
        viewModelFactory { initializer { MainViewModel(app.repository, app.accounts, app.legal, app.training, app.billing, app.backup, app.partner, app.friends) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!IroncueApi.TEST) { finish(); return }   // never against the real server
        com.repwise.app.ui.theme.ThemePrefs.systemDark = intent.getStringExtra("theme") != "light"
        com.repwise.app.engine.I18n.setLanguage(resources.configuration.locales[0].language)
        com.repwise.app.engine.Plates.setup = PlatePrefs.load(this)
        enableEdgeToEdge()
        val page = intent.getStringExtra("page") ?: "home"
        setContent {
            RepWiseTheme {
                var ready by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { val t0 = System.nanoTime(); prepare(page); val t1 = System.nanoTime(); ready = true; repeat(3) { androidx.compose.runtime.withFrameNanos { } }; android.util.Log.i("Gallery", "shown $page prepared ${(t1 - t0) / 1_000_000} ms, drawn ${(System.nanoTime() - t1) / 1_000_000} ms") }
                Page { Box(Modifier.fillMaxSize().systemBarsPadding()) { if (ready) Gallery(vm, page) } }
            }
        }
    }

    private suspend fun prepare(page: String) {
        vm.acceptTerms()
        withTimeoutOrNull(8_000) {
            if (vm.account.value == null) { var done = false; vm.signInWithGoogle(this@GalleryActivity) { done = true }; while (!done) delay(50) }
            vm.setBackupEnabled(false)
            if (!page.startsWith("new-") && (vm.profile.first { it is ProfileLoad.Ready } as ProfileLoad.Ready).profile != null && vm.loggedSets.first().isEmpty()) { var done = false; vm.addSampleWorkouts { done = true }; while (!done) delay(50) }
            if ((vm.profile.first { it is ProfileLoad.Ready } as ProfileLoad.Ready).profile == null) {
                vm.saveQuickProfile(QuickAnswers(Goal.HYPERTROPHY, 4, Equipment.FULL_GYM, Experience.INTERMEDIATE), "Sam")
                vm.profile.first { (it as? ProfileLoad.Ready)?.profile != null }
                if (page.startsWith("new-")) return@withTimeoutOrNull
                var done = false; vm.addSampleWorkouts { done = true }; while (!done) delay(50)
            }
            vm.setPro(true)
        }
        vm.refreshPartner(); vm.refreshFriends(); vm.loadSocial(); vm.loadChallenges(); vm.loadDuels(); vm.loadOwnChallenges()
        delay(2_500)
        if (page in setOf("one-set", "rest", "celebrate", "bubble", "bubble-rest", "bubble-gone")) {
            withTimeoutOrNull(12_000) {
                if (vm.activeWorkout.value == null) { vm.plan.first { it != null }; vm.startPlannedWorkout {}; delay(1_500) }
                val sets = vm.activeSets.first { it.isNotEmpty() }
                val n = if (page == "celebrate") sets.size else sets.size / 2
                sets.take(n).filter { !it.completed }.forEachIndexed { i, s -> vm.logSet(s.copy(weightKg = (s.targetWeightKg ?: 20.0) + if (i == 0) 2.5 else 0.0, reps = s.targetReps ?: 8, completed = true)); delay(150) }
                if (page == "celebrate") { delay(500); vm.finishWorkout {}; vm.celebration.first { it != null } } else if (page == "one-set" || page == "bubble") vm.skipRest()
                else if (page == "bubble-gone") { vm.discardWorkout(); delay(800) }
                else { delay(300); vm.activeSets.value.firstOrNull { !it.completed }?.let { vm.logSet(it.copy(weightKg = it.targetWeightKg ?: 20.0, reps = it.targetReps ?: 8, completed = true)) }; delay(300) }
            }
        }
        if (page == "workout" && vm.activeWorkout.value == null) { withTimeoutOrNull(6_000) { vm.plan.first { it != null } }; vm.startPlannedWorkout {}; delay(1_000) }
    }
}

@Composable
private fun Gallery(vm: MainViewModel, page: String) {
    val history by vm.history.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    var post by remember { mutableStateOf<IroncueApi.Post?>(null) }
    LaunchedEffect(Unit) { (vm.withAccount { IroncueApi.socialFeed(it, false, null) } as? IroncueApi.Result.Ok)?.let { r -> post = r.value.firstOrNull { it.workout.exercises.isNotEmpty() } } }
    val bench = exercises.firstOrNull { com.repwise.app.engine.I18n.english(it.name) == "Barbell Bench Press" }
    val profile = (load as? ProfileLoad.Ready)?.profile
    val acct by vm.account.collectAsStateWithLifecycle()
    val nil: () -> Unit = {}
    when (page) {
        "home" -> { sampleSteps = listOf(2100, 6600, 2500, 2050, 2650, 1900, 936); HomeScreen(vm, nil, nil, nil, nil) }
        "steps" -> StepsPage(listOf(2100, 6600, 2500, 2050, 2650, 1900, 936), nil, nil)
        "own" -> JoinExercisesPage(vm, nil)
        "train" -> TrainScreen(vm, nil, nil, nil, nil)
        "progress" -> ProgressHome(vm, {}, nil, {}, nil)
        "history" -> ProgressHistoryScreen(vm, nil) {}
        "community" -> CommunityTab(vm, nil, nil, nil, nil)
        "you" -> YouScreen(vm, nil, nil)
        "today" -> CoachScreen(vm, nil, nil, onBack = nil)
        "adjust" -> AdjustTodaySheet(vm, null, false, 0, nil, nil)
        "avoid" -> AvoidAreaDialog(vm, setOf(Joint.KNEE), {}, nil)
        "workout" -> WorkoutScreen(vm, nil, nil)
        "finish" -> FinishSheet(9, 16, nil, nil, nil, listOf("Overhead Press" to 3, "Dumbbell Curl" to 4))
        "programs" -> ProgramsScreen(vm, nil, nil, nil)
        "quiz" -> QuizPage(Experience.INTERMEDIATE, 4, Equipment.FULL_GYM, {}, nil)
        "routine" -> if (bench != null) RoutineEditorDialog(Routine(name = "Push", items = listOf(RoutineItem(bench.id, 4, 8))), exercises, { null }, nil, nil)
        "picker" -> ExercisePickerDialog(exercises, {}, nil, nil, vm = vm)
        "exercise" -> bench?.let { ExercisePage(vm, it, onDismiss = nil) }
        "howto" -> HowToDialog("Barbell Bench Press", nil)
        "own" -> CustomExerciseDialog({ _, _, _, _, _ -> }, nil)
        "plates" -> PlateCalculatorScreen(nil)
        "ask" -> AskCoachSheet(vm, nil)
        "strength" -> ProgressStrengthScreen(vm, nil, nil)
        "records" -> ProgressRecordsScreen(vm, nil, {}, nil)
        "badges" -> ProgressBadgesScreen(vm, nil)
        "badge" -> BadgeDialog(EarnedBadge(Achievements.all[4], System.currentTimeMillis()), nil, onDismiss = nil)
        "win-week", "win-week-half", "win-week-done", "win-goal", "win-goal-half", "win-goal-done", "win-badge", "win-badge-half", "win-badge-done", "win-share" -> {
            val won = com.repwise.app.engine.Win(com.repwise.app.engine.WinKind.STRENGTH, com.repwise.app.engine.Wins.split(bench?.name ?: "Back Squat") + "225", com.repwise.app.engine.tr("Goal reached"), com.repwise.app.engine.tr("{0} estimated max", "lb"))
            val win = when { "week" in page -> com.repwise.app.engine.Win(com.repwise.app.engine.WinKind.WEEK, listOf(com.repwise.app.engine.tr("WEEK {0}", 8), com.repwise.app.engine.tr("DONE")), "Mon  Wed  Fri  Sat", com.repwise.app.engine.tr("{0} of {1} workouts", 4, 4))
                "badge" in page -> com.repwise.app.engine.Wins.badge(EarnedBadge(Achievements.all[4], System.currentTimeMillis())); else -> won }
            WinScreen(listOf(win), Achievements.all.take(6).map { it.tier to it.medal() }, vm.winRecords(), nil, when { "half" in page -> if ("week" in page) 1.3f else if ("goal" in page) 1.1f else .7f; "done" in page || "share" in page -> 9f; else -> null }, share = "share" in page, onDone = nil)
        }
        "level" -> LevelUpDialog(7, 0.4f, "600 XP to level 8", null, nil)
        "founder" -> FounderCelebrationDialog(12, nil, nil)
        "goals" -> ProgressGoalsScreen(vm, nil, nil)
        "goal-new" -> AddGoalDialog(vm, nil)
        "muscles" -> MusclesExplorerScreen(vm, null, nil)
        "recovery" -> RecoveryScreen(vm, nil, nil) {}
        "month" -> MonthHeatScreen(vm, nil, nil)
        "balance" -> ProgressMusclesScreen(vm, nil, nil)
        "review" -> MuscleDetailsScreen(vm, nil)
        "share-week" -> ShareWeekScreen(vm, nil)
        "detail" -> history.firstOrNull()?.let { WorkoutDetailScreen(vm, it.workout.id, nil, nil) }
        "settings" -> SettingsScreen(vm, nil, nil, nil, nil, nil, nil, nil, nil, nil, nil, nil, nil)
        "training" -> profile?.let { TrainingSettingsScreen(it, vm.programView.value?.program, {}, nil) }
        "look", "health", "data", "help", "account" -> profile?.let {
            AccountScreen(it, acct, it.useLbs, null, nil, nil, nil, nil, onRetakeHealthCheck = nil, onDeleteAll = nil, section = AccountSection.valueOf(page.uppercase()))
        }
        "body" -> BodyScreen(vm, nil)
        "privacy" -> PrivacyScreen(vm, nil, nil)
        "notifications" -> NotificationsScreen(vm, nil)
        "invite" -> InviteDialog(vm, nil)
        "edit-profile" -> ProfileEditor(vm, true, nil)
        "crew" -> TogetherScreen(vm, nil, nil, nil, embedded = true)
        "crew-pick", "crew-smaller", "crew-paused" -> ps.crew?.let { c0 ->
            val c = c0.copy(members = (c0.members + listOf("Leo", "Nina", "Omar").mapIndexed { i, n -> IroncueApi.Member("x$i", n, c0.createdAt) }).take(6).mapIndexed { i, m -> m.copy(keep = i in 1..2 && page == "crew-pick", paused = page == "crew-paused" && i == 0) },
                ownerId = if (page == "crew-pick") ps.myId.orEmpty() else "x1", shrinkAt = if (page == "crew-paused") null else System.currentTimeMillis() + 6 * 86_400_000L, shrunk = page == "crew-paused")
            PageBody { CrewSizeCard(vm, ps.copy(crew = c), c, nil, nil); MembersCard(ps.copy(crew = c), c, false, nil, {}, nil) }
        }
        "bubble", "bubble-rest", "bubble-gone" -> androidx.compose.foundation.layout.Column {
            Box(Modifier.weight(1f)) { HomeScreen(vm, nil, nil, nil, nil) }
            WorkoutBubbles(vm, nil)
        }
        "delete" -> AlertDialog(nil, { BigButton("Keep it", onClick = nil) }, title = { Text(com.repwise.app.engine.tr("Delete this workout?")) }, dismissButton = { HoldButton(com.repwise.app.engine.tr("Hold to delete"), nil) })
        "welcome" -> ps.crew?.let { CrewWelcomeDialog(it, ps.myId, true, {}, nil, nil) }
        "recap" -> ps.crew?.let { c ->
            CrewRecapDialog(vm, c, ps.myId, CrewWeekRecap(java.time.LocalDate.now(), 12, 12, 3, crewOrder(c, ps.myId).mapIndexed { i, m -> RecapRow(m.id, 4, true, if (i == 1) "Barbell Bench Press" else null) }), nil)
        }
        "compete" -> CompeteScreen(vm, {}, nil, nil)
        "challenges" -> ChallengesSection(vm)
        "boards" -> BoardsSection(vm, {}, nil)
        "friends" -> FriendsScreen(vm, nil, nil)
        "requests" -> RequestsScreen(vm, nil)
        "together" -> TrainTogetherScreen(vm, onDismiss = nil, onStarted = nil)
        "duel" -> StartDuelDialog(vm, "maya_r", "Maya", nil)
        "compare" -> CompareDialog(vm, "maya_r", nil)
        "make" -> ChallengeMakerDialog(vm, onDismiss = nil)
        "search" -> SearchDialog(vm, {}, nil, nil)
        "saved" -> SavedPostsDialog(vm, nil, nil)
        "shared" -> SharedRoutineDialog(vm, "9F6UNQ8H", nil)
        "report" -> ReportDialog(nil) {}
        "person" -> UserPageDialog(vm, "maya_r", nil, nil, nil)
        "bell" -> ActivityInbox(vm, {}, nil, nil)
        "post" -> post?.let { PostDetailDialog(vm, it, nil, nil, nil, nil) }
        "comments" -> post?.let { CommentsSheet(vm, it, nil) }
        "copy" -> post?.let { CopyWorkoutDialog(vm, it, nil, nil) }
        "join" -> fs.trainingNow.firstNotNullOfOrNull { it.live?.session }?.let { JoinFriendScreen(vm, it, false, nil, nil) }
        "offline" -> OfflineCard(null) {}
        "new-home" -> HomeScreen(vm, nil, nil, nil, nil)
        "new-you" -> YouScreen(vm, nil, nil)
        "new-history" -> ProgressHistoryScreen(vm, nil) {}
        "new-community" -> CommunityTab(vm, nil, nil, nil, nil)
        "one-set", "rest" -> WorkoutScreen(vm, nil, nil)
        "celebrate" -> vm.celebration.collectAsStateWithLifecycle().value?.let { CelebrationDialog(it, nil, vm, nil) }
        "signin" -> WelcomeScreen(null, nil, nil)
        "consent" -> ConsentScreen(nil, onBack = nil)
        "ask-goal" -> OnboardingDetails("Alex", {}, firstPage = 1)
        "ask-days" -> OnboardingDetails("Alex", {}, firstPage = 3)
        "yours" -> ThisIsYours(com.repwise.app.engine.IronPiece.DUMBBELL, Modifier, nil)
        "composer" -> { var sum by remember { mutableStateOf<org.json.JSONObject?>(null) }; LaunchedEffect(history) { history.firstOrNull()?.let { sum = vm.postSummaryFor(it.workout.id) } }; sum?.let { PostComposer(vm, it, null, nil) } }
        "splash-1" -> SplashOverlay(.3f) {}
        "splash-2" -> SplashOverlay(.98f) {}
        "splash-3" -> SplashOverlay(2.45f) {}
        "kit1" -> PageBody {
            BreakNumber("110", "115", size = 120.dp, at = .5f); BreakNumber("110", "115", size = 120.dp, at = 1.05f); BreakNumber("110", "115", size = 120.dp, at = 2.4f)
            RedCard { CrackedNumber("135", 12, size = 120.dp) }; RedCard { LevelPour(14, .6f, size = 120.dp) }
        }
        "kit2" -> PageBody {
            RedCard { TiltBar(3, 5) }; RedCard { DuelLane(.62f); JarView(7, 12) }; RedCard { RecordBanners(listOf(BannerInfo("Bench Press", "115", "lb × 10", "22 Dec"), BannerInfo("Back Squat", "155", "lb × 8", "20 Dec"))) }
            Row { CrewPlateView(listOf(1f, .4f, 1f), Modifier.weight(1f)); HalvesView(Modifier.weight(1f).height(150.dp), true) }
        }
        else -> Text("?$page")
    }
}
