import type { RoundInfo } from "../protocol";
import type { ScreenProps } from "./types";

export function Voting({ strings, send, round }: ScreenProps & { round: RoundInfo }) {
  const canVote = round.playing && !round.guessedRight;
  return (
    <section>
      {!round.playing && <p>{strings.watching}</p>}
      {round.guessedRight && <p>{strings.guessedRight}</p>}
      <h2>{strings.pickDefinition}</h2>
      {round.options.map((option) => (
        <button
          key={option.id}
          class="option"
          aria-pressed={round.vote === option.id}
          disabled={!canVote || option.mine}
          onClick={() => send({ type: "vote", optionId: option.id })}
        >
          {option.text}
          {option.mine && ` (${strings.yours})`}
        </button>
      ))}
    </section>
  );
}
