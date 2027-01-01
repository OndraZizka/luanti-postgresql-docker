package ch.zizka.luanti.autoplayer

import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.system.exitProcess

private const val DEFAULT_PLAYER_NAME = "OndraBot"
private const val DEFAULT_PORT = 30000
private const val DEFAULT_TURNS = 1000
private const val MAX_TURNS = 1000
private const val DEFAULT_DURATION = "5m"
private const val DEFAULT_TIMEOUT_MINUTES = 180
private const val MAX_TIMEOUT_MINUTES = 180
private const val MAX_DURATION_SECONDS = MAX_TIMEOUT_MINUTES * 60L
private const val HEARTBEAT_SECONDS = 15L

private object PromptResourceAnchor

private data class FavoriteModel(
    val label: String,
    val reference: String,
)

private val favoriteModels = listOf(
    FavoriteModel("OpenCode GPT-6 Luna (high)", "opencode/gpt-6-luna#high"),
    FavoriteModel("Local Gemma 4 e4b", "ollama/gemma4:e4b"),
    FavoriteModel("Latest available Claude Haiku", "opencode/claude-haiku-5-5"),
    FavoriteModel("OpenCode free (DeepSeek v4.1 Flash)", "opencode/deepseek-v4.1-flash-free"),
)

private data class Options(
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val turns: Int,
    val durationSeconds: Long,
    val durationLabel: String,
    val timeoutMinutes: Int,
    val model: String?,
    val opencode: String,
    val promptFile: String?,
    val mcp: McpBackend,
)

private data class DurationSpec(
    val seconds: Long,
    val label: String,
)

fun main(args: Array<String>) {
    if (args.any { it == "--help" || it == "-h" }) {
        printUsage()
        return
    }

    val options = try {
        parseOptions(args)
    } catch (e: IllegalArgumentException) {
        System.err.println("Error: ${e.message}")
        printUsage()
        exitProcess(2)
    }

    try {
        runAutoplayer(options)
    } catch (e: Exception) {
        System.err.println("Autoplayer failed: ${e.message}")
        exitProcess(1)
    }
}

private fun parseOptions(args: Array<String>): Options {
    var host = "127.0.0.1"
    var port = DEFAULT_PORT
    var username = System.getenv("LUANTI_USER")?.takeIf { it.isNotBlank() } ?: DEFAULT_PLAYER_NAME
    var passwordArgument: String? = null
    var turns = DEFAULT_TURNS
    var durationText = DEFAULT_DURATION
    var timeoutMinutes = DEFAULT_TIMEOUT_MINUTES
    var model: String? = null
    var opencode = System.getenv("OPENCODE_BIN")?.takeIf { it.isNotBlank() } ?: "opencode"
    var promptFile: String? = null
    var mcp = McpBackend.fromId(System.getenv("AUTOPLAYER_MCP")?.takeIf { it.isNotBlank() } ?: "python")

    for (argument in args) {
        val separator = argument.indexOf('=')
        require(separator > 2) { "options must use --name=value syntax: $argument" }
        val option = argument.substring(0, separator)
        val value = argument.substring(separator + 1)
        when (option) {
            "--host" -> host = value
            "--port" -> port = value.toIntOrNull()
                ?: throw IllegalArgumentException("--port must be a number")
            "--user" -> username = value
            "--password" -> passwordArgument = value
            "--turns" -> turns = value.toIntOrNull()
                ?: throw IllegalArgumentException("--turns must be a number")
            "--duration" -> durationText = value
            "--timeout-minutes" -> timeoutMinutes = value.toIntOrNull()
                ?: throw IllegalArgumentException("--timeout-minutes must be a number")
            "--model" -> model = value
            "--opencode" -> opencode = value
            "--prompt-file" -> promptFile = value
            "--mcp" -> mcp = McpBackend.fromId(value)
            else -> throw IllegalArgumentException("Unknown option: $option")
        }
    }

    if (model.equals("CHOOSE", ignoreCase = true)) {
        model = chooseFavoriteModel()
    }

    if (username.equals("auto", ignoreCase = true)) {
        username = PlayerNames.fromModel(model ?: error("--user=auto derives the name from --model"))
    }

    require(host.isNotBlank()) { "--host cannot be empty" }
    require(port in 1..65535) { "--port must be between 1 and 65535" }
    require(username.matches(Regex("[A-Za-z0-9_-]{1,20}"))) {
        "--user must be 1..20 letters, numbers, underscores, or hyphens (Luanti's limit), or 'auto'"
    }
    require(turns in 1..MAX_TURNS) { "--turns must be between 1 and $MAX_TURNS" }
    val duration = parseDuration(durationText)
    require(timeoutMinutes in 1..MAX_TIMEOUT_MINUTES) {
        "--timeout-minutes must be between 1 and $MAX_TIMEOUT_MINUTES"
    }
    require(model == null || model.isNotBlank()) { "--model cannot be empty" }
    require(opencode.isNotBlank()) { "--opencode cannot be empty" }
    require(promptFile == null || promptFile.isNotBlank()) { "--prompt-file cannot be empty" }

    val password = passwordArgument ?: System.getenv("LUANTI_PASSWORD")
    require(!password.isNullOrBlank()) {
        "provide --password or set LUANTI_PASSWORD"
    }

    return Options(
        host, port, username, password, turns, duration.seconds, duration.label,
        timeoutMinutes, model, opencode, promptFile, mcp,
    )
}

