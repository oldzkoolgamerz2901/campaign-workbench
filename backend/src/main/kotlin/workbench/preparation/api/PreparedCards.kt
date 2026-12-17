package workbench.preparation.api

import arrow.core.Either
import workbench.platform.api.*
import java.util.UUID

/** Distribution input only; never a player response. Joins the caller's campaign transaction. */
data class PreparedCard(val visible: PreparedCardContent, val artwork: ProcessedImage?, val provenance: PreparedCardProvenance, val detailsImage: ProcessedImage? = null)
/** Frozen player-facing content; independent of any layout profile or rendering request. */
data class PreparedCardContent(val title: String = "", val type: String = "", val summary: String = "",
    val tags: List<String> = emptyList(), val backText: String = "", val quote: String = "", @get:com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) val stats: PreparedStats? = null)
/** Identity evidence only: excludes source bodies, authored originals, notes and document links. */
data class PreparedCardProvenance(val campaign: UUID, val session: UUID, val item: UUID, val capture: UUID?,
    val path: String, val section: String?, val documentHash: String, val contentHash: String, val kind: String,
    val draft: UUID?, val card: UUID?, val revision: Long?, val approval: UUID?,
    val libraryCard: UUID? = null)
data class PreparedImageIdentity(val hash: String, val derivatives: Map<ImageVariant, String> = emptyMap())
data class PreparedShareSource(val item: UUID, val card: UUID?, val draft: UUID?, val visible: PreparedCardContent,
    val artwork: PreparedImageIdentity?, val detailsImage: PreparedImageIdentity?, val available: Boolean)

interface PreparedCards {
    fun shareSources(campaign: UUID, session: UUID): Either<Failure, List<PreparedShareSource>>
    fun shareImage(campaign: UUID, session: UUID, item: UUID, hash: String, details: Boolean): Either<Failure, ImageDerivative>
    fun card(campaign: UUID, session: UUID, item: UUID): Either<Failure, PreparedCard>
}
