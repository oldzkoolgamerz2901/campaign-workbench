package workbench.preparation.domain

import java.util.UUID

data class CardImpact(val session: Session, val affected: Set<UUID>, val links: List<SceneLink>,
    val active: UUID?, val deletion: Boolean) {
    fun changed() = session.copy(
        revision = session.revision + 1,
        items = if (deletion) session.items.filterNot { it.id in affected } else session.items,
        sceneLinks = session.sceneLinks - links.toSet()
    )
}

fun Session.impact(card: UUID, deletion: Boolean, active: UUID?): CardImpact? {
    val affected = items.filter { it.libraryCard == card }.map { it.id }.toSet()
    if (affected.isEmpty()) return null
    val links = sceneLinks.filter { it.scene in affected || (deletion && it.item in affected) }
    val cleared = active?.takeIf { it in affected }
    if (!deletion && links.isEmpty() && cleared == null) return null
    return CardImpact(this, affected, links, cleared, deletion)
}
