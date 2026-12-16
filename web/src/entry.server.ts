/// <reference types="effect/ui/html/HtmlServerViteDocument" />
import { Effect, Layer } from "effect"
import { HttpRouter, HttpServerResponse } from "effect/http"
import { HtmlServer } from "effect/ui/html"
import { document } from "virtual:effect/ui/document"
import { HomePage } from "./pages/HomePage.ts"
import { PlayerPage } from "./pages/PlayerPage.ts"
import { ExtensionPage, FaqPage, PrivacyPage } from "./pages/StaticPages.ts"

const render = (page: any) => HtmlServer.renderToHtml(page, {}).pipe(
  Effect.map((rendered) => HttpServerResponse.html(document(rendered)))
)

export default Layer.mergeAll(
  HttpRouter.add("GET", "/", render(HomePage)),
  HttpRouter.add("GET", "/app", render(PlayerPage)),
  HttpRouter.add("GET", "/extension", render(ExtensionPage)),
  HttpRouter.add("GET", "/privacy", render(PrivacyPage)),
  HttpRouter.add("GET", "/faq", render(FaqPage)),
  HttpRouter.add("GET", "/api/health", HttpServerResponse.jsonUnsafe({ ok: true, service: "med34-web" }))
)

export const prerender = ["/", "/app", "/extension", "/privacy", "/faq"]
