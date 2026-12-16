package workbench.playthroughs.application

import workbench.preparation.api.SceneConsequences
import java.util.UUID

class SceneChangeService(private val store: WorkspaceStore) : SceneConsequences {
    override fun active(session: UUID) = store.get(session)?.activeSceneItemId

    override fun reconcile(session: UUID, members: List<UUID>, invalidScenes: Set<UUID>) {
        val before = store.get(session) ?: return
        val surviving = setOfNotNull(before.activeSceneItemId) - invalidScenes
        val after = before.reconcile(members, surviving)
        if (before != after) store.put(after)
    }
}
