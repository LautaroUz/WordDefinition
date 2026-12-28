# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

**Current state:** milestones 1 to 4 are done, and milestone 5 is built and checked in browsers and on the Android 14 emulator. Nothing has run on real phones yet: Wi-Fi, hotspot, scanning the QR code, keeping screens on, full screen and iPhones all need it.

## What this is

A local-network party game based on the "strange word" bluffing card game. One Android phone runs the **host app**, which embeds an HTTP/WebSocket server. Everyone, including the phone's owner, plays from a **web client** served by that phone, joined by link or QR code.

The server replaces the human host of the board game: it draws the card, collects definitions, shuffles them, runs the vote and scores it. So nobody has to sit out, and nobody can be recognised by their handwriting.

There is no internet dependency, cloud backend or account system, and no iOS host app.

## Glossary

- **Host app**: the Android app. It owns the server and the admin controls.
- **Client**: the web page a player uses. All players use it, on any OS.
- **Card**: a word plus its real definition.
- **Fake**: a definition written by a player.
- **Option**: an entry on the voting screen (the real definition or a fake).

"Host" always means the app or its owner, never a player role. The owner plays as an ordinary player.

## Game rules

Phases: `LOBBY → WRITING → VOTING → REVEAL → (WRITING | FINISHED)`, and `FINISHED → LOBBY` with Play again

Items marked (default) were chosen for this document, not by the project owner. Implement them as written, and keep the numbers in one `GameConfig` class.

The host app's settings can change the scoring (including the correct-guess points), the writing and voting timers and the number of rounds. The numbers below are their initial values. Changes made in the lobby apply to that game; later ones apply from the next game (default).

**LOBBY**
- Players join with a unique, non-empty name (max 20 chars) and toggle ready.
- When at least 3 players are connected and all are ready, a 5 s countdown starts. While it runs nobody can un-ready, and the button is greyed out. It cancels if someone joins or leaves. (default)
- The host app can also force the start, with the same 3-player minimum.

**WRITING**
- The server draws a card not yet used this game and shows everyone the word.
- Each player submits one definition (max 200 chars) and can edit it until the phase ends.
- Ends when all connected players have submitted, or after 90 s. (default)
- Players who submit nothing can still vote.

**VOTING**
- Everyone sees the same options in the same shuffled order. Every player votes, and can change the vote until the phase ends.
- A player cannot vote for their own fake. The server enforces this; the UI also disables it.
- Ends when all connected players who can vote have voted, or after 45 s. (default)
- If fewer than 2 distinct fakes exist, skip to REVEAL, because a lone author would know the answer. Nobody scores, except players who matched the real definition.

**REVEAL**
- Show the real definition, who wrote each fake, who voted for what, the points earned and the scoreboard.
- Continues when all connected players are ready, or when the host app presses Next.

**Scoring** (default): 2 points for voting for the real definition, and 1 point to a fake's author for each vote it receives.

**Duplicates** (default): fakes that are equal ignoring case, whitespace and punctuation merge into one option, and each author gets the points.

**Correct guesses**: a submission equal to the real definition (same comparison as duplicates) is not a fake. It adds no option and earns nothing from other players' votes. Its author gets 5 points (instead of the 2 for voting right) and does not vote that round. They are told so when VOTING starts, never during WRITING (default).

**Connection**
- A dropped player still counts as connected for a 10 s grace period.
- After that they are disconnected: phases stop waiting for them.
- After 30 s without a connection (counted from the drop) they are timed out: no longer a playing player until they reconnect, when they return to the running round (default).

**Playing players** are those taking part in the running round. Late joiners are not, and never enter a round already running. In REVEAL, count everyone who will play the next round (default).

