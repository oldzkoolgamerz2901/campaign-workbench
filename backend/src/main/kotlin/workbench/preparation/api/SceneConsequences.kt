package workbench.preparation.api

import java.util.UUID

/** Only existing workspaces participate. Reviews never initialize Play. */
interface SceneConsequences {
    fun active(session: UUID): UUID?
    fun reconcile(session: UUID, members: List<UUID>, invalidScenes: Set<UUID>)
}
