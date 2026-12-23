export async function onRequest() {
  const country = (globalThis?.__CF_WORKER_CONTEXT?.request?.cf?.country) || "XX";
  return new Response(JSON.stringify({ country }), {
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store"
    }
  });
}
