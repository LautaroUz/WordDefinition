package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals

class DeckProblemsTest {
    private val good = Card("1", "Alpha", "First sample meaning")

    @Test
    fun `a valid deck has no problems`() {
        assertEquals(emptyList(), deckProblems(listOf(good, Card("2", "Beta", "Second meaning"))))
    }

    @Test
    fun `repeated ids and words are reported`() {
        val problems = deckProblems(listOf(good, good.copy(word = " alpha ")))

        assertEquals(listOf("duplicate id: 1", "duplicate word: alpha"), problems)
    }

    @Test
    fun `empty, self-describing and overlong definitions are reported`() {
        val problems = deckProblems(
            listOf(
                Card("1", "Alpha", " "),
                Card("2", "Beta", "A beta thing"),
                Card("3", "Gamma", "x".repeat(201)),
            )
        )

        assertEquals(
            listOf(
                "empty field in card '1'",
                "definition contains its word in card '2'",
                "definition too long in card '3'",
            ),
            problems,
        )
    }
}
