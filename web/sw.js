/*
 * Makes Nanya Établissement installable and lets it open on a weak connection.
 * Screens (HTML, CSS, JS, images) are fetched from the network first and kept as a fallback.
 * The API is never cached: marks, payments and badges are always read live.
 */
'use strict';

const CACHE = 'nanya-shell-v2';
// Only unversioned files here; the versioned CSS and JS are cached as they are fetched.
const SHELL = ['/', '/index.html', '/manifest.json', '/favicon.png', '/img/app/icon-192.png', '/img/brand/nece-on-light.png'];

self.addEventListener('install', event => {
  event.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', event => {
  event.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', event => {
  const req = event.request;
  const url = new URL(req.url);
  if (req.method !== 'GET' || url.origin !== location.origin) return;
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/actuator/') || url.pathname.startsWith('/swagger')) return;
  event.respondWith(
    fetch(req).then(res => {
      if (res.ok && res.type === 'basic') {
        const copy = res.clone();
        caches.open(CACHE).then(c => c.put(req, copy));
      }
      return res;
    }).catch(() => caches.match(req).then(hit => hit || (req.mode === 'navigate' ? caches.match('/index.html') : Response.error())))
  );
});
