package workbench

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.web.server.context.WebServerApplicationContext
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.testcontainers.postgresql.PostgreSQLContainer
import tools.jackson.databind.ObjectMapper
import workbench.campaigns.api.*
import workbench.campaigns.application.CampaignService
import workbench.platform.api.*
import workbench.preparation.api.*
import workbench.preparation.application.*
import workbench.preparation.domain.Session
import workbench.playthroughs.api.*
import workbench.sessionarchives.application.PortableSessionService
import workbench.sharing.api.*
import workbench.sharing.application.*
import workbench.sources.api.*
import workbench.sources.application.SourceService
import workbench.writing.api.*
import workbench.writing.application.WritingService
import java.net.URI
import java.net.http.*
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SessionLibraryIntegrationTest : StringSpec({
    val database = PostgreSQLContainer("postgres:${System.getProperty("workbench.postgres.version")}")
    val root = Files.createTempDirectory("session-library")
    var context: ConfigurableApplicationContext? = null
    fun start() = SpringApplicationBuilder(CampaignWorkbenchApplication::class.java).run("--server.port=0", "--spring.datasource.url=${database.jdbcUrl}", "--spring.datasource.username=${database.username}", "--spring.datasource.password=${database.password}")
    fun prep() = context!!.getBean(PreparationService::class.java)
    fun service() = context!!.getBean(SessionLibraryService::class.java)
    fun library() = context!!.getBean(CardLibraries::class.java)
    fun sources() = context!!.getBean(SourceService::class.java)
    fun writing() = context!!.getBean(WritingService::class.java)
    fun play() = context!!.getBean(Playthroughs::class.java)
    fun jdbc() = context!!.getBean(JdbcTemplate::class.java)
    fun fresh(name: String): Pair<UUID, Path> {
        val path = Files.createDirectory(root.resolve(name))
        return context!!.getBean(CampaignService::class.java).register(RegisterCampaign(name, path.toString())).getOrNull()!!.id to path
    }
    fun raw(card: UUID, title: String = "Original", type: String = "npc", body: String = "# Source\nOriginal body") =
        "---\nworkbench:\n  schema: 1\n  id: $card\n  title: $title\n  type: $type\n  purpose: session\n  status: current\n  tags: [Harbour]\n---\n$body"
    fun request(campaign: UUID, s: SessionData, key: String = library().list(campaign).getOrNull()!!.entries.single().key): AddLibraryCard {
        val catalogue = library().list(campaign).getOrNull()!!
        val entry = catalogue.entries.single { it.key == key }
        return AddLibraryCard(s.revision, key, catalogue.capture, entry.draft, entry.revision)
    }
    fun counts(campaign: UUID) = listOf("writing.draft", "writing.source_association", "writing.approved_revision", "preparation.item").map { table ->
        if (table == "preparation.item") jdbc().queryForObject("SELECT count(*) FROM preparation.item i JOIN preparation.session s ON s.id=i.session_id WHERE s.campaign=?", Long::class.java, campaign)
        else jdbc().queryForObject("SELECT count(*) FROM $table WHERE campaign=?", Long::class.java, campaign)
    }
    beforeSpec { database.start(); context = start() }
    afterSpec { context?.close(); database.stop(); root.toFile().deleteRecursively() }

    "C6 guards Scene changes, rechecks effects and deletes only confirmed memberships" {
        val (campaign, path) = fresh("c6")
        val scene = UUID.randomUUID()
        val npc = UUID.randomUUID()
        Files.writeString(path.resolve("gate.md"), raw(scene, "Gate", "scene"))
        Files.writeString(path.resolve("guide.md"), raw(npc, "Guide"))
        sources().refresh(campaign).isRight() shouldBe true
        var s = prep().create(campaign, CreateSession("First", "")).getOrNull()!!
        for (card in listOf(scene, npc))
            s = service().add(campaign, s.id, request(campaign, s, "card:$card")).getOrNull()!!.session
        val (a, b) = s.items.map { it.id }
        val d = writing().open(campaign, s.items.first().provenance.authored!!.draft).getOrNull()!!
        val change = SaveDraft(d.revision, d.fields.copy(type = "npc"))
        s = prep().association(campaign, s.id, a, b, ChangeSceneAssociation(s.revision, true)).getOrNull()!!
        val review = writing().save(campaign, d.id, change).leftOrNull() as Failure.Conflict
        review.message.contains("Gate → Guide") shouldBe true
        val active = play().transition(campaign, s.id, TransitionScene(play().open(campaign, s.id).getOrNull()!!.revision, s.revision, a)).getOrNull()!!
        val w = play().create(campaign, s.id, CreatePile(active.revision, "Cards")).getOrNull()!!
        play().move(campaign, s.id, MoveCard(w.revision, b, CardLocation.pile(w.piles[0].id))).isRight() shouldBe true
        writing().save(campaign, d.id, change.copy(confirmation = review.confirmation)).leftOrNull()!!.code shouldBe "preparation.changed-impact"
        val again = writing().save(campaign, d.id, change).leftOrNull() as Failure.Conflict
        again.message.contains("active Scene") shouldBe true
        prep().open(campaign, s.id).getOrNull() shouldBe s
        val updated = writing().save(campaign, d.id, change.copy(confirmation = again.confirmation)).getOrNull()!!
        val table = play().open(campaign, s.id).getOrNull()!!
        table.activeSceneItemId shouldBe null
        table.sessionCards shouldBe listOf(a)
        table.piles[0].items shouldBe listOf(b)
        val after = prep().open(campaign, s.id).getOrNull()!!
        after.sceneLinks.isEmpty() shouldBe true
        prep().association(campaign, s.id, a, b, ChangeSceneAssociation(after.revision, true)).isLeft() shouldBe true
        val first = writing().delete(campaign, d.id, updated.revision).leftOrNull() as Failure.Conflict
        val other = prep().create(campaign, CreateSession("Second", "")).getOrNull()!!
        prep().addHistoricalDraft(context!!, campaign, other.id, AddDraft(other.revision, d.id, updated.revision)).isRight() shouldBe true
        writing().delete(campaign, d.id, updated.revision, first.confirmation).leftOrNull()!!.code shouldBe "preparation.changed-impact"
        val both = writing().delete(campaign, d.id, updated.revision).leftOrNull() as Failure.Conflict
        both.message.contains("Second") shouldBe true
        writing().delete(campaign, d.id, updated.revision, both.confirmation).isRight() shouldBe true
        prep().open(campaign, s.id).getOrNull()!!.items.map { it.id } shouldBe listOf(b)
        prep().open(campaign, other.id).getOrNull()!!.items.isEmpty() shouldBe true
        play().open(campaign, s.id).getOrNull()!!.piles[0].items shouldBe listOf(b)
    }

    "C6 destructive import preserves baseline until reviewed and never runs in bulk" {
        val (campaign, path) = fresh("c6-import")
        val card = UUID.randomUUID()
        val file = path.resolve("gate.md")
        Files.writeString(file, raw(card, "Gate", "scene"))
        sources().refresh(campaign).isRight() shouldBe true
        val empty = prep().create(campaign, CreateSession("Gate session", "")).getOrNull()!!
        val s = service().add(campaign, empty.id, request(campaign, empty)).getOrNull()!!.session
        val item = s.items.single()
        val active = play().transition(campaign, s.id, TransitionScene(play().open(campaign, s.id).getOrNull()!!.revision, s.revision, item.id)).getOrNull()!!
        Files.writeString(file, raw(card, "Gate", "npc"))
        val capture = sources().refresh(campaign).getOrNull()!!.capture!!
        val entry = library().list(campaign).getOrNull()!!.entries.single()
        val pin = MarkdownSelection(capture, "gate.md", card, entry.draft!!, entry.revision!!, "MARKDOWN_CHANGED")
        val decision = MarkdownDecision(pin, MarkdownChoice.UPDATE)
        library().updateMarkdown(campaign, MarkdownBatch(listOf(pin))).getOrNull()!!.outcomes.single().saved shouldBe null
        val review = library().decideMarkdown(campaign, decision).leftOrNull() as Failure.Conflict
        review.code shouldBe "preparation.confirm-change"
        play().open(campaign, s.id).getOrNull() shouldBe active
        library().reviewMarkdown(campaign, pin).isRight() shouldBe true
        library().decideMarkdown(campaign, decision.copy(confirmation = review.confirmation)).getOrNull()!!.fields.type shouldBe "npc"
        play().open(campaign, s.id).getOrNull()!!.activeSceneItemId shouldBe null
        library().reviewMarkdown(campaign, pin).isLeft() shouldBe true
    }

    "C7 exports latest incomplete fields and both images without approving or changing the session" {
        val (campaign, _) = fresh("c7-live")
        val created = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        val first = writing().save(campaign, created.id, SaveDraft(0, created.fields.copy(title = "Before", path = "before.md"))).getOrNull()!!
        val empty = prep().create(campaign, CreateSession("Current export", "")).getOrNull()!!
        val s = prep().addHistoricalDraft(context!!, campaign, empty.id, AddDraft(empty.revision, first.id, first.revision)).getOrNull()!!
        val image = writing().replaceImage(campaign, first.id, SaveDraft(first.revision,
            first.fields.copy(title = "", path = "", body = "# Latest", quote = "At dawn", summary = "Independent",
                backText = "Back", stats = DraftStats(hp = "17")), "replace"), ImageFixtures.png(15, 8).inputStream()).getOrNull()!!
        val latest = writing().replaceImage(campaign, first.id, SaveDraft(image.revision, image.fields, detailsImageAction = "replace"),
            ImageFixtures.png(8, 15).inputStream(), true).getOrNull()!!
        val before = counts(campaign)
        val service = context!!.getBean(PortableSessionService::class.java)
        val request = ExportSessions(listOf(s.id))
        service.manifest(campaign, request).isLeft() shouldBe true
        val archive = service.manifest(campaign, request, true).getOrNull()!!
        archive.version shouldBe 15
        service.validate(archive.copy(version = 14), true).isLeft() shouldBe true
        val zip = service.export(campaign, request).getOrNull()!!.use { it.input().use { source -> source.readBytes() } }
        counts(campaign) shouldBe before
        prep().open(campaign, s.id).getOrNull() shouldBe s
        val (other, _) = fresh("c7-restore")
        val restored = service.import(other, zip.inputStream()).getOrNull()!!.sessions.single()
        val item = prep().open(other, restored.id).getOrNull()!!.items.single()
        item.markdown shouldBe "# Latest"
        item.title shouldBe "Untitled card"
        item.stats!!.hp shouldBe "17"
        item.image shouldBe latest.image
        item.detailsImage shouldBe latest.detailsImage
        item.provenance.authored!!.approval shouldBe null
        val metadata = item.capturedSource!!.classification.metadata!!
        metadata.title shouldBe ""
        metadata.backText shouldBe "Back"
        metadata.quote shouldBe "At dawn"
        metadata.summary shouldBe "Independent"
        service.export(other, ExportSessions(listOf(restored.id))).getOrNull()!!.close()
    }

    "C4 batches distinct references, resolves current links and separates saved, membership and Play revisions" {
        val (campaign, path) = fresh("current-members")
        val scene = UUID.randomUUID()
        val npc = UUID.randomUUID()
        Files.writeString(path.resolve("scene.md"), raw(scene, "Gate", "scene", "# Gate\n[Guide](guide.md#guide)"))
        Files.writeString(path.resolve("guide.md"), raw(npc, "Guide", body = "# Guide\nOriginal"))
        sources().refresh(campaign).isRight() shouldBe true
        var s = prep().create(campaign, CreateSession("Current", "Objective")).getOrNull()!!
        for (card in listOf(scene, npc)) {
            s = service().add(campaign, s.id, request(campaign, s, "card:$card")).getOrNull()!!.session
        }
        val guide = writing().open(campaign, s.items.last().provenance.authored!!.draft).getOrNull()!!
        s = prep().addHistoricalDraft(context!!, campaign, s.id, AddDraft(s.revision, guide.id, guide.revision)).getOrNull()!!
        val ids = s.items.map { it.id }
        s = prep().association(campaign, s.id, ids[0], ids[1], ChangeSceneAssociation(s.revision, true)).getOrNull()!!
        val active = play().transition(campaign, s.id, TransitionScene(play().open(campaign, s.id).getOrNull()!!.revision, s.revision, ids[0])).getOrNull()!!
        val w = play().create(campaign, s.id, CreatePile(active.revision, "Cards")).getOrNull()!!
        val arranged = play().move(campaign, s.id, MoveCard(w.revision, ids[1], CardLocation.pile(w.piles[0].id))).getOrNull()!!
        val batches = mutableListOf<Set<UUID>>()
        val counted = object : CardLibraries by library() {
            override fun currentCards(campaign: UUID, cards: Set<UUID>) = library().currentCards(campaign, cards).also { batches.add(cards) }
        }
        val reader = SessionLibraryService(context!!.getBean(Campaigns::class.java), counted, prep(), context!!.getBean(Transactions::class.java))
        val before = counts(campaign)
        val edited = writing().replaceImage(campaign, guide.id, SaveDraft(guide.revision, guide.fields.copy(
            quote = "At dawn", summary = "Meet here", backText = "Secret", stats = DraftStats(hp = "17"),
            body = "# Guide\nNew body"), "replace"), ImageFixtures.png(12, 8).inputStream()).getOrNull()!!
        val latest = writing().replaceImage(campaign, guide.id, SaveDraft(edited.revision, edited.fields, detailsImageAction = "replace"),
            ImageFixtures.png(9, 7).inputStream(), true).getOrNull()!!
        val current = reader.current(campaign, s.id).getOrNull()!!
        current.documents.getValue(scene).links.single().target!!.startsWith("@${ids.last()}#") shouldBe true
        val stamp = library().contentStamp(campaign).getOrNull()!!
        batches shouldBe listOf(setOf(scene, npc))
        current.members.map { it.id } shouldBe ids
        current.members.map { it.card } shouldBe listOf(scene, npc, npc)
        current.members.all { it.state == MemberContent.CURRENT && it.retained == null } shouldBe true
        current.revision shouldBe s.revision
        current.sceneLinks shouldBe s.sceneLinks
        current.cards.size shouldBe 2
        val card = current.cards.getValue(npc)
        card.fields shouldBe latest.fields
        card.fields.quote shouldBe "At dawn"
        card.image shouldBe latest.image
        card.detailsImage shouldBe latest.detailsImage
        card.revision shouldBe latest.revision
        current.cards.getValue(scene).links.single().revision shouldBe latest.revision
        counts(campaign) shouldBe before
        prep().open(campaign, s.id).getOrNull()!!.revision shouldBe s.revision
        play().open(campaign, s.id).getOrNull() shouldBe arranged
        val notes = prep().save(campaign, s.id, SaveSession(s.revision, s.title, s.objective, "Notes",
            ids.reversed().map { ItemNotes(it, "Keep $it") })).getOrNull()!!
        val reordered = reader.current(campaign, s.id).getOrNull()!!
        reordered.members.map { it.id } shouldBe ids.reversed()
        reordered.members.map { it.notes } shouldBe notes.items.map { it.notes }
        reordered.revision shouldBe s.revision + 1
        reordered.cards shouldBe current.cards
        val incomplete = writing().save(campaign, guide.id, SaveDraft(latest.revision,
            latest.fields.copy(title = "", path = "", body = "# Incomplete"))).getOrNull()!!
        (library().contentStamp(campaign).getOrNull() != stamp) shouldBe true
        val incompleteSession = reader.current(campaign, s.id).getOrNull()!!
        incompleteSession.cards.getValue(npc).fields shouldBe incomplete.fields
        incompleteSession.cards.getValue(npc).ready shouldBe false
        incompleteSession.cards.getValue(npc).issues.isNotEmpty() shouldBe true
        incompleteSession.members shouldBe reordered.members
        incompleteSession.revision shouldBe notes.revision
    }

    "C4 reads explicit Markdown imports across sessions without acknowledging pending changes or copying content" {
        val (campaign, path) = fresh("session-import")
        val card = UUID.randomUUID()
        val file = path.resolve("card.md")
        Files.writeString(file, raw(card))
        sources().refresh(campaign).isRight() shouldBe true
        val sessions = listOf("North", "South").map { title ->
            val created = prep().create(campaign, CreateSession(title, "")).getOrNull()!!
            service().add(campaign, created.id, request(campaign, created)).getOrNull()!!.session
        }
        val before = counts(campaign)
        val moved = Files.move(file, path.resolve("moved.md"))
        Files.writeString(moved, raw(card, "Revised").replace("  type: npc", "  type: npc\n  quote: Return at dawn"))
        val capture = sources().refresh(campaign).getOrNull()!!.capture!!
        fun location() = jdbc().queryForObject("SELECT path FROM writing.source_association WHERE campaign=? AND card=?",
            String::class.java, campaign, card)
        sessions.forEach { session ->
            val fields = service().current(campaign, session.id).getOrNull()!!.cards.getValue(card).fields
            fields.title shouldBe "Original"
            fields.quote shouldBe ""
        }
        location() shouldBe "card.md"
        val entry = library().list(campaign).getOrNull()!!.entries.single()
        location() shouldBe "moved.md"
        val pin = MarkdownSelection(capture, "moved.md", card, entry.draft!!, entry.revision!!, "MARKDOWN_CHANGED")
        val saved = library().updateMarkdown(campaign, MarkdownBatch(listOf(pin))).getOrNull()!!.outcomes.single().saved!!
        sessions.forEach { session ->
            val content = service().current(campaign, session.id).getOrNull()!!
            content.members.single().id shouldBe session.items.single().id
            content.cards.getValue(card).fields.quote shouldBe "Return at dawn"
            content.cards.getValue(card).revision shouldBe saved.revision
            content.revision shouldBe session.revision
            prep().open(campaign, session.id).getOrNull()!!.items.single().title shouldBe "Revised"
        }
        counts(campaign) shouldBe before
    }

    "C7 reviews independent identities and pins both revisions before joining without losing evidence" {
        val (campaign, path) = fresh("c7-review")
        val key = UUID.randomUUID()
        Files.writeString(path.resolve("card.md"), raw(key))
        sources().refresh(campaign).isRight() shouldBe true
        val s = prep().create(campaign, CreateSession("Review", "")).getOrNull()!!
        val original = service().add(campaign, s.id, request(campaign, s)).getOrNull()!!.session
        val archive = prep().export(campaign, ExportSessions(listOf(s.id))).getOrNull()!!
        val imported = prep().import(campaign, archive).getOrNull()!!.sessions.single()
        val (other, _) = fresh("c7-independent")
        val foreign = prep().import(other, archive).getOrNull()!!.sessions.single()
        service().current(other, foreign.id).getOrNull()!!.members.single().candidate shouldBe null
        val before = service().current(campaign, imported.id).getOrNull()!!.members.single()
        val candidate = before.candidate!!
        val pin = AddDraft(imported.revision, candidate.draft, candidate.revision)
        prep().link(campaign, imported.id, before.id, pin.copy(revision = 100)).isLeft() shouldBe true
        prep().link(campaign, imported.id, before.id, pin.copy(draftRevision = 100)).isLeft() shouldBe true
        prep().link(campaign, imported.id, before.id, pin.copy(draft = UUID.randomUUID())).isLeft() shouldBe true
        val after = prep().link(campaign, imported.id, before.id, pin).getOrNull()!!
        after.items.single() shouldBe before.retained
        after.revision shouldBe imported.revision + 1
        val member = service().current(campaign, imported.id).getOrNull()!!.members.single()
        member.state shouldBe MemberContent.CURRENT
        member.card shouldBe key
        member.candidate shouldBe null
        prep().link(campaign, imported.id, before.id, pin.copy(revision = after.revision)).isLeft() shouldBe true
        prep().export(campaign, ExportSessions(listOf(imported.id))).getOrNull()!!.version shouldBe 15
        prep().open(campaign, original.id).getOrNull() shouldBe original
    }

    "C4 retains detached archives and unavailable members without guessing by title or path" {
        val (campaign, path) = fresh("retained-members")
        val card = UUID.randomUUID()
        Files.writeString(path.resolve("card.md"), raw(card))
        sources().refresh(campaign).isRight() shouldBe true
        val created = prep().create(campaign, CreateSession("Original", "")).getOrNull()!!
        val added = service().add(campaign, created.id, request(campaign, created)).getOrNull()!!.session
        val original = added.items.single()
        val archive = prep().export(campaign, ExportSessions(listOf(created.id))).getOrNull()!!
        val imported = prep().import(campaign, archive).getOrNull()!!.sessions.single()
        val retained = service().current(campaign, imported.id).getOrNull()!!
        retained.members.single().state shouldBe MemberContent.RETAINED
        retained.members.single().retained!!.markdown shouldBe original.markdown
        retained.cards.isEmpty() shouldBe true
        val (other, _) = fresh("other-members")
        service().current(other, added.id).leftOrNull()!!.code shouldBe "preparation.not-found"
        val origin = original.provenance.authored!!
        writing().delete(campaign, origin.draft, origin.revision).leftOrNull()!!.code shouldBe "preparation.confirm-change"
        // Simulate damaged evidence without using the protected production deletion command.
        jdbc().update("UPDATE preparation.item SET library_card = ? WHERE id = ?", UUID.randomUUID(), original.id)
        val missing = service().current(campaign, added.id).getOrNull()!!
        missing.members.single().state shouldBe MemberContent.UNRESOLVED
        missing.members.single().retained!!.id shouldBe original.id
        missing.cards.isEmpty() shouldBe true
    }

    "concurrent whole-card Add retries create one Draft and item, reuse across sessions and retain explicit duplicate choices" {
        val (campaign, path) = fresh("concurrent")
        val card = UUID.randomUUID()
        Files.writeString(path.resolve("card.md"), raw(card))
        sources().refresh(campaign).isRight() shouldBe true
        val session = prep().create(campaign, CreateSession("One", "")).getOrNull()!!
        val command = request(campaign, session)
        service().list(campaign, session.id, "body", SourceFilter(types = setOf("npc"), tags = setOf("HARBOUR"))).getOrNull()!!.entries.single().state shouldBe SessionCardState.READY
        val pool = Executors.newFixedThreadPool(4)
        val results = try { (1..4).map { pool.submit<LibraryAddResult> { service().add(campaign, session.id, command).getOrNull()!! } }.map { it.get(30, TimeUnit.SECONDS) } } finally { pool.shutdownNow() }
        results.count { it.added } shouldBe 1
        results.map { it.items.single() }.distinct().size shouldBe 1
        counts(campaign) shouldBe listOf(1L, 1L, 0L, 1L)
        val frozen = prep().open(campaign, session.id).getOrNull()!!
        frozen.revision shouldBe 1
        frozen.items.single().provenance.authored!!.card shouldBe card
        service().list(campaign, session.id).getOrNull()!!.entries.single().state shouldBe SessionCardState.ALREADY_PREPARED
        val second = prep().create(campaign, CreateSession("Two", "")).getOrNull()!!
        val added = service().add(campaign, second.id, request(campaign, second)).getOrNull()!!
        added.session.items.single().provenance.authored!!.draft shouldBe frozen.items.single().provenance.authored!!.draft
        counts(campaign) shouldBe listOf(1L, 1L, 0L, 2L)
        val draft = writing().open(campaign, library().list(campaign).getOrNull()!!.entries.single().draft!!).getOrNull()!!
        val duplicate = prep().addHistoricalDraft(context!!, campaign, session.id, AddDraft(frozen.revision, draft.id, draft.revision)).getOrNull()!!
        val before = counts(campaign)
        val retry = service().add(campaign, session.id, command).getOrNull()!!
        retry.added shouldBe false
        retry.session shouldBe duplicate
        retry.items shouldBe duplicate.items.map { it.id }
        service().list(campaign, session.id).getOrNull()!!.entries.single().matches.map { it.item } shouldBe retry.items
        counts(campaign) shouldBe before
        Files.readString(path.resolve("card.md")) shouldBe raw(card)
    }

    "section captures do not satisfy whole-card membership and foreign imported identity never binds to a local card" {
        val (campaign, path) = fresh("sections")
        val card = UUID.randomUUID()
        Files.writeString(path.resolve("card.md"), raw(card))
        val capture = sources().refresh(campaign).getOrNull()!!.capture!!
        val section = sources().document(campaign, capture, "card.md").getOrNull()!!.sections.last().id
        var session = prep().create(campaign, CreateSession("Sections", "")).getOrNull()!!
        session = prep().addHistoricalSource(context!!, campaign, session.id, HistoricalSource(session.revision, capture, "card.md", section)).getOrNull()!!
        service().list(campaign, session.id).getOrNull()!!.entries.single().matches shouldBe emptyList()
        val added = service().add(campaign, session.id, request(campaign, session)).getOrNull()!!
        added.added shouldBe true
        added.session.items.size shouldBe 2
        val (other, otherPath) = fresh("foreign")
        Files.writeString(otherPath.resolve("card.md"), raw(card, "Independent campaign")); sources().refresh(other).isRight() shouldBe true
        val archive = prep().export(campaign, ExportSessions(listOf(session.id))).getOrNull()!!
        val imported = prep().import(other, archive).getOrNull()!!.sessions.single().id
        val restored = prep().open(other, imported).getOrNull()!!
        service().list(other, imported).getOrNull()!!.entries.single().matches shouldBe emptyList()
        service().add(other, imported, request(other, restored)).getOrNull()!!.session.items.size shouldBe 3
        // Historical captures require review even when the exact UUID is known.
        var legacy = prep().create(campaign, CreateSession("Legacy whole", "")).getOrNull()!!
        legacy = prep().addHistoricalSource(context!!, campaign, legacy.id, HistoricalSource(0, capture, "card.md", null)).getOrNull()!!
        val item = legacy.items.single()
        service().list(campaign, legacy.id).getOrNull()!!.entries.single().matches shouldBe emptyList()
        val match = service().current(campaign, legacy.id).getOrNull()!!.members.single().candidate!!
        val joined = prep().link(campaign, legacy.id, item.id, AddDraft(legacy.revision, match.draft, match.revision)).getOrNull()!!
        joined.items.single() shouldBe item
        service().add(campaign, legacy.id, request(campaign, joined)).getOrNull()!!.added shouldBe false
    }

    "incomplete, conflicting and stale additions reject without any partial writes" {
        val (campaign, path) = fresh("reject")
        Files.writeString(path.resolve("legacy.md"), "# Untyped\nEditable later")
        sources().refresh(campaign).isRight() shouldBe true
        val session = prep().create(campaign, CreateSession("Rejected", "")).getOrNull()!!
        val incomplete = request(campaign, session)
        service().add(campaign, session.id, incomplete).isLeft() shouldBe true
        counts(campaign) shouldBe listOf(0L, 0L, 0L, 0L)
        val card = UUID.randomUUID()
        Files.writeString(path.resolve("legacy.md"), raw(card))
        sources().refresh(campaign).isRight() shouldBe true
        val sourceCommand = request(campaign, session)
        service().add(campaign, session.id, incomplete).leftOrNull()!!.code shouldBe "sources.capture-replaced"
        service().add(campaign, session.id, sourceCommand.copy(revision = 99)).leftOrNull()!!.code shouldBe "preparation.stale-revision"
        counts(campaign) shouldBe listOf(0L, 0L, 0L, 0L)
        val draft = library().editSource(campaign, EditLibrarySource(sourceCommand.capture!!, "legacy.md")).getOrNull()!!
        service().add(campaign, session.id, sourceCommand).leftOrNull()!!.code shouldBe "writing.stale-revision"
        val saved = writing().save(campaign, draft.id, SaveDraft(draft.revision, draft.fields.copy(title = "Saved"))).getOrNull()!!
        service().add(campaign, session.id, sourceCommand.copy(draft = draft.id, draftRevision = draft.revision)).leftOrNull()!!.code shouldBe "writing.stale-revision"
        val expected = request(campaign, session)
        writing().delete(campaign, saved.id, saved.revision).isRight() shouldBe true
        val replacement = library().editSource(campaign, EditLibrarySource(sourceCommand.capture, "legacy.md")).getOrNull()!!
        val equalRevision = writing().save(campaign, replacement.id, SaveDraft(replacement.revision, replacement.fields.copy(title = "Replacement"))).getOrNull()!!
        equalRevision.revision shouldBe saved.revision
        service().add(campaign, session.id, expected).leftOrNull()!!.code shouldBe "writing.stale-revision"
        Files.writeString(path.resolve("duplicate.md"), raw(card)); sources().refresh(campaign).isRight() shouldBe true
        val conflict = request(campaign, session)
        val before = counts(campaign)
        service().add(campaign, session.id, conflict).leftOrNull()!!.code shouldBe "writing.identity-conflict"
        service().list(campaign, session.id).getOrNull()!!.entries.single().state shouldBe SessionCardState.BLOCKED
        counts(campaign) shouldBe before
        val (other, _) = fresh("isolated")
        service().add(other, session.id, conflict).leftOrNull()!!.code shouldBe "preparation.not-found"
        service().list(other, session.id).isLeft() shouldBe true
        prep().open(campaign, session.id).getOrNull() shouldBe session
    }

    "late persistence failure rolls back automatic card, association and membership together" {
        val (campaign, path) = fresh("rollback")
        Files.writeString(path.resolve("card.md"), raw(UUID.randomUUID())); sources().refresh(campaign).isRight() shouldBe true
        val session = prep().create(campaign, CreateSession("Rollback", "")).getOrNull()!!
        val c = context!!
        val store = c.getBean(SessionStore::class.java)
        val failing = object : SessionStore by store {
            override fun put(session: Session) { store.put(session); error("simulated failure after item insert") }
        }
        val campaigns = c.getBean(Campaigns::class.java)
        val tx = c.getBean(Transactions::class.java)
        val brokenPrep = PreparationService(campaigns, failing, tx,
            c.getBean(PreparationMarkdown::class.java), c.getBean(SessionDrafts::class.java), c.getBean(PreparationImageStore::class.java))
        val broken = SessionLibraryService(campaigns, library(), brokenPrep, tx)
        runCatching { broken.add(campaign, session.id, request(campaign, session)) }.isFailure shouldBe true
        counts(campaign) shouldBe listOf(0L, 0L, 0L, 0L)
        prep().open(campaign, session.id).getOrNull() shouldBe session
        val added = service().add(campaign, session.id, request(campaign, session)).getOrNull()!!
        added.added shouldBe true
        val draft = writing().open(campaign, added.session.items.single().provenance.authored!!.draft).getOrNull()!!
        writing().replaceImage(campaign, draft.id, SaveDraft(draft.revision, draft.fields.copy(body = "# New\nIllustrated update"), "replace"), ImageFixtures.png(11, 8).inputStream()).isRight() shouldBe true
        val before = counts(campaign)
        val imageCount = jdbc().queryForObject("SELECT count(*) FROM preparation.image_original WHERE owner_id=?", Long::class.java, campaign)
        val retry = service().add(campaign, session.id, request(campaign, added.session)).getOrNull()!!
        retry.added shouldBe false
        retry.session.items.single().markdown.contains("Illustrated update") shouldBe true
        counts(campaign) shouldBe before
        imageCount shouldBe 0L
    }

    "C8 new memberships follow saved text and artwork while retaining notes, item order and all Play state, with portable restart round trip" {
        val (campaign, path) = fresh("replace")
        Files.writeString(path.resolve("scene.md"), raw(UUID.randomUUID(), "Scene", "scene"))
        sources().refresh(campaign).isRight() shouldBe true
        val session = prep().create(campaign, CreateSession("Replace", "Objective")).getOrNull()!!
        var frozen = service().add(campaign, session.id, request(campaign, session)).getOrNull()!!.session
        val first = frozen.items.single()
        val d = writing().open(campaign, first.provenance.authored!!.draft).getOrNull()!!
        frozen = prep().addHistoricalDraft(context!!, campaign, session.id, AddDraft(frozen.revision, d.id, d.revision)).getOrNull()!!
        frozen = prep().save(campaign, session.id, SaveSession(frozen.revision, frozen.title, frozen.objective, "Session notes", frozen.items.map { ItemNotes(it.id, "Keep ${it.id}") })).getOrNull()!!
        frozen = prep().association(campaign, session.id, first.id, frozen.items.last().id, ChangeSceneAssociation(frozen.revision, true)).getOrNull()!!
        val old = frozen
        val initial = play().open(campaign, session.id).getOrNull()!!
        val sceneWorkspace = play().transition(campaign, session.id, TransitionScene(initial.revision, frozen.revision, first.id)).getOrNull()!!
        val w = play().create(campaign, session.id, CreatePile(sceneWorkspace.revision, "Cards")).getOrNull()!!
        val pileWorkspace = play().move(campaign, session.id, MoveCard(w.revision, frozen.items.last().id, CardLocation.pile(w.piles[0].id))).getOrNull()!!
        val workspace = play().rename(campaign, session.id, RenamePile(pileWorkspace.revision, w.piles[0].id, "Reference")).getOrNull()!!
        val edited = writing().save(campaign, d.id, SaveDraft(d.revision, d.fields.copy(title = "New scene", body = "# New\nSafe <script>evil</script>"))).getOrNull()!!
        val illustrated = writing().replaceImage(campaign, d.id, SaveDraft(edited.revision, edited.fields, "replace"), ImageFixtures.png(13, 9).inputStream()).getOrNull()!!
        val replaced = prep().open(campaign, session.id).getOrNull()!!
        replaced.revision shouldBe old.revision
        service().list(campaign, session.id).getOrNull()!!.entries.single().state shouldBe SessionCardState.ALREADY_PREPARED
        replaced.items.map { it.id } shouldBe old.items.map { it.id }
        replaced.items.map { it.notes } shouldBe old.items.map { it.notes }
        replaced.sceneLinks shouldBe old.sceneLinks
        replaced.notes shouldBe old.notes
        replaced.objective shouldBe old.objective
        replaced.items.last() shouldBe old.items.last()
        replaced.items.first().provenance.authored!!.revision shouldBe illustrated.revision
        replaced.items.first().image shouldBe illustrated.image
        play().open(campaign, session.id).getOrNull() shouldBe workspace
        prep().view(campaign, session.id).getOrNull()!!.items.first().source.html.contains("<script>") shouldBe false
        val archiveService = context!!.getBean(PortableSessionService::class.java)
        val zip = archiveService.export(campaign, ExportSessions(listOf(session.id))).getOrNull()!!.use { it.input().use { source -> source.readBytes() } }
        val imported = archiveService.import(campaign, zip.inputStream()).getOrNull()!!.sessions.single().id
        val restored = prep().open(campaign, imported).getOrNull()!!
        restored.items.first().provenance shouldBe replaced.items.first().provenance
        restored.items.first().image shouldBe replaced.items.first().image
        restored.items.map { it.notes } shouldBe replaced.items.map { it.notes }
        restored.sceneLinks shouldBe listOf(SceneAssociation(restored.items.first().id, restored.items.last().id))
        val restoredPlay = play().open(campaign, imported).getOrNull()!!
        restoredPlay.used shouldBe emptyList()
        restoredPlay.activeSceneItemId shouldBe restored.items.first().id
        restoredPlay.sessionCards shouldBe emptyList()
        restoredPlay.piles[0].items shouldBe listOf(restored.items.last().id)
        restoredPlay.piles[0].cover shouldBe restored.items.last().id
        restoredPlay.piles[0].name shouldBe "Reference"
        val commandType = SaveDraft(illustrated.revision, illustrated.fields.copy(type = "npc"))
        val impact = writing().save(campaign, d.id, commandType).leftOrNull() as Failure.Conflict
        val differentType = writing().save(campaign, d.id, commandType.copy(confirmation = impact.confirmation)).getOrNull()!!
        val cleared = prep().open(campaign, session.id).getOrNull()!!
        cleared.revision shouldBe replaced.revision + 1
        cleared.sceneLinks.isEmpty() shouldBe true
        val reconciled = workspace.copy(revision = workspace.revision + 1, activeSceneItemId = null, sessionCards = listOf(first.id))
        differentType.fields.type shouldBe "npc"
        prep().open(campaign, session.id).getOrNull() shouldBe cleared
        play().open(campaign, session.id).getOrNull() shouldBe reconciled
        context!!.close(); context = start()
        val current = service().current(campaign, session.id).getOrNull()!!
        current.cards.getValue(d.card).revision shouldBe differentType.revision
        current.members.map { it.id } shouldBe replaced.items.map { it.id }
        service().current(campaign, imported).getOrNull()!!.members.all { it.state == MemberContent.RETAINED } shouldBe true
        prep().open(campaign, session.id).getOrNull() shouldBe cleared
        prep().open(campaign, imported).getOrNull() shouldBe restored
        play().open(campaign, session.id).getOrNull() shouldBe reconciled
    }

    "live links refresh both directions when a target changes" {
        val (campaign, _) = fresh("links")
        val target = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        val b = writing().save(campaign, target.id, SaveDraft(0, target.fields.copy(title = "B", path = "b.md", body = "# B\nOld target"))).getOrNull()!!
        val origin = writing().create(campaign, CreateDraft("scene", false)).getOrNull()!!
        val a = writing().save(campaign, origin.id, SaveDraft(0, origin.fields.copy(title = "A", path = "a.md", body = "# A\n[B](b.md#b)"))).getOrNull()!!
        var s = prep().create(campaign, CreateSession("Links", "")).getOrNull()!!
        s = service().add(campaign, s.id, request(campaign, s, "card:${b.card}")).getOrNull()!!.session
        s = service().add(campaign, s.id, request(campaign, s, "card:${a.card}")).getOrNull()!!.session
        val bItem = s.items.first().id
        val aItem = s.items.last().id
        prep().view(campaign, s.id).getOrNull()!!.items.last().source.links.single().target shouldBe "@$bItem#b"
        val b2 = writing().save(campaign, b.id, SaveDraft(b.revision, b.fields.copy(body = "# B\nNew target\n[A](a.md#a)"))).getOrNull()!!
        s = prep().open(campaign, s.id).getOrNull()!!
        val view = prep().view(campaign, s.id).getOrNull()!!
        view.items.last().source.links.single().target shouldBe "@$bItem#b"
        view.items.first().source.links.single().target shouldBe "@$aItem#a"
        s.items.first().provenance.authored!!.revision shouldBe b2.revision
        val manifest = context!!.getBean(PortableSessionService::class.java).manifest(campaign, ExportSessions(listOf(s.id))).getOrNull()!!
        manifest.version shouldBe 15
        manifest.workspaces.single().workspace shouldBe null
        val archiveService = context!!.getBean(PortableSessionService::class.java)
        val imported = archiveService.restore(campaign, manifest).getOrNull()!!.sessions.single().id
        val items = prep().open(campaign, imported).getOrNull()!!.items
        prep().view(campaign, imported).getOrNull()!!.items.last().source.links.single().target shouldBe "@${items.first().id}#b"
        prep().view(campaign, imported).getOrNull()!!.items.first().source.links.single().target shouldBe "@${items.last().id}#a"
    }

    "C8 status is passive Markdown metadata across association save and export" {
        val (campaign, path) = fresh("c8-metadata")
        val key = UUID.randomUUID()
        Files.writeString(path.resolve("card.md"), raw(key).replace("status: current", "status: superseded"))
        val capture = sources().refresh(campaign).getOrNull()!!.capture!!
        val card = library().editSource(campaign, EditLibrarySource(capture, "card.md")).getOrNull()!!
        card.fields.status shouldBe "superseded"
        val saved = writing().save(campaign, card.id, SaveDraft(card.revision,
            card.fields.copy(title = "Visible", status = "draft"))).getOrNull()!!
        saved.fields.status shouldBe "superseded"
        val report = context!!.getBean(workbench.writing.application.WritingExportService::class.java)
            .inspect(campaign, card.id, InspectExport(saved.revision, capture)).getOrNull()!!
        context!!.getBean(Authoring::class.java).decode(report.markdown).status shouldBe "superseded"
        val s = prep().create(campaign, CreateSession("No status gate", "")).getOrNull()!!
        service().add(campaign, s.id, request(campaign, s)).getOrNull()!!.added shouldBe true
    }

    "C8 adding an illustrated card stores only membership and rejects incomplete new distribution" {
        val (campaign, _) = fresh("c8")
        val created = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        val saved = writing().replaceImage(campaign, created.id, SaveDraft(0, created.fields.copy(
            title = "Guide", path = "guide.md", body = "Secret text"), "replace"), ImageFixtures.png(18, 12).inputStream()).getOrNull()!!
        val s = prep().create(campaign, CreateSession("Live", "")).getOrNull()!!
        val member = service().add(campaign, s.id, request(campaign, s)).getOrNull()!!.items.single()
        counts(campaign) shouldBe listOf(1L, 0L, 0L, 1L)
        jdbc().queryForObject("SELECT count(*) FROM preparation.item WHERE id=? AND library_card=? AND origin_kind='library' AND markdown='' AND authored_origin IS NULL AND captured_source IS NULL AND image IS NULL", Long::class.java, member, created.card) shouldBe 1L
        jdbc().queryForObject("SELECT count(*) FROM preparation.image_original WHERE owner_id=?", Long::class.java, campaign) shouldBe 0L
        val cards = context!!.getBean(PreparedCards::class.java)
        cards.card(campaign, s.id, member).getOrNull()!!.artwork!!.metadata shouldBe saved.image
        val update = writing().save(campaign, created.id, SaveDraft(saved.revision, saved.fields.copy(quote = "Current"))).getOrNull()!!
        cards.card(campaign, s.id, member).getOrNull()!!.visible.quote shouldBe "Current"
        writing().save(campaign, created.id, SaveDraft(update.revision, update.fields.copy(title = ""))).isRight() shouldBe true
        cards.card(campaign, s.id, member).isLeft() shouldBe true
        service().add(campaign, s.id, request(campaign, s)).getOrNull()!!.items shouldBe listOf(member)
    }

    "C9 uses saved fields and both image identities to compare frozen copies through restart" {
        val (campaign, _) = fresh("c9-copy-status")
        val created = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        val original = created.fields.copy(title = "Guide", path = "guide.md", body = "Secret text")
        val front = ImageFixtures.png(18, 12)
        val details = ImageFixtures.png(24, 16)
        var saved = writing().replaceImage(campaign, created.id, SaveDraft(0, original, "replace"), front.inputStream()).getOrNull()!!
        saved = writing().replaceImage(campaign, created.id, SaveDraft(saved.revision, original,
            detailsImageAction = "replace"), details.inputStream(), details = true).getOrNull()!!
        val session = prep().create(campaign, CreateSession("Live", "")).getOrNull()!!
        val addition = service().add(campaign, session.id, request(campaign, session)).getOrNull()!!
        val member = addition.items.single()
        fun distribution() = context!!.getBean(DistributionService::class.java)
        fun picker() = distribution().picker(campaign, session.id).getOrNull()!!.items.single()
        fun status() = picker().recipients.single().copies.single().status
        fun save(fields: DraftFields) {
            saved = writing().save(campaign, created.id, SaveDraft(saved.revision, fields)).getOrNull()!!
        }
        val preview = distribution().preview(campaign, PreviewSharedCard(session.id, member)).getOrNull()!!
        picker().visible shouldBe preview.visible
        picker().artwork shouldBe saved.image!!.hash
        picker().detailsImage shouldBe saved.detailsImage!!.hash
        val command = DistributeCard(UUID.randomUUID(), session.id, member, preview.fingerprint, SharingMode.INVENTORY, null)
        val copy = distribution().distribute(campaign, command).getOrNull()!!
        status() shouldBe SharedCopyStatus.CURRENT

        save(original.copy(path = "renamed.md", body = "Another private body"))
        status() shouldBe SharedCopyStatus.CURRENT
        for (fields in listOf(
            original.copy(title = "Renamed guide"), original.copy(type = "item"),
            original.copy(summary = "Updated summary"), original.copy(tags = listOf("Harbour")),
            original.copy(backText = "Updated back"), original.copy(quote = "Updated quote"),
            original.copy(stats = DraftStats(hp = "12"))
        )) {
            save(fields)
            status() shouldBe SharedCopyStatus.OUTDATED
            picker().outdated shouldBe 1
        }
        save(original)
        status() shouldBe SharedCopyStatus.CURRENT
        for (replaceDetails in listOf(false, true)) {
            val changed = ImageFixtures.png(32, 16)
            fun replace(image: ByteArray) {
                val save = if (replaceDetails) SaveDraft(saved.revision, original, detailsImageAction = "replace")
                    else SaveDraft(saved.revision, original, "replace")
                saved = writing().replaceImage(campaign, created.id, save, image.inputStream(), replaceDetails).getOrNull()!!
            }
            replace(changed)
            status() shouldBe SharedCopyStatus.OUTDATED
            distribution().distribute(campaign, command.copy(operation = UUID.randomUUID())).leftOrNull()!!.code shouldBe "sharing.preview-changed"
            replace(if (replaceDetails) details else front)
            status() shouldBe SharedCopyStatus.CURRENT
        }

        // Recreate predecessor provenance that recorded the authored origin but no explicit Library association.
        jdbc().update("UPDATE sharing.card_content SET provenance=provenance - 'libraryCard' WHERE campaign=? AND id=?", campaign, copy.id)
        status() shouldBe SharedCopyStatus.CURRENT
        jdbc().update("UPDATE sharing.distribution SET parameters=parameters - 'fingerprint' WHERE campaign=? AND operation=?",
            campaign, command.operation)
        status() shouldBe SharedCopyStatus.UNKNOWN
        picker().total shouldBe 1
        picker().outdated shouldBe 0
        jdbc().update("UPDATE sharing.distribution SET parameters=jsonb_set(parameters,'{fingerprint}',to_jsonb(?::text)) WHERE campaign=? AND operation=?",
            command.fingerprint, campaign, command.operation)
        jdbc().update("UPDATE sharing.card_content SET provenance=jsonb_set(provenance,'{draft}',to_jsonb(?::text)) WHERE campaign=? AND id=?",
            UUID.randomUUID().toString(), campaign, copy.id)
        picker().total shouldBe 0
        jdbc().update("UPDATE sharing.card_content SET provenance=jsonb_set(provenance,'{draft}',to_jsonb(?::text)) WHERE campaign=? AND id=?",
            created.id.toString(), campaign, copy.id)

        val sameTitle = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        writing().save(campaign, sameTitle.id, SaveDraft(0, original.copy(path = "other-guide.md"))).isRight() shouldBe true
        val otherSession = prep().create(campaign, CreateSession("Different logical card", "")).getOrNull()!!
        val otherKey = library().list(campaign).getOrNull()!!.entries.single { it.draft == sameTitle.id }.key
        service().add(campaign, otherSession.id, request(campaign, otherSession, otherKey)).isRight() shouldBe true
        distribution().picker(campaign, otherSession.id).getOrNull()!!.items.single().total shouldBe 0

        val (otherCampaign, _) = fresh("c9-foreign")
        context!!.getBean(SharedCardStore::class.java).activeCopies(otherCampaign, setOf(created.card)) shouldBe emptyList()
        distribution().picker(otherCampaign, session.id).isLeft() shouldBe true
        context!!.close()
        context = start()
        status() shouldBe SharedCopyStatus.CURRENT
        val current = addition.session
        prep().save(campaign, current.id, SaveSession(current.revision, current.title, current.objective, current.notes, emptyList()))
            .isRight() shouldBe true
        distribution().distribute(campaign, command.copy(operation = UUID.randomUUID())).isLeft() shouldBe true
        distribution().distribute(campaign, command).getOrNull()!!.id shouldBe copy.id
    }

    "SCP-R6: copy updates recheck the full selection and preserve distribution, placement and disclosure" {
        val (campaign, _) = fresh("c10-copy-updates")
        val created = writing().create(campaign, CreateDraft("npc", false)).getOrNull()!!
        val original = created.fields.copy(title = "Guide", path = "guide.md", backText = "PRIVATE_BACK",
            summary = "PRIVATE_SUMMARY", tags = listOf("PRIVATE_TAG"), stats = DraftStats(hp = "46"))
        var saved = created
        fun replace(details: Boolean, width: Int) {
            val command = if (details) SaveDraft(saved.revision, saved.fields, detailsImageAction = "replace")
                else SaveDraft(saved.revision, saved.fields, "replace")
            saved = writing().replaceImage(campaign, saved.id, command, ImageFixtures.png(width, 12).inputStream(), details).getOrNull()!!
        }
        fun save(fields: DraftFields) {
            saved = writing().save(campaign, saved.id, SaveDraft(saved.revision, fields)).getOrNull()!!
        }
        save(original)
        replace(false, 18)
        replace(true, 24)
        val session = prep().create(campaign, CreateSession("Live", "")).getOrNull()!!
        val addition = service().add(campaign, session.id, request(campaign, session)).getOrNull()!!
        val member = addition.items.single()
        val distribution = context!!.getBean(DistributionService::class.java)
        val sharing = context!!.getBean(SharingService::class.java)
        val lifecycle = context!!.getBean(CardLifecycleService::class.java)
        val updates = context!!.getBean(CopyUpdateService::class.java)
        val playerCards = context!!.getBean(PlayerCards::class.java)
        val players = listOf("Mira", "Finn").map { sharing.add(campaign, AddCampaignPlayer(it)).getOrNull()!! }
        val invite = sharing.invite(campaign, players.first().id).getOrNull()!!
        val credential = sharing.redeem(campaign, invite.token).getOrNull()!!.credential
        val groupPile = context!!.getBean(OrganizationService::class.java)
            .organizeGroup(campaign, OrganizeCollection("CREATE", name = "Clues")).getOrNull()!!.piles.single()
        val preview = distribution.preview(campaign, PreviewSharedCard(session.id, member)).getOrNull()!!
        fun send(recipient: UUID? = null, back: Boolean = false, stats: Boolean = false, pile: UUID? = null): Pair<DistributeCard, SharedCardData> {
            val command = DistributeCard(UUID.randomUUID(), session.id, member, preview.fingerprint, SharingMode.INVENTORY,
                recipient, pile = pile, revealBack = back, revealStats = stats)
            return command to distribution.distribute(campaign, command).getOrNull()!!
        }
        val (originalCommand, group) = send(pile = groupPile.id)
        val (_, personal) = send(players.first().id, back = true, stats = true)
        val (_, third) = send(players.last().id, back = true)
        val (_, terminal) = send()
        val (_, unproven) = send()
        // A claimed legacy origin requires corroborating Writing draft identity.
        jdbc().update("UPDATE sharing.card_content SET provenance = jsonb_set(provenance - 'libraryCard', '{draft}', to_jsonb(?::text)) WHERE campaign=? AND id=?",
            UUID.randomUUID().toString(), campaign, unproven.id)
        updates.review(campaign, unproven.id).isLeft() shouldBe true
        fun snapshots() = jdbc().queryForList("SELECT id,content FROM sharing.shared_card WHERE campaign=? ORDER BY id", campaign)
        fun placement() = jdbc().queryForList("SELECT id,recipient,state,mode,position,pile,back_revealed FROM sharing.shared_card WHERE campaign=? ORDER BY id", campaign)
        fun history() = jdbc().queryForList("SELECT * FROM sharing.card_event WHERE campaign=? ORDER BY id", campaign)
        fun stored(id: UUID) = context!!.getBean(SharedCardStore::class.java).retained(campaign, id)!!.card
        fun review() = updates.review(campaign, group.id).getOrNull()!!
        fun command(review: SharedCopyReview, selected: Set<UUID> = review.copies.map { it.card.id }.toSet()) =
            ConfirmSharedCopyUpdate(UUID.randomUUID(), review.logicalCard, review.copies.filter { it.card.id in selected }
                .associate { it.card.id.toString() to it.stamp })
        val originalMembership = addition.session
        lifecycle.removeByDm(campaign, terminal.id).isRight() shouldBe true
        distribution.destinationTotals(campaign).getOrNull()!!.destinations.single { it.recipient == null }.total shouldBe 2L
        // Simulate the persisted result of a pre-C11 restore.
        jdbc().update("UPDATE sharing.shared_card SET state='ACTIVE' WHERE campaign=? AND id=?", campaign, terminal.id)
        jdbc().update("""INSERT INTO sharing.card_event(campaign,card,kind,recipient,occurred_at)
            SELECT campaign,id,'RESTORED',recipient,now() FROM sharing.shared_card WHERE campaign=? AND id=?""", campaign, terminal.id)
        distribution.collection(campaign, null).getOrNull()!!.cards.any { it.id == terminal.id } shouldBe true
        distribution.destinationTotals(campaign).getOrNull()!!.destinations.associate { it.recipient to it.total } shouldBe
            mapOf(null to 3L, players.first().id to 1L, players.last().id to 1L)

        save(original.copy(quote = "First update", stats = DraftStats(hp = "56")))
        distribution.picker(campaign, session.id).getOrNull()!!.items.single().total shouldBe 3
        val staleSource = command(review())
        save(saved.fields.copy(quote = "Second update"))
        val beforeStaleSource = snapshots()
        updates.confirm(campaign, staleSource).isLeft() shouldBe true
        snapshots() shouldBe beforeStaleSource

        val staleDisclosure = command(review())
        lifecycle.revealStats(campaign, third.id).isRight() shouldBe true
        updates.confirm(campaign, staleDisclosure).isLeft() shouldBe true
        snapshots() shouldBe beforeStaleSource

        val staleRecipient = command(review())
        lifecycle.transfer(campaign, personal.id, TransferSharedCard(players.last().id)).isRight() shouldBe true
        lifecycle.transfer(campaign, personal.id, TransferSharedCard(players.first().id)).isRight() shouldBe true
        updates.confirm(campaign, staleRecipient).isLeft() shouldBe true
        snapshots() shouldBe beforeStaleSource

        val staleRemoval = command(review())
        lifecycle.removeByDm(campaign, third.id).isRight() shouldBe true
        updates.confirm(campaign, staleRemoval).isLeft() shouldBe true
        snapshots() shouldBe beforeStaleSource

        val beforePlacement = placement()
        val beforeHistory = history()
        val previewed = review()
        previewed.copies.map { it.card.id }.toSet() shouldBe setOf(group.id, personal.id)
        previewed.copies.single { it.card.id == group.id }.card.visible.backText shouldBe ""
        previewed.copies.single { it.card.id == personal.id }.card.visible.stats!!.hp shouldBe "56"
        prep().save(campaign, session.id, SaveSession(originalMembership.revision, originalMembership.title,
            originalMembership.objective, originalMembership.notes, emptyList())).isRight() shouldBe true
        val selective = command(previewed, setOf(personal.id))
        updates.confirm(campaign, selective).isRight() shouldBe true
        stored(group.id) shouldBe group
        stored(personal.id).visible.stats!!.hp shouldBe "56"
        val afterSelective = snapshots()
        updates.confirm(campaign, selective).isRight() shouldBe true
        snapshots() shouldBe afterSelective
        updates.confirm(campaign, selective.copy(copies = selective.copies + (group.id.toString() to "different"))).isLeft() shouldBe true

        replace(true, 32)
        val bulk = command(review())
        val pool = Executors.newFixedThreadPool(2)
        try {
            val attempts = List(2) { pool.submit<Boolean> { updates.confirm(campaign, bulk).isRight() } }
            attempts.map { it.get(10, TimeUnit.SECONDS) } shouldBe listOf(true, true)
        } finally {
            pool.shutdownNow()
        }
        placement() shouldBe beforePlacement
        history() shouldBe beforeHistory
        review().copies shouldBe emptyList()
        stored(group.id).artworkKey shouldBe group.artworkKey
        (stored(group.id).detailsImageKey != group.detailsImageKey) shouldBe true
        val updatedDetails = playerCards.detailsImage(campaign, credential, group.id).getOrNull()!!.content.sha256
        updatedDetails shouldBe stored(group.id).detailsImageKey
        replace(false, 38)
        updates.confirm(campaign, command(review())).isRight() shouldBe true
        (stored(group.id).artworkKey != group.artworkKey) shouldBe true
        stored(group.id).detailsImageKey shouldBe updatedDetails
        stored(terminal.id) shouldBe terminal
        stored(unproven.id) shouldBe unproven
        distribution.distribute(campaign, originalCommand).getOrNull()!!.id shouldBe group.id

        fun withhold(value: Any) {
            val wire = context!!.getBean(ObjectMapper::class.java).writeValueAsString(value)
            listOf("PRIVATE_BACK", "PRIVATE_TAG", "statsRevealed", "PRIVATE_STATS").forEach {
                wire.contains(it) shouldBe false
            }
        }
        withhold(playerCards.collections(campaign, credential).getOrNull()!!.group.cards.single { it.id == group.id })
        withhold(playerCards.layout(campaign, credential, group.id).getOrNull()!!)
        save(saved.fields.copy(stats = null))
        updates.confirm(campaign, command(review())).isRight() shouldBe true
        stored(personal.id).statsRevealed shouldBe false
        save(saved.fields.copy(stats = DraftStats(hp = "PRIVATE_STATS")))
        val reintroduced = review()
        reintroduced.copies.all { it.card.visible.stats == null } shouldBe true
        updates.confirm(campaign, command(reintroduced)).isRight() shouldBe true
        val mine = playerCards.collections(campaign, credential).getOrNull()!!.mine.cards.single { it.id == personal.id }
        mine.visible.stats shouldBe null
        val personalLayout = context!!.getBean(ObjectMapper::class.java)
            .writeValueAsString(playerCards.layout(campaign, credential, personal.id).getOrNull()!!)
        personalLayout.contains("PRIVATE_STATS") shouldBe false
        withhold(lifecycle.claim(campaign, credential, group.id).getOrNull()!!)
        withhold(lifecycle.remove(campaign, credential, group.id).getOrNull()!!)
        lifecycle.revealStats(campaign, personal.id).isRight() shouldBe true
        playerCards.collections(campaign, credential).getOrNull()!!.mine.cards.single { it.id == personal.id }.visible.stats!!.hp shouldBe "PRIVATE_STATS"
    }

    "HTTP contracts expose destination status, bounded commands, retired replacement and actionable errors" {
        val (campaign, path) = fresh("http")
        Files.writeString(path.resolve("card.md"), raw(UUID.randomUUID())); sources().refresh(campaign).isRight() shouldBe true
        val s = prep().create(campaign, CreateSession("HTTP", "")).getOrNull()!!
        val port = (context as WebServerApplicationContext).webServer!!.port
        val mapper = context!!.getBean(ObjectMapper::class.java)
        val client = HttpClient.newHttpClient()
        fun http(suffix: String = "", method: String = "GET", payload: Any? = null): HttpResponse<String> {
            val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/campaigns/$campaign/sessions/${s.id}/library$suffix"))
                .header("Content-Type", "application/json")
            builder.method(method, payload?.let { HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(it)) } ?: HttpRequest.BodyPublishers.noBody())
            return client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        }
        http("?query=Original&types=npc&tags=HARBOUR").statusCode() shouldBe 200
        val command = request(campaign, s)
        val added = http(method = "POST", payload = command)
        added.statusCode() shouldBe 200
        val result = mapper.readValue(added.body(), LibraryAddResult::class.java)
        result.added shouldBe true
        http(method = "POST", payload = command).statusCode() shouldBe 200
        val draft = writing().open(campaign, result.session.items.single().provenance.authored!!.draft).getOrNull()!!
        writing().save(campaign, draft.id, SaveDraft(draft.revision, draft.fields.copy(title = "New"))).isRight() shouldBe true
        val current = mapper.readValue(http("/current").body(), CurrentSession::class.java)
        current.members.single().id shouldBe result.items.single()
        current.cards.getValue(draft.card).fields.title shouldBe "New"
        current.revision shouldBe result.session.revision
        (http("/${result.items.single()}", "PUT", request(campaign, result.session)).statusCode() in setOf(404, 405)) shouldBe true
        (http("/${result.items.single()}", "PUT", command).statusCode() in setOf(404, 405)) shouldBe true
        http(method = "POST", payload = mapOf("key" to command.key)).statusCode() shouldBe 400
        http(method = "POST", payload = mapOf("key" to "x".repeat(65537))).statusCode() shouldBe 400
        http(method = "POST", payload = command.copy(capture = UUID.randomUUID())).statusCode() shouldBe 409
        val schema = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port/v3/api-docs")).GET().build(), HttpResponse.BodyHandlers.ofString())
        schema.body().contains("replacePreparedLibraryCard") shouldBe false
        listOf("listSessionLibraryCards", "addSessionLibraryCard").all { it in schema.body() } shouldBe true
    }
})
