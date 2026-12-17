package workbench.writing.api

import arrow.core.Either
import workbench.platform.api.Failure
import workbench.sources.api.AuthoredPreview
import workbench.sources.api.CheckedLink
import java.util.UUID

/** Read-only access inside the campaign transaction. */
interface SessionDrafts {
    fun current(campaign: UUID, cards: Set<UUID>): Either<Failure, CurrentCards>
    fun shareable(campaign: UUID, cards: Set<UUID>): Map<UUID, ShareableDraft>
    fun imageMetadata(campaign: UUID, hash: String): workbench.platform.api.ImageMetadata?
    fun imageOriginal(campaign: UUID, hash: String): workbench.platform.api.ImageBytes?
    fun roles(campaign: UUID): Map<UUID, workbench.writing.api.SessionRole>
    fun bundle(campaign: UUID, hash: String): workbench.platform.api.ProcessedImage?
    fun derivative(campaign: UUID, hash: String, variant: workbench.platform.api.ImageVariant): workbench.platform.api.ImageDerivative?
}
data class ApprovedDraft(val snapshot: DraftData, val markdown: String, val hash: String, val preview: AuthoredPreview,
    val capture: UUID?, val links: List<CheckedLink>)

data class SessionRole(val title: String, val type: String)

data class ShareableImage(val hash: String, val derivatives: Map<workbench.platform.api.ImageVariant, String>)

data class ShareableDraft(val draft: UUID, val title: String, val type: String, val summary: String, val tags: List<String>,
    val backText: String, val quote: String, val stats: DraftStats?, val artwork: ShareableImage?, val detailsImage: ShareableImage?)
