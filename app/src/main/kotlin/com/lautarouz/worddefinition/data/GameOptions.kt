package com.lautarouz.worddefinition.data

import kotlin.time.Duration.Companion.seconds
import worddefinition.game.GameConfig

/** A number the host can change, with the values it can take. */
data class Range(val min: Int, val max: Int, val step: Int = 1) {
    fun clamp(value: Int): Int = value.coerceIn(min, max)
}

/** The rules the host can change. The defaults are those of [GameConfig]. */
data class GameOptions(
    val rounds: Int = GameConfig().rounds,
    val writingSeconds: Int = GameConfig().writingTime.inWholeSeconds.toInt(),
    val votingSeconds: Int = GameConfig().votingTime.inWholeSeconds.toInt(),
    val pointsForRealVote: Int = GameConfig().pointsForRealVote,
    val pointsPerVoteReceived: Int = GameConfig().pointsPerVoteReceived,
    val pointsForCorrectGuess: Int = GameConfig().pointsForCorrectGuess,
) {
    fun toConfig(): GameConfig = GameConfig(
        rounds = ROUNDS.clamp(rounds),
        writingTime = WRITING.clamp(writingSeconds).seconds,
        votingTime = VOTING.clamp(votingSeconds).seconds,
        pointsForRealVote = POINTS.clamp(pointsForRealVote),
        pointsPerVoteReceived = POINTS.clamp(pointsPerVoteReceived),
        pointsForCorrectGuess = POINTS.clamp(pointsForCorrectGuess),
    )

    companion object {
        val ROUNDS = Range(1, 30)
        val WRITING = Range(15, 600, 15)
        val VOTING = Range(15, 300, 5)
        val POINTS = Range(0, 20)
    }
}
