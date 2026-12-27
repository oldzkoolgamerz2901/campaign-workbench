package workbench

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.springframework.core.io.support.PathMatchingResourcePatternResolver
import workbench.writing.WritingConfiguration
import workbench.writing.adapter.markdown.EnemyMarkdown
import workbench.writing.application.EnemyCatalogue
import workbench.writing.api.DraftAbility

class EnemyCatalogueTest : StringSpec({
    val catalogue = WritingConfiguration().enemyCatalogue()
    val enemies by lazy { catalogue.entries.getOrThrow().associate { it.name to it.stats } }

    "EN-01 packaged definitions cover every source grid, section and named entry" {
        val files = PathMatchingResourcePatternResolver().getResources("classpath*:enemies/**/*.md")
        files.size shouldBe 54
        val definitions = catalogue.entries.getOrThrow()
        definitions.size shouldBe 186
        definitions.map { it.id }.distinct().size shouldBe 186
        enemies.size shouldBe 186
        val names = mutableSetOf<String>()
        files.forEach { file ->
            val source = file.inputStream.bufferedReader().use { it.readText() }
            source.split(Regex("(?m)^## ")).filter { "**AC**" in it }.forEach { block ->
                val name = block.lineSequence().first().trim()
                names.add(name) shouldBe true
                val stats = enemies.getValue(name)
                stats.valid() shouldBe true
                val header = block.substringBefore("### ").split(Regex("\\r?\\n\\r?\\n"))
                    .filter { it.startsWith("**") }.joinToString(" ")
                val expected = Regex("\\*\\*([A-Za-z]+)\\*\\*(.*?)(?=\\*\\*|$)", RegexOption.DOT_MATCHES_ALL)
                    .findAll(header).associate { match ->
                        match.groupValues[1] to match.groupValues[2].replace("*", "").replace("ᵈ", "")
                            .replace(Regex("\\s+"), " ").trim().removeSuffix("·").trim()
                    }
                mapOf("AC" to stats.ac, "Initiative" to stats.initiative, "Speed" to stats.speed,
                    "HP" to stats.hp, "CR" to stats.cr, "Skills" to stats.skills, "Senses" to stats.senses,
                    "Languages" to stats.languages, "Gear" to stats.gear, "Immunities" to stats.immunities,
                    "Resistances" to stats.resistances, "Vulnerabilities" to stats.vulnerabilities)
                    .filterValues { it.isNotEmpty() } shouldBe expected
                stats.abilities.size shouldBe 6
                block.lineSequence().filter { it.startsWith("| STR") || it.startsWith("| INT") }.forEach { row ->
                    row.trim('|').split('|').map { it.replace("ᵈ", "").trim() }.chunked(4).forEach { (key, s, m, save) ->
                        stats.abilities[key] shouldBe DraftAbility(s, m, save)
                    }
                }
                stats.sections.map { it.title } shouldBe block.lineSequence().filter { it.startsWith("### ") }
                    .map { it.drop(4).trim() }.toList()
                val entries = stats.sections.flatMap { it.entries }.filter { it.name.isNotEmpty() }
                val bullets = block.substringBefore("\n*The first scan").substringBefore("\n---")
                    .split(Regex("(?m)^- ")).drop(1)
                entries.size shouldBe bullets.size
                entries.zip(bullets).forEach { (entry, bullet) ->
                    val original = bullet.substringBefore("\n### ").replace("**", "").replace("*", "")
                        .replace("ᵈ", "").replace("\n  - ", " ").trim().replace(Regex("\\s+"), " ")
                    "${entry.name}. ${entry.text}".replace(Regex("\\s+"), " ") shouldBe original
                }
            }
        }
        names shouldBe enemies.keys
    }

    "EN-07 preserve core values, defence, reactions, spells, numbered choices and legendary rules" {
        val goblin = enemies.getValue("Goblin Minion")
        listOf(goblin.ac, goblin.hp, goblin.initiative, goblin.speed, goblin.cr, goblin.gear) shouldBe
            listOf("12", "7 (2d6)", "+2 (12)", "30 ft.", "1/8 (XP 25; PB +2)", "Daggers (3)")
        enemies.getValue("Bandit Captain").sections.last().entries.single().name shouldBe "Parry"
        enemies.getValue("Mage").sections.toString() shouldContain "Fireball (level 4 version)"
        enemies.getValue("Archmage").sections.toString() shouldContain "Mind Blank (cast before combat)"
        enemies.getValue("Shadow Dragon").sections.toString() shouldContain "Shadow Breath (Recharge 5–6)"
        enemies.getValue("Ancient Red Dragon").sections.toString().also {
            it shouldContain "Legendary Action Uses: 3 (4 in Lair)"
            it shouldContain "91 (26d6)"
            it shouldContain "1/Day Each: Fireball (level 6 version), Scrying"
        }
        enemies.getValue("Unicorn").sections.last().entries.first().text shouldContain "regains all expended uses"
        enemies.getValue("Mercenary Captain").subtitle shouldBe "Medium Humanoid, Neutral"
        enemies.getValue("Giant Ape").hp shouldBe "168 (16d12 + 64)"
        enemies.getValue("Specter").immunities shouldContain "Prone, Restrained, Unconscious"
        enemies.getValue("Beholder Zombie").sections.toString() shouldContain "4. Disintegration Ray."
    }

    "EN-01 and EN-07 aquatic PDF entries retain source values and conditional mechanics" {
        val core = mapOf(
            "Merfolk Skirmisher" to listOf("11", "11 (2d8 + 2)", "+1 (11)", "10 ft., Swim 40 ft.", "1/8 (XP 25; PB +2)"),
            "Merfolk Wavebender" to listOf("14", "97 (15d8 + 30)", "+4 (14)", "10 ft., Swim 40 ft.", "6 (XP 2,300; PB +3)"),
            "Sahuagin Warrior" to listOf("12", "22 (4d8 + 4)", "+0 (10)", "30 ft., Swim 40 ft.", "1/2 (XP 100; PB +2)"),
            "Sahuagin Priest" to listOf("12", "38 (7d8 + 7)", "+0 (10)", "30 ft., Swim 40 ft.", "2 (XP 450; PB +2)"),
            "Sahuagin Baron" to listOf("16", "76 (9d10 + 27)", "+5 (15)", "30 ft., Swim 50 ft.", "5 (XP 1,800; PB +3)")
        )
        core.forEach { (name, values) ->
            val stats = enemies.getValue(name)
            listOf(stats.ac, stats.hp, stats.initiative, stats.speed, stats.cr) shouldBe values
        }
        enemies.getValue("Merfolk Skirmisher").sections.toString() shouldContain
            "Hit or Miss: The spear magically returns"
        enemies.getValue("Merfolk Wavebender").also {
            it.abilities.getValue("DEX") shouldBe DraftAbility("18", "+4", "+7")
            it.sections.toString() shouldContain "1/Day Each: Control Water, Create or Destroy Water"
            it.sections.last().entries.single().text shouldContain "pushed up to 30 feet"
        }
        listOf("Sahuagin Warrior", "Sahuagin Priest", "Sahuagin Baron").forEach { name ->
            enemies.getValue(name).also {
                it.resistances shouldBe "Acid, Cold"
                it.sections.first().entries[1].text shouldContain "once every 4 hours"
            }
        }
        enemies.getValue("Sahuagin Priest").also {
            it.sections.toString() shouldContain "2/Day Each: Hold Person, Tongues"
            it.sections.last().entries.single().name shouldBe "Fiendish Aid (2/Day)"
        }
        enemies.getValue("Sahuagin Baron").also {
            it.abilities.getValue("CON") shouldBe DraftAbility("16", "+3", "+6")
            it.sections.last().entries.single().text.also { blood ->
                blood shouldContain "10 (3d6) Acid damage"
                blood shouldContain "until it finishes a Short or Long Rest"
                blood shouldContain "regardless of interposing obstacles"
            }
        }
    }

    "EN-12 invalid blocks identify the source and creature and never publish a partial catalogue" {
        val path = "goblins/goblins.md"
        val source = javaClass.getResource("/enemies/$path")!!.readText()
        val reader = EnemyMarkdown()
        for (invalid in listOf(source.replaceFirst("**AC**", "**Unknown**"),
            source.replaceFirst("| DEX |", "| STR |"), source.replaceFirst("### Actions", "### Unknown"))) {
            shouldThrow<IllegalArgumentException> { reader.parse(path, invalid) }.message!! shouldContain "$path / Goblin Minion"
        }
        val definitions = reader.parse(path, source)
        var calls = 0
        val broken = EnemyCatalogue { calls++; definitions + definitions.first() }
        repeat(2) { broken.entries.exceptionOrNull()!!.message!! shouldContain "goblins--goblin-minion" }
        calls shouldBe 1
        EnemyCatalogue { emptyList() }.entries.isFailure shouldBe true
    }
})
