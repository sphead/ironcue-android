package com.repwise.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.Radar
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.repwise.app.auth.IroncueApi.Result

/** A person to follow: name, why they're suggested, and Follow. */
@Composable
internal fun PersonRow(p: IroncueApi.Person, detail: String, isFollowing: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) =
    PersonRow(p.displayName, listOf(detail.ifBlank { "@${p.username}" }).joinToString(" · "), p.username, onClick = onOpen) {
        if (isFollowing) OutlinedButton(onClick = onToggle) { Text(tr("Following")) } else Button(onClick = onToggle) { Text(tr("Follow")) }
    }

/** One post on its own page: the post, all exercises with Copy, and its comments. */
@Composable
internal fun PostDetailDialog(vm: MainViewModel, p: IroncueApi.Post, onUser: () -> Unit, onCopy: () -> Unit, onChanged: () -> Unit, onDismiss: () -> Unit, startComments: Boolean = false) {
    val w = p.workout
    var comments by remember { mutableStateOf(startComments) }
    FullPage(tr("Post"), onDismiss) {
        StoryPostCard(p, vm, onUser = onUser, onCopy = onCopy, onChanged = { onChanged(); onDismiss() })
        if (w.exercises.isNotEmpty()) RedCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("All exercises"), style = MaterialTheme.typography.titleSmall)
                    Small(tr("{0} exercises", w.exercises.size) + " · " + tr("{0} min · {1} sets", w.minutes, w.sets))
                }
                if (p.copyable && !p.mine) Button(onClick = onCopy) { Text(tr("Copy this workout")) }
            }
            w.exercises.forEach { e ->
                HorizontalDivider(color = Brand.Divider)
                Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(13.dp)).background(Color.White)) { ExerciseThumb(tr(e.name), 44.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(tr(e.name), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                        Small(if (e.sets == 1) tr("1 set") else tr("{0} sets", e.sets))
                    }
                    if (e.best.isNotBlank()) Text(com.repwise.app.engine.PostUnits.best(e.best, w.unit), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        val extra = listOfNotNull(if (!w.live) tr("Added later") else null, if (w.watch) "✓ " + tr("Tracked with watch") else null)
        if (extra.isNotEmpty()) Small(extra.joinToString(" · "))
        PostRadarAndLifts(w, liftsToo = false)
        PostBadges(w.badges)
        if (p.canComment || p.comments > 0) {
            Label(tr("Comments · {0}", p.comments))
            BigButton(if (p.comments > 0) tr("See the comments") else tr("Add a comment"), quiet = true) { comments = true }
        }
    }
    if (comments) CommentsSheet(vm, p, onDismiss = { comments = false; onChanged() })
}

/** Copy someone's workout: what's in it, their weights stay theirs, start now or keep it as a routine. */
@Composable
internal fun CopyWorkoutDialog(vm: MainViewModel, p: IroncueApi.Post, onStarted: () -> Unit, onDismiss: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    FullPage(tr("Copy \"{0}\"", p.workout.title.ifBlank { tr("workout") }), onDismiss, bottom = {
        BigButton(tr("Start now")) { vm.copyWorkout(p, start = true, onStarted = onStarted) { e -> error = e } }
        BigButton(if (saved) tr("Saved to My routines") else tr("Save as routine"), enabled = !saved, quiet = true) { vm.copyWorkout(p, start = false, onStarted = {}) { e -> if (e == null) saved = true else error = e } }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PersonAvatar(p.displayName, 56, p.username)
            Column(Modifier.weight(1f)) {
                Text(tr("{0}'s workout", p.displayName), style = MaterialTheme.typography.titleLarge)
                Small(tr("{0} exercises", p.workout.exercises.size) + " · " + tr("{0} sets", p.workout.sets))
            }
            BodyThumb(remember(p.id) { vm.postHeat(p.workout) }, female, Modifier.width(96.dp))
        }
        ExerciseLines(p.workout.exercises.take(20).map { Triple(it.name, it.sets, if (it.reps > 0) it.reps else 10) })
        NoteCard(Icons.Filled.AutoAwesome, tr("Their weights stay theirs."), tr("Your coach picks a starting weight for you from your own history; lift by your own capacity."))
        error?.let { Small(it, color = Brand.Down) }
    }
}

/** Exercises with sets × reps, in one card. */
@Composable
private fun ExerciseLines(items: List<Triple<String, Int, Int>>) = Rows(*items.map { (n, s, r) -> @Composable {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.clip(RoundedCornerShape(13.dp)).background(Color.White)) { ExerciseThumb(tr(n), 44.dp) }
        Column { Text(tr(n), style = MaterialTheme.typography.titleSmall); Small("$s × $r") }
    }
} }.toTypedArray())

