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
    override fun imageMetadata(campaign: UUID, hash: String) = images.metadata(WritingImageOwner.Campaign(campaign), hash)
    override fun imageOriginal(campaign: UUID, hash: String) = images.original(WritingImageOwner.Campaign(campaign), hash)
    override fun roles(campaign: UUID) = drafts.roles(campaign)
    override fun bundle(campaign: UUID, hash: String) = images.bundle(WritingImageOwner.Campaign(campaign), hash)
    override fun derivative(campaign: UUID, hash: String, variant: ImageVariant) =
        images.derivative(WritingImageOwner.Campaign(campaign), hash, ImageLimits.POLICY, variant)
}
