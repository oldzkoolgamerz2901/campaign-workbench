package workbench.writing.application

import workbench.sources.api.Authoring
import workbench.sources.api.CatalogueSource
import workbench.sources.api.DecodedAuthoring
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import workbench.platform.api.Failure
import workbench.writing.api.*
import workbench.writing.domain.*

/** Called under the catalogue's campaign lock. Only comparison evidence may change here. */
internal class MarkdownComparison(
    private val authoring: Authoring,
    private val associations: SourceAssociationStore,
    private val exports: ExportStore
) {
    private fun DecodedAuthoring.fingerprint() = markdownFingerprint(title, type, summary, quote, backText, body, tags)
    private fun Draft.fingerprint() = markdownFingerprint(title, type, summary, quote, backText, body, tags)

    fun recordImport(draft: Draft, decoded: DecodedAuthoring) {
        associations.acknowledge(draft.campaign, draft.card, SyncBaseline(decoded.fingerprint(), draft.fingerprint()))
    }

    private fun incoming(source: CatalogueSource): Either<Failure, DecodedAuthoring> = either {
        val decoded = authoring.decode(source.raw)
        ensure(decoded.errors.isEmpty() && source.raw.toByteArray().size <= 2 * 1024 * 1024 &&
            decoded.retainedEnvelope.toByteArray().size <= 65536) {
            Failure.Invalid("writing.source-invalid", decoded.errors.firstOrNull()
                ?: "The source exceeds import limits. Correct the file and refresh sources.")
        }
        decoded
    }

    fun safeUpdate(draft: Draft, source: CatalogueSource): Boolean =
        incoming(source).getOrNull()?.let { decoded ->
            decoded.type == draft.type && withinWorkingLimits(draftData(replace(draft, decoded)).fields)
        } == true

    private fun replace(draft: Draft, decoded: DecodedAuthoring) = with(decoded) {
        draft.copy(revision = draft.revision + 1, title = title, type = type, status = status ?: draft.status, summary = summary,
            quote = quote, backText = backText, body = body, tags = tags, encoding = 3)
    }

    fun review(draft: Draft, source: CatalogueSource): Either<Failure, MarkdownReview> = either {
        val decoded = incoming(source).bind()
        MarkdownReview(
            with(draft) { MarkdownValues(title, type, summary, quote, backText, body, tags) },
            with(decoded) { MarkdownValues(title, type, summary, quote, backText, body, tags) }
        )
    }

    fun decide(draft: Draft, source: CatalogueSource, choice: MarkdownChoice): Either<Failure, Draft> = either {
        val decoded = incoming(source).bind()
        // Only the seven reviewed fields are replaceable. Original metadata and history stay intact.
        val result = when (choice) {
            MarkdownChoice.KEEP -> draft
            MarkdownChoice.UPDATE -> replace(draft, decoded)
        }
        ensure(withinWorkingLimits(draftData(result).fields)) {
            Failure.Invalid("writing.source-invalid", "The Markdown exceeds card limits. Correct the file and refresh sources.")
        }
        recordImport(result, decoded)
        result
    }

    fun compare(
        draft: Draft, source: CatalogueSource, binding: SourceAssociationData?, stored: SyncBaseline?,
        exportHistory: () -> List<ExportEntry>
    ): MarkdownSyncState {
        val decoded = authoring.decode(source.raw)
        if (decoded.errors.isNotEmpty() || binding == null) return MarkdownSyncState.REVIEW_REQUIRED
        val current = SyncBaseline(decoded.fingerprint(), draft.fingerprint())
        // Agreement becomes the comparison point for the next edit, including after an export.
        val baseline = if (current.source == current.card) current
            else stored ?: recoverBaseline(draft, binding, exportHistory)
        if (baseline != null && baseline != stored) associations.acknowledge(draft.campaign, draft.card, baseline)
        return SyncBaseline.compare(baseline, current)
    }

    /** A matching UUID proves identity only. Reconstruct content from the original capture
     * or the exact export recorded by the association, never from an arbitrary newer file. */
    private fun recoverBaseline(
        draft: Draft, binding: SourceAssociationData, exportHistory: () -> List<ExportEntry>
    ): SyncBaseline? {
        val origin = draft.origin
        if (origin != null && origin.hash == binding.hash && origin.campaign == draft.campaign) {
            val original = authoring.decode(origin.raw, origin.interpretation)
            if (original.errors.isNotEmpty()) return null
            val hash = original.fingerprint()
            return SyncBaseline(hash, hash)
        }
        val entry = exportHistory().firstOrNull { it.hash == binding.hash } ?: return null
        val artifact = exports.get(draft.campaign, draft.id, entry.id) ?: return null
        val original = authoring.decode(artifact.markdown, artifact.snapshot.encoding)
        if (original.errors.isNotEmpty()) return null
        return SyncBaseline(original.fingerprint(), artifact.snapshot.fingerprint())
    }
}