private fun parseDuration(value: String): DurationSpec {
    val match = Regex("""^([0-9]+)([smh])$""", RegexOption.IGNORE_CASE)
        .matchEntire(value)
        ?: throw IllegalArgumentException(
            "--duration must be a positive whole number followed by s, m, or h (maximum 180m)"
        )
    val amount = match.groupValues[1].toLongOrNull()
        ?: throw IllegalArgumentException("--duration number is too large")
    val unit = match.groupValues[2].lowercase()
    val multiplier = when (unit) {
        "s" -> 1L
        "m" -> 60L
        "h" -> 3600L
        else -> error("validated duration unit became invalid")
    }
    require(amount > 0 && amount <= MAX_DURATION_SECONDS / multiplier) {
        "--duration must be greater than 0 and no more than 180 minutes"
    }
    return DurationSpec(amount * multiplier, "$amount$unit")
}

private fun chooseFavoriteModel(): String {
    println("Choose a favorite OpenCode model:")
    favoriteModels.forEachIndexed { index, model ->
        println("  ${index + 1}) ${model.label}  [${model.reference}]")
    }

    while (true) {
        print("Selection [1-${favoriteModels.size}]: ")
        System.out.flush()
        val selection = readlnOrNull()?.trim()
            ?: throw IllegalArgumentException("--model=CHOOSE requires interactive input")
        val index = selection.toIntOrNull()
        if (index != null && index in 1..favoriteModels.size) {
            return favoriteModels[index - 1].reference
        }
        println("Enter a number from 1 to ${favoriteModels.size}.")
    }
}

