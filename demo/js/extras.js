/* What the platform gained in December 2026, mirrored in the demo:
   fee colours, badges and entry control, several roles for one person, super administrators
   and administrators, the group view, the end-of-year exam report and online payment in Burundi.
   Loaded after main.js, like modules.js: it adds roles, screens and actions to the existing ones. */
'use strict';
S.pass ??= [];
S.admins ??= [{id:1,n:'Yawa Kpodar',d:['FINANCE','SUPERVISION'],c:['tokoin'],note:'Direction financière, Tokoin'},
              {id:2,n:'Edem Lawson',d:['ENROLMENT'],c:['tokoin','agoe'],note:'Scolarité, campus de Lomé'}];
// An administrator is attached to named schools; a state saved before that rule may still say "all".
S.admins.forEach(a=>{ if(!a.all) return; if(a.id===1){ a.c=['tokoin']; a.note='Direction financière, Tokoin'; } else a.c=Object.keys(CAMPUS); delete a.all; });
const YAO = who('Yao Kpodar');
const colourOf = s => ({ok:'Vert',warn:'Jaune',bad:'Rouge'})[standing(s)[0]];
const dot = k => `<i class="fdot fd-${k}"></i>`;

/* ---------------- roles ---------------- */
Object.assign(ROLES,{
  super:{label:'Super admin',shell:'app',name:'R. Agbodjan',sub:'Super administrateur · tous les établissements',home:'groupe',id:'admin@nanya.tg',campus:'all',can:['adm','pay','fin']},
  fadmin:{label:'Admin. finances',shell:'app',name:'Y. Kpodar',sub:'Administratrice · Finances, Supervision',home:'fin',id:'admin.finances@nanya.tg',campus:'tokoin',can:['pay','fin'],lock:true},
  gate:{label:'Accueil',shell:'app',name:'K. Mensah',sub:'Agent d’accueil · aussi parent',home:'controle',id:'accueil@nanya.tg',campus:'tokoin',can:[],lock:true},
});
Object.assign(IT,{groupe:['Vue du groupe','layers'],admins:['Administrateurs','shield'],rapport:['Rapport de fin d’année','chart'],
  couleurs:['Couleurs des frais','warn'],controle:['Contrôle à l’entrée','shield'],passages:['Journal des passages','route']});
const navAdd = (r,group,key,at=Infinity) => { const g=NAV[r].find(x=>x[0]===group); if(g) g[1].splice(at,0,[key,...IT[key]]); else NAV[r].push([group,[[key,...IT[key]]]]); };
NAV.super = NAV.admin.map(([t,items])=>[t,items.slice()]);
navAdd('super','Pilotage','groupe',0); navAdd('super','Pilotage','admins',2);
navAdd('admin','Pédagogie','rapport',2); navAdd('super','Pédagogie','rapport',2);
['admin','super','accountant'].forEach(r=>navAdd(r,'Finances','couleurs',1));
['admin','super'].forEach(r=>NAV[r].splice(NAV[r].findIndex(g=>g[0]==='Finances'),0,['Entrées',[['controle',...IT.controle],['passages',...IT.passages]]]));
NAV.fadmin = [g('Pilotage','dash','journal'),g('Finances','fin','frais','mensuel'),g('Supervision','eleves')];
navAdd('fadmin','Finances','couleurs',1);
NAV.gate = [['Entrées',[['controle',...IT.controle],['passages',...IT.passages]]]];
RG[0][1].push('super','fadmin','gate');
$('#demoRoles').innerHTML=RG.map(([,ks])=>ks.map(k=>`<button data-r="${k}">${ROLES[k].label}</button>`).join('')).join('<i></i>');
$('#demoSel').innerHTML=RG.map(([l,ks])=>`<optgroup label="${l}">${ks.map(k=>`<option value="${k}">${ROLES[k].label}</option>`).join('')}</optgroup>`).join('');
PICK[0][2]='Super administrateur, direction, administrateurs, secrétariat, comptabilité, caisse, accueil';
PICK[0][3].unshift('super'); PICK[0][3].push('fadmin','gate'); drawPick();

