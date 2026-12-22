/* Roles, routing, windows, actions, live activity and guided tours. */
'use strict';
/* ---------------- roles ---------------- */
const ROLES = {
  admin:{label:'Direction',shell:'app',name:'A. Dogbé',sub:'Directrice générale',home:'dash',id:'direction@nanya.tg',campus:'all',can:['adm','pay','fin']},
  secretary:{label:'Secrétariat',shell:'app',name:'M. Akakpo',sub:'Secrétaire',home:'cours',id:'secretariat@nanya.tg',campus:'all',can:['adm']},
  accountant:{label:'Comptabilité',shell:'app',name:'J. Nahimana',sub:'Comptable',home:'fin',id:'comptabilite@nanya.tg',campus:'all',can:['pay','fin']},
  cashier:{label:'Caisse',shell:'app',name:'C. Irakoze',sub:'Caisse — Bujumbura',home:'slips',id:'caisse@nanya.bi',campus:'buj',can:['pay'],lock:true},
  teacher:{label:'Enseignant',shell:'app',name:'K. Amouzou',sub:'Mathématiques',home:'jour',id:'k.amouzou@nanya.tg',campus:'tokoin',can:[],lock:true},
  parent:{label:'Parent',shell:'family',name:'K. Mensah',sub:'Parent de 2 enfants',home:'accueil',id:'+228 90 12 34 56',space:'Espace parent'},
  primaire:{label:'Primaire',shell:'family',name:'Ama',sub:'CM2',home:'accueil',id:AMA.m,space:'Mon cartable'},
  lycee:{label:'Lycée',shell:'family',name:'Afi Dogbé',sub:'1ère C',home:'accueil',id:AFI.m,space:'Espace élève'},
  univ:{label:'Étudiant',shell:'family',name:'Ange Niyonzima',sub:'L3 Droit',home:'accueil',id:ANGE.m,space:'Espace étudiant'},
};
let role='admin';
const can = x => (ROLES[role].can||[]).includes(x);
const IT={dash:['Vue d’ensemble','home'],etab:['Établissements','build'],journal:['Journal d’activité','clock'],eleves:['Élèves et étudiants','users'],admissions:['Admissions','inbox'],cours:['Cours du jour','clock'],presences:['Présences','roll'],edt:['Emplois du temps','cal'],notes:['Notes et bulletins','grade'],univ:['Jurys — université','grad'],staff:['Enseignants','staff'],fin:['Factures et paiements','money'],slips:['Bordereaux bancaires','slip'],releves:['Relevés bancaires','bank'],frais:['Grille des frais','doc'],mensuel:['État mensuel','chart'],filieres:['Facultés et filières','layers'],pieces:['Pièces à fournir','clip'],sms:['Messages envoyés','msg'],stats:['Documents et exports','dl']};
const g=(t,...k)=>[t,k.map(x=>[x,...IT[x]])];
const NAV={
  admin:[g('Pilotage','dash','etab','journal'),g('Apprenants','eleves','admissions'),g('Vie scolaire','cours','presences','sms'),g('Pédagogie','edt','notes','univ','staff'),g('Finances','fin','slips','releves','frais','mensuel'),g('Réglages','filieres','pieces','stats')],
  secretary:[g('Aujourd’hui','cours','presences'),g('Apprenants','eleves','admissions'),g('Pédagogie','edt','staff'),g('Communication','sms')],
  accountant:[g('Finances','fin','slips','releves','frais','mensuel'),g('Dossiers','eleves','stats')],
  cashier:[g('Caisse','slips','fin'),g('Dossiers','eleves')],
  teacher:[['Aujourd’hui',[['jour','Ma journée','home'],['appel','Faire l’appel','roll']]],['Mes classes',[['notes','Saisie des notes','grade'],['cahier','Cahier de texte','pen'],['edt','Emploi du temps','cal']]]],
};
const sub = keys => Object.fromEntries(keys.map(k=>[k,A[k]]));
const VIEWS={teacher:T,parent:F.parent,primaire:F.primaire,lycee:F.lycee,univ:F.univ};
['admin','secretary','accountant','cashier'].forEach(r=>VIEWS[r]=sub(NAV[r].flatMap(x=>x[1].map(i=>i[0]))));
const FTABS={parent:[['accueil','Accueil','home'],['resultats','Résultats','grade'],['paiements','Paiements','money']],primaire:[['jour','Ma journée','cal'],['devoirs','Mes devoirs','task'],['etoiles','Mes étoiles','star'],['res','Mes résultats','grade']],lycee:[['moy','Moyennes','chart'],['rendu','À rendre','task'],['sem','Semaine','cal']],univ:[['accueil','Mon semestre','grad'],['paiements','Scolarité','money'],['docs','Documents','doc']]};
const badge = k => k==='slips'?S.slips.filter(q=>q.st==='wait').length:k==='admissions'?S.adm.filter(a=>a.step<4).length:0;
const curKey = () => { const k=location.hash.slice(1); return VIEWS[role][k]?k:ROLES[role].home; };

/* ---------------- routing ---------------- */
function setRole(r,go=true){ role=r; const R=ROLES[r]; document.body.className='r-'+(R.shell==='app'&&r!=='teacher'?'admin':r); if(R.campus) ui.campus=R.campus;
  $('#app').hidden=R.shell!=='app'; $('#family').hidden=R.shell!=='family';
  const me=`${av(R.name,2)}<div><b>${R.name}</b><small>${R.sub}</small></div>`; $('#meA').innerHTML=me; $('#meF').innerHTML=me;
  $('#sbCtx').innerHTML=R.lock?`<b>${CAMPUS[R.campus]?.n||''}</b>${CAMPUS[R.campus]?.v||''} · 2026 – 2027`:`<label>Établissement affiché</label>${sel('campus',[['all','Tous les établissements'],...Object.entries(CAMPUS).map(([k,c])=>[k,`${c.n} — ${c.s}`])],ui.campus)}`;
  $('#fSpace').textContent=R.space||''; $$('#demoRoles button').forEach(b=>b.classList.toggle('on',b.dataset.r===r)); $('#demoSel').value=r;
  if(go){ if(location.hash.slice(1)===R.home) route(); else location.hash=R.home; } bell(); }
function paint(){ const R=ROLES[role], k=curKey(), V=VIEWS[role];
  if(R.shell==='app'){ $('#nav').innerHTML=NAV[role].map(([t,items])=>`<div class="nav-g"><h6>${t}</h6>${items.map(([x,l,i])=>`<button class="nav-a ${x===k?'on':''}" data-go="${x}">${ic(i)}${l}${badge(x)?`<span class="cnt">${badge(x)}</span>`:''}</button>`).join('')}</div>`).join('');
    const v=$('#view'); v.innerHTML=`<div class="page">${V[k]()}</div>`; countUp(v); if(k==='eleves') drawStudents(); if(k==='notes'&&role==='teacher') drawTNotes(); }
  else { const cur=FTABS[role].some(t=>t[0]===k)?k:FTABS[role][0][0]; $('#fTabs').innerHTML=FTABS[role].map(([x,t])=>`<button class="f-tab ${x===cur?'on':''}" data-ftab="${x}">${t}</button>`).join(''); $('#fNav').innerHTML=FTABS[role].map(([x,t,i])=>`<button class="${x===cur?'on':''}" data-ftab="${x}">${ic(i)}${t}</button>`).join(''); const v=$('#fview'); v.innerHTML=V[k](); countUp(v); } }
