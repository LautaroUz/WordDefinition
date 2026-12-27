import type { ClientMessage, ErrorCode, ServerMessage, StateMessage } from "./protocol";
import type { Store } from "./storage";

export interface Socket {
  send(data: string): void;
  close(): void;
  onopen: (() => void) | null;
  onmessage: ((event: { data: unknown }) => void) | null;
  onclose: (() => void) | null;
}

export interface Snapshot {
  online: boolean;
  /** The last state received. Kept while reconnecting, so the screen and typed text stay. */
  state: StateMessage | null;
  /** When it arrived, to count its timers down. */
  receivedAt: number;
  error: ErrorCode | null;
  /** This player is open somewhere else, so this page stopped trying. */
  replaced: boolean;
}

const FIRST_DELAY = 500;
const MAX_DELAY = 5000;

/** Keeps a socket to the host open and rejoins on its own. It decides nothing about the game. */
export class Connection {
  snapshot: Snapshot = { online: false, state: null, receivedAt: 0, error: null, replaced: false };
  private socket: Socket | null = null;
  private retry: ReturnType<typeof setTimeout> | null = null;
  private delay = FIRST_DELAY;

  constructor(
    private readonly createSocket: () => Socket,
    private readonly store: Store,
    private readonly onChange: (snapshot: Snapshot) => void,
    private readonly now: () => number = () => performance.now(),
  ) {}

  get savedName(): string {
    return this.store.get("name") ?? "";
  }

  /** Opens a new socket, dropping the old one, which may be dead after the phone slept. */
  connect(): void {
    this.drop();
    const socket = this.createSocket();
    this.socket = socket;
    socket.onopen = () => {
      this.delay = FIRST_DELAY;
      this.update({ online: true, replaced: false });
      if (this.store.get("token") !== null) this.sendJoin(this.savedName);
    };
    socket.onmessage = (event) => this.receive(JSON.parse(String(event.data)) as ServerMessage);
    socket.onclose = () => {
      this.drop();
      this.update({ online: false });
      this.retry = setTimeout(() => this.connect(), this.delay);
      this.delay = Math.min(this.delay * 2, MAX_DELAY);
    };
  }

  /** The page is visible again: don't wait for the next retry. */
  wake(): void {
    if (!this.snapshot.replaced) this.connect();
  }

  join(name: string): void {
    this.store.set("name", name);
    this.update({ error: null });
    this.sendJoin(name);
  }

  send(message: ClientMessage): void {
    this.update({ error: null });
    if (this.snapshot.online) this.socket?.send(JSON.stringify(message));
  }

  leave(): void {
    this.send({ type: "leave" });
    this.store.set("token", null);
    this.update({ state: null });
  }

  private sendJoin(name: string): void {
    this.send({ type: "join", name, token: this.store.get("token") });
  }

  private receive(message: ServerMessage): void {
    switch (message.type) {
      case "joined":
        this.store.set("token", message.token);
        break;
      case "state":
        this.update({ state: message, receivedAt: this.now() });
        break;
      case "error":
        if (message.code === "REPLACED") {
          this.drop();
          this.update({ online: false, replaced: true, error: message.code });
          return;
        }
        // A refused join must not be retried by itself.
        if (["NAME_TAKEN", "NAME_INVALID", "GAME_OVER"].includes(message.code)) {
          this.store.set("token", null);
          this.update({ state: null });
        }
        this.update({ error: message.code });
        break;
    }
  }

  private drop(): void {
    if (this.retry !== null) clearTimeout(this.retry);
    this.retry = null;
    const socket = this.socket;
    this.socket = null;
    if (socket === null) return;
    socket.onopen = socket.onmessage = socket.onclose = null;
    socket.close();
  }

  private update(change: Partial<Snapshot>): void {
    this.snapshot = { ...this.snapshot, ...change };
    this.onChange(this.snapshot);
  }
}
