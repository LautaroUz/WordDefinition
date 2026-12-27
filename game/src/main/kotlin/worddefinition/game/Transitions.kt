package worddefinition.game

import kotlin.random.Random
import kotlin.time.Duration

/** Applies everything that follows from the current state without a timer, until nothing changes. */
internal fun settle(start: GameState, now: Duration, random: Random): GameState {
    var state = start
    while (true) {
        val next = when (state.phase) {
            Phase.LOBBY -> updateLobbyCountdown(state, now)
            Phase.WRITING, Phase.VOTING, Phase.REVEAL ->
                if (shouldDropRound(state)) dropRound(state, now, random)
                else advanceIfDone(updatePause(state, now), now, random)
            Phase.FINISHED -> state
        }
        if (next == state) return state
        state = next
    }
}

private fun updateLobbyCountdown(state: GameState, now: Duration): GameState {
    val connected = state.connectedPlayers()
    val ready = connected.size >= state.config.minPlayers &&
        connected.all { it.ready } &&
        state.deck.isNotEmpty()
    val ids = connected.map { it.id }.toSet()
    return when {
        !ready -> state.copy(lobbyCountdown = null)
        state.lobbyCountdown?.players == ids -> state
        else -> state.copy(lobbyCountdown = LobbyCountdown(now + state.config.lobbyCountdown, ids))
    }
}

private fun shouldPause(state: GameState): Boolean {
    val playing = state.playingPlayers()
    return playing.count { it.presence == Presence.CONNECTED } < state.config.minPlayers ||
        state.pauseOnDisconnect && playing.any { it.presence == Presence.DISCONNECTED }
}

private fun updatePause(state: GameState, now: Duration): GameState {
    val pause = state.pause
    return if (shouldPause(state)) {
        when {
            pause == null -> state.copy(
                pause = Pause(remaining = state.phaseEndsAt?.let { it - now }),
                phaseEndsAt = null,
            )
            else -> state.copy(pause = pause.copy(resumesAt = null))
        }
    } else if (pause != null && pause.resumesAt == null) {
        state.copy(pause = pause.copy(resumesAt = now + state.config.resumeCountdown))
    } else {
        state
    }
}

/** Ends the pause once its countdown is over, with some extra time if the round has any left to give. */
internal fun resume(state: GameState, now: Duration): GameState {
    val pause = checkNotNull(state.pause)
    var remaining = pause.remaining
    var round = checkNotNull(state.round)
    val bonus = when (state.phase) {
        Phase.WRITING -> state.config.writingResumeBonus
        Phase.VOTING -> state.config.votingResumeBonus
        else -> null
    }
    if (remaining != null && bonus != null && pause.grantsBonus &&
        round.resumeBonusesUsed < state.config.maxResumeBonusesPerRound
    ) {
        remaining += bonus
        round = round.copy(resumeBonusesUsed = round.resumeBonusesUsed + 1)
    }
    return state.copy(pause = null, round = round, phaseEndsAt = remaining?.let { now + it })
}

/** A round that can't go on is replaced if there are enough people for a new one. */
private fun shouldDropRound(state: GameState): Boolean {
    if (state.phase != Phase.WRITING && state.phase != Phase.VOTING) return false
    val participants = checkNotNull(state.round).participants.mapNotNull { state.players[it] }
    return participants.count { it.presence == Presence.CONNECTED } < state.config.minPlayers &&
        participants.none { it.presence == Presence.DISCONNECTED } &&
        state.connectedPlayers().size >= state.config.minPlayers
}

private fun dropRound(state: GameState, now: Duration, random: Random): GameState {
    val next = startRound(state, now, random)
    if (next.phase != Phase.WRITING) return next
    return next.copy(
        phaseEndsAt = null,
        pause = Pause(
            remaining = state.config.writingTime,
            resumesAt = now + state.config.resumeCountdown,
            grantsBonus = false,
        ),
    )
}

private fun advanceIfDone(state: GameState, now: Duration, random: Random): GameState {
    if (state.pause != null) return state
    val waitingFor = state.playingPlayers().filter { it.presence == Presence.CONNECTED }
    return when (state.phase) {
        Phase.WRITING -> {
            val round = checkNotNull(state.round)
            if (waitingFor.all { it.id in round.submissions }) startVoting(state, now, random) else state
        }
        Phase.VOTING -> {
            val round = checkNotNull(state.round)
            if (waitingFor.all { it.id in round.votes || it.id in round.correctGuessers }) reveal(state) else state
        }
        Phase.REVEAL -> if (waitingFor.all { it.ready }) nextRound(state, now, random) else state
        Phase.LOBBY, Phase.FINISHED -> state
    }
}

