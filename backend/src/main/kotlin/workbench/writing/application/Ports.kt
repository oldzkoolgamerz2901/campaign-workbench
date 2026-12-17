package workbench.writing.application

import workbench.writing.api.DraftStats
import workbench.writing.domain.Draft
import workbench.writing.domain.ExportArtifact
import workbench.writing.domain.ExportEntry
import java.util.UUID

data class DraftShareFields(val card: UUID, val draft: UUID, val title: String, val type: String, val summary: String,
    val tags: List<String>, val backText: String, val quote: String, val stats: DraftStats?,
    val artworkHash: String?, val detailsHash: String?)

interface DraftStore {
    fun shareFields(campaign: UUID, cards: Set<UUID>): List<DraftShareFields>
    fun titles(campaign: UUID): Map<UUID, String>
    fun roles(campaign: UUID): Map<UUID, workbench.writing.api.SessionRole>
    fun contentStamp(campaign: UUID): String
    fun list(campaign: UUID): List<Draft>
    fun get(campaign: UUID, id: UUID): Draft?
    fun put(draft: Draft)
    fun delete(campaign: UUID, id: UUID)
}
interface ExportStore {
    fun list(campaign: UUID, draft: UUID): List<ExportEntry>
    fun get(campaign: UUID, draft: UUID, id: UUID): ExportArtifact?
    fun put(artifact: ExportArtifact)
}
