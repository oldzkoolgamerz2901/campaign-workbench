package workbench.writing.api

import arrow.core.Either
import workbench.platform.api.Failure
import java.util.UUID

/** Called under the campaign lock after revision validation. Null target means deletion. */
data class CardChange(val campaign: UUID, val card: UUID, val draft: UUID, val revision: Long,
    val title: String, val targetType: String?, val titles: Map<UUID, String>)

interface CardConsequences {
    fun apply(change: CardChange, confirmation: String?): Either<Failure, Unit>
}