function route(){ closeAll(); STILL=false; document.body.classList.remove('still'); paint(); window.scrollTo({top:0,behavior:'instant'}); }
/* Update the screen in place, without animation, unless the visitor is in the middle of something. */
const busy = () => { const a=document.activeElement; return $('#drawer').classList.contains('on')||$('#modal').classList.contains('on')||(a&&a.matches('#view input,#view textarea,#view select,#fview input'))||ui.roll?.dirty&&['presences','appel'].includes(curKey()); };
function refresh(){ STILL=true; document.body.classList.add('still'); const y=scrollY; paint(); window.scrollTo({top:y,behavior:'instant'}); STILL=false; bell(); clock(); }
const softRefresh = () => { if(!busy()&&$('#login').classList.contains('hide')) refresh(); else { bell(); clock(); } };
window.addEventListener('hashchange',()=>{ if($('#login').classList.contains('hide')) route(); });
window.addEventListener('storage',e=>{ if(e.key===KEY&&!e.newValue) location.reload(); });
function go(k){ if(location.hash.slice(1)===k) route(); else location.hash=k; }
function openLayer(s){ $(s).classList.add('on'); $('#scrim').classList.add('on'); }
function closeAll(){ ['#drawer','#modal','#scrim','#notif','#side','#tours'].forEach(s=>$(s).classList.remove('on')); }
function sheet(html,small=true){ $('#drawer').classList.remove('on'); $('#sheet').className='sheet'+(small?' sm':''); $('#sheet').innerHTML=html; $('#sheet').scrollTop=0; openLayer('#modal'); $('#sheet').querySelector('input,select')?.focus({preventScroll:true}); }
const form = (name,title,body,ok='Enregistrer') => sheet(`<form class="paysheet" data-form="${name}"><div style="display:flex;justify-content:space-between;align-items:flex-start"><h3>${title}</h3><button type="button" class="ibtn" data-close>${ic('x')}</button></div>${body}<p class="err" id="fErr"></p>${btn(ok,'btn-ink btn-lg','type="submit"')}</form>`);
const fld = (l,inner) => `<div class="field"><label>${l}</label>${inner}</div>`;
const err = m => { const e=$('#fErr'); if(e) e.textContent=m; };
const stuInput = (list,sid) => `<input name="stu" list="stuList" required autocomplete="off" placeholder="Tapez un nom ou un matricule" value="${sid!=null?esc(STU[sid].n+' — '+STU[sid].m):''}"><datalist id="stuList">${list.slice(0,700).map(s=>`<option value="${esc(s.n+' — '+s.m)}">${C_(s).n}</option>`).join('')}</datalist>`;
const stuFrom = v => { const m=String(v).split('—').at(-1).trim(); return STU.find(s=>s.m===m)||STU.find(s=>s.n.toLowerCase()===String(v).trim().toLowerCase()); };

/* ---------------- printable documents ---------------- */
const paper = (title,campus,body) => `<div class="bulletin"><div class="bl-h"><div style="display:flex;gap:14px;align-items:center"><img src="img/brand/nece-on-light.png" width="46" alt=""><div><h2>${CAMPUS[campus].n}</h2><small>${CAMPUS[campus].v} · Année 2026 – 2027</small></div></div><div style="text-align:right"><p class="serif" style="font-size:20px">${title}</p><small>${dLong(S.now)}</small></div></div>${body}<div class="no-print" style="display:flex;gap:8px;margin-top:20px">${btn('Imprimer','btn-ink','onclick="print()"','print')}${btn('Fermer','btn-line','data-close')}</div></div>`;
function bulletin(id){ const s=STU[id], SJ=SUBJ[C_(s).cycle]; if(!SJ) return toast('Bulletin chiffré : collège et lycée seulement'); const m=avgGen(s), r=rankOf(s), app=m>=16?'Excellent trimestre. Félicitations du conseil.':m>=14?'Très bon travail. Tableau d’honneur.':m>=12?'Bon trimestre, continuez ainsi.':m>=10?'Résultats passables, des efforts sont attendus.':'Trimestre insuffisant. Avertissement pour le travail.';
  sheet(paper('Bulletin — Trimestre 1',campusOf(s),`<dl class="dl" style="grid-template-columns:repeat(4,1fr);margin-top:16px;border-top:0"><div><dt>Élève</dt><dd>${s.n}</dd></div><div><dt>Matricule</dt><dd class="mono">${s.m}</dd></div><div><dt>Classe</dt><dd>${C_(s).n}</dd></div><div><dt>Effectif</dt><dd>${r.n}</dd></div></dl><table><thead><tr><th>Matière</th><th class="center">Coef.</th><th class="center">Moyenne</th><th class="center">Points</th><th>Appréciation</th></tr></thead><tbody>${SJ.map(([j,c])=>{ const v=avgSubj(s,j)||0; return `<tr><td>${j}</td><td class="center">${c}</td><td class="center num">${dec(v)}</td><td class="center num">${dec(v*c)}</td><td class="muted">${v>=16?'Excellent':v>=14?'Très bien':v>=12?'Bien':v>=10?'Passable':'Insuffisant'}</td></tr>`; }).join('')}<tr><td colspan="2"><b>Moyenne générale</b></td><td class="center"><b class="num">${dec(m)}</b></td><td class="center">Rang ${r.r}</td><td class="muted">Classe : ${dec(r.avg)}</td></tr></tbody></table><div class="bl-f"><div style="max-width:340px"><p class="kick">Appréciation du conseil</p><p class="serif" style="font-size:19px;margin-top:6px;line-height:1.3">${app}</p></div><div class="qr"></div></div>`),false); }
function receipt(id){ const p=allPays().find(x=>x.id===id), s=STU[p.sid], k=campusOf(s); sheet(paper('Reçu de paiement',k,`<p class="serif" style="font-size:38px;margin:22px 0 4px">${cash(p.amt,k)}</p><p class="muted">Reçu n° <b class="mono">${p.ref}</b></p><dl class="dl" style="margin-top:16px"><div><dt>Apprenant</dt><dd>${s.n}</dd></div><div><dt>Matricule</dt><dd class="mono">${s.m}</dd></div><div><dt>Classe</dt><dd>${C_(s).n}</dd></div><div><dt>Date</dt><dd>${dMid(p.t)} · ${hm(p.t)}</dd></div><div><dt>Mode</dt><dd>${p.met}</dd></div><div><dt>Reste à payer</dt><dd class="num">${cash(balance(s),k)}</dd></div></dl><div class="bl-f"><span class="muted">Merci de conserver ce reçu.</span><div class="qr"></div></div>`),false); }
function cert(id){ const s=STU[id]; sheet(paper('Attestation de scolarité',campusOf(s),`<p class="serif" style="font-size:20px;line-height:1.6;margin:28px 0">La direction atteste que <b>${s.n}</b>, matricule <span class="mono">${s.m}</span>, est régulièrement inscrit(e) en <b>${C_(s).n}</b> pour l’année 2026 – 2027.</p><div class="bl-f"><span class="muted">Fait à ${CAMPUS[campusOf(s)].v.split(' — ')[0]}, le ${dMid(S.now)}.</span><div class="qr"></div></div>`),false); }
const safe = v => /^[=+\-@\t]/.test(String(v))?"'"+v:v;
function csv(name,heads,rows){ const t='﻿'+[heads,...rows].map(r=>r.map(v=>`"${String(safe(v??'')).replace(/"/g,'""')}"`).join(';')).join('\r\n'); const a=document.createElement('a'); a.href=URL.createObjectURL(new Blob([t],{type:'text/csv'})); a.download=name; a.click(); setTimeout(()=>URL.revokeObjectURL(a.href),2000); toast('Fichier téléchargé'); }

