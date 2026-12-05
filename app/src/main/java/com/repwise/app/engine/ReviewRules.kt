package com.repwise.app.engine

/** When the app may offer the store's rating prompt: at most twice, at least 60 days apart. */
object ReviewRules {
    const val MAX_ASKS = 2
    const val GAP_MS = 60L * 86_400_000

    fun shouldAsk(asks: Int, lastAt: Long, now: Long): Boolean =
        asks < MAX_ASKS && (asks == 0 || now - lastAt >= GAP_MS)
}
