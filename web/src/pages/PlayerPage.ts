import { Effect, Schema } from "effect"
import { Command, Head, UiSchema } from "effect/ui"
import { Html, HtmlFiles, HtmlHead, HtmlSubscription } from "effect/ui/html"

const SiteUrl = (import.meta.env.VITE_SITE_URL || "https://med34-web.workers.dev").replace(/\/$/, "")
const MediaKind = Schema.Literals(["video", "audio"])
const QueueItemSchema = Schema.Struct({
  id: Schema.String,
  title: Schema.String,
  source: Schema.String,
  kind: MediaKind
})
type QueueItem = typeof QueueItemSchema.Type

const ModelSchema = Schema.Struct({
  urlInput: Schema.String,
  kind: MediaKind,
  items: Schema.Array(QueueItemSchema),
  activeId: Schema.NullOr(Schema.String),
  notice: Schema.String
})

const Message = UiSchema.TaggedEnum({
  EditedUrl: { value: Schema.String },
  ChoseKind: { kind: MediaKind },
  AddUrl: {},
  ChoseFiles: { files: Schema.Array(Schema.instanceOf(File)) },
  ChosePlaylist: { file: Schema.instanceOf(File) },
  AddedItems: { items: Schema.Array(QueueItemSchema), notice: Schema.String },
  ImportedPlaylist: { text: Schema.String },
  Play: { id: Schema.String },
  Remove: { id: Schema.String },
  Stop: {},
  PlaybackError: { message: Schema.String }
})

const idOf = () => "web-" + Date.now().toString(36) + "-" + Math.random().toString(36).slice(2, 8)

const titleFromUrl = (source: string) => {
  try {
    const url = new URL(source)
    const last = url.pathname.split("/").filter(Boolean).at(-1)
    return decodeURIComponent(last || url.hostname)
  } catch {
    return source
  }
}

