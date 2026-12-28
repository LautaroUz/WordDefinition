package com.lautarouz.worddefinition.data

import worddefinition.game.GameState
import worddefinition.game.Phase
import worddefinition.game.Presence

data class HostPlayer(val name: String, val connected: Boolean, val ready: Boolean, val score: Int)

/**
 * What the host screen may show. The owner is playing too, so this holds no word, definition,
 * author or vote.
 */
data class HostSummary(
    val phase: Phase,
    val paused: Boolean,
    val round: Int,
    val totalRounds: Int,
    val players: List<HostPlayer>,
    val canStart: Boolean,
    val canNext: Boolean,
    val canEnd: Boolean,
    val canPlayAgain: Boolean,
)

fun hostSummary(state: GameState): HostSummary {
    val players = state.players.values.filter { it.presence != Presence.LEFT }.map {
        HostPlayer(it.name, it.presence == Presence.CONNECTED, it.ready, it.score)
    }
    val playing = state.phase != Phase.LOBBY && state.phase != Phase.FINISHED
    return HostSummary(
        phase = state.phase,
        paused = state.pause != null,
        round = state.round?.number ?: 0,
        totalRounds = state.config.rounds,
        players = players,
        canStart = state.phase == Phase.LOBBY &&
            players.count { it.connected } >= state.config.minPlayers &&
            state.deck.isNotEmpty(),
        canNext = state.phase == Phase.REVEAL && state.pause == null,
        canEnd = playing,
        canPlayAgain = state.phase == Phase.FINISHED,
    )
}
