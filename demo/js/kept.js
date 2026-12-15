/* Drawings kept from the first version. */
'use strict';
const KIDI = {
  book:'<path d="M6 12c6-3 12-3 17 1v24c-5-4-11-4-17-1z"/><path d="M40 12c-6-3-12-3-17 1v24c5-4 11-4 17-1z"/>',
  calc:'<rect x="9" y="7" width="28" height="34" rx="4"/><path d="M15 14h16v7H15zM16 28h2M23 28h2M30 28h2M16 35h2M23 35h2M30 35h2"/>',
  ball:'<circle cx="23" cy="24" r="15"/><path d="M8 24h30M23 9c6 5 6 25 0 30M23 9c-6 5-6 25 0 30"/>',
  leaf:'<path d="M10 38C10 20 22 10 38 9c0 17-10 29-28 29z"/><path d="M10 38L28 20"/>',
  pen:'<path d="M11 36l3-10L31 9l6 6-17 17z"/><path d="M27 13l6 6"/>',
};
const kslot = (k,t,l,now,i) => `<div class="slot-k ${now?'now':''}"><svg viewBox="0 0 46 46">${KIDI[k].replace(/<(path|rect|circle)/g,`<$1 class="ln" pathLength="1" style="--d:${.2+i*.15}s;--dur:1s"`)}</svg><b>${l}</b><small>${t}</small></div>`;
const starSvg = (won,i) => `<svg viewBox="0 0 58 58" class="${won?'won':''}" style="--f:${1+i*.25}s"><path class="ln" pathLength="1" style="--d:${.2+i*.2}s" d="M29 5l7 15 16 2-12 11 3 17-14-8-14 8 3-17L6 22l16-2z"/></svg>`;
const kidHero = () => `<section class="kid-hero"><div><p class="kick">${dLong(S.now)} · CM2</p><h1>Bonjour Ama !</h1><p>Prêt(e) pour une belle journée ?</p></div>
<svg class="kid-ill" viewBox="0 0 260 180" aria-hidden="true">
  <circle class="fill-sky fade" cx="150" cy="96" r="78" style="--d:.1s"/>
  <circle class="fill-sun fade" cx="206" cy="42" r="20" style="--d:.9s"/>
  <circle class="sun ln" pathLength="1" cx="206" cy="42" r="20" style="--d:.5s"/>
  <path class="sun ln" pathLength="1" d="M206 10v-6M206 80v-6M174 42h-6M244 42h-6M183 19l-4-4M233 69l-4-4M229 19l4-4M179 69l4-4" style="--d:.9s"/>
  <path class="ln" pathLength="1" d="M30 168h200" style="--d:.2s"/>
  <path class="ln" pathLength="1" d="M60 168V102h100v66" style="--d:.4s"/>
  <path class="ln" pathLength="1" d="M50 104l60-36 60 36" style="--d:.8s"/>
  <path class="ln" pathLength="1" d="M98 168v-26h24v26" style="--d:1.1s"/>
  <path class="ln" pathLength="1" d="M72 118h16v14H72zM132 118h16v14h-16z" style="--d:1.3s"/>
  <path class="ln" pathLength="1" d="M190 168v-34" style="--d:1.4s"/><circle class="ln" pathLength="1" cx="190" cy="122" r="14" style="--d:1.6s;stroke:#8faa8b"/>
</svg></section>`;
const roadMap = () => `<div class="f-sec"><h3>Ma route vers le bac <small>Année 2026 – 2027</small></h3><section class="panel road"><svg viewBox="0 0 1000 40" preserveAspectRatio="none"><path d="M10 20 C 200 5, 300 35, 500 20 S 800 5, 990 20" fill="none" stroke="#e3ded3" stroke-width="1.5" vector-effect="non-scaling-stroke"/><path class="ln" pathLength="1" d="M10 20 C 200 5, 300 35, 500 20" fill="none" stroke="#1f2b37" stroke-width="2" vector-effect="non-scaling-stroke" style="--d:.3s;--dur:1.6s"/></svg><div class="ms">${[['Rentrée','7 septembre',1],['Conseil du T1','14 décembre',0],['Bac blanc','8 février',0],['Conseil du T2','29 mars',0],['Épreuves anticipées','juin 2027',0]].map(m=>`<div><b>${m[0]}</b><small>${m[1]}</small>${m[2]?`<br>${st('ok','')}`:''}</div>`).join('')}</div></section></div>`;
