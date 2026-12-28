package worddefinition.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.defaultForFilePath
import io.ktor.server.application.Application
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.application.install
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket

const val DEFAULT_PORT = 8080
private const val PORT_ATTEMPTS = 10
private const val HOST = "0.0.0.0"

/** Client messages are tiny. Anything bigger is not from our client. */
private const val MAX_FRAME_BYTES = 8L * 1024

fun Application.gameModule(assets: WebAssets, host: GameHost) {
    // A phone that sleeps often leaves its socket half open, so it has to be probed.
    install(WebSockets) {
        pingPeriod = 5.seconds
        timeout = 5.seconds
        maxFrameSize = MAX_FRAME_BYTES
    }
    launch { host.run() }
    routing {
        webSocket("/ws") { serve(host) }
        get("{path...}") {
            val path = call.parameters.getAll("path").orEmpty()
                .joinToString("/")
                .ifEmpty { "index.html" }
            val bytes = if (isSafeAssetPath(path)) assets.read(path) else null
            if (bytes == null) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                val type = if (path.endsWith(".webmanifest")) {
                    ContentType("application", "manifest+json")
                } else {
                    ContentType.defaultForFilePath(path)
                }
                call.respondBytes(bytes, type)
            }
        }
    }
}

/** The first free port from [first] upwards. */
fun freePort(first: Int = DEFAULT_PORT): Int =
    (first until first + PORT_ATTEMPTS).firstOrNull { port ->
        try {
            ServerSocket().use { it.bind(InetSocketAddress(HOST, port)) }
            true
        } catch (_: IOException) {
            false
        }
    } ?: error("No free port from $first to ${first + PORT_ATTEMPTS - 1}")

/** A started server, for callers that shouldn't need to know about Ktor. */
class RunningServer(val port: Int, private val engine: EmbeddedServer<*, *>) {
    /** Blocks until the connections are closed. */
    fun stop() = engine.stop(500, 1000)
}

/** Starts serving on the first free port and returns at once. */
fun startServer(assets: WebAssets, host: GameHost): RunningServer {
    val port = freePort()
    return RunningServer(port, createServer(assets, host, port).also { it.start(wait = false) })
}

fun createServer(assets: WebAssets, host: GameHost, port: Int): EmbeddedServer<*, *> =
    embeddedServer(CIO, port = port, host = HOST) { gameModule(assets, host) }
