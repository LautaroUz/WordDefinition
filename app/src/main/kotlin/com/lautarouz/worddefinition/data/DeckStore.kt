package com.lautarouz.worddefinition.data

import java.io.File
import java.io.IOException
import worddefinition.game.Card
import worddefinition.game.GameConfig
import worddefinition.game.deckProblems
import worddefinition.server.CardEntry
import worddefinition.server.DeckFile
import worddefinition.server.parseDeck
import worddefinition.server.toJson

enum class AddResult { ADDED, EMPTY, DUPLICATE, DEFINITION_HAS_WORD, TOO_LONG, FAILED }

/**
 * The words of each language. The bundled deck is used until the first change, which saves a copy
 * in [directory] that replaces it.
 */
class DeckStore(private val directory: File, private val bundled: (language: String) -> String) {
    private fun savedFile(language: String) = File(directory, "deck-$language.json")

    fun load(language: String): DeckFile {
        val saved = savedFile(language)
        if (saved.isFile) {
            try {
                return parseDeck(saved.readText())
            } catch (_: IOException) {
                // Fall back to the bundled deck.
            } catch (_: IllegalArgumentException) {
                // Same for a damaged file.
            }
        }
        return parseDeck(bundled(language))
    }

    fun cards(language: String): List<Card> = load(language).toCards()

    fun isModified(language: String): Boolean = savedFile(language).isFile

    fun add(language: String, word: String, definition: String): AddResult {
        val deck = load(language)
        val newWord = word.trim()
        val newDefinition = definition.trim()
        if (newWord.isEmpty() || newDefinition.isEmpty()) return AddResult.EMPTY
        if (deck.cards.any { it.word.trim().equals(newWord, ignoreCase = true) }) return AddResult.DUPLICATE
        if (newDefinition.contains(newWord, ignoreCase = true)) return AddResult.DEFINITION_HAS_WORD
        if (newDefinition.length > GameConfig().maxDefinitionLength) return AddResult.TOO_LONG

        val number = generateSequence(1) { it + 1 }.first { n -> deck.cards.none { it.id == "u$n" } }
        val changed = deck.copy(cards = deck.cards + CardEntry("u$number", newWord, newDefinition))
        check(deckProblems(changed.toCards()).isEmpty())
        return if (save(language, changed)) AddResult.ADDED else AddResult.FAILED
    }

    fun delete(language: String, cardId: String): Boolean {
        val deck = load(language)
        return save(language, deck.copy(cards = deck.cards.filter { it.id != cardId }))
    }

    fun restore(language: String): Boolean = savedFile(language).let { !it.exists() || it.delete() }

    /** Written aside first, so a failure never leaves half a deck. */
    private fun save(language: String, deck: DeckFile): Boolean = try {
        directory.mkdirs()
        val temporary = File(directory, "deck-$language.tmp")
        temporary.writeText(deck.toJson())
        temporary.renameTo(savedFile(language))
    } catch (_: IOException) {
        false
    }
}
