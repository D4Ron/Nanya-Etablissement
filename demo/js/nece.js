/* NECE learner space and the establishment's modules: the same platform, one account. */
'use strict';
const NK='nanya-nece-1';
const PRODUCTS={SCHOOL:['Nanya School','Du CP à la terminale','var(--t-blue)'],LANGUES:['Nanya Langues','Langues nationales et internationales','var(--t-lav)'],
  SUCCESS:['Nanya Success','Concours, orientation, emploi','var(--t-sand)'],UNIVERSITY:['Nanya University','Formations certifiantes en ligne','var(--t-sea)']};
const COURSES=[
  {id:1,p:'SCHOOL',t:'Mathématiques 3e — Équations',d:'Résoudre une équation du premier degré',l:['Qu’est-ce qu’une équation ?','Méthode de résolution'],free:false},
  {id:2,p:'SCHOOL',t:'Français 6e — La phrase',d:'Les quatre types de phrases',l:['Les types de phrases'],free:true},
  {id:3,p:'LANGUES',t:'Èʋegbe pour débutants',d:'Saluer, se présenter, compter',l:['Les salutations','Les nombres de 1 à 5'],free:false,test:'Test de niveau Èʋegbe A1'},
  {id:4,p:'LANGUES',t:'Ikirundi — premiers pas',d:'Salutations et vie quotidienne',l:['Amakuru ?','Au marché'],free:false},
  {id:5,p:'SUCCESS',t:'Examen blanc — concours administratifs',d:'Questions tirées au hasard, 20 minutes',l:[],free:false,mock:true},
  {id:6,p:'SUCCESS',t:'Test d’orientation',d:'Découvrir les métiers qui vous ressemblent',l:[],free:true,orient:true},
  {id:7,p:'UNIVERSITY',t:'Certificat en gestion de projet',d:'Avec l’Institut partenaire — 6 semaines',l:['Cadrer un projet','Planifier'],free:false,test:'Examen final — gestion de projet'},
];
const OFFERS=[['NECE-ESSAI','Essai gratuit 7 jours',['SCHOOL','LANGUES','SUCCESS','UNIVERSITY'],7,0,0],['SCHOOL-MOIS','Nanya School — 1 mois',['SCHOOL'],30,2000,6000],
  ['LANGUES-MOIS','Nanya Langues — 1 mois',['LANGUES'],30,2500,7500],['SUCCESS-MOIS','Nanya Success — 1 mois',['SUCCESS'],30,3000,9000],
  ['UNIV-TRIMESTRE','Nanya University — 3 mois',['UNIVERSITY'],90,15000,45000],['PACK-FAMILLE','Pack famille School + Langues (3 enfants)',['SCHOOL','LANGUES'],30,5000,15000]];
const MODULES=[['SCHOOL','Administration et apprenants','Années, classes, élèves, parents, personnel'],['ACADEMICS','Pédagogie','Emplois du temps, présences, notes, bulletins'],
  ['FINANCE','Finances','Frais, factures, Mobile Money, rapprochement bancaire'],['UNIVERSITY','Université (LMD)','Facultés, UE et crédits, jurys'],
  ['PRESCHOOL','Préscolaire','Suivi des compétences'],['LEARNING','Contenus pédagogiques','Cours en ligne Nanya School pour vos élèves'],
  ['TUTOR','Tuteur IA','Assistant pédagogique avec garde-fous'],['HR','Ressources humaines et paie','Bientôt'],['ACCOUNTING','Comptabilité','Bientôt']];
let N=(()=>{ try{ return JSON.parse(localStorage.getItem(NK))||null; }catch{ return null; } })()||{country:'TG',tab:'SCHOOL',subs:{SUCCESS:Date.now()+19*864e5},
  done:{},hist:[{at:Date.now()-2*864e5,p:'SUCCESS',k:'Examen blanc',l:'Concours administratifs',s:55},{at:Date.now()-864e5,p:'SCHOOL',k:'Leçon terminée',l:'Les types de phrases'}],
  certs:[],mods:{tokoin:['SCHOOL','ACADEMICS','FINANCE','PRESCHOOL','LEARNING'],buj:['SCHOOL','ACADEMICS','FINANCE','UNIVERSITY']}};
const nsave=()=>{ try{ localStorage.setItem(NK,JSON.stringify(N)); }catch{} };
const _resetDemo=resetDemo; resetDemo=function(){ try{ localStorage.removeItem(NK); }catch{} _resetDemo(); };
const open_=c=>c.free||(N.subs[c.p]&&N.subs[c.p]>Date.now());
const money=(v,cc)=>v?`${fmt(v)} ${cc==='TG'?'FCFA':'FBu'}`:'Gratuit';
const hist=(p,k,l,s)=>{ N.hist.unshift({at:Date.now(),p,k,l,s}); nsave(); };
const code=()=>Array.from({length:10},()=>'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'[Math.floor(Math.random()*32)]).join('');

