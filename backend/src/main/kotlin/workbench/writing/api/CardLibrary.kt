package workbench.writing.api

import arrow.core.Either
import workbench.writing.domain.MarkdownSyncState
import workbench.platform.api.*
import workbench.sources.api.*
import java.util.UUID

/** Path/declaredId are the current locator; capture/hash retain the review baseline.
 * Association evidence survives working-Draft deletion; provenance remains in immutable snapshots. */
data class SourceAssociationData(val card: UUID, val path: String, val declaredId: UUID?, val capture: UUID, val hash: String)
data class EditLibrarySource(val capture: UUID, val path: String)
data class LibrarySourceState(val path: String, val capture: UUID?, val declaredId: UUID?, val state: String, val hash: String?,
    val syncState: MarkdownSyncState, val safeUpdate: Boolean = false)
data class LibraryEntry(
    val key: String, val card: UUID?, val draft: UUID?, val revision: Long?, val title: String,
    val classification: SourceClassification, val image: ImageMetadata?, val sources: List<LibrarySourceState>,
    val conflicts: List<String>, val ready: Boolean, val fitIssues: List<workbench.sources.api.CardFitIssue> = emptyList(), val detailsImage: ImageMetadata? = null, val stats: DraftStats? = null,
    val preparationIssues: List<String> = emptyList(),
)
data class CardLibrary(val campaign: UUID, val capture: UUID?, val entries: List<LibraryEntry>)
data class AdventureChoice(val destination: String, val entry: LibraryEntry?, val problem: String?)
data class LibraryDocument(
    val entry: LibraryEntry, val markdown: String, val source: SourceDocument?, val draftPreview: DraftPreview?, val draft: DraftData?,
    val adventureChoices: List<AdventureChoice> = emptyList(), val checkedLinks: List<CheckedLink> = emptyList()
)
data class ContentStamp(val value: String)

interface CardLibraries {
    fun contentStamp(campaign: UUID): Either<Failure, ContentStamp>
    fun currentCards(campaign: UUID, cards: Set<UUID>): Either<Failure, CurrentCards>
    fun list(campaign: UUID, query: String = "", filter: SourceFilter = SourceFilter()): Either<Failure, CardLibrary>
    /** Match the catalogue representation: Draft ID and revision together, or both null for a Source. */
    fun document(campaign: UUID, key: String, capture: UUID?, revision: Long?, sourcePath: String? = null, draft: UUID? = null, linkPath: String? = null): Either<Failure, LibraryDocument>
    fun reviewMarkdown(campaign: UUID, selection: MarkdownSelection): Either<Failure, MarkdownReview>
    fun decideMarkdown(campaign: UUID, decision: MarkdownDecision): Either<Failure, DraftData>
    fun updateMarkdown(campaign: UUID, batch: MarkdownBatch): Either<Failure, MarkdownResults>
    fun editSource(campaign: UUID, request: EditLibrarySource): Either<Failure, DraftData>
}
