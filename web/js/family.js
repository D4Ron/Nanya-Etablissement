/* Family space: parents (every child) and pupils or students (their own record). */
'use strict';
async function kids(){ const k=await D.get('kids','/api/portal/children'); if(!k.some(x=>x.id===UI.kid)) UI.kid=k[0]?.id; return k; }
const kidBar = k => k.length>1?`<div class="tools">${sel('kid',k.map(x=>[x.id,x.name]),UI.kid)}</div>`:'';
const kidHead = (k,title) => { const c=k.find(x=>x.id===UI.kid); return head(c?`${esc(c.name)} · ${esc(c.className||'')}`:'',title); };
const noKid = el => { el.innerHTML=`${head('Bienvenue','Aucun élève rattaché')}${panel('Que faire ?','',`<p>Votre compte n’est encore rattaché à aucun élève. Le secrétariat doit enregistrer votre numéro de téléphone sur la fiche de votre enfant.</p>`)}`; };

V['f-accueil']=async el=>{ const k=await kids(); if(!k.length) return noKid(el);
  const id=UI.kid, [g,a,h,inv]=await Promise.all([App.has('ACADEMICS')?API.get(`/api/portal/children/${id}/grades`):[],App.has('ACADEMICS')?API.get(`/api/portal/children/${id}/attendance`):[],App.has('ACADEMICS')?API.get(`/api/portal/children/${id}/homework`):[],App.has('FINANCE')?API.get(`/api/portal/children/${id}/invoices`):[]]), fs=App.has('FINANCE')?await API.get(`/api/portal/children/${id}/standing`).catch(()=>null):null;
  const due=inv.reduce((t,i)=>t+Number(i.balance),0), abs=a.filter(x=>x.status!=='PRESENT');
  el.innerHTML=`${kidHead(k,'Bonjour '+esc(App.me.name.split(' ')[0]))}${kidBar(k)}
  <div class="cols c-11">${App.has('ACADEMICS')?panel('Dernières notes','',g.slice(0,5).map(x=>`<p style="margin:6px 0;display:flex;justify-content:space-between;gap:10px"><span>${esc(x.subject)}<br><small class="muted">${esc(x.assessment)} · ${day(x.heldOn)}</small></span><b>${x.absent?'Absent':`${num(x.score)}/${num(x.maxScore)}`}</b></p>`).join('')||'<p class="muted">Pas encore de note publiée.</p>'):''}
  ${App.has('FINANCE')?panel('Scolarité',fs?feeSt(fs.level):'',`${fs?famFee(fs):''}<p style="font-size:26px;margin:4px 0">${App.money(due)}</p><p class="muted">${due>0?'reste à payer':'Tout est payé. Merci !'}</p>${due>0?btn('Voir et payer','btn-ink','data-go="f-paiements"','money'):''}`):''}</div>
  ${App.has('ACADEMICS')?`<div class="cols c-11">${panel('Devoirs à faire','',h.filter(x=>!x.dueOn||x.dueOn>=today()).slice(0,5).map(x=>`<p style="margin:6px 0"><b>${esc(x.subject)}</b> · pour le ${day(x.dueOn)}<br><small>${esc(x.homework)}</small></p>`).join('')||'<p class="muted">Rien à faire pour l’instant.</p>')}
  ${panel('Absences et retards',`${abs.length}`,abs.slice(0,5).map(x=>`<p style="margin:6px 0">${day(x.date)} · ${esc(lab(L.att,x.status))}${x.justified?' '+st('ok','Justifiée'):''}</p>`).join('')||'<p class="muted">Aucune absence.</p>')}</div>`:''}`; };

V['f-notes']=async el=>{ const k=await kids(); if(!k.length) return noKid(el); const g=await API.get(`/api/portal/children/${UI.kid}/grades`), ps=await API.get(`/api/portal/children/${UI.kid}/periods`);
  const periods=[...new Set(g.map(x=>x.period))];
  el.innerHTML=`${kidHead(k,'Notes')}${kidBar(k)}${periods.map(p=>panel(esc(p),'',table(['Matière','Évaluation','Date','>Note'],g.filter(x=>x.period===p).map(x=>row(`<td>${esc(x.subject)}</td><td>${esc(x.assessment)}</td><td>${day(x.heldOn)}</td><td class="right"><b>${x.absent?'Absent':`${num(x.score)}/${num(x.maxScore)}`}</b></td>`))),'','pb flush')).join('')||empty('Pas encore de note publiée.')}
  ${ps.length?panel('Bulletins','',`<div style="display:flex;gap:10px;flex-wrap:wrap">${ps.map(p=>btn(esc(p.name),'btn-line',`data-act="fRc" data-p="${p.id}"`,'print')).join('')}</div><p class="muted">Le bulletin est disponible une fois les notes de la période publiées.</p>`):''}`; };
ACT.fRc=d=>API.pdf(`/api/portal/children/${UI.kid}/report-card?periodId=${d.p}`);

