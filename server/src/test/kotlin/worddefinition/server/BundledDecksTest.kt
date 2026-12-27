package worddefinition.server

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import worddefinition.game.deckProblems

class BundledDecksTest {
    private val decks = File(System.getProperty("decksDir"))
        .listFiles { file -> file.extension == "json" }.orEmpty()
        .map { parseDeck(it.readText()) }

    @Test
    fun `there is a deck for English and one for Spanish`() {
        assertEquals(listOf("en", "es"), decks.map { it.language }.sorted())
    }

    @Test
    fun `every bundled deck is valid`() {
        decks.forEach { deck ->
            assertTrue(deck.cards.isNotEmpty())
            assertEquals(emptyList(), deckProblems(deck.toCards()), deck.language)
        }
    }
}
