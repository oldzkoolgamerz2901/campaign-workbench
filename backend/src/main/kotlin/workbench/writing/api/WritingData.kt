package workbench.writing.api

import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID
import workbench.platform.api.ImageMetadata
import com.fasterxml.jackson.annotation.JsonInclude
import workbench.sources.api.AuthoredPreview
import workbench.sources.api.AuthoringCatalog

data class DraftFields(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val title: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val type: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val status: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val tags: List<String>, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val summary: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val body: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val path: String, val backText: String = "", val quote: String = "", @get:com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) val stats: DraftStats? = null
)
data class DraftData(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val campaign: UUID, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val card: UUID, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val fields: DraftFields, val origin: DraftOriginData? = null, val recovery: RecoveryOriginData? = null, @get:JsonInclude(JsonInclude.Include.NON_NULL) val image: ImageMetadata? = null, val encoding: Int = 1, @get:JsonInclude(JsonInclude.Include.NON_NULL) val detailsImage: ImageMetadata? = null)
data class DraftList(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val drafts: List<DraftData>, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val catalog: AuthoringCatalog)
data class CreateDraft(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val type: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val template: Boolean, val enemyId: String? = null)
data class EnemySummary(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String
)
data class EnemyList(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val enemies: List<EnemySummary>)
data class SaveDraft(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val fields: DraftFields, val imageAction: String = "keep", val detailsImageAction: String = "keep", val confirmation: String? = null)
data class DraftPreview(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val preview: AuthoredPreview, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val pathIssues: List<String>, val checkedLinks: List<workbench.sources.api.CheckedLink> = emptyList(), val capture: UUID? = null, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val layout: workbench.sources.api.CardLayout? = null)

data class RecoveryOriginData(val workspace: UUID, val campaign: UUID, val draft: UUID, val card: UUID, val revision: Long)
