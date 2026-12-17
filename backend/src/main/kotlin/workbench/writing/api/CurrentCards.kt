package workbench.writing.api

import workbench.platform.api.ImageMetadata
import workbench.sources.api.CardFitIssue
import workbench.sources.api.CheckedLink
import java.util.UUID
import io.swagger.v3.oas.annotations.media.Schema

/** Current saved fields only. No retained source envelope, approval or media bytes. */
data class CurrentCard(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val card: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val draft: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val fields: DraftFields,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) val image: ImageMetadata?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) val detailsImage: ImageMetadata?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val ready: Boolean,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val issues: List<String>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val fitIssues: List<CardFitIssue>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val anchors: Map<String, String>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val links: List<CheckedLink>
)

data class CurrentCards(val capture: UUID?, val cards: Map<UUID, CurrentCard>)
