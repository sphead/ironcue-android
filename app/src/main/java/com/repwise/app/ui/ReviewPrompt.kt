package com.repwise.app.ui

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/** Google Play's own rating prompt (Play decides whether it appears; nothing is shown if it doesn't). */
object ReviewPrompt {
    fun launch(activity: Activity) {
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (task.isSuccessful && !activity.isFinishing) runCatching { manager.launchReviewFlow(activity, task.result) }
            }
        }
    }
}
