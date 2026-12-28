package com.lautarouz.worddefinition.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.ui.components.PrimaryButton
import com.lautarouz.worddefinition.ui.components.SquareButton

@Composable
fun WelcomeScreen(isOpen: Boolean, failed: Boolean, onPlay: () -> Unit, onSettings: () -> Unit) {
    Surface(
        Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(Modifier.safeDrawingPadding()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.tagline),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(48.dp))
                PrimaryButton(
                    text = stringResource(if (isOpen) R.string.back_to_game else R.string.create_game),
                    onClick = onPlay,
                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                    height = 64.dp,
                )
                if (failed) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.open_failed), color = MaterialTheme.colorScheme.error)
                }
            }
            SquareButton(
                R.drawable.ic_settings,
                stringResource(R.string.settings),
                onSettings,
                Modifier.align(Alignment.TopStart).padding(16.dp),
            )
        }
    }
}
