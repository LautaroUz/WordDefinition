import clip from "./assets/awake.mp4";

/**
 * Keeps the screen from timing out. The Screen Wake Lock API doesn't work over plain HTTP, so a
 * tiny clip loops instead. It has to be unmuted with a (silent) audio track: browsers let the
 * screen turn off for muted video. It is short so that other audio is only turned down, not stopped.
 *
 * Best effort. Nothing may depend on it.
 */
export class KeepAwake {
  private video: HTMLVideoElement | null = null;

  constructor(private readonly create: () => HTMLVideoElement) {}

  /** Browsers only allow this from a tap, at least the first time. */
  start(): void {
    this.video ??= this.build();
    if (this.video.paused) void this.video.play()?.catch(() => {});
  }

  stop(): void {
    this.video?.pause();
  }

  private build(): HTMLVideoElement {
    const video = this.create();
    video.src = clip;
    video.loop = true;
    video.playsInline = true;
    video.setAttribute("aria-hidden", "true");
    // Hidden elements don't count, so it is on screen but too small to see.
    video.className = "awake";
    return video;
  }
}
