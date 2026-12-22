/*
 * Works without a connection.
 * - The data of every screen the person may open is downloaded to this device (IndexedDB) at sign-in,
 *   then again every 15 minutes while the application is open and online (heavier parts once a day).
 *   Offline, on a very slow connection, or while the server answers 502/503/504 (main database down,
 *   standby only reads), that copy is shown with a banner saying when it dates from.
 * - Entries that need no answer from the server (QUEUE below) made offline wait here, show at once on
 *   the screens, and are sent when the connection returns, each with an Idempotency-Key so the server
 *   applies it once. Payments, enrolments, accounts and the gate are never queued.
 * - Only devices where the person chose to stay signed in download everything; a shared computer keeps
 *   just the screens it opened.
 * - Signing out removes the kept data; entries still waiting are kept for the same account.
 */
'use strict';
const Offline = {
  QUEUE: [
    ['POST', /^\/api\/academics\/attendance$/, 'Appel'],
    ['PUT', /^\/api\/academics\/assessments\/[^/]+\/grades$/, 'Notes'],
    ['POST', /^\/api\/academics\/lessons$/, 'Cahier de texte'],
    ['POST', /^\/api\/academics\/skills$/, 'Livret de compétences'],
    ['POST', /^\/api\/academics\/lecture-checks$/, 'Présence d’enseignant'],
    ['POST', /^\/api\/school\/admissions$/, 'Candidature'],
    ['POST', /^\/api\/notifications\/(read-all|[^/]+\/read)$/, 'Notifications lues'],
  ],
  staleAt: null,
  syncing: false,
  EVERY: 15 * 60000,
  DEEP: 24 * 3600000,
  refreshing: false,
  slowUntil: 0,
  get isSlow(){ return Date.now() < this.slowUntil; },
  slow(){ this.slowUntil = Date.now() + 60000; },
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
  async forget(){ this.staleAt = null; localStorage.removeItem('nanya.sync'); try{ await this.tx('reads', 'readwrite', s => s.clear()); }catch{} this.paint(); },

  /* Writes waiting for the connection */
  async enqueue(method, path, body, est, id, label){
    const day = new Date().toISOString().slice(0, 10);
    if(body && 'date' in body && !body.date) body.date = day;           // the day it happened, not the day it is sent
    if(body && 'taughtOn' in body && !body.taughtOn) body.taughtOn = day;
    await this.tx('queue', 'readwrite', s => s.put({id, user: this.user, method, path, body, est, label, at: Date.now(), error: null}));
    await this.echo(method, path, body, est).catch(() => {});
    setTimeout(() => toast(`Pas de connexion : ${label.toLowerCase()} gardé sur cet appareil, envoyé dès le retour du réseau`), 60);
    this.paint();
  },
  async pending(){ if(!this.user) return []; try{ return (await this.tx('queue', 'readonly', s => s.getAll())).filter(x => x.user === this.user); }catch{ return []; } },
  /** Puts a waiting entry into the kept data, so the screens show it before it is sent. */
  async echo(method, path, body, est){
    const patch = async (p, fn) => { const c = await this.recall(p, est); const data = fn(c?.data || []); if(this.user) await this.tx('reads', 'readwrite', s => s.put({at: c?.at || Date.now(), data}, this.key(p, est))); };
    let m;
    if(path === '/api/academics/attendance') await patch(`/api/academics/classes/${body.classId}/attendance` + q({date: body.date}), rows => {
      const by = new Map(rows.map(r => [r.studentId, r])); body.marks.forEach(x => by.set(x.studentId, {justified: false, ...by.get(x.studentId), ...x, date: body.date})); return [...by.values()]; });
    else if(m = path.match(/^\/api\/academics\/assessments\/[^/]+\/grades$/)) await patch(path, rows => {
      const by = new Map(rows.map(r => [r.studentId, r])); body.forEach(x => by.set(x.studentId, {...by.get(x.studentId), ...x})); return [...by.values()]; });
    else if(path === '/api/academics/lessons') await patch(`/api/academics/assignments/${body.assignmentId}/lessons`, rows => [{...body, id: null}, ...rows]);
    else if(path === '/api/academics/skills') await patch(`/api/academics/students/${body.studentId}/skills` + q({periodId: body.periodId}), rows => [...rows.filter(r => r.skill !== body.skill), {...body, id: null}]);
    else if(path === '/api/school/admissions'){ const lv = (await this.recall('/api/school/levels', est))?.data?.find(l => l.id === body.levelId);
      await patch(path, rows => [{...body, id: null, reference: '—', levelName: lv?.name || '', status: 'SUBMITTED'}, ...rows]); }
  },
  /** Offline pupil search: in the class lists kept on this device. */
  async searchPupils(path, est){
    if(!this.user || !path.startsWith('/api/school/students?')) return null;
    const plain = s => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase(), words = plain(new URLSearchParams(path.split('?')[1]).get('q')).split(/\s+/).filter(Boolean);
    const from = this.key('/api/school/classes/', est), found = new Map(); let at = null;
    await this.each(IDBKeyRange.bound(from, from + '\uffff'), (key, v) => { if(!key.endsWith('/students')) return; at = Math.min(at || v.at, v.at); v.data.forEach(p => found.set(p.id, p)); });
    if(!at) return null;
    return {at, data: [...found.values()].filter(p => { const t = plain(`${p.firstName} ${p.lastName} ${p.matricule}`); return words.every(w => t.includes(w)); }).sort((a, b) => a.lastName.localeCompare(b.lastName)).slice(0, 200)};
  },
  async each(range, fn, mode = 'readonly'){ const d = await this.open(); return new Promise((ok, ko) => { const r = d.transaction('reads', mode).objectStore('reads').openCursor(range);
    r.onerror = () => ko(r.error); r.onsuccess = () => { const c = r.result; if(!c) return ok(); fn(c.key, c.value, c); c.continue(); }; }); },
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
        API.renew(res, h.Authorization.slice(7));
        if(res.status === 401 || res.status >= 500) break;  // session to renew, or the main database still down
        if(res.ok){ await this.tx('queue', 'readwrite', s => s.delete(x.id)); sent++; }
        else { let m = 'Erreur ' + res.status; try{ m = (await res.json()).message || m; }catch{}
          x.error = m; await this.tx('queue', 'readwrite', s => s.put(x)); refused++; }
      }
    } finally { this.syncing = false; }
    if(sent){ toast(`Connexion rétablie : ${sent} enregistrement(s) fait(s) hors connexion envoyé(s)`); this.staleAt = null; this.paint(); D.clear(); App.quiet(); }
    if(refused) setTimeout(() => toast(`${refused} enregistrement(s) refusé(s) par le serveur : voir le bandeau`), sent ? 2900 : 0);
    this.paint();
  },

  /* Everything the person may open, downloaded for later */
  get last(){ try{ const s = JSON.parse(localStorage.getItem('nanya.sync')); return s?.uid === this.user ? s : {}; }catch{ return {}; } },
  async refresh(manual = false){
    if(this.refreshing || !API.token || !App.me || App.me.mustChangePassword || !navigator.onLine || !(manual || Session.remembered)) return false;
    const uid = this.user, last = this.last, deep = manual || Date.now() - (last.deepAt || 0) > this.DEEP; let ok = false;
    this.refreshing = true;
    try{
      await this.sync();
      const get = async (path, est) => {
        if(this.user !== uid || !API.token) throw new Error('signed out');
        const used = API.token, h = {Authorization: 'Bearer ' + used}; if(est) h['X-Establishment'] = est;
        const res = await fetch(path, {headers: h, signal: AbortSignal.timeout?.(30000)});
        API.renew(res, used);
        if(res.status === 401 || res.status >= 502) throw new Error('stop');
        if(!res.ok || !(res.headers.get('content-type') || '').includes('json')) return null;     // not allowed or not used here
        const data = await res.json(); await this.keep(path, est, data); return data; };
      const me = await get('/api/me', null);
      if(me){ App.me = me; }
      let places = me.establishments;
      if(me.superAdmin){ const all = await this.many(['/api/establishments', '/api/establishments/modules', '/api/countries', '/api/group/overview', '/api/admins'], p => get(p, null)); places = (all[0] || []).filter(e => e.slug === API.est); }
      for(const e of places) await this.pack(me, e, deep, p => get(p, e.slug));
      if(deep) await this.prune();
      if(this.user === uid) localStorage.setItem('nanya.sync', JSON.stringify({uid, at: Date.now(), deepAt: deep ? Date.now() : last.deepAt}));
      this.staleAt = null; D.clear(); ok = true; App.quiet();
    }catch{} finally{ this.refreshing = false; this.paint(); }
    return ok;
  },
  /** Runs fn on every item, three at a time: enough to be quick, not enough to slow the server down. */
  async many(list, fn){ const out = []; let i = 0; await Promise.all([1, 2, 3].map(async () => { while(i < list.length){ const n = i++; out[n] = await fn(list[n]); } })); return out; },
  /** The same addresses as the screens (office.js, classroom.js, finance.js, access.js, family.js): a copy is found by its exact address. */
  async pack(me, e, deep, get){
    const can = p => me.superAdmin || e.permissions.includes(p), has = m => e.modules.includes(m), roles = e.roles || [], all = l => this.many(l.filter(Boolean), get);
    const office = me.superAdmin || e.administered || roles.some(r => OFFICE.includes(r)), teacher = roles.includes('TEACHER'), day = today();
    await all(['/api/notifications', '/api/notifications/unread-count']);
    if(roles.includes('PARENT') || roles.includes('STUDENT')){
      const kids = await get('/api/portal/children') || [];
      await all(kids.flatMap(k => [...(has('ACADEMICS') ? ['grades', 'periods', 'timetable', 'homework', 'attendance'] : []), ...(has('FINANCE') ? ['invoices', 'standing'] : [])].map(x => `/api/portal/children/${k.id}/${x}`)));
    }
    if(!office && !teacher) return;
    const years = await get('/api/school/years') || [], year = years.find(y => y.current) || years[0];
    const periods = year ? await get(`/api/school/years/${year.id}/periods`) || [] : [];
    if(teacher){
      const mine = await get('/api/academics/my-assignments') || [], cls = [...new Set(mine.map(a => a.classId))], own = new Set(mine.map(a => a.id));
      await get('/api/academics/my-timetable');
      const tests = (await all(cls.map(c => `/api/academics/classes/${c}/assessments`))).flatMap(l => l || []).filter(t => own.has(t.assignmentId));
      await all(cls.flatMap(c => [`/api/school/classes/${c}/students`, `/api/academics/classes/${c}/attendance` + q({date: day})]));
      await all(mine.map(a => `/api/academics/assignments/${a.id}/lessons`));
      if(deep) await all(tests.map(t => `/api/academics/assessments/${t.id}/grades`));
    }
    // Preschool: skills replace marks, for the people who record them
    const skills = async (classes, levels) => { if(!deep || !has('PRESCHOOL') || !can('attendance.record')) return;
      const pre = new Set((await get('/api/school/cycles') || []).filter(c => c.type === 'PRESCHOOL').map(c => c.id)), lv = new Set(levels.filter(l => pre.has(l.cycleId)).map(l => l.id));
      const kids = await all(classes.filter(c => lv.has(c.levelId)).map(c => `/api/school/classes/${c.id}/students`));
      await all(kids.flatMap(l => l || []).flatMap(s => periods.map(p => `/api/academics/students/${s.id}/skills` + q({periodId: p.id})))); };
    if(!office){ if(deep && has('PRESCHOOL')) await skills(year ? await get('/api/school/classes' + q({yearId: year.id})) || [] : [], await get('/api/school/levels') || []); return; }
    const classes = year ? await get('/api/school/classes' + q({yearId: year.id})) || [] : [];
    const levels = await get('/api/school/levels') || [];
    await all(['/api/school/cycles', '/api/school/rooms', '/api/campuses', '/api/establishments/current', has('ACADEMICS') && '/api/academics/subjects',
      can('dashboard.view') && '/api/dashboard', can('students.view') && '/api/school/students' + q({}), can('admissions.manage') && '/api/school/admissions', can('staff.view') && '/api/school/staff',
      can('members.view') && '/api/members', can('audit.view') && '/api/audit' + q({page: 0}), has('ACADEMICS') && can('curriculum.manage') && '/api/academics/report-settings',
      has('ACADEMICS') && can('teachers.presence') && '/api/academics/teaching-hours' + q({from: day.slice(0, 8) + '01', to: day}), has('UNIVERSITY') && '/api/university/programmes', has('UNIVERSITY') && '/api/university/faculties']);
    if(has('FINANCE') && can('billing.view')) await all(['/api/finance/standing', '/api/finance/standing' + q({}), '/api/finance/slips', year && '/api/finance/fees' + q({yearId: year.id}), year && '/api/finance/arrears' + q({yearId: year.id}),
      can('bank.reconcile') && '/api/finance/bank-statements/unassigned', can('finance.reports') && '/api/finance/daily-report' + q({day})]);
    if(has('ACCESS')) await all([can('access.manage') && '/api/access/devices', can('access.view') && '/api/access/events' + q({limit: 60})]);
    const roll = has('ACADEMICS') && (can('attendance.view') || can('attendance.record'));
    const lists = await all(classes.flatMap(c => [(can('students.view') || roll) && `/api/school/classes/${c.id}/students`]));
    if(roll) await all(classes.map(c => `/api/academics/classes/${c.id}/attendance` + q({date: day})));
    if(!deep) return;
    if(has('ACADEMICS')) await all([...classes.flatMap(c => [`/api/academics/classes/${c.id}/timetable`, `/api/academics/classes/${c.id}/assignments`,
      ...(can('grades.view') ? periods.map(p => `/api/academics/classes/${c.id}/results` + q({periodId: p.id})) : [])]), ...levels.map(l => `/api/academics/levels/${l.id}/curriculum`)]);
    if(has('ACADEMICS')){
      if(can('results.deliberate')) await all(classes.map(c => `/api/academics/classes/${c.id}/deliberation`));
      if(can('grades.view') || can('grades.enter')){ const tests = await all(classes.map(c => `/api/academics/classes/${c.id}/assessments`)); await all(tests.flatMap(l => l || []).map(t => `/api/academics/assessments/${t.id}/grades`)); }
      await skills(classes, levels);
    }
    if(has('UNIVERSITY')) await all([...levels.flatMap(l => ['1', '2'].map(s => `/api/university/levels/${l.id}/units` + q({semester: s}))), ...(can('university.jury') ? classes.flatMap(c => periods.map(p => `/api/university/classes/${c.id}/jury` + q({periodId: p.id}))) : [])]);
    if(has('ACCESS') && can('access.manage')) await all(classes.map(c => '/api/access/badges' + q({classId: c.id})));
    if(can('students.view')) await all([...new Set(lists.flatMap(l => l || []).map(s => s.id))].map(id => '/api/school/students/' + id));
  },
  /** Copies not refreshed for five weeks (past days, former pupils) leave the device. */
  async prune(){ const old = Date.now() - 35 * 86400000; try{ await this.each(null, (k, v, c) => { if(v.at < old) c.delete(); }, 'readwrite'); }catch{} },
  async tick(){
    if(!API.token || !App.me) return;
    if(!navigator.onLine){ if(Session.expired) App.signOut('Votre session est terminée sur cet appareil. Reconnectez-vous dès que vous avez internet.'); return; }
    await this.sync();
    if(!document.hidden && (this.staleAt || Date.now() - (this.last.at || 0) > this.EVERY)) await this.refresh();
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

ACT.offNow = async () => { if(!navigator.onLine) return toast('Pas de connexion : la mise à jour se fera au retour du réseau');
  toast('Mise à jour en cours…'); toast(await Offline.refresh(true) ? 'Données à jour sur cet appareil' : 'La mise à jour n’a pas abouti : nouvel essai automatique bientôt'); App.quiet(); };

/** "Mon compte": what this device holds and until when it opens without internet. */
Offline.card = async () => { const q = await Offline.pending(), at = Offline.last.at, u = Session.until, keep = Session.remembered;
  return panel('Hors connexion', keep ? 'Cet appareil reste connecté' : 'Appareil partagé', `<dl class="kv"><dt>Dernière mise à jour</dt><dd>${at ? when(at) : 'pas encore'}</dd><dt>En attente d’envoi</dt><dd>${q.length ? `${q.length} enregistrement(s)` : 'rien'}</dd><dt>Connecté jusqu’au</dt><dd>${u ? when(u) : '—'}</dd></dl>
    <p class="muted" style="margin:12px 0">${keep ? 'L’application s’ouvre sans internet avec les données de la dernière mise à jour. Elle se met à jour toutes les 15 minutes quand elle est ouverte et connectée, et chaque jour d’utilisation en ligne prolonge la connexion.' : 'Seules les pages déjà ouvertes restent lisibles sans internet. Pour tout garder, reconnectez-vous en cochant « Rester connecté ».'}</p>${btn('Mettre à jour maintenant', 'btn-line', 'data-act="offNow"', 'redo')}`); };

window.addEventListener('online', () => { Offline.slowUntil = 0; Offline.paint(); if(App.me) Offline.sync().then(() => Offline.refresh()).then(ok => { if(!ok) App.quiet(); }); });
document.addEventListener('visibilitychange', () => { if(!document.hidden) Offline.tick(); });
window.addEventListener('offline', () => Offline.paint());
setInterval(() => Offline.tick(), 60000);
