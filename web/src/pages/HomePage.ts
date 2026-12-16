import { Schema } from "effect"
import { Head, UiSchema } from "effect/ui"
import { Html, HtmlHead } from "effect/ui/html"

const SiteUrl = (import.meta.env.VITE_SITE_URL || "https://med34-web.workers.dev").replace(/\/$/, "")
const StaticMessage = UiSchema.TaggedEnum({})

export const HomePage = Html.component({
  name: "HomePage",
  model: Schema.Struct({}),
  message: StaticMessage
}).make({
  init: () => ({}),
  update: {},
  head: () => [
    Head.title("med34 — Open media, your way"),
    HtmlHead.lang("en"),
    HtmlHead.meta({
      name: "description",
      content: "Play browser-compatible audio and HLS streams, import M3U playlists, and organise radio and media links with the free med34 open media workspace."
    }),
    HtmlHead.link({ rel: "canonical", href: SiteUrl + "/" }),
    HtmlHead.meta({ property: "og:title", content: "med34 — Open media, your way" }),
    HtmlHead.meta({ property: "og:description", content: "Radio, HLS streams, M3U playlists and local media in one open workspace." }),
    HtmlHead.meta({ property: "og:type", content: "website" }),
    HtmlHead.meta({ property: "og:url", content: SiteUrl + "/" }),
    HtmlHead.jsonLd({
      "@context": "https://schema.org",
      "@type": "SoftwareApplication",
      "name": "med34",
      "applicationCategory": "MultimediaApplication",
      "operatingSystem": "Web, Android, Windows",
      "offers": { "@type": "Offer", "price": "0", "priceCurrency": "USD" },
      "description": "An open media workspace for radio, browser-compatible HLS streams, M3U playlists and local media."
    })
  ],
  view: (h) =>
    h.div.class("site-shell").children(
      h.header.class("topbar").children(
        h.a.attrs({ href: "/", "aria-label": "med34 home" }).class("brand").children(
          h.span.class("brand-mark").children("▶"),
          h.span("med34")
        ),
        h.nav.attrs({ "aria-label": "Main navigation" }).class("nav-links").children(
          h.a.attrs({ href: "/app" }).children("Web player"),
          h.a.attrs({ href: "/extension" }).children("Chrome extension"),
          h.a.attrs({ href: "/faq" }).children("FAQ"),
          h.a.attrs({ href: "https://github.com/imanbarati/satisfactionhd", rel: "noopener noreferrer", target: "_blank" }).children("Source")
        )
      ),
      h.main.class("landing").children(
        h.section.class("hero hero-grid").children(
          h.div.class("hero-copy").children(
            h.p.class("eyebrow").children("OPEN MEDIA WORKSPACE"),
            h.h1("Your media.", h.br, h.span("Your way.")),
            h.p.class("hero-lede").children(
              "One calm place for internet radio, HLS streams, M3U playlists and the audio or video files already on your device."
            ),
            h.div.class("hero-actions").children(
              h.a.attrs({ href: "/app" }).class("button button-primary").children("Open web player", h.span("→")),
              h.a.attrs({ href: "/extension" }).class("button button-secondary").children("Get Chrome extension")
            ),
            h.p.class("fine-print").children("Free to use · Open source · No account required")
          ),
          h.div.class("hero-visual").attrs({ "aria-hidden": "true" }).children(
            h.div.class("visual-orbit orbit-one"),
            h.div.class("visual-orbit orbit-two"),
            h.div.class("visual-disc").children(
              h.div.class("visual-disc-inner").children("▶")
            ),
            h.div.class("visual-caption").children(
              h.span("LIVE"),
              h.span("A clearer home for your streams")
            )
          )
        ),
        h.section.attrs({ id: "features" }).class("feature-section").children(
          h.div.class("section-heading").children(
            h.p.class("eyebrow").children("MADE FOR OPEN MEDIA"),
            h.h2("A simpler way to keep listening."),
            h.p("Bring your own sources. Keep your playlists. Choose the app that fits the moment.")
          ),
          h.div.class("feature-grid").children(
            h.article.class("feature-card").children(
              h.span.class("feature-icon").children("◉"),
              h.h3("Radio and live streams"),
              h.p("Open direct stream URLs and browser-compatible HLS. Playback support depends on your browser and the broadcaster's cross-origin settings.")
            ),
            h.article.class("feature-card").children(
              h.span.class("feature-icon").children("≋"),
              h.h3("M3U playlists"),
              h.p("Import M3U or M3U8 playlists, review their entries, and build a queue from stream links you are allowed to access.")
            ),
            h.article.class("feature-card").children(
              h.span.class("feature-icon").children("▣"),
              h.h3("Local media"),
              h.p("Choose local audio or video files from your device. Files stay in your browser session and are not uploaded to a med34 server.")
            ),
            h.article.class("feature-card").children(
              h.span.class("feature-icon").children("↗"),
              h.h3("Save links from Chrome"),
              h.p("Use the med34 Stream Saver context menu to collect stream links and export them as an M3U playlist.")
            )
          )
        ),
        h.section.class("desktop-callout").children(
          h.div.children(
            h.p.class("eyebrow").children("MORE CONTROL"),
            h.h2("Prefer a full desktop player?"),
            h.p("The native Windows edition pairs an egui interface with the mpv media engine for broader local and network media support.")
          ),
          h.a.attrs({ href: "https://github.com/imanbarati/satisfactionhd/releases?q=desktop-", target: "_blank", rel: "noopener noreferrer" }).class("button button-secondary").children("Windows downloads →")
        )
      ),
      h.footer.class("footer").children(
        h.span("med34 · Open media, your way"),
        h.div.children(
          h.a.attrs({ href: "/privacy" }).children("Privacy"),
          h.a.attrs({ href: "/faq" }).children("Help"),
          h.a.attrs({ href: "https://github.com/imanbarati/satisfactionhd", target: "_blank", rel: "noopener noreferrer" }).children("GitHub")
        )
      )
    )
})
