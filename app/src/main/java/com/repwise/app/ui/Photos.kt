package com.repwise.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * People's profile photos, by username. Kept in memory only (never written to the phone's storage). Names on screen
 * are asked for together, and a photo that can't be shown is simply the letter circle.
 */
object Photos {
    private const val AGAIN_AFTER = 10 * 60_000L
    private const val MAX_KEPT = 200
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val shown = mutableStateMapOf<String, ImageBitmap>()
    private val keys = HashMap<String, String>()
    private val askedAt = HashMap<String, Long>()
    private val waiting = LinkedHashSet<String>()
    private var job: Job? = null
    var token: () -> String? = { null }

    fun of(username: String?): ImageBitmap? = username?.let { shown[it] }

    fun want(username: String?) {
        val u = username ?: return
        if (System.currentTimeMillis() - (askedAt[u] ?: 0L) < AGAIN_AFTER) return
        waiting += u
        if (job?.isActive != true) job = scope.launch { delay(120); while (waiting.isNotEmpty()) fetch() }
    }

    private suspend fun fetch() {
        val t = token(); val batch = waiting.take(50); waiting -= batch.toSet()
        if (t == null) return
        val now = System.currentTimeMillis(); batch.forEach { askedAt[it] = now }
        val r = IroncueApi.photoKeys(t, batch)
        if (r !is IroncueApi.Result.Ok) { batch.forEach { askedAt.remove(it) }; return }
        for (u in batch) {
            val k = r.value[u]
            if (k == null) { shown.remove(u); keys.remove(u); continue }
            if (keys[u] == k && u in shown) continue
            val img = IroncueApi.photo(t, k)?.let { b -> withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(b, 0, b.size) } }?.asImageBitmap() ?: continue
            if (shown.size >= MAX_KEPT) clear()
            shown[u] = img; keys[u] = k
        }
    }

    /** Your own photo changed: show the new one (or the letter) at once. */
    fun changed(username: String?) { username?.let { askedAt.remove(it); keys.remove(it); shown.remove(it); want(it) } }
    fun clear() { shown.clear(); keys.clear(); askedAt.clear(); waiting.clear() }

    // ---------------------------------------------------------------- making a small, clean picture

    private const val SIDE = 256

    /** Square, 256 px, a JPEG under 55 kB. Drawing it again drops everything but the picture (place, time, phone). */
    fun small(src: Bitmap): ByteArray? {
        val s = minOf(src.width, src.height)
        if (s < 32) return null
        val m = Matrix().apply { setScale(SIDE.toFloat() / s, SIDE.toFloat() / s) }
        val cut = Bitmap.createBitmap(src, (src.width - s) / 2, (src.height - s) / 2, s, s, m, true)
        val out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(out).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(cut, 0f, 0f, null) }
        for (q in listOf(85, 70, 55, 40)) {
            val b = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()
            if (b.size <= 55_000) return b
        }
        return null
    }

    fun read(ctx: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = maxOf(1, minOf(info.size.width, info.size.height) / 512); d.setTargetSampleSize(k)
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = maxOf(1, minOf(o.outWidth, o.outHeight) / 512) })
            }
        }
    }.getOrNull()

    /** The photo on the Google account, only from Google's own picture servers. */
    fun google(url: String): Bitmap? = runCatching {
        val u = URL(url.replace(Regex("=s\\d+(-c)?$"), "=s256-c"))
        if (u.protocol != "https" || !(u.host == "googleusercontent.com" || u.host.endsWith(".googleusercontent.com"))) return null
        val c = u.openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 20_000; c.instanceFollowRedirects = false
        try {
            if (c.responseCode != 200 || c.contentLength > 3_000_000) null else c.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally { c.disconnect() }
    }.getOrNull()
}

/** Edit profile: nothing is uploaded until one of these is tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoEditor(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by vm.account.collectAsStateWithLifecycle()
    val profile by vm.socialProfile.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val me = profile?.username
    LaunchedEffect(me) { Photos.want(me) }

    fun send(load: () -> Bitmap?) {
        if (busy) return
        busy = true; note = null
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) { load()?.let(Photos::small) }
            note = if (jpeg == null) tr("That picture couldn't be used. Try another one.")
            else when (val r = vm.withAccount { IroncueApi.setPhoto(it, jpeg) }) {
                is IroncueApi.Result.Ok -> { Photos.changed(me); null }
                is IroncueApi.Result.Rejected -> if (r.error == "under_review") tr("Your photo was reported and is being reviewed. You can change it after that.") else tr("Your photo couldn't be saved. Try again.")
                else -> tr("No connection. Try again.")
            }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) send { Photos.read(ctx, uri) } }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PersonAvatar(profile?.displayName ?: "?", 92, me)
        if (profile?.public != true) {
            Text(tr("Save a public profile first, then you can add a photo."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center)
            return@Column
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            account?.photoUrl?.takeIf { it.isNotBlank() }?.let { url -> OutlinedButton(enabled = !busy, onClick = { send { Photos.google(url) } }) { Text(tr("Use my Google photo")) } }
            OutlinedButton(enabled = !busy, onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(tr("Choose a photo")) }
            if (Photos.of(me) != null) TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch { if (vm.withAccount { IroncueApi.removePhoto(it) } is IroncueApi.Result.Ok) Photos.changed(me) else note = tr("No connection. Try again."); busy = false }
            }) { Text(tr("Remove photo"), color = Brand.Down) }
        }
        Text(tr("Everyone who can see your profile sees your photo. Use a picture of yourself, nothing offensive."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = TextAlign.Center)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Down, textAlign = TextAlign.Center) }
    }
}
