import { fileURLToPath } from "node:url"
import { resolve } from "node:path"
import { defineConfig } from "vite"

const root = fileURLToPath(new URL(".", import.meta.url))

export default defineConfig({
  root,
  publicDir: resolve(root, "public"),
  appType: "mpa",
  build: {
    outDir: resolve(root, "dist"),
    emptyOutDir: true,
    rollupOptions: {
      input: {
        home: resolve(root, "index.html"),
        player: resolve(root, "player/index.html"),
        features: resolve(root, "features/index.html"),
        downloads: resolve(root, "downloads/index.html"),
        privacy: resolve(root, "privacy/index.html"),
        extension: resolve(root, "chrome-extension/index.html")
      }
    }
  },
  server: { port: 5173, strictPort: true },
  preview: { port: 4173, strictPort: true }
})
