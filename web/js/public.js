/* Pages without sign-in: online pre-registration (with tracking) and the family access creation by SMS code. */
'use strict';
const Pub = {
  shell(body){ $('#login').classList.add('hide'); $('#home').hidden=true; $('#app').hidden=true; $('#family').hidden=true; const p=$('#public'); p.hidden=false;
    p.innerHTML=`<div class="pub"><a class="lg-mast" href="#/" style="text-decoration:none;color:inherit"><img src="img/brand/nece-on-light.png" alt="NECE" width="38" height="36"><span>NANYA ÉTABLISSEMENT</span></a>${body}</div>`; },
  async route(){ const parts=location.hash.slice(2).split('/');
    if(parts[0]==='acces-famille') return this.family();
    const slug=decodeURIComponent(parts[1]||'');
    if(parts[2]==='suivi') return this.track(slug);
    return this.apply(slug); },

  async apply(slug){ let f; try{ f=await API.get(`/api/public/${encodeURIComponent(slug)}/admissions`,{noEst:true}); }catch(e){ return this.shell(`<h1 class="serif">Pré-inscription</h1><p>${esc(e.status===404?'Cet établissement ne prend pas de pré-inscription en ligne.':e.message)}</p>`); }
    this.shell(`<h1 style="font-family:var(--serif);font-weight:400;font-size:38px;margin:0 0 6px">Pré-inscription en ligne</h1><p class="muted" style="margin:0 0 22px">Remplissez ce formulaire. Vous recevrez une référence pour suivre votre dossier. <a href="#/inscription/${esc(slug)}/suivi">Suivre un dossier</a></p>
    <form class="panel paysheet" id="pubForm" style="padding:22px"><div class="grid-form">${fld('Année',pick('yearId',f.years.map(y=>[y.id,y.name]),f.years[0]?.id))}${fld('Classe ou niveau demandé',pick('levelId',f.levels.map(l=>[l.id,l.name]),'','Choisir','required'))}
    ${fld('Nom du candidat',inp('lastName','','required'))}${fld('Prénoms',inp('firstName','','required'))}${fld('Sexe',pick('gender',[['M','Masculin'],['F','Féminin']],'','—'))}${fld('Date de naissance',inp('birthDate','','type="date"'))}${fld('Établissement précédent',inp('previousSchool'),'full')}
    ${fld('Nom du parent ou tuteur',inp('guardianName','','required'))}${fld('Téléphone du parent',inp('guardianPhone','','required inputmode="tel"'))}${fld('E-mail du parent',inp('guardianEmail','','type="email"'))}${fld('Téléphone du candidat (s’il est majeur)',inp('applicantPhone','','inputmode="tel"'))}${fld('Message',area('notes'),'full')}</div>
    ${f.documents.length?`<p class="muted">Pièces à apporter au secrétariat : ${f.documents.map(esc).join(', ')}.</p>`:''}<p class="err" id="fErr"></p>${btn('Envoyer la demande','btn-ink btn-lg','type="submit"')}</form>`);
    $('#pubForm').addEventListener('submit',async e=>{ e.preventDefault(); const v=values(e.target); Object.keys(v).forEach(k=>v[k]=nn(v[k])); err('');
      try{ const r=await API.post(`/api/public/${encodeURIComponent(slug)}/admissions`,v,{noEst:true});
        this.shell(`<h1 style="font-family:var(--serif);font-weight:400;font-size:38px">Demande envoyée</h1><p>Votre référence :</p><p class="mono" style="font-size:28px;margin:8px 0 16px">${esc(r.reference)}</p><p>${esc(r.message||'')}</p><p class="muted">Gardez cette référence. Pour suivre votre dossier, il faudra aussi le téléphone ou l’e-mail du parent indiqué.</p><p>${btn('Suivre mon dossier','btn-line',`onclick="location.hash='#/inscription/${esc(slug)}/suivi'"`)}</p>`); }
      catch(x){ err(x.message); } }); },

  track(slug){ this.shell(`<h1 style="font-family:var(--serif);font-weight:400;font-size:38px;margin:0 0 6px">Suivre une pré-inscription</h1><p class="muted" style="margin:0 0 22px"><a href="#/inscription/${esc(slug)}">Nouvelle demande</a></p>
    <form class="panel paysheet" id="trForm" style="padding:22px">${fld('Référence du dossier',inp('reference','','required'))}${fld('Téléphone ou e-mail du parent indiqué dans la demande',inp('contact','','required'))}<p class="err" id="fErr"></p>${btn('Voir où en est le dossier','btn-ink btn-lg','type="submit"')}</form><div id="trOut" style="margin-top:18px"></div>`);
    $('#trForm').addEventListener('submit',async e=>{ e.preventDefault(); const v=values(e.target); err('');
      try{ const t=await API.get(`/api/public/${encodeURIComponent(slug)}/admissions/${encodeURIComponent(v.reference.trim())}`+q({contact:v.contact.trim()}),{noEst:true});
        $('#trOut').innerHTML=panel(esc(t.applicant),esc(t.level),`<p style="font-size:20px;margin:4px 0">${esc(lab(L.adm,t.status))}</p><p>${esc(t.message||'')}</p>${t.testOn?`<p>Test d’entrée le <b>${day(t.testOn)}</b>.</p>`:''}${t.documentsMissing?.length?`<p>Pièces encore attendues : ${t.documentsMissing.map(esc).join(', ')}.</p>`:''}`); }
      catch(x){ err(x.status===404?'Aucun dossier ne correspond à cette référence et à ce contact.':x.message); } }); },

  family(){ this.shell(`<h1 style="font-family:var(--serif);font-weight:400;font-size:38px;margin:0 0 6px">Créer mon accès parent</h1><p class="muted" style="margin:0 0 22px">Utilisez le numéro de téléphone donné à l’école lors de l’inscription. Vous recevrez un code par SMS.</p>
    <form class="panel paysheet" id="faForm" style="padding:22px">${fld('Pays',pick('countryCode',[['TG','Togo (+228)'],['BI','Burundi (+257)']],'TG'))}${fld('Numéro de téléphone',inp('phone','','required inputmode="tel"'))}<p class="err" id="fErr"></p>${btn('Recevoir le code','btn-ink btn-lg','type="submit"')}</form>`);
    $('#faForm').addEventListener('submit',async e=>{ e.preventDefault(); const v=values(e.target); err('');
      try{ await API.post('/api/auth/signup/code',v,{noEst:true}); this.familyCode(v); }catch(x){ err(x.message); } }); },
  familyCode(c){ this.shell(`<h1 style="font-family:var(--serif);font-weight:400;font-size:38px;margin:0 0 6px">Saisissez le code</h1><p class="muted" style="margin:0 0 22px">Si ce numéro est connu de l’école, un code vient d’être envoyé par SMS. Il est valable 15 minutes.</p>
    <form class="panel paysheet" id="fcForm" style="padding:22px">${fld('Code reçu par SMS',inp('code','','required inputmode="numeric" autocomplete="one-time-code"'))}${fld('Votre nom',inp('name','','required'))}${fld('Choisissez un mot de passe (8 caractères au moins)','<input name="password" type="password" minlength="8" required>')}<p class="err" id="fErr"></p>${btn('Créer mon accès','btn-ink btn-lg','type="submit"')}</form>`);
    $('#fcForm').addEventListener('submit',async e=>{ e.preventDefault(); const v=values(e.target); err('');
      try{ const r=await API.post('/api/auth/signup/verify',{...c,...v},{noEst:true}); API.token=r.token; localStorage.setItem('nanya.uid',r.account.id); App.me=r.account; history.replaceState(null,'','#/'); $('#public').hidden=true; await App.enter(); App.settle(); }
      catch(x){ err(x.message); } }); },
};
