package com.repwise.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.delay

/**
 * Live banners (approved Dec 19, same as iOS): new activity slides down from the top while the app is open, about
 * 4 s each; swipe up to dismiss, tap to open Activity. Several queue up, at most 3.
 */
@Composable
fun ActivityBanner(vm: MainViewModel) {
    val banners by vm.banners.collectAsStateWithLifecycle()
    val i = banners.firstOrNull()
    Box(Modifier.fillMaxWidth().zIndex(10f), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(i != null, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
            val item = i ?: return@AnimatedVisibility
            LaunchedEffect(item) { delay(4_000); if (vm.banners.value.firstOrNull() == item) vm.dismissBanner() }
            val who = item.displayName ?: item.names.firstOrNull() ?: tr("Ironcue")
            Surface(
                onClick = {
                    vm.dismissBanner()
                    if (item.postId != null && item.kind in setOf("comment", "likes", "record", "post")) vm.openTarget(item.postId, null, item.kind == "comment")
                    else if (item.kind == "follow" && item.username != null) vm.openTarget(null, item.username, false)
                    else ActivityBell.open()
                },
                shape = RoundedCornerShape(22.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), shadowElevation = 8.dp,
                modifier = Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()
                    .pointerInput(item) { detectVerticalDragGestures { _, dy -> if (dy < -12) vm.dismissBanner() } },
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(36.dp).clip(CircleShape).let { it }, contentAlignment = Alignment.Center) {
                        Surface(color = Brand.Blue, shape = CircleShape, modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text(who.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(who, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(com.repwise.app.notify.CommunityCheck.line(item), style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (item.muscles.isNotEmpty()) ActivityThumb(item.muscles)
                }
            }
        }
    }
}
