package workbench.writing.adapter.persistence

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import workbench.writing.api.SourceAssociationData
import workbench.writing.application.SourceAssociationStore
import java.util.UUID
import workbench.writing.domain.SyncBaseline

@Repository
class JdbcSourceAssociationStore(private val jdbc: JdbcTemplate) : SourceAssociationStore {
    override fun list(campaign: UUID) = jdbc.query(
        "SELECT card,path,declared_id,capture,hash FROM writing.source_association WHERE campaign=? ORDER BY card",
        { r, _ -> SourceAssociationData(r.getObject("card", UUID::class.java), r.getString("path"), r.getObject("declared_id", UUID::class.java), r.getObject("capture", UUID::class.java), r.getString("hash")) }, campaign)
    override fun put(campaign: UUID, association: SourceAssociationData) {
        jdbc.update("""INSERT INTO writing.source_association(campaign,card,path,declared_id,capture,hash) VALUES (?,?,?,?,?,?)
            ON CONFLICT (campaign,card) DO UPDATE SET path=excluded.path,declared_id=excluded.declared_id,capture=excluded.capture,hash=excluded.hash""",
            campaign, association.card, association.path, association.declaredId, association.capture, association.hash)
    }

    override fun baselines(campaign: UUID) = jdbc.query(
        "SELECT card, sync_source, sync_card FROM writing.source_association WHERE campaign=? AND sync_version=?",
        { r, _ -> r.getObject("card", UUID::class.java) to SyncBaseline(r.getString("sync_source"), r.getString("sync_card")) },
        campaign, SyncBaseline.VERSION
    ).toMap()

    override fun acknowledge(campaign: UUID, card: UUID, baseline: SyncBaseline) {
        check(jdbc.update("""UPDATE writing.source_association SET sync_version=?, sync_source=?, sync_card=?
            WHERE campaign=? AND card=?""", SyncBaseline.VERSION, baseline.source, baseline.card, campaign, card) == 1)
    }
}