private fun runAutoplayer(options: Options) {
    val projectDir = Path.of(
        System.getProperty("autoplayer.projectDir", System.getProperty("user.dir"))
    ).toAbsolutePath().normalize()

    log("Checking project configuration under $projectDir.")
    require(Files.isRegularFile(projectDir.resolve("opencode.json"))) {
        "OpenCode config not found under $projectDir"
    }
    options.mcp.requireInstalled(projectDir)
    log("MCP backend: ${options.mcp.id}")

    log("OpenCode executable: ${options.opencode}")

    val command = mutableListOf(
        options.opencode,
        "--standalone",
        "--print-logs",
        "--log-level=debug",
        "run",
        "--format",
        "json",
        "--agent",
        "autoplayer",
        "--title",
        "${options.username} AI player",
    )
    if (options.model != null) {
        command += listOf("--model", options.model)
    }
    // AUTOPLAYER_CONTINUE=1 resumes the last session in this OpenCode database (a bot keeps one in testruns/<bot>/db);
    // OpenCode's own compaction (see opencode.json) keeps that conversation from growing without bound.
    if (System.getenv("AUTOPLAYER_CONTINUE") == "1") command += "--continue"
    val prompt = buildPrompt(
        options.turns,
        options.durationSeconds,
        options.durationLabel,
        options.promptFile,
        projectDir,
        options.mcp,
    )
    // The Kotlin MCP backend gets the long prompt as part of the agent's system prompt (OpenCode keeps that verbatim through compaction; the first
    // user message would be summarized away) and repeats it in the `connect` result (ONDRA_PROMPT_FILE); the user message only starts the run.
    val promptInSystem = options.mcp == McpBackend.ONDRA && System.getenv("AUTOPLAYER_PROMPT_IN_SYSTEM") != "0"
    val systemExtra = if (promptInSystem) prompt else null
    val promptFile = if (options.mcp == McpBackend.ONDRA && System.getenv("AUTOPLAYER_PROMPT_ON_CONNECT") != "0") {
        Files.createTempFile("autoplayer-prompt-", ".md").also { Files.writeString(it, redact(prompt, options.password)) }
    } else null
    command += if (promptInSystem) {
        "Your rules, the server notes and your plan are in your system instructions (read them first). The session lasts ${options.durationLabel}. " +
            "Begin now: connect, then follow the first steps of the plan."
    } else prompt

    log(
        "Run plan: player=${options.username}, server=${options.host}:${options.port}, " +
            "model=${options.model ?: "configured default"}, turns=${options.turns}, " +
            "duration=${options.durationLabel}, " +
        "timeout=${options.timeoutMinutes}m."
    )
    log(
        "Launching OpenCode agent 'autoplayer' with a private server so it receives " +
            "this run's Luanti connection settings."
    )
    logAiInput(prompt, options.password)

    val sessionStartedAt = System.nanoTime()

    fun runOnce(cmd: List<String>, minSessionSeconds: Long) {
        val processStartedAt = System.nanoTime()
        val process = startOpenCodeProcess(options, projectDir, cmd, minSessionSeconds, systemExtra, promptFile)
        log("OpenCode process started (pid=${process.pid()}); waiting for model and tool startup.")

        val lastOutputAt = AtomicLong(processStartedAt)
        val outputReader = streamOutput(process, "opencode", processStartedAt, options.password, lastOutputAt)
        var finished = false
        while (!finished) {
            val elapsedNanos = System.nanoTime() - processStartedAt
            val remainingMillis =
                options.timeoutMinutes.toLong() * 60_000 - TimeUnit.NANOSECONDS.toMillis(elapsedNanos)
            if (remainingMillis <= 0) {
                break
            }

            finished = process.waitFor(
                minOf(remainingMillis, HEARTBEAT_SECONDS * 1_000),
                TimeUnit.MILLISECONDS,
            )
            if (!finished) {
                val now = System.nanoTime()
                val elapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(now - processStartedAt)
                val quietSeconds = TimeUnit.NANOSECONDS.toSeconds(now - lastOutputAt.get())
                log("Still waiting (${elapsedSeconds}s elapsed; no OpenCode output for ${quietSeconds}s).")
            }
        }

        if (!finished) {
            log("OpenCode exceeded the ${options.timeoutMinutes}-minute timeout; stopping it.")
            stopProcess(process)
            outputReader.join(2_000)
            throw IllegalStateException("OpenCode exceeded the ${options.timeoutMinutes}-minute timeout")
        }

        outputReader.join(2_000)
        if (process.exitValue() != 0) {
            log("OpenCode exited with code ${process.exitValue()}.")
            throw IllegalStateException("OpenCode exited with code ${process.exitValue()}")
        }
        log("OpenCode run finished successfully.")
    }

    runOnce(command, options.durationSeconds)
    // A model that ends its turn early (gave up, trapped, "cannot disconnect yet") is resumed: the session is still on.
    var resumes = 0
    while (true) {
        val left = options.durationSeconds - TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - sessionStartedAt)
        if (left < RESUME_MIN_LEFT_SECONDS || resumes >= MAX_RESUMES) break
        resumes++
        log("The model ended its turn with ${left}s of the session left; resuming it (resume $resumes of $MAX_RESUMES).")
        val followUp = "Your session is not over: about $left seconds remain on the clock, and you may not stop before then. " +
            "Do not give up: read luantibot_wiki pages=[\"situations\"] for your situation, check luantibot_status (a `pit` field means dig, " +
            "column or ladder out), then do the next useful thing: wood, a pickaxe, a door, torches, iron. If you are not connected, connect first. " +
            "When the time is up, disconnect and give a short summary."
        runOnce(command.dropLast(1).filter { it != "--continue" } + "--continue" + followUp, left)
    }
}

private const val RESUME_MIN_LEFT_SECONDS = 45L
private const val MAX_RESUMES = 4