/* ---------------- forms ---------------- */
const payForm = sid => form('pay','Encaisser un paiement',fld('Apprenant',stuInput(studs(),sid))+fld('Montant',`<input name="amt" inputmode="numeric" required value="${sid!=null?(overdue(STU[sid])||balance(STU[sid])):''}">`)+fld('Mode',`<select name="met"><option>Espèces</option><option>T-Money</option><option>Flooz</option><option>Lumicash</option><option>Virement</option><option>Chèque</option></select>`),'Encaisser et créer le reçu');
const slipForm = (v={}) => form('slip','Enregistrer un bordereau',`<p class="muted">Il sera « à vérifier » jusqu’au relevé de la banque.</p>`+fld('Étudiant',stuInput(STU.filter(isUni),v.sid))+fld('Banque',`<select name="bank">${BANKS.map(b=>`<option ${b===v.bank?'selected':''}>${b}</option>`).join('')}</select>`)+fld('Numéro du bordereau',`<input name="ref" required placeholder="BV-2026-20118" value="${esc(v.ref||'')}">`)+fld('Montant (BIF)',`<input name="amt" inputmode="numeric" required value="${v.amt||''}">`)+(v.truth?`<input type="hidden" name="truth" value="${v.truth}">`:''));
const num = v => parseInt(String(v).replace(/\D/g,''),10)||0;
const FORM = {
  pay(d){ const s=stuFrom(d.stu), n=num(d.amt); if(!s) return err('Choisissez un apprenant dans la liste.'); if(n<=0) return err('Montant invalide.'); if(n>balance(s)) return err(`Le reste à payer est de ${cash(balance(s),campusOf(s))}.`); const p=doPay(s.id,n,d.met,ROLES[role].label); refresh(); receipt(p.id); },
  slip(d){ const s=stuFrom(d.stu), n=num(d.amt); if(!s||!isUni(s)) return err('Choisissez un étudiant dans la liste.'); if(n<=0) return err('Montant invalide.'); if(!slipKey(d.ref)) return err('Numéro invalide.'); if(n>balance(s)) return err(`Le reste à payer est de ${cash(balance(s),'buj')}.`); const r=addSlip({sid:s.id,bank:d.bank,ref:d.ref.trim(),amt:n,truth:d.truth},ROLES[role].label); if(r.err) return err(r.err); ui.slip='wait'; closeAll(); refresh(); toast('Bordereau enregistré — à vérifier'); },
  reject(d){ const q=S.slips.find(x=>x.id===+d.id); q.st='no'; q.issue=d.why; log('Bordereau rejeté',`${STU[q.sid].n} · ${d.why}`,['admin','cashier'],'slips','Comptabilité'); sms(contactOf(STU[q.sid]),`NANYA : votre bordereau ${q.ref} a été rejeté. Motif : ${d.why}. Passez à la caisse.`); closeAll(); refresh(); toast('Bordereau rejeté, étudiant prévenu'); },
  assign(d){ const s=stuFrom(d.stu), l=S.lines.find(x=>x.id===+d.id); if(!s||!isUni(s)) return err('Choisissez un étudiant.'); if(l.amt>balance(s)) return err(`Le reste à payer est de ${cash(balance(s),'buj')}.`); assignLine(l.id,s.id); closeAll(); refresh(); toast('Versement affecté, reçu créé'); },
  async file(d){ const f=d.file; if(!f?.size) return err('Choisissez un fichier CSV.'); const L=parseCsv(await f.text(),d.bank); if(!L.length) return err('Colonnes attendues : date ; référence ; montant.'); runImport(L); },
  hw(d){ addHw(ui.tc,'Mathématiques',d.title,d.todo,d.due); log('Devoir donné',`${CLS[ui.tc].n} · ${d.todo}`,['admin',...(ui.tc===AMZ[0]?['parent']:[]),...(ui.tc===AMZ[2]?['lycee']:[])],'accueil','K. Amouzou'); refresh(); toast('Séance enregistrée, visible par les élèves et les parents'); },
  msg(d){ S.msgs.unshift({id:uid(),t:S.now,to:d.to,a:d.a,b:d.b}); sms(d.to==='all'?'Toutes les familles':'Familles de '+CLS[d.to].n,`NANYA : ${d.a}. ${d.b}`); log('Message aux familles',d.a,['admin',...(d.to==='all'||+d.to===AKO.cl?['parent']:[])],'accueil',ROLES[role].label); closeAll(); refresh(); toast('Message envoyé'); },
  adm(d){ S.adm.unshift(newAdm(d.n.trim(),d.g,+d.cl,0,[])); log('Nouveau dossier d’admission',`${d.n} · ${CLS[d.cl].n}`,['admin','secretary'],'admissions',ROLES[role].label); closeAll(); refresh(); openAdm(S.adm[0].id); },
  fee(d){ const n=num(d.a); if(n<=0) return err('Montant invalide.'); S.fees.push({n:d.n,to:d.to,due:d.due,a:n,dec:d.dec}); log('Frais ajouté',`${d.n} · ${d.to} · ${fmt(n)}`,['admin','accountant'],'frais',ROLES[role].label); closeAll(); refresh(); toast('Frais ajouté aux dossiers concernés'); },
  prog(d){ S.progs.push({n:d.n,v:[d.dep,d.fac,[300000,200000,100000]]}); log('Filière créée',`${d.n} · ${d.fac}`,['admin'],'filieres',ROLES[role].label); closeAll(); refresh(); toast('Filière créée'); },
};
function parseCsv(t,bank){ const rows=t.replace(/^﻿/,'').split(/\r?\n/).filter(r=>r.trim()); if(rows.length<2) return []; const sep=[';','\t',','].sort((a,b)=>rows[0].split(b).length-rows[0].split(a).length)[0], cut=r=>r.split(sep).map(x=>x.trim().replace(/^"|"$/g,'')), H=cut(rows[0]).map(h=>h.normalize('NFD').replace(/[̀-ͯ]/g,'').toLowerCase()), f=re=>H.findIndex(h=>re.test(h)), [d,r,m,l]=[f(/^date/),f(/ref|bordereau/),f(/montant|credit/),f(/libelle|motif|descr/)]; if(d<0||r<0||m<0) return [];
  return rows.slice(1).map(x=>{ const c=cut(x), n=parseFloat((c[m]||'').replace(/[^\d,.-]/g,'').replace(/[.,](?=\d{3}(\D|$))/g,'').replace(',','.')); let q=c[d]||''; const z=q.match(/^(\d{2})[/.-](\d{2})[/.-](\d{4})$/); if(z) q=`${z[3]}-${z[2]}-${z[1]}`; return {bank,day:q,ref:c[r]||'',amt:n,lab:l>=0?c[l]:''}; }).filter(x=>x.amt>0&&/^\d{4}-\d{2}-\d{2}$/.test(x.day)); }
/* Import, with the matching shown line by line. */
let importing=false;
function runImport(L){ if(importing) return; importing=true; const imp=importLines(L), wait=S.slips.filter(q=>q.st==='wait'); const res=reconcile();
  sheet(`<div class="paysheet"><h3>Rapprochement bancaire</h3><p class="muted">${imp.added} versement(s) importé(s)${imp.known?`, ${imp.known} déjà connu(s)`:''}. Vérification de ${wait.length} bordereau(x)…</p><div class="rec" id="rec"></div><div id="recEnd"></div></div>`);
  let i=0; const step=()=>{ const box=$('#rec'); if(!box||i>=res.length){ importing=false; const ok=res.filter(q=>q.st==='ok').length, ko=res.length-ok; if($('#recEnd')) $('#recEnd').innerHTML=`<p style="margin:4px 0 14px"><b>${ok} confirmé(s)</b> : paiements et reçus créés.${ko?` <b style="color:var(--bad)">${ko} à examiner.</b>`:''}</p>${btn('Voir les bordereaux','btn-ink btn-lg',act('seeSlips'))}`; return; } const q=res[i++]; box.insertAdjacentHTML('beforeend',`<div class="${q.st==='ok'?'ok':'ko'}">${ic(q.st==='ok'?'check':'warn')}<span><b>${STU[q.sid].n}</b><small>${esc(q.ref)} · ${cash(q.amt,'buj')}</small></span><em>${q.st==='ok'?'Confirmé':esc(q.issue)}</em></div>`); setTimeout(step,420); }; setTimeout(step,500); }
