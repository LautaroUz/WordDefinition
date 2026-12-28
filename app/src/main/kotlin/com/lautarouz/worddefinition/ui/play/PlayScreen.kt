package com.lautarouz.worddefinition.ui.play

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.ui.components.SecondaryButton

/** The same web client everyone else uses, so the owner plays like any other player. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayScreen(url: String, onHostControls: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            SecondaryButton(
                stringResource(R.string.host_controls),
                onHostControls,
                Modifier.fillMaxWidth().padding(16.dp, 4.dp),
                height = 44.dp,
            )
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        // Nothing but the game may load here.
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                                !request.url.toString().startsWith(url)
                        }
                        // Tells the client it needs no full screen or screen-on tricks here.
                        loadUrl("$url/?app=1")
                    }
                },
                onRelease = { it.destroy() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}