private fun startOpenCodeProcess(
    options: Options,
    projectDir: Path,
    command: List<String>,
    minSessionSeconds: Long = options.durationSeconds,
    systemExtra: String? = null,
    promptFile: Path? = null,
): Process {
    val process = ProcessBuilder(command)
        .directory(projectDir.toFile())
        .redirectErrorStream(true)
        .apply {
            environment()["LUANTI_HOST"] = options.host
            environment()["LUANTI_PORT"] = options.port.toString()
            environment()["LUANTI_USER"] = options.username
            environment()["LUANTI_PASSWORD"] = options.password
            environment()["ONDRA_MIN_SESSION_SECONDS"] = minSessionSeconds.toString()
            promptFile?.let { environment()["ONDRA_PROMPT_FILE"] = it.toString() }
            options.mcp.configOverlay(projectDir, systemExtra)?.let { environment()["OPENCODE_CONFIG_CONTENT"] = it }
        }
        .start()

    // The prompt is passed as a command argument; EOF stdin avoids the CLI waiting on an unused pipe.
    process.outputStream.close()
    return process
}

/** Adds up the token usage of the model steps of one OpenCode process and reports every [STEP] tokens passed. */
private class TokenMeter {
    private val totals = LongArray(5) // input, output, reasoning, cache read, cache write
    private var reported = 0L

    /** Reads the `tokens` object of a step_finish event; returns the lines to print for each 100000-token mark crossed. */
    fun add(json: String): List<String> {
        val start = jsonObjectFieldStart(json, "tokens", jsonObjectFieldStart(json, "part") ?: return emptyList()) ?: return emptyList()
        val tokens = json.substring(start)
        fun num(key: String) = Regex("\"$key\":(\\d+)").find(tokens)?.groupValues?.get(1)?.toLong() ?: 0L
        totals[0] += num("input"); totals[1] += num("output"); totals[2] += num("reasoning")
        totals[3] += num("read"); totals[4] += num("write")
        val sum = totals.sum()
        val lines = ArrayList<String>()
        while (reported + STEP <= sum) {
            reported += STEP
            lines += "TOKENS ${"%,d".format(reported)} passed (now ${"%,d".format(sum)}): input=${totals[0]} output=${totals[1]} " +
                "reasoning=${totals[2]} cache_read=${totals[3]} cache_write=${totals[4]}"
        }
        return lines
    }

    companion object { const val STEP = 100_000L }
}

/**
 * OpenCode's own log lines (`timestamp=... level=INFO ...`) are shown only from this level up; the default is WARN, so file
 * watchers, HTTP spans and events stay hidden. Set `AUTOPLAYER_LOG_LEVEL=debug` (or `info`) to see them. Other lines
 * (the AI conversation, tool calls, chat, errors without a level) are always shown.
 */
private val LOG_LEVELS = listOf("DEBUG", "INFO", "WARN", "ERROR")
private val MIN_LOG_LEVEL = LOG_LEVELS.indexOf((System.getenv("AUTOPLAYER_LOG_LEVEL") ?: "warn").uppercase().replace("WARNING", "WARN")).coerceAtLeast(0)
private val OPENCODE_LOG_LINE = Regex("^timestamp=\\S+ level=([A-Za-z]+)\\b")

private val LOG_FIELD = Regex("([A-Za-z][\\w.]*)=(\"(?:[^\"\\\\]++|\\\\.)*+\"|\\S+)")
private val LOG_TIME = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")

/** Shortens `timestamp=... level=WARN message="..." ...` to `HH:mm:ss WARN message: action [server=...]`, or null if it is no such line. */
private fun humanLogLine(line: String): String? {
    if (System.getenv("AUTOPLAYER_LOG_RAW") != null || !OPENCODE_LOG_LINE.containsMatchIn(line)) return null
    val fields = LOG_FIELD.findAll(line).associate { m ->
        val raw = m.groupValues[2]
        m.groupValues[1] to if (raw.startsWith("\"")) raw.substring(1, raw.length - 1).replace("\\\"", "\"").replace("\\\\", "\\") else raw
    }
    val time = fields["timestamp"]?.let { runCatching { java.time.Instant.parse(it).atZone(java.time.ZoneId.systemDefault()).format(LOG_TIME) }.getOrNull() } ?: return null
    val level = (fields["level"] ?: "INFO").uppercase().padEnd(5)
    val detail = listOfNotNull(
        fields["action"],
        fields["cause"],
        fields["error"],
        fields["status.error"],
        fields["errors"]?.let { Regex("\"message\":\"((?:[^\"\\\\]++|\\\\.)*+)\"").find(it)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: it },
    ).distinct().joinToString("; ")
    val where = listOfNotNull(fields["server"]?.let { "server=$it" }, fields["model"]?.let { "model=$it" }, fields["path"]?.let { "path=$it" })
    return buildString {
        append(time).append(' ').append(level).append(' ').append(fields["message"] ?: "")
        if (detail.isNotEmpty()) append(": ").append(detail)
        if (where.isNotEmpty()) append("  [").append(where.joinToString(" ")).append(']')
    }
}

