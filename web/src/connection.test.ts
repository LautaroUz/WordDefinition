import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { Connection, type Socket } from "./connection";
import type { Store } from "./storage";

class FakeSocket implements Socket {
  sent: unknown[] = [];
  closed = false;
  onopen: (() => void) | null = null;
  onmessage: ((event: { data: unknown }) => void) | null = null;
  onclose: (() => void) | null = null;
  send(data: string) {
    this.sent.push(JSON.parse(data));
  }
  close() {
    this.closed = true;
  }
  say(message: object) {
    this.onmessage?.({ data: JSON.stringify(message) });
  }
}

function setup(saved: Record<string, string> = {}) {
  const values = new Map(Object.entries(saved));
  const store: Store = {
    get: (key) => values.get(key) ?? null,
    set: (key, value) => void (value === null ? values.delete(key) : values.set(key, value)),
  };
  const sockets: FakeSocket[] = [];
  const connection = new Connection(
    () => {
      const socket = new FakeSocket();
      sockets.push(socket);
      return socket;
    },
    store,
    () => {},
    () => 42,
  );
  connection.connect();
  return { connection, store, sockets, last: () => sockets[sockets.length - 1]! };
}

beforeEach(() => void vi.useFakeTimers());
afterEach(() => void vi.useRealTimers());

describe("Connection", () => {
  it("does not join by itself the first time", () => {
    const { last } = setup();
    last().onopen?.();
    expect(last().sent).toEqual([]);
  });

  it("keeps the token and rejoins with it after the socket drops", () => {
    const { connection, sockets, last } = setup();
    last().onopen?.();
    connection.join("Ana");
    last().say({ type: "joined", playerId: "a1", token: "t1" });

    last().onclose?.();
    expect(connection.snapshot.online).toBe(false);
    vi.advanceTimersByTime(500);
    last().onopen?.();

    expect(sockets).toHaveLength(2);
    expect(last().sent).toEqual([{ type: "join", name: "Ana", token: "t1" }]);
  });

  it("waits longer after each failure, up to 5 seconds", () => {
    const { sockets, last } = setup();
    for (const delay of [500, 1000, 2000, 4000, 5000, 5000]) {
      const before = sockets.length;
      last().onclose?.();
      vi.advanceTimersByTime(delay - 1);
      expect(sockets).toHaveLength(before);
      vi.advanceTimersByTime(1);
      expect(sockets).toHaveLength(before + 1);
    }
  });

  it("replaces the socket as soon as the page is visible again", () => {
    const { connection, sockets } = setup();
    connection.wake();
    expect(sockets).toHaveLength(2);
    expect(sockets[0]!.closed).toBe(true);
  });

  it("stops trying once the player is open somewhere else", () => {
    const { connection, sockets, last } = setup({ token: "t1", name: "Ana" });
    last().onopen?.();
    last().say({ type: "error", code: "REPLACED" });

    vi.advanceTimersByTime(60_000);
    connection.wake();

    expect(connection.snapshot.replaced).toBe(true);
    expect(sockets).toHaveLength(1);
  });

  it("forgets the token when the join is refused or the player leaves", () => {
    const refused = setup({ token: "t1", name: "Ana" });
    refused.last().onopen?.();
    refused.last().say({ type: "error", code: "NAME_TAKEN" });
    expect(refused.store.get("token")).toBeNull();
    expect(refused.connection.snapshot.error).toBe("NAME_TAKEN");

    const leaving = setup({ token: "t1", name: "Ana" });
    leaving.last().onopen?.();
    leaving.connection.leave();
    expect(leaving.last().sent.at(-1)).toEqual({ type: "leave" });
    expect(leaving.store.get("token")).toBeNull();
  });
});
