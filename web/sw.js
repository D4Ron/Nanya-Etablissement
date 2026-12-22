/*
 * Makes Nanya Établissement installable and lets it open without a connection.
 * On installation every file of the application is saved: page, styles, scripts, images and fonts, so
 * it opens offline from the first visit. Afterwards: versioned files (?v=) come from the saved copy,
 * the rest from the network, or from the saved copy when the network is down or slower than 4 seconds.
 * The API is never cached here: js/offline.js keeps the data.
 * Change CACHE with every release: that is what makes installed applications update.
 */
'use strict';

const CACHE = 'nanya-shell-v6';
const FONTS = 'nanya-fonts-1';
const WAIT = 4000;
const EXTRA = ['/manifest.json', '/favicon.png', '/img/app/icon-192.png', '/img/brand/nece-on-light.png',
  ...['hero', 'prescolaire', 'salle', 'campus', 'universite',
      'enseignant', 'lecture', 'bureau', 'parent', 'lyceens', 'classe', 'diplomes'].map(p => `/img/${p}.jpg`)];
const LOCAL = self.location.hostname === 'localhost';   // development: files change without a new ?v=

const fresh = url => fetch(new Request(url, {cache: 'reload'}));

async function saveApplication(){
  const cache = await caches.open(CACHE);
  const page = await fresh('/');
  if (!page.ok) throw new Error('page ' + page.status);
  const html = await page.clone().text();
  await cache.put('/index.html', page);
  const files = new Set(EXTRA);
  for (const m of html.matchAll(/(?:href|src)="([^"#:]+\.(?:css|js|json|png|jpe?g|svg|webp)(?:\?[^"]*)?)"/g)) files.add(new URL(m[1], self.location.origin).pathname + new URL(m[1], self.location.origin).search);
  for (const css of [...files].filter(f => /\.css(\?|$)/.test(f))) {
    const text = await (await fresh(css)).text();
    for (const m of text.matchAll(/url\(["']?([^"')]+)["']?\)/g)) if (!/^(data:|https?:|#)/.test(m[1])) files.add(new URL(m[1], new URL(css, self.location.origin)).pathname);
  }
  await Promise.all([...files].map(async f => {
    const res = await fresh(f);
    if (res.ok) await cache.put(f, res);
    else if (/\.(css|js)(\?|$)/.test(f)) throw new Error(f + ' ' + res.status);
  }));
  await saveFonts(html).catch(() => {});               // without them the system fonts are used
}

async function saveFonts(html){
  const link = html.match(/href="(https:\/\/fonts\.googleapis\.com\/css2[^"]+)"/);
  if (!link) return;
  const url = link[1].replace(/&amp;/g, '&'), cache = await caches.open(FONTS);
  if (await cache.match(url)) return;
  const css = await fetch(url), text = await css.clone().text();
  await Promise.all([...text.matchAll(/\/\* latin \*\/[^}]*url\((https:[^)]+)\)/g)].map(async m => { const f = await fetch(m[1]); if (f.ok) await cache.put(m[1], f); }));
  await cache.put(url, css);
}

self.addEventListener('install', event => event.waitUntil(saveApplication().then(() => self.skipWaiting())));

self.addEventListener('activate', event => {
  event.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k.startsWith('nanya-') && k !== CACHE && k !== FONTS).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});

/** The network, or the saved copy when there is no answer in time. */
async function networkFirst(req, key, keep){
  const online = fetch(req).then(res => {
    if (keep && res.ok && res.type === 'basic') { const copy = res.clone(); caches.open(CACHE).then(c => c.put(key, copy)); }
    return res;
  });
  online.catch(() => {});
  const saved = await caches.match(key);
  if (!saved) return online;
  const late = new Promise(ok => setTimeout(() => ok(saved), WAIT));
  return Promise.race([online.then(res => res.status >= 500 ? saved : res, () => saved), late]);
}
async function savedFirst(req, name){
  const hit = await caches.match(req);
  if (hit) return hit;
  const res = await fetch(req);
  if (res.ok || res.type === 'opaque') { const copy = res.clone(); caches.open(name).then(c => c.put(req, copy)); }
  return res;
}

self.addEventListener('fetch', event => {
  const req = event.request, url = new URL(req.url);
  if (req.method !== 'GET') return;
  if (/^fonts\.(googleapis|gstatic)\.com$/.test(url.hostname)) { event.respondWith(savedFirst(req, FONTS)); return; }
  if (url.origin !== self.location.origin || /^\/(api|actuator|swagger|v3)(\/|-|$)/.test(url.pathname) || url.pathname === '/sw.js') return;
  // The saved page is only replaced with its files, at installation: it never points to a missing script.
  if (req.mode === 'navigate') event.respondWith(networkFirst(req, '/index.html', false));
  else if (url.search.startsWith('?v=') && !LOCAL) event.respondWith(savedFirst(req, CACHE));
  else event.respondWith(networkFirst(req, req, true));
});
