package workbench

import arrow.core.Either
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.web.server.context.WebServerApplicationContext
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.testcontainers.postgresql.PostgreSQLContainer
import tools.jackson.databind.ObjectMapper
import workbench.campaigns.api.*
import workbench.campaigns.application.CampaignService
import workbench.gateway.application.GatewayService
import workbench.platform.api.*
import workbench.preparation.api.*
import workbench.sharing.api.*
import workbench.sharing.domain.BackDisclosure
import workbench.sharing.application.*
import workbench.sources.api.CardLayoutInput
import java.net.URI
import java.net.http.*
import java.nio.file.Files
import java.time.Instant
import java.util.UUID
import java.util.concurrent.*

class DistributionSources : PreparedCards {
    @Volatile var source: PreparedCard? = null
    override fun shareSources(campaign: UUID, session: UUID) = Either.Right(emptyList<workbench.preparation.api.PreparedShareSource>())
    override fun shareImage(campaign: UUID, session: UUID, item: UUID, hash: String, details: Boolean) =
        Either.Left(Failure.NotFound("test.source", "Source image unavailable"))
    override fun card(campaign: UUID, session: UUID, item: UUID): Either<Failure,PreparedCard> =
        source?.let { Either.Right(it) } ?: Either.Left(Failure.NotFound("test.source","Source removed"))
}
@TestConfiguration(proxyBeanMethods=false)
class DistributionConfiguration {
    @Bean @Primary fun distributionSources()=DistributionSources()
}
class SharingDistributionIntegrationTest : StringSpec({
    val db=PostgreSQLContainer("postgres:${System.getProperty("workbench.postgres.version")}")
    val root=Files.createTempDirectory("sharing-distribution")
    var context: ConfigurableApplicationContext?=null
    lateinit var campaign: UUID
    lateinit var other: UUID
    val session=UUID.randomUUID(); val item=UUID.randomUUID()
    fun start()=SpringApplicationBuilder(CampaignWorkbenchApplication::class.java,DistributionConfiguration::class.java).run(
        "--server.port=0","--workbench.gateway.port=0","--spring.datasource.url=${db.jdbcUrl}",
        "--spring.datasource.username=${db.username}","--spring.datasource.password=${db.password}")
    fun distribution()=context!!.getBean(DistributionService::class.java)
    fun sharing()=context!!.getBean(SharingService::class.java)
    fun collections()=context!!.getBean(PlayerCards::class.java)
    fun sources()=context!!.getBean(DistributionSources::class.java)
    fun jdbc()=context!!.getBean(JdbcTemplate::class.java)
    fun request(recipient: UUID?=null)=DistributeCard(UUID.randomUUID(),session,item,
        distribution().preview(campaign,PreviewSharedCard(session,item)).getOrNull()!!.fingerprint,SharingMode.INVENTORY,recipient,revealBack=true)
    fun paired(): Pair<CampaignPlayerData,PairingResult> {
        val p=sharing().add(campaign,AddCampaignPlayer("Reader")).getOrNull()!!
        val invite=sharing().invite(campaign,p.id).getOrNull()!!
        return p to sharing().redeem(campaign,invite.token).getOrNull()!!
    }
    beforeSpec {
        db.start(); context=start()
        val campaigns=context!!.getBean(CampaignService::class.java)
        campaign=campaigns.register(RegisterCampaign("Distribution",Files.createDirectory(root.resolve("a")).toString())).getOrNull()!!.id
        other=campaigns.register(RegisterCampaign("Other",Files.createDirectory(root.resolve("b")).toString())).getOrNull()!!.id
    }
    beforeTest {
        val image=context!!.getBean(ImageProcessor::class.java).process(ImageFixtures.png(60,40).inputStream()).getOrNull()!!
        sources().source=PreparedCard(PreparedCardContent("Visible title","item","Visible summary",listOf("key"),"Visible back", "Visible quote"),image,
            PreparedCardProvenance(campaign,session,item,null,"DM_PRIVATE_PATH",null,"DM_DOCUMENT_HASH","DM_CONTENT_HASH","source",null,null,null,null))
    }
    afterSpec { context?.close(); db.stop(); root.toFile().deleteRecursively() }

    "PD1 deletes only current holdings and permanently consumes claimed Group deliveries" {
        val (player, device) = paired()
        val (otherPlayer, _) = paired()
        val invite = sharing().invite(campaign, player.id).getOrNull()!!
        val life = context!!.getBean(CardLifecycleService::class.java)
        val org = context!!.getBean(OrganizationService::class.java)
        fun send(req: DistributeCard) = distribution().distribute(campaign, req).getOrNull()!!.id
        val group = request()
        val claimed = send(group)
        val preserved = send(request())
        val transferred = send(request(player.id))
        life.transfer(campaign, transferred, TransferSharedCard(otherPlayer.id)).isRight() shouldBe true
        life.claim(campaign, device.credential, claimed).isRight() shouldBe true
        val pile = org.organize(campaign, device.credential, OrganizeCollection("CREATE", name="Pack")).getOrNull()!!.piles.last()
        org.organize(campaign, device.credential, OrganizeCollection("MOVE", card=claimed, pile=pile.id)).isRight() shouldBe true
        val handout = send(request(player.id).copy(mode=SharingMode.HANDOUT))
        val discarded = send(request(player.id))
        life.removeByDm(campaign, discarded).isRight() shouldBe true
        sharing().delete(other, player.id).isLeft() shouldBe true
        val tx = context!!.getBean(Transactions::class.java)
        shouldThrow<IllegalStateException> {
            tx.run<Unit> {
                sharing().delete(campaign, player.id).isRight() shouldBe true
                error("Force rollback after cleanup")
            }
        }
        sharing().identify(campaign, device.credential).isRight() shouldBe true
        send(group) shouldBe claimed
        sharing().delete(campaign, player.id).isRight() shouldBe true
        sharing().identify(campaign, device.credential).isLeft() shouldBe true
        sharing().redeem(campaign, invite.token).isLeft() shouldBe true
        life.removeByDm(campaign, discarded).isLeft() shouldBe true
        distribution().distribute(campaign, group).isLeft() shouldBe true
        val store = context!!.getBean(SharedCardStore::class.java)
        listOf(claimed, handout, discarded).forEach { id ->
            store.retained(campaign, id) shouldBe null
            jdbc().queryForObject("SELECT count(*) FROM sharing.card_content WHERE campaign=? AND id=?", Int::class.java, campaign, id) shouldBe 0
        }
        store.retained(campaign, transferred)!!.recipient shouldBe otherPlayer.id
        store.retained(campaign, preserved)!!.recipient shouldBe null
    }

    "PD1 inactive player deletion and a racing activation cannot resurrect a player" {
        val player = sharing().add(campaign, AddCampaignPlayer("Empty")).getOrNull()!!
        sharing().activate(campaign, player.id, false).isRight() shouldBe true
        val pool = Executors.newSingleThreadExecutor()
        try {
            val started = CountDownLatch(1)
            lateinit var activation: Future<Boolean>
            context!!.getBean(Transactions::class.java).run {
                sharing().delete(campaign, player.id).also {
                    activation = pool.submit<Boolean> {
                        started.countDown()
                        sharing().activate(campaign, player.id, true).isRight()
                    }
                    started.await(5, TimeUnit.SECONDS) shouldBe true
                }
            }.isRight() shouldBe true
            activation.get(10, TimeUnit.SECONDS) shouldBe false
            sharing().delete(campaign, player.id).isLeft() shouldBe true
        } finally { pool.shutdownNow() }
    }

    "PCP-R1.2: real Preparation contract excludes authored originals documents notes and links even from retained private provenance" {
        val sessionId=UUID.randomUUID(); val itemId=UUID.randomUUID(); val fallbackId=UUID.randomUUID()
        val origin=workbench.preparation.domain.AuthoredOrigin(UUID.randomUUID(),UUID.randomUUID(),1,UUID.randomUUID(),Instant.now().toString(),
            "PRIVATE_ORIGINAL_DOCUMENT", "hash",campaign,null,"original.md",emptyList())
        val metadata=workbench.preparation.domain.CapturedCard(1,origin.card,"Visible","npc","session","draft",listOf("tag"),"Visible summary","Visible back", "Frozen quote")
        val captured=workbench.preparation.domain.CapturedSource(1,0,workbench.preparation.domain.CapturedClassification(metadata,emptyList()),emptyList())
        val item=workbench.preparation.domain.PreparedItem(itemId,"Fallback title","PRIVATE_CURRENT_DOCUMENT",
            workbench.preparation.domain.Provenance(campaign,null,"card.md",null,"hash","hash","authored",origin),emptyMap(),"PRIVATE_NOTES",captured)
        val transaction=context!!.getBean(Transactions::class.java)
        transaction.run {
            context!!.getBean(Campaigns::class.java).configuration(campaign).map {
                context!!.getBean(workbench.preparation.application.SessionStore::class.java).put(
                    workbench.preparation.domain.Session(sessionId,campaign,0,"Test","","PRIVATE_SESSION_NOTES",listOf(item,item.copy(id=fallbackId,capturedSource=null))))
            }
        }.isRight() shouldBe true
        val prepared=context!!.getBean(workbench.preparation.application.PreparedCardService::class.java)
        val source=prepared.card(campaign,sessionId,itemId).getOrNull()!!
        source.visible.summary shouldBe "Visible summary"
        source.visible.quote shouldBe "Frozen quote"
        source.provenance.draft shouldBe origin.draft
        prepared.card(campaign,sessionId,fallbackId).getOrNull()!!.visible shouldBe PreparedCardContent("Fallback title","card","",emptyList(),"")
        prepared.card(campaign,sessionId,UUID.randomUUID()).isLeft() shouldBe true
        val app=DistributionService(context!!.getBean(Campaigns::class.java),prepared,context!!.getBean(SharingStore::class.java),context!!.getBean(SharedCardStore::class.java),transaction,context!!.getBean(SharingClock::class.java),context!!.getBean(PileStore::class.java))
        val preview=app.preview(campaign,PreviewSharedCard(sessionId,itemId)).getOrNull()!!
        val card=app.distribute(campaign,DistributeCard(UUID.randomUUID(),sessionId,itemId,preview.fingerprint,SharingMode.HANDOUT,null)).getOrNull()!!
        val retained=jdbc().queryForObject("SELECT provenance::text FROM sharing.card_content WHERE campaign=? AND id=?",String::class.java,campaign,card.id)!!
        listOf("PRIVATE_ORIGINAL_DOCUMENT","PRIVATE_CURRENT_DOCUMENT","PRIVATE_NOTES","PRIVATE_SESSION_NOTES","original","links").forEach { retained.contains(it) shouldBe false }
    }
    "SCP-R1.1: exact preview rejects changed quote content and artwork without partial distribution" {
        val req=request(); val count=jdbc().queryForObject("SELECT count(*) FROM sharing.shared_card",Long::class.java)
        sources().source=sources().source!!.copy(visible=sources().source!!.visible.copy(quote="Changed"))
        (distribution().distribute(campaign,req).swap().getOrNull() is Failure.Conflict) shouldBe true
        distribution().previewArtwork(campaign,req).isLeft() shouldBe true
        jdbc().queryForObject("SELECT count(*) FROM sharing.shared_card",Long::class.java) shouldBe count
        val fresh=request(); sources().source=sources().source!!.copy(artwork=null)
        distribution().distribute(campaign,fresh).isLeft() shouldBe true
    }
    "private provenance changes do not invalidate visible preview and never reach player payload" {
        val (p,device)=paired(); val req=request(p.id)
        sources().source=sources().source!!.copy(provenance=sources().source!!.provenance.copy(path="OTHER_PRIVATE_PATH"))
        val card=distribution().distribute(campaign,req).getOrNull()!!
        val data=collections().collections(campaign,device.credential).getOrNull()!!
        data.mine.cards.map { it.id }.contains(card.id) shouldBe true
        data.mine.cards.single { it.id == card.id }.visible.quote shouldBe "Visible quote"
        val json=context!!.getBean(ObjectMapper::class.java).writeValueAsString(data)
        listOf("provenance","markdown","notes","DM_","OTHER_PRIVATE_PATH","documentHash").forEach { json.contains(it) shouldBe false }
    }
    "SCP-R1.2: concurrent retries create one immutable instance with one event and recover quote after source removal" {
        val req=request(); val pool=Executors.newFixedThreadPool(2); val go=CountDownLatch(1)
        try {
            val attempts=(1..2).map { pool.submit<SharedCardData> { go.await(); distribution().distribute(campaign,req).getOrNull()!! } }
            go.countDown(); val ids=attempts.map { it.get(10,TimeUnit.SECONDS).id }
            ids.distinct().size shouldBe 1
            jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=?",Long::class.java,ids.first()) shouldBe 1L
            sources().source=null
            distribution().distribute(campaign,req).getOrNull()!!.id shouldBe ids.first()
            distribution().distribute(campaign,req).getOrNull()!!.visible.quote shouldBe "Visible quote"
            distribution().artwork(campaign,ids.first()).isRight() shouldBe true
            distribution().distribute(campaign,req.copy(mode=SharingMode.HANDOUT)).isLeft() shouldBe true
        } finally { pool.shutdownNow() }
    }
    "SCP-R1.3: empty quote uses predecessor fingerprint and legacy stored payload stays retryable" {
        sources().source = sources().source!!.copy(visible = PreparedCardContent("Legacy", "npc", "Summary", listOf("old"), "Back"), artwork = null)
        // Fixed predecessor protocol vector; do not calculate expectations using current production code.
        val previous = "e819c4b9d084d0abd66fac55a7670d9a349fe0dbb12a856c86c8dc411dfdfb88"
        val req = request()
        req.fingerprint shouldBe previous
        val card = distribution().distribute(campaign, req).getOrNull()!!
        jdbc().update("UPDATE sharing.card_content SET visible = visible - 'quote' WHERE campaign = ? AND id = (SELECT content FROM sharing.shared_card WHERE campaign = ? AND id = ?)", campaign, campaign, card.id)
        sources().source = null
        val recovered = distribution().distribute(campaign, req).getOrNull()!!
        recovered.id shouldBe card.id
        recovered.visible.quote shouldBe ""
    }
    "CD3 front-only defaults withhold information across every player projection and preserve it through lifecycle changes and restart" {
        val (player, device) = paired()
        sources().source = sources().source!!.let { it.copy(visible = it.visible.copy(
            summary = "PUBLIC_SUMMARY", tags = listOf("CD3_SECRET_TAG"), backText = "CD3_SECRET_BACK", stats = workbench.preparation.api.PreparedStats(ac = "CD5_SECRET_AC", sections = listOf(workbench.preparation.api.PreparedStatSection("CD5_SECRET_SECTION", listOf(workbench.preparation.api.PreparedStatEntry(text = "CD5_SECRET_ENTRY"))))))) }
        val reviewed = distribution().preview(campaign, PreviewSharedCard(session, item)).getOrNull()!!
        val req = DistributeCard(UUID.randomUUID(), session, item, reviewed.fingerprint, SharingMode.INVENTORY, null)
        val card = distribution().distribute(campaign, req).getOrNull()!!
        card.backRevealed shouldBe false
        val mapper = context!!.getBean(ObjectMapper::class.java)
        fun safe(value: Any) {
            val wire = mapper.writeValueAsString(value)
            listOf("CD3_SECRET_BACK", "CD3_SECRET_TAG", "CD5_SECRET_AC", "CD5_SECRET_SECTION", "CD5_SECRET_ENTRY").forEach { wire.contains(it) shouldBe false }
        }
        val organization = context!!.getBean(OrganizationService::class.java)
        safe(collections().collections(campaign, device.credential).getOrNull()!!)
        val layout = collections().layout(campaign, device.credential, card.id).getOrNull()!!
        safe(layout)
        layout.front.lines.filter { it.field == "summary" }.joinToString("") { it.text } shouldBe "PUBLIC_SUMMARY"
        layout.back.lines.any { it.text == "Back not revealed" } shouldBe true
        val pile = organization.organizeGroup(campaign, OrganizeCollection("CREATE", name = "Hidden")).getOrNull()!!.piles.last()
        safe(organization.organizeGroup(campaign, device.credential, OrganizeCollection("MOVE", card = card.id, pile = pile.id)).getOrNull()!!)
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        safe(lifecycle.claim(campaign, device.credential, card.id).getOrNull()!!)
        val returned = lifecycle.returnToGroup(campaign, device.credential, card.id).getOrNull()!!
        safe(returned)
        returned.visible.summary shouldBe "PUBLIC_SUMMARY"
        safe(lifecycle.claim(campaign, device.credential, card.id).getOrNull()!!)

        safe(organization.organize(campaign, device.credential, OrganizeCollection("CREATE", name = "Personal hidden")).getOrNull()!!)
        lifecycle.transfer(campaign, card.id, TransferSharedCard(null)).getOrNull()!!.backRevealed shouldBe false
        context!!.close(); context = start(); sources().source = null
        val read = collections().collections(campaign, device.credential).getOrNull()!!.group.cards.single { it.id == card.id }
        safe(read)
        read.visible.summary shouldBe "PUBLIC_SUMMARY"
        read.backRevealed shouldBe false
        distribution().distribute(campaign, req).getOrNull()!!.visible.backText shouldBe "CD3_SECRET_BACK"
        distribution().collection(campaign, null).getOrNull()!!.cards.single { it.id == card.id }.visible.tags shouldBe listOf("CD3_SECRET_TAG")
    }
    "SCP-R4.2 EN-08 EN-11 hidden stats and absent stats yield identical player content and layout" {
        val (_, device) = paired()
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        val plain = distribution().distribute(campaign, request()).getOrNull()!!
        lifecycle.revealStats(campaign, plain.id).isLeft() shouldBe true
        distribution().distribute(campaign, request().copy(revealStats = true)).isLeft() shouldBe true
        val source = sources().source!!
        sources().source = source.copy(visible = source.visible.copy(stats = PreparedStats(ac = "SECRET_AC")))
        val req = request()
        val hidden = distribution().distribute(campaign, req).getOrNull()!!
        hidden.statsRevealed shouldBe false
        hidden.visible.stats!!.ac shouldBe "SECRET_AC"
        val mapper = context!!.getBean(ObjectMapper::class.java)
        val group = collections().collections(campaign, device.credential).getOrNull()!!.group
        val safe = group.cards.single { it.id == hidden.id }
        val wire = mapper.writeValueAsString(safe)
        wire shouldBe mapper.writeValueAsString(group.cards.single { it.id == plain.id }.copy(id = hidden.id))
        wire.contains("statsRevealed") shouldBe false
        wire.contains("SECRET_AC") shouldBe false
        safe.visible.backText shouldBe "Visible back"
        fun layout(id: UUID) = collections().layout(campaign, device.credential, id).getOrNull()!!
        layout(hidden.id) shouldBe layout(plain.id)
        distribution().distribute(campaign, req.copy(revealStats = true)).leftOrNull()!!.code shouldBe "sharing.operation"
        val invalid = request().copy(revealBack = false, revealStats = true, newPile = "Invalid disclosure")
        distribution().distribute(campaign, invalid).leftOrNull()!!.code shouldBe "sharing.disclosure"
        distribution().collection(campaign, null).getOrNull()!!.piles.none { it.name == "Invalid disclosure" } shouldBe true
        val full = distribution().distribute(campaign, request().copy(revealStats = true)).getOrNull()!!
        full.statsRevealed shouldBe true
        val cards = collections().collections(campaign, device.credential).getOrNull()!!.group.cards
        cards.single { it.id == full.id }.visible.stats!!.ac shouldBe "SECRET_AC"
        cards.single { it.id == hidden.id }.visible.stats shouldBe null
    }

    "SCP-R4.3 EN-09 EN-10 stats reveal is progressive and permanent across placement, removal and retries" {
        val (player, device) = paired()
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        val org = context!!.getBean(OrganizationService::class.java)
        val source = sources().source!!
        sources().source = source.copy(visible = source.visible.copy(stats = PreparedStats(ac = "17")))
        val req = request().copy(revealBack = false)
        val card = distribution().distribute(campaign, req).getOrNull()!!
        sources().source = null
        lifecycle.revealStats(campaign, card.id).isLeft() shouldBe true
        lifecycle.revealBack(campaign, card.id).getOrNull()!!.statsRevealed shouldBe false
        val pile = org.organizeGroup(campaign, OrganizeCollection("CREATE", name = "Stats pile")).getOrNull()!!.piles.last()
        val moved = org.organizeGroup(campaign, device.credential, OrganizeCollection("MOVE", card = card.id, pile = pile.id)).getOrNull()!!
        moved.cards.single { it.id == card.id }.visible.stats shouldBe null
        lifecycle.claim(campaign, device.credential, card.id).getOrNull()!!.visible.stats shouldBe null
        val placed = lifecycle.transfer(campaign, card.id, TransferSharedCard(null, pile.id)).getOrNull()!!
        lifecycle.revealStats(other, card.id).isLeft() shouldBe true
        val pool = Executors.newFixedThreadPool(2)
        try {
            val attempts = (1..2).map { pool.submit<SharedCardData> { lifecycle.revealStats(campaign, card.id).getOrNull()!! } }
            attempts.forEach { it.get(10, TimeUnit.SECONDS) shouldBe placed.copy(statsRevealed = true) }
        } finally { pool.shutdownNow() }
        lifecycle.revealBack(campaign, card.id).getOrNull()!!.statsRevealed shouldBe true
        jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=? AND kind='STATS_REVEALED'", Long::class.java, card.id) shouldBe 1L
        lifecycle.transfer(campaign, card.id, TransferSharedCard(player.id)).getOrNull()!!.statsRevealed shouldBe true
        lifecycle.remove(campaign, device.credential, card.id).getOrNull()!!.visible.stats!!.ac shouldBe "17"
        lifecycle.revealStats(campaign, card.id).isLeft() shouldBe true
        distribution().distribute(campaign, req).getOrNull()!!.statsRevealed shouldBe true
        collections().collections(campaign, device.credential).getOrNull()!!.mine.cards.none { it.id == card.id } shouldBe true
    }

    "CD3 concurrent Reveal back is permanent and idempotent without changing frozen content placement or retry intent" {
        val (_, device) = paired()
        val org = context!!.getBean(OrganizationService::class.java)
        val pile = org.organizeGroup(campaign, OrganizeCollection("CREATE", name = "Reveal pile")).getOrNull()!!.piles.last()
        val req = request().copy(revealBack = false, pile = pile.id)
        val card = distribution().distribute(campaign, req).getOrNull()!!
        fun placement() = jdbc().queryForList("SELECT content,recipient,state,position,pile FROM sharing.shared_card WHERE campaign=? AND id=?", campaign, card.id)
        val before = placement()
        sources().source = null
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val attempts = (1..2).map { pool.submit<SharedCardData> { lifecycle.revealBack(campaign, card.id).getOrNull()!! } }
            attempts.forEach { it.get(10, TimeUnit.SECONDS).backRevealed shouldBe true }
        } finally { pool.shutdownNow() }
        placement() shouldBe before
        jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=? AND kind='BACK_REVEALED'", Long::class.java, card.id) shouldBe 1L
        val revealed = collections().collections(campaign, device.credential).getOrNull()!!.group.cards.single { it.id == card.id }
        revealed.visible shouldBe card.visible
        distribution().distribute(campaign, req).getOrNull()!!.backRevealed shouldBe true
        distribution().distribute(campaign, req.copy(revealBack = true)).isLeft() shouldBe true
        lifecycle.revealBack(other, card.id).isLeft() shouldBe true
        lifecycle.removeByDm(campaign, card.id).isRight() shouldBe true
        context!!.close(); context = start(); sources().source = null
        distribution().distribute(campaign, req).getOrNull()!!.backRevealed shouldBe true
        collections().layout(campaign, device.credential, card.id).isLeft() shouldBe true
    }
    "CD3 an admitted hidden read completes before Reveal back and the next read receives revealed content" {
        val (_, device) = paired()
        val card = distribution().distribute(campaign, request().copy(revealBack = false)).getOrNull()!!
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val store = context!!.getBean(SharedCardStore::class.java)
        val delayed = object : SharedCardStore by store {
            override fun cards(campaign: UUID, recipient: UUID?): List<SharedCardData> {
                if (recipient == null) { entered.countDown(); check(release.await(5, TimeUnit.SECONDS)) }
                return store.cards(campaign, recipient)
            }
        }
        val reader = CollectionService(context!!.getBean(PlayerAccess::class.java), delayed, context!!.getBean(Transactions::class.java),
            context!!.getBean(workbench.sources.api.CardLayoutCalculator::class.java), context!!.getBean(PileStore::class.java))
        val pool = Executors.newFixedThreadPool(2)
        try {
            val read = pool.submit<PlayerCollections> { reader.collections(campaign, device.credential).getOrNull()!! }
            entered.await(3, TimeUnit.SECONDS) shouldBe true
            val reveal = pool.submit<SharedCardData> { context!!.getBean(CardLifecycleService::class.java).revealBack(campaign, card.id).getOrNull()!! }
            shouldThrow<TimeoutException> { reveal.get(100, TimeUnit.MILLISECONDS) }
            release.countDown()
            read.get(5, TimeUnit.SECONDS).group.cards.single { it.id == card.id }.visible.backText shouldBe ""
            reveal.get(5, TimeUnit.SECONDS).backRevealed shouldBe true
            collections().collections(campaign, device.credential).getOrNull()!!.group.cards.single { it.id == card.id }.visible.backText shouldBe "Visible back"
        } finally { release.countDown(); pool.shutdownNow() }
    }
    "SCP-R2.4 both reveals roll back permission and event on failure and are unavailable over player routes" {
        val (_, device) = paired()
        val source = sources().source!!
        sources().source = source.copy(visible = source.visible.copy(stats = PreparedStats(ac = "18")))
        val card = distribution().distribute(campaign, request().copy(revealBack = false)).getOrNull()!!
        val store = context!!.getBean(SharedCardStore::class.java)
        val failing = object : SharedCardStore by store {
            override fun reveal(campaign: UUID, card: UUID, disclosure: BackDisclosure, now: Instant): SharedCardData {
                store.reveal(campaign, card, disclosure, now); error("Reveal rollback")
            }
        }
        val service = CardLifecycleService(context!!.getBean(Campaigns::class.java), context!!.getBean(PlayerAccess::class.java),
            context!!.getBean(SharingStore::class.java), failing, context!!.getBean(Transactions::class.java),
            context!!.getBean(SharingClock::class.java), context!!.getBean(PileStore::class.java))
        shouldThrow<IllegalStateException> { service.revealBack(campaign, card.id) }
        store.retained(campaign, card.id)!!.card.backRevealed shouldBe false
        jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=? AND kind='BACK_REVEALED'", Long::class.java, card.id) shouldBe 0L
        context!!.getBean(CardLifecycleService::class.java).revealBack(campaign, card.id).isRight() shouldBe true
        shouldThrow<IllegalStateException> { service.revealStats(campaign, card.id) }
        val retained = store.retained(campaign, card.id)!!.card
        retained.backRevealed shouldBe true
        retained.statsRevealed shouldBe false
        jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=? AND kind='STATS_REVEALED'", Long::class.java, card.id) shouldBe 0L
        val gateway = context!!.getBean(GatewayService::class.java); gateway.select(campaign); gateway.enable()
        try {
            val port = gateway.status().port!!
            val client = HttpClient.newHttpClient()
            val paths = listOf("reveal-back", "reveal-stats").flatMap { action ->
                listOf("/player-api/cards/${card.id}/$action", "/api/campaigns/$campaign/sharing/cards/${card.id}/$action")
            }
            for (path in paths) {
                val response = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
                    .header("Authorization", "Bearer ${device.credential}").header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString())
                response.statusCode() shouldBe 404
            }
        } finally { gateway.disable() }
    }
    "fresh operations create distinct copies and failed insert rolls back content artwork placement event and retry record" {
        val req=request(); val first=distribution().distribute(campaign,req).getOrNull()!!
        val second=distribution().distribute(campaign,req.copy(operation=UUID.randomUUID())).getOrNull()!!
        (first.id!=second.id) shouldBe true
        val store=context!!.getBean(SharedCardStore::class.java)
        val failing=object: SharedCardStore by store {
            override fun insert(campaign:UUID,request:DistributeCard,source:FrozenSharedCard,now:Instant):SharedCardData {
                store.insert(campaign,request,source,now); error("After all inserts")
            }
        }
        val app=DistributionService(context!!.getBean(Campaigns::class.java),sources(),context!!.getBean(SharingStore::class.java),failing,
            context!!.getBean(Transactions::class.java),context!!.getBean(SharingClock::class.java),context!!.getBean(PileStore::class.java))
        val tables=listOf("card_content","card_artwork","shared_card","card_event","distribution")
        val before=tables.map { jdbc().queryForObject("SELECT count(*) FROM sharing.$it",Long::class.java) }
        val retry=req.copy(operation=UUID.randomUUID())
        shouldThrow<IllegalStateException> { app.distribute(campaign,retry) }
        tables.map { jdbc().queryForObject("SELECT count(*) FROM sharing.$it",Long::class.java) } shouldBe before
        distribution().distribute(campaign,retry).isRight() shouldBe true
    }
    "CD1 literal predecessor content remains readable and produces the same player layout without a prepared source" {
        val (_, device) = paired()
        val req = request()
        val card = distribution().distribute(campaign, req).getOrNull()!!
        // Literal stored wire data from before content/layout separation, not serialized by the new model.
        val legacy = """{"title":"Legacy <keeper>","type":"npc","summary":"Old summary","tags":["harbour","watchful"],"backText":"First line\nSecond line","quote":"Remember me."}"""
        jdbc().update("UPDATE sharing.card_content SET visible=?::jsonb WHERE campaign=? AND id=?", legacy, campaign, card.id)
        sources().source = null
        val expected = SharedCardContent("Legacy <keeper>", "npc", "Old summary", listOf("harbour", "watchful"), "First line\nSecond line", "Remember me.")
        val read = collections().collections(campaign, device.credential).getOrNull()!!.group.cards.single { it.id == card.id }
        read.visible shouldBe expected
        distribution().distribute(campaign, req).getOrNull()!!.visible shouldBe expected
        val mapper = context!!.getBean(ObjectMapper::class.java)
        mapper.readTree(mapper.writeValueAsString(read.visible)) shouldBe mapper.readTree(legacy)
        collections().layout(campaign, device.credential, card.id).getOrNull() shouldBe
            context!!.getBean(workbench.sources.api.CardLayoutCalculator::class.java).layout(
                CardLayoutInput("Legacy <keeper>", "npc", "Old summary", listOf("harbour", "watchful"), "First line\nSecond line", "Remember me."))
    }
    "every collection artwork and layout read reauthorizes and scopes recipient and campaign" {
        val (p,device)=paired(); val (_,stranger)=paired()
        val card=distribution().distribute(campaign,request(p.id)).getOrNull()!!
        collections().artwork(campaign,device.credential,card.id).isRight() shouldBe true
        collections().layout(campaign,device.credential,card.id).isRight() shouldBe true
        collections().artwork(campaign,stranger.credential,card.id).isLeft() shouldBe true
        collections().layout(campaign,stranger.credential,card.id).isLeft() shouldBe true
        collections().collections(campaign,stranger.credential).getOrNull()!!.mine.cards.none { it.id==card.id } shouldBe true
        collections().collections(other,device.credential).isLeft() shouldBe true
        sharing().activate(campaign,p.id,false)
        collections().collections(campaign,device.credential).isLeft() shouldBe true
        collections().artwork(campaign,device.credential,card.id).isLeft() shouldBe true
        sharing().activate(campaign,p.id,true); sharing().deleteDevice(campaign,device.identity.player,device.identity.device)
        collections().layout(campaign,device.credential,card.id).isLeft() shouldBe true
        collections().collections(campaign,device.credential).isLeft() shouldBe true
    }
    "historical oversized sides remain complete in safe collection fields and report explicit back continuation" {
        val (_,device)=paired()
        val text="Historical complete back. ".repeat(500)
        sources().source=sources().source!!.copy(visible=sources().source!!.visible.copy(backText=text))
        val card=distribution().distribute(campaign,request()).getOrNull()!!
        collections().collections(campaign,device.credential).getOrNull()!!.group.cards.single { it.id==card.id }.visible.backText shouldBe text
        collections().layout(campaign,device.credential,card.id).getOrNull()!!.back.overflow shouldBe true
    }
    "revocation waits for the authorized read transaction and the following read is denied" {
        val (_,device)=paired()
        val entered=CountDownLatch(1); val release=CountDownLatch(1)
        val store=context!!.getBean(SharedCardStore::class.java)
        val delayed=object: SharedCardStore by store {
            override fun cards(campaign:UUID,recipient:UUID?):List<SharedCardData> {
                if(recipient==null) { entered.countDown(); check(release.await(5,TimeUnit.SECONDS)) }
                return store.cards(campaign,recipient)
            }
        }
        val service=CollectionService(context!!.getBean(PlayerAccess::class.java),delayed,context!!.getBean(Transactions::class.java),context!!.getBean(workbench.sources.api.CardLayoutCalculator::class.java),context!!.getBean(PileStore::class.java))
        val pool=Executors.newFixedThreadPool(2)
        try {
            val read=pool.submit<Boolean> { service.collections(campaign,device.credential).isRight() }
            entered.await(3,TimeUnit.SECONDS) shouldBe true
            val started=CountDownLatch(1)
            val deletion=pool.submit<Boolean> { started.countDown(); sharing().deleteDevice(campaign,device.identity.player,device.identity.device).isRight() }
            started.await(3,TimeUnit.SECONDS) shouldBe true
            shouldThrow<TimeoutException> { deletion.get(100,TimeUnit.MILLISECONDS) }
            release.countDown(); read.get(5,TimeUnit.SECONDS) shouldBe true; deletion.get(5,TimeUnit.SECONDS) shouldBe true
            service.collections(campaign,device.credential).isLeft() shouldBe true
        } finally { release.countDown(); pool.shutdownNow() }
    }
    "HTTP player routes are admitted explicitly and private distribution stays inaccessible" {
        val (_,device)=paired(); val card=distribution().distribute(campaign,request()).getOrNull()!!
        val gateway=context!!.getBean(GatewayService::class.java); gateway.select(campaign); gateway.enable()
        val port=gateway.status().port!!; val dm=(context as WebServerApplicationContext).webServer!!.port
        val client=HttpClient.newHttpClient()
        fun get(port:Int,path:String,auth:Boolean=true)=client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
            .header("Authorization",if(auth) "Bearer ${device.credential}" else "Bearer bad").GET().build(),HttpResponse.BodyHandlers.ofByteArray())
        listOf("/player-api/collections","/player-api/cards/${card.id}/layout","/player-api/cards/${card.id}/artwork").forEach { path ->
            get(port,path).let { it.statusCode() shouldBe 200; it.headers().firstValue("Cache-Control").orElse("") shouldBe "no-store" }
            get(port,path,false).statusCode() shouldBe 401
            get(dm,path).statusCode() shouldBe 409
        }
        get(port,"/api/campaigns/$campaign/sharing/collection").statusCode() shouldBe 404
        get(port,"/player-api/cards/${card.id}/%6cayout").statusCode() shouldBe 404
        get(port,"/player-api/cards/${card.id}/layout/extra").statusCode() shouldBe 404
        gateway.disable()
    }
    "lifecycle claim races have one winner and retain instance content and history" {
        val (a,one)=paired(); val (b,two)=paired()
        val req=request(); val card=distribution().distribute(campaign,req).getOrNull()!!
        val lifecycle=context!!.getBean(CardLifecycleService::class.java)
        val pool=Executors.newFixedThreadPool(2); val go=CountDownLatch(1)
        try {
            val attempts=listOf(one,two).map { device -> pool.submit<Boolean> { go.await(); lifecycle.claim(campaign,device.credential,card.id).isRight() } }
            go.countDown(); attempts.map { it.get(10,TimeUnit.SECONDS) }.count { it } shouldBe 1
            val stored=context!!.getBean(SharedCardStore::class.java).retained(campaign,card.id)!!
            listOf(a.id,b.id).contains(stored.recipient) shouldBe true
            stored.card shouldBe card
            jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=?",Long::class.java,card.id) shouldBe 2L
            distribution().distribute(campaign,req).getOrNull() shouldBe card
        } finally { pool.shutdownNow() }
    }
    "claimed inventory returns once and can be claimed again" {
        val (owner, device) = paired()
        val (_, stranger) = paired()
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        val store = context!!.getBean(SharedCardStore::class.java)
        val card = distribution().distribute(campaign, request().copy(revealBack=false)).getOrNull()!!
        lifecycle.claim(campaign, device.credential, card.id).isRight() shouldBe true
        collections().collections(campaign, device.credential).getOrNull()!!.returnableCardIds.contains(card.id) shouldBe true
        lifecycle.returnToGroup(campaign, stranger.credential, card.id).isLeft() shouldBe true
        lifecycle.returnToGroup(campaign, device.credential, card.id).getOrNull()!!.id shouldBe card.id
        store.retained(campaign, card.id)!!.recipient shouldBe null
        store.retained(campaign, card.id)!!.card.backRevealed shouldBe false
        lifecycle.returnToGroup(campaign, device.credential, card.id).isLeft() shouldBe true
        lifecycle.claim(campaign, stranger.credential, card.id).isRight() shouldBe true
        lifecycle.returnToGroup(campaign, device.credential, card.id).isLeft() shouldBe true
        val gift = distribution().distribute(campaign, request(owner.id)).getOrNull()!!
        lifecycle.returnToGroup(campaign, device.credential, gift.id).getOrNull()!!.id shouldBe gift.id
        lifecycle.transfer(campaign, card.id, TransferSharedCard(owner.id)).isRight() shouldBe true
        lifecycle.returnToGroup(campaign, device.credential, card.id).getOrNull()!!.id shouldBe card.id
    }
    "all owned active inventory is returnable regardless of acquisition and preserves placement and disclosure" {
        val (owner, device) = paired()
        val (next, stranger) = paired()
        val life = context!!.getBean(CardLifecycleService::class.java)
        val org = context!!.getBean(OrganizationService::class.java)
        val store = context!!.getBean(SharedCardStore::class.java)
        val pile = org.organize(campaign, device.credential, OrganizeCollection("CREATE", name="Equipment")).getOrNull()!!.piles.last()
        val anchor = distribution().distribute(campaign, request(owner.id)).getOrNull()!!
        org.organize(campaign, device.credential, OrganizeCollection("MOVE", card=anchor.id, pile=pile.id)).isRight() shouldBe true
        for (revealed in listOf(false, true)) {
            for (route in listOf("gift", "claim", "transfer")) {
                val card = distribution().distribute(campaign, request(if (route == "gift") owner.id else null).copy(revealBack=revealed)).getOrNull()!!
                when (route) {
                    "claim" -> life.claim(campaign, device.credential, card.id).isRight() shouldBe true
                    "transfer" -> life.transfer(campaign, card.id, TransferSharedCard(owner.id)).isRight() shouldBe true
                }
                org.organize(campaign, device.credential, OrganizeCollection("MOVE", card=card.id, pile=pile.id)).isRight() shouldBe true
                org.organize(campaign, device.credential, OrganizeCollection("COVER", card=card.id, pile=pile.id)).isRight() shouldBe true
                collections().collections(campaign, device.credential).getOrNull()!!.returnableCardIds.contains(card.id) shouldBe true
                val before = store.retained(campaign, card.id)!!.card
                life.returnToGroup(campaign, device.credential, card.id).isRight() shouldBe true
                val returned = store.retained(campaign, card.id)!!
                returned.recipient shouldBe null
                returned.card shouldBe before.copy(pile=null)
                collections().collections(campaign, device.credential).getOrNull()!!.mine.piles.find { it.id == pile.id }!!.cover shouldBe anchor.id
                life.claim(campaign, stranger.credential, card.id).isRight() shouldBe true
                val stale = store.retained(campaign, card.id)
                life.returnToGroup(campaign, device.credential, card.id).isLeft() shouldBe true
                store.retained(campaign, card.id) shouldBe stale
            }
        }
        val handout = distribution().distribute(campaign, request(owner.id).copy(mode=SharingMode.HANDOUT)).getOrNull()!!
        val removed = distribution().distribute(campaign, request(owner.id)).getOrNull()!!
        life.remove(campaign, device.credential, removed.id).isRight() shouldBe true
        val owned = distribution().distribute(campaign, request(owner.id)).getOrNull()!!
        val before = store.retained(campaign, owned.id)
        listOf(handout.id, removed.id).forEach { id ->
            collections().collections(campaign, device.credential).getOrNull()!!.returnableCardIds.contains(id) shouldBe false
            life.returnToGroup(campaign, device.credential, id).isLeft() shouldBe true
        }
        life.returnToGroup(other, device.credential, owned.id).isLeft() shouldBe true
        life.returnToGroup(campaign, stranger.credential, owned.id).isLeft() shouldBe true
        life.returnToGroup(campaign, null, owned.id).isLeft() shouldBe true
        store.retained(campaign, owned.id) shouldBe before
        life.transfer(campaign, owned.id, TransferSharedCard(next.id)).isRight() shouldBe true
        life.returnToGroup(campaign, device.credential, owned.id).isLeft() shouldBe true
        sharing().deleteDevice(campaign, stranger.identity.player, stranger.identity.device).isRight() shouldBe true
        life.returnToGroup(campaign, stranger.credential, owned.id).isLeft() shouldBe true
    }
    "competing return and DM transfer preserve serialized ownership" {
        val (owner, device) = paired()
        val (next, _) = paired()
        val life = context!!.getBean(CardLifecycleService::class.java)
        val store = context!!.getBean(SharedCardStore::class.java)
        repeat(5) {
            val card = distribution().distribute(campaign, request(owner.id)).getOrNull()!!
            val go = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val returned = pool.submit<Boolean> { go.await(); life.returnToGroup(campaign, device.credential, card.id).isRight() }
                val transferred = pool.submit<Boolean> { go.await(); life.transfer(campaign, card.id, TransferSharedCard(next.id)).isRight() }
                go.countDown()
                val didReturn = returned.get(10, TimeUnit.SECONDS)
                transferred.get(10, TimeUnit.SECONDS) shouldBe true
                store.retained(campaign, card.id)!!.recipient shouldBe next.id
                jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=? AND kind='RETURNED'", Long::class.java, card.id) shouldBe if (didReturn) 1L else 0L
                life.returnToGroup(campaign, device.credential, card.id).isLeft() shouldBe true
            } finally { pool.shutdownNow() }
        }
    }
    "lifecycle enforces mode owner campaign and credential and keeps removal terminal" {
        val (owner,device)=paired(); val (_,stranger)=paired()
        val lifecycle=context!!.getBean(CardLifecycleService::class.java)
        val req=request(owner.id); val inventory=distribution().distribute(campaign,req).getOrNull()!!
        val handout=distribution().distribute(campaign,request(owner.id).copy(mode=SharingMode.HANDOUT)).getOrNull()!!
        lifecycle.claim(campaign,device.credential,inventory.id).isLeft() shouldBe true
        lifecycle.remove(campaign,stranger.credential,inventory.id).isLeft() shouldBe true
        lifecycle.remove(campaign,device.credential,handout.id).isLeft() shouldBe true
        lifecycle.transfer(campaign,handout.id,TransferSharedCard(null)).isLeft() shouldBe true
        lifecycle.transfer(campaign,inventory.id,TransferSharedCard(UUID.randomUUID())).isLeft() shouldBe true
        lifecycle.removeByDm(other,inventory.id).isLeft() shouldBe true
        lifecycle.remove(campaign,device.credential,inventory.id).getOrNull() shouldBe inventory.copy(statsRevealed = null)
        collections().artwork(campaign,device.credential,inventory.id).isLeft() shouldBe true
        collections().layout(campaign,device.credential,inventory.id).isLeft() shouldBe true
        lifecycle.remove(campaign,device.credential,inventory.id).isLeft() shouldBe true
        sources().source=null
        distribution().distribute(campaign,req).getOrNull() shouldBe inventory
        sharing().activate(campaign,owner.id,false)
        collections().collections(campaign,device.credential).isLeft() shouldBe true
        distribution().collection(campaign,owner.id).getOrNull()!!.cards.map { it.id } shouldBe listOf(handout.id)
        lifecycle.transfer(campaign,inventory.id,TransferSharedCard(null)).isLeft() shouldBe true
        sharing().activate(campaign,owner.id,true)
        lifecycle.claim(campaign,device.credential,handout.id).isLeft() shouldBe true
        lifecycle.removeByDm(campaign,handout.id).isRight() shouldBe true
        distribution().collection(campaign,owner.id).getOrNull()!!.cards shouldBe emptyList()
        context!!.getBean(SharedCardStore::class.java).retained(campaign,handout.id)!!.state shouldBe "WITHDRAWN"
        sharing().deleteDevice(campaign,device.identity.player,device.identity.device)
        lifecycle.claim(campaign,device.credential,inventory.id).isLeft() shouldBe true
        lifecycle.claim(other,stranger.credential,inventory.id).isLeft() shouldBe true
    }
    "lifecycle transition failure rolls back ownership placement and history" {
        val (_,device)=paired(); val card=distribution().distribute(campaign,request()).getOrNull()!!
        val store=context!!.getBean(SharedCardStore::class.java)
        val before=store.retained(campaign,card.id)
        val events=jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=?",Long::class.java,card.id)
        val failing=object: SharedCardStore by store {
            override fun transition(campaign:UUID,card:UUID,recipient:UUID?,state:String,kind:String,now:Instant):SharedCardData {
                store.transition(campaign,card,recipient,state,kind,now); error("After transition")
            }
        }
        val app=CardLifecycleService(context!!.getBean(Campaigns::class.java),context!!.getBean(PlayerAccess::class.java),
            context!!.getBean(SharingStore::class.java),failing,context!!.getBean(Transactions::class.java),context!!.getBean(SharingClock::class.java),context!!.getBean(PileStore::class.java))
        shouldThrow<IllegalStateException> { app.claim(campaign,device.credential,card.id) }
        store.retained(campaign,card.id) shouldBe before
        jdbc().queryForObject("SELECT count(*) FROM sharing.card_event WHERE card=?",Long::class.java,card.id) shouldBe events
    }
    "lifecycle mutation serializes with revocation and subsequent commands are denied" {
        val (_,device)=paired(); val card=distribution().distribute(campaign,request()).getOrNull()!!
        val entered=CountDownLatch(1); val release=CountDownLatch(1)
        val store=context!!.getBean(SharedCardStore::class.java)
        val delayed=object: SharedCardStore by store {
            override fun transition(campaign:UUID,card:UUID,recipient:UUID?,state:String,kind:String,now:Instant):SharedCardData {
                entered.countDown(); check(release.await(5,TimeUnit.SECONDS))
                return store.transition(campaign,card,recipient,state,kind,now)
            }
        }
        val app=CardLifecycleService(context!!.getBean(Campaigns::class.java),context!!.getBean(PlayerAccess::class.java),
            context!!.getBean(SharingStore::class.java),delayed,context!!.getBean(Transactions::class.java),context!!.getBean(SharingClock::class.java),context!!.getBean(PileStore::class.java))
        val pool=Executors.newFixedThreadPool(2)
        try {
            val claim=pool.submit<Boolean> { app.claim(campaign,device.credential,card.id).isRight() }
            entered.await(3,TimeUnit.SECONDS) shouldBe true
            val deletion=pool.submit<Boolean> { sharing().deleteDevice(campaign,device.identity.player,device.identity.device).isRight() }
            shouldThrow<TimeoutException> { deletion.get(100,TimeUnit.MILLISECONDS) }
            release.countDown(); claim.get(5,TimeUnit.SECONDS) shouldBe true; deletion.get(5,TimeUnit.SECONDS) shouldBe true
            app.remove(campaign,device.credential,card.id).isLeft() shouldBe true
        } finally { release.countDown(); pool.shutdownNow() }
    }
    "HTTP lifecycle commands require credential JSON and explicit gateway routes and shared restoration routes are retired" {
        val (_,device)=paired(); val card=distribution().distribute(campaign,request()).getOrNull()!!
        val gateway=context!!.getBean(GatewayService::class.java); gateway.select(campaign); gateway.enable()
        val port=gateway.status().port!!; val dm=(context as WebServerApplicationContext).webServer!!.port
        val client=HttpClient.newHttpClient()
        fun post(port:Int,path:String,auth:String?=device.credential,json:Boolean=true):HttpResponse<String> {
            val request=HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
            if(auth!=null) request.header("Authorization","Bearer $auth")
            if(json) request.header("Content-Type","application/json")
            return client.send(request.POST(HttpRequest.BodyPublishers.ofString("{}")).build(),HttpResponse.BodyHandlers.ofString())
        }
        val path="/player-api/cards/${card.id}"
        post(port,"$path/claim",null).statusCode() shouldBe 401
        post(port,"$path/claim",json=false).statusCode() shouldBe 415
        post(dm,"$path/claim").statusCode() shouldBe 409
        post(port,"$path/claim").let { it.statusCode() shouldBe 200; it.headers().firstValue("Cache-Control").orElse("") shouldBe "no-store" }
        post(port,"$path/claim").statusCode() shouldBe 409
        post(port,"$path/return-to-group",null).statusCode() shouldBe 401
        post(port,"$path/return-to-group",json=false).statusCode() shouldBe 415
        post(port,"$path/return-to-group").statusCode() shouldBe 200
        post(port,"$path/return-to-group").statusCode() shouldBe 409
        post(port,"$path/claim").statusCode() shouldBe 200
        post(port,"$path/remove").statusCode() shouldBe 200
        post(port,"$path/restore").statusCode() shouldBe 404
        post(port,"/api/campaigns/$campaign/sharing/cards/${card.id}/restore").statusCode() shouldBe 404
        client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/campaigns/$campaign/sharing/removed")).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode() shouldBe 404
        post(dm,"/api/campaigns/$campaign/sharing/cards/${card.id}/restore").statusCode() shouldBe 404
        client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$dm/api/campaigns/$campaign/sharing/removed")).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode() shouldBe 404
        gateway.disable()
    }
    "removed lifecycle state history artwork and retry identity survive restart" {
        val (player,device)=paired(); val req=request(); val card=distribution().distribute(campaign,req).getOrNull()!!
        val lifecycle=context!!.getBean(CardLifecycleService::class.java)
        lifecycle.claim(campaign,device.credential,card.id).isRight() shouldBe true
        lifecycle.remove(campaign,device.credential,card.id).isRight() shouldBe true
        context!!.close(); context=start(); sources().source=null
        val retained = context!!.getBean(SharedCardStore::class.java).retained(campaign,card.id)!!
        retained.recipient shouldBe player.id
        retained.state shouldBe "DISCARDED"
        distribution().distribute(campaign,req).getOrNull() shouldBe card
        collections().artwork(campaign,device.credential,card.id).isLeft() shouldBe true
        jdbc().queryForList("SELECT kind FROM sharing.card_event WHERE card=? ORDER BY id",String::class.java,card.id) shouldBe listOf("DISTRIBUTED","CLAIMED","DISCARDED")
    }
    "frozen content artwork and retry result survive restart with source unavailable" {
        val req=request(); val card=distribution().distribute(campaign,req).getOrNull()!!
        val bytes=distribution().artwork(campaign,card.id).getOrNull()!!.content.sha256
        context!!.close(); context=start(); sources().source=null
        distribution().distribute(campaign,req).getOrNull() shouldBe card
        distribution().artwork(campaign,card.id).getOrNull()!!.content.sha256 shouldBe bytes
    }

    "players move Group inventory and handouts but cannot manage Group piles or personal cards" {
        val org=context!!.getBean(OrganizationService::class.java)
        val (player,device)=paired()
        val group=org.organizeGroup(campaign,OrganizeCollection("CREATE",name="Group move")).getOrNull()!!.piles.last()
        val personal=org.organize(campaign,device.credential,OrganizeCollection("CREATE",name="Private")).getOrNull()!!.piles.last()
        val inventory=distribution().distribute(campaign,request()).getOrNull()!!
        val handout=distribution().distribute(campaign,request().copy(mode=SharingMode.HANDOUT)).getOrNull()!!
        val privateCard=distribution().distribute(campaign,request(player.id)).getOrNull()!!
        for (kind in listOf("CREATE","RENAME","DELETE","ORDER","COVER"))
            org.organizeGroup(campaign,device.credential,OrganizeCollection(kind,pile=group.id,name="Forbidden",card=inventory.id,confirmed=true)).isLeft() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=personal.id,card=inventory.id)).isLeft() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=group.id,card=privateCard.id)).isLeft() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=group.id,card=inventory.id,before=privateCard.id)).isLeft() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=group.id,card=inventory.id)).isRight() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=group.id,card=handout.id,before=inventory.id)).getOrNull()!!.cards.filter { it.pile==group.id }.map { it.id } shouldBe listOf(handout.id,inventory.id)
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",card=handout.id)).isLeft() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",card=handout.id,source=group.id)).isRight() shouldBe true
        collections().collections(campaign,device.credential).getOrNull()!!.mine.cards.map { it.id } shouldBe listOf(privateCard.id)
        sharing().activate(campaign,player.id,false).isRight() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",source=group.id,card=inventory.id)).isLeft() shouldBe true
        sharing().activate(campaign,player.id,true).isRight() shouldBe true
        org.organizeGroup(other,device.credential,OrganizeCollection("MOVE",card=inventory.id)).isLeft() shouldBe true
        sharing().deleteDevice(campaign,device.identity.player,device.identity.device).isRight() shouldBe true
        org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",source=group.id,card=inventory.id)).isLeft() shouldBe true
    }
    "Group movement serializes stale competing moves and is explicitly admitted over the player gateway" {
        val org=context!!.getBean(OrganizationService::class.java)
        val (_,device)=paired()
        val a=org.organizeGroup(campaign,OrganizeCollection("CREATE",name="A")).getOrNull()!!.piles.last()
        val b=org.organizeGroup(campaign,OrganizeCollection("CREATE",name="B")).getOrNull()!!.piles.last()
        val card=distribution().distribute(campaign,request()).getOrNull()!!
        val pool=Executors.newFixedThreadPool(2)
        try {
            val go=CountDownLatch(1)
            val moves=listOf(a,b).map { p -> pool.submit<Boolean> { go.await(); org.organizeGroup(campaign,device.credential,OrganizeCollection("MOVE",pile=p.id,card=card.id)).isRight() } }
            go.countDown(); moves.count { it.get(5,TimeUnit.SECONDS) } shouldBe 1
        } finally { pool.shutdownNow() }
        val current=distribution().collection(campaign,null).getOrNull()!!.cards.find { it.id==card.id }!!
        val gateway=context!!.getBean(GatewayService::class.java); gateway.select(campaign); gateway.enable()
        try {
            val client=HttpClient.newHttpClient()
            val url=URI("http://127.0.0.1:${gateway.status().port!!}/player-api/group/organization")
            fun post(body:String,auth:Boolean=true)=client.send(HttpRequest.newBuilder(url).header("Content-Type","application/json").apply { if(auth) header("Authorization","Bearer ${device.credential}") }.POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString()).statusCode()
            post("""{"kind":"MOVE","card":"${card.id}","source":"${current.pile}"}""") shouldBe 200
            post("""{"kind":"CREATE","name":"Forbidden"}""") shouldBe 400
            post("""{"kind":"MOVE","card":"${card.id}"}""",false) shouldBe 401
            client.send(HttpRequest.newBuilder(url).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode() shouldBe 404
        } finally { gateway.disable() }
    }

    "organization enforces ownership stale sources deletion confirmation and deterministic order" {
        val org=context!!.getBean(OrganizationService::class.java)
        val (owner,device)=paired(); val (_,otherDevice)=paired()
        val p=org.organize(campaign,device.credential,OrganizeCollection("CREATE",name="Personal")).getOrNull()!!.piles.last()
        val a=distribution().distribute(campaign,request(owner.id)).getOrNull()!!
        val b=distribution().distribute(campaign,request(owner.id)).getOrNull()!!
        org.organize(campaign,otherDevice.credential,OrganizeCollection("MOVE",pile=p.id,card=a.id)).isLeft() shouldBe true
        org.organizeGroup(campaign,OrganizeCollection("RENAME",pile=p.id,name="Forbidden")).isLeft() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("MOVE",pile=p.id,card=a.id)).isRight() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("MOVE",pile=p.id,card=b.id)).isRight() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("MOVE",card=a.id)).isLeft() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("COVER",pile=p.id,card=a.id)).isRight() shouldBe true
        val reordered=org.organize(campaign,device.credential,OrganizeCollection("MOVE",pile=p.id,source=p.id,card=b.id,before=a.id)).getOrNull()!!
        reordered.piles.last().cover shouldBe a.id
        org.organize(campaign,device.credential,OrganizeCollection("DELETE",pile=p.id)).isLeft() shouldBe true
        val deleted=org.organize(campaign,device.credential,OrganizeCollection("DELETE",pile=p.id,confirmed=true)).getOrNull()!!
        deleted.cards.takeLast(2).map { it.id } shouldBe listOf(b.id,a.id)
        deleted.cards.takeLast(2).all { it.pile==null } shouldBe true
        val secondInvite=sharing().invite(campaign,owner.id).getOrNull()!!
        val secondDevice=sharing().redeem(campaign,secondInvite.token).getOrNull()!!
        collections().collections(campaign,secondDevice.credential).getOrNull()!!.mine shouldBe deleted
    }
    "pile distribution retry lifecycle cover repair and retained organization survive restart" {
        val org=context!!.getBean(OrganizationService::class.java)
        val req=request().copy(newPile="Found")
        val a=distribution().distribute(campaign,req).getOrNull()!!
        val p=a.pile!!
        val b=distribution().distribute(campaign,request().copy(pile=p)).getOrNull()!!
        val c=distribution().distribute(campaign,request().copy(pile=p)).getOrNull()!!
        org.organizeGroup(campaign,OrganizeCollection("COVER",pile=p,card=c.id)).isRight() shouldBe true
        val (_,device)=paired()
        context!!.getBean(PlayerCardCommands::class.java).claim(campaign,device.credential,c.id).isRight() shouldBe true
        distribution().collection(campaign,null).getOrNull()!!.piles.find { it.id==p }!!.cover shouldBe a.id
        context!!.getBean(CardLifecycleService::class.java).removeByDm(campaign,a.id).isRight() shouldBe true
        distribution().collection(campaign,null).getOrNull()!!.piles.find { it.id==p }!!.cover shouldBe b.id
        org.organizeGroup(campaign,OrganizeCollection("DELETE",pile=p,confirmed=true)).isRight() shouldBe true
        sources().source=null
        distribution().distribute(campaign,req).getOrNull()!!.id shouldBe a.id
        context!!.close(); context=start(); sources().source=null
        distribution().distribute(campaign,req).getOrNull()!!.id shouldBe a.id
        distribution().collection(campaign,null).getOrNull()!!.piles.any { it.id==p } shouldBe false
    }
    "new pile distribution rolls back and cross collection destinations fail" {
        val (_,device)=paired()
        val org=context!!.getBean(OrganizationService::class.java)
        val personal=org.organize(campaign,device.credential,OrganizeCollection("CREATE",name="Private")).getOrNull()!!.piles.last()
        distribution().distribute(campaign,request().copy(pile=personal.id)).isLeft() shouldBe true
        val store=context!!.getBean(SharedCardStore::class.java)
        val failing=object: SharedCardStore by store {
            override fun insert(campaign:UUID,request:DistributeCard,source:FrozenSharedCard,now:Instant):SharedCardData { error("Insert failed") }
        }
        val app=DistributionService(context!!.getBean(Campaigns::class.java),sources(),context!!.getBean(SharingStore::class.java),failing,
            context!!.getBean(Transactions::class.java),context!!.getBean(SharingClock::class.java),context!!.getBean(PileStore::class.java))
        val before=distribution().collection(campaign,null).getOrNull()!!.piles
        shouldThrow<IllegalStateException> { app.distribute(campaign,request().copy(newPile="Rolled back")) }
        distribution().collection(campaign,null).getOrNull()!!.piles shouldBe before
        org.organize(campaign,device.credential,OrganizeCollection("CREATE",name=" ")).isLeft() shouldBe true
    }

    "organization rejects foreign piles invalid anchors and revoked credentials and serializes competing moves" {
        val org=context!!.getBean(OrganizationService::class.java)
        val (player,device)=paired()
        fun create(name:String)=org.organize(campaign,device.credential,OrganizeCollection("CREATE",name=name)).getOrNull()!!.piles.last()
        val a=create("A");val b=create("B")
        val card=distribution().distribute(campaign,request(player.id)).getOrNull()!!
        org.organize(campaign,device.credential,OrganizeCollection("MOVE",card=card.id,pile=a.id,before=UUID.randomUUID())).isLeft() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("RENAME",pile=a.id,name="Renamed")).isRight() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("ORDER",pile=b.id,before=a.id)).getOrNull()!!.piles.map { it.id } shouldBe listOf(b.id,a.id)
        org.organizeGroup(other,OrganizeCollection("DELETE",pile=a.id)).isLeft() shouldBe true
        val pool=Executors.newFixedThreadPool(2)
        try {
            val start=CountDownLatch(1)
            val moves=listOf(a,b).map { pile -> pool.submit<Boolean> { start.await(); org.organize(campaign,device.credential,OrganizeCollection("MOVE",card=card.id,pile=pile.id)).isRight() } }
            start.countDown(); moves.count { it.get(5,TimeUnit.SECONDS) } shouldBe 1
        } finally { pool.shutdownNow() }
        sharing().deleteDevice(campaign,device.identity.player,device.identity.device).isRight() shouldBe true
        org.organize(campaign,device.credential,OrganizeCollection("CREATE",name="Denied")).isLeft() shouldBe true
    }

    "transfer from a personal pile to a Group pile repairs covers and organization survives restart" {
        val org=context!!.getBean(OrganizationService::class.java)
        val life=context!!.getBean(CardLifecycleService::class.java)
        val (player,device)=paired()
        val personal=org.organize(campaign,device.credential,OrganizeCollection("CREATE",name="Equipment")).getOrNull()!!.piles.last()
        val group=org.organizeGroup(campaign,OrganizeCollection("CREATE",name="Group destination")).getOrNull()!!.piles.last()
        val a=distribution().distribute(campaign,request(player.id)).getOrNull()!!
        val b=distribution().distribute(campaign,request(player.id)).getOrNull()!!
        listOf(a,b).forEach { org.organize(campaign,device.credential,OrganizeCollection("MOVE",card=it.id,pile=personal.id)).isRight() shouldBe true }
        org.organize(campaign,device.credential,OrganizeCollection("COVER",pile=personal.id,card=b.id)).isRight() shouldBe true
        life.transfer(campaign,b.id,TransferSharedCard(null,personal.id)).isLeft() shouldBe true
        life.transfer(campaign,b.id,TransferSharedCard(null,group.id)).getOrNull()!!.pile shouldBe group.id
        collections().collections(campaign,device.credential).getOrNull()!!.mine.piles.last().cover shouldBe a.id
        life.removeByDm(campaign,a.id).isRight() shouldBe true
        collections().collections(campaign,device.credential).getOrNull()!!.mine.piles.last().cover shouldBe null
        collections().collections(campaign,device.credential).getOrNull()!!.mine.cards.none { it.id == a.id } shouldBe true
        val before=collections().collections(campaign,device.credential).getOrNull()!!
        context!!.close(); context=start()
        collections().collections(campaign,device.credential).getOrNull()!! shouldBe before
        before.group.piles.find { it.id==group.id }!!.cover shouldBe b.id
    }
})
