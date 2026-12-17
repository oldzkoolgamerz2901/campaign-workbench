package workbench

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import workbench.writing.domain.MarkdownSyncState.*
import workbench.writing.domain.SyncBaseline
import workbench.writing.domain.markdownFingerprint

class MarkdownSynchronizationTest : StringSpec({
    "C1-01–05 independent acknowledgements distinguish both directions and convergence" {
        val accepted = SyncBaseline("external", "local")
        fun state(source: String, card: String) = SyncBaseline.compare(accepted, SyncBaseline(source, card))
        state("external", "local") shouldBe SYNCHRONIZED
        state("incoming", "local") shouldBe MARKDOWN_CHANGED
        state("external", "edited") shouldBe CARD_CHANGED
        state("incoming", "edited") shouldBe BOTH_CHANGED
        state("same", "same") shouldBe SYNCHRONIZED
        SyncBaseline.compare(null, accepted) shouldBe REVIEW_REQUIRED
        SyncBaseline.compare(null, SyncBaseline("a", "a")) shouldBe SYNCHRONIZED
    }

    "version one compares each managed field, respects boundaries and normalizes line endings" {
        fun hash(title: String = "a", type: String = "bc", summary: String = "", quote: String = "",
                 back: String = "", body: String = "line\nnext", tags: List<String> = listOf("ab", "c")) =
            markdownFingerprint(title, type, summary, quote, back, body, tags)
        hash(body = "line\r\nnext") shouldBe hash()
        setOf(hash(), hash(title = "ab", type = "c"), hash(title = ""), hash(type = ""),
            hash(summary = "x"), hash(quote = "x"), hash(back = "x"), hash(body = "line  \nnext"),
            hash(tags = listOf("a", "bc")), hash(tags = emptyList())).size shouldBe 10
    }
})