**Pause**: a game in progress (WRITING, VOTING or REVEAL) pauses while fewer than 3 playing players are connected. The host app also has a "pause on disconnect" setting, off by default (default), which pauses while any playing player is disconnected and not yet timed out.
- With fewer than 3, the pause lasts until enough players return, the round is dropped (below) or the host ends the game.
- It is a flag on the state, not a phase. Timers freeze and keep their remaining time.
- Clients show a pause screen over the game. The server rejects submissions, votes and ready changes, and no phase advances. Text typed but not submitted is kept on the client (default).
- When the condition clears, a 3 s countdown (default) runs before play resumes. If the condition returns during it, the game stays paused.
- On resume, the timer gets 10 s extra in WRITING or 5 s in VOTING. At most 2 bonuses per round, counting both phases together (default); later resumes keep only the remaining time.
- **Dropped round**: in WRITING or VOTING, if fewer than 3 playing players are connected, every missing playing player has timed out, and at least 3 people are connected counting late joiners, drop the round and start a new one with everyone connected. Nobody scores for the dropped round. Its card stays used, it does not count towards the 8 rounds, and the new round starts after the 3 s countdown (default).

**End** (default): after 8 rounds, when the deck runs out, or when the host app ends the game. Highest score wins; ties are shared.

**Play again**: once finished, the host can start over with the same players, who do not need to rejoin. Scores reset, nobody is ready, and the lobby rules apply. Those who left are removed. Current settings and deck apply. The button is in the host app (default). Words already played stay out, unless fewer unused ones remain than a full game needs (default).

**Late joiners** watch until the next WRITING phase, starting at 0 points.

**Details** (default)
- Leaving in the lobby removes the player. Leaving mid-game keeps the name and score but leaves them out of the winners; rejoining restores them. A fake they had submitted stays in play.
- The lobby countdown restarts if the set of connected players changes and everyone is still ready.
- A definition with no letters or digits is rejected. An ellipsis is not treated as a final period.

## Invariants

These must never break. Each needs a test.

1. **The server is authoritative.** Clients send intents and render state. They never compute phases, scores or the validity of a move.
2. **No early leaks.** Before REVEAL, nothing sent to a client may show which option is real, who wrote an option or who voted for what. That includes field names, ordering, ID patterns and logs visible in the browser. A client may only be told which option is its own, with one exception: a player who matched the real definition is told that they did.
3. **Options look alike.** Handwriting is gone, but typing style still gives people away. Apply one `normalizeDefinition()` to fakes and real definitions alike: trim, collapse whitespace, uppercase the first letter, drop the final period. Never correct spelling.
4. **Option IDs are random per round**, and order is reshuffled per round.
5. **A disconnect never leaves the game stuck.** Phases wait only for connected players, and have a timer or a host control to move on. The only exception is a pause, and the host can always end the game.
6. **Reconnecting restores everything**: name, score, submitted definition and vote.
7. **Player text is untrusted.** Render it as text, never as HTML. Validate lengths on the server.

## Architecture

```
game/     Pure Kotlin/JVM. Rules, state machine, scoring. No Android, Ktor or I/O.
server/   Kotlin/JVM. Ktor routes, WebSocket sessions, per-player views. Also runs on a desktop.
app/      Android. Compose UI, foreground service, QR code, permissions.
web/      TypeScript + Preact + Vite client. Built files are bundled into app/.
decks/    Card decks as JSON.
```

Dependencies go one way: `app → server → game`. `game/` and `server/` must never import `android.*`, so nearly everything can be built and tested without a phone.

### Engine (`game/`)
- `reduce(state, event, now, random) → Step(state, rejection, playerId)`. Inject the clock and the randomness; never read them directly. `now` is monotonic time as a `Duration`. `rejection` is what the server reports as `error {code}`.
- Every call first runs the timers that are due, in time order, so a late `Tick` gives the same result. Schedule the next `Tick` from `state.nextDeadline()`.
- Whatever follows without a timer (phase ends, pausing, dropping a round) is decided in one place, `settle()`.
- `GameState` holds answers and authorship: never serialize it to a client.
- Timer expiry is an event like any other.
- One coroutine owns the state and processes events in order. No locks and no shared mutable state.

