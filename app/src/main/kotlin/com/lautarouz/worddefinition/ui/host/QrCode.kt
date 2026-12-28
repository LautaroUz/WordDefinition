package com.lautarouz.worddefinition.ui.host

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

/** Empty modules around the code that cameras need to find it. */
private const val QUIET_ZONE = 4

/** Always black on white, whatever the theme, so every camera can read it. */
@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) { Encoder.encode(content, ErrorCorrectionLevel.M).matrix }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = content }) {
        val cell = size.minDimension / (matrix.width + 2 * QUIET_ZONE)
        drawRect(Color.White)
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (matrix.get(x, y).toInt() == 1) {
                    drawRect(
                        Color.Black,
                        topLeft = Offset((x + QUIET_ZONE) * cell, (y + QUIET_ZONE) * cell),
                        // A hair larger, so no seams show between modules.
                        size = Size(cell + 0.5f, cell + 0.5f),
                    )
                }
            }
        }
    }
}