/** Draws an unused card for everyone still in the game, or finishes if there is none. */
internal fun startRound(state: GameState, now: Duration, random: Random): GameState {
    val unused = state.deck.filter { it !in state.usedCards }
    if (unused.isEmpty()) return finish(state)
    val card = unused.random(random)
    val participants = state.players.values.filter { it.presence != Presence.LEFT }.map { it.id }.toSet()
    return state.copy(
        phase = Phase.WRITING,
        round = Round(number = state.completedRounds + 1, card = card, participants = participants),
        usedCards = state.usedCards + card,
        lobbyCountdown = null,
        phaseEndsAt = now + state.config.writingTime,
        pause = null,
    )
}

internal fun nextRound(state: GameState, now: Duration, random: Random): GameState =
    if (state.completedRounds >= state.config.rounds) finish(state)
    else startRound(state, now, random)

/** Builds the options. With fewer than 2 distinct fakes there is nothing fair to vote on. */
internal fun startVoting(state: GameState, now: Duration, random: Random): GameState {
    val round = checkNotNull(state.round)
    val realText = normalizeDefinition(round.card.definition)
    val realKey = comparisonKey(realText)
    val (guesses, fakes) = round.submissions.entries.partition { comparisonKey(it.value) == realKey }
    val groupedFakes = fakes.groupBy { comparisonKey(it.value) }.values

    val ids = mutableSetOf<OptionId>()
    fun newId(): OptionId {
        while (true) {
            val id = OptionId(random.nextLong().toULong().toString(16).padStart(16, '0'))
            if (ids.add(id)) return id
        }
    }
    val options = buildList {
        add(Option(newId(), realText, authors = emptySet(), isReal = true))
        groupedFakes.forEach { group ->
            add(Option(newId(), group.first().value, group.map { it.key }.toSet(), isReal = false))
        }
    }.shuffled(random)

    val voting = state.copy(
        phase = Phase.VOTING,
        round = round.copy(options = options, correctGuessers = guesses.map { it.key }.toSet()),
        phaseEndsAt = now + state.config.votingTime,
    )
    return if (groupedFakes.size < 2) reveal(voting) else voting
}

/** Scores the round and shows the answers. */
internal fun reveal(state: GameState): GameState {
    val round = checkNotNull(state.round)
    val config = state.config
    val points = mutableMapOf<PlayerId, Int>()
    fun award(id: PlayerId, amount: Int) {
        points[id] = (points[id] ?: 0) + amount
    }
    round.correctGuessers.forEach { award(it, config.pointsForCorrectGuess) }
    round.votes.forEach { (voter, optionId) ->
        val option = round.options.first { it.id == optionId }
        if (option.isReal) award(voter, config.pointsForRealVote)
        else option.authors.forEach { award(it, config.pointsPerVoteReceived) }
    }
    return state.copy(
        phase = Phase.REVEAL,
        round = round.copy(points = points),
        players = state.players.mapValues { (id, player) ->
            player.copy(score = player.score + (points[id] ?: 0), ready = false)
        },
        completedRounds = state.completedRounds + 1,
        phaseEndsAt = null,
    )
}

/**
 * Back to the lobby with the same players, minus those who left, and everyone's score at zero.
 * [config] and [deck] carry any settings changed during the last game.
 */
internal fun playAgain(state: GameState, config: GameConfig, deck: List<Card>): GameState {
    // Words already seen stay out, unless too few are left for a whole game.
    val enoughNewCards = deck.count { it !in state.usedCards } >= config.rounds
    return GameState(
        config = config,
        deck = deck,
        pauseOnDisconnect = state.pauseOnDisconnect,
        players = state.players
            .filterValues { it.presence != Presence.LEFT }
            .mapValues { (_, player) -> player.copy(score = 0, ready = false) },
        usedCards = if (enoughNewCards) state.usedCards else emptySet(),
    )
}

internal fun finish(state: GameState): GameState =
    state.copy(phase = Phase.FINISHED, lobbyCountdown = null, phaseEndsAt = null, pause = null)