### Server (`server/`)
- Ktor with the **CIO** engine, kotlinx.serialization and WebSockets.
- One game per server. Listen on `0.0.0.0:8080`; if the port is taken, try the next ones.
- Load client files through a small `WebAssets` interface (Android `AssetManager` in the app, a directory on desktop). Do not rely on classpath resources working on Android. Reject paths containing `..`.
- `toPlayerView(state, playerId, now)` is the only place client state is built, which keeps invariant 2 enforceable. Who has submitted is sent only during WRITING: a "has voted" marker would expose a correct guesser.
- `GameHost` is the one coroutine that owns the state. Sockets only queue text to it and drain their `Session.outbox`. The host app drives it with `send(Event)` and reads `state`, which contains the answers.
- Sockets are pinged every 5 s. A phone that goes silent is noticed up to 10 s late, and the grace period starts then.

### Protocol (JSON over `/ws`)
- Client → server: `join {name, token?}`, `setReady {ready}`, `submitDefinition {text}`, `vote {optionId}`, `leave`, `ping`
- Server → client: `joined {playerId, token}`, `state {…}`, `error {code}`, `pong`
- `state` is always the **full snapshot** for that player, sent after every change. No deltas: it makes reconnection trivial, and the payloads are tiny.
- Send timers as `remainingMs`, never as a timestamp, because phone clocks disagree.
- Types live in `server/…/Protocol.kt` and `web/src/protocol.ts`. Change both in the same commit, along with the JSON in `fixtures/`, which both test suites parse.
- A second connection for the same player takes over, and the first gets `error {code: "REPLACED"}` and stops reconnecting.

### Identity and reconnection
- The server issues a random token on join and the client keeps it in `localStorage`. Presenting the token resumes that player.
- If the host's IP changes, the origin changes and the token is lost. So joining with the name of an absent player (connection lost, even within the grace period, or left) also resumes that player. This is acceptable among friends on a LAN.

### Web client (`web/`)
- Mobile first, portrait, usable one-handed, with one screen per phase.
- Phones suspend background tabs and kill their sockets, so this is the normal case, not an error. Reconnect with backoff, and immediately on `visibilitychange`.
- A socket can die without closing. While visible, the page pings every 3 s, replaces a socket silent for 8 s and gives up on a connection attempt after 5 s. After 12 s offline it suggests scanning the code again, since the host's address may have changed.
- Nothing is queued while offline: the player is told the action was not sent.
- No CDN, web font or other external request. Players may have no internet.
- Keep UI strings in one file.

### Android app (`app/`)
- The server lives in a **foreground service**, never in an Activity or ViewModel. The notification shows the join URL and a Stop action.
- Main screen: QR code and URL, player list, Start / Next / End game / Play again controls, the "pause on disconnect" setting, and a "Play on this phone" button.
- Settings screen: game numbers, languages, appearance, the deck editor and restore defaults.
- The QR code uses ZXing core. Screens are switched with plain state, without a navigation library.
- Once opened, the in-app player stays loaded behind the other screens: unloading it would disconnect the owner.
- "Play on this phone" opens the normal client in an in-app WebView at `http://127.0.0.1:<port>/?app=1`, which tells the client to leave out its full screen and screen-on controls. Enable DOM storage, and allow cleartext for that address only.
- The admin screen must not show real definitions or authorship before REVEAL, since its owner is playing too.

### UI reference: `../WordGuessing`

The owner's other game, a sibling folder, is the model for how this app looks and is organised. Read its `CLAUDE.md` and code before building UI. Do not modify it.

- **Look**: Material 3, neutral surfaces with selectable palettes (Blue by default), system/light/dark mode, pill-shaped buttons, square corner buttons for settings and help, 300 ms slide-and-fade transitions.
- **Screens**: a welcome screen with one large main action, and a settings screen grouped into titled sections, ending with "restore defaults".
- **Code**: inside `app/`, split into `data/`, `ui/<screen>/`, `ui/components/` and `ui/theme/`. Reuse its theme and components by copying them.
- **Web client**: same palette, button shapes and hierarchy, written as CSS variables (default). It follows the system's light/dark mode.
- **Android baseline**: `minSdk` 26, as there (default).

