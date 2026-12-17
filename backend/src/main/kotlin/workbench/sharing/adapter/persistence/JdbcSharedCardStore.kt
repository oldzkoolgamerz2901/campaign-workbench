package workbench.sharing.adapter.persistence

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import workbench.platform.api.*
import workbench.sharing.application.ActiveCopy
import workbench.sharing.application.CopyOrigin
import workbench.sharing.application.CopyUpdateContent
import workbench.sharing.application.FrozenSharedCard
import workbench.sharing.api.*
import workbench.sharing.domain.BackDisclosure
import workbench.sharing.application.RetainedSharedCard
import workbench.sharing.application.SharedCardStore
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class JdbcSharedCardStore(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) : SharedCardStore {
    private val select = """SELECT s.*,c.visible,c.artwork_key,c.details_image_key,EXISTS(SELECT 1 FROM sharing.card_artwork a WHERE a.campaign=s.campaign AND a.content=s.content AND a.role='FRONT') AS artwork,EXISTS(SELECT 1 FROM sharing.card_artwork a WHERE a.campaign=s.campaign AND a.content=s.content AND a.role='DETAILS') AS details_image
        FROM sharing.shared_card s JOIN sharing.card_content c ON c.campaign=s.campaign AND c.id=s.content"""
    private fun ResultSet.data() = SharedCardData(getObject("id", UUID::class.java),
        mapper.readValue(getString("visible"), SharedCardContent::class.java), SharingMode.valueOf(getString("mode")), getBoolean("artwork"), getObject("pile",UUID::class.java), getBoolean("back_revealed"), getBoolean("details_image"), getBoolean("stats_revealed"), getString("artwork_key"), getString("details_image_key"))
    private val logicalOrigin = "COALESCE(c.provenance->>'libraryCard', c.provenance->>'card')"
    private val legacyDraft = "CASE WHEN c.provenance->>'libraryCard' IS NULL THEN c.provenance->>'draft' END"
    private val originEvidence = """c.provenance->>'section' IS NULL
        AND c.provenance->>'campaign'=s.campaign::text
        AND (c.provenance->>'libraryCard' IS NOT NULL OR c.provenance->>'draft' IS NOT NULL)"""

    override fun copyOrigin(campaign: UUID, card: UUID) = jdbc.query(
        """SELECT $logicalOrigin AS logical_card, $legacyDraft AS legacy_draft FROM sharing.shared_card s
           JOIN sharing.card_content c ON c.campaign=s.campaign AND c.id=s.content
           WHERE s.campaign=? AND s.id=? AND $originEvidence""",
        { row, _ -> row.copyOrigin() }, campaign, card).singleOrNull()

    private fun ResultSet.copyOrigin(): CopyOrigin? {
        val logical = getString("logical_card")?.let(::parseUuid) ?: return null
        val draft = getString("legacy_draft")?.let { parseUuid(it) ?: return null }
        return CopyOrigin(logical, draft)
    }

    private fun parseUuid(value: String) = runCatching { UUID.fromString(value) }.getOrNull()


    override fun destinationTotals(campaign: UUID) = jdbc.query(
        """SELECT recipient, count(*) AS total FROM sharing.shared_card
           WHERE campaign=? AND state='ACTIVE' GROUP BY recipient""",
        { row, _ -> SharedDestinationTotal(row.getObject("recipient", UUID::class.java), row.getLong("total")) },
        campaign,
    )

    override fun activeCopies(campaign: UUID, logicalCards: Set<UUID>): List<ActiveCopy> {
        if (logicalCards.isEmpty()) return emptyList()
        val placeholders = logicalCards.joinToString(",") { "?" }
        return jdbc.query(
            """SELECT s.id, s.recipient, s.mode, s.content, s.back_revealed, s.stats_revealed,
                      c.visible, $logicalOrigin AS logical_card, events.last_event,
                      $legacyDraft AS legacy_draft,
                      COALESCE(c.update_fingerprint, d.parameters->>'fingerprint') AS reviewed_fingerprint,
                      EXISTS(SELECT 1 FROM sharing.card_artwork a WHERE a.campaign=s.campaign AND a.content=s.content AND a.role='FRONT') AS artwork,
                      EXISTS(SELECT 1 FROM sharing.card_artwork a WHERE a.campaign=s.campaign AND a.content=s.content AND a.role='DETAILS') AS details_image
               FROM sharing.shared_card s
               JOIN sharing.card_content c ON c.campaign=s.campaign AND c.id=s.content
               LEFT JOIN sharing.distribution d ON d.campaign=s.campaign AND d.card=s.id
               CROSS JOIN LATERAL (
                 SELECT COALESCE(max(id), 0) AS last_event,
                        COALESCE(bool_or(kind IN ('DISCARDED','WITHDRAWN')), false) AS terminal
                 FROM sharing.card_event e WHERE e.campaign=s.campaign AND e.card=s.id
               ) events
               WHERE s.campaign=? AND s.state='ACTIVE' AND NOT events.terminal AND $originEvidence
                 AND $logicalOrigin IN ($placeholders)
               ORDER BY s.recipient NULLS FIRST, s.id""",
            { row, _ -> row.copyOrigin()?.let { origin -> ActiveCopy(origin.logicalCard,
                origin.legacyDraft, row.getObject("id", UUID::class.java),
                row.getObject("recipient", UUID::class.java), mapper.readValue(row.getString("visible"), SharedCardContent::class.java),
                SharingMode.valueOf(row.getString("mode")), row.getBoolean("artwork"), row.getBoolean("details_image"),
                row.getString("reviewed_fingerprint"), row.getObject("content", UUID::class.java),
                row.getLong("last_event"), row.getBoolean("back_revealed"), row.getBoolean("stats_revealed")) } },
            campaign, *logicalCards.map(UUID::toString).toTypedArray()
        ).filterNotNull()
    }

    override fun retained(campaign: UUID, card: UUID) = jdbc.query("$select WHERE s.campaign=? AND s.id=?",
        {r,_->RetainedSharedCard(r.data(),r.getObject("recipient",UUID::class.java),r.getString("state"))},campaign,card).singleOrNull()
    override fun returnableCardIds(campaign: UUID, player: UUID) = jdbc.query(
        """SELECT s.id FROM sharing.shared_card s
           WHERE s.campaign=? AND s.recipient=? AND s.state='ACTIVE' AND s.mode='INVENTORY'""",
        { row, _ -> row.getObject("id", UUID::class.java) }, campaign, player,
    ).toSet()

    override fun transition(campaign: UUID, card: UUID, recipient: UUID?, state: String, kind: String, now: Instant): SharedCardData {
        repairDeparture(jdbc,campaign,card)
        val position=jdbc.queryForObject("SELECT COALESCE(max(position),0)+1 FROM sharing.shared_card WHERE campaign=? AND recipient IS NOT DISTINCT FROM ?::uuid AND state='ACTIVE' AND pile IS NULL",Long::class.java,campaign,recipient)!!
        jdbc.update("UPDATE sharing.shared_card SET recipient=?,state=?,position=?,pile=NULL WHERE campaign=? AND id=?",recipient,state,position,campaign,card)
        jdbc.update("INSERT INTO sharing.card_event(campaign,card,kind,recipient,occurred_at) VALUES (?,?,?,?,?)",campaign,card,kind,recipient,Timestamp.from(now))
        return retained(campaign,card)!!.card
    }
    override fun reveal(campaign: UUID, card: UUID, disclosure: BackDisclosure, now: Instant): SharedCardData {
        val changed = when (disclosure) {
            BackDisclosure.FRONT_ONLY -> error("Cannot revoke disclosure")
            BackDisclosure.BACK_REVEALED -> jdbc.update("""UPDATE sharing.shared_card SET back_revealed=true
                WHERE campaign=? AND id=? AND state='ACTIVE' AND NOT back_revealed""", campaign, card)
            BackDisclosure.STATS_REVEALED -> jdbc.update("""UPDATE sharing.shared_card SET stats_revealed=true
                WHERE campaign=? AND id=? AND state='ACTIVE' AND back_revealed AND NOT stats_revealed""", campaign, card)
        }
        if (changed == 1) jdbc.update("""INSERT INTO sharing.card_event(campaign,card,kind,recipient,occurred_at)
            SELECT campaign,id,?,recipient,? FROM sharing.shared_card WHERE campaign=? AND id=?""",
            disclosure.name, Timestamp.from(now), campaign, card)
        return retained(campaign, card)!!.card
    }
    override fun operation(campaign: UUID, operation: UUID) = jdbc.query(
        "SELECT parameters,card FROM sharing.distribution WHERE campaign=? AND operation=?",
        { r, _ -> mapper.readValue(r.getString("parameters"), DistributeCard::class.java) to (r.getObject("card") as UUID?) }, campaign, operation).singleOrNull()
    override fun insert(campaign: UUID, request: DistributeCard, source: FrozenSharedCard, now: Instant): SharedCardData {
        val id=UUID.randomUUID()
        jdbc.update("INSERT INTO sharing.card_content(campaign,id,visible,provenance) VALUES (?,?,?::jsonb,?::jsonb)",
            campaign,id,mapper.writeValueAsString(source.visible),mapper.writeValueAsString(source.provenance))
        storeImages(campaign, id, source.artwork, source.detailsImage)
        val position=jdbc.queryForObject("SELECT COALESCE(max(position),0)+1 FROM sharing.shared_card WHERE campaign=? AND recipient IS NOT DISTINCT FROM ?::uuid AND state='ACTIVE'",Long::class.java,campaign,request.recipient)!!
        jdbc.update("INSERT INTO sharing.shared_card(campaign,id,content,recipient,mode,position,back_revealed,stats_revealed) VALUES (?,?,?,?,?,?,?,?)",
            campaign,id,id,request.recipient,request.mode.name,position,request.revealBack,request.revealStats)
        jdbc.update("INSERT INTO sharing.distribution(campaign,operation,parameters,card) VALUES (?,?,?::jsonb,?)",campaign,request.operation,mapper.writeValueAsString(request),id)
        jdbc.update("INSERT INTO sharing.card_event(campaign,card,kind,recipient,occurred_at) VALUES (?,?,'DISTRIBUTED',?,?)",campaign,id,request.recipient,Timestamp.from(now))
        return SharedCardData(id,source.visible,request.mode,source.artwork!=null,backRevealed=request.revealBack,detailsImage=source.detailsImage!=null,statsRevealed=request.revealStats,
            artworkKey=source.artwork.displayKey(),detailsImageKey=source.detailsImage.displayKey())
    }
    override fun copyUpdateReceipt(campaign: UUID, operation: UUID) = jdbc.query(
        "SELECT intent FROM sharing.copy_update WHERE campaign=? AND operation=?",
        { row, _ -> row.getString(1) }, campaign, operation).singleOrNull()

    override fun recordCopyUpdate(campaign: UUID, operation: UUID, intent: String) {
        jdbc.update("INSERT INTO sharing.copy_update(campaign,operation,intent) VALUES (?,?,?)", campaign, operation, intent)
    }

    override fun updateCopy(campaign: UUID, copy: ActiveCopy, source: CopyUpdateContent, revealStats: Boolean) {
        val snapshot = UUID.randomUUID()
        check(jdbc.update("""INSERT INTO sharing.card_content(campaign,id,visible,provenance,update_fingerprint)
            SELECT campaign,?,?::jsonb,provenance,? FROM sharing.card_content WHERE campaign=? AND id=?""",
            snapshot, mapper.writeValueAsString(source.visible), source.fingerprint, campaign, copy.snapshot) == 1)
        storeImages(campaign, snapshot, source.front, source.details)
        check(jdbc.update("""UPDATE sharing.shared_card SET content=?,stats_revealed=?
            WHERE campaign=? AND id=? AND content=? AND state='ACTIVE'""",
            snapshot, revealStats, campaign, copy.id, copy.snapshot) == 1)
        val unused = """NOT EXISTS (SELECT 1 FROM sharing.shared_card WHERE campaign=? AND content=?)"""
        jdbc.update("DELETE FROM sharing.card_artwork WHERE campaign=? AND content=? AND $unused",
            campaign, copy.snapshot, campaign, copy.snapshot)
        jdbc.update("DELETE FROM sharing.card_content WHERE campaign=? AND id=? AND $unused",
            campaign, copy.snapshot, campaign, copy.snapshot)
    }

    private fun storeImages(campaign: UUID, snapshot: UUID, front: ProcessedImage?, details: ProcessedImage?) {
        listOf("FRONT" to front, "DETAILS" to details).forEach { (role, artwork) ->
            artwork?.derivatives?.forEach { image ->
                jdbc.update("INSERT INTO sharing.card_artwork(campaign,content,variant,mime,width,height,bytes,role) VALUES (?,?,?,?,?,?,?,?)",
                    campaign, snapshot, image.variant.name, image.mime, image.width, image.height, image.content.copy(), role)
            }
        }
        if (front != null || details != null) {
            jdbc.update("UPDATE sharing.card_content SET artwork_key=?,details_image_key=? WHERE campaign=? AND id=?",
                front.displayKey(), details.displayKey(), campaign, snapshot)
        }
    }

    private fun ProcessedImage?.displayKey() = this?.derivatives?.singleOrNull { it.variant == ImageVariant.DISPLAY }?.content?.sha256

    override fun cards(campaign: UUID, recipient: UUID?) = jdbc.query("$select WHERE s.campaign=? AND s.recipient IS NOT DISTINCT FROM ?::uuid AND s.state='ACTIVE' ORDER BY s.position,s.id",{r,_->r.data()},campaign,recipient)
    override fun card(campaign: UUID, card: UUID) = jdbc.query("$select WHERE s.campaign=? AND s.id=? AND s.state='ACTIVE'",{r,_->r.getObject("recipient",UUID::class.java) to r.data()},campaign,card).singleOrNull()
    override fun artwork(campaign: UUID, card: UUID, details: Boolean) = jdbc.query("""SELECT a.* FROM sharing.card_artwork a JOIN sharing.shared_card s ON s.campaign=a.campaign AND s.content=a.content
        WHERE s.campaign=? AND s.id=? AND s.state='ACTIVE' AND a.variant='DISPLAY' AND a.role=?""",{r,_->
        ImageDerivative(ImageLimits.POLICY,ImageVariant.DISPLAY,r.getString("mime"),r.getInt("width"),r.getInt("height"),ImageBytes(r.getBytes("bytes")))
    },campaign,card,if(details) "DETAILS" else "FRONT").singleOrNull()
}
