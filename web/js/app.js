/* Shell: sign-in, spaces (office, teacher, family), navigation, notifications. */
'use strict';

const App = {
  me:null, E:null, list:[], space:'office',
  can(p){ return !!this.me?.superAdmin || !!this.E?.permissions?.includes(p); },
  has(m){ return !!this.E?.modules?.includes(m); },
  role(r){ return !!this.E?.roles?.includes(r); },
  get uni(){ return this.E?.kind==='UNIVERSITY'; },
  money(v){ return v===null||v===undefined?'—':`${Number(v).toLocaleString('fr-FR',{maximumFractionDigits:0})} ${this.E?.currencyCode==='XOF'?'FCFA':this.E?.currencyCode==='BIF'?'FBu':(this.E?.currencyCode||'')}`; },

  async start(){
    if(location.hash.startsWith('#/inscription/')||location.hash.startsWith('#/acces-famille')) return Pub.route();
    if(!API.token) return location.hash==='#/connexion'?this.showLogin():Home.show();
    try{ this.me=await API.get('/api/me',{noEst:true}); }catch{ return location.hash==='#/connexion'?this.showLogin():Home.show(); }
    if(!navigator.onLine&&Session.expired) return this.signOut('Votre session est terminée sur cet appareil. Reconnectez-vous dès que vous avez internet.');
    Offline.paint(); setTimeout(()=>Offline.tick(),1500);
    if(this.me.mustChangePassword) return this.showPasswordChange(true);
    await this.enter();
  },
  async enter(){
    this.list=this.me.establishments;
    if(this.me.superAdmin){ // a super administrator sees every establishment, with every permission
      const all=await API.get('/api/establishments',{noEst:true});
      this.list=all.map(e=>this.list.find(x=>x.id===e.id)||{id:e.id,slug:e.slug,name:e.name,kind:e.kind,countryCode:e.countryCode,currencyCode:e.currencyCode,modules:e.modules,roles:[],permissions:[]});
    }
    if(!this.list.length&&!this.me.superAdmin){ return this.showLogin("Ce compte n'est rattaché à aucun établissement. Contactez le secrétariat."); }
    // A super administrator is attached to no establishment: without a choice, they stay at group level (E is null).
    this.E=this.list.find(e=>e.slug===API.est)||(this.me.superAdmin?null:this.list[0]); API.est=this.E?.slug||null;
    // A person with several roles may have several spaces (a teacher who is also a parent...): the last one used is kept.
    const sp=this.spaces(), saved=localStorage.getItem('nanya.space');
    this.space=sp.includes(saved)?saved:sp[0];
    $('#login').classList.add('hide'); $('#public').hidden=true; $('#home').hidden=true;
    $('#app').hidden=this.space==='family'; $('#family').hidden=this.space!=='family';
    document.body.className=this.space==='office'?'r-admin':this.space==='teacher'?'r-teacher':(this.role('PARENT')?'r-parent':this.uni?'r-univ':'r-lycee');
    const who=`${av(this.me.name)}<div><b>${esc(this.me.name)}</b><small>${esc(this.who())}</small></div>`;
    $('#meA').innerHTML=who; $('#meF').innerHTML=who;
    $('#gSearch').parentElement.style.visibility=this.E&&this.can('students.view')?'':'hidden';
    $('#sbCtx').innerHTML=(this.me.superAdmin?`<label>Établissement affiché</label>${sel('est',[['','Tous les établissements'],...this.list.map(e=>[e.slug,e.name])],this.E?.slug||'')}`:this.list.length>1?`<label>Établissement</label>${sel('est',this.list.map(e=>[e.slug,e.name]),this.E.slug)}`:`<b>${esc(this.E.name)}</b>${esc(L.kind[this.E.kind]||'')}`)+this.switcher();
    $('#sbFoot').innerHTML=`Nanya Établissement<br>${esc(this.E?.name||'Tous les établissements')}`;
    if(!location.hash||location.hash==='#'||location.hash==='#/'||location.hash==='#/connexion') location.hash='#/'+this.home();
    else this.route();
    this.bell();
  },
  /** What the person is here: super administrator, administrator of some areas, and/or their roles. */
  who(){ const r=(this.E?.roles||[]).map(x=>L.role[x]);
    if(this.me.superAdmin) r.unshift('Super administrateur');
    else if(this.me.admin&&this.E.administered) r.unshift('Administrateur · '+this.me.admin.domainLabels.join(', '));
    return r.join(', '); },
  /** Group level: a super administrator who has not opened an establishment. */
  get atGroup(){ return !!this.me?.superAdmin&&!this.E; },
  /** Opens an establishment ('' = back to all of them, super administrators only). */
  open(slug){ API.est=slug||null; this.E=this.list.find(e=>e.slug===slug)||null; closeAll(); history.replaceState(null,'',location.pathname); return this.enter(); },
  home(){ return this.atGroup?'groupe':this.space==='office'?(this.can('dashboard.view')?'accueil':this.can('students.view')?'eleves':this.can('billing.view')?'caisse':this.has('ACCESS')&&this.can('access.scan')?'controle':'compte'):this.space==='teacher'?'jour':'f-accueil'; },
  spaces(){ const r=this.E?.roles||[], s=[];
    if(this.me.superAdmin||this.E.administered||r.some(x=>OFFICE.includes(x))) s.push('office');
    if(r.includes('TEACHER')) s.push('teacher');
    if(r.includes('PARENT')||r.includes('STUDENT')) s.push('family');
    return s.length?s:['family']; },
  spaceName(s){ return {office:'Bureau',teacher:'Espace enseignant',family:this.role('PARENT')?'Espace parent':'Espace élève'}[s]; },
  switcher(){ const sp=this.spaces(); if(sp.length<2) return '';
    return `<div class="spaces"><label>Mon espace</label>${sp.map(x=>`<button class="${x===this.space?'on':''}" data-act="space" data-s="${x}">${esc(this.spaceName(x))}</button>`).join('')}</div>`; },

  nav(){
    const c=p=>this.can(p), m=k=>this.has(k);
    if(this.space==='teacher') return [['Mon travail',[['jour','Ma journée','home'],['classes','Mes classes','users'],['edt','Emploi du temps','cal'],['annonces','Annonces','msg']]],['Compte',[['compte','Mon compte','shield']]]];
    if(this.atGroup) return [['Groupe',[['groupe','Vue du groupe','layers'],['etablissements','Établissements et modules','build'],['administrateurs','Administrateurs','shield']]],['Compte',[['compte','Mon compte','shield']]]];
    return [
      ['Pilotage',[c('dashboard.view')&&['accueil','Vue d’ensemble','home'],this.me.superAdmin&&['groupe','Vue du groupe','layers'],this.me.superAdmin&&['etablissements','Établissements et modules','build'],this.me.superAdmin&&['administrateurs','Administrateurs','shield']]],
      ['Scolarité',[c('students.view')&&['eleves','Élèves','users'],c('admissions.manage')&&['admissions','Admissions','inbox'],c('students.manage')&&['import','Importer des élèves','up']]],
      ['Pédagogie',m('ACADEMICS')?[(c('curriculum.manage')||c('structure.view'))&&['programmes','Matières et programmes','book'],c('structure.view')&&['edt','Emplois du temps','cal'],(c('attendance.view')||c('attendance.record'))&&['presences','Présences','roll'],(c('grades.view')||c('grades.enter'))&&['notes','Notes','grade'],c('grades.view')&&['resultats','Résultats et bulletins','chart'],c('results.deliberate')&&['deliberations','Délibérations','check'],c('teachers.presence')&&['heures','Présence des enseignants','task'],m('PRESCHOOL')&&c('attendance.record')&&['competences','Préscolaire','star']]:[]],
      ['Université',m('UNIVERSITY')?[['universite','Facultés, filières, UE','grad'],c('university.jury')&&['jurys','Jurys de semestre','check']]:[]],
      ['Entrées',m('ACCESS')?[c('access.scan')&&['controle','Contrôle d’accès','lock'],(c('access.manage')||c('access.view'))&&['badges',c('access.manage')?'Badges et scanners':'Journal des passages','users']]:[]],
      ['Finances',m('FINANCE')?[c('billing.view')&&['echeances','Échéances','cal'],c('fees.manage')&&['frais','Frais et facturation','doc'],c('payments.record')&&['caisse','Caisse','money'],c('billing.view')&&['bordereaux','Bordereaux bancaires','inbox'],c('bank.reconcile')&&['releves','Relevés bancaires','book'],c('billing.view')&&['impayes','Impayés','bell'],c('finance.reports')&&['rapport','Rapport du jour','chart']]:[]],
      ['Personnes',[c('staff.view')&&['personnel','Personnel','staff'],c('members.view')&&['comptes','Comptes et rôles','shield']]],
      ['Réglages',[c('structure.view')&&['structure','Années, classes, salles','build'],c('establishment.update')&&['etablissement','Établissement','home'],c('curriculum.manage')&&m('ACADEMICS')&&['bulletins','Modèle de bulletin','print'],c('members.manage')&&['annonces','Annonces','msg'],c('audit.view')&&['journal','Journal des actions','doc'],['compte','Mon compte','shield']]],
    ].map(([t,items])=>[t,items.filter(Boolean)]).filter(([,items])=>items.length);
  },
  ftabs(){ const t=[['f-accueil','Accueil','home']];
    if(this.has('ACADEMICS')) t.push(['f-notes','Notes','grade'],['f-edt','Emploi du temps','cal'],['f-devoirs','Devoirs','task'],['f-presences','Absences','roll']);
    if(this.has('FINANCE')) t.push(['f-paiements','Paiements','money']);
    t.push(['compte','Compte','shield']); return t; },

  async route(){
    if(location.hash.startsWith('#/inscription/')||location.hash.startsWith('#/acces-famille')) return Pub.route();
    if(!this.me) return this.start();
    closeAll();
    const [name,...args]=location.hash.slice(2).split('/').map(decodeURIComponent);
    let k=V[name]?name:this.home();
    // At group level only the group's screens exist: the others need an open establishment.
    if(this.atGroup&&!this.nav().some(([,items])=>items.some(i=>i[0]===k))) k=this.home();
    if(this.space==='family'){
      const tabs=this.ftabs(), cur=tabs.some(t=>t[0]===k)?k:'f-accueil';
      $('#fTabs').innerHTML=tabs.map(([x,t])=>`<button class="f-tab ${x===cur?'on':''}" data-go="${x}">${t}</button>`).join('');
      $('#fNav').innerHTML=tabs.map(([x,t,i])=>`<button class="${x===cur?'on':''}" data-go="${x}">${ic(i)}${t}</button>`).join('');
      $('#fSpace').textContent=this.spaceName('family');
      if(this.spaces().length>1) $('#fTabs').insertAdjacentHTML('beforeend',this.spaces().filter(x=>x!=='family').map(x=>`<button class="f-tab f-other" data-act="space" data-s="${x}">${esc(this.spaceName(x))}</button>`).join(''));
      return this.paint($('#fview'),k,args);
    }
    const nav=this.nav(), base=k.split('-')[0];
    $('#nav').innerHTML=nav.map(([t,items])=>`<div class="nav-g"><h6>${t}</h6>${items.map(([x,l,i])=>`<button class="nav-a ${x===k||x===base?'on':''}" data-go="${x}">${ic(i)}${l}</button>`).join('')}</div>`).join('');
    return this.paint($('#view'),k,args);
  },
  async paint(el,k,args){
    this.current=[el,k,args]; this.dirty=false; el.innerHTML=loading();
    try{ await V[k](el,...args); countUp(el); }
    catch(e){ if(e.status!==401) el.innerHTML=`${head('Erreur','Impossible d’afficher cette page')}${panel('Ce qui s’est passé','',`<p>${esc(e.message)}</p>`)}`; }
    window.scrollTo({top:0,behavior:'instant'});
  },
  /** Repaints the current screen in place (after a change). */
  /** Repaints after a background update, unless the person is in the middle of something. */
  quiet(){ if(!this.me||this.dirty||$('#modal').classList.contains('on')||document.activeElement?.matches('#view input,#view textarea,#fview input,#fview textarea')) return; return this.reload(); },
  async reload(){ if(!this.current) return; this.dirty=false; const [el,k,args]=this.current; const y=scrollY; STILL=true; try{ await V[k](el,...args); }catch(e){ toast(e.message); } STILL=false; window.scrollTo({top:y,behavior:'instant'}); },
  go(path){ if(location.hash==='#/'+path) this.route(); else location.hash='#/'+path; },

  /* ---------- Sign-in ---------- */
  showLogin(msg=''){
    this.me=null; $('#app').hidden=true; $('#family').hidden=true; $('#public').hidden=true; $('#home').hidden=true; $('#login').classList.remove('hide');
    $('#lgPane').innerHTML=`<form id="lgForm" autocomplete="on">
      <a class="lg-back" href="#/">← Retour à l’accueil</a>
      <div><h3>Connexion</h3><p class="sub">Avec votre e-mail ou votre numéro de téléphone.</p></div>
      <div class="field"><label for="lgId">Identifiant</label><input id="lgId" name="identifier" autocomplete="username" required></div>
      <div class="field"><label for="lgPw">Mot de passe</label><input id="lgPw" name="password" type="password" autocomplete="current-password" required></div>
      <label class="chk lg-keep"><input type="checkbox" id="lgKeep" checked><span><b>Rester connecté sur cet appareil</b><small>L’application s’ouvre ensuite sans mot de passe, même sans internet. À décocher sur un ordinateur partagé.</small></span></label>
      <p class="lg-msg" id="lgMsg">${esc(msg||(navigator.onLine?'':'Pas de connexion : il faut internet pour se connecter la première fois.'))}</p>
      <button class="btn btn-ink btn-lg" type="submit" id="lgBtn">Se connecter</button>
      <div class="lg-links"><a href="#/acces-famille">Parent : créer mon accès</a><span class="muted">Mot de passe oublié : voyez le secrétariat</span></div>
      <div class="lg-install">${Install.button('btn-text')}</div>
    </form>`;
    $('#lgForm').addEventListener('submit',async e=>{ e.preventDefault(); const b=$('#lgBtn'); b.disabled=true; b.textContent='Connexion…';
      try{ const r=await API.post('/api/auth/login',{identifier:$('#lgId').value.trim(),password:$('#lgPw').value,remember:$('#lgKeep').checked},{noEst:true});
        API.token=r.token; this.me=r.account; localStorage.setItem('nanya.uid',r.account.id); if(this.me.superAdmin) API.est=null; if(this.me.mustChangePassword) return this.showPasswordChange(true); history.replaceState(null,'',location.pathname); await this.enter(); this.settle(); }
      catch(x){ $('#lgMsg').textContent=x.status===401||x.status===400?'Identifiant ou mot de passe incorrect.':x.message; }
      finally{ b.disabled=false; b.textContent='Se connecter'; } });
    $('#lgId').focus();
  },
  /** After sign-in: ask the browser to keep the data, then download it. */
  settle(){ if(Session.remembered) navigator.storage?.persist?.().catch(()=>{}); setTimeout(()=>Offline.refresh(),800); },
  showPasswordChange(first){
    $('#login').classList.remove('hide'); $('#app').hidden=true; $('#family').hidden=true; $('#home').hidden=true;
    $('#lgPane').innerHTML=`<form id="pwForm"><div><h3>${first?'Choisissez votre mot de passe':'Changer de mot de passe'}</h3><p class="sub">${first?'Le mot de passe reçu est provisoire. Choisissez le vôtre (8 caractères au moins).':''}</p></div>
      <div class="field"><label>Mot de passe actuel</label><input name="currentPassword" type="password" required></div>
      <div class="field"><label>Nouveau mot de passe</label><input name="newPassword" type="password" minlength="8" required></div>
      <p class="lg-msg" id="lgMsg"></p><button class="btn btn-ink btn-lg" type="submit">Enregistrer</button></form>`;
    $('#pwForm').addEventListener('submit',async e=>{ e.preventDefault(); try{ await API.post('/api/me/password',values(e.target),{noEst:true}); this.me=await API.get('/api/me',{noEst:true}); toast('Mot de passe enregistré'); await this.enter(); this.settle(); }catch(x){ $('#lgMsg').textContent=x.message; } });
  },
  signOut(msg){ Offline.forget(); localStorage.removeItem('nanya.uid'); API.token=null; this.me=null; this.E=null; history.replaceState(null,'',location.pathname+'#/connexion'); this.showLogin(msg||''); },

  /* ---------- Notifications ---------- */
  async bell(){ try{ const n=(await API.get('/api/notifications/unread-count')).count; $$('[data-bell] .dot').forEach(d=>{ d.hidden=!n; d.textContent=n>9?'9+':n; }); }catch{} },
  async openBell(){ const list=await API.get('/api/notifications');
    $('#notif').innerHTML=`<header><h3>Notifications</h3><button class="ibtn" data-close>${ic('x')}</button></header>${list.length?list.slice(0,30).map(n=>`<button class="nt ${n.read?'':'new'}" data-act="readNote" data-id="${n.id}"><time>${when(n.at)}</time><p><b>${esc(n.title)}</b></p>${n.message?`<small>${esc(n.message)}</small>`:''}</button>`).join(''):'<p class="muted" style="padding:16px">Aucune notification.</p>'}${list.some(n=>!n.read)?`<div style="padding:12px 16px">${btn('Tout marquer comme lu','btn-line','data-act="readAll"')}</div>`:''}`;
    openLayer('#notif'); },
};
ACT.space=d=>{ localStorage.setItem('nanya.space',d.s); closeAll(); history.replaceState(null,'',location.pathname); App.enter(); };
ACT.readNote=async d=>{ await API.post(`/api/notifications/${d.id}/read`); App.bell(); App.openBell(); };
ACT.readAll=async()=>{ await API.post('/api/notifications/read-all'); App.bell(); closeAll(); };

