package worddefinition.server

import kotlin.time.Duration
import worddefinition.game.GameState
import worddefinition.game.Phase
import worddefinition.game.PlayerId
import worddefinition.game.Presence

/** The only place what a client sees is built. Nothing that gives away an answer may get in early. */
fun toPlayerView(state: GameState, playerId: PlayerId, now: Duration): ServerMessage.State {
    fun millisUntil(time: Duration) = (time - now).inWholeMilliseconds.coerceAtLeast(0)

    val phase = state.phase
    val round = state.round?.takeIf { phase != Phase.LOBBY && phase != Phase.FINISHED }
    val revealed = round?.takeIf { phase == Phase.REVEAL }
    fun name(id: PlayerId) = state.players[id]?.name

    return ServerMessage.State(
        phase = phase.name.lowercase(),
        you = playerId.value,
        players = state.players.values.filter { it.presence != Presence.LEFT }.map {
            PlayerInfo(
                id = it.id.value,
                name = it.name,
                connected = it.presence == Presence.CONNECTED,
                ready = it.ready,
                score = it.score,
                submitted = phase == Phase.WRITING && it.id in round?.submissions.orEmpty(),
            )
        },
        countdownMs = state.lobbyCountdown?.let { millisUntil(it.endsAt) },
        remainingMs = state.pause?.remaining?.inWholeMilliseconds ?: state.phaseEndsAt?.let(::millisUntil),
        pause = state.pause?.let { pause ->
            PauseInfo(
                resumeInMs = pause.resumesAt?.let(::millisUntil),
                missing = state.players.values
                    .filter { it.presence == Presence.DISCONNECTED || it.presence == Presence.TIMED_OUT }
                    .map { it.name },
            )
        },
        round = round?.let {
            RoundInfo(
                number = it.number,
                totalRounds = state.config.rounds,
                word = it.card.word,
                playing = playerId in it.participants,
                submission = it.submissions[playerId],
                options = it.options.map { option ->
                    OptionInfo(option.id.value, option.text, mine = playerId in option.authors)
                },
                vote = it.votes[playerId]?.value,
                guessedRight = playerId in it.correctGuessers,
            )
        },
        reveal = revealed?.let { done ->
            RevealInfo(
                definition = done.options.single { it.isReal }.text,
                options = done.options.map { option ->
                    RevealedOption(
                        id = option.id.value,
                        text = option.text,
                        real = option.isReal,
                        authors = option.authors.mapNotNull(::name),
                        voters = done.votes.filterValues { it == option.id }.keys.mapNotNull(::name),
                    )
                },
                correctGuessers = done.correctGuessers.mapNotNull(::name),
                points = done.points.mapKeys { it.key.value },
            )
        },
        winners = if (phase == Phase.FINISHED) state.winners().map { it.id.value } else emptyList(),
    )
}
