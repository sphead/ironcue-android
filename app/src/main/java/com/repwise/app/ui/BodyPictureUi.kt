package com.repwise.app.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.repwise.app.R
import com.repwise.app.engine.BodyMap
import com.repwise.app.engine.BodyPictures
import com.repwise.app.engine.tr

/** Picture file for a name from [BodyPictures]. Listed by hand so the build keeps every picture. */
private fun drawableFor(name: String): Int = when (name) {
    "body_glute_front" -> R.drawable.body_glute_front
    "body_glute_back" -> R.drawable.body_glute_back
    "body_strength_front" -> R.drawable.body_strength_front
    "body_strength_back" -> R.drawable.body_strength_back
    "body_ppl_front" -> R.drawable.body_ppl_front
    "body_ppl_back" -> R.drawable.body_ppl_back
    "body_arms_front" -> R.drawable.body_arms_front
    "body_arms_back" -> R.drawable.body_arms_back
    "body_lean_front" -> R.drawable.body_lean_front
    "body_busy_front" -> R.drawable.body_busy_front
    "body_allback" -> R.drawable.body_allback
    "body_power_front" -> R.drawable.body_power_front
    "body_power_back" -> R.drawable.body_power_back
    "body_upper_front" -> R.drawable.body_upper_front
    "body_upper_back" -> R.drawable.body_upper_back
    "body_posture_front" -> R.drawable.body_posture_front
    "body_posture_back" -> R.drawable.body_posture_back
    "body_runner_front" -> R.drawable.body_runner_front
    "body_runner_back" -> R.drawable.body_runner_back
    else -> R.drawable.body_allfront
}

/** A man and a woman, front or back, with the muscles this program works coloured in. */
@Composable
fun BodyPicture(programId: String, back: Boolean, modifier: Modifier = Modifier) {
    val main = BodyMap.mainText(BodyMap.levels(programId))
    val desc = (if (back) tr("Back of the body") else tr("Front of the body")) + ": " +
        (main?.let { tr("works {0}", it) } ?: tr("works the whole body"))
    Image(
        painter = painterResource(drawableFor(BodyPictures.of(programId).side(back))),
        contentDescription = desc,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
