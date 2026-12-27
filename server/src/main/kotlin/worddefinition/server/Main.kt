package worddefinition.server

import java.io.File
import kotlin.concurrent.thread
import worddefinition.game.Event
import worddefinition.game.GameConfig
import worddefinition.game.deckProblems

private const val COMMANDS = "start, next, end, again, pause on, pause off"

/** The desktop server, for development. Arguments: web folder, deck folder, deck language. */
fun main(args: Array<String>) {
    val webDir = File(args.getOrElse(0) { "web/dist" })
    require(webDir.resolve("index.html").isFile) {
        "No web client in ${webDir.absolutePath}. Build it with: cd web && npm run build"
    }
    val deckFile = File(args.getOrElse(1) { "decks" }, "base-${args.getOrElse(2) { "en" }}.json")
    val deck = parseDeck(deckFile.readText()).toCards()
    check(deckProblems(deck).isEmpty()) { "Bad deck ${deckFile.name}: ${deckProblems(deck)}" }

    val config = GameConfig()
    val host = GameHost(config, deck)
    val port = freePort()
    println("Word Definition running at http://localhost:$port")
    println("Host commands: $COMMANDS")

    thread(isDaemon = true) {
        generateSequence(::readlnOrNull).forEach { line ->
            val event = when (line.trim().lowercase()) {
                "start" -> Event.HostStart
                "next" -> Event.HostNext
                "end" -> Event.HostEnd
                "again" -> Event.HostPlayAgain(config, deck)
                "pause on" -> Event.SetPauseOnDisconnect(true)
                "pause off" -> Event.SetPauseOnDisconnect(false)
                else -> null
            }
            if (event == null) println("Host commands: $COMMANDS") else host.send(event)
        }
    }
    createServer(DirectoryWebAssets(webDir), host, port).start(wait = true)
}
