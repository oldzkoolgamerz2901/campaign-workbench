package workbench.sharing.application

import arrow.core.raise.*
import workbench.campaigns.api.Campaigns
import workbench.platform.api.*
import workbench.preparation.api.*
import workbench.sharing.api.*
import workbench.sharing.domain.BackDisclosure
import java.util.UUID

class DistributionService(private val campaigns: Campaigns, private val prepared: PreparedCards,
    private val players: SharingStore, private val cards: SharedCardStore, private val tx: Transactions, private val clock: SharingClock, private val piles: PileStore) {
    fun picker(campaign: UUID, session: UUID) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val sources = prepared.shareSources(campaign, session).bind()
        val copies = cards.activeCopies(campaign, sources.mapNotNull { it.card }.toSet()).groupBy { it.logicalCard }
        SharePicker(sources.map { source ->
            val visible = source.visible.sharedContent()
            val artwork = source.artwork
            val details = source.detailsImage
            val reviewed = comparableFingerprint(visible, artwork, details)
            val associated = copies[source.card].orEmpty().filter { it.legacyDraft == null || it.legacyDraft == source.draft }
            val recipients = associated.groupBy { it.recipient }.map { (recipient, active) ->
                val instances = active.map { copy ->
                    val status = if (source.available) copy.compare(visible, artwork != null, details != null, reviewed)
                        else SharedCopyStatus.UNKNOWN
                    SharedCopySummary(copy.id, copy.visible.title, copy.mode, status)
                }
                SharedRecipientSummary(recipient, instances.size, instances.count { it.status == SharedCopyStatus.OUTDATED }, instances)
            }
            SharePickerCard(source.item, visible, artwork?.hash, details?.hash, source.available,
                recipients.sumOf { it.total }, recipients.sumOf { it.outdated }, recipients)
        })
    } }

    fun sourceImage(campaign: UUID, session: UUID, item: UUID, hash: String, details: Boolean) =
        prepared.shareImage(campaign, session, item, hash, details)

    fun preview(campaign: UUID, request: PreviewSharedCard) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val source = prepared.card(campaign, request.session, request.item).bind()
        SharedCardPreview(fingerprint(source), source.visible.sharedContent(), source.artwork != null, source.detailsImage != null)
    } }
    fun previewArtwork(campaign: UUID, request: DistributeCard, details: Boolean = false) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val source = prepared.card(campaign, request.session, request.item).bind()
        ensure(fingerprint(source) == request.fingerprint) { changed() }
        ensureNotNull((if (details) source.detailsImage else source.artwork)?.derivatives?.singleOrNull { it.variant == ImageVariant.DISPLAY }) { missing() }
    } }
    fun distribute(campaign: UUID, request: DistributeCard) = tx.run { either {
        campaigns.configuration(campaign).bind()
        val previous = cards.operation(campaign, request.operation)
        if (previous != null) {
            ensure(previous.first == request) { Failure.Conflict("sharing.operation", "This operation was already used with different parameters.") }
            val card = ensureNotNull(previous.second) { missing() }
            ensureNotNull(cards.retained(campaign, card)?.card) { missing() }
        } else {
            request.recipient?.let { ensureNotNull(players.player(campaign, it)) { missing() } }
            val source = prepared.card(campaign, request.session, request.item).bind()
            ensure(fingerprint(source) == request.fingerprint) { changed() }
            ensure(BackDisclosure.initial(request.revealBack, request.revealStats, source.visible.stats != null) != null) {
                Failure.Invalid("sharing.disclosure", "Revealing stats requires a revealed back and a card with stats.")
            }
            ensure(request.recipient==null || (request.pile==null && request.newPile==null)) { invalidDestination() }
            ensure(request.pile==null || request.newPile==null) { invalidDestination() }
            request.pile?.let { id -> ensure(piles.piles(campaign,null).any { it.id==id }) { invalidDestination() } }
            val destination=request.newPile?.let { name ->
                val trimmed=name.trim()
                ensure(trimmed.isNotEmpty() && trimmed.length<=200) { Failure.Invalid("sharing.pile-name","Enter a pile name of 1–200 characters.") }
                piles.create(campaign,null,trimmed)
            } ?: request.pile
            val card=cards.insert(campaign, request, source.freezeForSharing(), clock.now())
            if(destination!=null) piles.move(campaign,null,card.id,destination,null)
            ensureNotNull(cards.card(campaign,card.id)?.second) { missing() }
        }
    } }
    fun destinationTotals(campaign: UUID) = tx.run { either {
        campaigns.configuration(campaign).bind()
        SharedDestinationTotals(cards.destinationTotals(campaign))
    } }

    fun collection(campaign: UUID, recipient: UUID?) = tx.run { either {
        campaigns.configuration(campaign).bind()
        recipient?.let { ensureNotNull(players.player(campaign, it)) { missing() } }
        SharedCollection(cards.cards(campaign, recipient),piles.piles(campaign,recipient))
    } }
    fun artwork(campaign: UUID, card: UUID, details: Boolean = false) = tx.run { either {
        campaigns.configuration(campaign).bind()
        ensureNotNull(cards.artwork(campaign, card, details)) { missing() }
    } }
    private fun invalidDestination() = Failure.Conflict("sharing.destination", "Destination is unavailable. Choose a current Group pile or Unsorted.")
    private fun changed() = Failure.Conflict("sharing.preview-changed", "Prepared card changed. Review a fresh preview before sharing.")
    private fun missing() = Failure.NotFound("sharing.card", "Card, artwork or recipient is unavailable.")
}
