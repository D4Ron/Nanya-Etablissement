/* Badges and access control: the scan desk, badges, gate scanners, the entrance log. */
'use strict';

/* ---------------- Scan desk ----------------
   Works with any reader: a USB or Bluetooth scanner types the code and presses Enter (it acts as a
   keyboard), or the device camera reads the QR code where the browser can (BarcodeDetector). */
const SCAN = { recent: [], stream: null, timer: 0 };
const scanTone = r => r.decision === 'DENIED' ? 'bad' : r.level === 'RED' ? 'bad' : r.level === 'YELLOW' ? 'warn' : 'ok';
function beep(ok){ try{ const a=new (window.AudioContext||window.webkitAudioContext)(), o=a.createOscillator(), g=a.createGain();
  o.frequency.value=ok?880:220; g.gain.value=.08; o.connect(g); g.connect(a.destination); o.start(); o.stop(a.currentTime+(ok?.12:.45)); }catch{} }

V.controle=async el=>{ stopCamera();
  el.innerHTML=`${head('Entrées','Contrôle d’accès')}
  <div class="cols c-21"><section class="panel"><header><h3>Scanner un badge</h3><small>Lecteur ou caméra</small></header><div class="pb">
    <form data-form="scan" class="scan-form"><input name="code" id="scanCode" autocomplete="off" autocapitalize="characters" placeholder="Passez le badge devant le lecteur" required>${btn('Vérifier','btn-ink','type="submit"')}</form>
    <div style="display:flex;gap:10px;margin:10px 0">${btn('Utiliser la caméra','btn-line','data-act="camera"','camera')}</div>
    <video id="scanCam" playsinline muted hidden></video>
    <div id="scanRes" class="scan-res idle"><p class="muted">Le résultat s’affiche ici : <b>vert</b> à jour, <b>jaune</b> échéance proche, <b>rouge</b> retard de paiement ou accès refusé.</p></div>
  </div></section>
  ${panel('Derniers passages','cette session',`<div id="scanLog">${scanLogHtml()}</div>`)}</div>`;
  setTimeout(()=>$('#scanCode')?.focus(),50); };
const scanLogHtml = () => SCAN.recent.length?SCAN.recent.map(r=>`<p class="scan-line"><span class="st st-${scanTone(r)}">${esc(r.title)}</span> <b>${esc(r.student||'—')}</b> <small class="muted">${esc(r.className||'')} · ${when(r.at)}</small></p>`).join(''):'<p class="muted">Aucun passage pour l’instant.</p>';
async function doScan(code){ const r=await API.post('/api/access/scan',{code}); const tone=scanTone(r);
  $('#scanRes').className='scan-res '+tone;
  $('#scanRes').innerHTML=`<p class="scan-title">${esc(r.title)}</p>${r.student?`<p class="scan-name">${esc(r.student)}</p><p class="muted">${esc([r.matricule,r.className].filter(Boolean).join(' · '))}</p>`:''}<p>${esc(r.message)}</p>`;
  beep(r.decision==='ALLOWED'); SCAN.recent.unshift(r); SCAN.recent=SCAN.recent.slice(0,30); $('#scanLog').innerHTML=scanLogHtml(); }
FORMS.scan=async(v,f)=>{ const code=v.code.trim(); f.reset(); $('#scanCode').focus(); if(code) await doScan(code); };
ACT.camera=async()=>{ if(SCAN.stream){ stopCamera(); return; }
  if(!('BarcodeDetector' in window)){ toast('Ce navigateur ne lit pas les QR codes par la caméra : utilisez un lecteur, ou Chrome sur Android.'); return; }
  const det=new BarcodeDetector({formats:['qr_code']}), v=$('#scanCam');
  SCAN.stream=await navigator.mediaDevices.getUserMedia({video:{facingMode:'environment'}}); v.srcObject=SCAN.stream; v.hidden=false; await v.play();
  let last='', lastAt=0;
  SCAN.timer=setInterval(async()=>{ if(!document.body.contains(v)) return stopCamera(); try{ const c=await det.detect(v); const code=c[0]?.rawValue;
    if(code&&(code!==last||Date.now()-lastAt>4000)){ last=code; lastAt=Date.now(); await doScan(code); } }catch{} },350); };
