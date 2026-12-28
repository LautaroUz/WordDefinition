import { render } from "preact";
import { App } from "./App";
import { KeepAwake } from "./awake";
import { Connection, type Snapshot, type Socket } from "./connection";
import { browserStore } from "./storage";
import "./style.css";

const query = new URLSearchParams(location.search);
const store = browserStore(query.get("seat") ?? "1");
const awake = new KeepAwake(() => document.body.appendChild(document.createElement("video")));

let listener: (snapshot: Snapshot) => void = () => {};
const connection = new Connection(
  () => new WebSocket(`ws://${location.host}/ws`) as unknown as Socket,
  store,
  (snapshot) => listener(snapshot),
  () => performance.now(),
  () => document.visibilityState === "visible",
);
const subscribe = (next: (snapshot: Snapshot) => void) => {
  listener = next;
};

// Phones suspend background tabs and kill their sockets.
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible") connection.wake();
});
connection.connect();

render(
  <App
    connection={connection}
    store={store}
    subscribe={subscribe}
    awake={awake}
    inApp={query.has("app")}
  />,
  document.getElementById("app")!,
);