/* ---------------- learner space ---------------- */
const NV={};
NV.cat=()=>{ const p=N.tab, list=COURSES.filter(c=>c.p===p), [nm,sub]=PRODUCTS[p];
  return `<h1 class="u-h">Bonjour Yao</h1><p class="muted" style="margin:-6px 0 14px">Un seul compte pour les quatre plateformes NECE.</p>
<div class="seg" style="margin-bottom:16px">${Object.entries(PRODUCTS).map(([k,[n]])=>`<button class="${k===p?'on':''}" data-n="tab" data-v="${k}">${n}</button>`).join('')}</div>
${panel(nm,sub+(N.subs[p]>Date.now()?` · abonné jusqu’au ${new Date(N.subs[p]).toLocaleDateString('fr-FR')}`:' · pas d’abonnement'),
 `<div class="nece-cards">${list.map(c=>{ const o=open_(c), d=c.l.filter((_,i)=>N.done[c.id+'.'+i]).length;
  return `<article class="nece-card"><span class="nc-band" style="background:${PRODUCTS[c.p][2]}"></span><h4>${esc(c.t)}</h4><p class="muted">${esc(c.d)}</p>
  <p class="nc-meta">${c.free?st('ok','Gratuit'):o?st('info','Inclus dans votre offre'):st('warn','Réservé aux abonnés')}${c.l.length?` · ${d}/${c.l.length} leçons`:''}</p>
  ${btn(o?'Ouvrir':'Voir les offres',o?'btn-ink':'btn-line',`data-n="${o?'open':'offres'}" data-v="${c.id}"`)}</article>`; }).join('')}</div>`)}`; };
NV.prog=()=>{ const by=Object.keys(PRODUCTS).map(k=>[k,N.hist.filter(h=>h.p===k).length]);
  return `<h1 class="u-h">Ma progression</h1><p class="muted" style="margin:-6px 0 14px">Un seul historique, toutes plateformes confondues. Vos parents le voient s’ils sont rattachés à votre compte.</p>
<section class="panel strip rise" style="margin-bottom:18px">${by.map(([k,n])=>fig(PRODUCTS[k][0],n,0,'',n>1?'activités':'activité')).join('')}</section>
${panel('Historique',`${N.hist.length} lignes`,`<div class="feed">${N.hist.map(h=>`<div><time>${new Date(h.at).toLocaleDateString('fr-FR')}</time><p>${esc(h.k)} — ${esc(h.l)} ${h.s!=null?st(h.s>=50?'ok':'bad',h.s+' %'):''}</p><small>${PRODUCTS[h.p][0]}</small></div>`).join('')}</div>`)}`; };
NV.offres=()=>`<h1 class="u-h">Offres</h1><p class="muted" style="margin:-6px 0 14px">Prix affichés pour votre pays. Paiement par Mobile Money, accès ouvert dès la confirmation.</p>
<div class="seg" style="margin-bottom:16px">${[['TG','Togo'],['BI','Burundi']].map(([k,l])=>`<button class="${k===N.country?'on':''}" data-n="country" data-v="${k}">${l}</button>`).join('')}</div>
<div class="nece-cards">${OFFERS.map(([c,n,ps,d,tg,bi])=>{ const v=N.country==='TG'?tg:bi; return `<article class="nece-card"><h4>${n}</h4><p class="nc-price">${money(v,N.country)}</p><p class="muted">${ps.map(p=>PRODUCTS[p][0]).join(' · ')} — ${d} jours</p>${btn(v?'Payer par Mobile Money':'Commencer l’essai','btn-ink',`data-n="buy" data-v="${c}"`)}</article>`; }).join('')}</div>`;
NV.certs=()=>`<h1 class="u-h">Mes certificats</h1>
${panel('Certificats obtenus',`${N.certs.length}`,N.certs.length?`<section class="big-rows">${N.certs.map(c=>`<div>${ic('grad','muted')}<span><b style="font-weight:600">${esc(c.t)}</b><small>${c.partner?`Cosigné par ${esc(c.partner)} · `:''}Code de vérification <span class="mono">${c.code}</span></small></span>${st('ok',c.s+' %')}</div>`).join('')}</section>`:'<p class="muted">Réussissez un test de niveau ou un examen final pour obtenir un certificat.</p>')}
${panel('Vérifier un certificat','Ouvert à tous : employeurs, écoles',`<form class="paysheet" data-form="neceVerify" style="padding:0">${fld('Code imprimé sur le certificat','<input name="code" required placeholder="Ex. 7KX2M9QPLA" autocomplete="off">')}<p class="err" id="fErr"></p>${btn('Vérifier','btn-ink','type="submit"')}</form>`)}`;

