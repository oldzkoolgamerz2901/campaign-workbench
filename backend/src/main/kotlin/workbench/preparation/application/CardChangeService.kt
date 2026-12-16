package workbench.preparation.application

import arrow.core.raise.*
import workbench.platform.api.Failure
import workbench.preparation.api.SceneConsequences
import workbench.preparation.domain.*
import workbench.writing.api.CardChange
import workbench.writing.api.CardConsequences
import java.security.MessageDigest

class CardChangeService(private val store: SessionStore, private val images: PreparationImageStore,
    private val play: SceneConsequences) : CardConsequences {
    override fun apply(change: CardChange, confirmation: String?) = either {
        val deletion = change.targetType == null
        val impacts = store.linked(change.campaign, change.card)
            .mapNotNull { it.impact(change.card, deletion, play.active(it.id)) }
        if (impacts.isEmpty() && confirmation == null) return@either
        fun label(item: PreparedItem) = (change.titles[item.libraryCard] ?: item.title).ifBlank { "Untitled card" }
        val evidence = buildString {
            append(change.campaign).append(change.card).append(change.draft).append(change.revision)
            append(':').append(deletion).append(':').append(change.targetType).append(':')
            for ((session, ids, links, active) in impacts) {
                append(session.id).append(':').append(session.revision).append(ids.sorted())
                val endpoints = links.flatMap { listOf(it.scene, it.item) }.toSet()
                for (item in session.items.filter { it.id in endpoints }) {
                    val title = label(item)
                    append(title.length).append(':').append(title)
                }
                append(links.sortedBy { it.scene.toString() + it.item }).append(active)
            }
        }
        val stamp = MessageDigest.getInstance("SHA-256").digest(evidence.toByteArray()).toHexString()
        ensure(confirmation == null || confirmation == stamp) {
            Failure.Conflict("preparation.changed-impact", "Session dependencies changed. Review the change again.")
        }
        ensure(confirmation == stamp) {
            val message = buildString {
                append(if (deletion) "Delete" else "Change the type of")
                append(" “${change.title.ifBlank { "Untitled card" }}”")
                if (!deletion) append(" to “${change.targetType}”")
                appendLine("?")
                for ((session, ids, links, active) in impacts) {
                    appendLine("• ${session.title}")
                    if (deletion) {
                        val notes = session.items.count { it.id in ids && it.notes.isNotBlank() }
                        appendLine("Session items to remove: ${ids.size}. Item notes to remove: $notes.")
                    }
                    val titles = session.items.associate { it.id to label(it) }
                    for (link in links) appendLine("Remove link: ${titles[link.scene]} → ${titles[link.item]}")
                    if (active != null) appendLine(if (deletion) "Clear active Scene." else "Return active Scene to Session Cards.")
                }
                append("Shared copies, campaign files and Play history stay unchanged.")
            }
            Failure.Conflict("preparation.confirm-change", message, stamp)
        }
        for (impact in impacts) {
            val after = impact.changed()
            store.put(after)
            play.reconcile(after.id, after.items.map { it.id }, impact.affected)
        }
        if (deletion) images.prune(change.campaign)
    }
}
