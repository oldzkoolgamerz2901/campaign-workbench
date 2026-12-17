package workbench.sharing.application

import workbench.platform.api.*
import workbench.sharing.api.*
import workbench.sharing.domain.BackDisclosure
import java.time.Instant
import java.util.UUID

data class ActiveCopy(val logicalCard: UUID, val legacyDraft: UUID?, val id: UUID, val recipient: UUID?, val visible: SharedCardContent,
    val mode: SharingMode, val artwork: Boolean, val detailsImage: Boolean, val reviewedFingerprint: String?,
    val snapshot: UUID, val lastEvent: Long, val backRevealed: Boolean, val statsRevealed: Boolean)

data class CopyOrigin(val logicalCard: UUID, val legacyDraft: UUID?)

data class CopyUpdateContent(val visible: SharedCardContent, val front: ProcessedImage?, val details: ProcessedImage?,
    val fingerprint: String)

interface SharedCardStore {
    fun destinationTotals(campaign: UUID): List<SharedDestinationTotal>
    fun activeCopies(campaign: UUID, logicalCards: Set<UUID>): List<ActiveCopy>
    fun copyOrigin(campaign: UUID, card: UUID): CopyOrigin?
    fun copyUpdateReceipt(campaign: UUID, operation: UUID): String?
    fun recordCopyUpdate(campaign: UUID, operation: UUID, intent: String)
    fun updateCopy(campaign: UUID, copy: ActiveCopy, source: CopyUpdateContent, revealStats: Boolean)
    fun retained(campaign: UUID, card: UUID): RetainedSharedCard?
    fun returnableCardIds(campaign: UUID, player: UUID): Set<UUID>
    fun transition(campaign: UUID, card: UUID, recipient: UUID?, state: String, kind: String, now: Instant): SharedCardData
    fun reveal(campaign: UUID, card: UUID, disclosure: BackDisclosure, now: Instant): SharedCardData
    fun operation(campaign: UUID, operation: UUID): Pair<DistributeCard, UUID?>?
    fun insert(campaign: UUID, request: DistributeCard, source: FrozenSharedCard, now: Instant): SharedCardData
    fun cards(campaign: UUID, recipient: UUID?): List<SharedCardData>
    fun card(campaign: UUID, card: UUID): Pair<UUID?, SharedCardData>?
    fun artwork(campaign: UUID, card: UUID, details: Boolean = false): ImageDerivative?
}

data class RetainedSharedCard(val card: SharedCardData, val recipient: UUID?, val state: String)
