import { useState } from "preact/hooks";
import { MAX_NAME_LENGTH } from "../protocol";
import type { Strings } from "../strings";

interface Props {
  strings: Strings;
  initialName: string;
  online: boolean;
  onJoin: (name: string) => void;
}

export function Join({ strings, initialName, online, onJoin }: Props) {
  const [name, setName] = useState(initialName);
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onJoin(name);
      }}
    >
      <label>
        {strings.yourName}
        <input
          value={name}
          maxLength={MAX_NAME_LENGTH}
          onInput={(event) => setName(event.currentTarget.value)}
        />
      </label>
      <button disabled={!online || name.trim() === ""}>{strings.join}</button>
    </form>
  );
}
