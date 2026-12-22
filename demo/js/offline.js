/*
 * Shows the platform's offline use in the demo. "Couper le réseau" in the demo bar (or a real loss
 * of network) puts the demo offline: a banner says so, entries made meanwhile are counted as waiting,
 * and SMS to families are held. "Rétablir" sends them, as the real app does when the connection returns.
 * The demo itself keeps working offline: its data is in the browser and its screens are cached.
 */
'use strict';
const NET = { synced: Date.now(), off: false, real: false, waiting: 0, held: [], wasLive: true, since: 0 };

const _log = log, _sms = sms;
log = function(a, b, ...rest){ const r = _log(a, b, ...rest); if(NET.off){ NET.waiting++; setTimeout(() => netPaint(), 0); } return r; };
sms = function(to, text){ if(NET.off){ NET.held.push([to, text]); setTimeout(() => netPaint(), 0); return; } return _sms(to, text); };

function netBar(){
  let el = document.getElementById('offbar');
  if(!el){ el = document.createElement('div'); el.id = 'offbar'; el.setAttribute('role', 'status'); document.body.append(el); }
  return el;
}
function netPaint(msg){
  const el = netBar(), b = document.getElementById('dNet');
  if(b){ b.textContent = NET.off ? 'Rétablir le réseau' : 'Couper le réseau'; b.classList.toggle('on', NET.off); }
  if(msg){ el.className = 'is-on'; el.innerHTML = `<span>${msg}</span>`; el.hidden = false; clearTimeout(el._t); el._t = setTimeout(() => { if(!NET.off) el.hidden = true; }, 5000); return; }
  const foot = document.querySelector('.sb-foot');
  if(foot) foot.innerHTML = `Version de démonstration<br>${NET.off ? 'Dernière mise à jour' : 'Données à jour'} : ${new Date(NET.synced).toLocaleTimeString('fr-FR', {hour: '2-digit', minute: '2-digit'})}`;
  if(!NET.off){ el.hidden = true; return; }
  const at = new Date(NET.since).toLocaleTimeString('fr-FR', {hour: '2-digit', minute: '2-digit'});
  el.className = 'is-off';
  el.innerHTML = `<span><b>Hors connexion</b> · données du ${at}${NET.waiting ? ` · ${NET.waiting} enregistrement(s) en attente d’envoi` : ' · l’appel, les notes et le cahier de textes restent possibles'}${NET.held.length ? ` · ${NET.held.length} SMS en attente` : ''}</span>${NET.real ? '' : '<button data-act="net">Rétablir</button>'}`;
  el.hidden = false;
}
function netOff(real){
  if(NET.off) return;
  Object.assign(NET, {off: true, real, waiting: 0, held: [], wasLive: live, since: NET.synced});
  live = false; clock(); netPaint();
  if(!real) toast('Réseau coupé : la démonstration continue, les envois attendent');
}
function netOn(){
  if(!NET.off) return;
  const n = NET.waiting, held = NET.held;
  NET.synced = Date.now(); NET.off = false; NET.real = false; live = NET.wasLive; clock();
  held.forEach(([to, text]) => _sms(to, text));
  netPaint(`<b>Connexion rétablie</b> · ${n} enregistrement(s) envoyé(s)${held.length ? `, ${held.length} SMS partis` : ''} · données actualisées`);
  if(typeof refresh === 'function') refresh();
}

ACT.net = () => NET.off ? netOn() : netOff(false);
setInterval(() => { if(!NET.off && Date.now() - NET.synced > 15 * 60000) NET.synced = Date.now(); netPaint(); }, 4000);   // updates every 15 minutes, as the real app does
window.addEventListener('offline', () => netOff(true));
window.addEventListener('online', () => { if(NET.real) netOn(); });

(() => {
  const live = document.getElementById('dLive');
  if(live && !document.getElementById('dNet')){
    const b = document.createElement('button');
    b.className = 'dn'; b.id = 'dNet'; b.dataset.act = 'net'; b.type = 'button';
    b.title = 'Montrer l’usage hors connexion : les saisies attendent et partent au retour du réseau';
    live.after(b);
  }
  netPaint();
})();
