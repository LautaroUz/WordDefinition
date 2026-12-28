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
  error: ErrorCode | "OFFLINE" | null;
  /** When the connection was last lost, or null while there is one. */
  offlineSince: number | null;
  /** This player is open somewhere else, so this page stopped trying. */
  replaced: boolean;
}

const FIRST_DELAY = 500;
const MAX_DELAY = 5000;
const HEARTBEAT = 3000;
/** Silence for this long means the socket is dead, even if it looks open. */
const SILENCE_LIMIT = 8000;
const CONNECT_LIMIT = 5000;

/** Keeps a socket to the host open and rejoins on its own. It decides nothing about the game. */
export class Connection {
  snapshot: Snapshot = {
    online: false, state: null, receivedAt: 0, error: null, replaced: false, offlineSince: null,
  };
  private watchdog: ReturnType<typeof setInterval> | null = null;
  private openedAt = 0;
  private heardAt = 0;
  private socket: Socket | null = null;
  private retry: ReturnType<typeof setTimeout> | null = null;
  private delay = FIRST_DELAY;

  constructor(
    private readonly createSocket: () => Socket,
    private readonly store: Store,
    private readonly onChange: (snapshot: Snapshot) => void,
    private readonly now: () => number = () => performance.now(),
    /** Background tabs get their timers slowed down, so silence means nothing there. */
    private readonly visible: () => boolean = () => true,
  ) {}

  get savedName(): string {
    return this.store.get("name") ?? "";
  }

  /** Opens a new socket, dropping the old one, which may be dead after the phone slept. */
  connect(): void {
    this.drop();
    this.lost();
    const socket = this.createSocket();
    this.socket = socket;
    this.openedAt = this.now();
    this.watchdog = setInterval(() => this.check(), HEARTBEAT);
    socket.onopen = () => {
      this.delay = FIRST_DELAY;
      this.heardAt = this.now();
      const error = this.snapshot.error === "OFFLINE" ? null : this.snapshot.error;
      this.update({ online: true, replaced: false, offlineSince: null, error });
      if (this.store.get("token") !== null) this.sendJoin(this.savedName);
    };
    socket.onmessage = (event) => {
      this.heardAt = this.now();
      this.receive(JSON.parse(String(event.data)) as ServerMessage);
    };
    socket.onclose = () => this.retryLater();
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
    if (!this.snapshot.online) {
      this.update({ error: "OFFLINE" });
      return;
    }
    this.update({ error: null });
    this.socket?.send(JSON.stringify(message));
  }

  leave(): void {
    // Offline, the host wouldn't hear it and would keep the player.
    const sent = this.snapshot.online;
    this.send({ type: "leave" });
    if (!sent) return;
    this.store.set("token", null);
    this.update({ state: null });
  }

  private retryLater(): void {
    this.drop();
    this.lost();
    this.retry = setTimeout(() => this.connect(), this.delay);
    this.delay = Math.min(this.delay * 2, MAX_DELAY);
  }

  private lost(): void {
    this.update({ online: false, offlineSince: this.snapshot.offlineSince ?? this.now() });
  }

  private check(): void {
    if (!this.visible()) return;
    if (!this.snapshot.online) {
      if (this.now() - this.openedAt >= CONNECT_LIMIT) this.retryLater();
    } else if (this.now() - this.heardAt >= SILENCE_LIMIT) {
      this.retryLater();
    } else {
      this.socket?.send(JSON.stringify({ type: "ping" } satisfies ClientMessage));
    }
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
    if (this.watchdog !== null) clearInterval(this.watchdog);
    this.watchdog = null;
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
