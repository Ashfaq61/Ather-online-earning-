// AETHER storefront: catalog search/filter/sort (progressive enhancement over the server-rendered cards),
// optional timestamped "trending" area, and the opt-in lead form. No third-party scripts.
(function () {
  "use strict";
  var $ = function (s, r) { return (r || document).querySelector(s); };

  /* ---- catalog ---- */
  var grid = $("#catalog"), tools = $("#catalog-tools");
  if (grid && tools) {
    var cards = Array.prototype.slice.call(grid.querySelectorAll("[data-product]"));
    var cats = Array.from(new Set(cards.map(function (c) { return c.dataset.category; }))).sort();
    tools.innerHTML =
      '<div class="toolbar"><div><label for="q">Search products</label><input id="q" type="search" placeholder="e.g. WhatsApp, invoice" autocomplete="off"></div>' +
      '<div><label for="sort">Sort by</label><select id="sort"><option value="default">Featured order</option><option value="price-asc">Price: low to high</option><option value="price-desc">Price: high to low</option><option value="name">Name A-Z</option></select></div>' +
      '<div><label for="cat">Category</label><select id="cat"><option value="">All categories</option></select></div></div>' +
      '<div class="chips" role="group" aria-label="Category navigation"></div><p class="count" role="status" aria-live="polite"></p>' +
      '<p id="none" class="lead" hidden>No products match your search. <button class="chip" type="button" id="reset">Reset filters</button></p>';
    tools.hidden = false;
    var q = $("#q"), sort = $("#sort"), cat = $("#cat"), chips = $(".chips", tools), count = $(".count", tools), none = $("#none");
    var order = cards.slice();
    ["All"].concat(cats).forEach(function (c) {
      var b = document.createElement("button"); b.type = "button"; b.className = "chip"; b.textContent = c;
      b.dataset.cat = c === "All" ? "" : c; b.setAttribute("aria-pressed", "false"); chips.appendChild(b);
      if (c !== "All") { var o = document.createElement("option"); o.value = o.textContent = c; cat.appendChild(o); }
    });
    var apply = function () {
      var term = q.value.trim().toLowerCase(), c = cat.value, shown = [];
      cards.forEach(function (card) {
        var ok = (!c || card.dataset.category === c) && (!term || card.textContent.toLowerCase().indexOf(term) !== -1);
        card.hidden = !ok; if (ok) shown.push(card);
      });
      var s = sort.value, list = order.slice();
      if (s === "price-asc") list.sort(function (a, b) { return a.dataset.price - b.dataset.price; });
      if (s === "price-desc") list.sort(function (a, b) { return b.dataset.price - a.dataset.price; });
      if (s === "name") list.sort(function (a, b) { return a.dataset.name.localeCompare(b.dataset.name); });
      list.forEach(function (card) { grid.appendChild(card); });
      chips.querySelectorAll(".chip").forEach(function (b) { b.setAttribute("aria-pressed", String(b.dataset.cat === c)); });
      count.textContent = shown.length + " of " + cards.length + " products";
      none.hidden = shown.length !== 0;
      var p = new URLSearchParams(); if (term) p.set("q", term); if (c) p.set("cat", c); if (s !== "default") p.set("sort", s);
      history.replaceState(null, "", (p.toString() ? "?" + p : location.pathname) + location.hash);
    };
    chips.addEventListener("click", function (e) { if (e.target.dataset && "cat" in e.target.dataset) { cat.value = e.target.dataset.cat; apply(); } });
    q.addEventListener("input", apply); sort.addEventListener("change", apply); cat.addEventListener("change", apply);
    $("#reset").addEventListener("click", function () { q.value = ""; cat.value = ""; sort.value = "default"; apply(); });
    var init = new URLSearchParams(location.search);
    q.value = init.get("q") || ""; if (init.get("sort")) sort.value = init.get("sort");
    if (init.get("cat") && cats.indexOf(init.get("cat")) !== -1) cat.value = init.get("cat");
    apply();

    /* Trending area: only rendered for products whose entry in products.json carries a public sourceUrl and an
       ISO capturedAt timestamp under "trending". No such entries exist today, so nothing is shown. */
    fetch("products.json").then(function (r) { return r.json(); }).then(function (d) {
      var t = (d.products || []).filter(function (p) {
        return p.trending && /^https:\/\//.test(p.trending.sourceUrl || "") && !isNaN(Date.parse(p.trending.capturedAt));
      });
      if (!t.length) return;
      var box = document.createElement("div"); box.className = "trending"; box.id = "trending";
      var h = document.createElement("h3"); h.textContent = "Trending now"; box.appendChild(h);
      t.forEach(function (p) {
        var row = document.createElement("p"), a = document.createElement("a"), s = document.createElement("small"), src = document.createElement("a");
        a.href = "products/" + p.slug + ".html"; a.textContent = p.name;
        src.href = p.trending.sourceUrl; src.textContent = "source"; src.rel = "noopener noreferrer"; src.target = "_blank";
        s.textContent = " (public signal observed " + p.trending.capturedAt.slice(0, 10) + "; not a sales figure: "; row.appendChild(a); row.appendChild(s);
        s.appendChild(src); s.appendChild(document.createTextNode(")")); box.appendChild(row);
      });
      tools.parentNode.insertBefore(box, tools);
    }).catch(function () {});
  }

  /* ---- "Request this product" links on detail pages preselect nothing server-side; they just go to the form ---- */

  /* ---- opt-in lead form ---- */
  document.querySelectorAll("[data-lead-form]").forEach(function (form) {
    var status = $("[data-lead-status]", form), btn = $("button[type=submit]", form);
    form.addEventListener("submit", function (e) {
      e.preventDefault();
      var f = new FormData(form);
      if (!form.checkValidity()) { status.textContent = "Please fill in your name, a valid email and tick the consent box."; return; }
      btn.disabled = true; status.textContent = "Sending...";
      fetch("/api/lead", {
        method: "POST", headers: { "content-type": "application/json" },
        body: JSON.stringify({ name: f.get("name"), email: f.get("email"), website: f.get("website"), consent: f.get("consent") === "on", product: form.dataset.product })
      }).then(function (r) { return r.json().catch(function () { return {}; }).then(function (b) { return { r: r, b: b }; }); })
        .then(function (x) {
          if (x.r.ok) { status.textContent = "Thank you. You will only be contacted about this product."; form.reset(); }
          else status.textContent = x.b.error || "Something went wrong. Please try WhatsApp instead.";
        }).catch(function () { status.textContent = "Network error. Please try WhatsApp instead."; })
        .then(function () { btn.disabled = false; });
    });
  });
})();
