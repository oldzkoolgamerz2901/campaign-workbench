package workbench.writing.application

import workbench.writing.api.SourceAssociationData
import java.util.UUID
import workbench.writing.domain.SyncBaseline

interface SourceAssociationStore {
    fun list(campaign: UUID): List<SourceAssociationData>
    fun put(campaign: UUID, association: SourceAssociationData)
    fun baselines(campaign: UUID): Map<UUID, SyncBaseline>
    fun acknowledge(campaign: UUID, card: UUID, baseline: SyncBaseline)
}
