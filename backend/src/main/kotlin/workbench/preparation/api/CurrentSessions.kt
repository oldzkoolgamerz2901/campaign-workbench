package workbench.preparation.api

import arrow.core.Either
import workbench.platform.api.Failure
import workbench.writing.api.CurrentCard
import java.util.UUID
import io.swagger.v3.oas.annotations.media.Schema

/** Members carry order and notes. Each distinct current card has its own working revision.
 * A retained item is present only for legacy or unresolved references, never for incomplete saves. */
enum class MemberContent { CURRENT, RETAINED, UNRESOLVED }
data class LinkCandidate(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val draft: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val title: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val path: String
)
data class SessionMember(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val notes: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) val card: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val state: MemberContent,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) val retained: PreparedItemData?,
    @field:Schema(nullable = true) val candidate: LinkCandidate? = null
)
data class CurrentSession(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val campaign: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val revision: Long,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val title: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val objective: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val notes: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val members: List<SessionMember>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sceneLinks: List<SceneAssociation>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) val capture: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val cards: Map<UUID, CurrentCard>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val documents: Map<UUID, RenderedMarkdown>
)

interface CurrentSessions {
    fun current(campaign: UUID, id: UUID): Either<Failure, CurrentSession>
}
