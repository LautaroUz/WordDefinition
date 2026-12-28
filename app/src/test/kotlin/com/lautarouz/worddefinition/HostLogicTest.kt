package com.lautarouz.worddefinition

import com.lautarouz.worddefinition.data.GameOptions
import com.lautarouz.worddefinition.data.hostSummary
import com.lautarouz.worddefinition.data.rankAddresses
import com.lautarouz.worddefinition.service.OpenGame
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import worddefinition.game.Card
import worddefinition.game.Event
import worddefinition.game.GameConfig
import worddefinition.game.GameState
import worddefinition.game.PlayerId
import worddefinition.game.reduce
import worddefinition.server.GameHost

class HostLogicTest {
    @Test
    fun `the default options are the default rules`() {
        assertEquals(GameConfig(), GameOptions().toConfig())
    }

    @Test
    fun `options are kept within their limits`() {
        val config = GameOptions(rounds = 0, writingSeconds = 1, pointsForCorrectGuess = 99).toConfig()

        assertEquals(1, config.rounds)
        assertEquals(15.seconds, config.writingTime)
        assertEquals(20, config.pointsForCorrectGuess)
    }

    @Test
    fun `mobile data and VPN addresses are not offered, and Wi-Fi comes first`() {
        val found = listOf(
            "rmnet0" to "10.1.1.1",
            "eth0" to "172.16.0.2",
            "ap0" to "192.168.43.1",
            "tun0" to "10.8.0.2",
            "wlan0" to "192.168.1.20",
        )

        assertEquals(listOf("192.168.1.20", "192.168.43.1", "172.16.0.2"), rankAddresses(found))
    }

    @Test
    fun `the best address is used until the owner picks one, and again if it goes away`() {
        val game = OpenGame(GameHost(GameConfig(), emptyList()), 8080, listOf("10.0.0.5"))
        val hotspot = game.copy(addresses = listOf("192.168.43.1", "10.0.0.5"))

        assertEquals("192.168.43.1", hotspot.chosen)
        assertEquals("10.0.0.5", hotspot.copy(picked = "10.0.0.5").chosen)
        assertEquals("192.168.43.1", hotspot.copy(picked = "172.16.0.1").chosen)
    }

    @Test
    fun `the host summary holds no answer`() {
        var state = GameState(GameConfig(), listOf(Card("1", "Secretword", "Secretmeaning")))
        listOf("ana", "bob", "cal").forEach {
            state = reduce(state, Event.Join(PlayerId(it), it), 0.seconds, Random(1)).state
        }
        assertTrue(hostSummary(state).canStart)

        state = reduce(state, Event.HostStart, 0.seconds, Random(1)).state
        state = reduce(state, Event.SubmitDefinition(PlayerId("ana"), "Anafake"), 0.seconds, Random(1)).state
        val summary = hostSummary(state)

        assertTrue(summary.canEnd)
        assertFalse(summary.canStart)
        listOf("Secretword", "Secretmeaning", "Anafake").forEach { assertFalse(it in summary.toString()) }
    }
}
