/* BrightNest optional advertising consent. Monetag loads only after an explicit opt-in. */
(function () {
  'use strict';
  var KEY = 'brightnest-ad-consent-v1';
  var ZONE = '322944';
  var loaded = false;
  function loadAds() {
    if (loaded) return;
    loaded = true;
    var script = document.createElement('script');
    script.src = 'https://quge5.com/88/tag.min.js';
    script.async = true;
    script.dataset.zone = ZONE;
    script.setAttribute('data-cfasync', 'false');
    script.onerror = function () { loaded = false; };
    document.head.appendChild(script);
  }
  function readChoice() {
    try {
      var saved = JSON.parse(localStorage.getItem(KEY) || 'null');
      return saved && (saved.choice === 'accepted' || saved.choice === 'rejected') ? saved.choice : null;
    } catch (_) { return null; }
  }
  function saveChoice(choice) {
    try { localStorage.setItem(KEY, JSON.stringify({ choice: choice, updatedAt: new Date().toISOString() })); } catch (_) {}
    banner.hidden = true;
    if (choice === 'accepted') loadAds();
    else if (loaded) {
      // A third-party script already executed cannot reliably be unloaded in-page.
      // Reloading prevents it from being loaded again on the next page visit.
      status.textContent = 'Optional ads are disabled for future page loads. Reload this page to apply the change fully.';
    }
  }
  var style = document.createElement('style');
  style.textContent = '.bn-consent-banner{position:fixed;z-index:99999;left:12px;right:12px;bottom:12px;max-width:560px;margin:auto;background:#fff;color:#182437;border:1px solid #dce4ed;border-radius:12px;padding:14px 16px;box-shadow:0 8px 28px #18243726;font:15px/1.5 system-ui,-apple-system,Segoe UI,sans-serif}.bn-consent-banner[hidden]{display:none}.bn-consent-banner h2{font-size:1rem;margin:0 0 4px}.bn-consent-banner p{margin:0 0 10px;color:#536277;font-size:.84rem;line-height:1.45}.bn-consent-actions{display:flex;gap:10px;flex-wrap:wrap}.bn-consent-actions button{font:inherit;cursor:pointer;border:1px solid #b8c5d6;border-radius:8px;padding:7px 13px;background:#fff;color:#182437;font-size:.88rem}.bn-consent-actions .bn-accept{background:#2563eb;border-color:#2563eb;color:#fff}.bn-cookie-settings{position:fixed;z-index:9998;right:12px;bottom:10px;background:#fff;border:1px solid #b8c5d6;border-radius:8px;padding:6px 10px;color:#174eb8;font:13px system-ui;cursor:pointer}.bn-consent-status{font:12px system-ui;color:#536277;margin:0 150px 12px 12px}@media(max-width:600px){.bn-consent-actions button{flex:1}.bn-consent-status{margin-right:12px}}';
  document.head.appendChild(style);
  var banner = document.createElement('section');
  banner.className = 'bn-consent-banner';
  banner.hidden = true;
  banner.setAttribute('role', 'dialog');
  banner.setAttribute('aria-modal', 'false');
  banner.setAttribute('aria-labelledby', 'bn-consent-title');
  banner.innerHTML = '<h2 id="bn-consent-title">Cookies & advertising</h2><p>Allow Monetag to use advertising technology and process device information to show and measure ads. You can reject optional ads and still use BrightNest. <a href="privacy.html">Privacy details</a>.</p><div class="bn-consent-actions"><button class="bn-accept" type="button">Accept</button><button class="bn-reject" type="button">Reject</button></div>';
  document.body.appendChild(banner);
  var settings = document.createElement('button');
  settings.type = 'button';
  settings.className = 'bn-cookie-settings';
  settings.textContent = 'Cookie choices';
  settings.setAttribute('aria-label', 'Change optional advertising choices');
  document.body.appendChild(settings);
  var status = document.createElement('p');
  status.className = 'bn-consent-status';
  status.setAttribute('aria-live', 'polite');
  document.body.appendChild(status);
  banner.querySelector('.bn-accept').addEventListener('click', function () { saveChoice('accepted'); });
  banner.querySelector('.bn-reject').addEventListener('click', function () { saveChoice('rejected'); });
  settings.addEventListener('click', function () { banner.hidden = false; });
  var choice = readChoice();
  if (choice === 'accepted') loadAds();
  else if (choice === null) banner.hidden = false;
})();
