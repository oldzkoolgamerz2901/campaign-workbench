package workbench.sharing.application

import workbench.sharing.api.*

/** Filter before serialization and layout. Players receive no information about withheld stats. */
internal fun SharedCardData.forPlayer(): SharedCardData = copy(
    statsRevealed = null,
    visible = when {
        !backRevealed -> SharedCardContent(title = visible.title, type = visible.type, summary = visible.summary, quote = visible.quote)
        statsRevealed == true -> visible
        else -> visible.copy(stats = null)
    }
)

internal fun SharedCollection.forPlayer() = copy(cards = cards.map { it.forPlayer() })
