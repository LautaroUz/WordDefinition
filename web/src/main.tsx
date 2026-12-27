import { render } from "preact";
import { App } from "./App";
import { Connection, type Snapshot, type Socket } from "./connection";
import { browserStore } from "./storage";
import "./style.css";

const store = browserStore(new URLSearchParams(location.search).get("seat") ?? "1");

let listener: (snapshot: Snapshot) => void = () => {};
const connection = new Connection(
  () => new WebSocket(`ws://${location.host}/ws`) as unknown as Socket,
  store,
  (snapshot) => listener(snapshot),
);
const subscribe = (next: (snapshot: Snapshot) => void) => {
  listener = next;
};

// Phones suspend background tabs and kill their sockets.
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible") connection.wake();
});
connection.connect();

render(<App connection={connection} store={store} subscribe={subscribe} />, document.getElementById("app")!);
