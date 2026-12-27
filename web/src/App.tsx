import { useEffect, useState } from "preact/hooks";
import type { Connection, Snapshot } from "./connection";
import { Join } from "./screens/Join";
import { Lobby } from "./screens/Lobby";
import { Finished, Reveal } from "./screens/Results";
import { Voting } from "./screens/Voting";
import { Writing } from "./screens/Writing";
import type { Store } from "./storage";
import { fill, languages, pickLanguage, type Language, type Strings } from "./strings";
import { secondsLeft, useNow } from "./time";

interface Props {
  connection: Connection;
  store: Store;
  subscribe: (listener: (snapshot: Snapshot) => void) => void;
}

export function App({ connection, store, subscribe }: Props) {
  const [snapshot, setSnapshot] = useState(connection.snapshot);
  const [language, setLanguage] = useState<Language>(() => {
    const saved = store.get("language");
    return saved === "en" || saved === "es" ? saved : pickLanguage(navigator.languages);
  });
  const strings = languages[language];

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
      <Game connection={connection} snapshot={snapshot} strings={strings} />
    </>
  );
}

function Game({ connection, snapshot, strings }: { connection: Connection; snapshot: Snapshot; strings: Strings }) {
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
  if (state === null) {
    return (
      <main>
        {!online && <p>{strings.connecting}</p>}
        {problem}
        <Join
          strings={strings}
          initialName={connection.savedName}
          online={online}
          onJoin={(name) => connection.join(name)}
        />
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