/* A short quiz in a sheet; the right answer is first in each question, shown shuffled. */
const QUIZ={1:[['Solution de x + 5 = 12 ?','7','5','17'],['Solution de 3x = 21 ?','7','3','18'],['Solution de 2x − 4 = 10 ?','7','3','12']],
  3:[['« Akpe » veut dire :','Merci','Bonjour','Au revoir'],['« Eve » veut dire :','Deux','Un','Trois'],['Le matin, on salue par :','Ŋdi','Akpe','Eve']],
  5:[['Le Togo a obtenu son indépendance en :','1960','1958','1962'],['25 % de 80 =','20','25','16'],['Pluriel de « travail » (emploi) :','travaux','travails','travauxs']],
  6:[['Le samedi, tu préfères :','Faire une expérience','Organiser une sortie','Aider un voisin'],['Plus tard, tu te vois :','Dans un laboratoire','À la tête d’une entreprise','Dans une école']],
  7:[['Un jalon est :','Un point de contrôle daté','Une tâche longue','Un budget'],['Le diagramme de Gantt montre :','Les tâches dans le temps','Les coûts','L’organigramme']]};
function openCourse(c){ const qs=QUIZ[c.id];
  sheet(`<div style="display:flex;justify-content:space-between;align-items:flex-start"><div><p class="kick">${PRODUCTS[c.p][0]}</p><h3>${esc(c.t)}</h3></div><button type="button" class="ibtn" data-close>${ic('x')}</button></div>
${c.l.length?`<section class="big-rows">${c.l.map((l,i)=>`<div>${ic('book','muted')}<span><b style="font-weight:600">${esc(l)}</b><small>15 min</small></span>${N.done[c.id+'.'+i]?st('ok','Terminée'):btn('Terminer','btn-line',`data-n="lesson" data-v="${c.id}.${i}"`)}</div>`).join('')}</section>`:''}
${qs?`<form class="paysheet" data-form="neceQuiz" style="padding:0;margin-top:14px"><input type="hidden" name="c" value="${c.id}"><h4 style="margin:6px 0">${esc(c.test||c.t)}${c.mock?' · 20 min':''}</h4>
${qs.map((q,i)=>{ const ch=q.slice(1).map((t,j)=>[t,j]).sort(()=>Math.random()-.5); return fld(esc(q[0]),`<select name="q${i}" required><option value="">Choisir</option>${ch.map(([t,j])=>`<option value="${j}">${esc(t)}</option>`).join('')}</select>`); }).join('')}
<p class="err" id="fErr"></p>${btn(c.orient?'Voir mon profil':'Rendre','btn-ink btn-lg','type="submit"')}</form>`:''}
${c.l.length&&c.id!==7?`<p class="muted" style="margin-top:12px">${ic('msg')} Bloqué ? Le tuteur IA guide pas à pas sans donner la réponse.</p>`:''}`,false); }
Object.assign(FORM,{
  neceQuiz(d){ const c=COURSES.find(x=>x.id===+d.c), qs=QUIZ[c.id], right=qs.filter((_,i)=>d['q'+i]==='0').length, pct=Math.round(right*100/qs.length);
    closeAll();
    if(c.orient){ hist(c.p,'Orientation','Profil I-E-S : sciences, informatique, santé'); toast('Profil : Investigateur — sciences, informatique, santé'); return refresh(); }
    hist(c.p,c.mock?'Examen blanc':c.test?'Examen':'Quiz',c.test||c.t,pct);
    if(c.test&&pct>=60){ const k=code(); N.certs.unshift({t:c.test.replace(/^Test de niveau /,'Niveau ').replace(/^Examen final — /,'Certificat — '),code:k,s:pct,partner:c.p==='UNIVERSITY'?'Institut partenaire (démo)':null}); hist(c.p,'Certificat',c.test); toast(`Réussi (${pct} %) : certificat délivré, code ${k}`); }
    else toast(`${pct} % — ${pct>=50?'bien joué':'les thèmes à revoir sont ajoutés à votre plan de révision'}`); nsave(); refresh(); },
  neceVerify(d){ const c=N.certs.find(x=>x.code===d.code.trim().toUpperCase()); if(!c) return err('Aucun certificat ne porte ce code.'); toast(`Certificat valide : ${c.t} (Yao Agbeko)`); },
  necePay(d){ const o=OFFERS.find(x=>x[0]===d.o); if(!/^\+?[\d\s]{8,}$/.test(d.phone)) return err('Numéro Mobile Money invalide.');
    closeAll(); toast('Paiement demandé : confirmez sur votre téléphone…'); setTimeout(()=>{ activate(o); toast('Paiement confirmé — accès ouvert'); },1600); },
});
function activate(o){ o[2].forEach(p=>N.subs[p]=Math.max(N.subs[p]||0,Date.now())+o[3]*864e5); hist(o[2][0],'Abonnement',o[1]); nsave(); refresh(); }

