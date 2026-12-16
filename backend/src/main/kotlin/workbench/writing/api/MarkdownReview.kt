package workbench.writing.api

import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

/** Pins both sides of one review. Content is always read from the locked campaign. */
data class MarkdownSelection(
    val capture: UUID, val path: String, val card: UUID, val draft: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long,
    val syncState: String
)

data class MarkdownBatch(val selections: List<MarkdownSelection>)
data class MarkdownOutcome(val draft: UUID, val saved: DraftData?, val problem: String?)
data class MarkdownResults(val outcomes: List<MarkdownOutcome>)

enum class MarkdownChoice { UPDATE, KEEP }
data class MarkdownDecision(val selection: MarkdownSelection, val choice: MarkdownChoice, val confirmation: String? = null)

data class MarkdownValues(
    val title: String, val type: String, val summary: String, val quote: String,
    val backText: String, val body: String, val tags: List<String>
)
data class MarkdownReview(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val saved: MarkdownValues,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val incoming: MarkdownValues
)
