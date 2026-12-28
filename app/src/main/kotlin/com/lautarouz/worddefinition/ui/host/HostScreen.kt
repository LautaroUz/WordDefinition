package com.lautarouz.worddefinition.ui.host

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.data.HostSummary
import com.lautarouz.worddefinition.service.OpenGame
import com.lautarouz.worddefinition.ui.components.ConfirmDialog
import com.lautarouz.worddefinition.ui.components.PrimaryButton
import com.lautarouz.worddefinition.ui.components.ScreenScaffold
import com.lautarouz.worddefinition.ui.components.SecondaryButton
import com.lautarouz.worddefinition.ui.components.SectionTitle
import worddefinition.game.Phase

class HostActions(
    val start: () -> Unit,
    val next: () -> Unit,
    val end: () -> Unit,
    val playAgain: () -> Unit,
    val setPauseOnDisconnect: (Boolean) -> Unit,
    val chooseAddress: (String) -> Unit,
    val playHere: () -> Unit,
    val closeGame: () -> Unit,
    val back: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostScreen(game: OpenGame, summary: HostSummary, pauseOnDisconnect: Boolean, actions: HostActions) {
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    var confirmClose by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(stringResource(R.string.host_title), actions.back) {
        val url = game.joinUrl
        if (url == null) {
            Text(stringResource(R.string.no_network), color = MaterialTheme.colorScheme.error)
        } else {
            QrCode(url, Modifier.align(Alignment.CenterHorizontally).widthIn(max = 260.dp).fillMaxWidth())
            Text(
                url,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.join_hint),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (game.addresses.size > 1) {
                Text(stringResource(R.string.several_addresses), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    game.addresses.forEach { address ->
                        FilterChip(
                            selected = address == game.chosen,
                            onClick = { actions.chooseAddress(address) },
                            label = { Text(address) },
                        )
                    }
                }
            }
        }

        PrimaryButton(stringResource(R.string.play_here), actions.playHere, Modifier.fillMaxWidth())

        HorizontalDivider()
        Text(status(summary), style = MaterialTheme.typography.titleMedium)

        when (summary.phase) {
            Phase.LOBBY -> SecondaryButton(
                stringResource(R.string.start), actions.start, Modifier.fillMaxWidth(), summary.canStart
            )
            Phase.FINISHED -> SecondaryButton(
                stringResource(R.string.play_again), actions.playAgain, Modifier.fillMaxWidth()
            )
            else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(stringResource(R.string.next), actions.next, Modifier.weight(1f), summary.canNext)
                SecondaryButton(
                    stringResource(R.string.end_game), { confirmEnd = true }, Modifier.weight(1f), summary.canEnd
                )
            }
        }

        SectionTitle(stringResource(R.string.players, summary.players.size))
        if (summary.players.isEmpty()) Text(stringResource(R.string.no_players))
        summary.players.forEach { player ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(player.name, Modifier.weight(1f))
                Text(
                    when {
                        !player.connected -> stringResource(R.string.offline)
                        summary.phase != Phase.LOBBY -> stringResource(R.string.points, player.score)
                        player.ready -> stringResource(R.string.ready)
                        else -> stringResource(R.string.not_ready)
                    }
                )
            }
        }

        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pause_on_disconnect), Modifier.weight(1f))
            Switch(checked = pauseOnDisconnect, onCheckedChange = actions.setPauseOnDisconnect)
        }
        SecondaryButton(stringResource(R.string.close_game), { confirmClose = true }, Modifier.fillMaxWidth())
    }

    if (confirmEnd) {
        ConfirmDialog(
            stringResource(R.string.end_game_confirm),
            stringResource(R.string.end_game),
            actions.end,
        ) { confirmEnd = false }
    }
    if (confirmClose) {
        ConfirmDialog(
            stringResource(R.string.close_game_confirm),
            stringResource(R.string.close_game),
            actions.closeGame,
        ) { confirmClose = false }
    }
}

@Composable
private fun status(summary: HostSummary): String {
    if (summary.paused) return stringResource(R.string.status_paused)
    val round = stringResource(R.string.round, summary.round, summary.totalRounds)
    return when (summary.phase) {
        Phase.LOBBY -> stringResource(R.string.status_lobby)
        Phase.WRITING -> "$round · ${stringResource(R.string.status_writing)}"
        Phase.VOTING -> "$round · ${stringResource(R.string.status_voting)}"
        Phase.REVEAL -> "$round · ${stringResource(R.string.status_reveal)}"
        Phase.FINISHED -> stringResource(R.string.status_finished)
    }
}