private fun hiddenByLogLevel(line: String): Boolean {
    val level = OPENCODE_LOG_LINE.find(line)?.groupValues?.get(1)?.uppercase() ?: return false
    val rank = LOG_LEVELS.indexOf(level)
    return rank in 0 until MIN_LOG_LEVEL
}

private fun streamOutput(
    process: Process,
    name: String,
    startedAt: Long,
    password: String,
    lastOutputAt: AtomicLong? = null,
): Thread = Thread({
    val meter = TokenMeter()
    process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.forEach { line ->
            lastOutputAt?.set(System.nanoTime())
            val safeLine = redact(line, password)
            if (hiddenByLogLevel(safeLine)) return@forEach
            val elapsed = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt)
            val aiLine = formatAiEvent(safeLine, password)
            val chatLine = if (aiLine == null) formatChatLog(safeLine) else null
            if (safeLine.contains("\"type\":\"step_finish\"")) meter.add(safeLine).forEach { println(it) }
            if (aiLine != null) {
                println(if (aiLine.startsWith("STEP ")) "$aiLine t=${elapsed}s" else aiLine)
            } else if (chatLine != null) {
                println(chatLine)
            } else {
                println(try { humanLogLine(safeLine) } catch (e: Throwable) { null } ?: "[$name +${elapsed}s] $safeLine")
            }
            System.out.flush()
        }
    }
}, "$name-output").apply {
    isDaemon = true
    start()
}

private fun logAiInput(prompt: String, password: String) {
    println("AI <<<")
    println(redact(prompt, password))
    System.out.flush()
}

private fun formatAiEvent(line: String, password: String): String? {
    val json = line.trimStart()
    if (!json.startsWith("{")) return null
    val eventType = jsonStringField(json, "type") ?: return null
    val partStart = jsonObjectFieldStart(json, "part") ?: return null

    return when (eventType) {
        "text" -> {
            val text = jsonStringField(json, "text", partStart) ?: return null
            if (text.isEmpty()) null else "AI >>> ${redact(text, password)}"
        }
        "tool_use" -> {
            val tool = jsonStringField(json, "tool", partStart) ?: return null
            val stateStart = jsonObjectFieldStart(json, "state", partStart) ?: return null
            val status = jsonStringField(json, "status", stateStart) ?: return null
            val input = jsonRawField(json, "input", stateStart)
                ?.let { redact(it, password) } ?: "{}"
            // The agent's own game chat stands out: bold green, with blank lines around it.
            val said = if (tool.endsWith("_chat")) jsonStringField(input, "message") else null
            val shout = said?.let { "\nAI: \u001b[1;32m$it\u001b[0m\n" }.orEmpty()
            val call = "$shout\nAI -> MCP [tool call $tool] $input"
            when (status) {
                "completed" -> {
                    val output = jsonStringField(json, "output", stateStart)
                        ?.let { redact(it, password) }.orEmpty()
                    "$call\nAI <- MCP [tool result $tool]\n$output\n"
                }
                "error" -> {
                    val error = jsonStringField(json, "error", stateStart)
                        ?: jsonObjectFieldStart(json, "error", stateStart)
                            ?.let { jsonStringField(json, "message", it) }
                        ?.let { redact(it, password) }.orEmpty()
                    "$call\nAI <- MCP [tool error $tool]\n$error\n"
                }
                else -> call
            }
        }
        "step_start" -> "STEP start"
        "step_finish" -> {
            val reason = jsonStringField(json, "reason", partStart) ?: "?"
            val tokens = jsonObjectFieldStart(json, "tokens", partStart)?.let { json.substring(it) }.orEmpty()
            fun count(key: String) = Regex("\"$key\":(\\d+)").find(tokens)?.groupValues?.get(1) ?: "?"
            "STEP finish ($reason) tokens in=${count("input")} out=${count("output")} reasoning=${count("reasoning")} cache_read=${count("read")} cache_write=${count("write")}"
        }
        else -> null
    }
}

