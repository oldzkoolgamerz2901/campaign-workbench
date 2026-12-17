package workbench.writing.application

import workbench.platform.api.*
import workbench.writing.api.*
import java.util.UUID

interface ApprovedRevisionStore {
    fun get(campaign: UUID, draft: UUID, revision: Long): ApprovedDraft?
}

class SessionDraftService(private val drafts: DraftStore, private val library: CardLibraryService,
    private val images: WritingImageStore) : SessionDrafts {
    override fun current(campaign: UUID, cards: Set<UUID>) = library.currentCards(campaign, cards)
    override fun shareable(campaign: UUID, cards: Set<UUID>): Map<UUID, ShareableDraft> {
        if (cards.isEmpty()) return emptyMap()
        val selected = drafts.shareFields(campaign, cards).groupBy { it.card }
            .mapNotNull { it.value.singleOrNull() }
        val hashes = selected.flatMap { listOfNotNull(it.artworkHash, it.detailsHash) }.toSet()
        val derivatives = images.derivativeHashes(WritingImageOwner.Campaign(campaign), hashes)
        fun image(hash: String?) = hash?.let { ShareableImage(it, derivatives[it].orEmpty()) }
        return selected.associate { draft ->
            draft.card to ShareableDraft(draft.draft, draft.title, draft.type, draft.summary, draft.tags, draft.backText, draft.quote,
                draft.stats, image(draft.artworkHash), image(draft.detailsHash))
        }
    }

    override fun imageMetadata(campaign: UUID, hash: String) = images.metadata(WritingImageOwner.Campaign(campaign), hash)
    override fun imageOriginal(campaign: UUID, hash: String) = images.original(WritingImageOwner.Campaign(campaign), hash)
    override fun roles(campaign: UUID) = drafts.roles(campaign)
    override fun bundle(campaign: UUID, hash: String) = images.bundle(WritingImageOwner.Campaign(campaign), hash)
    override fun derivative(campaign: UUID, hash: String, variant: ImageVariant) =
        images.derivative(WritingImageOwner.Campaign(campaign), hash, ImageLimits.POLICY, variant)
}
