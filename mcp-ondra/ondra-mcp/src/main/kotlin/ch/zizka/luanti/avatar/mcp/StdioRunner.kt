package ch.zizka.luanti.avatar.mcp

import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream

/** How long requests already read may still finish after stdin has ended. */
const val STDIN_EOF_GRACE_MILLIS: Long = 1_500

/**
 * Serves [server] on [input]/[output] until the client closes the pipe. [output] must carry nothing but JSON-RPC:
 * the caller passes the real stdout here and redirects `System.out` away (see the app's `main`), because some
 * libraries print banners to it.
 *
 * The SDK reports a closed transport through a callback that can only be registered after the session exists, so a
 * pipe that ends immediately (or a client that sends its requests and closes) can close the transport *before* the
 * callback is registered and the process would then wait forever. This function therefore watches [input] for its end
 * itself, lets requests already read finish for [STDIN_EOF_GRACE_MILLIS], and closes the session.
 */
suspend fun serveStdio(server: Server, input: InputStream = System.`in`, output: OutputStream = System.out) {
    val inputEnded = CompletableDeferred<Unit>()
    val watched = object : FilterInputStream(input) {
        override fun read(): Int = super.read().also { if (it < 0) inputEnded.complete(Unit) }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it < 0) inputEnded.complete(Unit) }
    }
    val transport = StdioServerTransport(watched.asSource().buffered(), output.asSink().buffered())
    val session = server.createSession(transport)
    val closed = CompletableDeferred<Unit>()
    session.onClose { closed.complete(Unit) }

    select {
        closed.onAwait { }
        inputEnded.onAwait { }
    }
    withTimeoutOrNull(STDIN_EOF_GRACE_MILLIS) { closed.await() }
    runCatching { session.close() }
}
