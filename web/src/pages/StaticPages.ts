import { Schema } from "effect"
import { Head, UiSchema } from "effect/ui"
import { Html, HtmlHead } from "effect/ui/html"

const SiteUrl = (import.meta.env.VITE_SITE_URL || "https://med34-web.workers.dev").replace(/\/$/, "")
const StaticMessage = UiSchema.TaggedEnum({})

const StaticPage = (name: string, title: string, description: string, path: string, body: (h: any) => any) =>
  Html.component({
    name,
    model: Schema.Struct({}),
    message: StaticMessage
  }).make({
    init: () => ({}),
    update: {},
    head: () => [
      Head.title(title),
      HtmlHead.lang("en"),
      HtmlHead.meta({ name: "description", content: description }),
      HtmlHead.link({ rel: "canonical", href: SiteUrl + path })
    ],
    view: (h: any) =>
      h.div.class("site-shell").children(
        h.header.class("topbar").children(
          h.a.attrs({ href: "/" }).class("brand").children(h.span.class("brand-mark").children("▶"), h.span("med34")),
          h.nav.attrs({ "aria-label": "Main navigation" }).class("nav-links").children(
            h.a.attrs({ href: "/" }).children("Home"),
            h.a.attrs({ href: "/app" }).children("Web player"),
            h.a.attrs({ href: "/extension" }).children("Chrome extension")
          )
        ),
        h.main.class("text-page").children(body(h)),
        h.footer.class("footer").children(
          h.span("med34 · Open media, your way"),
          h.div.children(h.a.attrs({ href: "/privacy" }).children("Privacy"), h.a.attrs({ href: "/faq" }).children("Help"))
        )
      )
  })

export const PrivacyPage = StaticPage(
  "PrivacyPage",
  "Privacy Policy — med34",
  "Read how med34 web and the Stream Saver Chrome extension handle your data. Media URLs and playlists remain on your device.",
  "/privacy",
  (h: any) => h.div.class("prose").children(
    h.p.class("eyebrow").children("PRIVACY"),
    h.h1("Your links stay yours."),
    h.p("med34 is designed to work without an account, advertising profile, or analytics tracker."),
    h.h2("Web player"),
    h.p("The web player runs in your browser. Local files are opened only after you choose them. The initial web edition does not upload those files, send your playlists to a med34 server, or create an account."),
    h.p("A stream URL is requested by your browser from the host you selected. The stream provider may receive your IP address and normal HTTP request metadata, just as when you open that URL directly. Whether playback works depends on browser codec support and the provider's CORS settings."),
    h.h2("Chrome extension"),
    h.p("med34 Stream Saver uses the Chrome contextMenus permission so you can explicitly save a link from its right-click menu, and the storage permission to keep saved links in chrome.storage.local on your browser profile."),
    h.p("The extension does not read your browsing history, inject scripts into pages, collect page contents, or send saved links to med34 or another server. It has no analytics or advertising SDK."),
    h.h2("Deleting your data"),
    h.p("Remove individual links or clear the extension's saved list in its popup. You can also remove the extension in Chrome to delete its extension storage. The web player's local files are not retained after the browser session ends."),
    h.h2("Contact and changes"),
    h.p("For questions about this policy, use the project's public GitHub repository. This policy will be updated if a future version adds an account, sync, analytics, or server-side playlist feature.")
  )
)

export const ExtensionPage = StaticPage(
  "ExtensionPage",
  "med34 Stream Saver — Chrome Extension",
  "Save stream links from web pages to a private playlist and export M3U files with the med34 Stream Saver Chrome extension.",
  "/extension",
  (h: any) => h.div.class("prose").children(
    h.p.class("eyebrow").children("CHROME EXTENSION"),
    h.h1("Keep useful streams close."),
    h.p("med34 Stream Saver adds one explicit action to Chrome's link context menu: save a stream URL to your private playlist."),
    h.div.class("store-feature-grid").children(
      h.article.class("feature-card").children(h.h3("One-click saving"), h.p("Right-click a link and choose Save stream link to med34. The extension saves only the link you selected.")),
      h.article.class("feature-card").children(h.h3("Private by design"), h.p("Saved links stay in Chrome's local extension storage. No page-reading content script, account, analytics, or remote sync.")),
      h.article.class("feature-card").children(h.h3("Portable playlists"), h.p("Export saved links as an M3U playlist or open them in the med34 web player."))
    ),
    h.h2("Install from source"),
    h.p("The extension package is being prepared for Chrome Web Store review. Until it is listed, use the repository's extension folder in Chrome's developer mode only for testing."),
    h.a.attrs({ href: "https://github.com/imanbarati/satisfactionhd/tree/main/extension", target: "_blank", rel: "noopener noreferrer" }).class("button button-secondary").children("View extension source →"),
    h.p("The store listing and privacy policy are published separately from the extension code. Availability in the Chrome Web Store is not claimed until Google approves the submission.")
  )
)

export const FaqPage = StaticPage(
  "FaqPage",
  "FAQ — med34 Web Player",
  "Frequently asked questions about med34 web playback, HLS, M3U playlists, local files, and the Chrome link saver.",
  "/faq",
  (h: any) => h.div.class("prose").children(
    h.p.class("eyebrow").children("HELP"),
    h.h1("Frequently asked questions"),
    h.h2("Does every IPTV or radio URL play in a browser?"),
    h.p("No. Browser support depends on codecs, protocols, encryption, and CORS headers set by the stream provider. HLS is handled through hls.js in supported browsers. RTSP and RTMP are not browser-native; use the Windows desktop player for broader protocol support."),
    h.h2("Can I import an M3U playlist?"),
    h.p("Yes. The web player accepts M3U and M3U8 files. HTTP(S) stream entries are added to the queue. Relative local paths cannot be read by a browser page; use the desktop edition for local playlist paths."),
    h.h2("Are my local files uploaded?"),
    h.p("No. The web app creates local browser object URLs for files you choose. It does not upload them to med34 servers."),
    h.h2("Can I save a stream link from Chrome?"),
    h.p("Yes. Install med34 Stream Saver, right-click a link and select Save stream link to med34. Export your saved list as M3U when you are ready."),
    h.h2("Is the service free?"),
    h.p("The web player and extension are designed as free, open-source tools. Your stream provider may apply its own access rules or costs.")
  )
)
