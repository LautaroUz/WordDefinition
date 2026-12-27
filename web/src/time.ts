import { useEffect, useState } from "preact/hooks";

/** Whole seconds left of a timer that had `ms` left when it arrived at `receivedAt`. */
export function secondsLeft(ms: number, receivedAt: number, now: number): number {
  return Math.ceil(Math.max(0, ms - (now - receivedAt)) / 1000);
}

export function useNow(): number {
  const [now, setNow] = useState(() => performance.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(performance.now()), 250);
    return () => clearInterval(timer);
  }, []);
  return now;
}