private fun jsonObjectFieldStart(json: String, key: String, fromIndex: Int = 0): Int? {
    val valueStart = jsonFieldValueStart(json, key, fromIndex) ?: return null
    return valueStart.takeIf { it < json.length && json[it] == '{' }?.plus(1)
}

private fun jsonStringField(json: String, key: String, fromIndex: Int = 0): String? {
    val start = jsonFieldValueStart(json, key, fromIndex) ?: return null
    return parseJsonString(json, start)?.first
}

private fun parseJsonString(json: String, start: Int): Pair<String, Int>? {
    if (start >= json.length || json[start] != '"') return null
    val value = StringBuilder()
    var index = start + 1
    while (index < json.length) {
        val character = json[index++]
        if (character == '"') return value.toString() to index
        if (character != '\\') {
            value.append(character)
            continue
        }
        if (index >= json.length) return null
        when (val escaped = json[index++]) {
            '"', '\\', '/' -> value.append(escaped)
            'b' -> value.append('\b')
            'f' -> value.append('\u000c')
            'n' -> value.append('\n')
            'r' -> value.append('\r')
            't' -> value.append('\t')
            'u' -> {
                if (index + 4 > json.length) return null
                val codeUnit = json.substring(index, index + 4).toIntOrNull(16) ?: return null
                value.append(codeUnit.toChar())
                index += 4
            }
            else -> return null
        }
    }
    return null
}

private fun jsonRawField(json: String, key: String, fromIndex: Int = 0): String? {
    val start = jsonFieldValueStart(json, key, fromIndex) ?: return null
    if (start >= json.length) return null
    if (json[start] == '"') {
        var index = start + 1
        var escaped = false
        while (index < json.length) {
            val character = json[index++]
            if (escaped) {
                escaped = false
            } else if (character == '\\') {
                escaped = true
            } else if (character == '"') {
                return json.substring(start, index)
            }
        }
        return null
    }
    if (json[start] == '{' || json[start] == '[') {
        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        for (index in start until json.length) {
            val character = json[index]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (character == '\\') {
                    escaped = true
                } else if (character == '"') {
                    inString = false
                }
                continue
            }
            when (character) {
                '"' -> inString = true
                '{' -> stack.addLast('}')
                '[' -> stack.addLast(']')
                '}', ']' -> {
                    if (stack.removeLastOrNull() != character) return null
                    if (stack.isEmpty()) return json.substring(start, index + 1)
                }
            }
        }
        return null
    }
    val end = json.indexOfAny(charArrayOf(',', '}', ']', '\n'), start)
        .let { if (it < 0) json.length else it }
    return json.substring(start, end).trimEnd()
}

private fun jsonFieldValueStart(json: String, key: String, fromIndex: Int): Int? {
    var index = fromIndex
    while (index < json.length && json[index].isWhitespace()) index++
    var depth = 1
    if (index < json.length && json[index] == '{') index++
    while (index < json.length) {
        when (json[index]) {
            '"' -> {
                val (field, afterString) = parseJsonString(json, index) ?: return null
                if (depth == 1) {
                    var colon = afterString
                    while (colon < json.length && json[colon].isWhitespace()) colon++
                    if (field == key && colon < json.length && json[colon] == ':') {
                        colon++
                        while (colon < json.length && json[colon].isWhitespace()) colon++
                        return colon
                    }
                }
                index = afterString
            }
            '{', '[' -> {
                depth++
                index++
            }
            '}', ']' -> {
                depth--
                if (depth == 0) return null
                index++
            }
            else -> index++
        }
    }
    return null
}

private fun formatChatLog(line: String): String? {
    val toolMarker = "luantibot_chat "
    val toolStart = line.indexOf(toolMarker)
    if (toolStart < 0) {
        val directStart = line.indexOf("CHAT >>> ")
        return if (directStart >= 0) line.substring(directStart) else null
    }

    val keyStart = line.indexOf("\"message\"", toolStart + toolMarker.length)
    if (keyStart < 0) return null
    val colon = line.indexOf(':', keyStart + "\"message\"".length)
    if (colon < 0) return null
    val quote = line.indexOf('"', colon + 1)
    if (quote < 0) return null

    val message = StringBuilder()
    var index = quote + 1
    while (index < line.length) {
        val character = line[index++]
        if (character == '"') return "CHAT >>> $message"
        if (character != '\\') {
            message.append(character)
            continue
        }
        if (index >= line.length) return null
        when (val escaped = line[index++]) {
            '"', '\\', '/' -> message.append(escaped)
            'b' -> message.append('\b')
            'f' -> message.append('\u000c')
            'n' -> message.append('\n')
            'r' -> message.append('\r')
            't' -> message.append('\t')
            'u' -> {
                if (index + 4 > line.length) return null
                val codeUnit = line.substring(index, index + 4).toIntOrNull(16) ?: return null
                message.append(codeUnit.toChar())
                index += 4
            }
            else -> return null
        }
    }
    return null
}