/* One person, several roles: the gate agent is also a parent and switches between the two spaces. */
const SPACES = [['gate','Accueil'],['parent','Parent']];
const spaceSwitch = () => `<div class="spaces"><small>Mes espaces</small>${SPACES.map(([r,l])=>`<button class="${role===r?'on':''}" data-act="space" data-r="${r}">${l}</button>`).join('')}</div>`;
function drawSpaces(){ $$('.spaces').forEach(e=>e.remove());
  if(role==='gate') $('#sbCtx').insertAdjacentHTML('beforeend',spaceSwitch());
  if(role==='parent'&&ui.via==='gate') $('#family .f-bar').insertAdjacentHTML('afterend',spaceSwitch()); }
const _setRole = setRole; setRole = function(r,go=true){ _setRole(r,go); drawSpaces(); };
const _paint = paint; paint = function(){ _paint(); drawSpaces(); };
const _enter = enter; enter = function(r){ ui.via=null; _enter(r); };

/* ---------------- views: group ---------------- */
const campusFig = k => { const L=STU.filter(s=>campusOf(s)===k), col={ok:0,warn:0,bad:0}; L.forEach(s=>col[standing(s)[0]]++);
  return {L,col,cls:CLS.filter(c=>c.campus===k).length,got:L.reduce((t,s)=>t+paid(s),0),od:L.reduce((t,s)=>t+overdue(s),0),att:attRate(k)}; };
A.groupe = () => { const R=Object.keys(CAMPUS).map(k=>[k,campusFig(k)]), n=R.reduce((t,[,f])=>t+f.L.length,0), red=R.reduce((t,[,f])=>t+f.col.bad,0), yel=R.reduce((t,[,f])=>t+f.col.warn,0);
  return `${head('Super administrateur','Vue du groupe')}
<p class="muted" style="max-width:760px;margin:-4px 0 16px">Tous les établissements du groupe, côte à côte : le super administrateur n’est rattaché à aucun et ouvre celui qu’il veut. Les montants restent dans la monnaie de chaque établissement.</p>
<section class="panel strip rise">${fig('Établissements',R.length,0,'',`${Object.values(CAMPUS).filter(c=>c.pays==='Togo').length} au Togo, 1 au Burundi`)}${fig('Apprenants',n,0,'','tous campus')}${fig('En jaune',yel,0,'',`échéance dans les ${FS().warn} jours`)}${fig('En rouge',red,0,'','frais en retard')}</section>
${panel('Établissements','Cliquez pour ouvrir',table(['Établissement','>Apprenants','>Classes','>Présence','>Encaissé','>En retard','Couleurs'],R.map(([k,f])=>`<tr class="click" data-act="campus" data-k="${k}"><td>${person(CAMPUS[k].n,CAMPUS[k].v,k.length)}</td><td class="right num">${fmt(f.L.length)}</td><td class="right num">${f.cls}</td><td class="right num">${f.att==null?'—':dec(f.att,1)+' %'}</td><td class="right num">${cash(f.got,k)}</td><td class="right num">${cash(f.od,k)}</td><td><span class="cbar">${['ok','warn','bad'].map(c=>`<i class="fd-${c}" style="flex:${f.col[c]||.001}" title="${f.col[c]}"></i>`).join('')}</span><small class="muted">${f.col.ok} · ${f.col.warn} · ${f.col.bad}</small></td></tr>`)))}`; };

/* ---------------- views: administrators ---------------- */
const DOMAINS = [['ADMINISTRATION','Administration','Établissement, classes, salles, personnel, comptes et rôles'],['ENROLMENT','Scolarité','Élèves, admissions, présences, données personnelles'],
  ['ACADEMICS','Pédagogie','Programmes, emplois du temps, notes, bulletins, université'],['FINANCE','Finances','Frais, caisse, bordereaux, relevés bancaires, rapports'],
  ['ACCESS','Badges et entrées','Badges, scanners, contrôle et journal des entrées'],['SUPERVISION','Supervision (lecture seule)','Tout consulter sans rien modifier, et le journal']];
