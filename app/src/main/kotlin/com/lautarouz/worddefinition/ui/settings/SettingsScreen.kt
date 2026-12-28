package com.lautarouz.worddefinition.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.data.AppLanguage
import com.lautarouz.worddefinition.data.ColorTheme
import com.lautarouz.worddefinition.data.GameOptions
import com.lautarouz.worddefinition.data.Range
import com.lautarouz.worddefinition.data.Settings
import com.lautarouz.worddefinition.data.ThemeMode
import com.lautarouz.worddefinition.ui.components.ConfirmDialog
import com.lautarouz.worddefinition.ui.components.ScreenScaffold
import com.lautarouz.worddefinition.ui.components.SecondaryButton
import com.lautarouz.worddefinition.ui.components.SectionTitle

@Composable
fun SettingsScreen(
    settings: Settings,
    gameOpen: Boolean,
    onChange: (Settings) -> Unit,
    onEditWords: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val options = settings.options
    fun change(new: GameOptions) = onChange(settings.copy(options = new))

    ScreenScaffold(stringResource(R.string.settings), onBack) {
        SectionTitle(stringResource(R.string.section_game))
        if (gameOpen) Text(stringResource(R.string.applies_next_game), style = MaterialTheme.typography.bodySmall)
        Stepper(R.string.rounds, options.rounds, GameOptions.ROUNDS) { change(options.copy(rounds = it)) }
        Stepper(R.string.writing_time, options.writingSeconds, GameOptions.WRITING) {
            change(options.copy(writingSeconds = it))
        }
        Stepper(R.string.voting_time, options.votingSeconds, GameOptions.VOTING) {
            change(options.copy(votingSeconds = it))
        }
        Stepper(R.string.points_real, options.pointsForRealVote, GameOptions.POINTS) {
            change(options.copy(pointsForRealVote = it))
        }
        Stepper(R.string.points_fooled, options.pointsPerVoteReceived, GameOptions.POINTS) {
            change(options.copy(pointsPerVoteReceived = it))
        }
        Stepper(R.string.points_guess, options.pointsForCorrectGuess, GameOptions.POINTS) {
            change(options.copy(pointsForCorrectGuess = it))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pause_on_disconnect), Modifier.weight(1f))
            Switch(settings.pauseOnDisconnect, { onChange(settings.copy(pauseOnDisconnect = it)) })
        }

        SectionTitle(stringResource(R.string.section_words))
        Text(stringResource(R.string.deck_language))
        Choices(AppLanguage.entries, { it.label }, { it.tag == settings.deckLanguage }) {
            onChange(settings.copy(deckLanguage = it.tag))
        }
        SecondaryButton(
            stringResource(R.string.edit_words), onEditWords, Modifier.fillMaxWidth(), enabled = !gameOpen
        )
        if (gameOpen) Text(stringResource(R.string.words_locked), style = MaterialTheme.typography.bodySmall)

        SectionTitle(stringResource(R.string.section_look))
        Choices(ThemeMode.entries, { stringResource(themeLabel(it)) }, { it == settings.themeMode }) {
            onChange(settings.copy(themeMode = it))
        }
        Choices(ColorTheme.entries, { stringResource(colorLabel(it)) }, { it == settings.colorTheme }) {
            onChange(settings.copy(colorTheme = it))
        }
        Text(stringResource(R.string.app_language))
        Choices(
            listOf<AppLanguage?>(null) + AppLanguage.entries,
            { it?.label ?: stringResource(R.string.follow_phone) },
            { (it?.tag ?: "") == settings.appLanguage },
        ) { onChange(settings.copy(appLanguage = it?.tag ?: "")) }

        SectionTitle(stringResource(R.string.section_restore))
        SecondaryButton(stringResource(R.string.restore_settings), { confirmRestore = true }, Modifier.fillMaxWidth())
    }

    if (confirmRestore) {
        ConfirmDialog(
            stringResource(R.string.restore_settings_confirm),
            stringResource(R.string.restore),
            onRestore,
        ) { confirmRestore = false }
    }
}

@Composable
private fun Stepper(label: Int, value: Int, range: Range, onChange: (Int) -> Unit) {
    val name = stringResource(label)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f))
        val less = stringResource(R.string.decrease, name)
        val more = stringResource(R.string.increase, name)
        FilledTonalIconButton(
            onClick = { onChange(range.clamp(value - range.step)) },
            enabled = value > range.min,
            modifier = Modifier.size(48.dp).semantics { contentDescription = less },
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text("$value", Modifier.width(48.dp), textAlign = TextAlign.Center)
        FilledTonalIconButton(
            onClick = { onChange(range.clamp(value + range.step)) },
            enabled = value < range.max,
            modifier = Modifier.size(48.dp).semantics { contentDescription = more },
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(
    all: List<T>,
    label: @Composable (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { choice ->
            FilterChip(isSelected(choice), { onSelect(choice) }, label = { Text(label(choice)) })
        }
    }
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> R.string.follow_phone
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun colorLabel(theme: ColorTheme) = when (theme) {
    ColorTheme.BLUE -> R.string.color_blue
    ColorTheme.GREEN -> R.string.color_green
    ColorTheme.LAVENDER -> R.string.color_lavender
    ColorTheme.STRAWBERRY -> R.string.color_strawberry
}
