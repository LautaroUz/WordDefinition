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
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket

const val DEFAULT_PORT = 8080
private const val PORT_ATTEMPTS = 10
private const val HOST = "0.0.0.0"

fun Application.gameModule(assets: WebAssets) {
    routing {
        get("{path...}") {
            val path = call.parameters.getAll("path").orEmpty()
                .joinToString("/")
                .ifEmpty { "index.html" }
            val bytes = if (isSafeAssetPath(path)) assets.read(path) else null
            if (bytes == null) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                call.respondBytes(bytes, ContentType.defaultForFilePath(path))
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

fun createServer(assets: WebAssets, port: Int): EmbeddedServer<*, *> =
    embeddedServer(CIO, port = port, host = HOST) { gameModule(assets) }