private fun stopProcess(process: Process) {
    process.destroy()
    if (!process.waitFor(5, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        process.waitFor()
    }
}

private fun redact(value: String, password: String): String =
    if (password.isEmpty()) value else value.replace(password, "[REDACTED]")

private fun log(message: String) {
    val timestamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    println("[$timestamp autoplayer] $message")
    System.out.flush()
}

private fun buildPrompt(
    turns: Int,
    durationSeconds: Long,
    durationLabel: String,
    promptFile: String?,
    projectDir: Path,
    mcp: McpBackend,
): String {
    val tutorial = checkNotNull(
        PromptResourceAnchor::class.java.getResourceAsStream("/luanti-survival-tutorial.md")
    ) { "Luanti survival tutorial resource is missing" }
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }
        .trim()
    val strategies = checkNotNull(
        PromptResourceAnchor::class.java.getResourceAsStream("/common-minecraft-strategies.md")
    ) { "Common Minecraft strategies resource is missing" }
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }
        .trim()
    val defaultPrompt = checkNotNull(
        PromptResourceAnchor::class.java.getResourceAsStream("/default-prompt.md")
    ) { "Default prompt resource default-prompt.md is missing" }
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }
        .replace("{{turns}}", turns.toString())
        .replace("{{duration}}", durationLabel)
        .replace("{{duration_seconds}}", durationSeconds.toString())
        .trim()

    val prompt = mcp.render("$tutorial\n\n---\n\n$strategies\n\n---\n\n${mcp.guide()}\n\n---\n\n$defaultPrompt")
    if (promptFile == null) return prompt

    val requestedPath = Path.of(promptFile)
    val resolvedPath = if (requestedPath.isAbsolute) {
        requestedPath.normalize()
    } else {
        projectDir.resolve(requestedPath).normalize()
    }
    require(Files.isRegularFile(resolvedPath) && Files.isReadable(resolvedPath)) {
        "Custom prompt file is not a readable file: $resolvedPath"
    }

    val customPrompt = Files.readString(resolvedPath, Charsets.UTF_8)
        .replace("{{duration}}", durationLabel)
        .replace("{{duration_seconds}}", durationSeconds.toString())
        .trim()
    require(customPrompt.isNotEmpty()) { "Custom prompt file is empty: $resolvedPath" }

    return "$prompt\n\n---\n\n## Additional prompt\n\n${mcp.render(customPrompt)}"
}

private fun printUsage() {
    println(
        """
        Usage:
          mvn compile exec:java -Dexec.args="--host=HOST --password=PASSWORD [options]"

        Options:
          --host=HOST                   Luanti host (default: 127.0.0.1)
          --port=PORT                   Luanti UDP port (default: 30000)
          --user=NAME                   Luanti account (default: LUANTI_USER or $DEFAULT_PLAYER_NAME)
          --password=PASSWORD           Luanti account password
          --turns=N                     AI decision rounds, 1..$MAX_TURNS (default: $DEFAULT_TURNS)
          --duration=N[s|m|h]           Time to stay connected, 1s..180m (default: $DEFAULT_DURATION)
          --timeout-minutes=N           Whole-run timeout, 1..$MAX_TIMEOUT_MINUTES (default: $DEFAULT_TIMEOUT_MINUTES)
          --model=PROVIDER/MODEL[#VARIANT] OpenCode model; CHOOSE prompts for a favorite
          --opencode=PATH               OpenCode executable (default: OPENCODE_BIN or opencode)
          --prompt-file=PATH            Append a custom prompt file (relative to this module or absolute)
          --mcp=python|ondra            Game-control MCP backend (default: AUTOPLAYER_MCP or python)
          (env) AUTOPLAYER_LOG_LEVEL=debug|info|warn|error   Show OpenCode's own log lines from this level up (default: warn)
          --help                        Show this help

        LUANTI_PASSWORD may be used instead of --password=PASSWORD.
        """.trimIndent()
    )
}
