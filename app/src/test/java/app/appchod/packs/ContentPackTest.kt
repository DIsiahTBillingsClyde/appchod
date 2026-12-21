package app.appchod.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every content pack shipped in the app must pass the content rules. Runs in CI. */
class ContentPackTest {
    private val packFiles = File("src/main/assets/packs").listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }

    @Test fun `packs exist`() = assertTrue("no packs found", packFiles.size >= 6)

    @Test fun `every pack parses and passes the content rules`() {
        val problems = packFiles.flatMap { f ->
            runCatching { PackValidator.validate(ContentPacks.parse(f.readText())) }
                .getOrElse { listOf("${f.name}: ${it.message}") }
        }
        assertEquals("Content pack problems:\n" + problems.joinToString("\n"), emptyList<String>(), problems)
    }

    @Test fun `pack ids are unique`() {
        val ids = packFiles.map { ContentPacks.parse(it.readText()).id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun `validator catches untagged profanity and hate`() {
        val bad = Pack(
            "test", PackKind.INSULT, "Bad",
            entries = listOf(TextEntry("You absolute shit"), TextEntry("you retard", spicy = true)),
        )
        val problems = PackValidator.validate(bad)
        assertTrue(problems.any { "isn't tagged" in it })
        assertTrue(problems.any { "HATE" in it })
    }

    @Test fun `spicy entries are hidden unless spicy is allowed`() {
        val packs = ContentPacks(listOf(Pack("p", PackKind.SWEAR, "S", entries = listOf(TextEntry("Fiddlesticks!"), TextEntry("Holy shit!", spicy = true)))))
        assertEquals(1, packs.entries(PackKind.SWEAR, spicyAllowed = false).size)
        assertEquals(2, packs.entries(PackKind.SWEAR, spicyAllowed = true).size)
    }

    @Test fun `mad lib fills every slot`() {
        val t = MadLibTemplate("You {adj} {noun}.", mapOf("adj" to listOf("soggy"), "noun" to listOf("goose")))
        assertEquals(listOf("adj", "noun"), t.slotNames)
        assertEquals("You soggy goose.", t.fill(mapOf("adj" to "soggy", "noun" to "goose")))
    }
}
