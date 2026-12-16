import { Effect, Layer } from "effect"
import { HtmlHydrate } from "effect/ui/html"
import Hls from "hls.js"
import { HomePage } from "./pages/HomePage.ts"
import { PlayerPage } from "./pages/PlayerPage.ts"
import { ExtensionPage, FaqPage, PrivacyPage } from "./pages/StaticPages.ts"

const pages: Record<string, any> = {
  "/": HomePage,
  "/app": PlayerPage,
  "/extension": ExtensionPage,
  "/privacy": PrivacyPage,
  "/faq": FaqPage
}

const root = document.getElementById("root")
if (!root) throw new Error("med34 root element is missing")

const Page = pages[window.location.pathname] ?? FaqPage
const stateElement = document.getElementById("state")
const initialState = stateElement?.textContent ? JSON.parse(stateElement.textContent) : null

Layer.launch(HtmlHydrate.hydrate(Page, {}, root, initialState)).pipe(Effect.runFork)

let activeHls: Hls | undefined
let activeMedia: HTMLMediaElement | undefined
let activeSource = ""

const bindCurrentMedia = () => {
  const media = root.querySelector<HTMLMediaElement>("[data-med34-player]")
  if (!media) {
    activeHls?.destroy()
    activeHls = undefined
    activeMedia = undefined
    activeSource = ""
    return
  }

  const source = media.dataset.med34Source || ""
  if (!source || (media === activeMedia && source === activeSource)) return

  activeHls?.destroy()
  activeHls = undefined
  activeMedia = media
  activeSource = source
  media.removeAttribute("src")
  media.load()

  if (/\.m3u8(?:$|[?#])/i.test(source)) {
    if (media.canPlayType("application/vnd.apple.mpegurl")) {
      media.src = source
      return
    }

    if (Hls.isSupported()) {
      const hls = new Hls({ enableWorker: true, lowLatencyMode: true })
      activeHls = hls
      hls.on(Hls.Events.ERROR, (_event, data) => {
        if (data.fatal) {
          document.dispatchEvent(new CustomEvent("med34:playback-error", {
            detail: "HLS playback stopped. The stream may be offline, use an unsupported codec, or reject cross-origin browser playback."
          }))
          hls.destroy()
          if (activeHls === hls) activeHls = undefined
        }
      })
      hls.loadSource(source)
      hls.attachMedia(media)
      return
    }
  }

  media.src = source
}

const observer = new MutationObserver(bindCurrentMedia)
observer.observe(root, {
  childList: true,
  subtree: true,
  attributes: true,
  attributeFilter: ["data-med34-source"]
})
bindCurrentMedia()

const importedPlaylist = new URLSearchParams(window.location.search).get("import")
if (window.location.pathname === "/app" && importedPlaylist) {
  try {
    const bytes = Uint8Array.from(atob(importedPlaylist), (character) => character.charCodeAt(0))
    const playlist = new TextDecoder().decode(bytes)
    requestAnimationFrame(() => {
      document.dispatchEvent(new CustomEvent("med34:import-playlist", { detail: playlist }))
    })
  } catch {
    document.dispatchEvent(new CustomEvent("med34:playback-error", {
      detail: "The imported playlist link was invalid. Export the playlist again from Stream Saver."
    }))
  }
}

window.addEventListener("pagehide", () => {
  observer.disconnect()
  activeHls?.destroy()
}, { once: true })
