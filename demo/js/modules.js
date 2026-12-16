/* Direction › Réglages › Modules et abonnement: each establishment switches on what it needs. */
'use strict';
const MK='nanya-modules-1';
const MODULES=[['SCHOOL','Administration et apprenants','Années, classes, élèves, parents, personnel'],['ACADEMICS','Pédagogie','Emplois du temps, présences, notes, bulletins'],
  ['FINANCE','Finances','Frais, factures, Mobile Money, rapprochement bancaire'],['UNIVERSITY','Université (LMD)','Facultés, UE et crédits, jurys'],
  ['PRESCHOOL','Préscolaire','Suivi des compétences']];
const NEEDS={ACADEMICS:['SCHOOL'],FINANCE:['SCHOOL'],UNIVERSITY:['SCHOOL','ACADEMICS'],PRESCHOOL:['SCHOOL']};
let MODS=(()=>{ try{ return JSON.parse(localStorage.getItem(MK))||null; }catch{ return null; } })()||{tokoin:['SCHOOL','ACADEMICS','FINANCE','PRESCHOOL'],buj:['SCHOOL','ACADEMICS','FINANCE','UNIVERSITY']};
const msave=()=>{ try{ localStorage.setItem(MK,JSON.stringify(MODS)); }catch{} };
const _resetDemo=resetDemo; resetDemo=function(){ try{ localStorage.removeItem(MK); }catch{} _resetDemo(); };
const modulesView=()=>`${head('Une plateforme, des modules','Modules et abonnement')}
<p class="muted" style="max-width:720px;margin:-4px 0 16px">Chaque établissement active les modules dont il a besoin. Un module désactivé disparaît des écrans et le serveur refuse ses demandes ; les données restent conservées.</p>
<div class="cols c-11">${Object.entries({tokoin:'Lomé — Tokoin',buj:'Bujumbura'}).map(([k,n])=>panel(n,`${MODS[k].length} modules actifs`,
 `<section class="big-rows">${MODULES.map(([m,l,d])=>{ const on=MODS[k].includes(m); return `<div>${ic('layers','muted')}<span><b style="font-weight:600">${l}</b><small>${d}</small></span>${btn(on?'Activé':'Activer',on?'btn-ink':'btn-line',`data-mod="${k}.${m}"`)}</div>`; }).join('')}</section>`)).join('')}</div>`;
IT.modules=['Modules et abonnement','layers']; NAV.admin.find(g=>g[0]==='Réglages')[1].push(['modules',...IT.modules]); VIEWS.admin.modules=modulesView;
document.addEventListener('click',e=>{ const b=e.target.closest('[data-mod]'); if(!b) return; const [k,m]=b.dataset.mod.split('.');
  let L=MODS[k];
  if(L.includes(m)){ L=L.filter(x=>x!==m&&!(NEEDS[x]||[]).includes(m)); toast('Module désactivé'); }
  else { L=[...new Set([...L,m,...(NEEDS[m]||[])])]; toast('Module activé'); }
  MODS[k]=L; msave(); refresh(); });
