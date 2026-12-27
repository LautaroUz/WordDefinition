package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class TextTest {
    @Test
    fun `definitions are trimmed, collapsed, capitalised and lose the final period`() {
        assertEquals("A small boat", normalizeDefinition("  a   small\n boat.  "))
    }

    @Test
    fun `only a single final period is dropped`() {
        assertEquals("Something...", normalizeDefinition("something..."))
        assertEquals("Why?", normalizeDefinition("why?"))
    }

    @Test
    fun `the first letter is capitalised after opening punctuation, but not after a number`() {
        assertEquals("¿Un barco?", normalizeDefinition("¿un barco?"))
        assertEquals("3 boats", normalizeDefinition("3 boats"))
    }

    @Test
    fun `spelling and accents are left alone`() {
        assertEquals("Un barko pequeño", normalizeDefinition("un barko pequeño"))
        assertNotEquals(comparisonKey("árbol"), comparisonKey("arbol"))
    }

    @Test
    fun `comparison ignores case, spaces, punctuation and how accents are encoded`() {
        assertEquals(comparisonKey("A boat, small!"), comparisonKey("a  BOAT small"))
        assertEquals(comparisonKey("caf\u00e9"), comparisonKey("cafe\u0301"))
    }
}
