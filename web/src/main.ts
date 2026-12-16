import Hls from "hls.js"
import "./styles.css"
import { mountPlayer } from "./player"

const root = document.getElementById("app")
if (root) mountPlayer(root)

const playerUrl = document.getElementById("stream-url") as HTMLInputElement | null
const loadButton = document.getElementById("load-stream") as HTMLButtonElement | null
const video = document.getElementById("med34-video") as HTMLVideoElement | null
let activeHls: Hls | undefined
let activeVideoSource = ""
let previousLocalObjectUrl: string | undefined

const loadVideoSource = (): void => {
  if (!video) return
  const source = video.dataset.med34Source ?? ""
  if (!source) {
    activeHls?.destroy(); activeHls = undefined; activeVideoSource = ""
    video.pause(); video.removeAttribute("src"); video.load(); return
  }
  if (source === activeVideoSource) return
  activeHls?.destroy(); activeHls = undefined; activeVideoSource = source
  video.pause(); video.removeAttribute("src")
  const isHls = /\.m3u8(?:$|[?#])/i.test(source)
  if (isHls && !video.canPlayType("application/vnd.apple.mpegurl") && Hls.isSupported()) {
    activeHls = new Hls({ enableWorker: true, lowLatencyMode: true })
    activeHls.loadSource(source); activeHls.attachMedia(video)
  } else { video.src = source; video.load() }
}
if (root && video) {
  new MutationObserver(loadVideoSource).observe(root, {
    attributes: true, attributeFilter: ["data-med34-source"], childList: true, subtree: true
  })
  loadVideoSource()
}

const updateUrlAndLoad = (url: string): void => {
  if (!playerUrl || !loadButton) return
  playerUrl.value = url
  playerUrl.dispatchEvent(new Event("input", { bubbles: true }))
  loadButton.click()
}

const localFileInput = document.getElementById("local-file") as HTMLInputElement | null
localFileInput?.addEventListener("change", () => {
  const file = localFileInput.files?.[0]
  if (!file) return
  if (previousLocalObjectUrl) URL.revokeObjectURL(previousLocalObjectUrl)
  previousLocalObjectUrl = URL.createObjectURL(file)
  updateUrlAndLoad(previousLocalObjectUrl + (file.type.startsWith("video/") ? "#video" : ""))
})

const parseM3u = (text: string): Array<{ title: string; url: string }> => {
  const tracks: Array<{ title: string; url: string }> = []
  let pendingTitle = ""
  for (const rawLine of text.split(/\r?\n/)) {
    const line = rawLine.trim().replace(/^\uFEFF/, "")
    if (!line) continue
    if (line.startsWith("#EXTINF:")) { pendingTitle = line.split(",", 2)[1]?.trim() ?? ""; continue }
    if (line.startsWith("#")) continue
    try {
      const url = new URL(line)
      if (url.protocol === "http:" || url.protocol === "https:") {
        tracks.push({ title: pendingTitle || url.pathname.split("/").filter(Boolean).at(-1) || url.hostname, url: url.href })
      }
    } catch { /* Relative local paths cannot be read from a browser playlist import. */ }
    pendingTitle = ""
  }
  return tracks
}

const playlistInput = document.getElementById("playlist-file") as HTMLInputElement | null
const playlistList = document.getElementById("playlist-list")
playlistInput?.addEventListener("change", async () => {
  const file = playlistInput.files?.[0]
  if (!file || !playlistList) return
  const tracks = parseM3u(await file.text())
  playlistList.replaceChildren()
  if (tracks.length === 0) { playlistList.textContent = "No absolute HTTP(S) media URLs were found in this playlist."; return }
  for (const [index, track] of tracks.entries()) {
    const button = document.createElement("button")
    button.type = "button"; button.className = "playlist-item"
    button.textContent = String(index + 1).padStart(2, "0") + "  " + track.title
    button.addEventListener("click", () => updateUrlAndLoad(track.url))
    playlistList.append(button)
  }
  playlistList.setAttribute("aria-label", String(tracks.length) + " playlist items")
})

const openFromQuery = (): void => {
  const url = new URL(location.href).searchParams.get("url")
  if (!url || !playerUrl || !loadButton) return
  try { const parsed = new URL(url); if (!["http:", "https:"].includes(parsed.protocol)) return } catch { return }
  updateUrlAndLoad(url)
}
if (root) {
  let attempts = 0
  const waitForMount = (): void => {
    attempts += 1
    if (playerUrl && loadButton) { openFromQuery(); return }
    if (attempts < 60) requestAnimationFrame(waitForMount)
  }
  requestAnimationFrame(waitForMount)
}
window.addEventListener("pagehide", () => {
  activeHls?.destroy()
  if (previousLocalObjectUrl) URL.revokeObjectURL(previousLocalObjectUrl)
})