const domL = k => DOMAINS.find(d=>d[0]===k)[1];
A.admins = () => `${head('Groupe','Administrateurs',btn('Nommer un administrateur','btn-ink',act('newAdmin'),'plus'))}
<p class="muted" style="max-width:780px;margin:-4px 0 16px">Un <b>super administrateur</b> n’est rattaché à aucun établissement : il les voit tous, avec tous les droits. Il crée les établissements, active les modules et nomme les administrateurs. Un <b>administrateur</b> est rattaché à un ou plusieurs <b>établissements</b> et n’agit que là, dans ses <b>domaines</b>. Il ne peut ni se donner un rôle, ni donner un rôle plus large que ses droits, ni modifier un autre compte d’administration.</p>
${panel('Super administrateurs','2',table(['Personne','Contact','Dernière connexion'],[['R. Agbodjan','admin@nanya.tg','vous'],['A. Dogbé','direction@nanya.tg','Directrice générale']].map(([n,m,x],i)=>`<tr><td>${person(n,x,i+3)}</td><td>${m}</td><td>${i?dm(S.now-864e5)+' 17:42':hm(S.now)}</td></tr>`)))}
${panel('Administrateurs',String(S.admins.length),table(['Personne','Domaines','Établissements',''],S.admins.map(a=>`<tr><td>${person(a.n,a.note,a.id+5)}</td><td><div class="chips">${a.d.map(d=>`<span class="chip">${domL(d)}</span>`).join('')}</div></td><td>${a.c.map(k=>CAMPUS[k].s).join(', ')}</td><td class="right">${btn('Retirer','btn-text',act('rmAdmin',`data-id="${a.id}"`))}</td></tr>`),'Aucun administrateur.'))}
${panel('Domaines d’un administrateur','',`<dl class="dl" style="grid-template-columns:repeat(3,1fr)">${DOMAINS.map(([,l,d])=>`<div><dt>${l}</dt><dd style="font-size:14px">${d}</dd></div>`).join('')}</dl>`)}`;

/* ---------------- views: fee colours ---------------- */
A.couleurs = () => { const L=studs(), col={ok:[],warn:[],bad:[]}; L.forEach(s=>col[standing(s)[0]].push(s)); const f=FS();
  const list = k => table(['Apprenant','Classe','Situation','>Dû'],col[k].slice(0,8).map(s=>`<tr class="click" data-st="${s.id}"><td>${person(s.n,s.m,s.id)}</td><td>${C_(s).n}</td><td>${st(...payState(s))}</td><td class="right num">${cash(overdue(s)||nextDue(s)?.[2]||0,campusOf(s))}</td></tr>`),'Personne.');
  return `${head('Finances · '+campusLabel(),'Couleurs des frais',btn('Prévenir les familles en jaune et en rouge','btn-ink',act('remindCol'),'msg'))}
<section class="panel strip rise">${fig('Vert',col.ok.length,0,'','à jour')}${fig('Jaune',col.warn.length,0,'',`échéance dans les ${f.warn} jours`)}${fig('Rouge',col.bad.length,0,'',f.grace?`en retard de plus de ${f.grace} jours`:'échéance dépassée')}</section>
<div class="cols c-11">${panel('Règles','Pour tout l’établissement',`<div class="rules">
  <div><span>${dot('warn')}<b>Jaune</b> quand une échéance arrive dans</span>${seg('fsWarn',[7,15,30,45].map(v=>[v,v+' j']),f.warn)}</div>
  <div><span>${dot('bad')}<b>Rouge</b> après l’échéance, avec un délai de grâce de</span>${seg('fsGrace',[0,7,15].map(v=>[v,v+' j']),f.grace)}</div>
  <div><span>${dot('bad')}Refuser l’entrée aux élèves en rouge</span>${seg('fsBlock',[[true,'Oui'],[false,'Non']],f.block)}</div>
  <p class="muted" style="margin:6px 0 0">Une remise ou un échéancier accordé par la comptabilité repasse l’élève en vert.</p></div>`)}
 ${panel(`${dot('bad')} En rouge`,`${col.bad.length}`,list('bad'),'','')}</div>
${panel(`${dot('warn')} En jaune`,`${col.warn.length}`,list('warn'),'','')}`; };

