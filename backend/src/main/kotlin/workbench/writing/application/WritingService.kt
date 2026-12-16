package workbench.writing.application

import arrow.core.Either
import arrow.core.raise.*
import workbench.campaigns.api.Campaigns
import workbench.sources.api.*
import workbench.platform.api.*
import workbench.writing.api.*
import workbench.writing.domain.Draft
import java.util.UUID

class WritingService(private val campaigns: Campaigns, private val store: DraftStore, private val authoring: Authoring, private val tx: Transactions, private val library: CardLibraryService, private val images: WritingImageStore, private val processor: ImageProcessor, private val layouts: CardLayoutCalculator, private val enemies: EnemyCatalogue) {
    private fun invalid(message: String) = Failure.Invalid("writing.invalid", message)
    private fun data(d: Draft) = draftData(d)
    private fun load(campaign: UUID, id: UUID): Either<Failure, Draft> = either { ensureNotNull(store.get(campaign, id)) { Failure.NotFound("writing.not-found", "Card not found in this campaign.") } }
    fun list(campaign: UUID): Either<Failure, DraftList> = tx.run { either {
        campaigns.configuration(campaign).bind()
        DraftList(store.list(campaign).map(::data), authoring.catalog())
    } }
    fun open(campaign: UUID, id: UUID): Either<Failure, DraftData> = tx.run { either { campaigns.configuration(campaign).bind(); data(load(campaign, id).bind()) } }
    private fun Raise<Failure>.catalogue() = enemies.entries.getOrNull()
        ?: raise(Failure.Unreadable("writing.enemy-catalogue", "The enemy library could not be loaded."))

    private fun Raise<Failure>.enemy(id: String) = ensureNotNull(catalogue().find { it.id == id }) {
        Failure.NotFound("writing.enemy-not-found", "Enemy not found in the library.")
    }

    fun listEnemies(campaign: UUID): Either<Failure, EnemyList> = tx.run { either {
        campaigns.configuration(campaign).bind()
        EnemyList(catalogue().map { EnemySummary(it.id, it.name) })
    } }

    fun enemyStats(campaign: UUID, enemyId: String): Either<Failure, DraftStats> = tx.run { either {
        campaigns.configuration(campaign).bind()
        enemy(enemyId).stats
    } }

    fun create(campaign: UUID, request: CreateDraft): Either<Failure, DraftData> = tx.run { either {
        campaigns.configuration(campaign).bind()
        ensure(request.type in authoring.catalog().types) { invalid("Choose a supported content type.") }
        ensure(store.list(campaign).size < 1000) { invalid("This campaign has reached the 1,000 card limit.") }
        val selected = request.enemyId?.let {
            ensure(request.type == "npc" && !request.template) { invalid("Choose an NPC without a template to use an enemy.") }
            enemy(it)
        }
        val id = UUID.randomUUID()
        val draft = Draft(id, campaign, UUID.randomUUID(), 0, selected?.name.orEmpty(), request.type, "draft",
            emptyList(), "", if (request.template) authoring.catalog().templates.getValue(request.type) else "",
            "${request.type}s/$id.md", encoding = 3, stats = selected?.stats)
        val result = data(draft)
        ensure(withinWorkingLimits(result.fields)) { invalid("Card exceeds working content limits.") }
        store.put(draft)
        result
    } }
    fun save(campaign: UUID, id: UUID, request: SaveDraft): Either<Failure, DraftData> = commit(campaign, id, request, null)
    fun replaceImage(campaign: UUID, id: UUID, request: SaveDraft, input: java.io.InputStream, details: Boolean = false): Either<Failure, DraftData> = either {
        ensure((if (details) request.detailsImageAction else request.imageAction) == "replace") { invalid("Replacement requires imageAction=replace.") }
        val image = processor.process(input).bind()
        commit(campaign, id, request, image, details).bind()
    }
    private fun commit(campaign: UUID, id: UUID, request: SaveDraft, replacement: ProcessedImage?, details: Boolean = false): Either<Failure, DraftData> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val before = load(campaign, id).bind()
        ensure(request.revision == before.revision) { Failure.Conflict("writing.stale-revision", "This card changed elsewhere. Your edits are retained; reload explicitly before editing the newer card.") }
        ensure(request.imageAction in setOf("keep", "remove", "replace") && request.detailsImageAction in setOf("keep", "remove", "replace") &&
            (request.imageAction == "replace") == (replacement != null && !details) &&
            (request.detailsImageAction == "replace") == (replacement != null && details)) { invalid("Invalid image change command.") }
        val f = request.fields
        ensure(withinWorkingLimits(f)) { invalid("Keep each text field within 2 MiB, up to 128 working tags of 4 KiB each, and type/status within 64 characters. Stats allow 32 sections, 128 entries, 16 KiB per value and 64 KiB total, with the six standard abilities only. Your working edits are retained.") }
        library.protect(before, f.type, request.confirmation).bind()
        val owner = WritingImageOwner.Campaign(campaign)
        replacement?.let { images.put(owner, it) }
        val artwork = when (request.imageAction) { "replace" -> replacement!!.metadata; "remove" -> null; else -> before.image }
        val detailsArtwork = when (request.detailsImageAction) { "replace" -> replacement!!.metadata; "remove" -> null; else -> before.detailsImage }
        // Incomplete metadata is durable working content; interpretation reports readiness separately.
        val after = before.copy(revision = before.revision + 1, title = f.title, type = f.type, tags = f.tags, summary = f.summary, body = f.body, path = f.path, image = artwork, backText = f.backText, quote = f.quote, encoding = 3, detailsImage = detailsArtwork, stats = f.stats)
        store.put(after); images.prune(owner); data(after)
    } }
    fun delete(campaign: UUID, id: UUID, revision: Long, confirmation: String? = null): Either<Failure, Unit> = tx.run { either {
        ensure(revision >= 0) { invalid("A nonnegative saved revision is required for deletion.") }
        campaigns.configuration(campaign).bind()
        val before = load(campaign, id).bind()
        ensure(before.revision == revision) { Failure.Conflict("writing.stale-revision", "This card changed elsewhere. Your edits are retained; reload explicitly before deleting the newer card.") }
        library.protect(before, null, confirmation).bind()
        store.delete(campaign, id); images.prune(WritingImageOwner.Campaign(campaign))
    } }
    fun preview(campaign: UUID, id: UUID, fields: DraftFields): Either<Failure, DraftPreview> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val draft = load(campaign, id).bind()
        ensure(withinWorkingLimits(fields)) { invalid("Preview exceeds card limits.") }
        val effective = draft.copy(title = fields.title, type = fields.type, tags = fields.tags,
            summary = fields.summary, body = fields.body, path = fields.path, backText = fields.backText, quote = fields.quote, encoding = 3, stats = fields.stats)
        val resolved = library.resolveLinks(campaign, effective).bind()
        val preview = authoring.encode(AuthoredDocument(draft.card, fields.title, fields.type, draft.status, fields.tags, fields.summary, fields.body, fields.backText, 3, fields.quote), draft.origin?.retainedEnvelope.orEmpty()).preview
        val input = preview.classification.metadata?.layoutInput() ?: CardLayoutInput(fields.title, fields.type, fields.summary, fields.tags, fields.backText, fields.quote)
        DraftPreview(preview, exportPathErrors(fields.path), resolved.links, resolved.capture, layouts.layout(input.copy(stats = fields.stats?.layoutStats())))
    } }
}
