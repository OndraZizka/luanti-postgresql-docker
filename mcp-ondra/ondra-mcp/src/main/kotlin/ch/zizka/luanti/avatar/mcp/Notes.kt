package ch.zizka.luanti.avatar.mcp

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Short notes an agent keeps between sessions: one line each, appended to `agents/<player>/notes.md` below [root]. The player
 * folder drops the trailing account number (`Mcp-haiku-3` -> `Mcp-haiku`), so a replacement account sees the old notes.
 */
internal class Notes(private val root: Path) {
    fun folderFor(player: String): String =
        player.replace(Regex("[^A-Za-z0-9_-]"), "_").replace(Regex("-\\d+$"), "").ifBlank { "player" }

    private fun file(player: String): Path = root.resolve("agents").resolve(folderFor(player)).resolve("notes.md")

    /** Appends [text] as one bullet line; throws [IllegalArgumentException] for an empty or too long note. */
    fun append(player: String, text: String): Map<String, Any?> {
        val line = text.replace(Regex("\\s+"), " ").trim()
        require(line.isNotEmpty()) { "the note is empty" }
        require(line.length <= MAX_LENGTH) { "the note has ${line.length} characters; at most $MAX_LENGTH, keep it to one short line" }
        val path = file(player)
        Files.createDirectories(path.parent)
        Files.writeString(path, "- $line\n", Charsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)
        return mapOf("saved" to line, "file" to "agents/${folderFor(player)}/notes.md", "notes_total" to lines(player).size)
    }

    /** The last [count] notes, oldest first. */
    fun tail(player: String, count: Int): Map<String, Any?> {
        val all = lines(player)
        return mapOf("notes" to all.takeLast(count), "count" to minOf(count, all.size), "notes_total" to all.size, "file" to "agents/${folderFor(player)}/notes.md")
    }

    private fun lines(player: String): List<String> {
        val path = file(player)
        if (!Files.isRegularFile(path)) return emptyList()
        return Files.readAllLines(path, Charsets.UTF_8).filter { it.isNotBlank() }.map { it.removePrefix("- ") }
    }

    companion object {
        const val MAX_LENGTH = 200
        const val MAX_TAIL = 200
    }
}
