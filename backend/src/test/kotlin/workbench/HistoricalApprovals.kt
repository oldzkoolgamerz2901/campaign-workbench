package workbench

import org.springframework.context.ApplicationContext
import workbench.preparation.api.*
import workbench.preparation.domain.*
import workbench.preparation.application.*
import workbench.writing.application.*
import workbench.writing.adapter.persistence.ApprovedRevisionEntity
import workbench.writing.adapter.persistence.ApprovedRevisionRepository
import tools.jackson.databind.ObjectMapper
import arrow.core.Either
import arrow.core.raise.*
import workbench.campaigns.api.Campaigns
import workbench.platform.api.*
import workbench.sources.api.*
import workbench.writing.api.*
import java.util.UUID

/** Construct predecessor records for historical readers. No production approval command. */
class HistoricalApprovals(private val context: ApplicationContext) {
    private val tx = context.getBean(Transactions::class.java)
    private val campaigns = context.getBean(Campaigns::class.java)
    private val drafts = context.getBean(DraftStore::class.java)
    private val revisions = context.getBean(ApprovedRevisionStore::class.java)
    private val authoring = context.getBean(Authoring::class.java)
    private val layouts = context.getBean(CardLayoutCalculator::class.java)
    private val library = context.getBean(CardLibraryService::class.java)

    fun retain(campaign: UUID, draft: UUID, revision: Long): Either<Failure, ApprovedDraft> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val d = ensureNotNull(drafts.get(campaign, draft)) { Failure.NotFound("writing.not-found", "Draft not found in this campaign.") }
        ensure(d.revision == revision) { Failure.Conflict("writing.stale-revision", "Draft changed. Review its saved revision before approving it.") }
        val encoded = authoring.encode(AuthoredDocument(d.card, d.title, d.type, d.status, d.tags, d.summary, d.body, d.backText, d.encoding, d.quote), d.origin?.retainedEnvelope.orEmpty())
        ensure(encoded.errors.isEmpty() && encoded.preview.classification.metadata?.purpose == "session" &&
            encoded.preview.classification.issues.none { it.severity == "error" } && exportPathErrors(d.path).isEmpty() &&
            encoded.markdown.toByteArray(Charsets.UTF_8).size <= 2 * 1024 * 1024) {
            Failure.Invalid("writing.not-ready", "A valid session card, campaign-relative path and Markdown within 2 MiB are required for approval.")
        }
        val fit = layouts.layout((encoded.preview.classification.metadata?.layoutInput() ?: CardLayoutInput(d.title, d.type, d.summary, d.tags, d.backText, d.quote)).copy(stats = d.stats?.layoutStats()))
        ensure(fit.front.fits) { Failure.Invalid("writing.card-does-not-fit", "Card text does not fit. Shorten the front title or quote in Write before adding it to a session.") }
        revisions.get(campaign, draft, revision)?.let { return@either it }
        val resolved = library.resolveLinks(campaign, d).bind()
        ApprovedDraft(draftData(d), encoded.markdown, contentHash(encoded.markdown), encoded.preview, resolved.capture, resolved.links).also(::put)
    } }

    fun put(it: ApprovedDraft) {
        val d = it.snapshot
        context.getBean(ApprovedRevisionRepository::class.java).saveAndFlush(ApprovedRevisionEntity(
            campaign = d.campaign, draft = d.id, revision = d.revision,
            payload = context.getBean(ObjectMapper::class.java).writeValueAsString(it),
            imageHash = d.image?.hash, detailsImageHash = d.detailsImage?.hash))
    }
}


fun PreparationService.addHistoricalDraft(context: ApplicationContext, campaign: UUID, id: UUID, request: AddDraft) =
    historicalItem(context, campaign, id, null, request)

fun PreparationService.replaceHistoricalDraft(context: ApplicationContext, campaign: UUID, id: UUID, item: UUID, request: AddDraft) =
    historicalItem(context, campaign, id, item, request)

private fun PreparationService.historicalItem(context: ApplicationContext, campaign: UUID, id: UUID, replacing: UUID?,
    request: AddDraft): Either<Failure, SessionData> = context.getBean(Transactions::class.java).run { either {
        val session = load(campaign, id).bind()
        ensure(session.revision == request.revision) { Failure.Conflict("preparation.stale-revision", "Stale fixture.") }
        val approved = HistoricalApprovals(context).retain(campaign, request.draft, request.draftRevision).bind()
        val d = approved.snapshot
        val images = context.getBean(PreparationImageStore::class.java)
        val writing = context.getBean(SessionDrafts::class.java)
        listOfNotNull(d.image, d.detailsImage).forEach { images.put(campaign, writing.bundle(campaign, it.hash)!!) }
        val metadata = approved.preview.classification.metadata!!
        val bodyStart = approved.markdown.length - d.fields.body.length
        val origin = d.origin
        val authored = AuthoredOrigin(d.id, d.card, d.revision, UUID.randomUUID(), java.time.Instant.now().toString(),
            origin?.raw, origin?.hash, origin?.campaign, origin?.capture, origin?.path,
            approved.links.map { FrozenLink(it.destination, it.kind, it.path, it.anchor, it.section,
                if (it.kind == "source") approved.capture else null, it.draft, it.revision) })
        val classification = CapturedClassification(CapturedCard(metadata.schema, metadata.id, metadata.title, metadata.type,
            metadata.purpose, metadata.status, metadata.tags, metadata.summary, metadata.backText, metadata.quote), emptyList())
        val frozen = PreparedItem(UUID.randomUUID(), metadata.title, approved.markdown,
            Provenance(campaign, null, d.fields.path, null, approved.hash, approved.hash, "authored", authored),
            approved.preview.anchors.keys.associateWith { it }, "", CapturedSource(1, bodyStart, classification, emptyList()), d.image, d.detailsImage, d.fields.stats?.preparedStats(), libraryCard = d.card)
        val items = if (replacing == null) session.items + frozen else session.items.map {
            if (it.id == replacing) frozen.copy(id = it.id, notes = it.notes) else it
        }
        context.getBean(SessionStore::class.java).put(session.copy(revision = session.revision + 1, items = items))
        images.prune(campaign)
        open(campaign, id).bind()
    } }
