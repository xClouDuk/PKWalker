package com.pkwalker.shared.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpriteFilenameParserTest {

    @Test
    fun `parses normal and shiny paths cleanly across folder layouts`() {
        assertEquals(SpriteEntryKey(25, false), SpriteFilenameParser.parse("0025.png"))
        assertEquals(SpriteEntryKey(25, false), SpriteFilenameParser.parse("25.png"))
        assertEquals(SpriteEntryKey(25, true), SpriteFilenameParser.parse("0025_shiny.png"))
        assertEquals(SpriteEntryKey(1025, false), SpriteFilenameParser.parse("Normal/1025.png"))
        assertEquals(SpriteEntryKey(1025, true), SpriteFilenameParser.parse("Shiny/1025_shiny.png"))
        assertEquals(SpriteEntryKey(133, true), SpriteFilenameParser.parse("shiny/0133.png"))
        assertEquals(SpriteEntryKey(151, true), SpriteFilenameParser.parse("Sprites\\Shiny\\0151_SHINY.PNG"))
    }

    @Test
    fun `rejects out of range and non-numeric names and builds canonical filenames`() {
        assertNull(SpriteFilenameParser.parse("0000.png"))
        assertNull(SpriteFilenameParser.parse("1026.png"))
        assertNull(SpriteFilenameParser.parse("PIKACHU.png"))
        assertNull(SpriteFilenameParser.parse(""))

        assertEquals("0025.png", SpriteFilenameParser.canonicalFileName(25, isShiny = false))
        assertEquals("0025_shiny.png", SpriteFilenameParser.canonicalFileName(25, isShiny = true))
    }
}
