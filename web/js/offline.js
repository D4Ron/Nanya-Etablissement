/*
 * Works without a connection.
 * - Every screen's data is kept on this device (IndexedDB) for the signed-in account. Offline, or
 *   while the server answers 502/503/504 (main database down, standby only reads), the last copy
 *   is shown with a banner saying when it dates from.
 * - Classroom entries (roll call, marks, lesson log, notifications read) made offline wait here and
 *   are sent when the connection returns, each with an Idempotency-Key so the server applies it once.
 *   Payments, admissions and accounts are never queued: they need the server's answer at once.
 * - Signing out removes the kept data; entries still waiting are kept for the same account.
 */
'use strict';
const Offline = {
  QUEUE: [
    ['POST', /^\/api\/academics\/attendance$/, 'Appel'],
    ['PUT', /^\/api\/academics\/assessments\/[^/]+\/grades$/, 'Notes'],
    ['POST', /^\/api\/academics\/lessons$/, 'Cahier de texte'],
    ['POST', /^\/api\/notifications\/(read-all|[^/]+\/read)$/, 'Notifications lues'],
  ],
  staleAt: null,
  syncing: false,
  _db: null,

  open(){ return this._db ??= new Promise((ok, ko) => {
    const r = indexedDB.open('nanya-offline', 1);
    r.onupgradeneeded = () => { r.result.createObjectStore('reads'); r.result.createObjectStore('queue', {keyPath: 'id'}); };
    r.onsuccess = () => ok(r.result); r.onerror = () => ko(r.error); }); },
  async tx(store, mode, fn){ const d = await this.open(); return new Promise((ok, ko) => {
    const t = d.transaction(store, mode), req = fn(t.objectStore(store));
    t.oncomplete = () => ok(req?.result); t.onerror = () => ko(t.error); t.onabort = () => ko(t.error); }); },

  get user(){ return localStorage.getItem('nanya.uid') || ''; },
  key(path, est){ return `${this.user}|${est || ''}|${path}`; },
  queueable(method, path){ return this.QUEUE.find(([m, re]) => m === method && re.test(path))?.[2] || null; },
  newKey(){ return crypto.randomUUID ? crypto.randomUUID() : Date.now().toString(36) + Math.random().toString(36).slice(2); },

  /* Reads */
  async keep(path, est, data){ if(!this.user) return; try{ await this.tx('reads', 'readwrite', s => s.put({at: Date.now(), data}, this.key(path, est))); }catch{} },
  async recall(path, est){ if(!this.user) return null; try{ return await this.tx('reads', 'readonly', s => s.get(this.key(path, est))); }catch{ return null; } },
  stale(at){ this.staleAt = Math.min(this.staleAt || at, at); this.paint(); },
  fresh(){ if(this.staleAt){ this.staleAt = null; this.paint(); } },
  async forget(){ this.staleAt = null; try{ await this.tx('reads', 'readwrite', s => s.clear()); }catch{} this.paint(); },

  /* Writes waiting for the connection */
  async enqueue(method, path, body, est, id, label){
    const day = new Date().toISOString().slice(0, 10);
    if(body && 'date' in body && !body.date) body.date = day;           // the day it happened, not the day it is sent
    if(body && 'taughtOn' in body && !body.taughtOn) body.taughtOn = day;
    await this.tx('queue', 'readwrite', s => s.put({id, user: this.user, method, path, body, est, label, at: Date.now(), error: null}));
    setTimeout(() => toast(`Pas de connexion : ${label.toLowerCase()} gardé sur cet appareil, envoyé dès le retour du réseau`), 60);
    this.paint();
  },
  async pending(){ if(!this.user) return []; try{ return (await this.tx('queue', 'readonly', s => s.getAll())).filter(x => x.user === this.user); }catch{ return []; } },
  async drop(id){ try{ await this.tx('queue', 'readwrite', s => s.delete(id)); }catch{} this.paint(); },

  async sync(){
    if(this.syncing || !API.token || !navigator.onLine) return;
    const list = (await this.pending()).filter(x => !x.error).sort((a, b) => a.at - b.at);
    if(!list.length) return;
    this.syncing = true; let sent = 0, refused = 0;
    try{
      for(const x of list){
        const h = {'Content-Type': 'application/json', Authorization: 'Bearer ' + API.token, 'Idempotency-Key': x.id};
        if(x.est) h['X-Establishment'] = x.est;
        let res;
        try{ res = await fetch(x.path, {method: x.method, headers: h, body: x.body === undefined ? undefined : JSON.stringify(x.body)}); }
        catch{ break; }                                     // still offline
        if(res.status === 401 || res.status >= 500) break;  // session to renew, or the main database still down
        if(res.ok){ await this.tx('queue', 'readwrite', s => s.delete(x.id)); sent++; }
        else { let m = 'Erreur ' + res.status; try{ m = (await res.json()).message || m; }catch{}
          x.error = m; await this.tx('queue', 'readwrite', s => s.put(x)); refused++; }
      }
    } finally { this.syncing = false; }
    if(sent){ toast(`Connexion rétablie : ${sent} enregistrement(s) fait(s) hors connexion envoyé(s)`); if(App.me) App.reload(); }
    if(refused) setTimeout(() => toast(`${refused} enregistrement(s) refusé(s) par le serveur : voir le bandeau`), sent ? 2900 : 0);
    this.paint();
  },

  /* Banner */
  async paint(){
    const q = await this.pending(), wait = q.filter(x => !x.error), bad = q.filter(x => x.error);
    const off = !navigator.onLine || this.staleAt;
    let el = document.getElementById('offbar');
    if(!off && !q.length){ if(el) el.hidden = true; document.body.classList.remove('has-offbar'); return; }
    if(!el){ el = document.createElement('div'); el.id = 'offbar'; el.setAttribute('role', 'status'); document.body.prepend(el); }
    const at = t => new Date(t).toLocaleString('fr-FR', {day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit'});
    el.className = off ? 'is-off' : 'is-on';
    el.innerHTML = `<span>${off ? `<b>Hors connexion</b>${this.staleAt ? ` · données du ${at(this.staleAt)}` : ''}` : '<b>Connexion rétablie</b>'}`
      + `${wait.length ? ` · ${wait.length} enregistrement(s) en attente d’envoi` : ''}${bad.length ? ` · ${bad.length} refusé(s)` : ''}</span>`
      + `${!off && wait.length ? '<button data-act="offSync">Envoyer maintenant</button>' : ''}${bad.length ? '<button data-act="offErrors">Voir</button>' : ''}`;
    el.hidden = false; document.body.classList.add('has-offbar');
  },
};

ACT.offSync = () => Offline.sync();
ACT.offErrors = async () => { const bad = (await Offline.pending()).filter(x => x.error);
  sheet(`<div class="paysheet"><div style="display:flex;justify-content:space-between"><h3>Enregistrements refusés</h3><button class="ibtn" data-close>${ic('x')}</button></div>
    <p>Faits hors connexion, ils ont été refusés au retour du réseau. Refaites-les si besoin, puis retirez-les de la liste.</p>
    <div class="big-rows">${bad.map(x => `<div><span><b>${esc(x.label)}</b><small>${new Date(x.at).toLocaleString('fr-FR')} · ${esc(x.error)}</small></span><button class="btn-text" data-act="offDrop" data-id="${esc(x.id)}">Retirer</button></div>`).join('')}</div></div>`); };
ACT.offDrop = async d => { await Offline.drop(d.id); const left = (await Offline.pending()).some(x => x.error); if(left) ACT.offErrors(); else closeAll(); };

window.addEventListener('online', () => { Offline.paint(); Offline.sync().then(() => { if(App.me) App.reload(); }); });
window.addEventListener('offline', () => Offline.paint());
setInterval(() => Offline.sync(), 60000);