/* ---------- My account ---------- */
V.compte=async el=>{ const m=App.me;
  el.innerHTML=`${head('Compte','Mon compte')}<div class="cols c-11">${panel('Mes informations','',`<dl class="kv"><dt>Nom</dt><dd>${esc(m.name)}</dd><dt>E-mail</dt><dd>${esc(m.email||'—')}</dd><dt>Téléphone</dt><dd>${esc(m.phone||'—')}</dd><dt>Établissement</dt><dd>${m.superAdmin?'Tous, sans rattachement':esc(App.E.name)}</dd><dt>Rôles</dt><dd>${esc(App.who()||'—')}</dd></dl>`)}
  ${await Offline.card()}
  ${Install.installed?'':panel('Application','Téléphone, tablette, ordinateur',`<p style="margin-top:0">Installez Nanya pour l’ouvrir depuis l’écran d’accueil ou le bureau, comme une application, sans taper l’adresse.</p>${Install.button('btn-ink')}`)}
  ${panel('Mot de passe','8 caractères au moins',`<form class="paysheet" data-form="pw" style="padding:0">${fld('Mot de passe actuel','<input name="currentPassword" type="password" required>')}${fld('Nouveau mot de passe','<input name="newPassword" type="password" minlength="8" required>')}<p class="err" id="fErr"></p>${btn('Changer le mot de passe','btn-ink','type="submit"')}</form>`)}</div>`; };