/* ---------------- views: entry control and badges ---------------- */
const badgeOf = s => 'NY'+String(hash('badge'+s.m)%1e8).padStart(8,'0');
const gateKids = () => STU.filter(s=>campusOf(s)==='tokoin'&&C_(s).cycle!=='Préscolaire');
const verdict = s => { const [k,l]=standing(s); return k==='bad'&&FS().block?['bad','Accès refusé','Frais en retard : orienter vers la comptabilité.']:k==='bad'?['warn','Entrée autorisée','Frais en retard, signalés à la comptabilité.']:k==='warn'?['warn','Entrée autorisée',`Rappel aux parents : ${l.toLowerCase()}.`]:['ok','Entrée autorisée','Frais à jour.']; };
A.controle = () => { const last=S.pass[0], s=last&&STU[last.sid], v=s&&verdict(s);
  return `${head('Groupe Scolaire Nanya — Tokoin','Contrôle à l’entrée')}
<div class="cols c-11"><section class="panel scan"><header><h3>Scanner une carte</h3><small>Ou saisir le matricule</small></header><div class="pb">
  <form class="scanf" data-form="scan"><input name="code" placeholder="Code du badge ou matricule" autocomplete="off">${btn('Valider','btn-ink','type="submit"')}</form>
  <p class="muted" style="margin:12px 0 8px">Démonstration : présentez une carte d’exemple.</p>
  <div style="display:flex;gap:8px;flex-wrap:wrap">${[AKO,YAO,who('Kossi Agbéko'),AFI].filter(Boolean).map(k=>btn(k.n,'btn-line',act('scan',`data-id="${k.id}"`))).join('')}${btn('Carte au hasard','btn-line',act('scan'),'redo')}</div></div></section>
 ${s?`<section class="panel verdict is-${v[0]}"><div class="vd-who">${av(s.n,s.id,'width:64px;height:64px;font-size:22px')}<div><h3>${s.n}</h3><small>${C_(s).n} · <span class="mono">${s.m}</span></small></div></div><p class="vd-big">${v[1]}</p><p>${v[2]}</p><p class="muted">${dot(standing(s)[0])}${colourOf(s)} · ${hm(last.t)}</p></section>`
   :panel('En attente','',`<p class="muted">Le résultat du scan s’affiche ici : vert, jaune ou rouge.</p>`)}</div>
${panel('Derniers passages',`${S.pass.length}`,passRows(S.pass.slice(0,8)))}`; };
const passRows = L => table(['Heure','Élève','Classe','Résultat'],L.map(p=>{ const s=STU[p.sid]; return `<tr><td class="num">${dKey(p.t)===today()?hm(p.t):dm(p.t)}</td><td>${person(s.n,s.m,s.id)}</td><td>${C_(s).n}</td><td>${st(p.k,p.res)}</td></tr>`; }),'Aucun passage aujourd’hui.');
A.passages = () => `${head('Entrées','Journal des passages',btn('Imprimer des cartes','btn-line',act('cards'),'print'))}
<p class="muted" style="max-width:760px;margin:-4px 0 16px">Chaque élève a une carte avec un code QR. Elle se scanne à l’accueil sur un téléphone, ou sur un lecteur fixe à l’entrée. Le module Badges s’active établissement par établissement.</p>
${panel('Passages',`${S.pass.length} enregistré(s)`,passRows(S.pass.slice(0,40)))}`;
function scan(sid){ const s=STU[sid], v=verdict(s); S.pass.unshift({t:S.now,sid,k:v[0],res:v[1]}); S.pass.length=Math.min(S.pass.length,120);
  if(v[0]==='bad') log('Entrée refusée',`${s.n} · frais en retard`,['admin','super','accountant'],'passages','Accueil'); save(); }

/* ---------------- views: end-of-year exam report ---------------- */
const LEVELS = {Collège:['6ème','5ème','4ème','3ème'],Lycée:['Seconde','1ère','Terminale']};
ui.rk ??= 'tokoin'; ui.rcy ??= 'Collège'; ui.rlv ??= '6ème';
const levelKids = (k,lv) => STU.filter(s=>campusOf(s)===k&&C_(s).n.split(' ')[0]===lv&&!s.nw);
const rep = s => { const r=rh('eoy'+s.m); return r<.015?'ab':r<.045?'abs':'cp'; };   // abandon, absent, composed
function reportRows(k,cy){ return LEVELS[cy].map(lv=>{ const L=levelKids(k,lv); if(!L.length) return null; const n=(f,g)=>L.filter(s=>(!g||s.g===g)&&f(s)).length;
  const cnt=f=>[n(f,'M'),n(f,'F'),n(f)], ins=cnt(()=>1), ab=cnt(s=>rep(s)==='ab'), cp=cnt(s=>rep(s)==='cp'), ad=cnt(s=>rep(s)==='cp'&&avgGen(s,false)>=10);
  return {lv,ins,abs:ins.map((v,i)=>v-ab[i]-cp[i]),ab,cp,ad}; }).filter(Boolean); }