/** Find people, shared routines and programs. */
@Composable
internal fun SearchDialog(vm: MainViewModel, onUser: (String) -> Unit, onOpenPrograms: () -> Unit, onDismiss: () -> Unit) {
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
    LaunchedEffect(Unit) { val r = vm.withAccount { IroncueApi.suggestions(it) }; if (r is Result.Ok) suggested.addAll(r.value) }
    LaunchedEffect(q, kind) {
        people.clear(); routines.clear()
        if (q.length < 2 || kind == 2) return@LaunchedEffect
        delay(350) // wait for typing to pause
        loading = true
        if (kind == 0) { val r = vm.withAccount { IroncueApi.searchPeople(it, q) }; if (r is Result.Ok) people.addAll(r.value) }
        else { val r = vm.withAccount { IroncueApi.searchRoutines(it, q) }; if (r is Result.Ok) routines.addAll(r.value) }
        loading = false
    }
    fun toggle(p: IroncueApi.Person) {
        val now = !(following[p.username] ?: p.isFollowing)
        following[p.username] = now
        scope.launch { vm.withAccount { IroncueApi.follow(it, p.username, now) } }
    }
    FullPage(tr("Find people"), onDismiss) {
        OutlinedTextField(query, { query = it.filter { c -> !c.isISOControl() }.take(40) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(tr("Search people and routines")) }, leadingIcon = { Icon(Icons.Filled.Search, null) })
        Segments(listOf(0 to tr("People"), 1 to tr("Routines"), 2 to tr("Programs")), kind) { kind = it }
        when (kind) {
            0 -> if (q.length >= 2) {
                if (loading && people.isEmpty()) Skeleton(1)
                if (!loading && people.isEmpty()) EmptyState(tr("No one found"), tr("Check the spelling, or try their username."))
                if (people.isNotEmpty()) Rows(*people.map { p -> @Composable { PersonRow(p, p.level?.let { tr("Level {0}", it) } ?: "", following[p.username] ?: p.isFollowing, { onUser(p.username) }) { toggle(p) } } }.toTypedArray())
            } else {
                Label(tr("People you may know"))
                if (suggested.isEmpty()) Small(tr("Suggestions appear as more people join and post."))
                else Rows(*suggested.map { p -> @Composable { PersonRow(p, reasonText(p), following[p.username] ?: false, { onUser(p.username) }) { toggle(p) } } }.toTypedArray())
            }
            1 -> {
                if (q.length < 2) Small(tr("Type a routine name, like \"push\" or \"legs\".")) else if (loading) Skeleton(1) else if (routines.isEmpty()) EmptyState(tr("No shared routines found"), tr("Try a shorter word."))
                if (routines.isNotEmpty()) Rows(*routines.map { r -> @Composable { CardRow(Icons.AutoMirrored.Filled.List, r.name, tr("{0} exercises · by @{1}", r.exercises, r.by), { openRoutine = r.code }) } }.toTypedArray())
            }
            else -> {
                val list = com.repwise.app.engine.ProgramCatalog.all.filter { q.isBlank() || it.name.contains(q, ignoreCase = true) }
                if (list.isNotEmpty()) Rows(*list.map { prog -> @Composable { CardRow(Icons.Filled.FitnessCenter, prog.name, tr("Open in Programs"), onOpenPrograms) } }.toTypedArray())
            }
        }
        Small(tr("Private profiles and people you've blocked never show up in search or suggestions."))
    }
    openRoutine?.let { c -> SharedRoutineDialog(vm, c) { openRoutine = null } }
}

