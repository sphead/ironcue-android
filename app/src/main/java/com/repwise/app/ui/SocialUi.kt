@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.repwise.app.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.TopAppBarDefaults
import com.repwise.app.ui.theme.brandPage
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.auth.IroncueApi.Result
import com.repwise.app.engine.Units
import com.repwise.app.engine.Xp
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- level

/** Level N and the bar to the next one. */
@Composable
fun LevelCard(level: Xp.Level, gained: Int? = null) {
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Level {0}", level.level), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    if (gained != null) tr("+{0} XP", gained) else tr("{0} XP", level.total),
                    style = MaterialTheme.typography.labelLarge, color = Brand.Blue,
                )
            }
            LinearProgressIndicator(progress = { level.fraction }, modifier = Modifier.fillMaxWidth())
            Text(tr("{0} XP to level {1}", level.needed - level.into, level.level + 1), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

// ---------------------------------------------------------------- community feed

private fun errorText(e: String): String = when (e) {
    "bad_username" -> tr("Usernames are 3–20 letters, numbers, dots or underscores.")
    "username_taken" -> tr("That username is taken.")
    "not_allowed" -> tr("That word isn't allowed.")
    "no_links" -> tr("Links and @mentions aren't allowed.")
    "bad_name" -> tr("Enter a display name (no links).")
    "no_profile" -> tr("Make your profile public to post.")
    "bad_gym" -> tr("Enter your gym's name (no links).")
    "gym_unavailable" -> tr("Gym names aren't available yet. Try again later.")
    "signed_out" -> tr("Sign in to use the community.")
    else -> tr("Something went wrong. Try again.")
}

private fun <T> Result<T>.problem(): String? = when (this) {
    is Result.Ok -> null
    is Result.Rejected -> errorText(error)
    Result.Offline -> tr("No connection. Try again.")
}

// ---------------------------------------------------------------- the Community tab (Feed · Boards · Challenges · Crew)

private enum class Section(val labelEn: String) { HUB("Community"), HOME("Friends"), FEED("All posts"), BOARDS("Boards"), CHALLENGES("Challenges"), CREW("Crew"), COMPETE("Compete") }

private val AVATAR_COLORS = listOf(
    Color(0xFF0F766E), Color(0xFF9333EA), Color(0xFFC2410C), Color(0xFFBE185D), Color(0xFFB45309), Color(0xFF2563EB), Color(0xFF4D7C0F),
)

@Composable
private fun Avatar(name: String, size: Int = 40, username: String? = null) = PersonAvatar(name, size, username)

/** Someone's photo when they have one you may see; otherwise a round initial in a color picked from the name. */
@Composable
internal fun PersonAvatar(name: String, size: Int = 40, username: String? = null) {
    LaunchedEffect(username) { Photos.want(username) }
    Photos.of(username)?.let {
        androidx.compose.foundation.Image(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(size.dp).clip(CircleShape))
        return
    }
    val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val color = AVATAR_COLORS[Math.floorMod(name.lowercase().hashCode(), AVATAR_COLORS.size)]
    Box(Modifier.size(size.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(letter, color = Color.White, fontWeight = FontWeight.Bold, style = if (size >= 56) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall)
    }
}

/** The checkmark next to the official Ironcue account's name (set by the server only). */
@Composable
private fun OfficialBadge(size: Int = 16) {
    Icon(Icons.Filled.Verified, contentDescription = tr("Official Ironcue account"), tint = Brand.Link, modifier = Modifier.size(size.dp))
}

/** A display name with the checkmark when it's the official account. */
@Composable
private fun NameLine(name: String, official: Boolean, style: androidx.compose.ui.text.TextStyle, bold: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (bold) FontWeight.Bold else null, modifier = Modifier.weight(1f, fill = false))
        if (official) OfficialBadge()
    }
}

private fun muscleLabel(key: String): String =
    runCatching { com.repwise.app.model.Muscle.valueOf(key.uppercase()).label }.getOrElse { key.replaceFirstChar { it.uppercase() } }

private fun programName(id: String?): String? = id?.let { com.repwise.app.engine.ProgramCatalog.byId(it)?.name }

private fun reasonText(p: IroncueApi.Person): String = when (p.reason) {
    "official" -> tr("Weekly tips and news from Ironcue")
    "active" -> tr("Active this week")
    "crew" -> tr("In your crew")
    "program" -> programName(p.programId)?.let { tr("Also on {0}", it) } ?: tr("On the same program")
    "gym" -> tr("Trains at your gym")
    "friends" -> if ((p.count ?: 1) == 1) tr("Followed by 1 person you follow") else tr("Followed by {0} people you follow", p.count ?: 1)
    "level" -> tr("Similar level and schedule")
    else -> p.level?.let { tr("Level {0}", it) } ?: ""
}

/** The Community tab. Crew holds everything that was in Together, unchanged. */
@Composable
fun CommunityTab(vm: MainViewModel, onSignIn: () -> Unit, onGoToWorkout: () -> Unit, onPro: () -> Unit, onOpenPrograms: () -> Unit, onOpenAccount: () -> Unit = {}) {
    val account by vm.account.collectAsStateWithLifecycle()
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(Section.HUB) }
    var invite by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf(false) }
    var openUser by remember { mutableStateOf<String?>(null) }
    var inbox by remember { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }
    val unseen by vm.activityUnseen.collectAsStateWithLifecycle()
    val inboxPending by vm.inboxPending.collectAsStateWithLifecycle()
    LaunchedEffect(ps.pendingCode) { if (ps.pendingCode != null) section = Section.CREW }
    LaunchedEffect(inboxPending, account) { if (inboxPending && account != null) { inbox = true; vm.inboxOpened() } }
    val openSearch by vm.openSearch.collectAsStateWithLifecycle()
    var searchSeen by rememberSaveable { mutableStateOf(openSearch) }
    LaunchedEffect(openSearch) { if (openSearch > searchSeen && account != null) { section = Section.HUB; search = true }; searchSeen = openSearch }
    LaunchedEffect(account) {
        if (account != null) { vm.loadSocial(); vm.loadChallenges(); vm.syncCommunity(); vm.loadActivity() }
    }

    // One page (the hub); everything else opens from it and comes back with Back.
    androidx.activity.compose.BackHandler(enabled = section != Section.HUB) { section = Section.HUB }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = if (section == Section.HUB) 16.dp else 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (section != Section.HUB) {
                IconButton(onClick = { section = Section.HUB }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) }
            }
            Text(tr(section.labelEn), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (account != null) {
                IconButton(onClick = { search = true }) { Icon(Icons.Filled.Search, tr("Search people and routines")) }
                IconButton(onClick = { showSaved = true }) { Icon(Icons.Filled.BookmarkBorder, tr("Saved")) }
                IconButton(onClick = { inbox = true }) {
                    BadgedBox(badge = { if (unseen > 0) Badge { Text(if (unseen > 9) "9+" else "$unseen") } }) {
                        Icon(Icons.Filled.Notifications, if (unseen > 0) tr("Activity, {0} new", unseen) else tr("Activity"))
                    }
                }
            }
            AccountButton(onOpenAccount)
        }
        Box(Modifier.weight(1f)) {
            when {
                section == Section.CREW -> TogetherScreen(vm, onSignIn, onGoToWorkout, onPro, onOpenPrograms, embedded = true)
                account == null -> SignedOut(onSignIn)
                // One page: who's training now, your crew in one row, Compete and Boards, then the feed.
                section == Section.HUB -> FeedSection(
                    vm, onUser = { openUser = it }, onSetUp = { editProfile = true }, onSearch = { search = true }, onGoToWorkout = onGoToWorkout,
                    header = {
                        CommunityTop(
                            vm,
                            onUser = { openUser = it },
                            onSearch = { search = true },
                            onInvite = { invite = true },
                            onCrew = { section = Section.CREW },
                            onCompete = { section = Section.COMPETE },
                            onBoards = { section = Section.BOARDS },
                            onGoToWorkout = onGoToWorkout,
                        )
                    },
                )
                section == Section.COMPETE -> CompeteScreen(vm, onUser = { openUser = it }, onMonthly = { section = Section.CHALLENGES })
                section == Section.HOME -> CommunityHome(
                    vm,
                    onSection = { section = it },
                    onUser = { openUser = it },
                    onEditProfile = { editProfile = true },
                    onSearch = { search = true },
                    onGoToWorkout = onGoToWorkout,
                )
                section == Section.FEED -> FeedSection(vm, onUser = { openUser = it }, onSetUp = { editProfile = true }, onSearch = { search = true }, onGoToWorkout = onGoToWorkout)
                section == Section.BOARDS -> BoardsSection(vm, onUser = { openUser = it }, onSettings = { editProfile = true })
                section == Section.CHALLENGES -> ChallengesSection(vm)
            }
        }
    }
    if (inbox) ActivityInbox(vm, onUser = { openUser = it }, onChallenges = { inbox = false; section = Section.CHALLENGES }, onDismiss = { inbox = false })
    if (showSaved) SavedPostsDialog(vm, onGoToWorkout = { showSaved = false; onGoToWorkout() }, onDismiss = { showSaved = false })
    if (search) SearchDialog(vm, onUser = { openUser = it }, onOpenPrograms = { search = false; onOpenPrograms() }, onDismiss = { search = false })
    if (editProfile) ProfileEditor(vm, onDismiss = { editProfile = false })
    if (invite) InviteDialog(vm, onDismiss = { invite = false })
    openUser?.let { u -> UserPageDialog(vm, u, onOpenPrograms = { openUser = null; onOpenPrograms() }, onGoToWorkout = { openUser = null; onGoToWorkout() }, onDismiss = { openUser = null }) }
}

// ---------------------------------------------------------------- community home

@Composable
private fun HomeTile(label: String, title: String, sub: String?, blue: Boolean = false, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(16.dp),
        color = if (blue) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (blue) Brand.BlueBorder else Brand.Line),
        modifier = modifier.heightIn(min = 112.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (blue) Brand.BlueInk else Brand.Muted)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (blue) Brand.BlueInk else Brand.Ink, maxLines = 2)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (blue) Brand.BlueInk else Brand.Muted, maxLines = 2) }
        }
    }
}