function stopCamera(){ clearInterval(SCAN.timer); SCAN.stream?.getTracks().forEach(t=>t.stop()); SCAN.stream=null; const v=$('#scanCam'); if(v) v.hidden=true; }

/* ---------------- Badges, scanners, log ---------------- */
V.badges=async el=>{ const mg=App.can('access.manage'), lg=App.can('access.view');
  const cl=mg?await pickClass():[];
  const [rows,devs,evs]=await Promise.all([mg&&UI.cl?API.get('/api/access/badges'+q({classId:UI.cl})):[],mg?API.get('/api/access/devices'):[],lg?API.get('/api/access/events'+q({limit:60})):[]]);
  const missing=rows.filter(r=>!r.code).length;
  el.innerHTML=`${head('Entrées',mg?'Badges et scanners':'Journal des passages')}
  ${mg?`<p class="muted" style="max-width:780px;margin:-4px 0 14px">Le QR code d’un badge contient un code au hasard, jamais le matricule : on ne peut pas fabriquer un badge à partir d’informations connues. Un badge perdu se désactive ; le nouveau a un autre code.</p>
  <div class="tools">${cl.length?sel('cl',classOpts(cl),UI.cl):''}<span class="sp"></span>${missing?btn(`Délivrer les ${missing} badge${missing>1?'s':''} manquant${missing>1?'s':''}`,'btn-ink','data-act="issueClass"','plus'):''}${rows.some(r=>r.code)?btn('Imprimer les cartes','btn-line','data-act="cardsClass"','print'):''}</div>
  ${panel('Élèves de la classe',`${rows.length}`,table(['Élève','Matricule','Badge','Délivré le',''],rows.map(r=>row(`<td>${person(r.student)}</td><td class="mono">${esc(r.matricule)}</td><td>${r.code?`<span class="mono">${esc(r.code.slice(0,6))}…</span>`:st('mute','Aucun')}</td><td>${day(r.issuedOn)}</td><td class="right">${r.code?btn('Carte','btn-text',`data-act="cardOne" data-id="${r.studentId}"`)+btn('Remplacer','btn-text',`data-act="reissue" data-id="${r.studentId}" data-n="${esc(r.student)}"`)+btn('Désactiver','btn-text',`data-act="revokeBadge" data-id="${r.badgeId}" data-n="${esc(r.student)}"`):btn('Délivrer','btn-text',`data-act="issueOne" data-id="${r.studentId}"`)}</td>`)),'Aucun élève dans cette classe.'),'','pb flush')}
  <div class="cols c-11">${panel('Scanners aux entrées',btn('Ajouter','btn-text','data-act="newDevice"'),devs.length?table(['Scanner','Emplacement','Dernier scan',''],devs.map(d=>row(`<td><b>${esc(d.name)}</b></td><td>${esc(d.location||'—')}</td><td>${d.active?when(d.lastSeenAt):st('mute','Retiré')}</td><td class="right">${d.active?btn('Retirer','btn-text',`data-act="rmDevice" data-id="${d.id}" data-n="${esc(d.name)}"`):''}</td>`))):'<p class="muted">Aucun scanner. Le contrôle peut se faire à l’accueil, avec un lecteur USB ou la caméra d’un téléphone (menu Contrôle d’accès).</p>','',devs.length?'pb flush':'pb')}
  ${panel('Pour l’installateur du matériel','',`<p class="muted">Tout lecteur de QR code capable d’envoyer une requête HTTPS convient (portique, lecteur à vision, tablette en mode kiosque).</p><pre class="code">POST ${esc(location.origin)}/api/access/device/scan
X-Device-Key: (clé du scanner)
Content-Type: application/json

{"code": "(texte du QR code)"}</pre><p class="muted">Réponse : <span class="mono">open</span> (true : ouvrir), <span class="mono">level</span> (GREEN, YELLOW, RED), <span class="mono">title</span>, <span class="mono">message</span>, nom et classe de l’élève. Jamais de montant.</p>`)}</div>`:''}
  ${lg?panel('Journal des passages','60 derniers',table(['Quand','Élève','Décision','Où','Détail'],evs.map(e=>row(`<td>${when(e.at)}</td><td>${esc(e.student||'—')}</td><td>${e.decision==='ALLOWED'?(e.standing?feeSt(e.standing):st('ok','Autorisé')):st('bad','Refusé')}</td><td>${esc(e.where)}</td><td><small>${esc(e.message||'')}</small></td>`)),'Aucun passage enregistré.'),'','pb flush'):''}`; };
