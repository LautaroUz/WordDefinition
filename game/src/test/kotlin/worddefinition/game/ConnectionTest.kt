package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import worddefinition.game.TestGame.Companion.started

class ConnectionTest {
    private val four = arrayOf("ana", "bob", "cal", "dan")

    @Test
    fun `a dropped player is waited for during 10 seconds`() {
        val game = started(*four)
        game.drop("dan")
        game.submitAll("ana", "bob", "cal")

        game.wait(9)
        assertEquals(Phase.WRITING, game.phase)
        game.wait(1)

        assertEquals(Phase.VOTING, game.phase)
    }

    @Test
    fun `a player times out 30 seconds after dropping and returns on reconnecting`() {
        val game = started(*four)
        game.drop("dan")

        game.wait(29)
        assertEquals(Presence.DISCONNECTED, game.player("dan").presence)
        game.wait(1)
        assertEquals(Presence.TIMED_OUT, game.player("dan").presence)
        assertEquals(3, game.state.playingPlayers().size)

        game.join("dan")
        assertEquals(4, game.state.playingPlayers().size)
        game.submit("dan", "Back again")
    }

    @Test
    fun `reconnecting keeps the name, score, definition and vote`() {
        val game = started(*four)
        game.submitAll("ana", "bob", "cal", "dan")
        game.vote("ana", game.realOption())
        val submitted = game.round.submissions[PlayerId("ana")]

        game.drop("ana")
        game.wait(20)
        game.join("ana")

        assertEquals("ana", game.player("ana").name)
        assertEquals(submitted, game.round.submissions[PlayerId("ana")])
        assertEquals(game.realOption(), game.round.votes[PlayerId("ana")])
        game.wait(45)
        game.drop("ana")
        game.join("ana")
        assertEquals(2, game.score("ana"))
    }

    @Test
    fun `without a token, the name of an absent player resumes that player`() {
        val game = started(*four)
        game.drop("ana")

        val step = game.send(Event.Join(PlayerId("other-device"), "Ana"))

        assertEquals(PlayerId("ana"), step.playerId)
        assertEquals(4, step.state.players.size)
    }

    @Test
    fun `a late joiner watches until the next round`() {
        val game = started()
        game.join("dan")

        assertEquals(
            Rejection.NOT_PLAYING,
            game.send(Event.SubmitDefinition(PlayerId("dan"), "hi")).rejection,
        )
        game.submitAll("ana", "bob", "cal")
        assertEquals(Phase.VOTING, game.phase)
        assertEquals(
            Rejection.NOT_PLAYING,
            game.send(Event.Vote(PlayerId("dan"), game.realOption())).rejection,
        )
        game.wait(45)
        game.ready("ana", "bob", "cal", "dan")

        assertEquals(0, game.score("dan"))
        game.submit("dan", "Now I can")
    }

    @Test
    fun `the reveal does not wait for a player who left`() {
        val game = started(*four)
        game.wait(90)
        game.ready("ana", "bob", "cal")

        game.leave("dan")

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(setOf("ana", "bob", "cal"), game.round.participants.map { it.value }.toSet())
    }

    @Test
    fun `fewer than 3 connected players pauses the game indefinitely`() {
        val game = started()
        game.wait(20)
        game.drop("cal")
        assertNull(game.pause)

        game.wait(10)
        assertNotNull(game.pause)
        game.wait(3600)

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(60.seconds, game.timeLeft)
    }

    @Test
    fun `with nobody connected the game stays paused`() {
        val game = started()
        game.drop("ana", "bob", "cal")

        game.wait(3600)

        assertEquals(Phase.WRITING, game.phase)
        assertNotNull(game.pause)
    }

    @Test
    fun `nothing can be done while paused`() {
        val game = started()
        game.drop("cal")
        game.wait(10)

        assertEquals(
            Rejection.PAUSED,
            game.send(Event.SubmitDefinition(PlayerId("ana"), "hello")).rejection,
        )
        assertEquals(Rejection.PAUSED, game.send(Event.SetReady(PlayerId("ana"), true)).rejection)
        assertEquals(Rejection.PAUSED, game.send(Event.HostNext).rejection)
    }

