import { describe, expect, it } from "vitest";
import join from "../../fixtures/client/join.json";
import leave from "../../fixtures/client/leave.json";
import ping from "../../fixtures/client/ping.json";
import pong from "../../fixtures/server/pong.json";
import setReady from "../../fixtures/client/setReady.json";
import submitDefinition from "../../fixtures/client/submitDefinition.json";
import vote from "../../fixtures/client/vote.json";
import error from "../../fixtures/server/error.json";
import joined from "../../fixtures/server/joined.json";
import reveal from "../../fixtures/server/state-reveal.json";
import voting from "../../fixtures/server/state-voting.json";
import type {
  OptionInfo,
  PauseInfo,
  PlayerInfo,
  RevealedOption,
  RevealInfo,
  RoundInfo,
  StateMessage,
} from "./protocol";
import { languages } from "./strings";

// The same files are read by the server's tests. Each list below fails the typecheck if a field
// is added to or removed from the type, and the test if the fixtures disagree with it.
type Keys<T> = Record<keyof T, true>;

const state: Keys<StateMessage> = {
  type: true, phase: true, you: true, players: true, countdownMs: true,
  remainingMs: true, pause: true, round: true, reveal: true, winners: true,
};
const player: Keys<PlayerInfo> = { id: true, name: true, connected: true, ready: true, score: true, submitted: true };
const pause: Keys<PauseInfo> = { resumeInMs: true, missing: true };
const round: Keys<RoundInfo> = {
  number: true, totalRounds: true, word: true, playing: true,
  submission: true, options: true, vote: true, guessedRight: true,
};
const option: Keys<OptionInfo> = { id: true, text: true, mine: true };
const revealInfo: Keys<RevealInfo> = { definition: true, options: true, correctGuessers: true, points: true };
const revealed: Keys<RevealedOption> = { id: true, text: true, real: true, authors: true, voters: true };

function expectKeys(value: object, keys: object) {
  expect(Object.keys(value).sort()).toEqual(Object.keys(keys).sort());
}

describe("protocol fixtures", () => {
  it("match the state types", () => {
    for (const fixture of [voting, reveal]) {
      expectKeys(fixture, state);
      expectKeys(fixture.players[0]!, player);
      expectKeys(fixture.round, round);
      expectKeys(fixture.round.options[0]!, option);
    }
    expectKeys(voting.pause, pause);
    expectKeys(reveal.reveal, revealInfo);
    expectKeys(reveal.reveal.options[0]!, revealed);
  });

  it("cover every message", () => {
    expect([join, setReady, submitDefinition, vote, leave, ping].map((m) => m.type)).toEqual([
      "join", "setReady", "submitDefinition", "vote", "leave", "ping",
    ]);
    expect(joined.type).toBe("joined");
    expect(pong.type).toBe("pong");
    expect(languages.en.errors).toHaveProperty(error.code);
  });
});