/** Community home: your profile, four doors (crew, challenge, boards, people), this week's tip and the latest posts. */
@Composable
private fun CommunityHome(
    vm: MainViewModel,
    onSection: (Section) -> Unit,
    onUser: (String) -> Unit,
    onEditProfile: () -> Unit,
    onSearch: () -> Unit,
    onGoToWorkout: () -> Unit,
) {
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val challenges by vm.communityChallenges.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val posts = remember { mutableStateListOf<IroncueApi.Post>() }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) {
        loading = true
        val r = vm.withAccount { IroncueApi.socialFeed(it, false, null) }
        posts.clear()
        if (r is Result.Ok) { posts.addAll(r.value); TipCache.save(context, r.value) }
        loading = false
    }
    LaunchedEffect(Unit) { vm.loadChallenges() }
    val invite by vm.invite.collectAsStateWithLifecycle()
    val firstWeek by vm.firstWeek.collectAsStateWithLifecycle()
    var myRank by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        vm.loadInvite()
        val r = vm.withAccount { IroncueApi.board(it, false, "everyone") }
        if (r is Result.Ok) myRank = r.value.youRank
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Official tools near the top (only the official account sees them).
        if (profile?.official == true) item(key = "official") { OfficialToolsCard(vm, onPosted = { reload++ }) }
        item(key = "stories") { StoriesRow(posts, vm) }
        item(key = "requests") { FriendRequestBanner(vm) }
        item(key = "now") { TrainingNowStrip(vm, onAdd = onSearch, onGoToWorkout = onGoToWorkout) }
        item(key = "duels") { DuelsCard(vm, onUser = onUser) }
        item(key = "streaks") { StreakBoardCard(vm, onUser = onUser, onMore = { onSection(Section.BOARDS) }) }
        item(key = "me") {
            val p = profile
            if (p?.public == true) {
                Surface(onClick = { onUser(p.username) }, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(p.displayName, 52, p.username)
                        Column(Modifier.weight(1f)) {
                            NameLine(p.displayName, p.official, MaterialTheme.typography.titleMedium, bold = true)
                            Text("@${p.username}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            p.founder?.let { FounderBadge(it) }
                            Text(tr("My profile"), style = MaterialTheme.typography.labelLarge, color = Brand.Link)
                        }
                        IconButton(onClick = onEditProfile) { Icon(Icons.Filled.Edit, contentDescription = tr("Edit profile"), tint = Brand.Muted) }
                    }
                }
            } else {
                Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Share your workouts with the community"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
                        Text(tr("Pick a username to post workouts and follow people. Your profile stays off until you turn it on, and you choose every post."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                        Button(onClick = onEditProfile, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Set up my profile")) }
                    }
                }
            }
        }
        item(key = "tiles") {
            val crew = ps.crew
            val main = challenges?.list?.firstOrNull { it.kind == "workouts" } ?: challenges?.list?.firstOrNull()
            val local = remember(challenges) { vm.monthProgress() }
            val week = remember(ps.feed, crew) {
                crew?.let { c -> com.repwise.app.engine.CrewGoals.compute(ps.feed.map { com.repwise.app.engine.PairSession(it.userId, it.startedAt) }, c.members.map { it.id }, c.weeklyGoal, System.currentTimeMillis(), since = c.createdAt) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile(
                        tr("Crew"),
                        when {
                            ps.liveAvailable != null -> tr("Training now")
                            week != null && crew != null && crew.members.size > 1 -> tr("{0} of {1} this week", week.total, week.weeklyGoal)
                            crew != null -> tr("Just you so far")
                            else -> tr("Train together")
                        },
                        when {
                            ps.liveAvailable != null -> tr("Tap to join live")
                            crew == null -> tr("Up to {0} people", 3)
                            crew.members.size <= 1 -> tr("Invite someone to your crew")
                            else -> crew.othersLabel(ps.myId)
                        },
                        blue = true, modifier = Modifier.weight(1f),
                    ) { onSection(Section.CREW) }
                    val fw = firstWeek
                    if (fw != null && fw.phase == com.repwise.app.engine.FirstWeek.Phase.ACTIVE) HomeTile(
                        tr("Challenge"), "${fw.done} / ${fw.target}", tr("First week"), modifier = Modifier.weight(1f),
                    ) { onSection(Section.CHALLENGES) } else HomeTile(
                        tr("Challenge"),
                        main?.let { c -> if (c.joined) "${(local[c.kind] ?: c.progress).coerceAtMost(c.target)} / ${c.target}" else challengeTitle(c.kind, c.target) } ?: tr("This month"),
                        main?.let { c -> if (c.joined) challengeTitle(c.kind, c.target) else tr("Not joined yet") },
                        modifier = Modifier.weight(1f),
                    ) { onSection(Section.CHALLENGES) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeTile(
                        tr("Boards"),
                        myRank?.let { "#$it" } ?: tr("Most consistent"),
                        if (myRank != null) tr("Most consistent") else tr("See where you rank"),
                        modifier = Modifier.weight(1f),
                    ) { onSection(Section.BOARDS) }
                    val inv = invite
                    HomeTile(
                        tr("Invite"),
                        inv?.nextMilestone?.let { n -> tr("{0} of {1} friends", inv.friendsQualified, n.friends) } ?: tr("Invite friends"),
                        if (inv?.nextMilestone != null) tr("to your next reward") else tr("Pro time for you both"),
                        modifier = Modifier.weight(1f),
                    ) { vm.showInvite(true) }
                }
            }
        }
        val tip = posts.firstOrNull { it.kind == "tip" && it.official }
        tip?.let { t ->
            item(key = "tip") {
                Surface(onClick = { onUser(t.username) }, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OfficialBadge(14)
                            Text(tr("TIP OF THE WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Link)
                        }
                        Text(t.tip?.let { com.repwise.app.engine.OfficialTips.text(it) } ?: tr("Update Ironcue to see this tip."), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(com.repwise.app.engine.OfficialTips.disclaimer, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
        }
        item(key = "latest-head") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("LATEST FROM PEOPLE YOU FOLLOW"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
                TextButton(onClick = { onSection(Section.FEED) }) { Text(tr("See all")) }
            }
        }
        val latest = posts.filter { it.kind == "workout" }.take(3)
        when {
            loading && posts.isEmpty() -> item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            latest.isEmpty() -> item {
                EmptyState(
                    title = tr("Your feed starts here"),
                    body = tr("Follow a few people to see their workouts. Same program or same gym is a good start."),
                    action = tr("Find people"), onAction = onSearch,
                    secondary = tr("Log a workout"), onSecondary = onGoToWorkout,
                )
            }
            else -> items(latest, key = { "p" + it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onUser(p.username) }.heightIn(min = 56.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(p.displayName, 36, p.username)
                    Column(Modifier.weight(1f)) {
                        NameLine(p.displayName, p.official, MaterialTheme.typography.titleSmall)
                        Text(storyLine(p.workout), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOut(onSignIn: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Sign in to see the community"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Follow people, see boards and join monthly challenges. Your workouts stay private unless you post them."), color = Brand.Muted)
                Button(onClick = onSignIn, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Sign in with Google")) }
            }
        }
    }
}

// ---------------------------------------------------------------- feed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedSection(
    vm: MainViewModel, onUser: (String) -> Unit, onSetUp: () -> Unit, onSearch: () -> Unit, onGoToWorkout: () -> Unit,
    /** Community's top part (training now, crew row, Compete and Boards) above the feed. */
    header: (@Composable () -> Unit)? = null,
) {
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    var forYou by rememberSaveable { mutableStateOf(false) }
    val posts = remember { mutableStateListOf<IroncueApi.Post>() }
    val suggested = remember { mutableStateListOf<IroncueApi.Person>() }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var copying by remember { mutableStateOf<IroncueApi.Post?>(null) }
    var opened by remember { mutableStateOf<IroncueApi.Post?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(forYou, reload) {
        loading = true; error = null
        val r = vm.withAccount { IroncueApi.socialFeed(it, forYou, null) }
        posts.clear()
        if (r is Result.Ok) posts.addAll(r.value) else error = r.problem()
        loading = false
    }
    LaunchedEffect(reload) {
        val r = vm.withAccount { IroncueApi.suggestions(it) }
        suggested.clear()
        if (r is Result.Ok) suggested.addAll(r.value.take(6))
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (header != null) item(key = "header") { header() }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false to tr("Following"), true to tr("For you")).forEachIndexed { i, (v, l) ->
                    SegmentedButton(selected = forYou == v, onClick = { forYou = v }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(l) }
                }
            }
        }
        if (profile?.official == true) item { OfficialToolsCard(vm, onPosted = { reload++ }) }
        if (profile?.public != true) item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Share your workouts with the community"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
                    Text(tr("Pick a username to post workouts and follow people. Your profile stays off until you turn it on, and you choose every post."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                    Button(onClick = onSetUp, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Set up my profile")) }
                }
            }
        }
        if (suggested.isNotEmpty()) item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Suggested for you"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = onSearch) { Text(tr("See all")) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        suggested.toList().forEach { p ->
                            Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Brand.Line), color = Brand.Card, modifier = Modifier.width(132.dp)) {
                                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.clickable { onUser(p.username) }) { Avatar(p.displayName, 40, p.username) }
                                    NameLine(p.displayName, p.official, MaterialTheme.typography.labelLarge)
                                    Text(reasonText(p), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                    Button(
                                        onClick = {
                                            suggested.remove(p)
                                            scope.launch { vm.withAccount { IroncueApi.follow(it, p.username, true) } }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                                    ) { Text(tr("Follow")) }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        error?.let { e -> item { Text(e, color = Brand.Muted) } }
        if (!loading && error == null && posts.isEmpty()) item {
            if (forYou) EmptyState(
                title = tr("No posts yet"),
                body = tr("Be the first: finish a workout and tap Post. You choose every post."),
                action = tr("Start a workout"), onAction = onGoToWorkout,
            ) else EmptyState(
                title = tr("Nothing from people you follow yet"),
                body = tr("Follow a few people to see their workouts here, or look at For you."),
                action = tr("Find people"), onAction = onSearch,
                secondary = tr("For you"), onSecondary = { forYou = true },
            )
        }
        items(posts, key = { it.id }) { p ->
            StoryPostCard(
                p, vm,
                onUser = { onUser(p.username) },
                onOpen = { opened = p },
                onCopy = { copying = p },
                onChanged = { reload++ },
            )
        }
    }
    copying?.let { p -> CopyWorkoutDialog(vm, p, onStarted = { copying = null; onGoToWorkout() }, onDismiss = { copying = null }) }
    opened?.let { p -> PostDetailDialog(vm, p, onUser = { opened = null; onUser(p.username) }, onCopy = { opened = null; copying = p }, onChanged = { reload++ }, onDismiss = { opened = null }) }
}

/** The sentence at the top of a post: how much, compared to last time. */
private fun storyLine(w: IroncueApi.FeedItem): String {
    val title = w.title.ifBlank { tr("their workout") }
    return when {
        w.volumeKg <= 0 -> tr("{0} sets on {1}.", w.sets, title)
        w.changePct == null || w.changePct == 0 -> tr("Lifted {0} on {1}.", com.repwise.app.engine.PostUnits.whole(w.volumeKg, w.unit), title)
        w.changePct > 0 -> tr("Lifted {0} on {1}, {2}% more than last time.", com.repwise.app.engine.PostUnits.whole(w.volumeKg, w.unit), title, w.changePct)
        else -> tr("Lifted {0} on {1}, {2}% less than last time.", com.repwise.app.engine.PostUnits.whole(w.volumeKg, w.unit), title, -w.changePct)
    }
}

private val MUSCLE_SHADES = listOf(Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFFBFDBFE))

/**
 * A post in the feed, kept short: who and when, "Lifted 6,506 lb on Legs", a bar of sets per muscle, the top 3
 * exercises with their pictures, and reactions. Tap it for the post page (muscle chart, every exercise, records,
 * Copy workout, comments). No likes: reactions say more. [onOpen] null = this is the post page (everything shown).
 */
@Composable
private fun StoryPostCard(
    p: IroncueApi.Post, vm: MainViewModel, onUser: () -> Unit, onCopy: () -> Unit, onChanged: () -> Unit,
    preview: Boolean = false, onOpen: (() -> Unit)? = null,
    /** The official account's own posts: pin to / unpin from the top of its page. */
    onPin: (() -> Unit)? = null, pinned: Boolean = false,
    /** Your profile only: your 30-day average per group, drawn behind this workout's spider chart. */
    avg30: List<Float>? = null,
) {
    var doubleTaps by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val w = p.workout
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable(onClick = onUser), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(p.displayName, 36, p.username)
                    Column {
                        NameLine(p.displayName, p.official, MaterialTheme.typography.titleSmall)
                        Text(listOfNotNull(fmtDate(p.createdAt), w.title.ifBlank { null }?.takeIf { p.kind == "workout" }, if (p.kind == "workout") tr("{0} min", w.minutes) else null).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                    }
                }
                if (!preview) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("More")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (p.mine && onPin != null) {
                            DropdownMenuItem(text = { Text(if (pinned) tr("Unpin from profile") else tr("Pin to profile")) }, onClick = { menu = false; onPin() })
                        }
                        if (p.mine) {
                            DropdownMenuItem(text = { Text(tr("Delete post")) }, onClick = {
                                menu = false
                                scope.launch { vm.withAccount { IroncueApi.deletePost(it, p.id) }; onChanged() }
                            })
                        } else {
                            DropdownMenuItem(text = { Text(tr("Report")) }, onClick = { menu = false; reporting = true })
                            DropdownMenuItem(text = { Text(tr("Mute @{0}", p.username)) }, onClick = {
                                menu = false
                                scope.launch { vm.withAccount { IroncueApi.mute(it, p.username, true) }; onChanged() }
                            })
                            DropdownMenuItem(text = { Text(tr("Block @{0}", p.username), color = Brand.Down) }, onClick = { menu = false; confirmBlock = true })
                        }
                    }
                }
            }
            if (pinned) Text(tr("PINNED"), style = MaterialTheme.typography.labelSmall, color = Brand.Link)
            when (p.kind) {
                "text" -> Text(p.text.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                "tip" -> {
                    Text(tr("TIP OF THE WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Link)
                    Text(
                        p.tip?.let { com.repwise.app.engine.OfficialTips.text(it) } ?: tr("Update Ironcue to see this tip."),
                        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    )
                    Text(com.repwise.app.engine.OfficialTips.disclaimer, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
            if (p.kind == "workout") Column(
                // Double-tap: react 💪 (moves your reaction there; never stacks). Single tap opens the post.
                Modifier.fillMaxWidth().pointerInput(p.id) {
                    detectTapGestures(onDoubleTap = { if (!p.mine) doubleTaps++ }, onTap = { onOpen?.invoke() })
                },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (p.caption.isNotBlank()) Text(p.caption, style = MaterialTheme.typography.bodyLarge, maxLines = if (onOpen != null) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                Text(storyLine(w), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                if (w.muscles.isNotEmpty()) {
                    val total = w.muscles.take(3).sumOf { it.second }.coerceAtLeast(1)
                    Row(Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = w.muscles.take(3).joinToString { (k, n) -> "${muscleLabel(k)} $n" } + " " + tr("sets") },
                        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        w.muscles.take(3).forEachIndexed { i, (_, n) ->
                            Box(Modifier.weight(n.toFloat() / total).fillMaxHeight().clip(RoundedCornerShape(50)).background(Brand.Blue.copy(alpha = listOf(1f, 0.6f, 0.3f)[i])))
                        }
                    }
                }
                if (avg30 != null) OwnSpider(w, avg30)
                if (onOpen != null) w.exercises.filter { it.best.isNotBlank() }.take(3).forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)) { ExerciseThumb(tr(e.name), 34.dp) }
                        Text(tr(e.name), Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(com.repwise.app.engine.PostUnits.best(e.best, w.unit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            var comments by remember { mutableStateOf(false) }
            if (!preview && p.kind == "workout") ReactionRow(p, vm, doubleTaps, onComments = { if (onOpen != null) onOpen() else comments = true }, onChanged = onChanged)
            if (comments) CommentsSheet(vm, p, onDismiss = { comments = false; onChanged() })
            if (onOpen != null && !preview && p.kind == "workout") {
                TextButton(onClick = onOpen, contentPadding = PaddingValues(horizontal = 0.dp)) { Text(tr("See the whole workout"), color = Brand.Link) }
            }
        }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }) { reason ->
        scope.launch { vm.withAccount { IroncueApi.report(it, p.id, null, reason) } }
    }
    if (confirmBlock) AlertDialog(
        onDismissRequest = { confirmBlock = false },
        title = { Text(tr("Block @{0}?", p.username)) },
        text = { Text(tr("You won't see each other's posts or profiles, and any follows between you are removed. You can unblock in your profile.")) },
        confirmButton = { TextButton(onClick = {
            confirmBlock = false
            scope.launch { vm.withAccount { IroncueApi.block(it, p.username, true) }; vm.loadSocial(); onChanged() }
        }) { Text(tr("Block"), color = Brand.Down) } },
        dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text(tr("Cancel")) } },
    )
}

/**
 * The post page: the whole workout. Muscle chart, every exercise with its picture, records, badges, Copy this workout
 * and comments. Everything the feed card leaves out lives here.
 */
@Composable
internal fun PostDetailDialog(vm: MainViewModel, p: IroncueApi.Post, onUser: () -> Unit, onCopy: () -> Unit, onChanged: () -> Unit, onDismiss: () -> Unit, startComments: Boolean = false) {
    val w = p.workout
    var comments by remember { mutableStateOf(startComments) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
                StoryPostCard(p, vm, onUser = onUser, onCopy = onCopy, onChanged = { onChanged(); onDismiss() })
                Text((listOf(tr("{0} min · {1} sets", w.minutes, w.sets)) + w.muscles.take(3).map { (k, n) -> "${muscleLabel(k)} $n" } +
                    listOfNotNull(if (!w.live) tr("Added later") else null, if (w.watch) "✓ " + tr("Tracked with watch") else null)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                PostRadarAndLifts(w, liftsToo = false)
                if (w.exercises.isNotEmpty()) {
                    Text(tr("ALL EXERCISES"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontWeight = FontWeight.Bold)
                    w.exercises.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)) { ExerciseThumb(tr(e.name), 40.dp) }
                            Text(tr(e.name), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Text(listOfNotNull(if (e.sets == 1) tr("1 set") else tr("{0} sets", e.sets), e.best.ifBlank { null }?.let { tr("best {0}", com.repwise.app.engine.PostUnits.best(it, w.unit)) }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                }
                if (w.records.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    w.records.take(6).forEach { r -> GoldTag(r) }
                }
                PostBadges(w.badges)
                if (p.copyable && w.exercises.isNotEmpty() && !p.mine) {
                    Button(onClick = onCopy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Copy this workout"), fontWeight = FontWeight.ExtraBold) }
                }
                if (p.canComment || p.comments > 0) TextButton(onClick = { comments = true }) {
                    Text(if (p.comments > 0) tr("Comments · {0}", p.comments) else tr("Add a comment"))
                }
            }
        }
    }
    if (comments) CommentsSheet(vm, p, onDismiss = { comments = false; onChanged() })
}

/** A record as a gold tag (kept apart from badges so the two never look alike). */
@Composable
private fun GoldTag(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF2A2312), border = BorderStroke(1.dp, Color(0xFF5A4718))) {
        Text("★ $text", Modifier.padding(horizontal = 9.dp, vertical = 4.dp), color = Color(0xFFF5B83D), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Muscle spider chart beside the top 3 lifts. */
@Composable
private fun PostRadarAndLifts(w: IroncueApi.FeedItem, liftsToo: Boolean = true) {
    val raw = remember(w.muscles) {
        val by = w.muscles.toMap()
        fun g(vararg keys: String) = keys.sumOf { by[it] ?: 0 }
        listOf(g("chest"), g("back"), g("shoulders"), g("biceps", "triceps", "arms"), g("quads", "hamstrings", "glutes", "calves", "legs"), g("core"))
    }
    val values = remember(raw) { val top = (raw.maxOrNull() ?: 0).coerceAtLeast(1); raw.map { (it.toFloat() / top).coerceIn(0.06f, 1f) } }
    // A focused day (legs only) makes a thin line, not a shape: the muscle bar above already says it.
    val showRadar = com.repwise.app.engine.Radar.worthShowing(raw)
    val lifts = if (liftsToo) w.exercises.filter { it.best.isNotBlank() }.take(3) else emptyList()
    if (!showRadar && lifts.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showRadar) RadarChart(
            listOf(RadarSeries(values, Brand.Blue)), size = 112.dp,
            description = w.muscles.joinToString { (k, n) -> "${muscleLabel(k)} $n" },
        )
        if (lifts.isNotEmpty()) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("TOP LIFTS"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            lifts.forEach { e ->
                Row {
                    Text(tr(e.name), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(com.repwise.app.engine.PostUnits.best(e.best, w.unit), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

/** Badges earned in that workout: at most 2 figures and a "+N" chip; tap one for its card. */
@Composable
private fun PostBadges(keys: List<String>) {
    val defs = remember(keys) { keys.mapNotNull { com.repwise.app.engine.PostBadges.fromKey(it) } }
    if (defs.isEmpty()) return
    var open by remember { mutableStateOf<com.repwise.app.engine.BadgeDef?>(null) }
    var all by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        defs.take(2).forEach { d ->
            Row(Modifier.clickable { open = d }.semantics { contentDescription = tr("{0} badge", d.title()) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HexMedal(d.medal(), d.tier, true, 34.dp)
                Text(d.title(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.widthIn(max = 96.dp))
            }
        }
        if (defs.size > 2) Surface(onClick = { all = true }, shape = RoundedCornerShape(50), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
            Text("+${defs.size - 2}", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), fontWeight = FontWeight.ExtraBold, color = Brand.Link)
        }
    }
    open?.let { d ->
        AlertDialog(
            onDismissRequest = { open = null },
            icon = { HexMedal(d.medal(), d.tier, true, 88.dp) },
            title = { Text(d.title()) },
            text = { Text(d.description()) },
            confirmButton = { TextButton(onClick = { open = null }) { Text(tr("Close")) } },
        )
    }
    if (all) AlertDialog(
        onDismissRequest = { all = false },
        title = { Text(tr("Badges from this workout")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                defs.forEach { d -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { HexMedal(d.medal(), d.tier, true, 40.dp); Text(d.title()) } }
            }
        },
        confirmButton = { TextButton(onClick = { all = false }) { Text(tr("Close")) } },
    )
}

/** 💪 🔥 👏 (not on your own post) and the comments button. */
@Composable
private fun ReactionRow(p: IroncueApi.Post, vm: MainViewModel, doubleTaps: Int, onComments: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mine = remember(p.id, p.myReactions) { mutableStateMapOf<String, Boolean>().apply { IroncueApi.REACTIONS.forEach { (k, _) -> put(k, k in p.myReactions) } } }
    val counts = remember(p.id, p.reactions) { mutableStateMapOf<String, Int>().apply { putAll(p.reactions) } }
    // Reactions: the one you tap pops, and a copy floats up.
    val bumps = remember(p.id) { mutableStateMapOf<String, Int>() }
    val off = motionOff()
    // One reaction per person: tapping another moves yours there; tapping yours again removes it. Counts update at once.
    val tap: (String) -> Unit = tap@{ k ->
        if (p.mine) return@tap
        val on = mine[k] == true
        if (on) { mine[k] = false; counts[k] = ((counts[k] ?: 0) - 1).coerceAtLeast(0) }
        else {
            mine.keys.filter { mine[it] == true }.forEach { o -> mine[o] = false; counts[o] = ((counts[o] ?: 0) - 1).coerceAtLeast(0) }
            mine[k] = true; counts[k] = (counts[k] ?: 0) + 1
            if (!off) bumps[k] = (bumps[k] ?: 0) + 1
        }
        scope.launch { vm.withAccount { IroncueApi.react(it, p.id, k, !on) } }
    }
    LaunchedEffect(doubleTaps) { if (doubleTaps > 0) { if (mine["strong"] != true) tap("strong") else if (!off) bumps["strong"] = (bumps["strong"] ?: 0) + 1 } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        IroncueApi.REACTIONS.forEach { (k, emoji) ->
            val on = mine[k] == true
            val pop = remember(p.id, k) { androidx.compose.animation.core.Animatable(1f) }
            val fly = remember(p.id, k) { androidx.compose.animation.core.Animatable(1f) }
            androidx.compose.runtime.LaunchedEffect(bumps[k]) {
                if ((bumps[k] ?: 0) == 0) return@LaunchedEffect
                launch { pop.snapTo(1.3f); pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f)) }
                fly.snapTo(0f); fly.animateTo(1f, androidx.compose.animation.core.tween(900))
            }
            Box {
            Surface(
                onClick = { tap(k) },
                enabled = !p.mine,
                shape = RoundedCornerShape(50), color = if (on) Brand.BlueSoft else Color.Transparent,
                border = BorderStroke(1.dp, if (on) Brand.BlueBorder else Brand.Line),
                modifier = Modifier.heightIn(min = 36.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .semantics { contentDescription = tr("{0} reactions: {1}", emoji, counts[k] ?: 0) },
            ) {
                Text("$emoji ${counts[k] ?: 0}", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontWeight = FontWeight.Bold)
            }
            if (fly.value < 1f) Text(emoji, Modifier.align(Alignment.TopCenter).graphicsLayer { translationY = -48.dp.toPx() * fly.value; alpha = 1 - fly.value })
            }
        }
        Spacer(Modifier.weight(1f))
        if (!p.mine) {
            var saved by remember(p.id, p.saved) { mutableStateOf(p.saved) }
            IconButton(onClick = { saved = !saved; val on = saved; scope.launch { vm.withAccount { IroncueApi.save(it, p.id, on) } } }) {
                Icon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, if (saved) tr("Saved") else tr("Save post"), tint = if (saved) Brand.Blue else Brand.Muted)
            }
        }
        if (p.canComment || p.comments > 0) TextButton(onClick = onComments) { Text(when (p.comments) { 0 -> tr("Comment"); 1 -> tr("View 1 comment"); else -> tr("View all {0} comments", p.comments) }) }
    }
}

/**
 * Comments like Instagram (approved Dec 14): caption on top, avatar + bold username + text + time, the input bar
 * pinned at the bottom, long-press to delete or report. "Who can comment" lives in You → Privacy now.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CommentsSheet(vm: MainViewModel, p: IroncueApi.Post, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val list = remember { mutableStateListOf<IroncueApi.Comment>() }
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var reload by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var reporting by remember { mutableStateOf<IroncueApi.Comment?>(null) }
    var menuFor by remember { mutableStateOf<IroncueApi.Comment?>(null) }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        val r = vm.withAccount { IroncueApi.comments(it, p.id) }
        list.clear(); if (r is Result.Ok) list.addAll(r.value)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Brand.Card, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(when (list.size) { 0 -> tr("Comments"); 1 -> tr("1 comment"); else -> tr("{0} comments", list.size) },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(tr("Close"), color = Brand.Link, fontWeight = FontWeight.Bold) }
            }
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (p.caption.isNotBlank()) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(p.displayName, 36, p.username)
                        Text(androidx.compose.ui.text.buildAnnotatedString {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(p.username); pop(); append("  "); append(p.caption)
                        }, style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(color = Brand.Line)
                }
                if (list.isEmpty()) Text(tr("No comments yet."), color = Brand.Muted)
                list.forEach { c ->
                    Box {
                        Row(Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { menuFor = c }),
                            verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Avatar(c.displayName, 36, c.username)
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(c.username, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    if (c.official) OfficialBadge()
                                    Text(shortAgo(c.at), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                Text(c.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        DropdownMenu(expanded = menuFor == c, onDismissRequest = { menuFor = null }) {
                            if (c.canDelete) DropdownMenuItem(text = { Text(tr("Delete")) }, onClick = {
                                menuFor = null; scope.launch { vm.withAccount { IroncueApi.deleteComment(it, c.id) }; reload++ }
                            })
                            if (!c.mine) DropdownMenuItem(text = { Text(tr("Report")) }, onClick = { menuFor = null; reporting = c })
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            HorizontalDivider(color = Brand.Line)
            if (p.canComment) {
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("💪", "🔥", "👏", "😅", "🎉").forEach { e ->
                        Surface(onClick = { if (text.length + e.length <= 300) text += e }, shape = CircleShape, color = Brand.Page, border = BorderStroke(1.dp, Brand.Line)) {
                            Text(e, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(me?.displayName ?: "?", 36, me?.username)
                    OutlinedTextField(text, { text = it.filter { ch -> !ch.isISOControl() || ch == '\n' }.take(300) }, Modifier.weight(1f),
                        placeholder = { Text(tr("Add a comment…")) }, maxLines = 4, shape = RoundedCornerShape(26.dp))
                    val ready = text.isNotBlank() && !sending
                    TextButton(enabled = ready, onClick = {
                        error = null; sending = true
                        scope.launch {
                            val r = vm.withAccount { IroncueApi.addComment(it, p.id, text.trim()) }
                            if (r is Result.Ok) { text = ""; reload++ } else error = r.problem() ?: tr("Couldn't post that comment.")
                            sending = false
                        }
                    }) { Text(tr("Post"), fontWeight = FontWeight.Bold, color = if (ready) Brand.Link else Brand.Muted) }
                }
            } else if (!p.mine) Text(tr("Comments are limited on this post."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
        }
    }
    reporting?.let { c ->
        ReportDialog(onDismiss = { reporting = null }) { reason -> scope.launch { vm.withAccount { IroncueApi.reportComment(it, c.id, reason) } } }
    }
}

/** Copy a posted workout: their exercises, sets and reps; your own weights. */
@Composable
private fun CopyWorkoutDialog(vm: MainViewModel, p: IroncueApi.Post, onStarted: () -> Unit, onDismiss: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Copy \"{0}\"", p.workout.title.ifBlank { tr("workout") })) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.workout.exercises.take(20).forEach { e ->
                    Row {
                        Text(e.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${e.sets} × ${if (e.reps > 0) e.reps else 10}", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    }
                }
                Surface(shape = RoundedCornerShape(10.dp), color = Brand.BlueSoft) {
                    Text(
                        tr("Their weights stay theirs. Your coach picks a starting weight for you from your own history; lift by your own capacity."),
                        Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk,
                    )
                }
                if (saved) Text(tr("Saved to My routines (Programs tab)."), color = Brand.Up, style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.copyWorkout(p, start = true, onStarted = onStarted) { e -> error = e } }) { Text(tr("Start now")) }
        },
        dismissButton = {
            if (saved) TextButton(onClick = onDismiss) { Text(tr("Done")) }
            else TextButton(onClick = { vm.copyWorkout(p, start = false, onStarted = {}) { e -> if (e == null) saved = true else error = e } }) { Text(tr("Save as routine")) }
        },
    )
}

// ---------------------------------------------------------------- search and suggestions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchDialog(vm: MainViewModel, onUser: (String) -> Unit, onOpenPrograms: () -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(0) } // 0 people, 1 routines, 2 programs
    val people = remember { mutableStateListOf<IroncueApi.Person>() }
    val routines = remember { mutableStateListOf<IroncueApi.FoundRoutine>() }
    val suggested = remember { mutableStateListOf<IroncueApi.Person>() }
    val following = remember { mutableStateMapOf<String, Boolean>() }
    var openRoutine by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val q = query.trim().removePrefix("@")

    LaunchedEffect(Unit) {
        val r = vm.withAccount { IroncueApi.suggestions(it) }
        if (r is Result.Ok) suggested.addAll(r.value)
    }
    LaunchedEffect(q, kind) {
        people.clear(); routines.clear()
        if (q.length < 2 || kind == 2) return@LaunchedEffect
        kotlinx.coroutines.delay(350) // wait for typing to pause
        loading = true
        if (kind == 0) {
            val r = vm.withAccount { IroncueApi.searchPeople(it, q) }
            if (r is Result.Ok) people.addAll(r.value)
        } else {
            val r = vm.withAccount { IroncueApi.searchRoutines(it, q) }
            if (r is Result.Ok) routines.addAll(r.value)
        }
        loading = false
    }
    fun toggle(p: IroncueApi.Person) {
        val now = !(following[p.username] ?: p.isFollowing)
        following[p.username] = now
        scope.launch { vm.withAccount { IroncueApi.follow(it, p.username, now) } }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
                    OutlinedTextField(
                        query, { query = it.take(40) }, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text(tr("Search people and routines")) },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr("People"), tr("Routines"), tr("Programs")).forEachIndexed { i, l -> FilterChip(selected = kind == i, onClick = { kind = i }, label = { Text(l) }) }
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    when (kind) {
                        0 -> {
                            if (q.length >= 2) {
                                if (!loading && people.isEmpty()) item { Text(tr("No one found."), color = Brand.Muted) }
                                items(people, key = { "p" + it.username }) { p ->
                                    PersonRow(p, p.level?.let { tr("Level {0}", it) } ?: "", following[p.username] ?: p.isFollowing, { onUser(p.username) }) { toggle(p) }
                                }
                            } else {
                                item { Text(tr("People you may know"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp)) }
                                if (suggested.isEmpty()) item { Text(tr("Suggestions appear as more people join and post."), color = Brand.Muted) }
                                items(suggested, key = { "s" + it.username }) { p ->
                                    PersonRow(p, reasonText(p), following[p.username] ?: false, { onUser(p.username) }) { toggle(p) }
                                }
                            }
                        }
                        1 -> {
                            if (q.length < 2) item { Text(tr("Type a routine name, like \"push\" or \"legs\"."), color = Brand.Muted) }
                            else if (!loading && routines.isEmpty()) item { Text(tr("No shared routines found."), color = Brand.Muted) }
                            items(routines, key = { it.code }) { r ->
                                Surface(onClick = { openRoutine = r.code }, shape = RoundedCornerShape(12.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                        Text(r.name, style = MaterialTheme.typography.titleSmall)
                                        Text(tr("{0} exercises · by @{1}", r.exercises, r.by), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                }
                            }
                        }
                        else -> {
                            val list = com.repwise.app.engine.ProgramCatalog.all.filter { q.isBlank() || it.name.contains(q, ignoreCase = true) }
                            items(list, key = { it.id }) { prog ->
                                Surface(onClick = onOpenPrograms, shape = RoundedCornerShape(12.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                        Text(prog.name, style = MaterialTheme.typography.titleSmall)
                                        Text(tr("Open in Programs"), style = MaterialTheme.typography.bodySmall, color = Brand.Link)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            tr("Private profiles and people you've blocked never show up in search or suggestions."),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }
    openRoutine?.let { c -> SharedRoutineDialog(vm, c) { openRoutine = null } }
}

@Composable
private fun PersonRow(p: IroncueApi.Person, detail: String, isFollowing: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(1f).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(p.displayName, 40, p.username)
            Column {
                NameLine(p.displayName, p.official, MaterialTheme.typography.titleSmall)
                Text(listOf("@${p.username}", detail).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (isFollowing) OutlinedButton(onClick = onToggle) { Text(tr("Following")) }
        else Button(onClick = onToggle) { Text(tr("Follow")) }
    }
}

// ---------------------------------------------------------------- boards

@Composable
private fun BoardsSection(vm: MainViewModel, onUser: (String) -> Unit, onSettings: () -> Unit) {
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    var improvers by rememberSaveable { mutableStateOf(false) }
    var scope by rememberSaveable { mutableStateOf("everyone") }
    var board by remember { mutableStateOf<IroncueApi.Board?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(improvers, scope, profile?.onBoards) {
        error = null
        when (val r = vm.withAccount { IroncueApi.board(it, improvers, scope) }) {
            is Result.Ok -> board = r.value
            else -> error = r.problem()
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !improvers, onClick = { improvers = false }, label = { Text(tr("Most consistent")) })
                    FilterChip(selected = improvers, onClick = { improvers = true }, label = { Text(tr("Biggest improvers")) })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("everyone" to tr("Everyone"), "following" to tr("Following"), "gym" to tr("My gym"), "level" to tr("My level")).forEach { (k, l) ->
                        FilterChip(selected = scope == k, onClick = { scope = k }, label = { Text(l) })
                    }
                }
            }
        }
        if (board?.onBoards == false) item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (profile?.public == true) tr("You're not on the boards. Turn on \"Show me on boards\" in your profile to join.")
                        else tr("Make a public profile and turn on \"Show me on boards\" to join."),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk,
                    )
                    Button(onClick = onSettings) { Text(tr("Settings")) }
                }
            }
        }
        if (scope == "gym" && profile?.gym == null) item {
            Text(tr("Add your gym in your profile to see people who train there."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
        // ---- your place, and what it takes to pass the next person
        board?.youRank?.let { rank ->
            val b = board!!
            item(key = "you") {
                Surface(shape = RoundedCornerShape(18.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr("You're #{0}", rank), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Brand.BlueInk)
                            Text(passText(b, improvers), style = MaterialTheme.typography.bodyMedium, color = Brand.BlueInk)
                        }
                        Text(boardValue(b.youValue ?: 0.0, improvers), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Brand.BlueInk)
                    }
                }
            }
        }
        item(key = "board") {
            val b = board
            when {
                error != null -> Text(error!!, color = Brand.Muted)
                b == null -> CircularProgressIndicator(Modifier.padding(16.dp))
                b.entries.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("No one here yet. You could be the first."), color = Brand.Muted)
                    if (!b.onBoards) OutlinedButton(onClick = onSettings, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Show me on the boards")) }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val top = b.entries.take(3)
                    if (top.size == 3) Podium(top, improvers) { onUser(it) }
                    val rest = if (top.size == 3) b.entries.drop(3) else b.entries
                    if (rest.isNotEmpty()) Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(8.dp)) {
                            rest.forEach { e ->
                                BoardRow(e.rank, e.displayName, if (improvers) "" else tr("Goal {0}×/week", e.goal), boardValue(e.value, improvers), e.mine,
                                    weeks = if (improvers) null else e.value.toInt()) { onUser(e.username) }
                            }
                        }
                    }
                }
            }
        }
        if (!improvers) item {
            Text(
                tr("Weeks in a row hitting your own weekly goal. Miss a week and it starts again, so anyone can climb. Only people who opt in are shown."),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
        if (improvers) item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                Text(
                    tr("Ranks the % gain in estimated strength over 30 days, against your own start. A beginner adding 20% beats a strong lifter adding 2%. Impossible jumps are left out."),
                    Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk,
                )
            }
        }
    }
}

/** "1 more week on goal to pass #13" / "+2.5% more to pass #13" / "You're on top. Keep it going." */
private fun passText(b: IroncueApi.Board, improvers: Boolean): String {
    val you = b.youValue ?: 0.0
    val next = b.nextValue ?: return tr("You're on top. Keep it going.")
    val rank = b.nextRank ?: return tr("You're on top. Keep it going.")
    return if (improvers) {
        val gap = java.math.BigDecimal(next - you + 0.1).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        tr("+{0}% more to pass #{1}", gap, rank)
    } else {
        val weeks = (next - you).toInt() + 1
        if (weeks == 1) tr("1 more week on goal to pass #{0}", rank) else tr("{0} more weeks on goal to pass #{1}", weeks, rank)
    }
}

/** The top 3: second, first, third, on steps of different heights. */
@Composable
private fun Podium(top: List<IroncueApi.BoardEntry>, improvers: Boolean, onUser: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        listOf(1 to 72.dp, 0 to 96.dp, 2 to 56.dp).forEach { (i, h) ->
            val e = top[i]
            Column(Modifier.weight(1f).clickable(enabled = !e.mine) { onUser(e.username) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(e.displayName, if (i == 0) 52 else 42, e.username)
                Text(if (e.mine) tr("You") else e.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp))
                Text(boardValue(e.value, improvers), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    color = if (i == 0) Brand.Blue else Brand.BlueSoft,
                    modifier = Modifier.fillMaxWidth().height(h).padding(top = 6.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${e.rank}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
                            color = if (i == 0) Color.White else Brand.BlueInk)
                    }
                }
            }
        }
    }
}

private fun boardValue(v: Double, improvers: Boolean): String =
    if (improvers) "+" + java.math.BigDecimal(v).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"
    else tr("{0} wk", v.toInt())

@Composable
private fun BoardRow(rank: Int, name: String, detail: String, value: String, mine: Boolean, weeks: Int? = null, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
            .background(if (mine) Brand.BlueSoft else Color.Transparent).clickable(enabled = !mine, onClick = onOpen).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("$rank", Modifier.width(28.dp), fontWeight = FontWeight.ExtraBold, color = Brand.Muted, textAlign = TextAlign.Center)
        Avatar(name, 34)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            // Weeks on goal as dots (up to 8), easier to compare than a bare number.
            if (weeks != null && weeks > 0) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 3.dp)) {
                repeat(minOf(weeks, 8)) { Box(Modifier.size(7.dp).clip(CircleShape).background(Brand.Up)) }
                if (weeks > 8) Text("+${weeks - 8}", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            }
        }
        Text(value, fontWeight = FontWeight.Bold, color = Brand.Link)
    }
}

// ---------------------------------------------------------------- monthly challenges

private fun challengeTitle(kind: String, target: Int): String = when (kind) {
    "workouts" -> tr("{0} workouts this month", target)
    "sets" -> tr("{0} sets this month", target)
    else -> tr("Set {0} records this month", target)
}
private fun challengeBlurb(kind: String, target: Int): String = when (kind) {
    "workouts" -> tr("Any workout counts. Finish {0} to earn this month's badge.", target)
    "sets" -> tr("Every completed set counts, across all your workouts.")
    else -> tr("Any new personal record counts: heavier, more reps, or a higher estimated max.")
}
private fun badgeLabel(id: String): String = runCatching {
    val ym = java.time.YearMonth.parse(id.substring(0, 7))
    ym.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()).uppercase()
}.getOrElse { "?" }

@Composable
private fun ChallengesSection(vm: MainViewModel) {
    val data by vm.communityChallenges.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    val local = remember(data) { vm.monthProgress() }
    LaunchedEffect(Unit) { vm.loadChallenges() }
    val d = data
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "first-week") { FirstWeekCard(vm) }
        item(key = "own") { OwnChallengesBlock(vm, canCreate = me?.public == true) }
        if (d == null) { item { CircularProgressIndicator() }; return@LazyColumn }
        val main = d.list.firstOrNull { it.kind == "workouts" }
        main?.let { c ->
            item {
                val progress = if (c.joined) (local[c.kind] ?: c.progress) else 0
                val daysLeft = ((c.endsAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF1E3A8A)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row {
                            Text(tr("THIS MONTH'S CHALLENGE"), style = MaterialTheme.typography.labelMedium, color = Color(0xFFC3D4FF), modifier = Modifier.weight(1f))
                            Text(tr("{0} days left", daysLeft), style = MaterialTheme.typography.labelMedium, color = Color(0xFFC3D4FF))
                        }
                        Text(challengeTitle(c.kind, c.target), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text(challengeBlurb(c.kind, c.target), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E7FF))
                        Row {
                            Text(if (c.joined) tr("{0} of {1} done", progress.coerceAtMost(c.target), c.target) else tr("Not joined yet"), color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(tr("{0} joined", c.members), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        if (c.joined) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(c.target) { i -> Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(6.dp)).background(if (i < progress) Color(0xFF8AB4FF) else Color(0xFF2E3D66))) }
                            }
                        }
                        if (c.following > 0) Text(if (c.following == 1) tr("1 person you follow is in it.") else tr("{0} people you follow are in it.", c.following), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E7FF))
                        if (c.joined) TextButton(onClick = { vm.joinChallenge(c.id, false) }) { Text(tr("Leave"), color = Color(0xFFC3D4FF)) }
                        else Button(onClick = { vm.joinChallenge(c.id, true) }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Join")) }
                    }
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Also this month"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    d.list.filter { it.kind != "workouts" }.forEach { c ->
                        val progress = if (c.joined) (local[c.kind] ?: c.progress) else 0
                        Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(challengeTitle(c.kind, c.target), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (c.joined) tr("{0} of {1} · {2} joined", progress.coerceAtMost(c.target), c.target, c.members) else tr("{0} joined", c.members),
                                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                                )
                            }
                            if (c.joined) OutlinedButton(onClick = { vm.joinChallenge(c.id, false) }) { Text(tr("Leave")) }
                            else Button(onClick = { vm.joinChallenge(c.id, true) }) { Text(tr("Join")) }
                        }
                    }
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Your badges"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (d.badges.isEmpty()) Text(tr("Finish a challenge to earn its badge."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        d.badges.forEach { id ->
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1E3A8A)), contentAlignment = Alignment.Center) {
                                Text(badgeLabel(id), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(tr("Joining shares only your count for this month (workouts, sets or records), never your workouts."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

// ---------------------------------------------------------------- profile and privacy

@Composable
fun ProfileEditor(vm: MainViewModel, asPage: Boolean = false, onDismiss: () -> Unit) {
    val current by vm.socialProfile.collectAsStateWithLifecycle()
    val blocked by vm.blockedUsers.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val socialLoaded by vm.socialLoaded.collectAsStateWithLifecycle()
    if (account != null && !socialLoaded) {
        // Wait for your profile, so the editor never starts (or saves) with an empty name.
        LaunchedEffect(Unit) { vm.loadSocial() }
        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var username by remember { mutableStateOf(current?.username ?: "") }
    var name by remember { mutableStateOf(current?.displayName ?: account?.name?.split(" ")?.firstOrNull().orEmpty()) }
    var gym by remember { mutableStateOf(current?.gym ?: "") }
    var public by remember { mutableStateOf(current?.public ?: true) }
    var discoverable by remember { mutableStateOf(current?.discoverable ?: true) }
    var onBoards by remember { mutableStateOf(current?.onBoards ?: false) }
    var showProgram by remember { mutableStateOf(current?.showProgram ?: true) }
    var allowCopy by remember { mutableStateOf(current?.allowCopy ?: true) }
    var agreed by remember { mutableStateOf(current != null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickToFollow by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (pickToFollow) {
        PickToFollowDialog(vm, onDone = { pickToFollow = false; onDismiss() })
        return
    }
    val save: () -> Unit = save@{
                if (!IroncueApi.USERNAME.matches(username)) { error = tr("Usernames are 3–20 letters, numbers, dots or underscores."); return@save }
                busy = true; error = null
                scope.launch {
                    val p = IroncueApi.Profile(username, name.trim(), public, discoverable, onBoards, showProgram, gym.trim().ifBlank { null }, allowCopy, current?.commentsMode ?: "followers")
                    val r = vm.withAccount { IroncueApi.setProfile(it, p) }
                    busy = false
                    if (r is Result.Ok) {
                        val firstTime = current == null && r.value.public
                        vm.setSocialProfile(r.value); vm.syncCommunity(force = true)
                        if (firstTime && vm.shouldShowPickToFollow()) pickToFollow = true else onDismiss()
                    } else error = r.problem()
                }
}
    val form: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = if (asPage) Modifier else Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                if (!asPage && current?.public == true) PhotoEditor(vm)
                OutlinedTextField(username, { username = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '.' }.take(20) },
                    label = { Text(tr("Username")) }, prefix = { Text("@") }, singleLine = true, enabled = current?.official != true)
                OutlinedTextField(name, { name = it.filter { c -> !c.isISOControl() }.take(40) }, label = { Text(tr("Display name")) }, singleLine = true)
                OutlinedTextField(gym, { gym = it.filter { c -> !c.isISOControl() }.take(40) }, label = { Text(tr("Gym (optional)")) }, singleLine = true,
                    supportingText = { Text(tr("Just a name you type. Ironcue never uses your location.")) })
                Toggle(tr("Public profile"), tr("Anyone on Ironcue can see your profile and the workouts you post."), public) { public = it }
                Toggle(tr("Show up in search and suggestions"), tr("People can find you by name, program or gym."), discoverable, enabled = public) { discoverable = it }
                Toggle(tr("Show me on boards"), tr("Most consistent and Biggest improvers. Shares your streak and 30-day change only."), onBoards, enabled = public) { onBoards = it }
                Toggle(tr("Show my program"), tr("Lets people see and start the program you follow."), showProgram, enabled = public) { showProgram = it }
                Toggle(tr("Let people copy my workouts"), tr("Shows Copy workout on your posts. Off: people see your posts but can't copy them."), allowCopy, enabled = public) { allowCopy = it }
                if (current?.public == true) DuelSettingRows(vm)
                if (current == null) Row(verticalAlignment = Alignment.Top, modifier = Modifier.clickable { agreed = !agreed }) {
                    Checkbox(agreed, { agreed = it })
                    Text(tr("I agree to the community rules: no offensive, hateful, sexual or dangerous content, no harassment, no ads or links. Breaking them gets posts removed or accounts banned."), style = MaterialTheme.typography.bodySmall)
                }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                if (blocked.isNotEmpty()) {
                    Text(tr("Blocked"), style = MaterialTheme.typography.labelLarge)
                    blocked.forEach { u ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("@$u", Modifier.weight(1f))
                            TextButton(onClick = { scope.launch { vm.withAccount { IroncueApi.block(it, u, false) }; vm.loadSocial() } }) { Text(tr("Unblock")) }
                        }
                    }
                }
                if (current != null) TextButton(onClick = { confirmDelete = true }) { Text(tr("Delete my profile and posts"), color = Brand.Down) }
            }
    }
    if (asPage) {
        // Full page from You → Profile: big avatar, then the same fields.
        Column(Modifier.fillMaxSize().background(Brand.Page)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) }
                Text(tr("Profile"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(enabled = !busy && agreed && name.isNotBlank(), onClick = save) { Text(tr("Save"), fontWeight = FontWeight.ExtraBold) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoEditor(vm)
                form()
            }
        }
    } else AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Your public profile")) },
        text = { form() },
        confirmButton = { TextButton(enabled = !busy && agreed && name.isNotBlank(), onClick = save) { Text(tr("Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr("Delete your public profile?")) },
        text = { Text(tr("Your profile, posts, likes, follows, board numbers and challenge entries are deleted. Your workouts in the app aren't affected.")) },
        confirmButton = { TextButton(onClick = {
            confirmDelete = false
            scope.launch { vm.withAccount { IroncueApi.deleteProfile(it) }; vm.setSocialProfile(null); onDismiss() }
        }) { Text(tr("Delete"), color = Brand.Down) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } },
    )
}

@Composable
private fun Toggle(title: String, sub: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) Brand.Ink else Brand.Muted)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(on && enabled, onChange, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserPageDialog(vm: MainViewModel, username: String, onOpenPrograms: () -> Unit, onGoToWorkout: () -> Unit, onDismiss: () -> Unit,
    /** Embedded = your own profile as the You tab: no dialog and no top bar (the tab has its own). */
    embedded: Boolean = false, onEdit: (() -> Unit)? = null, onBadges: (() -> Unit)? = null) {
    var grid by remember { mutableStateOf(true) }
    var page by remember { mutableStateOf<IroncueApi.UserPage?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var reporting by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf<IroncueApi.Post?>(null) }
    var opened by remember { mutableStateOf<IroncueApi.Post?>(null) }
    var duelWith by remember { mutableStateOf(false) }
    var comparing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(username, reload) {
        val r = vm.withAccount { IroncueApi.userPage(it, username) }
        if (r is Result.Ok) page = r.value else error = if (r is Result.Rejected && r.code == 404) tr("This profile isn't available.") else r.problem()
    }
    UserPageShell(embedded, onDismiss) shell@{
                if (!embedded) TopAppBar(
                    title = { Text("@$username") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                    actions = { if (page?.mine == false) TextButton(onClick = { reporting = true }) { Text(tr("Report")) } },
                )
                val p = page
                if (p == null) {
                    Text(error ?: tr("Loading…"), Modifier.padding(16.dp), color = Brand.Muted)
                    return@shell
                }
                // Your own posts only: the average of the last 30 days, drawn faintly behind each workout's chart.
                val avg30 = if (p.mine && embedded) ownAverage(p.posts) else null
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!p.mine) p.founder?.let { n -> item(key = "founder") { FounderBadge(n) } }
                    if (p.official) item {
                        // The official account's banner.
                        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Blue) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.Verified, null, tint = Color.White)
                                Column {
                                    Text(tr("Official Ironcue account"), color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(tr("Weekly tips and news from the Ironcue team."), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (p.mine) LifterCard(p, programName(p.programId)) else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Avatar(p.displayName, 64, p.username)
                                Column {
                                    NameLine(p.displayName, p.official, MaterialTheme.typography.titleLarge, bold = true)
                                    Text(listOfNotNull(p.level?.let { tr("Level {0}", it) }, programName(p.programId)).joinToString(" · "), color = Brand.Muted)
                                    p.gym?.let { Text(tr("Trains at {0}", it), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                                }
                            }
                            Row(Modifier.fillMaxWidth()) {
                                listOfNotNull(
                                    p.streak?.takeIf { it > 0 }?.let { tr("{0} wk", it) to tr("Streak") },
                                    "${p.followers}" to tr("Followers"),
                                    "${p.following}" to tr("Following"),
                                    "${p.posts.size}" to tr("Posts"),
                                ).forEach { (v, l) ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(v, style = com.repwise.app.ui.theme.numberStyle(34))
                                        Text(l, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                }
                            }
                            if (p.mine && onEdit != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                val quiet = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Line, contentColor = Brand.Ink)
                                Button(onClick = onEdit, Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp), colors = quiet) { Text(tr("Edit profile"), fontWeight = FontWeight.Bold, maxLines = 1) }
                                Button(onClick = { ShareCards.shareLifter(ctx, p.displayName, p.username, p.level ?: 1, programName(p.programId), p.topLifts.map { tr(it.name) to "${Units.w(it.kg)} × ${it.reps}" }) },
                                    Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp), colors = quiet) { Text(tr("Share card"), fontWeight = FontWeight.Bold, maxLines = 1) }
                            }
                            if (p.mine && onBadges != null) BadgeShelf(vm, onBadges)
                            if (!p.mine) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (p.isFollowing) OutlinedButton(onClick = { scope.launch { vm.withAccount { IroncueApi.follow(it, username, false) }; reload++ } }, Modifier.weight(1f)) { Text(tr("Following")) }
                                else Button(onClick = { scope.launch { vm.withAccount { IroncueApi.follow(it, username, true) }; reload++ } }, Modifier.weight(1f)) { Text(tr("Follow")) }
                                programName(p.programId)?.let { FilledTonalButton(onClick = onOpenPrograms, modifier = Modifier.weight(1f)) { Text(tr("See program"), maxLines = 1) } }
                            }
                            if (!p.mine) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { duelWith = true }, Modifier.weight(1f).heightIn(min = 44.dp)) { Text(tr("Duel"), maxLines = 1) }
                                OutlinedButton(onClick = { comparing = true }, Modifier.weight(1f).heightIn(min = 44.dp)) { Text(tr("Compare"), maxLines = 1) }
                            }
                            if (duelWith) StartDuelDialog(vm, username, p.displayName) { duelWith = false }
                            if (comparing) CompareDialog(vm, username) { comparing = false }
                        }
                    }
                    if (!p.mine && p.topLifts.isNotEmpty()) item(key = "toplifts") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr("TOP LIFTS"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                p.topLifts.forEach { l ->
                                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF2A2312),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF5A4718)), modifier = Modifier.weight(1f)) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(tr(l.name).uppercase(), color = Color(0xFFF5B83D), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                            Text(Units.w(l.kg), color = Color.White, style = com.repwise.app.ui.theme.numberStyle(22), maxLines = 1)
                                            Text("× ${l.reps}", color = Color(0xFFA3A7AF), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val pinId = p.pinned?.id
                    val pinFor: (IroncueApi.Post) -> (() -> Unit)? = { post ->
                        if (p.mine) ({ scope.launch { vm.withAccount { IroncueApi.pinPost(it, if (pinId == post.id) null else post.id) }; reload++ } })
                        else null
                    }
                    p.pinned?.let { pinnedPost ->
                        item(key = "pinned") {
                            StoryPostCard(pinnedPost, vm, onUser = {}, onOpen = { opened = pinnedPost }, onCopy = { copying = pinnedPost }, onChanged = { reload++ }, onPin = pinFor(pinnedPost), pinned = true, avg30 = avg30)
                        }
                    }
                    item(key = "gridswitch") {
                        Segments(listOf(true to tr("Grid"), false to tr("List")), grid) { grid = it }
                    }
                    if (grid) {
                        // Profile grid (approved Dec 14): one tile per workout; tap to open it.
                        p.posts.filter { it.id != pinId && it.kind == "workout" }.chunked(3).forEachIndexed { r, row ->
                            item(key = "grid$r") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { post -> PostTile(post, Modifier.weight(1f)) { opened = post } }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else items(p.posts.filter { it.id != pinId }, key = { it.id }) { post ->
                        StoryPostCard(post, vm, onUser = {}, onOpen = { opened = post }, onCopy = { copying = post }, onChanged = { reload++ }, onPin = pinFor(post), avg30 = avg30)
                    }
                }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }, photo = Photos.of(username) != null) { reason ->
        scope.launch { vm.withAccount { if (reason == "photo") IroncueApi.reportPhoto(it, username) else IroncueApi.report(it, null, username, reason) } }
    }
    copying?.let { p -> CopyWorkoutDialog(vm, p, onStarted = { copying = null; onGoToWorkout() }, onDismiss = { copying = null }) }
    opened?.let { p -> PostDetailDialog(vm, p, onUser = { opened = null }, onCopy = { opened = null; copying = p }, onChanged = {}, onDismiss = { opened = null }) }
}

@Composable
fun ReportDialog(onDismiss: () -> Unit, photo: Boolean = false, onReport: (String) -> Unit) {
    val reasons = listOfNotNull(if (photo) "photo" to tr("Their photo") else null, "spam" to tr("Spam or advertising"), "offensive" to tr("Offensive or hateful"), "harassment" to tr("Harassment or bullying"),
        "unsafe" to tr("Dangerous advice or content"), "fake" to tr("Looks fake (impossible numbers)"), "other" to tr("Something else"))
    var pick by remember { mutableStateOf("offensive") }
    var sent by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (sent) tr("Thanks for reporting") else tr("Report")) },
        text = {
            if (sent) Text(tr("We'll review it within 24 hours. You can also block this person so you don't see their posts."))
            else Column {
                reasons.forEach { (k, label) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { pick = k }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = pick == k, onClick = { pick = k })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            if (sent) TextButton(onClick = onDismiss) { Text(tr("Done")) }
            else TextButton(onClick = { sent = true; onReport(pick) }) { Text(tr("Send report")) }
        },
        dismissButton = { if (!sent) TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

// ---------------------------------------------------------------- post a finished workout

/**
 * Post a workout: a live preview of the post exactly as others see it, what to show, a caption,
 * then Post. Afterwards: view it on your profile, or undo for 10 seconds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostComposer(vm: MainViewModel, summary: org.json.JSONObject, share: com.repwise.app.ShareSummary? = null, onDismiss: () -> Unit) {
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var showExercises by remember { mutableStateOf(true) }
    var showRecords by remember { mutableStateOf(true) }
    var showMuscles by remember { mutableStateOf(true) }
    var showBadges by remember { mutableStateOf(true) }
    var audience by remember { mutableStateOf("everyone") }
    var commentsMode by remember { mutableStateOf("followers") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var postedId by remember { mutableStateOf<String?>(null) }
    var undoLeft by remember { mutableStateOf(0) }
    var undone by remember { mutableStateOf(false) }
    var viewProfile by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val hasRecords = (summary.optJSONArray("records")?.length() ?: 0) > 0
    val hasMuscles = (summary.optJSONArray("muscles")?.length() ?: 0) > 0
    val badgeCount = summary.optJSONArray("badges")?.length() ?: 0
    val shown = remember(showExercises, showRecords, showMuscles, showBadges) {
        org.json.JSONObject(summary.toString()).apply {
            if (!showExercises) put("exercises", org.json.JSONArray())
            if (!showRecords) put("records", org.json.JSONArray())
            if (!showMuscles) put("muscles", org.json.JSONArray())
            if (!showBadges) put("badges", org.json.JSONArray())
        }
    }
    val preview = remember(shown, caption, profile) {
        IroncueApi.previewPost(shown, profile?.username ?: "you", profile?.displayName ?: tr("You"), caption.trim())
    }
    LaunchedEffect(postedId) {
        if (postedId == null) return@LaunchedEffect
        undoLeft = 10
        while (undoLeft > 0) { kotlinx.coroutines.delay(1_000); undoLeft-- }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(if (postedId != null) tr("Posted") else tr("Post to the community")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Close")) } },
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (postedId != null || undone) {
                        Surface(shape = RoundedCornerShape(16.dp), color = if (undone) Brand.Card else Brand.BlueSoft, border = BorderStroke(1.dp, Brand.Line)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (undone) tr("Post removed.") else tr("Your workout is on your profile."),
                                    style = MaterialTheme.typography.titleSmall, color = if (undone) Brand.Ink else Brand.BlueInk,
                                )
                                if (!undone) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { viewProfile = true }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("View on profile")) }
                                    if (undoLeft > 0) OutlinedButton(onClick = {
                                        val id = postedId ?: return@OutlinedButton
                                        scope.launch { vm.withAccount { IroncueApi.deletePost(it, id) }; undone = true; postedId = null }
                                    }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Undo ({0})", undoLeft)) }
                                }
                                TextButton(onClick = onDismiss) { Text(tr("Done")) }
                            }
                        }
                    }
                    if (postedId == null && !undone) {
                        Text(tr("Preview"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                        StoryPostCard(preview, vm, onUser = {}, onCopy = {}, onChanged = {}, preview = true)
                        OutlinedTextField(
                            caption, { caption = it.filter { c -> !c.isISOControl() }.take(140) }, Modifier.fillMaxWidth(),
                            label = { Text(tr("Caption (optional)")) }, minLines = 2, maxLines = 4,
                            supportingText = { Text("${caption.length}/140") },
                        )
                        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text(tr("Show on the post"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
                                Toggle2(tr("Exercises and best sets"), showExercises) { showExercises = it }
                                if (hasRecords) Toggle2(tr("Records"), showRecords) { showRecords = it }
                                if (hasMuscles) Toggle2(tr("Muscle chart"), showMuscles) { showMuscles = it }
                                if (badgeCount > 0) Toggle2(tr("Badges ({0} earned in this workout)", badgeCount), showBadges) { showBadges = it }
                            }
                        }
                        Text(tr("Who can see this"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("everyone" to tr("Everyone"), "followers" to tr("Followers"), "close" to tr("Close friends")).forEach { (k, l) ->
                                PillChip(l, audience == k) { audience = k }
                            }
                        }
                        Text(tr("Who can comment"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("everyone" to tr("Everyone"), "followers" to tr("Followers"), "close" to tr("Close friends"), "off" to tr("Off")).forEach { (k, l) ->
                                PillChip(l, commentsMode == k) { commentsMode = k }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Public, null, tint = Brand.Muted, modifier = Modifier.size(18.dp))
                            Text(
                                when (audience) {
                                    "followers" -> tr("Only your followers see this. No body or health data.")
                                    "close" -> tr("Only your close friends see this. No body or health data.")
                                    else -> tr("Public · anyone on Ironcue can see this. No body or health data.")
                                },
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            )
                        }
                        error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                if (postedId == null && !undone) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                busy = true; error = null
                                scope.launch {
                                    val r = vm.withAccount { IroncueApi.createPost(it, shown, caption.trim(), audience, commentsMode) }
                                    busy = false
                                    if (r is Result.Ok) postedId = r.value else error = r.problem()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(if (busy) tr("Posting…") else tr("Post")) }
                        share?.let { sh ->
                            OutlinedButton(onClick = { shareWorkout(context, sh) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Share image instead"))
                            }
                        }
                    }
                }
            }
        }
    }
    if (viewProfile) profile?.username?.let { u ->
        UserPageDialog(vm, u, onOpenPrograms = {}, onGoToWorkout = {}, onDismiss = { viewProfile = false })
    }
}

@Composable
private fun Toggle2(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(on, onChange)
    }
}

// ---------------------------------------------------------------- activity inbox

/** "2h", "3d": short time for activity rows. Same as iOS ShortAgo. */
internal fun shortAgo(at: Long, now: Long = System.currentTimeMillis()): String {
    val m = maxOf(0L, (now - at) / 60_000L)
    return when {
        m < 1 -> tr("now"); m < 60 -> tr("{0}m", m); m < 1440 -> tr("{0}h", m / 60); m < 10_080 -> tr("{0}d", m / 1440); else -> tr("{0}w", m / 10_080)
    }
}

/** Activity behind the bell (approved Dec 21, "Needs you first"): your week, what's waiting for an answer, then the rest by day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityInbox(vm: MainViewModel, onUser: (String) -> Unit, onChallenges: () -> Unit, onDismiss: () -> Unit) {
    val list by vm.activity.collectAsStateWithLifecycle()
    val unseen by vm.activityUnseen.collectAsStateWithLifecycle()
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    var seenAtOpen by remember { mutableStateOf(vm.activitySeenNow()) }
    val followed = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.loadActivity() }
    val close = { vm.markActivitySeen(); onDismiss() }
    val items = remember(list) { list.sortedByDescending { it.at } }
    val sum = remember(list) { com.repwise.app.engine.ActivitySummary.of(list.map { com.repwise.app.engine.ActivitySummary.Item(it.kind, it.at, it.count) }, System.currentTimeMillis()) }
    val requests = fs.pendingRequests
    val waitingFollows = items.filter { it.kind == "follow" && !it.following && it.username != null }.take(5)
    val rest = items.filter { it !in waitingFollows }
    val today = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    fun open(i: IroncueApi.ActivityItem) {
        when (i.kind) {
            "badge" -> onChallenges()
            "likes", "comment", "record", "post" -> if (i.postId != null) vm.openTarget(i.postId, null, i.kind == "comment") else i.username?.let(onUser)
            else -> i.username?.let(onUser)
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().brandPage()) {
            Column {
                TopAppBar(
                    title = { Text(tr("Activity"), fontWeight = FontWeight.ExtraBold) },
                    navigationIcon = { IconButton(onClick = close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                    actions = { TextButton(enabled = unseen > 0, onClick = { vm.markActivitySeen(); seenAtOpen = vm.activitySeenNow() }) { Text(tr("Mark all read"), fontWeight = FontWeight.Bold) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
                LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (sum.any) item(key = "week") {
                        Surface(shape = RoundedCornerShape(20.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                            Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                BarbellPicture("l09", Modifier.width(128.dp).height(96.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tr("THIS WEEK"), style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold)
                                    Text(when (sum.cheers) { 0 -> tr("Your week in the community"); 1 -> tr("1 cheer"); else -> tr("{0} cheers", sum.cheers) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                    Text(listOf(
                                        if (sum.comments == 1) tr("1 comment") else tr("{0} comments", sum.comments),
                                        if (sum.followers == 1) tr("1 new follower") else tr("{0} new followers", sum.followers),
                                    ).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                            }
                        }
                    }
                    if (items.isEmpty() && requests.isEmpty()) item {
                        EmptyState(title = tr("Nothing new yet"), body = tr("New followers, reactions, comments and records show up here."), action = tr("Join a challenge"), onAction = onChallenges)
                    }
                    if (requests.isNotEmpty() || waitingFollows.isNotEmpty()) {
                        item(key = "waiting-head") { ActivityHead(tr("WAITING FOR YOU"), Brand.Link) }
                        item(key = "waiting") {
                            ActivityCard {
                                requests.forEachIndexed { k, q ->
                                    if (k > 0) HorizontalDivider(color = Brand.Divider)
                                    ActivityRow({ Avatar(q.name) }, tr("{0} wants to train with you", q.name.substringBefore(' ')), shortAgo(q.at), false, null) {
                                        Button(onClick = { vm.answerFriend(q.userId, true) }, shape = RoundedCornerShape(14.dp)) { Text(tr("Accept"), fontWeight = FontWeight.Bold) }
                                    }
                                }
                                waitingFollows.forEachIndexed { k, i ->
                                    if (k > 0 || requests.isNotEmpty()) HorizontalDivider(color = Brand.Divider)
                                    val u = i.username!!
                                    val on = u in followed
                                    ActivityRow({ Avatar(i.displayName ?: u, 40, u) }, com.repwise.app.notify.CommunityCheck.line(i), shortAgo(i.at), i.at > seenAtOpen, { open(i) }) {
                                        FilledTonalButton(shape = RoundedCornerShape(14.dp), onClick = {
                                            scope.launch { val r = vm.withAccount { IroncueApi.follow(it, u, !on) }; if (r is IroncueApi.Result.Ok) { if (on) followed.remove(u) else followed.add(u) } }
                                        }) { Text(if (on) tr("Following") else tr("Follow back"), fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                    listOf(tr("TODAY") to rest.filter { it.at >= today }, tr("EARLIER") to rest.filter { it.at < today }).forEach { (head, rows) ->
                        if (rows.isNotEmpty()) {
                            item(key = head) { ActivityHead(head, Brand.Muted) }
                            item(key = "$head-rows") {
                                ActivityCard {
                                    rows.forEachIndexed { k, i ->
                                        if (k > 0) HorizontalDivider(color = Brand.Divider)
                                        ActivityRow({ ActivityLead(i) }, com.repwise.app.notify.CommunityCheck.line(i), shortAgo(i.at), i.at > seenAtOpen, { open(i) }) {
                                            if (i.kind == "comment") FilledTonalButton(shape = RoundedCornerShape(14.dp), onClick = { open(i) }) { Text(tr("Reply"), fontWeight = FontWeight.Bold) }
                                            else if (i.kind == "record" && i.postId != null) {
                                                var sent by remember(i.postId) { mutableStateOf(false) }
                                                FilledTonalButton(shape = RoundedCornerShape(14.dp), enabled = !sent, onClick = {
                                                    sent = true
                                                    scope.launch { vm.withAccount { IroncueApi.react(it, i.postId, "fire", true) } }
                                                }) { Text(if (sent) "🔥 ✓" else "🔥 " + tr("Kudos")) }
                                            } else if (i.muscles.isNotEmpty()) ActivityThumb(i.muscles)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Text(tr("Choose which of these also notify you in You → Notifications."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                }
            }
        }
    }
}

@Composable
private fun ActivityHead(t: String, c: Color) =
    Text(t, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = c, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun ActivityCard(content: @Composable () -> Unit) =
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() } }

@Composable
private fun ActivityLead(i: IroncueApi.ActivityItem) {
    if (i.kind == "likes" && i.names.isNotEmpty()) Box(Modifier.size(width = (40 + (minOf(3, i.names.size) - 1) * 26).dp, height = 40.dp)) {
        i.names.take(3).forEachIndexed { k, n -> Box(Modifier.padding(start = (k * 26).dp)) { Avatar(n, 40, i.users.getOrNull(k)) } }
    }
    else if (i.kind == "badge" || i.kind == "record") IconTile(Icons.Filled.EmojiEvents)
    else Avatar(i.displayName ?: i.username ?: "?", 40, i.username)
}

@Composable
private fun ActivityRow(lead: @Composable () -> Unit, text: String, ago: String, unread: Boolean, onClick: (() -> Unit)?, end: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        lead()
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (unread) Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.Blue))
                Text(ago, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        end()
    }
}

// ---------------------------------------------------------------- shared routines

/** Shares a routine as a link through the share sheet. */
fun shareRoutine(context: android.content.Context, vm: MainViewModel, r: com.repwise.app.engine.Routine, onError: (String) -> Unit) {
    vm.shareRoutineLink(r) { url ->
        if (url == null) { onError(tr("Sign in to share routines, and check your connection.")); return@shareRoutineLink }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, tr("Try my \"{0}\" routine on Ironcue: {1}", r.name, url))
        }
        context.startActivity(Intent.createChooser(send, tr("Share routine")))
    }
}

/** A shared-routine link was opened: show it and offer to add it. */
@Composable
fun SharedRoutineDialog(vm: MainViewModel, code: String, onDismiss: () -> Unit) {
    var shared by remember { mutableStateOf<IroncueApi.SharedRoutine?>(null) }
    var program by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(code) {
        when (val r = IroncueApi.openShare(code)) {
            is Result.Ok -> { shared = r.value.first; program = r.value.second }
            is Result.Rejected -> error = tr("This link has expired or doesn't exist.")
            Result.Offline -> error = tr("No connection. Try again.")
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(shared?.name ?: program?.let { com.repwise.app.engine.ProgramCatalog.byId(it.first)?.name } ?: tr("Shared routine")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    error != null -> Text(error!!)
                    saved -> Text(tr("Added to My routines (Programs tab). The coach fills in the weights from your history."))
                    shared != null -> {
                        shared!!.by?.let { Text(tr("Shared by {0}", it), color = Brand.Muted, style = MaterialTheme.typography.bodySmall) }
                        shared!!.items.forEach { (n, s, r) -> Text("$n · $s × $r", style = MaterialTheme.typography.bodyMedium) }
                    }
                    program != null -> Text(tr("An Ironcue program, {0} days a week. Open the Programs tab to start it.", program!!.second))
                    else -> CircularProgressIndicator()
                }
            }
        },
        confirmButton = {
            if (shared != null && !saved && error == null) TextButton(onClick = {
                vm.importSharedRoutine(shared!!) { err -> if (err == null) saved = true else error = err }
            }) { Text(tr("Add to my routines")) }
            else TextButton(onClick = onDismiss) { Text(tr("Done")) }
        },
        dismissButton = { if (shared != null && !saved && error == null) TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

// ---------------------------------------------------------------- day one: pick people to follow

/** Shown once, right after you create your public profile: the official account and a few active people. */
@Composable
private fun PickToFollowDialog(vm: MainViewModel, onDone: () -> Unit) {
    val people = remember { mutableStateListOf<IroncueApi.Person>() }
    val picked = remember { mutableStateListOf<String>() }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        vm.markPickToFollowShown()
        val r = vm.withAccount { IroncueApi.suggestions(it) }
        if (r is Result.Ok) {
            people.addAll(r.value.take(8))
            picked.addAll(r.value.take(3).map { it.username })
        }
        loading = false
        if (people.isEmpty()) onDone()
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(tr("Pick 3 people to follow")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(tr("Their workouts show up in your feed. You can unfollow any time."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                if (loading) CircularProgressIndicator()
                people.forEach { p ->
                    val on = p.username in picked
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { if (on) picked.remove(p.username) else picked.add(p.username) },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Avatar(p.displayName, 40, p.username)
                        Column(Modifier.weight(1f)) {
                            NameLine(p.displayName, p.official, MaterialTheme.typography.titleSmall)
                            Text(reasonText(p), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Checkbox(on, { if (it) picked.add(p.username) else picked.remove(p.username) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && picked.isNotEmpty(), onClick = {
                busy = true
                scope.launch {
                    picked.toList().forEach { u -> vm.withAccount { IroncueApi.follow(it, u, true) } }
                    busy = false
                    onDone()
                }
            }) { Text(if (picked.size == 1) tr("Follow 1") else tr("Follow {0}", picked.size)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(tr("Skip")) } },
    )
}

// ---------------------------------------------------------------- the official account's tools

/** Only for the official Ironcue account: post an announcement, see and skip the upcoming weekly tips. */
@Composable
private fun OfficialToolsCard(vm: MainViewModel, onPosted: () -> Unit) {
    var announcing by remember { mutableStateOf(false) }
    var tips by remember { mutableStateOf(false) }
    // Restyled to the new design (canvas F18Official), shown near the top of Community.
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Campaign, null, tint = Brand.Link, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("Official tools"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); OfficialBadge()
                    }
                    Text(tr("Weekly tips post themselves once a week. Pin a post from your profile page."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { announcing = true }) { Text(tr("New announcement")) }
                OutlinedButton(onClick = { tips = true }) { Text(tr("Upcoming tips")) }
            }
        }
    }
    if (announcing) AnnounceDialog(vm, onDone = { posted -> announcing = false; if (posted) onPosted() })
    if (tips) UpcomingTipsDialog(vm, onDismiss = { tips = false })
}

@Composable
private fun AnnounceDialog(vm: MainViewModel, onDone: (Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { onDone(false) },
        title = { Text(tr("New announcement")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it.filter { c -> c == '\n' || !c.isISOControl() }.take(500) }, minLines = 4,
                    supportingText = { Text("${text.length}/500 · " + tr("Text only, no links.")) }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && text.trim().length >= 2, onClick = {
                busy = true; error = null
                scope.launch {
                    val r = vm.withAccount { IroncueApi.announce(it, text.trim()) }
                    busy = false
                    error = when {
                        r is Result.Ok -> { onDone(true); null }
                        r is Result.Rejected && r.code == 403 -> tr("For safety, sign out and sign in again to post as Ironcue.")
                        r is Result.Rejected && r.code == 429 -> tr("Up to 3 announcements a day. Try again tomorrow.")
                        else -> r.problem()
                    }
                }
            }) { Text(tr("Post")) }
        },
        dismissButton = { TextButton(onClick = { onDone(false) }) { Text(tr("Cancel")) } },
    )
}

@Composable
private fun UpcomingTipsDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var tools by remember { mutableStateOf<IroncueApi.OfficialTools?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val r = vm.withAccount { IroncueApi.officialTools(it) }
        if (r is Result.Ok) tools = r.value else error = r.problem()
    }
    fun toggle(tip: Int, skip: Boolean) = scope.launch {
        val r = vm.withAccount { IroncueApi.skipTip(it, tip, skip) }
        if (r is Result.Ok) tools = r.value else error = r.problem()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Upcoming tips")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                val t = tools
                if (t == null) { Text(error ?: tr("Loading…"), color = Brand.Muted); return@Column }
                Text(
                    t.nextAt?.let { tr("Next one goes out {0}.", fmtDate(it)) } ?: tr("Next one goes out next week, at a random time between 9:00 and 19:00 New York time."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
                t.upcoming.forEachIndexed { i, u ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(if (i == 0) tr("Next: tip {0}", u.tip) else tr("Tip {0}", u.tip), style = MaterialTheme.typography.labelMedium, color = Brand.Link)
                            Text(com.repwise.app.engine.OfficialTips.text(u.tip) ?: u.english, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { toggle(u.tip, true) }) { Text(tr("Skip")) }
                    }
                }
                if (t.skipped.isNotEmpty()) {
                    Text(tr("Skipped"), style = MaterialTheme.typography.labelLarge)
                    t.skipped.forEach { n ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Tip {0}", n), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { toggle(n, false) }) { Text(tr("Undo")) }
                        }
                    }
                }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
}


/** "Founding member #12": a small blue pill on Community profiles. */
@Composable
fun FounderBadge(number: Int) {
    Surface(shape = RoundedCornerShape(50), color = Brand.Blue.copy(alpha = 0.12f), border = BorderStroke(1.dp, Brand.Blue.copy(alpha = 0.4f))) {
        Text(
            "🏅 " + tr("Founding member #{0}", number),
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium, color = Brand.Blue, fontWeight = FontWeight.SemiBold,
        )
    }
}


/** One tile of the profile grid: the workout's muscles, title and date. */
@Composable
private fun PostTile(p: IroncueApi.Post, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.heightIn(min = 110.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                p.workout.muscles.take(3).forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Blue.copy(alpha = listOf(1f, 0.6f, 0.3f)[i])))
                }
            }
            Text(p.workout.title.ifBlank { tr("Workout") }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2)
            Text(tr("{0} sets", p.workout.sets), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            Text(shortAgo(p.createdAt), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

/** Training stories (approved Dec 14): people you follow who posted a workout in the last 24 h; ring = not seen yet. */
@Composable
internal fun StoriesRow(posts: List<IroncueApi.Post>, vm: MainViewModel) {
    val now = System.currentTimeMillis()
    val list = posts.filter { !it.mine && it.kind == "workout" && now - it.createdAt < 86_400_000L }
        .groupBy { it.username }.map { (_, ps) -> ps.maxBy { it.createdAt } }.sortedByDescending { it.createdAt }
    if (list.isEmpty()) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("stories", android.content.Context.MODE_PRIVATE) }
    var seen by remember { mutableStateOf(prefs.getStringSet("seen", emptySet())!!.toSet()) }
    var open by remember { mutableStateOf<IroncueApi.Post?>(null) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        list.forEach { p ->
            val new = p.id !in seen
            Column(Modifier.width(66.dp).clickable {
                open = p
                if (new) { seen = (seen.toList().takeLast(200) + p.id).toSet(); prefs.edit().putStringSet("seen", seen).apply() }
            }.semantics(mergeDescendants = true) { contentDescription = tr("{0} trained: {1}", p.displayName, p.workout.title) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(62.dp).clip(CircleShape).border(if (new) 2.5.dp else 1.dp, if (new) Brand.Blue else Brand.Line, CircleShape).padding(3.dp),
                    contentAlignment = Alignment.Center) { Avatar(p.displayName, 56, p.username) }
                Text(p.username, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    open?.let { p ->
        Dialog(onDismissRequest = { open = null }) {
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Page) {
                Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                    StoryPostCard(p, vm, onUser = {}, onOpen = null, onCopy = {}, onChanged = {})
                }
            }
        }
    }
}

/** Saved posts (bookmarks): open one to copy its workout into a routine (free routine limit still applies). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SavedPostsDialog(vm: MainViewModel, onGoToWorkout: () -> Unit, onDismiss: () -> Unit) {
    var posts by remember { mutableStateOf<List<IroncueApi.Post>?>(null) }
    var reload by remember { mutableStateOf(0) }
    var copying by remember { mutableStateOf<IroncueApi.Post?>(null) }
    LaunchedEffect(reload) { val r = vm.withAccount { IroncueApi.saved(it) }; posts = if (r is Result.Ok) r.value else posts ?: emptyList() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(title = { Text(tr("Saved")) }, navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } })
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text(tr("Posts you saved. Open one to copy its workout into a routine."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                    if (posts?.isEmpty() == true) item { EmptyState(title = tr("Nothing saved yet"), body = tr("Tap the bookmark on a post to keep it here.")) }
                    items(posts ?: emptyList(), key = { it.id }) { p ->
                        StoryPostCard(p, vm, onUser = {}, onOpen = null, onCopy = { copying = p }, onChanged = { reload++ })
                    }
                }
            }
        }
    }
    copying?.let { p -> CopyWorkoutDialog(vm, p, onStarted = { copying = null; onDismiss(); onGoToWorkout() }, onDismiss = { copying = null }) }
}


/** Opens what a notification is for: that post with its comments, or that profile. Sits at the root so it works from any tab. */
@Composable
internal fun OpenTargetHost(vm: MainViewModel, onGoToWorkout: () -> Unit) {
    val target by vm.openTarget.collectAsStateWithLifecycle()
    val t = target ?: return
    var post by remember(t.n) { mutableStateOf<IroncueApi.Post?>(null) }
    var missing by remember(t.n) { mutableStateOf(false) }
    LaunchedEffect(t.n) {
        val id = t.postId ?: return@LaunchedEffect
        when (val r = vm.withAccount { IroncueApi.post(it, id) }) {
            is IroncueApi.Result.Ok -> post = r.value
            else -> missing = true
        }
    }
    val done = { vm.clearTarget() }
    if (t.postId == null && t.username != null) { UserPageDialog(vm, t.username, onOpenPrograms = { done() }, onGoToWorkout = { done(); onGoToWorkout() }, onDismiss = done); return }
    post?.let { p -> PostDetailDialog(vm, p, onUser = { done(); vm.openTarget(null, p.username, false) }, onCopy = { done() }, onChanged = {}, onDismiss = done, startComments = t.comments) }
    if (missing) AlertDialog(onDismissRequest = done, confirmButton = { TextButton(onClick = done) { Text(tr("OK")) } },
        text = { Text(tr("This post is no longer available.")) })
}


/** The small picture on a notification row: the workout's top muscles as bars, the most worked one named. */
@Composable
internal fun ActivityThumb(muscles: List<String>) {
    Surface(shape = RoundedCornerShape(10.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.size(44.dp)) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                muscles.take(3).forEachIndexed { k, _ ->
                    Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Brand.Blue.copy(alpha = listOf(1f, 0.6f, 0.3f)[k])))
                }
            }
            Text(muscleLabel(muscles.first()), style = MaterialTheme.typography.labelSmall, maxLines = 1, color = Brand.Muted)
        }
    }
}

// ---------------------------------------------------------------- your profile as a page (You tab)

@Composable
private fun UserPageShell(embedded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (embedded) Column(Modifier.fillMaxSize().background(Brand.Page), content = content)
    else Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) { Column(content = content) }
    }
}

