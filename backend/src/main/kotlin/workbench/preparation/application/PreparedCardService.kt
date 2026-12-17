package workbench.preparation.application

import arrow.core.raise.*
import workbench.preparation.api.*
import workbench.platform.api.*
import workbench.preparation.domain.PreparedItem
import workbench.writing.api.SessionDrafts
import workbench.writing.api.ShareableDraft
import workbench.writing.api.ShareableImage
import java.util.UUID

class PreparedCardService(private val preparation: PreparationService, private val writing: SessionDrafts,
    private val tx: Transactions) : PreparedCards {

    override fun shareSources(campaign: UUID, session: UUID) = tx.run { either {
        val members = preparation.load(campaign, session).bind().items
        val live = writing.shareable(campaign, members.mapNotNull { it.libraryCard }.toSet())
        members.map { it.shareSource(it.libraryCard?.let(live::get)) }
    } }

    override fun shareImage(campaign: UUID, session: UUID, item: UUID, hash: String, details: Boolean) = tx.run { either {
        val member = preparation.distributionMember(campaign, session, item).bind()
        val live = member.libraryCard?.let { writing.shareable(campaign, setOf(it))[it] }
        val source = member.shareSource(live)
        val image = if (details) source.detailsImage else source.artwork
        ensure(image?.hash == hash) { missingImage() }
        ensureNotNull(if (member.libraryCard != null) writing.derivative(campaign, hash, ImageVariant.DISPLAY)
            else preparation.derivative(campaign, hash, ImageVariant.DISPLAY)) { missingImage() }
    } }

    override fun card(campaign: UUID, session: UUID, item: UUID) = tx.run { either {
        val member = preparation.distributionMember(campaign, session, item).bind()
        val current = preparation.forDistribution(campaign, member).bind()
        val live = member.libraryCard?.let { writing.shareable(campaign, setOf(it))[it] }
        ensure(member.libraryCard == null || live != null) { Failure.NotFound("sharing.source", "Library card is unavailable.") }
        val source = member.shareSource(live)
        fun bundle(image: ImageMetadata) =
            (if (member.libraryCard != null) writing.bundle(campaign, image.hash) else preparation.artwork(campaign, image.hash))
                ?.takeIf { it.metadata == image }
        ensure(source.artwork?.hash == current.image?.hash && source.detailsImage?.hash == current.detailsImage?.hash) { missingImage() }
        val artwork = current.image?.let { image -> ensureNotNull(bundle(image)) { missingImage() } }
        val details = current.detailsImage?.let { image -> ensureNotNull(bundle(image)) { missingImage() } }
        val provenance = current.provenance
        val authored = provenance.authored
        PreparedCard(source.visible, artwork,
            PreparedCardProvenance(member.provenance.campaign,session,item,provenance.capture,provenance.path,provenance.section,
                provenance.documentHash,provenance.contentHash,provenance.kind,authored?.draft,member.libraryCard ?: authored?.card,
                authored?.revision,authored?.approval,member.libraryCard), details)
    } }

    private fun PreparedItem.shareSource(live: ShareableDraft?): PreparedShareSource {
        if (libraryCard != null) {
            fun identity(image: ShareableImage?) = image?.let { PreparedImageIdentity(it.hash, it.derivatives) }
            val content = live?.let {
                PreparedCardContent(it.title.ifBlank { "Untitled card" }, it.type.ifBlank { "card" }, it.summary,
                    it.tags, it.backText, it.quote, it.stats?.preparedStats())
            } ?: PreparedCardContent("Unavailable Library card", "card")
            return PreparedShareSource(id, libraryCard, live?.draft, content, identity(live?.artwork), identity(live?.detailsImage), live != null)
        }
        val metadata = capturedSource?.classification?.metadata
        val content = PreparedCardContent(metadata?.title?.takeIf { it.isNotEmpty() } ?: title,
            metadata?.type?.takeIf { it.isNotEmpty() } ?: "card", metadata?.summary.orEmpty(), metadata?.tags.orEmpty(),
            metadata?.backText.orEmpty(), metadata?.quote.orEmpty(), stats)
        val available = capturedSource?.classification?.issues?.none { it.code == "session.incomplete" } != false
        return PreparedShareSource(id, null, null, content, image?.let { PreparedImageIdentity(it.hash) },
            detailsImage?.let { PreparedImageIdentity(it.hash) }, available)
    }

    private fun missingImage() = Failure.NotFound("sharing.source-artwork", "Source image is unavailable.")
}
