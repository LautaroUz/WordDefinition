import { useEffect, useState } from "preact/hooks";
import type { KeepAwake } from "./awake";
import type { Connection, Snapshot } from "./connection";
import { Join } from "./screens/Join";
import { Lobby } from "./screens/Lobby";
import { Finished, Reveal } from "./screens/Results";
import { Voting } from "./screens/Voting";
import { Writing } from "./screens/Writing";
import type { Store } from "./storage";
import { fill, languages, pickLanguage, type Language, type Strings } from "./strings";
import { secondsLeft, useNow } from "./time";

/** After this long offline, suggest that the host's address changed. */
const ADDRESS_HINT_MS = 12_000;

interface Props {
  connection: Connection;
  store: Store;
  subscribe: (listener: (snapshot: Snapshot) => void) => void;
  awake: KeepAwake;
  /** Inside the host app, which keeps the screen on and has no browser bar. */
  inApp: boolean;
}

export function App({ connection, store, subscribe, awake, inApp }: Props) {
  const [snapshot, setSnapshot] = useState(connection.snapshot);
  const [language, setLanguage] = useState<Language>(() => {
    const saved = store.get("language");
    return saved === "en" || saved === "es" ? saved : pickLanguage(navigator.languages);
  });
  const strings = languages[language];
  const [keepOn, setKeepOn] = useState(() => store.get("keepScreenOn") !== "off");
  const fullscreen = useFullscreen();

  // Any tap will do, so it also starts again after a reload.
  useEffect(() => {
    if (inApp || !keepOn) {
      awake.stop();
      return;
    }
    const start = () => awake.start();
    // The clip has sound as far as the phone knows, so it must not play behind other apps.
    const follow = () => (document.visibilityState === "visible" ? awake.start() : awake.stop());
    document.addEventListener("click", start);
    document.addEventListener("visibilitychange", follow);
    return () => {
      document.removeEventListener("click", start);
      document.removeEventListener("visibilitychange", follow);
    };
  }, [awake, inApp, keepOn]);

  useEffect(() => {
    subscribe(setSnapshot);
    setSnapshot(connection.snapshot);
  }, [connection, subscribe]);
  useEffect(() => {
    document.documentElement.lang = language;
  }, [language]);

  return (
    <>
      <header>
        <h1>{strings.title}</h1>
        <label>
          {strings.language}
          <select
            value={language}
            onChange={(event) => {
              const chosen = event.currentTarget.value as Language;
              store.set("language", chosen);
              setLanguage(chosen);
            }}
          >
            <option value="en">English</option>
            <option value="es">Español</option>
          </select>
        </label>
      </header>
      {!inApp && (
        <div class="screen-options">
          <label>
            <input
              type="checkbox"
              checked={keepOn}
              onChange={(event) => {
                const on = event.currentTarget.checked;
                store.set("keepScreenOn", on ? "on" : "off");
                setKeepOn(on);
                if (on) awake.start();
              }}
            />
            {strings.keepScreenOn}
          </label>
          {fullscreen.available && !fullscreen.active && (
            <button type="button" onClick={fullscreen.enter}>
              {strings.fullScreen}
            </button>
          )}
        </div>
      )}
      <Game
        connection={connection}
        snapshot={snapshot}
        strings={strings}
        onJoin={inApp ? undefined : fullscreen.enter}
        hint={!inApp && isIphoneTab() ? strings.addToHomeScreen : null}
      />
    </>
  );
}

/** iPhones can't go full screen, but a page added to the home screen has no bars. */
function isIphoneTab(): boolean {
  const standalone = (navigator as { standalone?: boolean }).standalone === true;
  return /iPhone|iPod/.test(navigator.userAgent) && !standalone;
}

function useFullscreen() {
  const [active, setActive] = useState(() => !!document.fullscreenElement);
  useEffect(() => {
    const update = () => setActive(!!document.fullscreenElement);
    document.addEventListener("fullscreenchange", update);
    return () => document.removeEventListener("fullscreenchange", update);
  }, []);
  return {
    active,
    available: document.fullscreenEnabled === true,
    enter: () => {
      if (document.fullscreenEnabled && !document.fullscreenElement) {
        void document.documentElement.requestFullscreen({ navigationUI: "hide" }).catch(() => {});
      }
    },
  };
}

interface GameProps {
  connection: Connection;
  snapshot: Snapshot;
  strings: Strings;
  /** Runs from the tap on Join, which browsers require for full screen. */
  onJoin?: () => void;
  hint: string | null;
}

function Game({ connection, snapshot, strings, onJoin, hint }: GameProps) {
  const now = useNow();
  const { state, online, error, replaced, receivedAt } = snapshot;
  const send = connection.send.bind(connection);
  const left = (ms: number | null) => (ms === null ? null : secondsLeft(ms, receivedAt, now));

  if (replaced) {
    return (
      <main>
        <p role="alert">{strings.errors.REPLACED}</p>
        <button onClick={() => connection.connect()}>{strings.playHere}</button>
      </main>
    );
  }

  const problem = error !== null && <p role="alert">{strings.errors[error]}</p>;
  const longOffline = !online && snapshot.offlineSince !== null && now - snapshot.offlineSince > ADDRESS_HINT_MS;
  const addressHint = longOffline && <p>{strings.addressChanged}</p>;
  if (state === null) {
    return (
      <main>
        {!online && <p>{strings.connecting}</p>}
        {addressHint}
        {problem}
        <Join
          strings={strings}
          initialName={connection.savedName}
          online={online}
          onJoin={(name) => {
            onJoin?.();
            connection.join(name);
          }}
        />
        {hint !== null && <p>{hint}</p>}
      </main>
    );
  }

  const { round, reveal, pause } = state;
  const timer = pause === null ? left(state.remainingMs) : null;
  const resumeIn = pause === null ? null : left(pause.resumeInMs);
  const props = { state, strings, send };

  return (
    <>
      {!online && <p role="status">{strings.reconnecting}</p>}
      {addressHint}
      {problem}
      {/* The screen stays underneath the pause, so typed text is not lost. */}
      <main inert={pause !== null}>
        {round !== null && (
          <>
            <p>
              {fill(strings.round, { n: round.number, total: round.totalRounds })}
              {timer !== null && ` · ${fill(strings.timeLeft, { n: timer })}`}
            </p>
            <h2 class="word">{round.word}</h2>
          </>
        )}
        {state.phase === "lobby" && <Lobby {...props} countdown={left(state.countdownMs)} />}
        {state.phase === "writing" && round && (
          <Writing key={`${round.number} ${round.word}`} {...props} round={round} />
        )}
        {state.phase === "voting" && round && <Voting {...props} round={round} />}
        {state.phase === "reveal" && reveal && <Reveal {...props} reveal={reveal} />}
        {state.phase === "finished" && <Finished {...props} />}
        <button class="leave" onClick={() => connection.leave()}>
          {strings.leave}
        </button>
      </main>
      {pause !== null && (
        <div class="pause" role="alertdialog" aria-label={strings.paused}>
          <h2>{strings.paused}</h2>
          <p>
            {resumeIn !== null
              ? fill(strings.resumingIn, { n: resumeIn })
              : pause.missing.length > 0
                ? fill(strings.waitingFor, { names: pause.missing.join(", ") })
                : strings.waitingForPlayers}
          </p>
        </div>
      )}
    </>
  );
}
