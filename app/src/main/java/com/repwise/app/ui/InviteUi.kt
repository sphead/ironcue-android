package com.repwise.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.auth.IroncueApi.Result
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

internal fun inviteError(r: Result<*>): String = when {
    r is Result.Rejected && r.error == "invalid_code" -> tr("That code doesn't exist. Check it and try again.")
    r is Result.Rejected && r.error == "own_code" -> tr("That's your own code. Share it with a friend instead.")
    r is Result.Rejected && r.error == "not_new" -> tr("Invite codes are for new accounts, within 7 days of signing up.")
    r is Result.Rejected && r.error == "already_joined" -> tr("You already used an invite code.")
    r is Result.Rejected && r.error == "not_allowed" -> tr("This code can't be used with your account.")
    r is Result.Rejected && r.error == "limit_reached" -> tr("This code was used a lot today. Try again tomorrow.")
    r is Result.Rejected && r.code == 429 -> tr("Too many tries. Wait a minute and try again.")
    r is Result.Offline -> tr("You're offline. Try again when you're connected.")
    else -> tr("Something went wrong. Try again.")
}

/** "2 weeks", "1 month", "3 months" for a reward length in days. */
fun proLength(days: Int): String = when {
    days % 30 == 0 && days >= 60 -> tr("{0} months", days / 30)
    days == 30 -> tr("1 month")
    days % 7 == 0 -> if (days == 7) tr("1 week") else tr("{0} weeks", days / 7)
    else -> tr("{0} days", days)
}

private fun rewardTitle(r: IroncueApi.InviteReward): String = when (r.kind) {
    "friend" -> tr("Joined with a friend's code: {0} of Pro", proLength(r.days))
    "inviter1" -> tr("1st friend: {0} of Pro", proLength(r.days))
    "inviter3" -> tr("3rd friend: {0} of Pro", proLength(r.days))
    "inviter6" -> tr("6th friend: {0} of Pro", proLength(r.days))
    "founder" -> tr("Founding member: {0} of Pro", proLength(r.days))
    else -> proLength(r.days)
}

internal fun rewardShort(r: IroncueApi.InviteReward): Pair<String, String> = when (r.kind) {
    "friend" -> proLength(r.days) + tr(" of Pro") to tr("Joined with a friend")
    "inviter1" -> proLength(r.days) + tr(" of Pro") to tr("1st friend")
    "inviter3" -> proLength(r.days) + tr(" of Pro") to tr("3rd friend")
    "inviter6" -> proLength(r.days) + tr(" of Pro") to tr("6th friend")
    "founder" -> proLength(r.days) + tr(" of Pro") to tr("Founding member")
    else -> proLength(r.days) to ""
}

/** "Founding members: 37 of 100 spots left", your progress, or your number. */
@Composable
fun FounderSection(f: IroncueApi.Founder) {
    Text(tr("Founding members"), style = MaterialTheme.typography.labelLarge)
    when {
        f.number != null -> Text(tr("You're founding member #{0}. Thank you for being here from the start!", f.number), style = MaterialTheme.typography.bodyMedium)
        f.left > 0 -> {
            Text(tr("{0} of {1} spots left. Finish 2 workouts on 2 different days (20+ minutes and 6+ sets each) to get 3 months of Pro and the Founding member badge.", f.left, f.total),
                style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress = { f.progress / f.needed.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
            Text(tr("{0} of {1} workouts", f.progress, f.needed), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        else -> Text(tr("All {0} founding-member spots are taken.", f.total), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}

