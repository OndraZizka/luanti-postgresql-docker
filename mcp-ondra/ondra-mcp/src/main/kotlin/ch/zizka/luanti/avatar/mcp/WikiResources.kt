package ch.zizka.luanti.avatar.mcp

import java.net.URI
import java.nio.file.FileSystemAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path

/** Access to the static pages under `META-INF/wiki/`, from a plain directory (tests, IDE) or from inside a jar. */
internal object WikiResources {
    private const val ROOT = "META-INF/wiki"

    /** The text of the resource [path] below the wiki root, or null when it does not exist. */
    fun read(path: String): String? =
        WikiResources::class.java.classLoader.getResourceAsStream("$ROOT/$path")
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText().trim() }

    /** Names of the files in the folder [directory] below the wiki root that end with [suffix], without it, sorted. */
    fun names(directory: String, suffix: String): List<String> {
        val uri: URI = WikiResources::class.java.classLoader.getResource("$ROOT/$directory")?.toURI() ?: return emptyList()
        return withPath(uri, "/$ROOT/$directory") { folder ->
            Files.list(folder).use { entries ->
                entries.map { it.fileName.toString() }.filter { it.endsWith(suffix) }.map { it.removeSuffix(suffix) }.sorted().toList()
            }
        }
    }

    private fun <T> withPath(uri: URI, inJar: String, block: (Path) -> T): T {
        if (uri.scheme != "jar") return block(Path.of(uri))
        val system = try {
            FileSystems.newFileSystem(uri, emptyMap<String, Any>())
        } catch (_: FileSystemAlreadyExistsException) {
            return block(FileSystems.getFileSystem(uri).getPath(inJar))
        }
        return system.use { block(it.getPath(inJar)) }
    }
}
