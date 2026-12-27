import type { PlayerInfo } from "../protocol";
import type { Strings } from "../strings";

interface Props {
  players: PlayerInfo[];
  you: string;
  strings: Strings;
  /** What to say about each one besides their name. */
  detail: (player: PlayerInfo) => string;
}

export function Players({ players, you, strings, detail }: Props) {
  return (
    <ul>
      {players.map((player) => (
        <li key={player.id}>
          <strong>{player.name}</strong>
          {player.id === you && ` (${strings.you})`} {detail(player)}
          {!player.connected && ` · ${strings.offline}`}
        </li>
      ))}
    </ul>
  );
}
