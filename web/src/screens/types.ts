import type { ClientMessage, StateMessage } from "../protocol";
import type { Strings } from "../strings";

export interface ScreenProps {
  state: StateMessage;
  strings: Strings;
  send: (message: ClientMessage) => void;
}
