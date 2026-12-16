import { UiSchema } from "@effect/ui"
import { BrowserHost, Html } from "@effect/ui/html"
import { Effect, Layer, Schema } from "effect"

const PlayerModel = Schema.Struct({
  url: Schema.String,
  source: Schema.String,
  mode: Schema.Literals(["audio", "video"]),
  notice: Schema.String
})

const PlayerMessage = UiSchema.TaggedEnum({
  UrlChanged: { value: Schema.String },
  LoadRequested: { value: Schema.String },
  Cleared: {}
})

const isVideoSource = (value: string): boolean => {
  const clean = value.toLowerCase().split(/[?#]/, 1)[0] ?? value.toLowerCase()
  return clean.endsWith(".m3u8") ||
    [".mp4", ".m4v", ".webm", ".mov", ".mkv", ".ogv", ".ts"].some((extension) => clean.endsWith(extension)) ||
    value.endsWith("#video")
}
const safeMediaUrl = (value: string): boolean => {
  if (value.startsWith("blob:")) return true
  try {
    const url = new URL(value)
    return ["http:", "https:"].includes(url.protocol)
  } catch { return false }
}

export const Player = Html.component({
  name: "Med34WebPlayer",
  model: PlayerModel,
  message: PlayerMessage
}).make({
  init: () => ({
    url: "", source: "", mode: "audio" as const,
    notice: "Paste a direct audio, video, radio or HLS URL, or choose a local file."
  }),
  update: {
    UrlChanged: ($, message) => $.evolve({ url: message.value }),
    LoadRequested: ($, message) => {
      const source = message.value.trim()
      if (!source) return $.evolve({ source: "", notice: "Enter a media URL or select a local file first." })
      if (!safeMediaUrl(source)) return $.evolve({ source: "", notice: "Use a complete http:// or https:// media URL." })
      return $.evolve({
        source, mode: isVideoSource(source) ? "video" : "audio",
        notice: "Media loaded. Press Play in the player controls to start."
      })
    },
    Cleared: ($) => $.evolve({ url: "", source: "", notice: "Player cleared. Add a new stream or local file." })
  },
  view: (h, model) =>
    h.div.class("player-ui").children(
      h.div.class("player-input-row").children(
        h.label.attr("for", "stream-url").children("Media or stream URL"),
        h.input.attr("id", "stream-url").attr("type", "url")
          .attr("placeholder", "https://example.com/live.m3u8")
          .value(model.url)
          .on("input", ({ value }) => PlayerMessage.UrlChanged({ value })),
        h.button.attr("id", "load-stream").attr("type", "button")
          .on("click", () => PlayerMessage.LoadRequested({ value: model.url }))
          .children("Load media"),
        h.button.attr("type", "button").class("button-secondary")
          .on("click", PlayerMessage.Cleared()).children("Clear")
      ),
      h.div.class("player-input-row file-input-row").children(
        h.label.attr("for", "local-file").children("Open local media"),
        h.input.attr("id", "local-file").attr("type", "file")
          .attr("accept", "audio/*,video/*,.mp3,.flac,.wav,.m4a,.mp4,.webm,.mov,.mkv"),
        h.label.attr("for", "playlist-file").children("Import M3U/M3U8"),
        h.input.attr("id", "playlist-file").attr("type", "file")
          .attr("accept", ".m3u,.m3u8,audio/x-mpegurl,application/vnd.apple.mpegurl")
      ),
      h.p.class("player-status").attr("role", "status").attr("aria-live", "polite").children(model.notice),
      h.video.class(model.mode === "video" && model.source ? "media-stage" : "media-stage is-hidden")
        .attr("id", "med34-video").attr("data-med34-source", model.mode === "video" ? model.source : "")
        .attr("controls", "").attr("playsinline", "").attr("preload", "metadata"),
      h.audio.class(model.mode === "audio" && model.source ? "media-audio" : "media-audio is-hidden")
        .attr("id", "med34-audio").attr("src", model.mode === "audio" ? model.source : "")
        .attr("controls", "").attr("preload", "metadata"),
      h.div.class("playlist-results").children(
        h.h3("Imported playlist"),
        h.p.class("muted").children("Choose a remote M3U/M3U8 playlist. Browser security does not allow a web page to open arbitrary sibling files referenced by a local playlist."),
        h.div.attr("id", "playlist-list").attr("aria-live", "polite")
      )
    )
})

export const mountPlayer = (element: HTMLElement): void => {
  Layer.launch(BrowserHost.mount(Player, {}, element)).pipe(Effect.runFork)
}