/* Mobile Money, parent side */
function openMM(){ const k=KIDS[kidI], d=nextDue(k); if(!d) return; sheet(`<div class="paysheet" id="payBody"><div style="display:flex;justify-content:space-between;align-items:flex-start"><div><p class="kick">Scolarité de ${f1(k.n)} · ${d[0]}</p><h3>${cash(d[2],campusOf(k))}</h3></div><button class="ibtn" data-close>${ic('x')}</button></div><p>Choisissez votre opérateur :</p><button class="opt on" data-op="T-Money"><span class="lg">TM</span><span><b>T-Money</b></span></button><button class="opt" data-op="Flooz"><span class="lg">FL</span><span><b>Flooz</b></span></button><button class="btn btn-ink btn-lg" data-mmok="${d[2]}">Confirmer le paiement</button><p class="muted" style="font-size:13px">Démonstration : aucun paiement réel n’est effectué.</p></div>`); }
function mmPay(amt){ const k=KIDS[kidI], op=$('[data-op].on')?.dataset.op||'T-Money'; $('#payBody').innerHTML=`<div class="wait center"><svg viewBox="0 0 90 90"><circle cx="45" cy="45" r="36" fill="none" stroke="#ede9e1" stroke-width="4"/><circle class="spin" cx="45" cy="45" r="36" fill="none" stroke="#6f90b3" stroke-width="4" stroke-linecap="round" stroke-dasharray="50 400"/></svg><h3 class="serif" style="font-weight:400;font-size:24px">Validez sur votre téléphone</h3></div>`;
  setTimeout(()=>{ const p=doPay(k.id,amt,op,'En ligne'), b=$('#payBody'); refresh(); if(b) b.innerHTML=`<div class="wait center"><svg viewBox="0 0 90 90"><circle class="ln" pathLength="1" cx="45" cy="45" r="36" stroke="#a7bfa3" stroke-width="3"/><path class="ln" pathLength="1" d="M29 46l11 11 22-24" stroke="#4f7d5c" stroke-width="4" stroke-linecap="round" style="--d:.4s"/></svg><h3 class="serif" style="font-weight:400;font-size:24px">Paiement reçu</h3><p class="muted">Reçu ${p.ref} envoyé par SMS.</p>${btn('Voir le reçu','btn-line',act('receipt',`data-id="${p.id}"`))}</div>`; },1800); }