V['f-edt']=async el=>{ const k=await kids(); if(!k.length) return noKid(el); const s=await API.get(`/api/portal/children/${UI.kid}/timetable`);
  el.innerHTML=`${kidHead(k,'Emploi du temps')}${kidBar(k)}${panel('Semaine','',`<div class="wk">${[1,2,3,4,5,6].filter(d=>d<6||s.some(x=>x.weekday===d)).map(d=>`<div class="day"><h5>${WEEKDAYS[d]}</h5>${s.filter(x=>x.weekday===d).map(x=>`<div class="slot"><b>${hm(x.startsAt)}–${hm(x.endsAt)}</b> ${esc(x.subject)}<small>${esc([x.teacher,x.room].filter(Boolean).join(' · '))}</small></div>`).join('')||'<small class="muted">—</small>'}</div>`).join('')}</div>`)}`; };

V['f-devoirs']=async el=>{ const k=await kids(); if(!k.length) return noKid(el); const h=await API.get(`/api/portal/children/${UI.kid}/homework`);
  el.innerHTML=`${kidHead(k,'Devoirs')}${kidBar(k)}${panel('Cahier de textes','',h.map(x=>`<div style="padding:10px 0;border-bottom:1px solid var(--rule)"><b>${esc(x.subject)}</b> · ${esc(x.title)}${x.dueOn?` <small class="muted">pour le ${day(x.dueOn)}</small>`:''}<p style="margin:4px 0 0">${esc(x.homework)}</p></div>`).join('')||'<p class="muted">Aucun devoir.</p>')}`; };

V['f-presences']=async el=>{ const k=await kids(); if(!k.length) return noKid(el); const a=await API.get(`/api/portal/children/${UI.kid}/attendance`);
  el.innerHTML=`${kidHead(k,'Absences et retards')}${kidBar(k)}${panel('Historique','Pour justifier une absence, contactez le secrétariat',table(['Date','Statut','Retard','Justification'],a.filter(x=>x.status!=='PRESENT').map(x=>row(`<td>${day(x.date)}</td><td>${esc(lab(L.att,x.status))}</td><td>${x.minutesLate?x.minutesLate+' min':''}</td><td>${x.justified?st('ok','Justifiée')+(x.reason?' '+esc(x.reason):''):st('warn','Non justifiée')}</td>`)),'Aucune absence.'),'','pb flush')}`; };

V['f-paiements']=async el=>{ const k=await kids(); if(!k.length) return noKid(el); const [inv,fs]=await Promise.all([API.get(`/api/portal/children/${UI.kid}/invoices`),API.get(`/api/portal/children/${UI.kid}/standing`).catch(()=>null)]);
  el.innerHTML=`${kidHead(k,'Paiements')}${kidBar(k)}${fs?famFee(fs):''}${inv.map(i=>panel(`Facture ${esc(i.number)}`,Number(i.balance)>0?st('warn','Reste '+App.money(i.balance)):st('ok','Soldée'),`<p>Total ${App.money(i.total)} · payé ${App.money(i.paid)}${Number(i.overdue)>0?` · <b class="err">${App.money(i.overdue)} en retard</b>`:''}</p>${Number(i.balance)>0?(i.onlinePayment?btn('Payer par Mobile Money','btn-ink',`data-act="fPay" data-id="${i.id}" data-b="${i.balance}"`,'money'):'<p class="muted">Payez à la caisse de l’école ou à la banque (gardez le bordereau).</p>'):''}`)).join('')||empty('Aucune facture.')}`; };
ACT.fPay=d=>form('Payer par Mobile Money',`${fld('Montant',inp('amount',Math.round(+d.b),'required inputmode="numeric"'))}${fld('Numéro de téléphone qui paie',inp('phone',App.me.phone||'','required inputmode="tel"'))}<p class="muted">Vous confirmez ensuite le paiement sur la page de l’opérateur, ou sur votre téléphone (SMS ou code USSD, application iHela). Le reçu apparaît ici dès que le paiement est confirmé.</p>`,
  async v=>{ const r=await API.post(`/api/portal/invoices/${d.id}/pay`,{amount:+String(v.amount).replace(/\s/g,''),phone:v.phone,returnUrl:location.origin+location.pathname+'#/f-paiements'}); location.href=r.redirectUrl; },'Continuer');

/* The same colour as the school sees, in plain words for the family. */
const famFee = f => `<div class="fee-band ${({GREEN:'ok',YELLOW:'warn',RED:'bad'})[f.level]}"><b>${esc({GREEN:'Tout va bien',YELLOW:'Une échéance approche',RED:'Paiement en retard'}[f.level])}</b><span>${esc(f.message)}</span>${f.level==='RED'&&!f.accessAllowed?'<span>L’accès à l’établissement peut être refusé à l’entrée : passez à la comptabilité ou payez en ligne.</span>':''}</div>`;
