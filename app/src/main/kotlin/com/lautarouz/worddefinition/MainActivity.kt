package com.lautarouz.worddefinition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.lautarouz.worddefinition.data.Settings
import com.lautarouz.worddefinition.data.SettingsStore
import com.lautarouz.worddefinition.data.ThemeMode
import com.lautarouz.worddefinition.data.deckStore
import com.lautarouz.worddefinition.data.hostSummary
import com.lautarouz.worddefinition.data.withAppLanguage
import com.lautarouz.worddefinition.service.GameService
import com.lautarouz.worddefinition.service.OpenGame
import com.lautarouz.worddefinition.ui.deck.DeckScreen
import com.lautarouz.worddefinition.ui.host.HostActions
import com.lautarouz.worddefinition.ui.host.HostScreen
import com.lautarouz.worddefinition.ui.play.PlayScreen
import com.lautarouz.worddefinition.ui.settings.SettingsScreen
import com.lautarouz.worddefinition.ui.theme.WordDefinitionTheme
import com.lautarouz.worddefinition.ui.welcome.WelcomeScreen
import worddefinition.game.Event

private enum class Screen { WELCOME, HOST, SETTINGS, DECK }

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(withAppLanguage(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The owner is playing too: the phone must not turn itself off.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { App() }
    }

    @Composable
    private fun App() {
        val store = remember { SettingsStore(this) }
        val decks = remember { deckStore(this) }
        var settings by remember { mutableStateOf(store.load()) }
        var screen by rememberSaveable {
            mutableStateOf(if (GameService.game.value != null) Screen.HOST else Screen.WELCOME)
        }
        // The player stays loaded behind the other screens. Unloading it would disconnect the owner.
        var playerLoaded by rememberSaveable { mutableStateOf(false) }
        var playing by rememberSaveable { mutableStateOf(false) }
        var opening by rememberSaveable { mutableStateOf(false) }

        val game by GameService.game.collectAsState()
        val failed by GameService.failed.collectAsState()
        val open = game

        if (open != null && opening) {
            opening = false
            screen = Screen.HOST
        }
        if (open == null) {
            playerLoaded = false
            playing = false
            if (screen == Screen.HOST) screen = Screen.WELCOME
        }

        val notificationPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            // The game works either way; without it there is just no notification.
            opening = true
            GameService.open(this)
        }

        fun openGame() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                opening = true
                GameService.open(this)
            }
        }

        fun change(new: Settings) {
            val old = settings
            settings = new
            store.save(new)
            game?.host?.let { host ->
                host.send(Event.SetPauseOnDisconnect(new.pauseOnDisconnect))
                // Only taken in the lobby; otherwise they wait for the next game.
                host.send(Event.HostConfigure(new.options.toConfig(), decks.cards(new.deckLanguage)))
            }
            if (new.appLanguage != old.appLanguage) recreate()
        }

        val darkTheme = when (settings.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        DisposableEffect(darkTheme) {
            val bars = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ) { darkTheme }
            enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            onDispose { }
        }

        WordDefinitionTheme(darkTheme, settings.colorTheme) {
            Box {
                if (playerLoaded && open != null) PlayScreen(open.localUrl) { playing = false }

                if (!playing) {
                    BackHandler(enabled = screen != Screen.WELCOME) {
                        screen = when {
                            screen == Screen.DECK -> Screen.SETTINGS
                            screen == Screen.SETTINGS && open != null -> Screen.HOST
                            else -> Screen.WELCOME
                        }
                    }
                    when {
                        screen == Screen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            gameOpen = open != null,
                            onChange = ::change,
                            onEditWords = { screen = Screen.DECK },
                            onRestore = { change(Settings()) },
                            onBack = { screen = if (open != null) Screen.HOST else Screen.WELCOME },
                        )
                        screen == Screen.DECK && open == null -> DeckScreen(decks, settings.deckLanguage) {
                            screen = Screen.SETTINGS
                        }
                        screen == Screen.HOST && open != null -> Host(
                            open,
                            settings,
                            onChange = ::change,
                            onPlayHere = {
                                playerLoaded = true
                                playing = true
                            },
                            onBack = { screen = Screen.WELCOME },
                        )
                        else -> WelcomeScreen(
                            isOpen = open != null,
                            failed = failed,
                            onPlay = { if (open != null) screen = Screen.HOST else openGame() },
                            onSettings = { screen = Screen.SETTINGS },
                        )
                    }
                } else {
                    BackHandler { playing = false }
                }
            }
        }
    }

    @Composable
    private fun Host(
        game: OpenGame,
        settings: Settings,
        onChange: (Settings) -> Unit,
        onPlayHere: () -> Unit,
        onBack: () -> Unit,
    ) {
        val state by game.host.state.collectAsState()
        val decks = remember { deckStore(this) }
        HostScreen(
            game = game,
            summary = hostSummary(state),
            pauseOnDisconnect = settings.pauseOnDisconnect,
            actions = HostActions(
                start = { game.host.send(Event.HostStart) },
                next = { game.host.send(Event.HostNext) },
                end = { game.host.send(Event.HostEnd) },
                playAgain = {
                    game.host.send(
                        Event.HostPlayAgain(settings.options.toConfig(), decks.cards(settings.deckLanguage))
                    )
                },
                setPauseOnDisconnect = { onChange(settings.copy(pauseOnDisconnect = it)) },
                chooseAddress = GameService::chooseAddress,
                playHere = onPlayHere,
                closeGame = { GameService.close(this) },
                back = onBack,
            ),
        )
    }
}