A.rapport = () => { const k=ui.rk, cy=CAMPUS[k]&&LEVELS[ui.rcy]?ui.rcy:'Collège', rows=reportRows(k,cy), tot=['ins','abs','ab','cp','ad'].reduce((o,x)=>(o[x]=[0,1,2].map(i=>rows.reduce((t,r)=>t+r[x][i],0)),o),{lv:'TOTAL'});
  const pct=(a,b)=>b?dec(100*a/b,1)+' %':'—', g3=v=>v.map(x=>`<td class="center num">${x}</td>`).join('');
  const lv=LEVELS[cy].includes(ui.rlv)?ui.rlv:rows[0]?.lv, SJ=SUBJ[cy], cp=levelKids(k,lv).filter(s=>rep(s)==='cp');
  const four=SJ.map(([sj])=>{ const v=cp.map(s=>avgSubj(s,sj,false)).filter(x=>x!=null); const b=[[0,6],[6,10],[10,15],[15,20.01]].map(([a,z])=>v.filter(x=>x>=a&&x<z).length);
    return `<tr><td>${sj}</td><td class="center num">${v.length?dec(Math.min(...v)):'—'}</td><td class="center num">${v.length?dec(Math.max(...v)):'—'}</td><td class="center num">${v.length?dec(v.reduce((a,b)=>a+b,0)/v.length):'—'}</td>${b.map(x=>`<td class="center num">${x}</td>`).join('')}</tr>`; });
  return `${head('Pédagogie · année 2026 – 2027','Rapport de fin d’année',btn('Télécharger (Excel)','btn-ink',act('repXls'),'dl'))}
<p class="muted" style="max-width:780px;margin:-4px 0 16px">Le rapport demandé par l’inspection, au format du modèle : effectifs, absents, abandons, élèves ayant composé, admis et pourcentages par niveau, garçons et filles ; puis la fourchette des notes par matière.</p>
<section class="panel"><header class="wrap">${seg('rk',[['tokoin','Tokoin'],['agoe','Agoè']],k)}${seg('rcy',(k==='agoe'?['Collège']:['Collège','Lycée']).map(c=>[c,c]),cy)}</header>
<div class="tbl-wrap"><table class="rep"><thead><tr><th rowspan="2">Niveau</th><th colspan="3" class="center">Inscrits</th><th colspan="3" class="center">Absents</th><th colspan="3" class="center">Abandons</th><th colspan="3" class="center">Ont composé</th><th colspan="3" class="center">Admis</th><th colspan="3" class="center">% d’admis</th></tr>
<tr>${Array(6).fill('<th class="center">G</th><th class="center">F</th><th class="center">T</th>').join('')}</tr></thead>
<tbody>${[...rows,tot].map(r=>`<tr class="${r.lv==='TOTAL'?'tot':''}"><td><b>${r.lv}</b></td>${g3(r.ins)}${g3(r.abs)}${g3(r.ab)}${g3(r.cp)}${g3(r.ad)}${[0,1,2].map(i=>`<td class="center num">${pct(r.ad[i],r.cp[i])}</td>`).join('')}</tr>`).join('')}</tbody></table></div></section>
<section class="panel" style="margin-top:14px"><header class="wrap"><h3>Fourchette des notes</h3>${seg('rlv',rows.map(r=>[r.lv,r.lv]),lv)}</header>
${table(['Matière','Note la plus basse','La plus haute','Moyenne','0 à 6','6 à 10','10 à 15','15 à 20'],four)}</section>`; };
// seg() writes ui[id] then refresh(): the fee rules are stored in S.fs through these properties.
['fsWarn','fsGrace','fsBlock'].forEach(k=>Object.defineProperty(ui,k,{get:()=>({fsWarn:FS().warn,fsGrace:FS().grace,fsBlock:FS().block})[k],
  set:v=>{ const f=FS(); if(k==='fsWarn') f.warn=+v; if(k==='fsGrace') f.grace=+v; if(k==='fsBlock') f.block=v===true||v==='true'; log('Règles des couleurs modifiées',`Jaune ${f.warn} j · grâce ${f.grace} j · entrée ${f.block?'refusée':'autorisée'} en rouge`,['admin','super'],'couleurs',ROLES[role].label); save(); }}));

/* ---------------- family side ---------------- */
const de = n => (/^[AEIOUYÉÈaeiouy]/.test(n)?'d’':'de ')+n;
const feeBanner = s => { const [k,l,f]=standing(s), n=f1(s.n);
  return `<section class="panel fee-b is-${k}">${dot(k)}<div><p>${k==='ok'?`Frais ${de(n)} à jour`:k==='warn'?`${f[0]} ${de(n)} : ${l.toLowerCase()}`:`${f[0]} ${de(n)} en retard`}</p><small>${k==='ok'?'Merci. Aucune échéance proche.':k==='warn'?'Pensez à payer avant la date pour rester au vert.':FS().block?'L’entrée peut être refusée tant que ce n’est pas réglé.':'Merci de régulariser auprès de la comptabilité.'}</small></div>${k!=='ok'&&!isUni(s)?`<button class="btn btn-ink" data-mm>Payer</button>`:''}</section>`; };