const kindFromName = (name: string, fallback: "video" | "audio"): "video" | "audio" => {
  const clean = name.toLowerCase().split(/[?#]/)[0] || ""
  if (/\.(mp3|m4a|aac|flac|wav|ogg|opus|mpga)$/.test(clean)) return "audio"
  if (/\.(mp4|m4v|mkv|webm|mov|avi|ts|m3u8)$/.test(clean)) return "video"
  return fallback
}

const isBrowserUrl = (value: string) => {
  try {
    const url = new URL(value)
    return url.protocol === "http:" || url.protocol === "https:"
  } catch {
    return false
  }
}

const parseM3u = (text: string): { items: ReadonlyArray<QueueItem>; skipped: number } => {
  const items: QueueItem[] = []
  let pendingTitle: string | undefined
  let skipped = 0

  for (const raw of text.replace(/^\uFEFF/, "").split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) continue
    if (line.startsWith("#EXTINF:")) {
      pendingTitle = line.split(",").slice(1).join(",").trim() || undefined
      continue
    }
    if (line.startsWith("#")) continue
    if (!isBrowserUrl(line)) {
      skipped += 1
      pendingTitle = undefined
      continue
    }
    items.push({
      id: idOf(),
      title: pendingTitle || titleFromUrl(line),
      source: line,
      kind: kindFromName(line, "video")
    })
    pendingTitle = undefined
  }

  return { items, skipped }
}

const AddSelectedFiles = Command.make(
  "med34/web/AddSelectedFiles",
  { args: { files: Schema.Array(Schema.instanceOf(File)) } },
  ({ files }) =>
    Effect.sync(() => Message.AddedItems({
      items: files.map((file) => ({
        id: idOf(),
        title: file.name,
        source: URL.createObjectURL(file),
        kind: kindFromName(file.name, "video")
      })),
      notice: "Added " + files.length + " local file(s). They stay in this browser session."
    }))
)

const ReadPlaylist = Command.make(
  "med34/web/ReadPlaylist",
  { args: { file: Schema.instanceOf(File) } },
  ({ file }) =>
    HtmlFiles.readAsText(file).pipe(
      Effect.map((text) => Message.ImportedPlaylist({ text }))
    )
)

export const PlayerPage = Html.component({
  name: "PlayerPage",
  model: ModelSchema,
  message: Message
}).make({
  init: () => ({
    urlInput: "",
    kind: "video" as const,
    items: [],
    activeId: null,
    notice: "Add a stream URL, choose local media, or import an M3U playlist."
  }),
  update: {
    EditedUrl: ($, { value }) => $.evolve({ urlInput: value }),
    ChoseKind: ($, { kind }) => $.evolve({ kind }),
    AddUrl: ($) => {
      const source = $.model.urlInput.trim()
      if (!isBrowserUrl(source)) {
        return $.evolve({ notice: "Enter a valid http:// or https:// media URL. RTSP and RTMP links need the Windows desktop player." })
      }
      const item: QueueItem = {
        id: idOf(),
        title: titleFromUrl(source),
        source,
        kind: kindFromName(source, $.model.kind)
      }
      return $.evolve({
        urlInput: "",
        items: [...$.model.items, item],
        activeId: item.id,
        notice: "Added " + item.title + ". Press Play in the media controls to start."
      })
    },
    ChoseFiles: ($, { files }) => $.run(AddSelectedFiles.make({ files })),
    ChosePlaylist: ($, { file }) => $.run(ReadPlaylist.make({ file })),
    AddedItems: ($, { items, notice }) => $.evolve({
      items: [...$.model.items, ...items],
      activeId: $.model.activeId ?? items[0]?.id ?? null,
      notice
    }),
    ImportedPlaylist: ($, { text }) => {
      const parsed = parseM3u(text)
      const notice = parsed.items.length === 0
        ? "No browser-playable HTTP(S) entries were found. Relative local paths are not accessible to a web page."
        : "Imported " + parsed.items.length + " stream(s)." +
          (parsed.skipped ? " Skipped " + parsed.skipped + " relative or unsupported entries." : "")
      return $.evolve({
        items: [...$.model.items, ...parsed.items],
        activeId: $.model.activeId ?? parsed.items[0]?.id ?? null,
        notice
      })
    },
    Play: ($, { id }) => $.evolve({ activeId: id, notice: "Selected media. Use the player controls to start playback." }),
    Remove: ($, { id }) => $.evolve({
      items: $.model.items.filter((item) => item.id !== id),
      activeId: $.model.activeId === id ? null : $.model.activeId,
      notice: "Removed item from the queue."
    }),
    Stop: ($) => $.evolve({ activeId: null, notice: "Playback cleared." }),
    PlaybackError: ($, { message }) => $.evolve({ notice: message })
  },
  subscriptions: () => [
    HtmlSubscription.onCustomEvent("med34:import-playlist", ({ detail }) =>
      typeof detail === "string" ? Message.ImportedPlaylist({ text: detail }) : undefined
    ),
    HtmlSubscription.onCustomEvent("med34:playback-error", ({ detail }) =>
      typeof detail === "string" ? Message.PlaybackError({ message: detail }) : undefined
    )
  ],
  head: () => [
    Head.title("Web Media Player — med34"),
    HtmlHead.lang("en"),
    HtmlHead.meta({
      name: "description",
      content: "Play browser-compatible HLS streams, internet radio and local audio or video. Import M3U playlists in the free med34 web media player."
    }),
    HtmlHead.link({ rel: "canonical", href: SiteUrl + "/app" }),
    HtmlHead.jsonLd({
      "@context": "https://schema.org",
      "@type": "WebApplication",
      "name": "med34 Web Media Player",
      "applicationCategory": "MultimediaApplication",
      "operatingSystem": "Web browser",
      "offers": { "@type": "Offer", "price": "0", "priceCurrency": "USD" },
      "description": "A browser media player for HLS streams, radio, M3U playlists and local media."
    })
  ],
  view: (h, model) => {
    const current = model.items.find((item) => item.id === model.activeId)
    return h.div.class("site-shell player-shell").children(
      h.header.class("topbar").children(
        h.a.attrs({ href: "/" }).class("brand").children(
          h.span.class("brand-mark").children("▶"),
          h.span("med34")
        ),
        h.nav.attrs({ "aria-label": "Main navigation" }).class("nav-links").children(
          h.a.attrs({ href: "/" }).children("Home"),
          h.a.attrs({ href: "/extension" }).children("Chrome extension"),
          h.a.attrs({ href: "/privacy" }).children("Privacy")
        )
      ),
      h.main.class("player-main").children(
        h.div.class("player-heading").children(
          h.div.children(
            h.p.class("eyebrow").children("MED34 WEB PLAYER"),
            h.h1("Your streams, in one queue."),
            h.p.class("muted").children("Browser playback for HTTP(S) media and HLS. Streams must permit cross-origin playback.")
          ),
          h.span.class("version-pill").children("FREE · NO ACCOUNT")
        ),
        h.section.class("add-panel").children(
          h.form.class("url-form").on("submit", Message.AddUrl()).children(
            h.label.attrs({ for: "stream-url" }).children("Stream URL"),
            h.div.class("url-row").children(
              h.input.attrs({
                id: "stream-url",
                type: "url",
                placeholder: "https://example.com/live.m3u8",
                autocomplete: "url",
                "aria-label": "Media stream URL"
              }).value(model.urlInput).on("input", ({ value }) => Message.EditedUrl({ value })),
              h.button.attrs({ type: "submit" }).class("button button-primary").children("Add stream")
            )
          ),
          h.div.class("import-row").children(
            h.label.class("button button-secondary file-button").children(
              "＋ Add local files",
              h.input.attrs({ type: "file", accept: "audio/*,video/*", multiple: true }).class("visually-hidden").on("change", ({ files }) =>
                files.length > 0 ? Message.ChoseFiles({ files }) : undefined
              )
            ),
            h.label.class("button button-secondary file-button").children(
              "Import M3U / M3U8",
              h.input.attrs({ type: "file", accept: ".m3u,.m3u8,audio/x-mpegurl,application/vnd.apple.mpegurl" }).class("visually-hidden").on("change", ({ files }) =>
                files[0] ? Message.ChosePlaylist({ file: files[0] }) : undefined
              )
            ),
            h.div.class("kind-toggle").children(
              h.span("Default kind"),
              h.button.attrs({ type: "button", "aria-label": "Toggle media kind" }).on("click", Message.ChoseKind({ kind: model.kind === "video" ? "audio" : "video" })).children(model.kind === "video" ? "Video" : "Audio")
            )
          )
        ),
        h.section.class("media-layout").children(
          h.div.class("media-panel").children(
            h.div.class("media-panel-heading").children(
              h.h2("Now playing"),
              current ? h.span.class("live-indicator").children("READY") : h.span.class("muted").children("IDLE")
            ),
            current
              ? current.kind === "audio"
                ? h.audio.attrs({
                    "data-med34-player": "true",
                    "data-med34-source": current.source,
                    controls: true,
                    preload: "metadata"
                  }).class("media-audio")
                : h.video.attrs({
                    "data-med34-player": "true",
                    "data-med34-source": current.source,
                    controls: true,
                    playsinline: true,
                    preload: "metadata"
                  }).class("media-video")
              : h.div.class("media-empty").children(
                  h.div.class("media-empty-mark").children("▶"),
                  h.p("Choose something to play"),
                  h.span("Your selected media appears here.")
                ),
            current && h.p.class("current-title").children(current.title),
            h.p.attrs({ role: "status", "aria-live": "polite" }).class("notice").children(model.notice)
          ),
          h.aside.class("queue-panel").children(
            h.div.class("queue-heading").children(
              h.h2("Queue"),
              h.span.class("queue-count").children(String(model.items.length))
            ),
            model.items.length === 0
              ? h.div.class("queue-empty").children(
                  h.p("Your queue is empty."),
                  h.span("Paste a stream URL or import a playlist to get started.")
                )
              : h.ol.class("queue-list").children(
                  model.items.map((item, index) =>
                    h.li.key(item.id).class("queue-item", item.id === model.activeId && "is-active").children(
                      h.button.attrs({ type: "button", "aria-label": "Play " + item.title }).class("queue-play").on("click", Message.Play({ id: item.id })).children(item.id === model.activeId ? "●" : String(index + 1)),
                      h.div.class("queue-item-copy").children(
                        h.strong(item.title),
                        h.span(item.kind === "audio" ? "AUDIO" : "VIDEO / STREAM")
                      ),
                      h.button.attrs({ type: "button", "aria-label": "Remove " + item.title }).class("queue-remove").on("click", Message.Remove({ id: item.id })).children("×")
                    )
                  )
                ),
            model.items.length > 0 && h.button.attrs({ type: "button" }).class("queue-clear").on("click", Message.Stop()).children("Clear active player")
          )
        ),
        h.p.class("player-footnote").children("Browser support varies by codec and stream server. HLS playback uses hls.js where MediaSource is available. Local files are accessed only after you choose them and are not uploaded.")
      ),
      h.footer.class("footer").children(
        h.span("med34 Web · Open media, your way"),
        h.div.children(
          h.a.attrs({ href: "/privacy" }).children("Privacy"),
          h.a.attrs({ href: "/faq" }).children("Help"),
          h.a.attrs({ href: "https://github.com/imanbarati/satisfactionhd", target: "_blank", rel: "noopener noreferrer" }).children("Source")
        )
      )
    )
  }
})
