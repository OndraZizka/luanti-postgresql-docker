package ch.zizka.luanti.avatar.app

import ch.zizka.luanti.avatar.game.GameProfile
import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.mcp.AvatarMcpServer
import ch.zizka.luanti.avatar.mcp.serveStdio
import ch.zizka.luanti.avatar.skills.AvatarController
import ch.zizka.luanti.avatar.skills.ConnectionDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path

private val log = LoggerFactory.getLogger("ch.zizka.luanti.avatar.app.Main")

/** Same variable names as the Python luantibot, so luanti-autoplayer/opencode.json works unchanged. */
fun connectionFromEnvironment(env: Map<String, String>): ConnectionDefaults {
    val d = ConnectionDefaults()
    return ConnectionDefaults(
        host = env["LUANTI_HOST"]?.ifBlank { null } ?: d.host,
        port = env["LUANTI_PORT"]?.ifBlank { null }?.toInt() ?: d.port,
        username = env["LUANTI_USER"]?.ifBlank { null } ?: d.username,
        password = env["LUANTI_PASSWORD"] ?: d.password,
        greeting = env["ONDRA_GREETING"] ?: d.greeting,
        reflexes = env["ONDRA_REFLEXES"]?.lowercase()?.let { it !in setOf("0", "off", "false", "no") } ?: d.reflexes,
    )
}

/** The game rules to use; only Mineclonia exists so far, other ids fail loudly rather than silently misplay. */
fun profileFromEnvironment(env: Map<String, String>): () -> GameProfile {
    val game = env["ONDRA_GAME"]?.lowercase() ?: "mineclonia"
    require(game == "mineclonia") { "unknown ONDRA_GAME '$game'; supported: mineclonia" }
    val dir = knowledgeDir(env, game)
    val pack = if (dir == null) KnowledgePack.EMPTY else runCatching { KnowledgePack.load(dir) }.getOrElse {
        log.warn("could not read the knowledge pack in {}: {}", dir, it.message)
        KnowledgePack.EMPTY
    }
    if (dir == null) {
        log.warn("no knowledge pack found: recipes and mob facts are unavailable. Run scripts/dump-knowledge.sh or set ONDRA_KNOWLEDGE_DIR")
    } else {
        log.info("knowledge pack {}: {} recipes, {} mobs", dir, pack.recipes.all.size, pack.mobs.size)
    }
    return { MinecloniaProfile(pack) }
}

private fun knowledgeDir(env: Map<String, String>, game: String): Path? {
    env["ONDRA_KNOWLEDGE_DIR"]?.takeIf { it.isNotBlank() }?.let { return Path.of(it).takeIf { p -> Files.isDirectory(p) } }
    val jar = runCatching { Path.of(AvatarController::class.java.protectionDomain.codeSource.location.toURI()) }.getOrNull()
    val candidates = buildList {
        add(Path.of("knowledge", game))
        jar?.let { j -> generateSequence(j.parent) { it.parent }.take(6).forEach { add(it.resolve("knowledge").resolve(game)) } }
    }
    return candidates.firstOrNull { Files.isDirectory(it) && Files.exists(it.resolve("recipes.json")) }
}

fun main() {
    // stdout belongs to the MCP JSON-RPC stream. kotlin-logging prints a banner to System.out, so take the real
    // stream first and point System.out at stderr before any library initialises.
    val mcpOut = System.out
    System.setOut(System.err)

    val env = System.getenv()
    val defaults = connectionFromEnvironment(env)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val avatar = AvatarController(defaults, profileFromEnvironment(env), scope)
    log.info("MCP on stdio; default server {}@{}:{}", defaults.username, defaults.host, defaults.port)
    try {
        runBlocking { serveStdio(AvatarMcpServer(avatar, scope = scope).create(), System.`in`, mcpOut) }
    } finally {
        runBlocking { avatar.disconnect() }
        scope.cancel()
    }
}
