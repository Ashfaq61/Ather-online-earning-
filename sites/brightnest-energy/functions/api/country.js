export async function onRequest({ request }) {
  const country = request.cf?.country || "XX";
  return new Response(JSON.stringify({ country }), {
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store"
    }
  });
}