/* ---------------- actions ---------------- */
const progOpts=()=>allProg().map(p=>p[0]);
const ACT = {
  campus(e){ ui.campus=e.k; setRole(role,false); ui.campus=e.k; $('[data-ui="campus"]').value=e.k; go('dash'); },
  pg(e){ ui.page+=+e.d; drawStudents(); }, spg(e){ ui.spage+=+e.d; refresh(); },
  pay(e){ payForm(e.id!=null?+e.id:undefined); }, receipt(e){ receipt(e.id); }, bulletin(e){ bulletin(+e.id); }, cert(e){ cert(+e.id); },
  slip(){ slipForm(); }, rejSlip(e){ form('reject','Rejeter ce bordereau',`<input type="hidden" name="id" value="${e.id}">`+fld('Motif, envoyé à l’étudiant',`<input name="why" required value="Introuvable à la banque">`),'Rejeter'); },
  assign(e){ const l=S.lines.find(x=>x.id===+e.id); form('assign',`Affecter ${cash(l.amt,'buj')}`,`<p class="muted">${esc(l.lab)} · ${esc(l.ref)}</p><input type="hidden" name="id" value="${l.id}">`+fld('Étudiant',stuInput(STU.filter(s=>isUni(s)&&balance(s)>=l.amt))),'Affecter et créer le reçu'); },
  import(){ form('file','Importer un relevé bancaire',`<p class="muted">Pour la démonstration, utilisez le relevé d’exemple : il contient les versements du jour.</p>${btn('Utiliser le relevé d’exemple','btn-ink btn-lg',act('sample')+' type="button"','bank')}<p class="muted center">ou un vrai fichier CSV (date ; référence ; montant)</p>`+fld('Banque',`<select name="bank">${BANKS.map(b=>`<option>${b}</option>`).join('')}</select>`)+fld('Fichier',`<input type="file" name="file" accept=".csv,text/csv">`),'Importer ce fichier'); },
  sample(){ runImport(sampleStatement()); }, seeSlips(){ ui.slip='wait'; go('slips'); },
  newFee(){ form('fee','Ajouter un frais',fld('Nom',`<input name="n" required placeholder="Transport scolaire">`)+fld('Concerne',`<select name="to">${[...Object.keys(FEE),...Object.keys(PROG)].map(o=>`<option>${o}</option>`).join('')}</select>`)+fld('Montant',`<input name="a" inputmode="numeric" required>`)+fld('Échéance',`<input type="date" name="due" required value="2027-01-31">`)+fld('Décision (facultatif)',`<input name="dec" placeholder="Décision rectorale n° …">`)); },
  newProg(){ form('prog','Ajouter une filière',fld('Filière',`<input name="n" required>`)+fld('Département',`<input name="dep" required>`)+fld('Faculté',`<select name="fac">${[...new Set(allProg().map(p=>p[1][1]))].map(f=>`<option>${esc(f)}</option>`).join('')}</select>`)); },
  msg(){ form('msg','Message aux familles',fld('Destinataires',`<select name="to"><option value="all">Toutes les familles</option>${CLS.filter(c=>c.cycle!=='Université').map(c=>`<option value="${c.id}">${c.n} — ${CAMPUS[c.campus].s}</option>`).join('')}</select>`)+fld('Objet',`<input name="a" required placeholder="Réunion de parents">`)+fld('Message',`<textarea class="note" name="b" required></textarea>`),'Envoyer'); },
  newAdm(){ form('adm','Nouveau dossier',fld('Nom du candidat',`<input name="n" required>`)+fld('Sexe',`<select name="g"><option value="F">Féminin</option><option value="M">Masculin</option></select>`)+fld('Classe demandée',`<select name="cl">${clsOpts().map(([v,l])=>`<option value="${v}">${l}</option>`).join('')}</select>`),'Créer le dossier'); },
  openAdm(e){ openAdm(+e.id); }, advAdm(e){ const a=S.adm.find(q=>q.id===+e.id); a.step++; save(); refresh(); openAdm(a.id); },
  doc(e){ const a=S.adm.find(q=>q.id===+e.id); a.docs=a.docs.includes(e.d)?a.docs.filter(x=>x!==e.d):[...a.docs,e.d]; save(); refresh(); openAdm(a.id); },
  enrol(e){ const a=S.adm.find(q=>q.id===+e.id); if(docsMissing(a).length) return; enrol(a); refresh(); openAdm(a.id); toast('Inscription terminée, matricule attribué'); },
  docReq(e){ S.docs[e.d]=S.docs[e.d]===false; save(); refresh(); },
  lect(e){ const v=e.v; S.lect[e.k]=v; if(v!=='P') log(v==='A'?'Enseignant absent':'Enseignant en retard',`${e.n} · ${CLS[e.c].n}`,['admin','secretary',...(+e.c===ANGE.cl?['univ']:[])],'cours',ROLES[role].label); save(); refresh(); },
  roll(e){ const cl=+e.cl, v=rollState(cl), ids=k=>Object.keys(v).filter(i=>v[i]===k).map(Number); const n=ids('A').length; setRoll(cl,ids('A'),ids('R'),e.by); ui.roll=null; refresh(); toast(n?`Appel enregistré : ${n} famille(s) prévenue(s) par SMS`:'Appel enregistré : tout le monde est là'); },
  allP(){ const v=rollState(ui.tc); Object.keys(v).forEach(i=>v[i]='P'); ui.roll.dirty=true; refresh(); },
  goAppel(e){ ui.tc=+e.cl; go('appel'); }, goNotes(e){ ui.tc=+e.cl; go('notes'); }, goCahier(e){ ui.tc=+e.cl; go('cahier'); },
  fillNotes(){ CL_OF(ui.tc).forEach(s=>{ const k=`${s.id}|Mathématiques|2`; if(S.notes[k]==null) S.notes[k]=Math.max(4,Math.min(19,Math.round((s.ab+(rh(k+'f')-.4)*5)*2)/2)); }); save(); refresh(); toast('Notes d’exemple remplies : relisez puis publiez'); },
  pubNotes(){ publish(ui.tc,'Mathématiques',2,'K. Amouzou'); refresh(); toast('Notes publiées : les familles les voient maintenant'); },
  pubEdt(){ log('Emploi du temps publié',CLS[ui.cl].n,['admin']); toast('Emploi du temps publié aux élèves et aux parents'); }, bulletins(e){ const n=CL_OF(+e.cl).length; log('Bulletins générés',`${n} bulletins · ${CLS[e.cl].n}`,['admin']); refresh(); toast(`${n} bulletins générés — cliquez sur un élève pour voir le sien`); },
  pv(){ const c=CLS[ui.ju]; sheet(paper('Procès-verbal de jury','buj',`<h3 style="margin:18px 0 8px">${c.n}</h3><table><thead><tr><th>Étudiant</th><th class="center">Moyenne</th><th>Décision</th></tr></thead><tbody>${CL_OF(c.id).map(s=>{ const n=UE[c.prog].map(u=>uniNote(s,u)), k=n.filter(v=>v>=10).length, m=n.reduce((a,b)=>a+b,0)/n.length; return `<tr><td>${s.n}</td><td class="center num">${dec(m)}</td><td>${k===n.length?'Admis':k>=n.length-1?'Admis avec dettes':'Ajourné'}</td></tr>`; }).join('')}</tbody></table>`),false); },
  remind(){ const L=studs().filter(s=>overdue(s)>0); sms(`${L.length} familles ou étudiants`,'NANYA : votre échéance de scolarité est dépassée. Merci de régulariser ou de contacter la comptabilité.'); log('Relances envoyées',`${L.length} dossiers`,['admin','accountant'],'fin',ROLES[role].label); refresh(); toast(`${L.length} relances envoyées par SMS`); },
  close(){ const showB=ui.campus==='all'||ui.campus==='buj'; const ck=showB?S.slips.filter(q=>q.st==='wait'&&q.day.slice(0,7)<=ui.month).length+S.lines.filter(l=>l.sid==null&&l.day.slice(0,7)<=ui.month).length:0; if(ck) return toast(`Impossible : ${ck} élément(s) restent à vérifier`); S.closed.push(ui.month+ui.campus); log('Mois validé',MONTHS.find(m=>m[0]===ui.month)[1],['admin','accountant'],'mensuel',ROLES[role].label); refresh(); },
  csvStu(){ csv('apprenants.csv',['Matricule','Nom','Classe','Campus','Payé','Reste'],studs().map(s=>[s.m,s.n,C_(s).n,CAMPUS[campusOf(s)].v,paid(s),balance(s)])); },
  csvPay(){ csv(`paiements-${ui.month}.csv`,['Date','Reçu','Matricule','Nom','Mode','Montant','Devise'],pays().filter(p=>dKey(p.t).startsWith(ui.month)).map(p=>{ const s=STU[p.sid]; return [dKey(p.t),p.ref,s.m,s.n,p.met,p.amt,CAMPUS[campusOf(s)].cur]; })); },
  csvLate(){ csv('impayes.csv',['Matricule','Nom','Classe','Dû','Contact'],studs().filter(s=>overdue(s)>0).map(s=>[s.m,s.n,C_(s).n,overdue(s),contactOf(s)])); },
  live(){ live=!live; clock(); toast(live?'Activité en direct':'Activité en pause'); }, reset(){ if(confirm('Remettre la démonstration à zéro ?')) resetDemo(); },
  tours(){ $('#tours').innerHTML=`<header><h3>Visites guidées</h3><button class="ibtn" data-close>${ic('x')}</button></header><p class="muted">Chaque visite suit une situation réelle d’un espace à l’autre.</p>${TOURS.map((t,i)=>`<button class="tr" ${act('tour',`data-i="${i}"`)}><b>${t.t}</b><small>${t.d}</small><em>${t.s.length} étapes</em></button>`).join('')}`; openLayer('#tours'); },
  tour(e){ startTour(+e.i); }, tNext(){ tourStep(1); }, tPrev(){ tourStep(-1); }, tEnd(){ endTour(); }, tDo(){ const s=TOURS[tour.k].s[tour.i]; if(tour.done) return; tour.done=true; s.do(); drawTour(); },
};

/* ---------------- notifications, clock ---------------- */
const mine = () => S.log.filter(e=>e.r.includes(role));
function bell(){ const n=mine().filter(e=>e.t>(S.seen[role]??START-1)).length; $$('[data-bell]').forEach(b=>{ b.querySelector('.dot').hidden=!n; b.querySelector('.dot').textContent=n>9?'9+':n; }); }
function openBell(){ const L=mine().slice(0,14); $('#notif').innerHTML=`<header><h3>Notifications</h3><button class="ibtn" data-close>${ic('x')}</button></header>${L.map(e=>`<button class="nt ${e.t>(S.seen[role]??START-1)?'new':''}" ${e.go&&VIEWS[role][e.go]?`data-go="${e.go}"`:'data-close'}><time>${dKey(e.t)===today()?hm(e.t):dm(e.t)}</time><span><b>${esc(e.a)}</b><small>${esc(e.b)}</small></span></button>`).join('')||'<p class="muted" style="padding:16px">Aucune notification.</p>'}`; S.seen[role]=S.now; save(); bell(); openLayer('#notif'); }
function clock(){ $('#dClock').textContent=`${['Lun','Mar','Mer','Jeu','Ven','Sam','Dim'][wday(S.now)]} ${dm(S.now)} · ${hm(S.now)}`; const b=$('#dLive'); b.classList.toggle('on',live&&!tour); b.innerHTML=`<i></i>${tour?'En pause':live?'En direct':'En pause'}`; }

