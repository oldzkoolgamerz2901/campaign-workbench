package workbench.writing.domain

import java.nio.ByteBuffer
import java.security.MessageDigest

enum class MarkdownSyncState {
    NEW, SYNCHRONIZED, MARKDOWN_CHANGED, CARD_CHANGED, BOTH_CHANGED, FILE_MISSING, CONFLICT, REVIEW_REQUIRED
}

/** Independent values allow an acknowledged difference to remain quiet. */
data class SyncBaseline(val source: String, val card: String) {
    companion object {
        const val VERSION = 1

        fun compare(baseline: SyncBaseline?, current: SyncBaseline): MarkdownSyncState = when {
            current.source == current.card || current == baseline -> MarkdownSyncState.SYNCHRONIZED
            baseline == null -> MarkdownSyncState.REVIEW_REQUIRED
            current.source == baseline.source -> MarkdownSyncState.CARD_CHANGED
            current.card == baseline.card -> MarkdownSyncState.MARKDOWN_CHANGED
            else -> MarkdownSyncState.BOTH_CHANGED
        }
    }
}

/** Only Markdown-managed fields participate. Preserve whitespace and tag order. */
internal fun markdownFingerprint(
    title: String, type: String, summary: String, quote: String, backText: String, body: String, tags: List<String>
): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun field(value: String) {
        val bytes = value.replace("\r\n", "\n").replace('\r', '\n').toByteArray(Charsets.UTF_8)
        digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
        digest.update(bytes)
    }
    listOf(title, type, summary, quote, backText, body).forEach(::field)
    tags.forEach(::field)
    return java.util.HexFormat.of().formatHex(digest.digest())
}
