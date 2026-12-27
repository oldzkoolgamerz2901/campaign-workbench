package workbench

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.web.server.context.WebServerApplicationContext
import tools.jackson.databind.ObjectMapper
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.postgresql.PostgreSQLContainer
import workbench.campaigns.api.RegisterCampaign
import workbench.campaigns.application.CampaignService
import workbench.writing.api.*
import workbench.writing.application.WritingService
import workbench.writing.application.DraftStore
import workbench.writing.application.EnemyCatalogue
import workbench.platform.api.Transactions
import workbench.platform.api.Failure
import arrow.core.Either
import java.nio.file.Files
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID

class WritingIntegrationTest : StringSpec({
    val database = PostgreSQLContainer("postgres:${System.getProperty("workbench.postgres.version")}")
    var context: ConfigurableApplicationContext? = null
    val root = Files.createTempDirectory("writing-first")
    val other = Files.createTempDirectory("writing-other")
    fun start() = SpringApplicationBuilder(CampaignWorkbenchApplication::class.java).run("--server.port=0", "--spring.datasource.url=${database.jdbcUrl}", "--spring.datasource.username=${database.username}", "--spring.datasource.password=${database.password}")
    beforeSpec { database.start(); context = start() }
    afterSpec { context?.close(); database.stop(); root.toFile().deleteRecursively(); other.toFile().deleteRecursively() }
    "WSD-R1.1 WSD-R1.2 WSD-R2.1 WSD-R2.2 WSD-R3.1 WSD-R3.2 WSD-R7.1: durable drafts and revision guards" {
        val campaigns = context!!.getBean(CampaignService::class.java)
        val first = campaigns.register(RegisterCampaign("Writing A", root.toString())).getOrNull()!!.id
        val second = campaigns.register(RegisterCampaign("Writing B", other.toString())).getOrNull()!!.id
        val writing = context!!.getBean(WritingService::class.java)
        val draft = writing.create(first, CreateDraft("npc", true)).getOrNull()!!
        draft.fields.status shouldBe "draft"
        draft.fields.body shouldContain "## Motivation"
        (draft.id != draft.card) shouldBe true
        val fields = draft.fields.copy(title = "Captain: 'Mira'\n# literal", tags = listOf(" Harbour ", "HARBOUR"), summary = "A captain.", quote = "Stay afloat.\n<script>literal</script>", body = "# Mira\r\nExact text\r\n## Secret\r\nHidden")
        val saved = writing.save(first, draft.id, SaveDraft(0, fields)).getOrNull()!!
        saved.revision shouldBe 1
        saved.fields.quote shouldBe fields.quote
        writing.open(second, draft.id).isLeft() shouldBe true
        writing.save(second, draft.id, SaveDraft(1, fields)).isLeft() shouldBe true
        writing.preview(second, draft.id, fields).isLeft() shouldBe true
        writing.list(second).getOrNull()!!.drafts.isEmpty() shouldBe true
        writing.save(first, draft.id, SaveDraft(0, fields.copy(title = "Stale", quote = "Must not overwrite"))).leftOrNull()!!.code shouldBe "writing.stale-revision"
        val preview = writing.preview(first, draft.id, fields).getOrNull()!!.preview
        preview.classification.metadata!!.title shouldBe fields.title
        preview.classification.metadata!!.tags shouldBe listOf("harbour")
        val incomplete = writing.save(first, draft.id, SaveDraft(1, fields.copy(title = "", summary = "s".repeat(1001)))).getOrNull()!!
        writing.preview(first, draft.id, incomplete.fields).getOrNull()!!.preview.classification.issues.any { it.field == "title" } shouldBe true
        writing.save(first, draft.id, SaveDraft(2, fields.copy(body = "x".repeat(2 * 1024 * 1024 + 1)))).isLeft() shouldBe true
        writing.open(first, draft.id).getOrNull() shouldBe incomplete
        writing.save(first, draft.id, SaveDraft(2, fields.copy(quote = "x".repeat(2 * 1024 * 1024 + 1)))).isLeft() shouldBe true
        writing.open(first, draft.id).getOrNull() shouldBe incomplete
        val transactions = context!!.getBean(Transactions::class.java)
        transactions.run<DraftData> {
            writing.save(first, draft.id, SaveDraft(2, fields))
            Either.Left(Failure.Invalid("writing.test-rollback", "rollback"))
        }.isLeft() shouldBe true
        writing.open(first, draft.id).getOrNull() shouldBe incomplete
        context!!.close(); context = start()
        context!!.getBean(WritingService::class.java).open(first, draft.id).getOrNull() shouldBe incomplete
        Files.list(root).use { it.count() } shouldBe 0
    }
    "preview preserves tables and exact local anchors while disabling unsafe and unavailable targets" {
        val writing = context!!.getBean(WritingService::class.java)
        val campaign = context!!.getBean(CampaignService::class.java).list().getOrNull()!!.campaigns.first().id
        val draft = writing.create(campaign, CreateDraft("scene", false)).getOrNull()!!
        val fields = draft.fields.copy(title = "Scene", body = "# Same\n# Same\n[local](#same-1) [missing](npc.md) [unsafe](javascript:alert(1)) [external](https://example.com)\n\n![image](https://example.com/image.png)\n\n<script>bad()</script>\n\n| A | B |\n| - | - |\n| x | y |")
        val preview = writing.preview(campaign, draft.id, fields).getOrNull()!!.preview
        preview.links.first().anchor shouldBe "same-1"
        preview.links[1].unavailable shouldBe true
        preview.links[2].unavailable shouldBe true
        preview.links[3].external shouldBe "https://example.com"
        val html = preview.sections.flatMap { it.blocks }.joinToString { it.html }
        html shouldContain "<table>"
        html.contains("<script>") shouldBe false
        html.contains("<img") shouldBe false
        writing.preview(campaign, draft.id, fields.copy(body = "---\nworkbench: {}\n---\nBody")).getOrNull()!!.preview.classification.issues.any { it.code == "writing.body-envelope" } shouldBe true
        writing.preview(campaign, draft.id, fields.copy(path = "../outside.md")).getOrNull()!!.pathIssues.isNotEmpty() shouldBe true
    }
    "EN-01 EN-03 EN-06 EN-12 DM HTTP selection creates complete independent NPCs or no draft" {
        val c = context!!
        val port = (c as WebServerApplicationContext).webServer!!.port
        val campaigns = c.getBean(CampaignService::class.java)
        val campaign = campaigns.register(RegisterCampaign("Enemies", Files.createDirectory(other.resolve("enemies")).toString())).getOrNull()!!.id
        val writing = c.getBean(WritingService::class.java)
        val mapper = c.getBean(ObjectMapper::class.java)
        val path = "/api/campaigns/$campaign/drafts"
        val client = HttpClient.newHttpClient()
        fun request(url: String, create: CreateDraft? = null, status: Int = 200): String {
            val builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port$url"))
            if (create != null) builder.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(create)))
            val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
            response.statusCode() shouldBe status
            return response.body()
        }
        client.use {
            val catalogue = c.getBean(EnemyCatalogue::class.java).entries.getOrThrow()
            val listing = request("$path/enemies")
            listing.contains("\"stats\"") shouldBe false
            val choices = mapper.readValue(listing, EnemyList::class.java).enemies
            choices.size shouldBe 186
            choices shouldBe catalogue.map { EnemySummary(it.id, it.name) }
            catalogue.filter { it.name.startsWith("Merfolk ") || it.name.startsWith("Sahuagin ") }.also { aquatic ->
                aquatic.size shouldBe 5
                aquatic.forEach { entry ->
                    mapper.readValue(request("$path/enemies/${entry.id}"), DraftStats::class.java) shouldBe entry.stats
                }
            }
            val enemy = catalogue.single { it.name == "Ancient Red Dragon" }
            val lookup = "$path/enemies/${enemy.id}"
            mapper.readValue(request(lookup), DraftStats::class.java) shouldBe enemy.stats
            request("$path/enemies/missing", status = 404)
            request("/api/campaigns/${UUID.randomUUID()}/drafts/enemies", status = 404)
            val selection = CreateDraft("npc", false, enemy.id)
            request(path, selection.copy(type = "scene"), 400)
            request(path, selection.copy(template = true), 400)
            request(path, selection.copy(enemyId = "missing"), 404)
            writing.list(campaign).getOrNull()!!.drafts shouldBe emptyList<DraftData>()

            fun create() = mapper.readValue(request(path, selection), DraftData::class.java)
            val first = create()
            first.revision shouldBe 0L
            first.fields shouldBe DraftFields(enemy.name, "npc", "draft", emptyList(), "", "", "npcs/${first.id}.md", stats = enemy.stats)
            first.image shouldBe null
            first.detailsImage shouldBe null
            writing.open(campaign, first.id).getOrNull() shouldBe first
            val second = create()
            (first.id != second.id && first.card != second.card) shouldBe true
            val changed = first.fields.copy(stats = enemy.stats.copy(hp = "1"))
            writing.save(campaign, first.id, SaveDraft(0, changed)).isRight() shouldBe true
            writing.open(campaign, first.id).getOrNull()!!.fields shouldBe changed
            writing.open(campaign, second.id).getOrNull() shouldBe second
            mapper.readValue(request(lookup), DraftStats::class.java) shouldBe enemy.stats
        }
        val store = c.getBean(DraftStore::class.java)
        c.getBean(Transactions::class.java).run<Unit> {
            val seed = store.list(campaign).first()
            repeat(998) {
                val id = UUID.randomUUID()
                store.put(seed.copy(id = id, card = UUID.randomUUID(), path = "npcs/$id.md", stats = null))
            }
            Either.Right(Unit)
        }.isRight() shouldBe true
        writing.create(campaign, CreateDraft("npc", false, "goblins--goblin-minion"))
            .leftOrNull()!!.message shouldContain "1,000"
    }
})
