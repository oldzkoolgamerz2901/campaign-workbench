package workbench.sharing.api

import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

data class SharedCopyReview(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val logicalCard: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sourceFingerprint: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val copies: List<SharedCopyUpdatePreview>)

data class SharedCopyUpdatePreview(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val recipient: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val recipientName: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val card: SharedCardData,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val stamp: String)

data class ConfirmSharedCopyUpdate(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val operation: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val logicalCard: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val copies: Map<String, String>)