const _pa=F.parent.accueil; F.parent.accueil=()=>_pa().replace('</h1>','</h1>'+feeBanner(KIDS[kidI]).replace('<section','<section style="margin-bottom:14px"'));
const _pp=F.parent.paiements; F.parent.paiements=()=>_pp().replace('<section class="panel trio"',feeBanner(KIDS[kidI]).replace('<section','<section style="margin-top:18px"')+'<section class="panel trio"');
const _up=F.univ.paiements; F.univ.paiements=()=>{ const s=ANGE, due=Math.min(balance(s),overdue(s)||(nextDue(s)?.[2]||0));
  return _up().replace('<section class="panel trio"',`${feeBanner(s)}${due?`<section class="panel pay" style="margin:14px 0"><div><p>Payer en ligne</p><p class="amt">${cash(due,'buj')}</p><p class="muted">iHela ou Lumicash : le reçu arrive tout de suite, sans bordereau.</p></div><button class="btn btn-ink btn-lg" data-act="biPay" data-amt="${due}">${ic('money')}Payer en ligne</button></section>`:''}<section class="panel trio"`); };

/* ---------------- actions ---------------- */
Object.assign(ACT,{
  space(e){ ui.via='gate'; closeAll(); setRole(e.r); },
  scan(e){ const L=gateKids(); scan(e.id!=null?+e.id:some(L).id); refresh(); },
  cards(){ const L=CL_OF(AMZ[0]).slice(0,6); sheet(`<div class="bulletin"><div class="bl-h"><div><p class="serif" style="font-size:20px">Cartes d’élève</p><small>${CLS[AMZ[0]].n} · format carte bancaire, à imprimer sur papier épais ou PVC</small></div></div><div class="idcs">${L.map(s=>`<div class="idc"><div class="idc-h"><img src="img/brand/nece-on-light.png" width="26" alt=""><b>Groupe Scolaire Nanya</b></div><div class="idc-b">${av(s.n,s.id,'width:54px;height:54px;font-size:18px;border-radius:8px')}<div><b>${s.n}</b><small>${C_(s).n}</small><small class="mono">${s.m}</small></div><div class="qr" style="width:46px;height:46px"></div></div><small class="mono idc-f">${badgeOf(s)} · 2026 – 2027</small></div>`).join('')}</div><div class="no-print" style="display:flex;gap:8px;margin-top:20px">${btn('Imprimer','btn-ink','onclick="print()"','print')}${btn('Fermer','btn-line','data-close')}</div></div>`,false); },
  remindCol(){ const L=studs().filter(s=>standing(s)[0]!=='ok'); sms(`${L.length} familles en jaune ou en rouge`,'NANYA : une échéance de scolarité arrive ou est dépassée. Merci de régler pour rester au vert.'); log('Rappels envoyés',`${L.length} familles en jaune ou en rouge`,['admin','super','accountant'],'couleurs',ROLES[role].label); refresh(); toast(`${L.length} SMS de rappel envoyés`); },
  newAdmin(){ form('admin','Nommer un administrateur',fld('Nom complet','<input name="n" required>')+fld('E-mail','<input name="m" type="email" required placeholder="prenom.nom@nanya.tg">')
    +`<div class="field"><label>Domaines</label><div class="chk-grid">${DOMAINS.map(([k,l,d])=>`<label><input type="checkbox" name="d_${k}"> <span><b>${l}</b><small>${d}</small></span></label>`).join('')}</div></div>`
    +`<div class="field"><label>Établissements de rattachement</label><div class="chk-grid">${Object.entries(CAMPUS).map(([k,c])=>`<label><input type="checkbox" name="c_${k}"> <span><b>${c.n}</b><small>${c.v}</small></span></label>`).join('')}</div></div>`
    +fld('Note (fonction)','<input name="note" placeholder="Ex. : scolarité du campus de Kara">'),'Nommer'); },
  rmAdmin(e){ const a=S.admins.find(x=>x.id===+e.id); if(!confirm(`Retirer ${a.n} des administrateurs ?`)) return; S.admins=S.admins.filter(x=>x!==a); log('Administrateur retiré',a.n,['super'],'admins','Super administrateur'); save(); refresh(); toast('Administrateur retiré'); },
  repXls(){ const k=ui.rk, rows=reportRows(k,LEVELS[ui.rcy]?ui.rcy:'Collège'); csv(`rapport-fin-annee-${k}.csv`,['Niveau','Inscrits G','F','T','Absents G','F','T','Abandons G','F','T','Composé G','F','T','Admis G','F','T'],rows.map(r=>[r.lv,...r.ins,...r.abs,...r.ab,...r.cp,...r.ad])); toast('Dans l’application, le fichier Excel reprend le modèle de l’inspection, formules comprises'); },
  biPay(e){ const amt=+e.amt; sheet(`<div class="paysheet" id="payBody"><div style="display:flex;justify-content:space-between;align-items:flex-start"><div><p class="kick">Scolarité · Université Nanya</p><h3>${cash(amt,'buj')}</h3></div><button class="ibtn" data-close>${ic('x')}</button></div><p>Payer avec :</p><button class="opt on" data-op="iHela"><span class="lg">iH</span><span><b>iHela</b><small class="muted"> compte iHela ou banque partenaire</small></span></button><button class="opt" data-op="Lumicash"><span class="lg">LC</span><span><b>Lumicash</b><small class="muted"> validation par *163#</small></span></button><button class="btn btn-ink btn-lg" data-act="biOk" data-amt="${amt}">Confirmer le paiement</button><p class="muted" style="font-size:13px">Démonstration : aucun paiement réel n’est effectué.</p></div>`); },
  biOk(e){ const amt=+e.amt, op=$('[data-op].on')?.dataset.op||'iHela'; $('#payBody').innerHTML=`<div class="wait center"><svg viewBox="0 0 90 90"><circle cx="45" cy="45" r="36" fill="none" stroke="#ede9e1" stroke-width="4"/><circle class="spin" cx="45" cy="45" r="36" fill="none" stroke="#6f90b3" stroke-width="4" stroke-linecap="round" stroke-dasharray="50 400"/></svg><h3 class="serif" style="font-weight:400;font-size:24px">${op==='iHela'?'Confirmez sur la page iHela':'Validez avec *163# sur votre téléphone'}</h3></div>`;
    setTimeout(()=>{ const p=doPay(ANGE.id,amt,op,'En ligne'), b=$('#payBody'); refresh(); if(b) b.innerHTML=`<div class="wait center"><svg viewBox="0 0 90 90"><circle class="ln" pathLength="1" cx="45" cy="45" r="36" stroke="#a7bfa3" stroke-width="3"/><path class="ln" pathLength="1" d="M29 46l11 11 22-24" stroke="#4f7d5c" stroke-width="4" stroke-linecap="round" style="--d:.4s"/></svg><h3 class="serif" style="font-weight:400;font-size:24px">Paiement confirmé par ${op}</h3><p class="muted">Reçu ${p.ref}. Le statut vient de ${op}, pas du téléphone : rien à vérifier à la banque.</p>${btn('Voir le reçu','btn-line',act('receipt',`data-id="${p.id}"`))}</div>`; },1800); },
});
Object.assign(FORM,{
  scan(d){ const c=String(d.code||'').trim().toUpperCase(); const s=STU.find(x=>badgeOf(x)===c||x.m===c); if(!s) return toast('Carte inconnue : vérifiez le code'); if(campusOf(s)!=='tokoin') return toast('Cette carte est d’un autre établissement'); scan(s.id); refresh(); },
  admin(d){ const dm_=DOMAINS.map(x=>x[0]).filter(k=>d['d_'+k]), cs=Object.keys(CAMPUS).filter(k=>d['c_'+k]);
    if(!dm_.length) return err('Choisissez au moins un domaine.'); if(!cs.length) return err('Choisissez au moins un établissement.');
    S.admins.push({id:uid(),n:d.n.trim(),d:dm_,c:cs,note:d.note||''}); log('Administrateur nommé',`${d.n} · ${dm_.map(domL).join(', ')}`,['super'],'admins','Super administrateur'); save(); closeAll(); refresh(); toast('Administrateur nommé : mot de passe provisoire envoyé'); },
});

