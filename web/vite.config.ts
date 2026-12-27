import { defineConfig } from "vite";

export default defineConfig({
  // Vite compiles Preact's JSX itself, so no plugin is needed.
  oxc: { jsx: { runtime: "automatic", importSource: "preact" } },
  server: {
    proxy: { "/ws": { target: "ws://localhost:8080", ws: true } },
  },
});
