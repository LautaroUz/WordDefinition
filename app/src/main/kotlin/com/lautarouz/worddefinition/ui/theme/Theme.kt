package com.lautarouz.worddefinition.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.lautarouz.worddefinition.data.ColorTheme

@Composable
fun WordDefinitionTheme(darkTheme: Boolean, colorTheme: ColorTheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorSchemeFor(colorTheme, darkTheme), content = content)
}
