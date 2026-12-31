package ch.zizka.luanti.avatar.mcp

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NotesTest {
    private val root = Files.createTempDirectory("notes-test")

    @Test
    fun `the account number is dropped from the folder`() {
        val notes = Notes(root)
        assertEquals("Mcp-haiku", notes.folderFor("Mcp-haiku-3"))
        assertEquals("Mcp-6luna", notes.folderFor("Mcp-6luna-12"))
        assertEquals("OndraBot", notes.folderFor("OndraBot"))
    }

    @Test
    fun `notes are appended as lines and a later account sees them`() {
        val notes = Notes(root)
        notes.append("Mcp-haiku-2", "shelter at 100 5 -10")
        notes.append("Mcp-haiku-3", "trees   at\n80 7 48 are protected")
        val tail = notes.tail("Mcp-haiku-4", 15)
        assertEquals(listOf("shelter at 100 5 -10", "trees at 80 7 48 are protected"), tail["notes"])
        assertTrue(Files.readString(root.resolve("agents/Mcp-haiku/notes.md")).startsWith("- shelter"))
        assertEquals(listOf("trees at 80 7 48 are protected"), notes.tail("Mcp-haiku-3", 1)["notes"])
    }

    @Test
    fun `empty and long notes are rejected`() {
        val notes = Notes(root)
        assertFailsWith<IllegalArgumentException> { notes.append("Mcp-x-1", "  ") }
        assertFailsWith<IllegalArgumentException> { notes.append("Mcp-x-1", "a".repeat(201)) }
        notes.append("Mcp-x-1", "a".repeat(200))
    }
}