/** Sets per chart axis (chest, back, shoulders, arms, legs, core) in a fixed order. */
private fun groupRaw(w: IroncueApi.FeedItem): List<Int> {
    val by = w.muscles.toMap()
    fun g(vararg keys: String) = keys.sumOf { by[it] ?: 0 }
    return listOf(g("chest"), g("back"), g("shoulders"), g("biceps", "triceps", "arms"), g("quads", "hamstrings", "glutes", "calves", "legs"), g("core"))
}

/** Average sets per axis over your workout posts in the last 30 days; null when there are none. */
private fun ownAverage(posts: List<IroncueApi.Post>): List<Float>? {
    val since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
    val mine = posts.filter { it.kind == "workout" && it.createdAt >= since }
    if (mine.isEmpty()) return null
    val sums = FloatArray(6)
    mine.forEach { p -> groupRaw(p.workout).forEachIndexed { i, v -> sums[i] += v.toFloat() } }
    return sums.map { it / mine.size }
}

/** Spider chart of this workout over a faint outline of your 30-day average, with a top-muscles line under it. Tap = the post opens (its body view). */
@Composable
private fun OwnSpider(w: IroncueApi.FeedItem, avg: List<Float>) {
    val raw = remember(w.muscles) { groupRaw(w) }
    if (!com.repwise.app.engine.Radar.worthShowing(raw)) return
    val top = remember(raw, avg) { maxOf(raw.max().toFloat(), avg.max()).coerceAtLeast(1f) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RadarChart(
            listOf(RadarSeries(avg.map { (it / top).coerceIn(0.04f, 1f) }, Brand.Muted.copy(alpha = 0.5f), dashed = true, filled = false),
                   RadarSeries(raw.map { (it / top).coerceIn(0.06f, 1f) }, Brand.Blue)),
            size = 170.dp, description = w.muscles.joinToString { (k, n) -> "${muscleLabel(k)} $n" },
        )
        Text(w.muscles.take(3).joinToString(" · ") { (k, n) -> "${muscleLabel(k)} $n" }, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
    }
}

/** Your lifter card: level, name, program. Tap it to see your top lifts on the back. */
@Composable
private fun LifterCard(p: IroncueApi.UserPage, program: String?) {
    var back by rememberSaveable { mutableStateOf(false) }
    val off = motionOff()
    val turn by androidx.compose.animation.core.animateFloatAsState(if (back) 180f else 0f, androidx.compose.animation.core.tween(if (off) 0 else 550), label = "card")
    val rose = Color(0xFFF3D3D9)
    Surface(
        onClick = { back = !back }, shape = RoundedCornerShape(26.dp), color = Color(0xFF2A0C14), border = BorderStroke(1.dp, Color(0xFF7A2436)),
        modifier = Modifier.fillMaxWidth().height(226.dp).graphicsLayer { rotationY = turn; cameraDistance = 14 * density }.semantics(mergeDescendants = true) {},
    ) {
        if (turn <= 90f) Box(Modifier.fillMaxSize()) {
            BarbellPicture("face", Modifier.align(Alignment.TopEnd).requiredSize(380.dp, 342.dp).offset(x = 100.dp, y = (-4).dp))
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(0.22f to Color(0xFF2A0C14), 0.75f to Color(0x332A0C14))))
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.4f to Color.Transparent, 0.95f to Color(0xFF2A0C14))))
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.Top) {
                Avatar(p.displayName, 52, p.username)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${p.level ?: 1}", color = Color.White, style = com.repwise.app.ui.theme.numberStyle(54))
                    Text(tr("Level"), color = rose, style = MaterialTheme.typography.labelMedium)
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.displayName, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = listOfNotNull(program, p.gym?.let { tr("Trains at {0}", it) }).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, color = rose, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                p.founder?.let { FounderBadge(it) }
            }
        } else Column(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("TOP LIFTS"), color = Color(0xFFF0637A), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (p.topLifts.isEmpty()) Text(tr("Turn on \"Show my top 3 on my public profile\" in Records to see your lifts here."), color = rose, style = MaterialTheme.typography.bodyMedium)
            p.topLifts.take(3).forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(l.name), Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${Units.num(l.kg)} × ${l.reps}", color = Color.White, style = com.repwise.app.ui.theme.numberStyle(28))
                }
            }
            Spacer(Modifier.weight(1f))
            Text(tr("Tap to turn back"), color = rose, style = MaterialTheme.typography.bodySmall)
        }
    }
}