FORMS.pw=async v=>{ await API.post('/api/me/password',v,{noEst:true}); toast('Mot de passe changé : vos autres appareils devront se reconnecter'); App.reload(); };

/* ---------- Events ---------- */
document.addEventListener('click',async e=>{ const t=e.target;
  if(t.id==='scrim'||t.id==='modal'||t.closest('[data-close]')){ closeAll(); return; }
  if(t.closest('[data-logout]')){ const n=(await Offline.pending()).length;
    if((n||!navigator.onLine)&&!confirm(`${n?`${n} enregistrement(s) pas encore envoyé(s) : ils partiront à votre prochaine connexion sur cet appareil.\n`:''}${navigator.onLine?'':'Vous êtes hors connexion : il faudra internet pour vous reconnecter.\n'}Se déconnecter quand même ?`)) return;
    App.signOut(); return; }
  if(t.closest('[data-bell]')){ App.openBell(); return; }
  if(t.closest('#burger')){ $('#side').classList.add('on'); $('#scrim').classList.add('on'); return; }
  const g=t.closest('[data-go]'); if(g){ App.go(g.dataset.go); return; }
  const a=t.closest('[data-act]'); if(a&&ACT[a.dataset.act]){ e.preventDefault(); if(a.disabled) return; a.disabled=true;
    try{ await ACT[a.dataset.act](a.dataset,a); }catch(x){ if(x.status!==401) toast(x.message); } finally{ a.disabled=false; } }
});
document.addEventListener('submit',async e=>{ const f=e.target.closest('[data-form]'); if(!f||!FORMS[f.dataset.form]) return; e.preventDefault();
  const b=f.querySelector('[type=submit]'); if(b) b.disabled=true; err('');
  try{ await FORMS[f.dataset.form](values(f),f); }catch(x){ err(x.message); } finally{ if(b) b.disabled=false; } });
document.addEventListener('change',e=>{ const u=e.target.dataset.ui; if(!u) return;
  if(u==='est'){ App.open(e.target.value); return; }
  UI[u]=e.target.value; App.reload(); });
document.addEventListener('input',e=>{ if(e.target.closest('#view form[data-form]')) App.dirty=true; });
document.addEventListener('keydown',e=>{ if(e.key==='Escape') closeAll(); });
$('#gSearch').addEventListener('keydown',e=>{ if(e.key==='Enter'&&App.can('students.view')){ UI.q=e.target.value.trim(); e.target.blur(); App.go('eleves'); } });
window.addEventListener('hashchange',()=>App.route());
App.start();
