package com.repwise.app.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.TextButton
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
    "signed_out" -> tr("Sign in to use the community.")
    else -> tr("Something went wrong. Try again.")
}

private fun <T> Result<T>.problem(): String? = when (this) {
    is Result.Ok -> null
    is Result.Rejected -> errorText(error)
    Result.Offline -> tr("No connection. Try again.")
}

/** The public feed: Following and Discover, opt-in profile, report and block. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(vm: MainViewModel, onDismiss: () -> Unit) {
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    var discover by rememberSaveable { mutableStateOf(false) }
    val posts = remember { mutableStateListOf<IroncueApi.Post>() }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var editProfile by remember { mutableStateOf(false) }
    var openUser by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { vm.loadSocial() }
    LaunchedEffect(discover, reload, account) {
        loading = true; error = null
        val r = vm.withAccount { IroncueApi.socialFeed(it, discover, null) }
        posts.clear()
        if (r is Result.Ok) posts.addAll(r.value) else error = r.problem()
        loading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(tr("Community")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                    actions = {
                        if (account != null) TextButton(onClick = { editProfile = true }) { Text(if (profile?.public == true) "@${profile!!.username}" else tr("Your profile")) }
                    },
                )
                if (account == null) {
                    Text(tr("Sign in (Account) to see the community and share your workouts."), Modifier.padding(16.dp), color = Brand.Muted)
                    return@Column
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !discover, onClick = { discover = false }, label = { Text(tr("Following")) })
                    FilterChip(selected = discover, onClick = { discover = true }, label = { Text(tr("Discover")) })
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (profile?.public != true) item {
                        Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Share your workouts with the community"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
                                Text(tr("Pick a username to post workouts and follow people. Your profile stays off until you turn it on, and you choose every post."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                                Button(onClick = { editProfile = true }) { Text(tr("Set up my profile")) }
                            }
                        }
                    }
                    if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    error?.let { e -> item { Text(e, color = Brand.Muted) } }
                    if (!loading && error == null && posts.isEmpty()) item {
                        Text(
                            if (discover) tr("No posts yet. Be the first: finish a workout and tap Post.")
                            else tr("Follow people from Discover to see their workouts here."),
                            color = Brand.Muted,
                        )
                    }
                    items(posts, key = { it.id }) { p ->
                        PostCard(
                            p,
                            onUser = { openUser = p.username },
                            onLike = {
                                val i = posts.indexOfFirst { it.id == p.id }
                                if (i >= 0) posts[i] = p.copy(liked = !p.liked, likes = p.likes + if (p.liked) -1 else 1)
                                scope.launch { vm.withAccount { IroncueApi.like(it, p.id, !p.liked) } }
                            },
                            onChanged = { reload++ },
                            vm = vm,
                        )
                    }
                }
            }
        }
    }
    if (editProfile) ProfileEditor(vm, onDismiss = { editProfile = false; reload++ })
    openUser?.let { u -> UserPageDialog(vm, u, onDismiss = { openUser = null; reload++ }) }
}

@Composable
private fun PostCard(p: IroncueApi.Post, onUser: () -> Unit, onLike: () -> Unit, onChanged: () -> Unit, vm: MainViewModel) {
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val w = p.workout
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(onClick = onUser)) {
                    Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                    Text("@${p.username} · ${fmtDate(p.createdAt)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("More")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (p.mine) {
                            DropdownMenuItem(text = { Text(tr("Delete post")) }, onClick = {
                                menu = false
                                scope.launch { vm.withAccount { IroncueApi.deletePost(it, p.id) }; onChanged() }
                            })
                        } else {
                            DropdownMenuItem(text = { Text(tr("Report")) }, onClick = { menu = false; reporting = true })
                            DropdownMenuItem(text = { Text(tr("Block @{0}", p.username), color = Brand.Down) }, onClick = { menu = false; confirmBlock = true })
                        }
                    }
                }
            }
            if (p.caption.isNotBlank()) Text(p.caption, style = MaterialTheme.typography.bodyLarge)
            Text(w.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(tr("{0} min · {1} sets · {2}", w.minutes, w.sets, Units.whole(w.volumeKg)), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            w.exercises.take(4).forEach { e -> Text("${e.name} · ${e.best}", style = MaterialTheme.typography.bodySmall) }
            w.records.take(3).forEach { r -> Text("★ $r", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Brand.Blue) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike, enabled = !p.mine) {
                    Icon(if (p.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (p.liked) tr("Unlike") else tr("Like"), tint = if (p.liked) Brand.Down else Brand.Muted)
                }
                Text(if (p.likes == 1) tr("1 like") else tr("{0} likes", p.likes), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }) { reason ->
        reporting = false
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

@Composable
fun ReportDialog(onDismiss: () -> Unit, onReport: (String) -> Unit) {
    val reasons = listOf("spam" to tr("Spam or advertising"), "offensive" to tr("Offensive or hateful"), "harassment" to tr("Harassment or bullying"),
        "unsafe" to tr("Dangerous advice or content"), "other" to tr("Something else"))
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

@Composable
private fun ProfileEditor(vm: MainViewModel, onDismiss: () -> Unit) {
    val current by vm.socialProfile.collectAsStateWithLifecycle()
    val blocked by vm.blockedUsers.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    var username by remember { mutableStateOf(current?.username ?: "") }
    var name by remember { mutableStateOf(current?.displayName ?: account?.name?.split(" ")?.firstOrNull().orEmpty()) }
    var public by remember { mutableStateOf(current?.public ?: true) }
    var agreed by remember { mutableStateOf(current != null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Your public profile")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 520.dp).androidxScroll()) {
                OutlinedTextField(username, { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' || c == '.' }.take(20) },
                    label = { Text(tr("Username")) }, prefix = { Text("@") }, singleLine = true)
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Display name")) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Public"), style = MaterialTheme.typography.bodyLarge)
                        Text(tr("Anyone using Ironcue can see your profile and the workouts you post."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Switch(public, { public = it })
                }
                if (current == null) Row(verticalAlignment = Alignment.Top, modifier = Modifier.clickable { agreed = !agreed }) {
                    androidx.compose.material3.Checkbox(agreed, { agreed = it })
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
        },
        confirmButton = {
            TextButton(enabled = !busy && agreed, onClick = {
                busy = true; error = null
                scope.launch {
                    val r = vm.withAccount { IroncueApi.setProfile(it, username, name, public) }
                    busy = false
                    if (r is Result.Ok) { vm.setSocialProfile(r.value); onDismiss() } else error = r.problem()
                }
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr("Delete your public profile?")) },
        text = { Text(tr("Your profile, posts, likes and follows are deleted. Your workouts in the app aren't affected.")) },
        confirmButton = { TextButton(onClick = {
            confirmDelete = false
            scope.launch { vm.withAccount { IroncueApi.deleteProfile(it) }; vm.setSocialProfile(null); onDismiss() }
        }) { Text(tr("Delete"), color = Brand.Down) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } },
    )
}

@Composable
private fun Modifier.androidxScroll(): Modifier = this.verticalScroll(androidx.compose.foundation.rememberScrollState())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UserPageDialog(vm: MainViewModel, username: String, onDismiss: () -> Unit) {
    var page by remember { mutableStateOf<IroncueApi.UserPage?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var reporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(username, reload) {
        val r = vm.withAccount { IroncueApi.userPage(it, username) }
        if (r is Result.Ok) page = r.value else error = if (r is Result.Rejected && r.code == 404) tr("This profile isn't available.") else r.problem()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text("@$username") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                    actions = { if (page?.mine == false) TextButton(onClick = { reporting = true }) { Text(tr("Report")) } },
                )
                val p = page
                if (p == null) {
                    Text(error ?: tr("Loading…"), Modifier.padding(16.dp), color = Brand.Muted)
                    return@Column
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(tr("{0} followers · {1} following", p.followers, p.following), color = Brand.Muted)
                            if (!p.mine) {
                                if (p.isFollowing) OutlinedButton(onClick = { scope.launch { vm.withAccount { IroncueApi.follow(it, username, false) }; reload++ } }) { Text(tr("Following")) }
                                else Button(onClick = { scope.launch { vm.withAccount { IroncueApi.follow(it, username, true) }; reload++ } }) { Text(tr("Follow")) }
                            }
                        }
                    }
                    items(p.posts, key = { it.id }) { post ->
                        PostCard(post, onUser = {}, onLike = {
                            scope.launch { vm.withAccount { IroncueApi.like(it, post.id, !post.liked) }; reload++ }
                        }, onChanged = { reload++ }, vm = vm)
                    }
                }
            }
        }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }) { reason ->
        scope.launch { vm.withAccount { IroncueApi.report(it, null, username, reason) } }
    }
}

// ---------------------------------------------------------------- post a finished workout

/** From the post-workout summary: post it to your public profile, with an optional caption. */
@Composable
fun PostWorkoutDialog(vm: MainViewModel, summary: org.json.JSONObject, onDismiss: () -> Unit) {
    var caption by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (done) tr("Posted") else tr("Post to the community")) },
        text = {
            if (done) Text(tr("Your workout is on your profile."))
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(caption, { caption = it.take(140) }, label = { Text(tr("Caption (optional)")) }, maxLines = 3)
                Text(tr("Shows the workout summary: exercises, best sets, total and records. No body or health data."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            if (done) TextButton(onClick = onDismiss) { Text(tr("Done")) }
            else TextButton(enabled = !busy, onClick = {
                busy = true; error = null
                scope.launch {
                    val r = vm.withAccount { IroncueApi.createPost(it, summary, caption.trim()) }
                    busy = false
                    if (r is Result.Ok) done = true else error = r.problem()
                }
            }) { Text(tr("Post")) }
        },
        dismissButton = { if (!done) TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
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