ACT.issueClass=async()=>{ const r=await API.post(`/api/access/classes/${UI.cl}/badges`); toast(`${r.issued} badge${r.issued>1?'s':''} délivré${r.issued>1?'s':''}`); App.reload(); };
ACT.issueOne=async d=>{ await API.post(`/api/access/students/${d.id}/badge`); toast('Badge délivré'); App.reload(); };
ACT.reissue=async d=>{ if(!confirm(`Remplacer le badge de ${d.n} ? L’ancien ne fonctionnera plus.`)) return; await API.post(`/api/access/students/${d.id}/badge`); toast('Nouveau badge délivré : imprimez la carte'); App.reload(); };
ACT.revokeBadge=async d=>{ const reason=prompt(`Désactiver le badge de ${d.n}. Motif (perdu, volé, départ…) :`,'Perdu'); if(reason===null) return; await API.del(`/api/access/badges/${d.id}?reason=${encodeURIComponent(reason)}`); toast('Badge désactivé'); App.reload(); };
ACT.cardsClass=()=>API.pdf(`/api/access/cards?classId=${UI.cl}`);
ACT.cardOne=d=>API.pdf(`/api/access/cards?studentId=${d.id}`);
ACT.newDevice=()=>form('Ajouter un scanner',`${fld('Nom',inp('name','','required placeholder="Portail principal"'))}${fld('Emplacement',inp('location','','placeholder="Entrée rue des Écoles"'))}`,async v=>{ const r=await API.post('/api/access/devices',{name:v.name,location:nn(v.location)});
  sheet(`<div class="paysheet"><div style="display:flex;justify-content:space-between"><h3>Clé du scanner</h3><button class="ibtn" data-close>${ic('x')}</button></div><p>Clé de <b>${esc(r.device.name)}</b>, à saisir dans le scanner :</p><p class="mono" style="font-size:15px;margin:10px 0;word-break:break-all">${esc(r.key)}</p><p class="muted">Elle ne sera plus affichée. Si elle est perdue, retirez ce scanner et ajoutez-en un nouveau.</p>${btn('Fermer','btn-ink btn-lg','data-close')}</div>`); App.reload(); },'Ajouter');
ACT.rmDevice=async d=>{ if(!confirm(`Retirer le scanner « ${d.n} » ? Sa clé ne marchera plus.`)) return; await API.del('/api/access/devices/'+d.id); toast('Scanner retiré'); App.reload(); };
/* On the pupil file. */
function badgePanel(list,id){ const cur=list.find(b=>b.active);
  return panel('Badge',cur?st('ok','Actif'):st('mute','Aucun'),`${cur?`<dl class="kv"><dt>Délivré le</dt><dd>${day(cur.issuedOn)}</dd><dt>Code</dt><dd class="mono">${esc(cur.code.slice(0,6))}…</dd></dl>`:'<p class="muted">Pas de badge actif.</p>'}
  ${list.filter(b=>!b.active).length?`<p class="muted" style="margin-top:6px">${list.filter(b=>!b.active).length} ancien(s) badge(s) désactivé(s).</p>`:''}
  <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:8px">${cur?btn('Imprimer la carte','btn-line',`data-act="cardOne" data-id="${id}"`,'print')+btn('Remplacer','btn-line',`data-act="reissue" data-id="${id}" data-n="cet élève"`)+btn('Désactiver','btn-line',`data-act="revokeBadge" data-id="${cur.id}" data-n="cet élève"`):btn('Délivrer un badge','btn-line',`data-act="issueOne" data-id="${id}"`,'plus')}</div>`); }
