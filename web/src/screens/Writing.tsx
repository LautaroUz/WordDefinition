import { useState } from "preact/hooks";
import { MAX_DEFINITION_LENGTH, type RoundInfo } from "../protocol";
import { fill } from "../strings";
import { Players } from "./Players";
import type { ScreenProps } from "./types";

export function Writing({ state, strings, send, round }: ScreenProps & { round: RoundInfo }) {
  const [draft, setDraft] = useState(round.submission ?? "");
  return (
    <section>
      {round.playing ? (
        <form
          onSubmit={(event) => {
            event.preventDefault();
            send({ type: "submitDefinition", text: draft });
          }}
        >
          <label>
            {strings.yourDefinition}
            <textarea
              rows={3}
              value={draft}
              maxLength={MAX_DEFINITION_LENGTH}
              onInput={(event) => setDraft(event.currentTarget.value)}
            />
          </label>
          <button disabled={draft.trim() === ""}>
            {round.submission === null ? strings.send : strings.update}
          </button>
          {round.submission !== null && <p>{fill(strings.sent, { text: round.submission })}</p>}
        </form>
      ) : (
        <p>{strings.watching}</p>
      )}
      <Players
        players={state.players}
        you={state.you}
        strings={strings}
        detail={(player) => (player.submitted ? strings.submitted : "…")}
      />
    </section>
  );
}