/* ---------------- live activity ---------------- */
let live=true, tour=null, lastEv=Date.now();
const some = a => a[Math.floor(Math.random()*a.length)];
function pulse(a,b){ const p=$('#pulse'); p.innerHTML=`<i></i><span><b>${esc(a)}</b><small>${esc(b)}</small></span>`; p.classList.add('on'); clearTimeout(p._t); p._t=setTimeout(()=>p.classList.remove('on'),4200); }
const EVENTS=[
  [5,()=>{ const s=some(STU.filter(s=>!isUni(s)&&overdue(s)>0&&s!==who('Yao Kpodar'))); if(!s) return; const a=Math.min(overdue(s),some([15000,25000,40000,60000,85000])); const m=some(['T-Money','T-Money','Flooz','Espèces']); doPay(s.id,a,m,m==='Espèces'?'Caisse':'En ligne'); return ['Paiement reçu — '+m,`${s.n} · ${cash(a,campusOf(s))}`]; }],
  [3,()=>{ if(S.slips.filter(q=>q.st==='wait').length>13) return; const s=some(STU.filter(s=>isUni(s)&&balance(s)>=50000&&s!==ANGE&&!S.slips.some(q=>q.sid===s.id&&q.st==='wait'))); const a=Math.min(balance(s),some([50000,75000,100000,150000])); const r=addSlip({sid:s.id,bank:some(BANKS),ref:'BV-2026-'+(20100+S.uid),amt:a,truth:Math.random()<.14?some(a>50000?['fake','amount']:['fake']):'ok'},'Caisse Bujumbura'); return r.err?null:['Bordereau déposé',`${s.n} · ${cash(a,'buj')}`]; }],
  [5,()=>{ if(new Date(S.now).getHours()>11) return; const c=some(CLS.filter(c=>c.cycle!=='Université'&&!attOf(c.id)&&!AMZ.includes(c.id)&&c.id!==SENA.cl)); if(!c) return; const A=[],R=[]; CL_OF(c.id).forEach(s=>{ const x=Math.random(); if(x<.045) A.push(s.id); else if(x<.07) R.push(s.id); }); setRoll(c.id,A,R,'Équipe'); return [`Appel fait — ${c.n}`,`${CAMPUS[c.campus].s} · ${A.length} absent(s)`]; }],
  [2,()=>{ const a=some(S.adm.filter(a=>a.step<3)); if(a){ const m=docsMissing(a); if(m.length){ a.docs.push(m[0]); log('Pièce reçue',`${a.n} · ${m[0]}`,['admin','secretary'],'admissions','Secrétariat'); return ['Pièce reçue',`${a.n} · ${m[0]}`]; } a.step++; log('Dossier avancé',`${a.n} · ${ADM_STEPS[a.step]}`,['admin','secretary'],'admissions','Secrétariat'); return ['Dossier avancé',a.n]; } if(S.adm.length>22) return; const c=some(CLS), n=nameFor(Math.random,c.campus==='buj'); S.adm.unshift(newAdm(n.n,n.g,c.id,0,[])); log('Nouvelle candidature',`${n.n} · ${c.n}`,['admin','secretary'],'admissions'); return ['Nouvelle candidature',`${n.n} · ${c.n}`]; }],
  [2,()=>{ const H=new Date(S.now).getHours(), e=some(coursesOn(S.now,'all').filter(e=>H>=e.h&&H<e.h+e.len&&!lectOf(e)&&e.te!==ME_T)); if(!e) return; const v=Math.random()<.12?'A':'P'; S.lect[courseKey(e)]=v; if(v==='A'){ log('Enseignant absent',`${e.te} · ${CLS[e.cl].n}`,['admin','secretary'],'cours','Secrétariat'); return ['Enseignant absent',`${e.te} · ${CLS[e.cl].n}`]; } save(); return [`Cours commencé`,`${e.sj} · ${CLS[e.cl].n}`]; }],
  [2,()=>{ const c=some(CLS.filter(c=>SUBJ[c.cycle])), sj=some(SUBJ[c.cycle])[0], a=some([['Devoir donné',`${sj} · ${c.n}`],['Notes saisies',`${sj} · ${c.n}`],['Bulletin consulté',`Famille ${some(CL_OF(c.id)).n.split(' ').at(-1)} · ${c.n}`]]); log(a[0],a[1],['admin']); return a; }],
  [1,()=>{ const s=some(STU.filter(s=>C_(s).cycle==='Préscolaire')); log('Enfant récupéré',`${s.n} · pièce vérifiée`,['admin','secretary']); return ['Enfant récupéré',`${s.n} · pièce vérifiée`]; }],
];
const BAG=EVENTS.flatMap(([w,f])=>Array(w).fill(f));
let gap=7000;
setInterval(()=>{ if(document.hidden||tour||!live||!$('#login').classList.contains('hide')) return; S.now+=6e4; let d=new Date(S.now);
  if(d.getHours()>=18){ d.setDate(d.getDate()+1); if(d.getDay()===0) d.setDate(d.getDate()+1); d.setHours(7,0,0,0); S.now=d.getTime(); ui.roll=null; log('Ouverture de la journée',dLong(S.now),['admin']); }
  clock(); if(Date.now()-lastEv>gap){ lastEv=Date.now(); gap=6000+Math.random()*6000; for(let i=0;i<4;i++){ const e=some(BAG)(); if(e){ pulse(...e); break; } } save(); softRefresh(); } },2500);

