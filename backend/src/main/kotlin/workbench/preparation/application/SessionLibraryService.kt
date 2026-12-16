package workbench.preparation.application

import arrow.core.Either
import arrow.core.raise.*
import workbench.campaigns.api.Campaigns
import workbench.platform.api.*
import workbench.preparation.api.*
import workbench.sources.api.SourceFilter
import workbench.writing.api.*
import java.util.UUID

/** Preparation owns membership and ordering. Writing resolves current saved content. */
class SessionLibraryService(private val campaigns: Campaigns, private val library: CardLibraries,
    private val preparation: PreparationService, private val tx: Transactions) : CurrentSessions {
    override fun current(campaign: UUID, id: UUID): Either<Failure, CurrentSession> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val session = preparation.load(campaign, id).bind()
        val linked = session.items.mapNotNull { it.libraryCard }.toSet()
        val references = linked + session.items.mapNotNull { it.reviewIdentity(campaign) }
        val content = if (references.isEmpty()) CurrentCards(null, emptyMap())
            else library.currentCards(campaign, references).bind()
        val members = session.items.map { item ->
            val card = item.libraryCard
            val state = when {
                card == null -> MemberContent.RETAINED
                card !in content.cards -> MemberContent.UNRESOLVED
                else -> MemberContent.CURRENT
            }
            SessionMember(item.id, item.notes, card, state,
                if (state == MemberContent.CURRENT) null else preparation.retained(item),
                content.cards[item.reviewIdentity(campaign)]?.takeIf { item.canLink(it) }?.let {
                    LinkCandidate(it.draft, it.revision, it.fields.title, it.fields.path)
                })
        }
        val cards = content.cards.filterKeys { it in linked }
        CurrentSession(id, campaign, session.revision, session.title, session.objective, session.notes,
            members, preparation.orderedLinks(session), content.capture, cards, preparation.liveDocuments(members, cards))
    } }

    private fun invalid(message: String) = Failure.Invalid("preparation.library-invalid", message)
    private fun matches(session: workbench.preparation.domain.Session, entry: LibraryEntry) =
        session.items.filter { entry.card != null && it.libraryCard == entry.card }

    fun list(campaign: UUID, id: UUID, query: String = "", filter: SourceFilter = SourceFilter()): Either<Failure, SessionLibrary> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val session = preparation.load(campaign, id).bind()
        val catalogue = library.list(campaign, query, filter).bind()
        SessionLibrary(id, session.revision, catalogue.capture, catalogue.entries.map { entry ->
            val found = matches(session, entry).map { PreparedCardMatch(it.id) }
            SessionLibraryEntry(entry, when {
                found.isNotEmpty() -> SessionCardState.ALREADY_PREPARED
                !entry.ready -> SessionCardState.BLOCKED
                else -> SessionCardState.READY
            }, found)
        })
    } }

    private fun selected(campaign: UUID, request: AddLibraryCard): Either<Failure, LibraryEntry> = either {
        ensure(request.revision >= 0 && request.key.length <= 8192 && (request.draftRevision == null || request.draftRevision >= 0)) { invalid("Invalid destination or catalogue revision.") }
        val catalogue = library.list(campaign).bind()
        ensure(catalogue.capture == request.capture) { Failure.Conflict("sources.capture-replaced", "Captured library changed. Reload before preparing this card.") }
        val entry = ensureNotNull(catalogue.entries.find { it.key == request.key }) { Failure.NotFound("writing.library-not-found", "Library card is unavailable.") }
        ensure(entry.conflicts.isEmpty()) { Failure.Conflict("writing.identity-conflict", "Resolve conflicting Source/card identities before preparing this card.") }
        entry
    }
    private fun exact(entry: LibraryEntry, request: AddLibraryCard): Either<Failure, Unit> = either {
        ensure(entry.draft == request.draft && entry.revision == request.draftRevision) {
            Failure.Conflict("writing.stale-revision", "Card changed. Reload the catalogue before preparing this card.")
        }
        ensure(entry.ready) { invalid(if (entry.fitIssues.isNotEmpty()) "Card text does not fit. Shorten the front title or quote in Write." else "Complete valid session metadata in Write before preparing this card.") }
    }
    private fun revision(session: workbench.preparation.domain.Session, expected: Long): Either<Failure, Unit> = either {
        ensure(session.revision == expected) { Failure.Conflict("preparation.stale-revision", "Session changed. Reload explicitly before changing membership.") }
    }

    fun add(campaign: UUID, id: UUID, request: AddLibraryCard): Either<Failure, LibraryAddResult> = tx.run { either {
        campaigns.configuration(campaign).bind()
        val stored = preparation.load(campaign, id).bind()
        val entry = selected(campaign, request).bind()
        val existing = matches(stored, entry)
        // A retry cannot update content. A stale destination revision/Source→Draft selection
        // may safely return existing membership, including every historical whole-card match.
        if (existing.isNotEmpty()) return@either LibraryAddResult(preparation.project(stored).bind(), false, existing.map { it.id })
        revision(stored, request.revision).bind()
        exact(entry, request).bind()
        val card = if (entry.draft != null) ensureNotNull(entry.card) { invalid("Missing card identity.") } else {
            val source = ensureNotNull(entry.sources.singleOrNull()?.takeIf { it.capture != null }) { invalid("Choose an available, unambiguous Source.") }
            library.editSource(campaign, EditLibrarySource(request.capture!!, source.path)).bind().card
        }
        val after = preparation.addMember(campaign, id, stored.revision, card).bind()
        LibraryAddResult(after, true, listOf(after.items.last().id))
    } }
}