The module split above stays; `WordGuessing` is a single module and has no tests, and neither is something to copy.

## Platform constraints

These are deliberate decisions. Do not "fix" them.

**The client is a plain web app, not an installable PWA.** It is served over `http://<LAN IP>`, which browsers do not treat as a secure context. These are unavailable there: service workers, Screen Wake Lock, notifications, `crypto.randomUUID()`, `navigator.clipboard`. They *do* work on `localhost`, so code using them passes on a dev machine and fails on real phones. Do not use them. Do not add self-signed HTTPS, which shows every player a security warning.

**Keeping screens on.** Phones must not time out while the game is in the foreground.
- Host app: set the keep-screen-on flag on its screens, including the WebView.
- Web client (default): Screen Wake Lock is unavailable over HTTP, so a tiny bundled video loops inline, started by any tap. No new dependency. It must be **unmuted**, with a silent audio track: measured on Chrome for Android, the screen still turns off for a muted video. So it can lower the player's music and show a media notification, which is why it stops while the page is hidden and players can switch it off. Keep it under 5 s. This is best effort: test it on real Android phones and iPhones, and never rely on it for correctness.

**Hiding the browser bar** (default). Over HTTP, do not count on a manifest alone.
- Android browsers: use the Fullscreen API, entered from a tap such as Join, with a button to re-enter it.
- iPhone: Safari has no fullscreen for ordinary elements. Set `display: standalone` in a manifest and offer an optional "Add to Home Screen" hint. The home screen app may not share the tab's `localStorage`, so it relies on resuming by name.
- Every screen must also work with the bar visible. Test all of this on real phones.
- The home screen hint is shown on the join screen of an iPhone that isn't already running the home screen app.

**Foreground service.** Use type `connectedDevice`, with `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE` and `CHANGE_WIFI_STATE`, plus `WAKE_LOCK` and `INTERNET`. Request `POST_NOTIFICATIONS` at runtime on Android 13+. Hold a partial wake lock and a Wi-Fi lock only while a game is open, and release both on stop.

**Local network permission.** `targetSdk` is 36. Raising it to 37 makes `ACCESS_LOCAL_NETWORK` a required runtime permission, including for incoming connections. Do not raise it without adding that flow.
https://developer.android.com/privacy-and-security/local-network-permission

**Finding the IP.** Enumerate the network interfaces and pick a private IPv4 address. Do not ask only for the active network: with the phone's hotspot on, that may be mobile data. Hotspot mode must work, because it is the fallback when there is no Wi-Fi or when a guest network blocks devices from seeing each other. If several addresses qualify, let the user choose. Refresh the QR code when the address changes. Until the user picks one, follow the best address available (default), so turning the hotspot on later switches to it.

**Distribution** is by APK, outside Google Play. Android's developer verification is due to expand worldwide in 2027, so the app will need to be registered or use the advanced install flow.
https://developer.android.com/developer-verification

**Release builds.** Leave R8/minification off. If it is ever enabled, test a release APK on a phone, because Ktor and serialization can break only there.

## Languages

The host app and the web client support English (the default) and Spanish. Every user-facing string exists in both, including the pause screen and error messages.

- Host app: `res/values/` and `res/values-es/`, with a language setting as in `WordGuessing`.
- Web client: follows the browser's language, falls back to English, and lets the player switch (default).
- The deck language is a host setting, independent of each player's UI language (default).

## Decks

The deck lives in the host app as plain JSON, one bundled file per language:

```json
{ "id": "base", "language": "en", "cards": [ { "id": "001", "word": "…", "definition": "…" } ] }
```

- The owner can add and delete words (each with its definition) in the app. The first change saves a copy of that language's deck to `filesDir`, which replaces the bundled one until defaults are restored.
- The deck editor shows real definitions, so it is unavailable while a game is open (default).
- Write real definitions the way a player would: one short sentence, no dictionary abbreviations, etymology or part of speech. A definition that sounds like a dictionary gives itself away.
- Apply the same checks to bundled decks (in a test) and to words added in the app: unique IDs and words, no empty fields, definitions within 200 chars, and the word absent from its own definition.
- Bundle placeholder cards for now, with a separate list for English and for Spanish. Do not write real cards unprompted. The owner may later ask for uncommon words: check each word and its definition against a reliable source, and write each language's list in that language instead of translating the other.