    @Test
    fun `play resumes after a 3 second countdown with 10 more seconds of writing`() {
        val game = started()
        game.drop("cal")
        game.wait(10)

        game.join("cal")
        game.wait(2)
        assertNotNull(game.pause)
        game.wait(1)

        assertNull(game.pause)
        assertEquals(90.seconds, game.timeLeft)
    }

    @Test
    fun `resuming a vote adds 5 seconds`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")
        game.drop("cal")
        game.wait(10)
        game.join("cal")
        game.wait(3)

        assertEquals(40.seconds, game.timeLeft)
    }

    @Test
    fun `dropping again during the countdown keeps the game paused`() {
        val game = started(*four)
        game.drop("cal", "dan")
        game.wait(10)
        game.join("cal")
        game.wait(1)
        game.leave("cal")
        game.wait(10)

        assertNotNull(game.pause)
        assertNull(game.pause?.resumesAt)
        assertEquals(0, game.round.resumeBonusesUsed)
    }

    @Test
    fun `only two bonuses are given per round, across both phases`() {
        val game = started()
        fun pauseAndResume() {
            game.drop("cal")
            game.wait(10)
            game.join("cal")
            game.wait(3)
        }

        pauseAndResume()
        game.submitAll("ana", "bob", "cal")
        pauseAndResume()
        val before = game.timeLeft!!
        pauseAndResume()

        assertEquals(2, game.round.resumeBonusesUsed)
        // Only the 10 s grace period ran off the clock: no bonus the third time.
        assertEquals(before - 10.seconds, game.timeLeft)
    }

    @Test
    fun `with pause on disconnect, the game pauses until the player returns or times out`() {
        val game = started(*four, pauseOnDisconnect = true)
        game.drop("dan")

        game.wait(10)
        assertNotNull(game.pause)
        game.wait(20)
        assertEquals(Presence.TIMED_OUT, game.player("dan").presence)
        game.wait(3)

        assertNull(game.pause)
        assertEquals(Phase.WRITING, game.phase)
    }

    @Test
    fun `turning the setting off lifts its pause`() {
        val game = started(*four, pauseOnDisconnect = true)
        game.drop("dan")
        game.wait(10)

        game.send(Event.SetPauseOnDisconnect(false))
        game.wait(3)

        assertNull(game.pause)
    }

    @Test
    fun `without the setting, one of four dropping does not pause`() {
        val game = started(*four)
        game.drop("dan")

        game.wait(15)

        assertNull(game.pause)
    }

    @Test
    fun `waiting late joiners count towards the minimum at the reveal`() {
        val game = started()
        game.join("dan")
        game.wait(90)

        game.drop("cal")
        game.wait(10)

        assertNull(game.pause)
    }

    @Test
    fun `a round that can't go on is replaced once the missing player times out`() {
        val game = started()
        val dropped = game.round.card
        game.submit("ana", game.round.card.definition)
        game.drop("cal")
        game.wait(10)
        game.join("dan")

        game.wait(19)
        assertEquals(dropped, game.round.card)
        game.wait(1)

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(1, game.round.number)
        assertNotEquals(dropped, game.round.card)
        assertEquals(true, dropped.id in game.state.usedCards)
        assertEquals(0, game.score("ana"))
        assertNotNull(game.pause)
        game.wait(3)
        assertNull(game.pause)
        assertEquals(90.seconds, game.timeLeft)
        game.submit("dan", "I'm in")
    }

    @Test
    fun `a player leaving lets a waiting late joiner replace the round at once`() {
        val game = started()
        game.join("dan")

        game.leave("cal")

        assertEquals(true, PlayerId("dan") in game.round.participants)
        game.wait(3)
        assertNull(game.pause)
    }
}
