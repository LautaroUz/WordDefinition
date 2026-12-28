package worddefinition.server

import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import worddefinition.game.Card
import worddefinition.game.Event
import worddefinition.game.GameConfig

private const val SECRET = "Zyzzyva secret meaning"

/** Plays through real sockets and checks the raw JSON each player receives. */
class GameSocketTest {
    private val host = GameHost(GameConfig(), (1..10).map { Card("$it", "Word $it", SECRET) })

    private class Player(val socket: DefaultClientWebSocketSession) {
        var token = ""
        var raw = ""
        lateinit var state: JsonObject

        suspend fun send(json: String) = socket.send(Frame.Text(json))

        private suspend fun read(): Pair<String, JsonObject> = withTimeout(5_000) {
            val text = (socket.incoming.receive() as Frame.Text).readText()
            text to protocolJson.parseToJsonElement(text).jsonObject
        }

        suspend fun error(): String {
            while (true) {
                val (_, json) = read()
                if (json.type == "error") return json.getValue("code").jsonPrimitive.content
            }
        }

        /** Reads until a message of this type arrives. */
        suspend fun next(type: String): String {
            while (true) {
                if (read().second.type == type) return type
            }
        }

        /** Reads until a state matches. */
        suspend fun await(matches: (JsonObject) -> Boolean): JsonObject {
            while (true) {
                val (text, json) = read()
                if (json.type == "joined") token = json.getValue("token").jsonPrimitive.content
                if (json.type == "state" && matches(json)) {
                    raw = text
                    state = json
                    return json
                }
            }
        }

        private val JsonObject.type get() = getValue("type").jsonPrimitive.content
    }

    private fun play(block: suspend ApplicationTestBuilder.(suspend () -> Player) -> Unit) = testApplication {
        application { gameModule({ null }, host) }
        val client = createClient { install(WebSockets) }
        block { Player(client.webSocketSession("/ws")) }
    }

    private val JsonObject.phase get() = getValue("phase").jsonPrimitive.content
    private val JsonObject.round get() = getValue("round").jsonObject
    private val JsonObject.options get() = round.getValue("options").jsonArray.map { it.jsonObject }
    private val JsonObject.players get() = getValue("players").jsonArray.map { it.jsonObject }
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private suspend fun join(connect: suspend () -> Player, name: String): Player =
        connect().also { player ->
            player.send("""{"type":"join","name":"$name"}""")
            player.await { true }
        }

    private suspend fun threeWriting(connect: suspend () -> Player): List<Player> {
        val players = listOf("Ana", "Bob", "Cal").map { join(connect, it) }
        host.send(Event.HostStart)
        players.forEach { p -> p.await { it.phase == "writing" } }
        return players
    }

    private suspend fun Player.submit(text: String) =
        send("""{"type":"submitDefinition","text":"$text"}""")

    private fun keys(element: JsonElement): Set<String> = when (element) {
        is JsonObject -> element.keys + element.values.flatMap { keys(it) }
        is JsonArray -> element.flatMap { keys(it) }.toSet()
        else -> emptySet()
    }

    @Test
    fun `while writing nobody sees the definition or what others wrote`() = play { connect ->
        val (ana, bob, cal) = threeWriting(connect)

        ana.submit("Ana private text")
        listOf(bob, cal).forEach { player ->
            player.await { state -> state.players.any { it.text("submitted") == "true" } }
            assertFalse(SECRET in player.raw)
            assertFalse("Ana private text" in player.raw)
        }
    }