/* ---------------- screens per role ---------------- */
VIEWS.super = sub(NAV.super.flatMap(x=>x[1].map(i=>i[0])).filter(k=>A[k])); VIEWS.super.modules=modulesView;
VIEWS.fadmin = sub(NAV.fadmin.flatMap(x=>x[1].map(i=>i[0])));
VIEWS.gate = {controle:A.controle,passages:A.passages};
['admin','accountant'].forEach(r=>NAV[r].flatMap(x=>x[1]).forEach(([k])=>{ if(A[k]) VIEWS[r][k]=A[k]; }));
NAV.super.find(g=>g[0]==='Réglages')[1].some(i=>i[0]==='modules')||NAV.super.find(g=>g[0]==='Réglages')[1].push(['modules',...IT.modules]);

/* ---------------- guided tours ---------------- */
TOURS.splice(TOURS.length-1,0,
 {t:'Les couleurs des frais',d:'Vert, jaune, rouge : de la règle à la porte de l’école.',s:[
  {r:'accountant',go:'couleurs',at:'.strip',t:'Chaque élève a une couleur',d:'Vert : à jour. Jaune : une échéance arrive. Rouge : une échéance est dépassée. Le calcul est fait chaque jour.'},
  {r:'accountant',go:'couleurs',at:'.rules',t:'L’établissement fixe ses règles',d:'Combien de jours avant l’échéance on passe au jaune, le délai de grâce, et si le rouge bloque l’entrée.'},
  {r:'gate',go:'controle',at:'.scan',t:'À l’entrée, on scanne la carte',d:'Yao Kpodar présente sa carte d’élève.',b:'Scanner sa carte',do:()=>{ scan(YAO.id); refresh(); }},
  {r:'gate',go:'controle',at:'.verdict',t:'Accès refusé',d:'Ses frais sont en retard : l’agent l’oriente vers la comptabilité. Le passage est inscrit au journal.'},
  {r:'parent',go:'accueil',pre:()=>{ kidI=0; ui.via='gate'; },at:'.fee-b',t:'Une personne, deux rôles',d:'L’agent d’accueil est aussi parent : il passe de son espace Accueil à son espace Parent, où il voit la couleur des frais de ses enfants.'}]},
 {t:'Administrateurs et vue du groupe',d:'Le super administrateur voit tout le groupe ; un administrateur, son établissement.',s:[
  {r:'super',go:'groupe',at:'.panel table',t:'Le super administrateur voit tout',d:'Il n’est rattaché à aucun établissement : il les a tous côte à côte, chacun dans sa monnaie, et ouvre celui qu’il veut.'},
  {r:'super',go:'admins',at:'.panel table',t:'Il nomme les administrateurs',d:'Yawa Kpodar gère les finances de Tokoin ; Edem Lawson, la scolarité des deux campus de Lomé.'},
  {r:'fadmin',go:'fin',at:'.panel table',t:'L’administratrice reste dans son établissement',d:'Rattachée à Tokoin, elle n’a ni la vue du groupe, ni le choix d’un autre établissement.'},
  {r:'fadmin',go:'couleurs',at:'.strip',t:'Ses domaines, rien de plus',d:'Finances et consultation : elle ne peut ni inscrire un élève, ni se donner un autre rôle.'},
  {r:'admin',go:'rapport',at:'.rep',t:'Le rapport de fin d’année',d:'Pour l’inspection : effectifs, absents, abandons, admis et pourcentages, garçons et filles, puis la fourchette des notes. Il se télécharge en Excel.'}]},
 {t:'Payer en ligne au Burundi',d:'Un étudiant paie par iHela ou Lumicash, sans bordereau.',s:[
  {r:'univ',go:'paiements',at:'.pay',t:'Ange voit ce qu’elle doit',d:'Sa scolarité est en rouge. Elle peut payer en ligne au lieu d’aller à la banque.',b:'Payer en ligne',do:()=>{ const b=$('[data-act="biPay"]'); if(b) ACT.biPay({...b.dataset}); }},
  {r:'accountant',go:'fin',at:'.panel table',t:'La comptabilité le voit',d:'Le paiement arrive avec son reçu. Rien à rapprocher : le statut vient du prestataire.'}]});

/* ---------------- modules: badges ---------------- */
MODULES.push(['ACCESS','Badges et contrôle d’accès','Cartes à QR code, contrôle à l’entrée, scanners fixes']); NEEDS.ACCESS=['SCHOOL'];
if(!MODS.tokoin.includes('ACCESS')&&!localStorage.getItem(MK+'-access')){ MODS.tokoin.push('ACCESS'); msave(); try{ localStorage.setItem(MK+'-access','1'); }catch{} }
