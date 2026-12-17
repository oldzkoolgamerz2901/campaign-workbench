package workbench.writing.adapter.markdown

import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.*
import org.commonmark.parser.Parser
import org.springframework.core.io.support.PathMatchingResourcePatternResolver
import workbench.writing.api.*
import workbench.writing.application.EnemyDefinition

/** The library uses one level-two heading per creature, interspersed with lore headings. */
internal class EnemyMarkdown {
    private val parser = Parser.builder().extensions(listOf(TablesExtension.create())).build()
    private val headings = Regex("(?m)^## (.+)$")
    private val labels = setOf("AC", "Initiative", "HP", "Speed", "Skills", "Gear", "Resistances",
        "Immunities", "Vulnerabilities", "Senses", "Languages", "CR")
    private val sections = setOf("Actions", "Traits", "Bonus Actions", "Reactions", "Legendary Actions")

    fun load(): List<EnemyDefinition> =
        PathMatchingResourcePatternResolver().getResources("classpath*:enemies/**/*.md").flatMap { resource ->
            val path = resource.url.toString().substringAfterLast("/enemies/")
            parse(path, resource.inputStream.bufferedReader().use { it.readText() })
        }

    fun parse(path: String, markdown: String): List<EnemyDefinition> {
        val matches = headings.findAll(markdown).toList()
        return matches.mapIndexedNotNull { i, match ->
            val body = markdown.substring(match.range.last + 1, matches.getOrNull(i + 1)?.range?.first ?: markdown.length)
            if ("**AC**" !in body && "**HP**" !in body && "| STR |" !in body && "### Actions" !in body)
                return@mapIndexedNotNull null
            val name = match.groupValues[1].trim()
            try {
                val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                require(slug.isNotEmpty()) { "Empty enemy identifier" }
                val id = path.substringBefore('/') + "--" + slug
                EnemyDefinition(id, name, stats(parser.parse(body).children()))
            } catch (e: Exception) {
                throw IllegalArgumentException("$path / $name: ${e.message}", e)
            }
        }.also { require(it.isNotEmpty()) { "No stat blocks in $path" } }
    }

    private fun stats(nodes: List<Node>): DraftStats {
        val identity = nodes.first()
        val subtitle = identity.firstChild
        require(subtitle is Emphasis && subtitle.plain().isNotBlank()) { "Missing creature subtitle" }
        require(subtitle.next == null || (subtitle.next as? Text)?.literal?.startsWith(" — base:") == true) {
            "Unexpected content after creature subtitle"
        }
        val header = nodes.drop(1).takeWhile { it !is Heading }
        val fields = mutableMapOf<String, String>()
        for (node in header) when (node) {
            is BlockQuote, is TableBlock -> Unit // transcription and reskin notes, or the grid below
            is Paragraph -> {
                if ((node.firstChild as? Text)?.literal?.startsWith("ᵈ ") == true ||
                    node.plain() == "No Traits, Bonus Actions or Reactions.") continue
                var key = ""
                for (part in node.children()) {
                    if (part is StrongEmphasis) {
                        key = part.plain()
                        require(key in labels && fields.put(key, "") == null) { "Unknown or duplicate field $key" }
                    } else {
                        require(key.isNotEmpty()) { "Unexpected header: ${part.plain()}" }
                        fields[key] = fields.getValue(key) + part.plain()
                    }
                }
            }
            else -> error("Unexpected header block $node")
        }
        fields.replaceAll { key, value ->
            value.trim().removeSuffix("·").trim().also { require(it.isNotEmpty()) { "Empty $key" } }
        }
        val table = requireNotNull(header.filterIsInstance<TableBlock>().singleOrNull()) { "Expected one ability grid" }
        return DraftStats(
            subtitle = subtitle.plain(), ac = fields.getValue("AC"), hp = fields.getValue("HP"),
            speed = fields.getValue("Speed"), initiative = fields.getValue("Initiative"), cr = fields.getValue("CR"),
            skills = fields["Skills"].orEmpty(), vulnerabilities = fields["Vulnerabilities"].orEmpty(),
            resistances = fields["Resistances"].orEmpty(), immunities = fields["Immunities"].orEmpty(),
            gear = fields["Gear"].orEmpty(), senses = fields.getValue("Senses"), languages = fields.getValue("Languages"),
            abilities = abilities(table), sections = parseSections(nodes.drop(1 + header.size))
        )
    }

