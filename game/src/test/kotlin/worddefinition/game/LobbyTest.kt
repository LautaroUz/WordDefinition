package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LobbyTest {
    private fun lobby(vararg names: String = arrayOf("ana", "bob", "cal")) = TestGame().apply { join(*names) }

    @Test
    fun `names must be unique, non-empty and at most 20 characters`() {
        val game = lobby("ana")

        fun rejection(name: String) = game.send(Event.Join(PlayerId("new"), name)).rejection
        assertEquals(Rejection.NAME_TAKEN, rejection(" ANA "))
        assertEquals(Rejection.NAME_INVALID, rejection("   "))
        assertEquals(Rejection.NAME_INVALID, rejection("x".repeat(21)))
        assertNull(rejection("x".repeat(20)))
    }

    @Test
    fun `the game starts 5 seconds after three players are ready`() {
        val game = lobby()
        game.ready("ana", "bob", "cal")

        game.wait(4)
        assertEquals(Phase.LOBBY, game.phase)
        game.wait(1)

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(1, game.round.number)
    }

    @Test
    fun `two ready players are not enough`() {
        val game = lobby("ana", "bob")
        game.ready("ana", "bob")

        assertNull(game.state.lobbyCountdown)
        assertEquals(Rejection.NOT_ENOUGH_PLAYERS, game.send(Event.HostStart).rejection)
    }

    @Test
    fun `nobody can un-ready once the countdown is running`() {
        val game = lobby()
        game.ready("ana", "bob", "cal")

        val step = game.send(Event.SetReady(PlayerId("ana"), false))

        assertEquals(Rejection.ALREADY_STARTING, step.rejection)
        assertNotNull(game.state.lobbyCountdown)
    }

    @Test
    fun `a player can un-ready while others are still missing`() {
        val game = lobby("ana", "bob")
        game.ready("ana", "bob")

        assertNull(game.send(Event.SetReady(PlayerId("ana"), false)).rejection)
    }

    @Test
    fun `a new player cancels the countdown, and then anyone can un-ready`() {
        val game = lobby()
        game.ready("ana", "bob", "cal")

        game.join("dan")

        assertNull(game.state.lobbyCountdown)
        assertNull(game.send(Event.SetReady(PlayerId("ana"), false)).rejection)
    }

    @Test
    fun `someone leaving restarts the countdown`() {
        val game = lobby("ana", "bob", "cal", "dan")
        game.ready("ana", "bob", "cal", "dan")
        game.wait(3)

        game.leave("dan")
        assertNotNull(game.state.lobbyCountdown)
        game.wait(4)
        assertEquals(Phase.LOBBY, game.phase)
        game.wait(1)

        assertEquals(Phase.WRITING, game.phase)
    }

    @Test
    fun `settings changed in the lobby apply to the game about to start`() {
        val game = lobby()

        game.send(Event.HostConfigure(GameConfig(rounds = 3), listOf(Card("z", "Zed", "Last one"))))
        game.hostStart()

        assertEquals(3, game.state.config.rounds)
        assertEquals("Zed", game.round.card.word)
        assertEquals(
            Rejection.WRONG_PHASE,
            game.send(Event.HostConfigure(GameConfig(), emptyList())).rejection,
        )
    }

    @Test
    fun `the host can force the start with three players who aren't ready`() {
        val game = lobby()

        game.hostStart()

        assertEquals(Phase.WRITING, game.phase)
    }
}
