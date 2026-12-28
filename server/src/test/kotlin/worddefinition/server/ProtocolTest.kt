package worddefinition.server

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json

/** The same files are read by the web client's tests. */
class ProtocolTest {
    private fun fixtures(folder: String) =
        File(System.getProperty("fixturesDir"), folder).listFiles().orEmpty().toList()

    private fun tree(text: String) = Json.parseToJsonElement(text)

    @Test
    fun `every client fixture survives a round trip`() {
        val files = fixtures("client")
        assertEquals(6, files.size)
        files.forEach {
            val message = protocolJson.decodeFromString<ClientMessage>(it.readText())
            assertEquals(tree(it.readText()), tree(protocolJson.encodeToString(message)), it.name)
        }
    }

    @Test
    fun `every server fixture survives a round trip`() {
        val files = fixtures("server")
        assertEquals(5, files.size)
        files.forEach {
            val message = protocolJson.decodeFromString<ServerMessage>(it.readText())
            assertEquals(tree(it.readText()), tree(protocolJson.encodeToString(message)), it.name)
        }
    }
}
