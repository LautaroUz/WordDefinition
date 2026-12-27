package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals
import worddefinition.game.TestGame.Companion.started

class EndTest {
    private fun TestGame.playRound() {
        wait(90)
        send(Event.HostNext)
    }

    @Test
    fun `the game ends after the configured rounds`() {
        val game = started(config = GameConfig(rounds = 2))

        game.playRound()
        assertEquals(Phase.WRITING, game.phase)
        game.playRound()

        assertEquals(Phase.FINISHED, game.phase)
    }

    @Test
    fun `no card is drawn twice in a game`() {
        val game = started(config = GameConfig(rounds = 20))
        val cards = mutableListOf<Card>()

        repeat(20) {
            cards += game.round.card
            game.playRound()
        }

        assertEquals(20, cards.toSet().size)
    }

    @Test
    fun `the game ends when the deck runs out`() {
        val game = started(cards = 1)

        game.playRound()

        assertEquals(Phase.FINISHED, game.phase)
    }

    @Test
    fun `the host can end the game, even while paused`() {
        val game = started()
        game.drop("cal")
        game.wait(10)

        game.send(Event.HostEnd)

        assertEquals(Phase.FINISHED, game.phase)
        assertEquals(null, game.pause)
    }

    @Test
    fun `the highest score wins and ties are shared`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")
        game.vote("ana", game.realOption())
        game.vote("bob", game.realOption())
        game.wait(45)

        assertEquals(listOf("ana", "bob"), game.state.winners().map { it.name })
    }

    @Test
    fun `nobody new can join a finished game`() {
        val game = started()
        game.send(Event.HostEnd)

        assertEquals(Rejection.GAME_OVER, game.send(Event.Join(PlayerId("dan"), "dan")).rejection)
    }
}
