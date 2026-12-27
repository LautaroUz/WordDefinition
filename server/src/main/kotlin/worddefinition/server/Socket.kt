package worddefinition.server

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.launch

/** Carries text between one socket and the game. */
internal suspend fun DefaultWebSocketServerSession.serve(host: GameHost) {
    val session = Session()
    val sender = launch {
        for (text in session.outbox) send(Frame.Text(text))
        close()
    }
    try {
        for (frame in incoming) {
            if (frame is Frame.Text) host.receive(session, frame.readText())
        }
    } finally {
        host.closed(session)
        sender.cancel()
    }
}
