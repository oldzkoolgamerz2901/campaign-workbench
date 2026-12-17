package workbench.preparation.application

import java.security.MessageDigest
import java.util.UUID
import workbench.preparation.domain.*
import workbench.writing.api.CurrentCard

/** Build an in-memory read or export projection. */
internal fun PreparedItem.materialize(campaign: UUID, card: CurrentCard, capture: UUID?): PreparedItem {
    val old = provenance.authored
    val links = card.links.map { link ->
        FrozenLink(link.destination, link.kind, link.path, link.anchor, link.section,
            if (link.kind == "source") capture else null, link.draft, link.revision)
    }
    // A previous approval remains exact only if its outbound targets are still the same.
    if (!reviewedLink && old?.draft == card.draft && old.revision == card.revision && old.links == links) return this
    val f = card.fields
    val hash = MessageDigest.getInstance("SHA-256").digest(f.body.toByteArray()).toHexString()
    val origin = AuthoredOrigin(card.draft, card.card, card.revision, null, null,
        null, null, null, null, null, links)
    val metadata = CapturedCard(1, card.card, f.title, f.type, "session", f.status, f.tags,
        f.summary, f.backText, f.quote)
    val issues = if (card.ready) emptyList() else listOf(CapturedIssue("session.incomplete", null,
        "Incomplete saved card. " + card.issues.joinToString(" ").take(4096), "warning"))
    return copy(title = f.title.ifBlank { "Untitled card" }, markdown = f.body,
        provenance = Provenance(campaign, null, f.path, null, hash, hash, "authored", origin),
        anchors = card.anchors.keys.associateWith { it }, libraryCard = null,
        capturedSource = CapturedSource(1, 0, CapturedClassification(metadata, issues), emptyList()),
        image = card.image, detailsImage = card.detailsImage, stats = f.stats?.preparedStats())
}

// A matching UUID identifies a candidate, never permission to join a session.
internal fun PreparedItem.reviewIdentity(campaign: UUID): UUID? {
    if (libraryCard != null || provenance.section != null || provenance.campaign != campaign) return null
    return capturedSource?.classification?.metadata?.id
}

internal fun PreparedItem.canLink(card: CurrentCard) =
    card.ready && card.fields.type == capturedSource?.classification?.metadata?.type
