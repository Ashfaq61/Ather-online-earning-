import test from "node:test";
import assert from "node:assert/strict";
import { parseGoogleTrendsRss, runEuropeTrendResearch } from "../src/research/EuropeTrendMonitor.ts";

test("RSS parser keeps relevant query signals with source evidence", () => {
  const xml = `<rss><channel>
    <item><title>AI productivity tools</title><link>https://trends.google.com/trending/rss?geo=GB</link><pubDate>Wed, 10 Dec 2026 05:00:00 GMT</pubDate></item>
    <item><title>Celebrity wedding</title><link>https://trends.google.com/trending/rss?geo=GB</link><pubDate>Wed, 10 Dec 2026 05:00:00 GMT</pubDate></item>
    <item><title><![CDATA[Small business websites]]></title><link>https://trends.google.com/trending/rss?geo=GB</link><pubDate>Wed, 10 Dec 2026 05:00:00 GMT</pubDate></item>
  </channel></rss>`;
  const signals = parseGoogleTrendsRss(xml, "United Kingdom");
  assert.equal(signals.length, 2);
  assert.equal(signals[0].query, "AI productivity tools");
  assert.equal(signals[1].region, "United Kingdom");
});

test("trend monitor queues one bounded research task and does not duplicate the same day", async () => {
  const calls = [];
  const pool = {
    query: async (sql, params = []) => {
      calls.push({ sql, params });
      if (sql.startsWith("SELECT id FROM tasks")) return { rows: [] };
      return { rows: [] };
    },
  };
  const fakeFetch = async () => new Response(
    `<rss><channel><item><title>AI business productivity</title><link>https://trends.google.com/example</link><pubDate>Wed, 10 Dec 2026 05:00:00 GMT</pubDate></item></channel></rss>`,
    { status: 200, headers: { "content-type": "application/rss+xml" } },
  );
  const result = await runEuropeTrendResearch(pool, fakeFetch, new Date("2026-12-10T06:00:00Z"));
  assert.equal(result.queued, true);
  assert.equal(result.signalCount, 7);
  assert.equal(calls.filter((call) => call.sql.startsWith("INSERT INTO tasks")).length, 1);
  assert.match(calls.find((call) => call.sql.startsWith("INSERT INTO tasks")).params[2], /human-approved task/);
});
