package workbench.writing.adapter.persistence

import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import workbench.writing.domain.Draft
import workbench.writing.domain.DraftOrigin
import workbench.writing.domain.RecoveryOrigin
import workbench.writing.application.DraftShareFields
import workbench.writing.application.DraftStore
import workbench.writing.api.DraftStats
import java.util.UUID

@Entity
@Table(name = "draft", schema = "writing")
class DraftEntity(
    @Id var id: UUID = UUID.randomUUID(), var campaign: UUID = UUID.randomUUID(), var card: UUID = UUID.randomUUID(), var revision: Long = 0,
    var title: String = "", var type: String = "", var status: String = "draft", var tags: String = "[]", var summary: String = "", var body: String = "", var path: String = "", var origin: String? = null, var recovery: String? = null, var image: String? = null, @Column(name = "image_hash") var imageHash: String? = null, @Column(name = "back_text") var backText: String = "", var encoding: Int = 1, var quote: String = "", @Column(name = "details_image") var detailsImage: String? = null, @Column(name = "details_image_hash") var detailsImageHash: String? = null, var stats: String? = null
)
interface DraftTitle { val card: UUID; val title: String }
interface DraftRole { val card: UUID; val title: String; val type: String }
interface DraftShareProjection {
    val id: UUID
    val card: UUID
    val title: String
    val type: String
    val summary: String
    val tags: String
    val backText: String
    val quote: String
    val stats: String?
    val imageHash: String?
    val detailsImageHash: String?
}
interface DraftRepository : JpaRepository<DraftEntity, UUID> {
    @org.springframework.data.jpa.repository.Query(
        "select md5(coalesce(string_agg(concat(id, ':', revision), ',' order by id), '')) from writing.draft where campaign = :campaign",
        nativeQuery = true)
    fun contentStamp(campaign: UUID): String
    fun findTitlesByCampaign(campaign: UUID): List<DraftTitle>
    fun findRolesByCampaign(campaign: UUID): List<DraftRole>
    fun findByCampaignAndCardIn(campaign: UUID, cards: Set<UUID>): List<DraftShareProjection>
    fun findAllByCampaign(campaign: UUID): List<DraftEntity>
    fun findByCampaignAndId(campaign: UUID, id: UUID): DraftEntity?
}
@Repository
class JpaDraftStore(private val repository: DraftRepository, private val mapper: ObjectMapper) : DraftStore {
    private fun model(d: DraftEntity) = Draft(d.id, d.campaign, d.card, d.revision, d.title, d.type, d.status, mapper.readValue(d.tags, Array<String>::class.java).toList(), d.summary, d.body, d.path, d.origin?.let { mapper.readValue(it, DraftOrigin::class.java) }, d.recovery?.let { mapper.readValue(it, RecoveryOrigin::class.java) }, d.image?.let { mapper.readValue(it, workbench.platform.api.ImageMetadata::class.java) }, d.backText, d.encoding, d.quote, d.detailsImage?.let { mapper.readValue(it, workbench.platform.api.ImageMetadata::class.java) }, d.stats?.let { mapper.readValue(it, workbench.writing.api.DraftStats::class.java) })
    override fun titles(campaign: UUID) = repository.findTitlesByCampaign(campaign).associate { it.card to it.title }
    override fun roles(campaign: UUID) = repository.findRolesByCampaign(campaign).associate { it.card to workbench.writing.api.SessionRole(it.title, it.type) }
    override fun contentStamp(campaign: UUID) = repository.contentStamp(campaign)
    override fun shareFields(campaign: UUID, cards: Set<UUID>) =
        repository.findByCampaignAndCardIn(campaign, cards).map {
            DraftShareFields(it.card, it.id, it.title, it.type, it.summary, mapper.readValue(it.tags, Array<String>::class.java).toList(),
                it.backText, it.quote, it.stats?.let { json -> mapper.readValue(json, DraftStats::class.java) }, it.imageHash, it.detailsImageHash)
        }
    override fun list(campaign: UUID) = repository.findAllByCampaign(campaign).map(::model).sortedWith(compareBy({ it.title.lowercase() }, { it.id }))
    override fun get(campaign: UUID, id: UUID) = repository.findByCampaignAndId(campaign, id)?.let(::model)
    override fun delete(campaign: UUID, id: UUID) { repository.findByCampaignAndId(campaign, id)?.let { repository.delete(it); repository.flush() } }
    override fun put(draft: Draft) { with(draft) { repository.saveAndFlush(DraftEntity(id, campaign, card, revision, title, type, status, mapper.writeValueAsString(tags), summary, body, path, origin?.let(mapper::writeValueAsString), recovery?.let(mapper::writeValueAsString), image?.let(mapper::writeValueAsString), image?.hash, backText, encoding, quote, detailsImage?.let(mapper::writeValueAsString), detailsImage?.hash, stats?.let(mapper::writeValueAsString))) } }
}
