package worddefinition.game

import kotlin.random.Random
import kotlin.time.Duration

/**
 * The whole game: applies the timers that are due, then [event], then whatever follows from it.
 * [now] is a monotonic time and must never go backwards.
 */
fun reduce(state: GameState, event: Event, now: Duration, random: Random): Step {
    val current = applyTimers(state, now, random)
    val step = apply(current, event, now, random)
    if (step.rejection != null) return Step(current, step.rejection)
    return step.copy(state = settle(step.state, now, random))
}

/** Runs due timers one by one in time order, so a late tick gives the same result. */
private fun applyTimers(start: GameState, now: Duration, random: Random): GameState {
    var state = start
    while (true) {
        val at = state.nextDeadline()?.takeIf { it <= now } ?: return state
        state = settle(fire(state, at, random), at, random)
    }
}

/** Fires one timer due at [at]. Presence goes first, so a phase sees who is still there. */
private fun fire(state: GameState, at: Duration, random: Random): GameState {
    if (state.nextPresenceChange() == at) {
        return state.copy(
            players = state.players.mapValues { (_, player) ->
                if (state.presenceChangeAt(player) != at) return@mapValues player
                val next = if (player.presence == Presence.CONNECTED) Presence.DISCONNECTED else Presence.TIMED_OUT
                player.copy(presence = next)
            }
        )
    }
    if (state.lobbyCountdown?.endsAt == at) return startRound(state, at, random)
    if (state.pause?.resumesAt == at) return resume(state, at)
    return if (state.phase == Phase.WRITING) startVoting(state, at, random) else reveal(state)
}

private fun apply(state: GameState, event: Event, now: Duration, random: Random): Step = when (event) {
    is Event.Join -> join(state, event)
    is Event.Disconnect -> withPlayer(state, event.id) { player ->
        if (player.droppedAt != null || player.presence == Presence.LEFT) Step(state)
        else Step(state.with(player.copy(droppedAt = now)))
    }
    is Event.Leave -> withPlayer(state, event.id) { player ->
        if (state.phase == Phase.LOBBY) Step(state.copy(players = state.players - player.id))
        else Step(state.with(player.copy(presence = Presence.LEFT, droppedAt = null, ready = false)))
    }
    is Event.SetReady -> withPlayer(state, event.id) { player ->
        when {
            state.pause != null -> Step(state, Rejection.PAUSED)
            state.phase != Phase.LOBBY && state.phase != Phase.REVEAL -> Step(state, Rejection.WRONG_PHASE)
            // Once everyone is ready, nobody can take it back.
            !event.ready && state.lobbyCountdown != null -> Step(state, Rejection.ALREADY_STARTING)
            else -> Step(state.with(player.copy(ready = event.ready)))
        }
    }
    is Event.SubmitDefinition -> inRound(state, event.id, Phase.WRITING) { round -> submit(state, round, event) }
    is Event.Vote -> inRound(state, event.id, Phase.VOTING) { round -> vote(state, round, event) }
    Event.HostStart -> when {
        state.phase != Phase.LOBBY -> Step(state, Rejection.WRONG_PHASE)
        state.connectedPlayers().size < state.config.minPlayers -> Step(state, Rejection.NOT_ENOUGH_PLAYERS)
        state.deck.isEmpty() -> Step(state, Rejection.NO_CARDS)
        else -> Step(startRound(state, now, random))
    }
    Event.HostNext -> when {
        state.pause != null -> Step(state, Rejection.PAUSED)
        state.phase != Phase.REVEAL -> Step(state, Rejection.WRONG_PHASE)
        else -> Step(nextRound(state, now, random))
    }
    Event.HostEnd ->
        if (state.phase == Phase.FINISHED) Step(state, Rejection.GAME_OVER)
        else Step(finish(state))
    is Event.HostPlayAgain ->
        if (state.phase != Phase.FINISHED) Step(state, Rejection.WRONG_PHASE)
        else Step(playAgain(state, event.config, event.deck))
    is Event.HostConfigure ->
        if (state.phase != Phase.LOBBY) Step(state, Rejection.WRONG_PHASE)
        else Step(state.copy(config = event.config, deck = event.deck))
    is Event.SetPauseOnDisconnect -> Step(state.copy(pauseOnDisconnect = event.enabled))
    Event.Tick -> Step(state)
}

private fun GameState.with(player: Player): GameState = copy(players = players + (player.id to player))

private inline fun withPlayer(state: GameState, id: PlayerId, block: (Player) -> Step): Step =
    state.players[id]?.let(block) ?: Step(state, Rejection.UNKNOWN_PLAYER)

private inline fun inRound(state: GameState, id: PlayerId, phase: Phase, block: (Round) -> Step): Step {
    val player = state.players[id] ?: return Step(state, Rejection.UNKNOWN_PLAYER)
    val round = state.round
    return when {
        state.pause != null -> Step(state, Rejection.PAUSED)
        state.phase != phase || round == null -> Step(state, Rejection.WRONG_PHASE)
        id !in round.participants || player.presence == Presence.LEFT -> Step(state, Rejection.NOT_PLAYING)
        else -> block(round)
    }
}

private fun join(state: GameState, event: Event.Join): Step {
    val known = state.players[event.id]
    if (known != null) return comeBack(state, known)

    val name = normalizeName(event.name)
    if (name.isEmpty() || name.length > state.config.maxNameLength) return Step(state, Rejection.NAME_INVALID)

    // Without a token, the name of someone who isn't there resumes that player.
    val namesake = state.players.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
    if (namesake != null) {
        val absent = namesake.droppedAt != null || namesake.presence == Presence.LEFT
        return if (absent) comeBack(state, namesake) else Step(state, Rejection.NAME_TAKEN)
    }
    if (state.phase == Phase.FINISHED) return Step(state, Rejection.GAME_OVER)
    return Step(state.with(Player(event.id, name)), playerId = event.id)
}

private fun comeBack(state: GameState, player: Player): Step = Step(
    state.with(player.copy(presence = Presence.CONNECTED, droppedAt = null)),
    playerId = player.id,
)

private fun submit(state: GameState, round: Round, event: Event.SubmitDefinition): Step {
    val text = normalizeDefinition(event.text)
    return when {
        comparisonKey(text).isEmpty() -> Step(state, Rejection.TEXT_EMPTY)
        text.length > state.config.maxDefinitionLength -> Step(state, Rejection.TEXT_TOO_LONG)
        else -> Step(state.copy(round = round.copy(submissions = round.submissions + (event.id to text))))
    }
}

private fun vote(state: GameState, round: Round, event: Event.Vote): Step {
    if (event.id in round.correctGuessers) return Step(state, Rejection.ALREADY_CORRECT)
    val option = round.options.firstOrNull { it.id == event.option }
        ?: return Step(state, Rejection.UNKNOWN_OPTION)
    if (event.id in option.authors) return Step(state, Rejection.OWN_OPTION)
    return Step(state.copy(round = round.copy(votes = round.votes + (event.id to option.id))))
}
