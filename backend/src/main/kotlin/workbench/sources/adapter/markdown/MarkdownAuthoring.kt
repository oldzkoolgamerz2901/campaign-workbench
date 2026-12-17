package workbench.sources.adapter.markdown

import org.springframework.stereotype.Component
import org.snakeyaml.engine.v2.api.Dump
import org.snakeyaml.engine.v2.api.DumpSettings
import workbench.sources.api.*
import workbench.sources.application.linkDestination

@Component
class MarkdownAuthoring(private val markdown: CommonmarkMarkdown) : Authoring {
    private val headings = linkedMapOf(
        "npc" to listOf("Quick reference", "Motivation", "Appearance", "Relationships", "Background"),
        "location" to listOf("Quick reference", "Read aloud", "Features", "Connections", "Background"),
        "faction" to listOf("Quick reference", "Goals", "Members", "Relationships", "Background"),
        "item" to listOf("Quick reference", "Description", "Mechanics", "Background"),
        "scene" to listOf("Quick reference", "Read aloud", "Situation", "Clues", "Mechanics", "Outcomes", "Design notes"),
        "adventure" to listOf("Overview", "Scenes", "Leads", "Timeline", "Design notes"),
        "handout" to listOf("Handout text", "DM notes"), "reference" to listOf("Quick reference", "Details")
    )
    override fun catalog() = AuthoringCatalog(headings.keys.toList(), listOf("draft", "current", "superseded"), headings.mapValues { (_, sections) -> sections.joinToString("\n\n", postfix = "\n") { "## $it\n" } })
    private val legacyOwned = setOf("schema", "id", "title", "type", "purpose", "status", "tags", "summary")
    private fun dump(data: Any) = Dump(DumpSettings.builder().build()).dumpToString(data)
    private fun safe(value: Any?): Boolean = when (value) {
        null, is String, is Boolean, is Number -> true
        is Map<*, *> -> value.keys.all { it is String } && value.values.all(::safe)
        is List<*> -> value.all(::safe)
        else -> false
    }
    override fun decode(raw: String, interpretation: Int): DecodedAuthoring {
        require(interpretation in 1..3)
        val owned = legacyOwned + (if (interpretation >= 2) setOf("backText") else emptySet()) + (if (interpretation >= 3) setOf("quote") else emptySet())
        val front = WorkbenchFrontMatter(interpretation).extract(raw)
        val errors = mutableListOf<String>()
        val root = front.data ?: emptyMap<String, Any?>()
        val fields = root["workbench"] as? Map<*, *> ?: emptyMap<String, Any?>()
        if (front.classification.issues.any { it.code in setOf("metadata.yaml", "metadata.limit", "metadata.unclosed", "metadata.mapping") }) errors += "Source front matter cannot be preserved safely. Resolve its structural issues before copying."
        if (!safe(root)) errors += "Retained metadata requires string mapping keys and safe scalar/list/mapping values."
        if (fields.containsKey("schema") && fields["schema"] != 1) errors += "Unsupported Workbench schema; copying would change its interpretation."
        if (fields["purpose"] in setOf("guidance", "tooling")) errors += "Guidance/tooling cannot be copied into session-purpose drafts."
        for (key in (listOf("title", "type", "summary") + (if (interpretation >= 2) listOf("backText") else emptyList()) + (if (interpretation >= 3) listOf("quote") else emptyList()))) if ((fields[key] != null || (key in setOf("backText", "quote") && fields.containsKey(key))) && fields[key] !is String) errors += "Source $key has an incompatible value; resolve it before copying."
        val tags = fields["tags"]
        if (tags != null && (tags !is List<*> || tags.any { it !is String })) errors += "Source tags must be a list of text values before copying."
        val extras = root.entries.filter { it.key != "workbench" }.associate { it.key to it.value }.toMutableMap()
        val extraFields = fields.entries.filter { it.key !in owned }.associate { it.key to it.value }
        if (extraFields.isNotEmpty()) extras["workbench"] = extraFields
        return DecodedAuthoring(!root.containsKey("workbench"), raw.substring(front.bodyStart), if (extras.isEmpty() || errors.isNotEmpty()) "" else dump(extras),
            fields["title"] as? String ?: "", fields["type"] as? String ?: "", (tags as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            fields["summary"] as? String ?: "", front.classification.issues.map { it.message }, errors, front.declaredId, if (interpretation >= 2) fields["backText"] as? String ?: "" else "", if (interpretation >= 3) fields["quote"] as? String ?: "" else "",
            (fields["status"] as? String)?.takeIf { it in setOf("draft", "current", "superseded") })
    }
    override fun encode(input: AuthoredDocument, retainedEnvelope: String): EncodedAuthoring {
        require(input.interpretation in 1..3)
        val owned = legacyOwned + (if (input.interpretation >= 2) setOf("backText") else emptySet()) + (if (input.interpretation >= 3) setOf("quote") else emptySet())
        val errors = mutableListOf<String>()
        val retained = if (retainedEnvelope.isBlank()) emptyMap<String, Any?>() else {
            val decoded = WorkbenchFrontMatter().extract("---\n$retainedEnvelope---\n")
            val value = decoded.data
            if (value == null || !safe(value) || decoded.classification.issues.any { it.code in setOf("metadata.yaml", "metadata.limit", "metadata.unclosed", "metadata.mapping") }) {
                errors += "Retained metadata cannot be preserved safely."; emptyMap<String, Any?>()
            } else value
        }
        val fields = linkedMapOf<String, Any>("schema" to 1, "id" to input.card.toString(), "title" to input.title, "type" to input.type, "purpose" to "session", "status" to input.status, "tags" to input.tags)
        if (!input.summary.isNullOrBlank()) fields["summary"] = input.summary
        if (input.interpretation >= 2 && input.backText.isNotEmpty()) fields["backText"] = input.backText
        if (input.interpretation == 1 && input.backText.isNotEmpty()) errors += "Legacy encoding cannot contain authored back text."
        if (input.interpretation >= 2 && (retained["workbench"] as? Map<*, *>)?.containsKey("backText") == true)
            errors += "Historical retained metadata already contains backText. Preserve that evidence and create a fresh Draft to author a different back."
        if (input.interpretation >= 3 && input.quote.isNotEmpty()) fields["quote"] = input.quote
        if (input.interpretation < 3 && input.quote.isNotEmpty()) errors += "Historical encoding cannot contain authored quote text."
        if (input.interpretation >= 3 && (retained["workbench"] as? Map<*, *>)?.containsKey("quote") == true)
            errors += "Historical retained metadata already contains quote. Preserve that evidence and create a fresh Draft to author a quote."
        val root = retained.entries.filter { it.key != "workbench" }.associate { it.key to it.value }.toMutableMap()
        val unknown = (retained["workbench"] as? Map<*, *>)?.entries?.filter { it.key !in owned }?.associate { it.key to it.value } ?: emptyMap()
        root["workbench"] = unknown + fields
        val encoded = "---\n${dump(root)}---\n${input.body}"
        val parsed = markdown.parse(encoded, input.interpretation)
        val conflictingBody = WorkbenchFrontMatter().hasOwnedEnvelope(input.body)
        val issues = if (conflictingBody)
            parsed.classification.issues + ClassificationIssue("writing.body-envelope", "body", "The body must not contain a second front-matter envelope.") else parsed.classification.issues
        val classification = if (issues.any { it.severity == "error" }) parsed.classification.copy(metadata = null, issues = issues) else parsed.classification
        val links = parsed.links.map { link ->
            val d = linkDestination("draft.md", link.destination)
            val anchor = d.anchor?.takeIf { d.local && it in parsed.anchors }
            AuthoringLink(link.key, anchor, d.external, anchor == null && d.external == null)
        }
        errors += issues.filter { it.severity == "error" }.map { it.message }
        return EncodedAuthoring(encoded, AuthoredPreview(classification, parsed.sections, parsed.anchors, links), errors)
    }
    override fun inspect(input: AuthoredDocument) = encode(input).preview

    override fun links(path: String, body: String, sources: Map<String, String>, drafts: List<AuthoredTarget>, own: java.util.UUID) =
        resolvedLinks(path, "---\nworkbench: {}\n---\n$body",
            sources.map { (path, raw) -> AuthoredLinkTarget("source:$path", setOf(path), raw) } +
                drafts.map { AuthoredLinkTarget("draft:${it.id}", setOf(it.path), "---\nworkbench: {}\n---\n${it.body}", it.id, it.revision) }, own)

    override fun linkResolver(targets: List<AuthoredLinkTarget>): AuthoredLinkResolver {
        val byPath = targets.flatMap { target -> target.paths.map { it to target } }
            .groupBy({ it.first }, { it.second }).mapValues { (_, values) -> values.distinctBy { it.key } }
        val targetAnchors = mutableMapOf<String, Map<String, String>>()
        return AuthoredLinkResolver { path, raw, own ->
            val parsedBody = markdown.parse(raw)
            parsedBody.links.map { link ->
                val d = linkDestination(path, link.destination)
                fun result(kind: String, warning: String? = null, section: String? = null, target: AuthoredLinkTarget? = null) =
                    CheckedLink(link.key, link.destination, kind, d.path, d.anchor, section, d.external, target?.draft, target?.revision, warning)
                when {
                    !d.valid -> result("unsupported", "Unsupported or unsafe link: ${link.destination}")
                    d.external != null -> result("external")
                    d.local -> if (d.anchor == null || d.anchor in parsedBody.anchors) result("local", section = d.anchor?.let { parsedBody.anchors[it] })
                        else result("missing-anchor", "Missing local heading: ${d.anchor}")
                    else -> {
                        val candidates = byPath[d.path].orEmpty()
                        val target = candidates.singleOrNull()
                        when {
                            candidates.size > 1 || target?.conflict == true -> result("ambiguous", "Several Library identities claim ${d.path}, or the linked card has an identity conflict.")
                            target == null -> result("missing-document", "Missing document: ${d.path}.")
                            else -> {
                                val anchors = targetAnchors.getOrPut(target.key) { markdown.parse(target.markdown).anchors }
                                if (d.anchor != null && d.anchor !in anchors) result("missing-anchor", "Missing heading ${d.anchor} in the effective document at ${d.path}.", target = target)
                                else result(if (target.draft == null) "source" else if (target.draft == own) "self" else "draft",
                                    section = d.anchor?.let { anchors[it] }, target = target)
                            }
                        }
                    }
                }
            }
        }
    }
}