/* ---------------- direction: modules ---------------- */
const modulesView=()=>`${head('Une plateforme, des modules','Modules et abonnement')}
<p class="muted" style="max-width:720px;margin:-4px 0 16px">Chaque établissement active les modules dont il a besoin. Les élèves d’un établissement qui a « Contenus pédagogiques » ouvrent Nanya School avec leur compte d’élève, sans abonnement.</p>
<div class="cols c-11">${Object.entries({tokoin:'Lomé — Tokoin',buj:'Bujumbura'}).map(([k,n])=>panel(n,`${N.mods[k].length} modules actifs · abonnement jusqu’au 31/08/2027`,
 `<section class="big-rows">${MODULES.map(([m,l,d])=>{ const on=N.mods[k].includes(m), soon=d==='Bientôt'; return `<div>${ic('layers','muted')}<span><b style="font-weight:600">${l}</b><small>${d}</small></span>${soon?st('info','Bientôt'):btn(on?'Activé':'Activer',on?'btn-ink':'btn-line',`data-n="mod" data-v="${k}.${m}"`)}</div>`; }).join('')}</section>`)).join('')}</div>`;

/* ---------------- wiring ---------------- */
ROLES.apprenant={label:'Apprenant NECE',shell:'family',name:'Yao Agbeko',sub:'Lomé · Togo',home:'cat',id:'apprenant@nanya.tg',space:'NECE — mon espace'};
FTABS.apprenant=[['cat','Catalogue','book'],['prog','Progression','chart'],['offres','Offres','money'],['certs','Certificats','grad']];
VIEWS.apprenant=NV;
IT.modules=['Modules et abonnement','layers']; NAV.admin.find(g=>g[0]==='Réglages')[1].push(['modules',...IT.modules]); VIEWS.admin.modules=modulesView;
RG.push(['NECE',['apprenant']]);
$('#demoRoles').innerHTML=RG.map(([,ks])=>ks.map(k=>`<button data-r="${k}">${ROLES[k].label}</button>`).join('')).join('<i></i>');
$('#demoSel').innerHTML=RG.map(([l,ks])=>`<optgroup label="${l}">${ks.map(k=>`<option value="${k}">${ROLES[k].label}</option>`).join('')}</optgroup>`).join('');
$('#demoSel').value=role;
PICK.push(['apprenant','Apprenant NECE','School, Langues, Success, University']); drawPick();
document.addEventListener('click',e=>{ const b=e.target.closest('[data-n]'); if(!b) return; const v=b.dataset.v;
  switch(b.dataset.n){
    case 'tab': N.tab=v; nsave(); return refresh();
    case 'country': N.country=v; nsave(); return refresh();
    case 'offres': return go('offres');
    case 'open': return openCourse(COURSES.find(c=>c.id===+v));
    case 'lesson': { N.done[v]=true; const c=COURSES.find(x=>x.id===+v.split('.')[0]); hist(c.p,'Leçon terminée',c.l[+v.split('.')[1]]); openCourse(c); return; }
    case 'buy': { const o=OFFERS.find(x=>x[0]===v), price=N.country==='TG'?o[4]:o[5]; if(!price){ activate(o); return toast('Essai activé : les quatre plateformes sont ouvertes 7 jours'); }
      return form('necePay',o[1],`<input type="hidden" name="o" value="${o[0]}"><p class="serif" style="font-size:28px;margin:4px 0 10px">${money(price,N.country)}</p>`+fld('Numéro Mobile Money',`<input name="phone" inputmode="tel" required value="${N.country==='TG'?'+228 90 55 66 77':'+257 79 12 34 56'}">`)+`<p class="muted">${N.country==='TG'?'T-Money ou Flooz':'Lumicash ou EcoCash'} — une demande de confirmation arrive sur le téléphone.</p>`,'Payer'); }
    case 'mod': { const [k,m]=v.split('.'), L=N.mods[k]; if(L.includes(m)) N.mods[k]=L.filter(x=>x!==m); else { L.push(m); if(m==='TUTOR'&&!L.includes('LEARNING')) L.push('LEARNING'); } nsave(); refresh(); return toast(L.includes(m)||N.mods[k].includes(m)?'Module activé':'Module désactivé'); }
  } });
