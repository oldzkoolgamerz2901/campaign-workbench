package workbench.preparation.application

import arrow.core.raise.*
import workbench.platform.api.*
import java.util.UUID

class PreparedArtworkService(private val preparation: PreparationService, private val tx: Transactions) {
    fun read(campaign: UUID, session: UUID, item: UUID, variant: ImageVariant, details: Boolean = false) = tx.run { either {
        val missing = Failure.NotFound("image.not-found", "Artwork is not available for this prepared item.")
        val s = preparation.open(campaign, session).bind()
        val current = s.items.singleOrNull { it.id == item }
        val m = ensureNotNull(if (details) current?.detailsImage else current?.image) { missing }
        ensure(preparation.exportMetadata(campaign, m.hash) == m) { missing }
        ensureNotNull(preparation.derivative(campaign, m.hash, variant)) { missing }
    } }
}
