package workbench.sharing.adapter.web

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import workbench.platform.api.response
import workbench.sharing.api.ConfirmSharedCopyUpdate
import workbench.sharing.api.SharedCopyReview
import workbench.sharing.application.CopyUpdateService
import java.util.UUID

@RestController
@RequestMapping("/api/campaigns/{campaign}/sharing/copy-updates")
class CopyUpdateController(private val service: CopyUpdateService) {
    @Operation(operationId = "reviewSharedCopies")
    @ApiResponse(responseCode = "200", content = [Content(mediaType = "application/json", schema = Schema(implementation = SharedCopyReview::class))])
    @GetMapping("/review/{anchor}", produces = ["application/json"])
    fun review(@PathVariable campaign: UUID, @PathVariable anchor: UUID) = service.review(campaign, anchor).response(noStore = true)

    @Operation(operationId = "getCopyReviewImage")
    @ApiResponse(responseCode = "200", content = [Content(mediaType = "image/jpeg", schema = Schema(type = "string", format = "binary"))])
    @GetMapping("/review-image/{logicalCard}", produces = ["image/jpeg", "image/png"])
    fun image(@PathVariable campaign: UUID, @PathVariable logicalCard: UUID, @RequestParam(required = true) fingerprint: String,
        @RequestParam(defaultValue = "false") details: Boolean) = service.image(campaign, logicalCard, fingerprint, details).fold(
        { arrow.core.Either.Left(it).response(noStore = true) },
        { ResponseEntity.ok().header("Cache-Control", "no-store").header("Content-Type", it.mime).body(it.content.copy()) })

    @Operation(operationId = "confirmSharedCopyUpdate")
    @ApiResponse(responseCode = "204", description = "The selected copies were updated.")
    @PostMapping("/confirm", consumes = ["application/json"])
    fun confirm(@PathVariable campaign: UUID, @RequestBody request: ConfirmSharedCopyUpdate) =
        service.confirm(campaign, request).fold(
            { arrow.core.Either.Left(it).response(noStore = true) },
            { ResponseEntity.noContent().build<Void>() })
}