    private fun parseSections(blocks: List<Node>): List<DraftStatSection> {
        val groups = mutableListOf<DraftStatSection>()
        var i = 0
        while (i < blocks.size) {
            val heading = blocks[i++]
            if (heading is ThematicBreak) {
                require(i == blocks.size) { "Unexpected content after separator" }
                break
            }
            require(heading is Heading && heading.level == 3) { "Expected section heading, found $heading" }
            val title = heading.plain()
            require(title in sections && groups.none { it.title == title }) { "Unknown or duplicate section $title" }
            val entries = mutableListOf<DraftStatEntry>()
            while (i < blocks.size && blocks[i] !is Heading && blocks[i] !is ThematicBreak) {
                when (val block = blocks[i++]) {
                    is BulletList -> block.children().forEach { entries.add(entry(it)) }
                    is Paragraph -> {
                        // The Specter ends with an italic footnote citing a scan filename.
                        val note = block.firstChild
                        if (note is Emphasis && note.next == null &&
                            note.children().any { it is Code && it.literal.startsWith("scans/") }) continue
                        require(title == "Legendary Actions") { "Unexpected paragraph in $title" }
                        entries.add(DraftStatEntry(text = block.plain()))
                    }
                    else -> error("Unexpected block in $title: $block")
                }
            }
            require(entries.any { it.name.isNotBlank() }) { "Missing entries in $title" }
            groups.add(DraftStatSection(title, java.util.List.copyOf(entries)))
        }
        require(groups.any { it.title == "Actions" }) { "Missing Actions" }
        return java.util.List.copyOf(groups)
    }

    private fun abilities(table: TableBlock): Map<String, DraftAbility> {
        val rows = table.children().flatMap { it.children() }.map { row -> row.children().map { it.plain().trim() } }
        require(rows.first() == List(3) { listOf("", "Score", "Mod", "Save") }.flatten()) { "Unknown ability columns" }
        val cells = rows.drop(1).flatten().chunked(4)
        require(cells.map { it.first() } == listOf("STR", "DEX", "CON", "INT", "WIS", "CHA") &&
            cells.all { it.size == 4 && it.none(String::isBlank) }) { "Invalid ability grid" }
        return java.util.Map.copyOf(cells.associate { (key, score, mod, save) -> key to DraftAbility(score, mod, save) })
    }

    private fun entry(item: Node): DraftStatEntry {
        val label = item.firstChild.firstChild
        require(label is StrongEmphasis) { "Expected named entry" }
        val name = label.plain().removeSuffix(".")
        val text = item.plain().removePrefix(label.plain()).trim()
        require(name.isNotEmpty() && text.isNotEmpty()) { "Incomplete entry: $name" }
        return DraftStatEntry(name, text)
    }

    private fun Node.children() = generateSequence(firstChild) { it.next }.toList()

    // Flatten emphasis but retain numbered choices, spell frequencies and casting exceptions.
    private fun Node.plain(): String = when (this) {
        is Text -> literal.replace("ᵈ", "")
        is SoftLineBreak, is HardLineBreak -> " "
        is Paragraph, is Heading, is Emphasis, is StrongEmphasis, is org.commonmark.ext.gfm.tables.TableCell ->
            children().joinToString("") { it.plain() }
        is ListItem, is BulletList -> children().joinToString("\n") { it.plain() }
        is OrderedList -> children().mapIndexed { i, child -> "${i + 1}. ${child.plain()}" }.joinToString("\n")
        else -> error("Unsupported Markdown: $this")
    }
}