    @Test
    fun `while voting nothing shows the real option, the authors or the votes`() = play { connect ->
        val players = threeWriting(connect)
        val (ana, bob, cal) = players
        ana.submit(SECRET)
        bob.submit("Bob fake")
        cal.submit("Cal fake")
        players.forEach { p -> p.await { it.phase == "voting" } }

        // Cal and Bob each see one option as theirs; Ana, who guessed right, sees none.
        assertEquals("true", ana.state.round.text("guessedRight"))
        assertTrue(ana.state.options.none { it.text("mine") == "true" })
        players.forEach { player ->
            assertEquals("null", player.state.getValue("reveal").toString())
            assertTrue(keys(player.state).none { it in setOf("real", "isReal", "authors", "voters", "correctGuessers") })
            assertTrue(player.state.options.all { it.keys == setOf("id", "text", "mine") })
            // Who has voted, or can't, is not sent.
            assertTrue(player.state.players.all { it.text("submitted") == "false" })
            // The definition appears as an option, and again only as Ana's own submission.
            assertEquals(if (player == ana) 2 else 1, player.raw.split(SECRET).size - 1)
        }
        val seen = players.map { p -> p.state.options.map { it.text("id") to it.text("text") } }
        assertEquals(1, seen.toSet().size)

        // Cal's vote reaches Cal only.
        val bobFake = bob.state.options.single { it.text("mine") == "true" }.text("id")
        cal.send("""{"type":"vote","optionId":"$bobFake"}""")
        cal.await { it.round.text("vote") == bobFake }
        val bobView = bob.await { true }
        assertEquals("null", bobView.round.getValue("vote").toString())
        assertEquals("null", bobView.getValue("reveal").toString())
    }

    @Test
    fun `the reveal shows authors, voters and points`() = play { connect ->
        val players = threeWriting(connect)
        val (ana, bob, cal) = players
        ana.submit("Ana fake")
        bob.submit("Bob fake")
        cal.submit("Cal fake")
        players.forEach { p -> p.await { it.phase == "voting" } }
        val real = ana.state.options.single { it.text("text") == SECRET }.text("id")
        val anaFake = ana.state.options.single { it.text("mine") == "true" }.text("id")

        ana.send("""{"type":"vote","optionId":"$real"}""")
        bob.send("""{"type":"vote","optionId":"$anaFake"}""")
        cal.send("""{"type":"vote","optionId":"$real"}""")

        val state = bob.await { it.phase == "reveal" }
        val reveal = state.getValue("reveal").jsonObject
        assertEquals(SECRET, reveal.text("definition"))
        val revealed = reveal.getValue("options").jsonArray.map { it.jsonObject }
        assertTrue("\"Ana\"" in revealed.single { it.text("id") == anaFake }.getValue("authors").toString())
        assertEquals(listOf("3", "0", "2"), state.players.map { it.text("score") })
    }

    @Test
    fun `a token brings the player back with what they had written`() = play { connect ->
        val (ana, bob) = threeWriting(connect)
        ana.submit("Ana fake")
        ana.await { it.round.text("submission") == "Ana fake" }
        val id = ana.state.text("you")
        ana.socket.close()

        val back = connect()
        back.send("""{"type":"join","name":"ignored","token":"${ana.token}"}""")
        val state = back.await { true }

        assertEquals(id, state.text("you"))
        assertEquals("Ana fake", state.round.text("submission"))
        assertEquals(ana.token, back.token)
        assertEquals(3, state.players.size)
        assertNotEquals("", bob.token)
    }

    @Test
    fun `a second connection for the same player replaces the first`() = play { connect ->
        val ana = join(connect, "Ana")

        val other = connect()
        other.send("""{"type":"join","name":"Ana","token":"${ana.token}"}""")
        other.await { true }

        assertEquals("REPLACED", ana.error())
        assertTrue(other.state.players.single().text("connected") == "true")
    }

    @Test
    fun `a ping is answered, joined or not`() = play { connect ->
        val player = connect()

        player.send("""{"type":"ping"}""")

        assertEquals("pong", player.next("pong"))
    }

    @Test
    fun `bad messages and early moves get an error`() = play { connect ->
        val player = connect()

        player.send("not json")
        assertEquals("BAD_MESSAGE", player.error())
        player.send("""{"type":"setReady","ready":true}""")
        assertEquals("NOT_JOINED", player.error())
        player.send("""{"type":"join","name":"   "}""")
        assertEquals("NAME_INVALID", player.error())
    }
}