/* ---------------- guided tours ---------------- */
const uniTgt = () => ANGE;
const TOURS=[
 {t:'Le faux bordereau',d:'Un reçu de banque falsifié est repéré avant d’être compté comme payé.',s:[
  {r:'cashier',go:'slips',at:'[data-act="slip"]',t:'Un étudiant dépose son bordereau',d:'La caisse l’enregistre. Ici, Ange Niyonzima a vraiment payé 100 000 BIF à la banque.',b:'Enregistrer le bordereau',do:()=>{ addSlip({sid:ANGE.id,bank:'Banque A',ref:'BV-2026-'+(21000+S.uid),amt:100000},'Caisse'); refresh(); }},
  {r:'cashier',go:'slips',at:'.hint',t:'Enregistré, mais pas encore payé',d:'La caisse n’a aucun bouton pour confirmer : celui qui encaisse n’est pas celui qui vérifie.'},
  {r:'univ',go:'paiements',at:'.f-sec',t:'L’étudiant suit son bordereau',d:'Il voit « À vérifier ». Son solde n’a pas bougé.'},
  {r:'accountant',go:'slips',at:'[data-act="import"]',t:'La comptabilité importe le relevé',d:'Le fichier vient de la banque. Chaque bordereau est comparé : même banque, même numéro, même montant.',b:'Importer le relevé',do:()=>runImport(sampleStatement())},
  {r:'accountant',go:'slips',at:'.panel table',t:'Les faux sont repérés',d:'Un bordereau introuvable à la banque, un autre au montant modifié : ils restent bloqués, avec la raison.'},
  {r:'univ',go:'paiements',at:'.trio',t:'Le vrai paiement est confirmé',d:'Pour Ange, le solde a baissé et un reçu a été créé, sans ressaisie.'},
  {r:'admin',go:'mensuel',at:'.cols',t:'La direction garde le contrôle',d:'Le mois ne peut pas être validé tant qu’il reste des lignes inexpliquées.'}]},
 {t:'Une absence en classe',d:'De l’appel du professeur au téléphone du parent.',s:[
  {r:'teacher',go:'jour',at:'.panel',t:'La journée du professeur',d:'Ses cours du jour, avec l’appel à faire en un clic.'},
  {r:'teacher',go:'appel',pre:()=>{ui.tc=AMZ[0];ui.roll=null;},at:'.roll tbody tr',t:'L’appel',d:'Akossiwa Mensah n’est pas là.',b:'La marquer absente et valider',do:()=>{ setRoll(AMZ[0],[AKO.id],[],'K. Amouzou'); ui.roll=null; refresh(); }},
  {r:'parent',go:'accueil',pre:()=>kidI=0,at:'.today',t:'Le parent est prévenu',d:'Son espace l’affiche aussitôt, et un SMS part.'},
  {r:'secretary',go:'sms',at:'.panel',t:'Le SMS est tracé',d:'Le secrétariat voit chaque message envoyé, à qui et à quelle heure.'}]},
 {t:'D’une note au bulletin',d:'Le professeur publie, la famille voit la moyenne changer.',s:[
  {r:'teacher',go:'notes',pre:()=>ui.tc=AMZ[0],at:'.panel',t:'Saisir le devoir n° 2',d:'Tant que le professeur ne publie pas, personne ne voit ces notes.',b:'Remplir et publier',do:()=>{ ACT.fillNotes(); publish(AMZ[0],'Mathématiques',2,'K. Amouzou'); refresh(); }},
  {r:'parent',go:'accueil',pre:()=>kidI=0,at:'.trio',t:'La famille voit la note',d:'La moyenne et le rang d’Akossiwa sont recalculés.'},
  {r:'parent',go:'resultats',pre:()=>kidI=0,at:'.f-sec',t:'Le bulletin est à jour',d:'Il s’imprime ou s’enregistre en PDF.',b:'Ouvrir le bulletin',do:()=>bulletin(AKO.id)}]},
 {t:'Un parent paie en ligne',d:'Du téléphone du parent à la comptabilité.',s:[
  {r:'parent',go:'paiements',pre:()=>kidI=0,at:'.trio',t:'Le parent consulte son solde',d:'Échéances, montants déjà payés, reçus.',b:'Payer 85 000 FCFA',do:()=>{ const d=nextDue(AKO); if(d) doPay(AKO.id,Math.min(balance(AKO),85000),'T-Money','En ligne'); refresh(); }},
  {r:'accountant',go:'fin',at:'.panel table',t:'La comptabilité le voit',d:'Le paiement arrive en tête de liste, avec son reçu. Rien à ressaisir.'},
  {r:'admin',go:'dash',at:'.strip',t:'Les chiffres de la direction suivent',d:'Encaissé et impayés sont recalculés.'}]},
 {t:'Une nouvelle inscription',d:'Un dossier incomplet est bloqué, puis complété.',s:[
  {r:'secretary',go:'admissions',at:'.panel table',t:'Les dossiers en cours',d:'Diane Irakoze est admise, mais il lui manque des pièces.'},
  {r:'secretary',go:'admissions',at:null,t:'Inscription bloquée',d:'Impossible d’inscrire tant que le dossier papier n’est pas complet.',open:()=>{ const a=S.adm.find(x=>x.n==='Diane Irakoze'); if(a) openAdm(a.id); },b:'Cocher les pièces et inscrire',do:()=>{ const a=S.adm.find(x=>x.n==='Diane Irakoze'); if(!a||a.step===4) return; a.docs=docsFor(a); a.step=3; enrol(a); refresh(); openAdm(a.id); }},
  {r:'secretary',go:'eleves',pre:()=>{ui.q='Irakoze';ui.cyc='Tous';ui.page=0;},at:'.panel',t:'Matricule attribué',d:'Elle apparaît parmi les étudiants, avec ses frais déjà calculés.'}]},
 {t:'La journée du campus',d:'Qui enseigne quoi, où, et qui est absent.',s:[
  {r:'secretary',go:'cours',pre:()=>{ui.campus='buj';ui.now=false;},at:'.panel table',t:'Les cours du jour',d:'Heure, cours, enseignant, classe, effectif et salle.',b:'Signaler un enseignant absent',do:()=>{ const e=coursesOn(S.now,'buj')[0]; if(e){ ACT.lect({v:'A',k:courseKey(e),n:e.te,c:e.cl}); } }},
  {r:'admin',go:'dash',at:'.feed',t:'La direction est prévenue',d:'L’absence apparaît dans le journal en direct.'}]},
 {t:'Tour complet en 2 minutes',d:'Un coup d’œil à chaque espace.',s:[
  {r:'admin',go:'dash',at:'.strip',t:'Direction',d:'Tout le groupe sur un écran, ou un seul campus.'},{r:'secretary',go:'cours',at:'.panel',t:'Secrétariat',d:'La journée, les présences, les admissions.'},{r:'accountant',go:'fin',at:'.panel',t:'Comptabilité',d:'Paiements, relevés bancaires, état mensuel.'},{r:'cashier',go:'slips',at:'.panel',t:'Caisse',d:'Enregistre, sans pouvoir confirmer.'},{r:'teacher',go:'jour',at:'.panel',t:'Enseignant',d:'Appel, notes, cahier de texte.'},{r:'parent',go:'accueil',at:'.today',t:'Parent',d:'De gros caractères et l’essentiel.'},{r:'primaire',go:'accueil',at:'.kid-hero',t:'Primaire',d:'Un espace dessiné pour les enfants.'},{r:'lycee',go:'accueil',at:'.next',t:'Lycée',d:'Prochain cours, moyennes, travail à rendre.'},{r:'univ',go:'accueil',at:'.u-head',t:'Université',d:'Crédits, cours du jour, scolarité.'}]},
];
function startTour(k){ closeAll(); tour={k,i:0}; $('#login').classList.add('hide'); $('#loader').classList.add('done'); entered=true; showStep(); }
function tourStep(d){ const n=TOURS[tour.k].s.length; tour.i+=d; if(tour.i>=n){ endTour(); ACT.tours(); return; } tour.i=Math.max(0,tour.i); showStep(); }
function showStep(){ const s=TOURS[tour.k].s[tour.i]; tour.done=false; closeAll(); setRole(s.r,false); s.pre?.(); history.replaceState(null,'','#'+s.go); route(); if(ui.campus==='buj'&&$('[data-ui="campus"]')) $('[data-ui="campus"]').value='buj'; bell(); if(s.open) s.open(); drawTour(); clock(); setTimeout(mark_,120); }
function mark_(){ $$('.spot').forEach(e=>e.classList.remove('spot')); if(!tour) return; const s=TOURS[tour.k].s[tour.i]; if(!s.at) return; const root=ROLES[s.r].shell==='app'?$('#view'):$('#fview'); const e=root.querySelector(s.at); if(e){ const box=e.closest('tr')||e.tagName==='TABLE'?e.closest('.panel'):e; box.classList.add('spot'); const y=box.getBoundingClientRect().top+scrollY-150; window.scrollTo({top:y<200?0:y,behavior:'smooth'}); } }
function drawTour(){ const t=TOURS[tour.k], s=t.s[tour.i], last=tour.i===t.s.length-1; $('#tour').hidden=false; $('#tour').innerHTML=`<div class="tc"><p class="kick">${t.t} · ${tour.i+1} / ${t.s.length}<b>${ROLES[s.r].label}</b></p><h4>${s.t}</h4><p>${s.d}</p>${s.b?(tour.done?`<p class="ok-l">${ic('check')} C’est fait</p>`:btn(s.b,'btn-ink',act('tDo'),'play')):''}<footer><button class="btn-text" ${act('tEnd')}>Quitter</button><span>${tour.i?btn('Retour','btn-line',act('tPrev')):''}${btn(last?'Terminer':'Suivant',s.b&&!tour.done?'btn-line':'btn-ink',act('tNext'))}</span></footer></div>`; }
function endTour(){ tour=null; $('#tour').hidden=true; $$('.spot').forEach(e=>e.classList.remove('spot')); closeAll(); clock(); }

