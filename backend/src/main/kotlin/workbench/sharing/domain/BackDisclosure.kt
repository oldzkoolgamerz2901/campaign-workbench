package workbench.sharing.domain

/** Initial distribution can choose any valid state. Subsequent reveals are permanent. */
enum class BackDisclosure {
    FRONT_ONLY, BACK_REVEALED, STATS_REVEALED;

    fun revealBack() = if (this == FRONT_ONLY) BACK_REVEALED else this

    fun revealStats(hasStats: Boolean): BackDisclosure? =
        if (this != FRONT_ONLY && hasStats) STATS_REVEALED else null

    companion object {
        fun initial(back: Boolean, stats: Boolean, hasStats: Boolean): BackDisclosure? {
            val state = if (back) BACK_REVEALED else FRONT_ONLY
            return if (stats) state.revealStats(hasStats) else state
        }
    }
}
