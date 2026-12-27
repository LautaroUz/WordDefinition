export interface Store {
  get(key: string): string | null;
  set(key: string, value: string | null): void;
}

/**
 * localStorage, which some private windows refuse. All tabs share it, so `?seat=2` in the address
 * gives a tab its own player, to try a whole game on one computer.
 */
export function browserStore(seat: string): Store {
  const full = (key: string) => `worddefinition.${seat}.${key}`;
  const memory = new Map<string, string>();
  return {
    get(key) {
      try {
        return localStorage.getItem(full(key));
      } catch {
        return memory.get(key) ?? null;
      }
    },
    set(key, value) {
      if (value === null) memory.delete(key);
      else memory.set(key, value);
      try {
        if (value === null) localStorage.removeItem(full(key));
        else localStorage.setItem(full(key), value);
      } catch {
        // Kept in memory only.
      }
    },
  };
}