## Commands

```bash
./gradlew :server:run            # builds the web client, then serves it at http://localhost:8080
cd web && npm run dev            # client with hot reload, proxying /ws to :8080
./gradlew :server:run -Pdeck=es  # play with the Spanish deck
./gradlew test                   # game, server and app unit tests
./gradlew :app:assembleDebug     # debug APK
./gradlew :app:lintDebug         # Android lint (the web client and Kotlin modules have no linter)
./gradlew :game:test --tests '<fully.qualified.TestName>'   # single Kotlin test
cd web && npm test               # client tests (Vitest)
cd web && npx vitest run <file>  # single client test file
cd web && npm run typecheck
./gradlew :app:installDebug      # build and install on a connected phone
adb logcat --pid=$(adb shell pidof -s com.lautarouz.worddefinition)
```

The desktop server takes the host's controls as typed lines: `start`, `next`, `end`, `again`, `pause on`, `pause off`. Browser tabs share `localStorage`, so to play several people on one computer open `?seat=1`, `?seat=2`, `?seat=3`.

Building needs JDK 21, the Android SDK (`sdk.dir` in `local.properties`) and Node 22.12 or newer. `gradle/gradle-daemon-jvm.properties` makes Gradle pick a full JDK 21, because a runtime-only Java fails on `JAVA_COMPILER`. `adb` is not on `PATH`; it is under the SDK's `platform-tools/`. Android Studio is optional, but handy for the SDK, emulator and debugging. On the owner's machine, start the emulator from Android Studio: the command-line headless one segfaults.

`adb forward tcp:<port> localabstract:webview_devtools_remote_<pid>` exposes a debug build's in-app player to the Chrome DevTools protocol, which the Android UI dump can't see into. When testing screen timeouts there, check `dumpsys power` for `UndimDetectorWakeLock` first: after repeated taps Android holds the screen on for several minutes by itself. An emulator is not reachable from the LAN: use `adb forward tcp:8080 tcp:8080` for quick checks and a real phone for anything about networking, background behaviour or QR codes.

`:app` must build the web client and copy it into its assets automatically. Never commit built files.

## Milestones

Work in order. Each one ends in something that runs. Do not start the next without the owner's go-ahead. The screen-by-screen review is deliberately the last piece of building: only testing comes after it, and then the app ships.

1. **Skeleton**: Gradle modules, web project, commands above, placeholder decks of about 20 cards in each language.
2. **Engine**: all rules in `game/`, fully unit-tested.
3. **Playable on desktop**: server, protocol and unstyled client. A full game works across several browser tabs.
4. **Android host**: foreground service, QR code, admin controls, WebView, settings screen and word editor. A full game works across real phones.
5. **Robustness**: reconnection, IP change, hotspot, host screen off for 10+ minutes.
6. **Polish**: visual design, transitions, accessibility. Go through every screen, in the app and the web client, one at a time with the owner, for both looks and ease of navigation.
7. **Final testing**: the whole game on real Android phones and iPhones, then release.

## Working agreements

- Write engine tests before or alongside engine code. Every rule above maps to at least one test.
- In server tests, assert on the raw JSON sent to clients to prove invariant 2.
- Before calling a task done, run the tests and the typecheck. If something needs a physical phone, say so and give the owner exact steps to check it. Never claim it works untested.
- Look up current stable versions instead of relying on memory, and pin them in `gradle/libs.versions.toml` and `package.json`.
- Ask before adding a dependency that is not named here.
- If a rule is ambiguous, ask rather than inventing behaviour. When the owner decides, update this file in the same commit.
- Keep commits small, with one purpose each.

## Out of scope for now

Internet play, accounts, several simultaneous games, saved history, iOS host, chat, and automatic detection of fakes that are "close enough" to the real definition.