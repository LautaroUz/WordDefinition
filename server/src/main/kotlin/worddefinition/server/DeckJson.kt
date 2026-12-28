package worddefinition.server

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import worddefinition.game.Card

@Serializable
data class DeckFile(val id: String, val language: String, val cards: List<CardEntry>) {
    fun toCards(): List<Card> = cards.map { Card(it.id, it.word, it.definition) }
}

@Serializable
data class CardEntry(val id: String, val word: String, val definition: String)

private val deckWriter = Json { prettyPrint = true }

fun DeckFile.toJson(): String = deckWriter.encodeToString(this)

/** Throws if the text is not a deck. Check the cards with `deckProblems`. */
fun parseDeck(text: String): DeckFile = Json.decodeFromString(text)
