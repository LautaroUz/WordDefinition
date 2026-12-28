package com.lautarouz.worddefinition.ui.deck

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.data.AddResult
import com.lautarouz.worddefinition.data.AppLanguage
import com.lautarouz.worddefinition.data.DeckStore
import com.lautarouz.worddefinition.ui.components.ConfirmDialog
import com.lautarouz.worddefinition.ui.components.PrimaryButton
import com.lautarouz.worddefinition.ui.components.ScreenScaffold
import com.lautarouz.worddefinition.ui.components.SecondaryButton
import worddefinition.server.CardEntry

@Composable
fun DeckScreen(store: DeckStore, initialLanguage: String, onBack: () -> Unit) {
    var language by rememberSaveable { mutableStateOf(initialLanguage) }
    // Bumped after every change, to read the deck again.
    var version by remember { mutableIntStateOf(0) }
    val cards = remember(language, version) { store.load(language).cards }
    val modified = remember(language, version) { store.isModified(language) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CardEntry?>(null) }
    var restoring by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(stringResource(R.string.edit_words), onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach {
                FilterChip(it.tag == language, { language = it.tag }, label = { Text(it.label) })
            }
        }
        PrimaryButton(stringResource(R.string.add_word), { adding = true }, Modifier.fillMaxWidth())
        Text(stringResource(R.string.word_count, cards.size), style = MaterialTheme.typography.titleMedium)

        // Newest first, so a word just added is at the top.
        cards.asReversed().forEach { card ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(card.word, fontWeight = FontWeight.Bold)
                    Text(card.definition, style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { deleting = card }) { Text(stringResource(R.string.delete)) }
            }
            HorizontalDivider()
        }

        SecondaryButton(
            stringResource(R.string.restore_words), { restoring = true }, Modifier.fillMaxWidth(), modified
        )
    }

    if (adding) {
        AddWordDialog(
            add = { word, definition ->
                store.add(language, word, definition).also { if (it == AddResult.ADDED) version++ }
            },
            onDismiss = { adding = false },
        )
    }
    deleting?.let { card ->
        ConfirmDialog(
            stringResource(R.string.delete_word_confirm, card.word),
            stringResource(R.string.delete),
            {
                store.delete(language, card.id)
                version++
            },
        ) { deleting = null }
    }
    if (restoring) {
        ConfirmDialog(
            stringResource(R.string.restore_words_confirm),
            stringResource(R.string.restore),
            {
                store.restore(language)
                version++
            },
        ) { restoring = false }
    }
}

@Composable
private fun AddWordDialog(add: (String, String) -> AddResult, onDismiss: () -> Unit) {
    var word by rememberSaveable { mutableStateOf("") }
    var definition by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<AddResult?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_word)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(word, { word = it }, label = { Text(stringResource(R.string.word)) }, singleLine = true)
                OutlinedTextField(definition, { definition = it }, label = { Text(stringResource(R.string.definition)) })
                Text(stringResource(R.string.definition_hint), style = MaterialTheme.typography.bodySmall)
                problem?.let { Text(stringResource(message(it)), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val result = add(word, definition)
                if (result == AddResult.ADDED) onDismiss() else problem = result
            }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun message(result: AddResult) = when (result) {
    AddResult.EMPTY -> R.string.problem_empty
    AddResult.DUPLICATE -> R.string.problem_duplicate
    AddResult.DEFINITION_HAS_WORD -> R.string.problem_has_word
    AddResult.TOO_LONG -> R.string.problem_too_long
    AddResult.ADDED, AddResult.FAILED -> R.string.problem_save
}
