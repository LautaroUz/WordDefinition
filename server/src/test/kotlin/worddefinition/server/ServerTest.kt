package worddefinition.server

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.withCharset
import io.ktor.server.testing.testApplication
import java.io.File
import java.net.ServerSocket
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import worddefinition.game.GameConfig

class ServerTest {
    private fun host() = GameHost(GameConfig(), deck = emptyList())

    private val assets = WebAssets { path ->
        if (path == "index.html") "<p>hello</p>".toByteArray() else null
    }

    @Test
    fun `the root serves the client`() = testApplication {
        application { gameModule(assets, host()) }

        val response = client.get("/")

        assertEquals("<p>hello</p>", response.bodyAsText())
        assertEquals(ContentType.Text.Html.withCharset(Charsets.UTF_8), response.contentType())
    }

    @Test
    fun `an unknown file is not found`() = testApplication {
        application { gameModule(assets, host()) }

        assertEquals(HttpStatusCode.NotFound, client.get("/nope.js").status)
    }

    @Test
    fun `paths cannot leave the client folder`() {
        val base: File = createTempDirectory().toFile()
        val root = base.resolve("web").apply { mkdirs() }
        base.resolve("secret.txt").writeText("secret")

        assertNull(DirectoryWebAssets(root).read("../secret.txt"))
        assertFalse(isSafeAssetPath("a/../../secret.txt"))
        assertFalse(isSafeAssetPath("/etc/passwd"))
        base.deleteRecursively()
    }

    @Test
    fun `a taken port is skipped`() {
        ServerSocket(0).use { taken ->
            assertNotEquals(taken.localPort, freePort(taken.localPort))
        }
    }
}