/* ---------------- events ---------------- */
document.addEventListener('click',e=>{ const t=e.target;
  if(t.id==='scrim'||t.id==='modal'||t.closest('[data-close]')&&!t.closest('[data-act]')){ closeAll(); return; }
  if(t.closest('[data-bell]')) return openBell();
  const a=t.closest('[data-act]'); if(a){ if(!a.disabled) ACT[a.dataset.act]({...a.dataset}); return; }
  const gg=t.closest('[data-go]'); if(gg){ closeAll(); return go(gg.dataset.go); }
  const ft=t.closest('[data-ftab]'); if(ft){ const k=ft.dataset.ftab; if(VIEWS[role][k]) go(k); else { const s=document.getElementById('sec-'+k); if(s) window.scrollTo({top:s.getBoundingClientRect().top+scrollY-130,behavior:'smooth'}); $$('[data-ftab]').forEach(b=>b.classList.toggle('on',b.dataset.ftab===k)); } return; }
  if(t.closest('[data-logout]')) return showLanding();
  const sg=t.closest('[data-seg]'); if(sg){ const k=sg.dataset.seg, v=sg.dataset.v; ui[k]=v==='true'?true:v==='false'?false:v; ui.page=ui.spage=0; return refresh(); }
  const sr=t.closest('[data-st]'); if(sr) return openStudent(+sr.dataset.st);
  const pr=t.closest('.pra[data-roll] button'); if(pr){ const i=pr.parentElement.dataset.roll, cl=role==='teacher'?ui.tc:ui.rc; rollState(cl)[i]=pr.dataset.v; ui.roll.dirty=true; pr.parentElement.querySelectorAll('button').forEach(b=>b.classList.toggle('on',b===pr)); $('#rk'+i).textContent=pr.dataset.v==='A'?'Famille prévenue à la validation':pr.dataset.v==='R'?'Retard noté':''; $('#rollSum').innerHTML=rollSummary(cl); return; }
  const td=t.closest('.todo[data-done]'); if(td){ const k=td.dataset.done; S.done[k]=!S.done[k]; save(); td.classList.toggle('done'); if(role==='primaire') setTimeout(softRefresh,500); return; }
  const kd=t.closest('[data-kid]'); if(kd){ kidI=+kd.dataset.kid; return route(); }
  if(t.closest('[data-mm]')) return openMM();
  const op=t.closest('[data-op]'); if(op){ $$('[data-op]').forEach(b=>b.classList.toggle('on',b===op)); return; }
  const mm=t.closest('[data-mmok]'); if(mm) return mmPay(+mm.dataset.mmok);
  if(t.closest('#burger')){ $('#side').classList.add('on'); $('#scrim').classList.add('on'); } });
document.addEventListener('keydown',e=>{ if(e.key==='Escape') closeAll(); if(tour&&!e.target.matches('input,textarea,select')){ if(e.key==='ArrowRight') tourStep(1); if(e.key==='ArrowLeft') tourStep(-1); } });
document.addEventListener('input',e=>{ if(e.target.id==='stQ'){ ui.q=e.target.value; ui.page=0; drawStudents(); } });
$('#gSearch').addEventListener('keydown',e=>{ if(e.key==='Enter'&&VIEWS[role].eleves){ ui.q=e.target.value; ui.cyc='Tous'; ui.pay=''; ui.page=0; e.target.blur(); go('eleves'); } });
document.addEventListener('submit',e=>{ const f=e.target.closest('[data-form]'); if(!f) return; e.preventDefault(); document.activeElement?.blur(); FORM[f.dataset.form](Object.fromEntries(new FormData(f))); });
document.addEventListener('change',e=>{ const u=e.target.dataset.ui; if(u){ ui[u]=['cl','rc','tc','ju'].includes(u)?+e.target.value:e.target.value; ui.page=ui.spage=0; e.target.blur(); if(u==='rc'||u==='tc') ui.roll=null; return u==='campus'?route():refresh(); }
  const tn=e.target.dataset.tn; if(tn){ const [id,ev]=tn.split(',').map(Number), v=parseFloat(e.target.value.replace(',','.')); S.notes[`${id}|Mathématiques|${ev}`]=isNaN(v)?null:Math.max(0,Math.min(20,v)); save(); drawTNotes(); const b=$('[data-act="pubNotes"]'); if(b) b.disabled=false; } });

/* ---------------- demo bar, landing, loader ---------------- */
const RG=[['Équipe',['admin','secretary','accountant','cashier','teacher']],['Familles',['parent','primaire','lycee','univ']]];
$('#demoRoles').innerHTML=RG.map(([,ks])=>ks.map(k=>`<button data-r="${k}">${ROLES[k].label}</button>`).join('')).join('<i></i>');
$('#demoSel').innerHTML=RG.map(([l,ks])=>`<optgroup label="${l}">${ks.map(k=>`<option value="${k}">${ROLES[k].label}</option>`).join('')}</optgroup>`).join('');
let entered=false;
function screenLen(p){ const m=p.getScreenCTM(),L=p.getTotalLength(); let s=0,prev; for(let i=0;i<=80;i++){ const q=p.getPointAtLength(L*i/80), pt=new DOMPoint(q.x,q.y).matrixTransform(m); if(prev) s+=Math.hypot(pt.x-prev.x,pt.y-prev.y); prev=pt; } return Math.ceil(s)+2; }
function showLanding(){ if(tour) endTour(); closeAll(); const lg=$('#login'); lg.classList.remove('hide'); lg.querySelectorAll('.lg-left .ln').forEach(p=>{ p.removeAttribute('pathLength'); const l=screenLen(p); p.style.strokeDasharray=l; p.style.strokeDashoffset=l; }); lg.getAnimations({subtree:true}).forEach(a=>{ a.cancel(); a.play(); }); }
window.addEventListener('resize',()=>{ if(!$('#login').classList.contains('hide')) $('#login').querySelectorAll('.lg-left .ln').forEach(p=>{ const l=screenLen(p); p.style.strokeDasharray=l; p.style.strokeDashoffset=0; }); });
function enter(r){ entered=true; $('#loader').classList.add('done'); $('#login').classList.add('hide'); if(tour) endTour(); closeAll(); setRole(r); }
$('#demoRoles').addEventListener('click',e=>{ const b=e.target.closest('[data-r]'); if(b) enter(b.dataset.r); });
$('#demoSel').addEventListener('change',e=>enter(e.target.value));
let pick='admin', lvl={staff:'admin',student:'lycee'};
const PICK=[['staff','Administration','Direction, secrétariat, comptabilité, caisse',['admin','secretary','accountant','cashier']],['teacher','Enseignant','Appel, notes, cahier de texte, emploi du temps'],['parent','Parent ou tuteur','Suivi des enfants, résultats, paiements'],['student','Élève ou étudiant','Emploi du temps, notes, devoirs, documents',['primaire','lycee','univ']]];
let pk='staff'; const picked=()=>lvl[pk]||pk;
function drawPick(){ $('#rolePick').innerHTML=PICK.map(([k,t,d,ls])=>`<button type="button" class="rp ${pk===k?'on':''}" data-pick="${k}"><svg class="ring" viewBox="0 0 20 20"><circle cx="10" cy="10" r="9"/><path pathLength="1" d="M6 10.5l2.6 2.6L14 7.5"/></svg><span><b>${t}</b><small>${d}</small></span></button>${ls?`<div class="levels ${pk===k?'on':''}"><div class="seg">${ls.map(v=>`<button type="button" class="${lvl[k]===v?'on':''}" data-level="${v}">${ROLES[v].label}</button>`).join('')}</div></div>`:''}`).join(''); $('#lgId').value=ROLES[picked()].id; }
$('#rolePick').addEventListener('click',e=>{ const p=e.target.closest('[data-pick]'), l=e.target.closest('[data-level]'); if(p) pk=p.dataset.pick; if(l) lvl[pk]=l.dataset.level; if(p||l) drawPick(); });
drawPick();
$('#lgForm').addEventListener('submit',e=>{ e.preventDefault(); const b=$('#lgBtn'); b.textContent='Connexion…'; setTimeout(()=>{ b.textContent='Se connecter'; enter(picked()); },500); });
(function(){ const steps=['Ouverture des registres','Chargement des établissements','Préparation des espaces','Prêt']; let i=0; const f=()=>{ $('#ldStep').textContent=steps[i]; $('#ldProg').style.strokeDashoffset=1-(i+1)/steps.length; i++; if(i<steps.length) setTimeout(f,380); else setTimeout(()=>{ $('#loader').classList.add('done'); if(!entered) showLanding(); },450); }; setTimeout(f,1200); })();
setRole('admin',false); clock(); bell();
