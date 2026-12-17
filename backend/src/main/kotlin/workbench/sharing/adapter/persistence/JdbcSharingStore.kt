package workbench.sharing.adapter.persistence

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import workbench.sharing.application.SharingStore
import workbench.sharing.domain.*
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class JdbcSharingStore(private val jdbc: JdbcTemplate) : SharingStore {
    private fun ResultSet.player() = CampaignPlayer(getObject("id", UUID::class.java), getObject("campaign", UUID::class.java), getString("display_name"), getBoolean("active"))
    private fun ResultSet.device() = PairedDevice(getObject("id", UUID::class.java), getObject("campaign", UUID::class.java), getObject("player", UUID::class.java), getString("credential_hash"),
        getTimestamp("created_at").toInstant(), getTimestamp("last_seen_at").toInstant(), getTimestamp("revoked_at")?.toInstant())
    override fun deviceCounts(campaign: UUID) = jdbc.query("SELECT player,count(*) AS total FROM sharing.device WHERE campaign=? AND revoked_at IS NULL GROUP BY player", { r, _ -> r.getObject("player",UUID::class.java) to r.getInt("total") }, campaign).toMap()
    private fun ResultSet.invitation() = PairingInvitation(getObject("campaign",UUID::class.java),getObject("player",UUID::class.java),getString("token_hash"),getTimestamp("created_at").toInstant(),getTimestamp("expires_at").toInstant(),getTimestamp("consumed_at")?.toInstant(),getObject("id",UUID::class.java),getTimestamp("invalidated_at")?.toInstant())
    override fun invitationById(campaign: UUID, player: UUID, id: UUID) = jdbc.query("SELECT * FROM sharing.invitation WHERE campaign=? AND player=? AND id=?",{ r, _ -> r.invitation() },campaign,player,id).singleOrNull()
    override fun invalidate(campaign: UUID, id: UUID, now: Instant) = jdbc.update("UPDATE sharing.invitation SET invalidated_at=? WHERE campaign=? AND id=? AND invalidated_at IS NULL",Timestamp.from(now),campaign,id)==1
    override fun players(campaign: UUID) = jdbc.query("SELECT * FROM sharing.player WHERE campaign=? ORDER BY lower(display_name),id", { r, _ -> r.player() }, campaign)
    override fun player(campaign: UUID, id: UUID) = jdbc.query("SELECT * FROM sharing.player WHERE campaign=? AND id=?", { r, _ -> r.player() }, campaign, id).singleOrNull()
    override fun deletePlayer(campaign: UUID, player: UUID) {
        // Current recipient includes discarded and withdrawn cards, regardless of original delivery.
        val owned = "SELECT id FROM sharing.shared_card WHERE campaign=? AND recipient=?"
        jdbc.update("UPDATE sharing.distribution SET card=NULL WHERE campaign=? AND card IN ($owned)", campaign, campaign, player)
        jdbc.update("DELETE FROM sharing.card_event WHERE campaign=? AND card IN ($owned)", campaign, campaign, player)
        val content = jdbc.queryForList(
            "DELETE FROM sharing.shared_card WHERE campaign=? AND recipient=? RETURNING content",
            UUID::class.java, campaign, player)
        if (content.isNotEmpty()) {
            val unused = """SELECT id FROM sharing.card_content c WHERE campaign=? AND id=ANY(?)
                AND NOT EXISTS (SELECT 1 FROM sharing.shared_card s WHERE s.campaign=c.campaign AND s.content=c.id)"""
            jdbc.update("DELETE FROM sharing.card_artwork WHERE campaign=? AND content IN ($unused)", campaign, campaign, content.toTypedArray())
            jdbc.update("DELETE FROM sharing.card_content WHERE campaign=? AND id IN ($unused)", campaign, campaign, content.toTypedArray())
        }
        jdbc.update("DELETE FROM sharing.pile WHERE campaign=? AND recipient=?", campaign, player)
        jdbc.update("DELETE FROM sharing.invitation WHERE campaign=? AND player=?", campaign, player)
        jdbc.update("DELETE FROM sharing.device WHERE campaign=? AND player=?", campaign, player)
        check(jdbc.update("DELETE FROM sharing.player WHERE campaign=? AND id=?", campaign, player) == 1)
    }

    override fun put(player: CampaignPlayer) {
        check(jdbc.update("""INSERT INTO sharing.player(id,campaign,display_name,active) VALUES (?,?,?,?)
            ON CONFLICT(id) DO UPDATE SET display_name=EXCLUDED.display_name,active=EXCLUDED.active
            WHERE sharing.player.campaign=EXCLUDED.campaign""", player.id, player.campaign, player.displayName, player.active) == 1)
    }
    override fun put(invitation: PairingInvitation) {
        jdbc.update("INSERT INTO sharing.invitation(campaign,player,token_hash,created_at,expires_at,consumed_at,id,invalidated_at) VALUES (?,?,?,?,?,?,?,?)",
            invitation.campaign, invitation.player, invitation.tokenHash, Timestamp.from(invitation.createdAt), Timestamp.from(invitation.expiresAt), invitation.consumedAt?.let(Timestamp::from), invitation.id, invitation.invalidatedAt?.let(Timestamp::from))
    }
    override fun invitation(campaign: UUID, hash: String) = jdbc.query("SELECT * FROM sharing.invitation WHERE campaign=? AND token_hash=?", { r, _ -> r.invitation() },campaign,hash).singleOrNull()
    override fun consume(campaign: UUID, hash: String, now: Instant) = jdbc.update(
        "UPDATE sharing.invitation SET consumed_at=? WHERE campaign=? AND token_hash=? AND consumed_at IS NULL AND invalidated_at IS NULL AND expires_at>?",
        Timestamp.from(now), campaign, hash, Timestamp.from(now)) == 1
    override fun devices(campaign: UUID, player: UUID) = jdbc.query("SELECT * FROM sharing.device WHERE campaign=? AND player=? AND revoked_at IS NULL ORDER BY created_at,id", { r, _ -> r.device() }, campaign, player)
    override fun credential(campaign: UUID, hash: String) = jdbc.query(
        "SELECT * FROM sharing.device WHERE campaign=? AND credential_hash=? AND revoked_at IS NULL",
        { row, _ -> row.device() }, campaign, hash).singleOrNull()

    override fun insert(device: PairedDevice) {
        check(jdbc.update("""INSERT INTO sharing.device(id,campaign,player,credential_hash,created_at,last_seen_at)
            VALUES (?,?,?,?,?,?)""", device.id, device.campaign, device.player, device.credentialHash,
            Timestamp.from(device.createdAt), Timestamp.from(device.lastSeenAt)) == 1)
    }

    override fun touch(device: PairedDevice, now: Instant) = jdbc.update(
        """UPDATE sharing.device SET last_seen_at=GREATEST(last_seen_at,?)
            WHERE campaign=? AND player=? AND id=? AND credential_hash=? AND revoked_at IS NULL""",
        Timestamp.from(now), device.campaign, device.player, device.id, device.credentialHash) == 1

    override fun deleteDevice(campaign: UUID, player: UUID, device: UUID) = jdbc.update(
        "DELETE FROM sharing.device WHERE campaign=? AND player=? AND id=? AND revoked_at IS NULL",
        campaign, player, device) == 1
}
