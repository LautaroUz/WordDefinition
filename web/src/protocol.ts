// Mirrors server/…/Protocol.kt. Change both together, along with the files in fixtures/.

export type ClientMessage =
  | { type: "join"; name: string; token: string | null }
  | { type: "setReady"; ready: boolean }
  | { type: "submitDefinition"; text: string }
  | { type: "vote"; optionId: string }
  | { type: "leave" }
  | { type: "ping" };

export type ServerMessage =
  | { type: "joined"; playerId: string; token: string }
  | { type: "pong" }
  | { type: "error"; code: ErrorCode }
  | StateMessage;

export type ErrorCode =
  | "UNKNOWN_PLAYER"
  | "NAME_INVALID"
  | "NAME_TAKEN"
  | "GAME_OVER"
  | "WRONG_PHASE"
  | "PAUSED"
  | "ALREADY_STARTING"
  | "NOT_PLAYING"
  | "TEXT_EMPTY"
  | "TEXT_TOO_LONG"
  | "ALREADY_CORRECT"
  | "UNKNOWN_OPTION"
  | "OWN_OPTION"
  | "NOT_ENOUGH_PLAYERS"
  | "NO_CARDS"
  | "BAD_MESSAGE"
  | "NOT_JOINED"
  | "ALREADY_JOINED"
  | "REPLACED";

export type Phase = "lobby" | "writing" | "voting" | "reveal" | "finished";

export interface StateMessage {
  type: "state";
  phase: Phase;
  you: string;
  players: PlayerInfo[];
  countdownMs: number | null;
  remainingMs: number | null;
  pause: PauseInfo | null;
  round: RoundInfo | null;
  reveal: RevealInfo | null;
  winners: string[];
}

export interface PlayerInfo {
  id: string;
  name: string;
  connected: boolean;
  ready: boolean;
  score: number;
  submitted: boolean;
}

export interface PauseInfo {
  resumeInMs: number | null;
  missing: string[];
}

export interface RoundInfo {
  number: number;
  totalRounds: number;
  word: string;
  playing: boolean;
  submission: string | null;
  options: OptionInfo[];
  vote: string | null;
  guessedRight: boolean;
}

export interface OptionInfo {
  id: string;
  text: string;
  mine: boolean;
}

export interface RevealInfo {
  definition: string;
  options: RevealedOption[];
  correctGuessers: string[];
  points: Record<string, number>;
}

export interface RevealedOption {
  id: string;
  text: string;
  real: boolean;
  authors: string[];
  voters: string[];
}

export const MAX_NAME_LENGTH = 20;
export const MAX_DEFINITION_LENGTH = 200;
