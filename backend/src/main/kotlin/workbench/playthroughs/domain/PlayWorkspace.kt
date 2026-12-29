package workbench.playthroughs.domain

import java.util.UUID
import workbench.playthroughs.api.CardLocation
import workbench.playthroughs.api.LocationKind

data class RuntimePile(val id: UUID, val name: String, val items: List<UUID> = emptyList(), val cover: UUID? = null) {
    fun valid() = ((name.isNotBlank() && name.length <= 200)) &&
        items.distinct().size == items.size && if (items.isEmpty()) cover == null else cover in items

    fun retaining(members: Set<UUID>): RuntimePile {
        val remaining = items.filter { it in members }
        val nextCover = if (cover in remaining) cover else {
            val start = items.indexOf(cover).coerceAtLeast(0)
            (items.drop(start + 1) + items.take(start + 1)).firstOrNull { it in remaining }
        }
        return copy(items = remaining, cover = nextCover)
    }
}

data class PlayWorkspace(
    val session: UUID, val revision: Long, val sessionCards: List<UUID>, val used: List<UUID>,
    val activeSceneItemId: UUID? = null, val piles: List<RuntimePile> = emptyList()
) {
    fun all() = sessionCards + used + piles.flatMap { it.items } + listOfNotNull(activeSceneItemId)
    fun valid(membership: List<UUID>, scenes: Set<UUID>): Boolean {
        val all = all()
        return revision >= 0 && all.size == all.distinct().size && all.toSet() == membership.toSet() &&
            piles.all { it.valid() } && piles.distinctBy { it.id }.size == piles.size && (activeSceneItemId == null || activeSceneItemId in scenes)
    }
    fun reconcile(membership: List<UUID>, scenes: Set<UUID>): PlayWorkspace {
        val members = membership.toSet()
        val placed = all().toSet()
        val additions = membership.filter { it !in placed }
        val invalidScene = activeSceneItemId?.takeIf { it in members && it !in scenes }
        val next = copy(
            sessionCards = additions + listOfNotNull(invalidScene) + sessionCards.filter { it in members },
            used = used.filter { it in members }, piles = piles.map { it.retaining(members) },
            activeSceneItemId = activeSceneItemId?.takeIf { it in members && it in scenes }
        )
        return if (next == this) this else next.copy(revision = revision + 1)
    }
    fun accepts(location: CardLocation) = when (location.kind) {
        LocationKind.PILE -> piles.any { it.id == location.pile }
        else -> location.pile == null
    }
    fun items(location: CardLocation) = when (location.kind) {
        LocationKind.SESSION_CARDS -> sessionCards
        LocationKind.USED -> used
        LocationKind.PILE -> piles.single { it.id == location.pile }.items
    }
    fun updatePile(id: UUID?, change: (RuntimePile) -> RuntimePile) =
        copy(piles = piles.map { if (it.id == id) change(it) else it })

    fun withItems(location: CardLocation, ids: List<UUID>): PlayWorkspace = when (location.kind) {
        LocationKind.SESSION_CARDS -> copy(sessionCards = ids)
        LocationKind.USED -> copy(used = ids)
        LocationKind.PILE -> updatePile(location.pile) { it.copy(items = ids, cover = it.cover ?: ids.firstOrNull()) }
    }
    fun without(id: UUID) = copy(sessionCards = sessionCards - id, used = used - id,
        piles = piles.map { if (id in it.items) it.retaining(it.items.toSet() - id) else it })

    fun move(id: UUID, to: CardLocation, index: Int?): PlayWorkspace {
        val base = if (id in items(to)) this else without(id)
        val target = (base.items(to) - id).toMutableList()
        target.add(index ?: if (to.kind == LocationKind.PILE) target.size else 0, id)
        return base.withItems(to, target)
    }
}
