package workbench.sharing.application

import arrow.core.raise.*
import workbench.campaigns.api.Campaigns
import workbench.platform.api.*
import workbench.preparation.api.PreparedImageIdentity
import workbench.sharing.api.*
import workbench.writing.api.SessionDrafts
import workbench.writing.api.ShareableImage
import java.security.MessageDigest
import java.util.UUID

class CopyUpdateService(private val campaigns: Campaigns, private val writing: SessionDrafts,
    private val players: SharingStore, private val cards: SharedCardStore, private val tx: Transactions) {

    fun review(campaign: UUID, anchor: UUID) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val origin = ensureNotNull(cards.copyOrigin(campaign, anchor)) { unavailable() }
        val logicalCard = origin.logicalCard
        val source = source(campaign, logicalCard)
        ensure(origin.legacyDraft == null || origin.legacyDraft == source.draft) { unavailable() }
        val copies = cards.activeCopies(campaign, setOf(logicalCard)).mapNotNull { copy ->
            candidate(campaign, copy, source)?.let { proposed ->
                SharedCopyUpdatePreview(copy.recipient, proposed.recipientName, proposed.card.forPlayer(), proposed.stamp)
            }
        }
        SharedCopyReview(logicalCard, source.fingerprint, copies)
    } }

    fun image(campaign: UUID, logicalCard: UUID, fingerprint: String, details: Boolean) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val source = source(campaign, logicalCard)
        ensure(source.fingerprint == fingerprint) { changed() }
        val image = ensureNotNull(if (details) source.details else source.front) { unavailable() }
        val loaded = writing.derivative(campaign, image.hash, ImageVariant.DISPLAY)
        ensureNotNull(loaded?.takeIf { it.content.sha256 == image.key }) { changed() }
    } }

    fun confirm(campaign: UUID, request: ConfirmSharedCopyUpdate) = tx.run { either {
        // Writing saves, player and DM commands, and copy updates share this campaign lock.
        campaigns.configuration(campaign).bind()
        ensure(request.copies.isNotEmpty()) { Failure.Invalid("sharing.copy-selection", "Select copies to update.") }
        val intent = digest(listOf(request.logicalCard.toString()) + request.copies.toSortedMap().flatMap { (id, stamp) -> listOf(id, stamp) })
        val receipt = cards.copyUpdateReceipt(campaign, request.operation)
        if (receipt != null) {
            ensure(receipt == intent) { Failure.Conflict("sharing.copy-operation", "This update was already used with a different selection.") }
        } else {
            val source = source(campaign, request.logicalCard)
            val active = cards.activeCopies(campaign, setOf(request.logicalCard)).associateBy { it.id.toString() }
            val selected = request.copies.map { (id, stamp) ->
                val copy = ensureNotNull(active[id]) { changed() }
                val proposed = ensureNotNull(candidate(campaign, copy, source)) { changed() }
                ensure(proposed.stamp == stamp) { changed() }
                copy to (proposed.card.statsRevealed == true)
            }
            val content = CopyUpdateContent(source.visible, bundle(campaign, source.front), bundle(campaign, source.details), source.fingerprint)
            selected.forEach { (copy, revealStats) -> cards.updateCopy(campaign, copy, content, revealStats) }
            cards.recordCopyUpdate(campaign, request.operation, intent)
        }
    } }

    private fun Raise<Failure>.source(campaign: UUID, logicalCard: UUID): Source {
        val card = ensureNotNull(writing.shareable(campaign, setOf(logicalCard))[logicalCard]) { unavailable() }
        val visible = SharedCardContent(card.title.ifBlank { "Untitled card" }, card.type.ifBlank { "card" }, card.summary,
            card.tags, card.backText, card.quote, card.stats?.sharedStats())
        val fingerprint = ensureNotNull(comparableFingerprint(visible, card.artwork?.identity(), card.detailsImage?.identity())) { unavailable() }
        return Source(card.draft, visible, card.artwork, card.detailsImage, fingerprint)
    }

    private fun candidate(campaign: UUID, copy: ActiveCopy, source: Source): Candidate? {
        if (copy.legacyDraft != null && copy.legacyDraft != source.draft) return null
        if (copy.compare(source.visible, source.front != null, source.details != null, source.fingerprint) != SharedCopyStatus.OUTDATED) return null
        val player = copy.recipient?.let { players.player(campaign, it) ?: return null }
        val name = player?.displayName ?: "Group"
        val revealStats = copy.backRevealed && copy.statsRevealed && copy.visible.stats != null && source.visible.stats != null
        val stamp = digest(listOf(campaign, copy.logicalCard, source.draft, source.fingerprint, copy.id,
            copy.snapshot, copy.lastEvent, copy.recipient, player?.active, name, copy.mode, copy.backRevealed, copy.statsRevealed).map { it.toString() })
        return Candidate(name, SharedCardData(copy.id, source.visible, copy.mode, source.front != null,
            backRevealed = copy.backRevealed, detailsImage = source.details != null, statsRevealed = revealStats,
            artworkKey = source.front?.key, detailsImageKey = source.details?.key), stamp)
    }

    private fun Raise<Failure>.bundle(campaign: UUID, image: ShareableImage?): ProcessedImage? = image?.let {
        val loaded = writing.bundle(campaign, it.hash)
        ensureNotNull(loaded?.takeIf { bundle ->
            bundle.metadata.hash == it.hash && bundle.derivatives.associate { derivative -> derivative.variant to derivative.content.sha256 } == it.derivatives
        }) { changed() }
    }

    private fun ShareableImage.identity() = PreparedImageIdentity(hash, derivatives)
    private val ShareableImage.key get() = derivatives[ImageVariant.DISPLAY]
    private fun digest(fields: List<String>): String {
        val encoded = fields.joinToString("") { "${it.length}:$it" }.toByteArray()
        return MessageDigest.getInstance("SHA-256").digest(encoded).toHexString()
    }
    private fun changed() = Failure.Conflict("sharing.copy-review-changed", "Copies or saved content changed. Review again before updating.")
    private fun unavailable() = Failure.Conflict("sharing.copy-source-unavailable", "The saved origin or its artwork could not be verified.")

    private data class Source(val draft: UUID, val visible: SharedCardContent, val front: ShareableImage?,
        val details: ShareableImage?, val fingerprint: String)
    private data class Candidate(val recipientName: String, val card: SharedCardData, val stamp: String)
}
