import { defineConfig } from "vite"
import { plugin as htmlServer } from "effect/ui/html/HtmlServerVite"

export default defineConfig({
  plugins: [
    htmlServer({
      entry: "/src/entry.server.ts",
      origin: process.env.VITE_SITE_URL || "https://med34-web.workers.dev"
    })
  ],
  build: {
    outDir: "dist/client",
    emptyOutDir: true,
    sourcemap: false
  }
})