/** Posts you saved, one line each; open one to see it or copy its workout. */
@Composable
internal fun SavedPostsDialog(vm: MainViewModel, onGoToWorkout: () -> Unit, onDismiss: () -> Unit) {
    var posts by remember { mutableStateOf<List<IroncueApi.Post>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var opened by remember { mutableStateOf<IroncueApi.Post?>(null) }
    var copying by remember { mutableStateOf<IroncueApi.Post?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) { val r = vm.withAccount { IroncueApi.saved(it) }; if (r is Result.Ok) posts = r.value; failed = r !is Result.Ok && posts == null }
    FullPage(tr("Saved"), onDismiss) {
        Small(tr("Open one to copy its workout into a routine."))
        if (failed) OfflineCard { reload++ } else if (posts == null) Skeleton(1)
        if (posts?.isEmpty() == true) EmptyState(title = tr("Nothing saved yet"), body = tr("Tap the bookmark on a post to keep it here."))
        val list = posts.orEmpty()
        if (list.isNotEmpty()) Rows(*list.map { p -> @Composable {
            val best = p.workout.exercises.firstOrNull { it.best.isNotBlank() }
            PersonRow(p.displayName + ": " + p.workout.title.ifBlank { tr("Workout") },
                listOfNotNull(best?.let { tr(it.name) + " " + com.repwise.app.engine.PostUnits.best(it.best, p.workout.unit) }, tr("{0} sets", p.workout.sets)).joinToString(" · "), p.username, onClick = { opened = p }, person = p.displayName) {
                IconButton(onClick = { scope.launch { vm.withAccount { IroncueApi.save(it, p.id, false) }; reload++ } }) { Icon(Icons.Filled.Bookmark, tr("Remove from saved"), tint = Brand.Link) }
            }
        } }.toTypedArray())
    }
    opened?.let { p -> PostDetailDialog(vm, p, onUser = {}, onCopy = { opened = null; copying = p }, onChanged = { reload++ }, onDismiss = { opened = null }) }
    copying?.let { p -> CopyWorkoutDialog(vm, p, onStarted = { copying = null; onDismiss(); onGoToWorkout() }, onDismiss = { copying = null }) }
}

/** A routine someone shared: its muscles and exercises, then Add to my routines. */
@Composable
fun SharedRoutineDialog(vm: MainViewModel, code: String, onDismiss: () -> Unit) {
    var shared by remember { mutableStateOf<IroncueApi.SharedRoutine?>(null) }
    var program by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val all by vm.exercises.collectAsStateWithLifecycle()
    LaunchedEffect(code) {
        when (val r = IroncueApi.openShare(code)) {
            is Result.Ok -> { shared = r.value.first; program = r.value.second }
            is Result.Rejected -> error = tr("This link has expired or doesn't exist.")
            Result.Offline -> error = tr("No connection. Try again.")
        }
    }
    FullPage(tr("Shared routine"), onDismiss) {
        val s = shared
        when {
            error != null -> { EmptyState(tr("Can't open this routine"), error!!); LineButton(tr("Close"), onClick = onDismiss) }
            s != null -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { BodyThumb(remember(s, all) { heatOf(s.items.mapNotNull { (n, _, _) -> all.firstOrNull { it.name.equals(n, true) }?.toInfo() }) }, female, Modifier.width(210.dp)) }
                BigTitle(s.name, listOfNotNull(s.by?.let { tr("Shared by {0}", it) }, tr("{0} exercises", s.items.size)).joinToString(" · "))
                ExerciseLines(s.items.map { (n, a, b) -> Triple(n, a, b) })
                if (saved) { NoteCard(Icons.Filled.Check, tr("Added to My routines"), tr("The coach fills in the weights from your history.")); BigButton(tr("Done"), onClick = onDismiss) }
                else { BigButton(tr("Add to my routines")) { vm.importSharedRoutine(s) { err -> if (err == null) saved = true else error = err } }; LineButton(tr("Cancel"), onClick = onDismiss) }
            }
            program != null -> { BigTitle(com.repwise.app.engine.ProgramCatalog.byId(program!!.first)?.name ?: tr("Ironcue program"), tr("An Ironcue program, {0} days a week. Open Programs to start it.", program!!.second)); BigButton(tr("Done"), onClick = onDismiss) }
            else -> Skeleton()
        }
    }
}

/** Report a post or a person: pick what's wrong. */
@Composable
fun ReportDialog(onDismiss: () -> Unit, photo: Boolean = false, onReport: (String) -> Unit) {
    val reasons = listOfNotNull(if (photo) "photo" to tr("Their photo") else null, "spam" to tr("Spam or advertising"), "offensive" to tr("Offensive or hateful"), "harassment" to tr("Harassment or bullying"),
        "unsafe" to tr("Dangerous advice or content"), "fake" to tr("Looks fake (impossible numbers)"), "other" to tr("Something else"))
    var pick by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }
    FullPage(tr("Report"), onDismiss) {
        if (sent) {
            RingIcon(Icons.Filled.Check, Brand.Up)
            BigTitle(tr("Thanks for reporting"), tr("We'll review it within 24 hours. You can also block this person so you don't see their posts."))
            BigButton(tr("Done"), onClick = onDismiss)
            return@FullPage
        }
        Text(tr("What's wrong?"), style = MaterialTheme.typography.titleMedium)
        Rows(*reasons.map { (k, label) -> @Composable {
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable { pick = k }.semantics { selected = pick == k; role = Role.RadioButton }, verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Tick(pick == k)
            }
        } }.toTypedArray())
        Small(tr("We review it within 24 hours."))
        BigButton(tr("Send report"), enabled = pick != null) { pick?.let { sent = true; onReport(it) } }
        LineButton(tr("Cancel"), onClick = onDismiss)
    }
}
