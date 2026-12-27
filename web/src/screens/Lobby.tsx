import { fill } from "../strings";
import { Players } from "./Players";
import type { ScreenProps } from "./types";

export function Lobby({ state, strings, send, countdown }: ScreenProps & { countdown: number | null }) {
  const me = state.players.find((player) => player.id === state.you);
  return (
    <section>
      <h2>{strings.players}</h2>
      <Players
        players={state.players}
        you={state.you}
        strings={strings}
        detail={(player) => (player.ready ? strings.ready : strings.notReady)}
      />
      <p>{countdown === null ? strings.needPlayers : fill(strings.startingIn, { n: countdown })}</p>
      <button
        disabled={countdown !== null && me?.ready}
        onClick={() => send({ type: "setReady", ready: !me?.ready })}
      >
        {me?.ready ? strings.cancelReady : strings.imReady}
      </button>
    </section>
  );
}
