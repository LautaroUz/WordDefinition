import { describe, expect, it, vi } from "vitest";
import { KeepAwake } from "./awake";

function fakeVideo() {
  const video = {
    paused: true,
    muted: false,
    loop: false,
    playsInline: false,
    src: "",
    className: "",
    setAttribute: () => {},
    play: vi.fn(async () => void (video.paused = false)),
    pause: vi.fn(() => void (video.paused = true)),
  };
  return video;
}

describe("KeepAwake", () => {
  it("loops one unmuted clip, however often it is started", () => {
    const video = fakeVideo();
    const create = vi.fn(() => video as unknown as HTMLVideoElement);
    const awake = new KeepAwake(create);

    awake.start();
    awake.start();

    expect(create).toHaveBeenCalledOnce();
    expect(video.play).toHaveBeenCalledOnce();
    expect(video.loop).toBe(true);
    // A muted video lets the screen turn off.
    expect(video.muted).toBe(false);
  });

  it("can be stopped and started again", () => {
    const video = fakeVideo();
    const awake = new KeepAwake(() => video as unknown as HTMLVideoElement);

    awake.start();
    awake.stop();
    awake.start();

    expect(video.play).toHaveBeenCalledTimes(2);
  });
});
