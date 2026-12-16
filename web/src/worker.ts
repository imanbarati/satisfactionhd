interface Env {
  ASSETS: Fetcher
}

const jsonHeaders = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "x-content-type-options": "nosniff"
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url)

    if (url.pathname === "/api/health" && request.method === "GET") {
      return new Response(
        JSON.stringify({
          ok: true,
          service: "med34-web",
          mode: "static-first"
        }),
        { headers: jsonHeaders }
      )
    }

    return new Response("Not found", {
      status: 404,
      headers: { "content-type": "text/plain; charset=utf-8" }
    })
  }
} satisfies ExportedHandler<Env>
