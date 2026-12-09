// Generates store/products/<slug>.html detail pages and store/sitemap.xml from store/products.json.
// Output is committed, so Cloudflare Pages needs no build command. `--check` fails if output is stale.
import { readFileSync, writeFileSync, existsSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const root = join(dirname(fileURLToPath(import.meta.url)), "..", "store");
const catalog = JSON.parse(readFileSync(join(root, "products.json"), "utf8"));
const SITE = "https://ather-online-earning.pages.dev";
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);

export function renderProduct(p) {
  const ld = { "@context": "https://schema.org", "@type": "Product", name: p.name, description: p.description,
    offers: { "@type": "Offer", price: String(p.price), priceCurrency: catalog.currency, url: p.gumroadUrl, availability: "https://schema.org/InStock" } };
  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(p.name)} | Aether Studio</title>
<meta name="description" content="${esc(p.description)}">
<link rel="canonical" href="${SITE}/products/${p.slug}.html">
<meta name="theme-color" content="#0b1020">
<link rel="stylesheet" href="../assets/storefront.css">
<script type="application/ld+json">${JSON.stringify(ld).replace(/</g, "\\u003c")}</script>
</head><body><div class="wrap">
<header class="nav"><div class="brand">AETHER<span> / STUDIO</span></div><nav aria-label="Main navigation"><a href="../index.html#digital-products">All products</a> · <a href="../guides/">Guides</a> · <a href="../privacy.html">Privacy</a></nav></header>
<main class="detail" data-product-id="${esc(p.id)}">
<p><a href="../index.html#digital-products">&larr; Back to the shop</a></p>
<span class="tag">${esc(p.category)}</span>
<h1>${esc(p.name)}</h1>
<p class="lead">${esc(p.description)}</p>
<div class="order"><div class="price">US$${p.price} <small>/ digital pack</small></div>
<p><b>Delivery format:</b> ${esc(p.delivery)}</p>
<div class="actions"><a class="btn primary" href="${esc(p.gumroadUrl)}" target="_blank" rel="noopener noreferrer">Buy now on Gumroad</a>
<a class="btn" href="../index.html#request" data-request="${esc(p.name)}">Request this product</a></div>
<p class="lead">Checkout and file delivery are handled by Gumroad. Price shown is the published Gumroad price.</p></div>
<section class="section" id="notify"><h2>Get updates about this product</h2>
<p class="lead">Optional. Leave your email only if you want AETHER Studio to contact you about this product. Nothing is sent unless you opt in here.</p>
<form class="order lead-form" data-lead-form data-product="${esc(p.id)}" novalidate>
<label for="lf-name">Your name</label><input id="lf-name" name="name" maxlength="120" autocomplete="name" required>
<label for="lf-email">Email</label><input id="lf-email" name="email" type="email" maxlength="254" autocomplete="email" required>
<div class="hp" aria-hidden="true"><label>Leave empty<input name="website" tabindex="-1" autocomplete="off"></label></div>
<label class="check"><input type="checkbox" name="consent" required> I agree that AETHER Studio may email me about this product. I can opt out at any time. See the <a href="../privacy.html">privacy notice</a>.</label>
<button class="btn primary" type="submit">Notify me</button>
<p role="status" aria-live="polite" class="lead" data-lead-status></p></form></section>
</main>
<footer>&copy; Aether Studio. Honest services, clear scope, verified payments.</footer>
</div><script src="../assets/storefront.js" defer></script></body></html>
`;
}

export function renderSitemap() {
  const urls = ["", "about.html", "contact.html", "privacy.html", "terms.html", "guides/", "tools/business-pricing-calculator.html", ...catalog.products.map((p) => `products/${p.slug}.html`)];
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.map((u) => `<url><loc>${SITE}/${u}</loc></url>`).join("\n")}\n</urlset>\n`;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const check = process.argv.includes("--check");
  const files = [...catalog.products.map((p) => [join(root, "products", `${p.slug}.html`), renderProduct(p)]), [join(root, "sitemap.xml"), renderSitemap()]];
  let stale = 0;
  for (const [f, content] of files) {
    if (check) { if (!existsSync(f) || readFileSync(f, "utf8") !== content) { console.error(`stale: ${f}`); stale++; } }
    else writeFileSync(f, content);
  }
  if (check && stale) process.exit(1);
  console.log(check ? `check ok (${files.length} files)` : `built ${files.length} files`);
}
