import type { RevealInfo, StateMessage } from "../protocol";
import { fill, type Strings } from "../strings";
import { Players } from "./Players";
import type { ScreenProps } from "./types";

function Scores({ state, strings, points }: { state: StateMessage; strings: Strings; points?: Record<string, number> }) {
  return (
    <>
      <h2>{strings.scores}</h2>
      <Players
        players={[...state.players].sort((a, b) => b.score - a.score)}
        you={state.you}
        strings={strings}
        detail={(player) => `${player.score}${points?.[player.id] ? ` (+${points[player.id]})` : ""}`}
      />
    </>
  );
}

export function Reveal({ state, strings, send, reveal }: ScreenProps & { reveal: RevealInfo }) {
  const me = state.players.find((player) => player.id === state.you);
  const names = (list: string[]) => list.join(", ");
  return (
    <section>
      <h2>{strings.realDefinition}</h2>
      <p class="definition">{reveal.definition}</p>
      {reveal.correctGuessers.length > 0 && (
        <p>{fill(strings.guessedBy, { names: names(reveal.correctGuessers) })}</p>
      )}
      <ul>
        {reveal.options.map((option) => (
          <li key={option.id}>
            <p>{option.real ? <strong>✓ {option.text}</strong> : option.text}</p>
            {option.authors.length > 0 && <p>{fill(strings.writtenBy, { names: names(option.authors) })}</p>}
            {option.voters.length > 0 && <p>{fill(strings.votedBy, { names: names(option.voters) })}</p>}
          </li>
        ))}
      </ul>
      <Scores state={state} strings={strings} points={reveal.points} />
      <button disabled={me?.ready} onClick={() => send({ type: "setReady", ready: true })}>
        {me?.ready ? strings.waitingOthers : strings.continue}
      </button>
    </section>
  );
}

export function Finished({ state, strings }: ScreenProps) {
  const winners = state.players.filter((player) => state.winners.includes(player.id)).map((player) => player.name);
  return (
    <section>
      <h2>{strings.gameOver}</h2>
      {winners.length > 0 && (
        <p>{fill(winners.length === 1 ? strings.winner : strings.winners, { names: winners.join(", ") })}</p>
      )}
      <Scores state={state} strings={strings} />
      <p>{strings.waitingHost}</p>
    </section>
  );
}
