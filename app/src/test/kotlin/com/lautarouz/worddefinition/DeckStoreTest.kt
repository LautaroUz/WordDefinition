package com.lautarouz.worddefinition

import com.lautarouz.worddefinition.data.AddResult
import com.lautarouz.worddefinition.data.DeckStore
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeckStoreTest {
    private val directory: File = createTempDirectory().toFile()
    private val store = DeckStore(directory) { language ->
        """{"id":"base","language":"$language","cards":[{"id":"001","word":"Alpha-$language","definition":"First"}]}"""
    }

    @AfterTest
    fun clean() {
        directory.deleteRecursively()
    }

    private fun words(language: String = "en") = store.cards(language).map { it.word }

    @Test
    fun `the bundled deck is used until something changes`() {
        assertEquals(listOf("Alpha-en"), words())
        assertFalse(store.isModified("en"))
    }

    @Test
    fun `added words are saved per language`() {
        assertEquals(AddResult.ADDED, store.add("en", " Beta ", " Second "))

        assertEquals(listOf("Alpha-en", "Beta"), words())
        assertEquals(listOf("Alpha-es"), words("es"))
        assertTrue(store.isModified("en"))
    }

    @Test
    fun `words that would break the deck are refused`() {
        assertEquals(AddResult.EMPTY, store.add("en", "Beta", " "))
        assertEquals(AddResult.DUPLICATE, store.add("en", "alpha-EN", "Other"))
        assertEquals(AddResult.DEFINITION_HAS_WORD, store.add("en", "Beta", "A beta thing"))
        assertEquals(AddResult.TOO_LONG, store.add("en", "Beta", "x".repeat(201)))
        assertFalse(store.isModified("en"))
    }

    @Test
    fun `words can be deleted and the defaults restored`() {
        store.add("en", "Beta", "Second")
        store.delete("en", "001")
        assertEquals(listOf("Beta"), words())

        store.restore("en")

        assertEquals(listOf("Alpha-en"), words())
    }

    @Test
    fun `a damaged file falls back to the bundled deck`() {
        File(directory, "deck-en.json").writeText("{ nonsense")

        assertEquals(listOf("Alpha-en"), words())
    }
}
