/* Landing page, shown before sign-in: what the application does, for whom, and how to get in. */
'use strict';
const PHONE={tel:'+22893749566',label:'+228 93 74 95 66'}, MAIL='info@nanya-nece.com';
const PHONE_IC='<svg class="i" viewBox="0 0 24 24"><path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2"/></svg>';
const MAIL_IC='<svg class="i" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg>';
const Home = {
  show(){
    $('#login').classList.add('hide'); $('#app').hidden=true; $('#family').hidden=true; $('#public').hidden=true;
    const h=$('#home'); h.hidden=false; document.title='Nanya Établissement';
    if(h.dataset.ready) return window.scrollTo({top:0,behavior:'instant'});
    h.dataset.ready='1';

    const features=[
      ['users','Inscriptions et dossiers','Pré-inscription en ligne, admission, dossier complet de chaque élève et de sa famille.'],
      ['cal','Emplois du temps et présences','Les cours de la semaine, l’appel en classe et un SMS à la famille en cas d’absence.'],
      ['grade','Notes et bulletins','Saisie des notes par les enseignants, bulletins en PDF, jurys et relevés à l’université.'],
      ['money','Frais et paiements','Caisse, bordereaux bancaires et paiement en ligne. Chaque échéance a sa couleur : vert, jaune, rouge.'],
      ['msg','Espace parents et élèves','Notes, absences, devoirs, emploi du temps et paiements, sur le téléphone.'],
      ['lock','Contrôle des entrées','Un badge par élève, vérifié au portail. Les retards de paiement peuvent bloquer l’entrée.'],
      ['redo','Accessible hors connexion','Sans réseau, l’application s’ouvre et montre les dernières données. L’appel et les notes saisis hors ligne sont envoyés et tout est actualisé dès le retour de la connexion.'],
      ['shield','Base de données de secours','Une copie de la base suit l’originale en permanence. Si la base principale tombe, les données restent consultables et la copie prend le relais.'],
    ];
    const people=[
      ['La direction','Une vue d’ensemble : effectifs, présences, résultats et encaissements du jour.'],
      ['Le secrétariat et la comptabilité','Les inscriptions, la caisse, les impayés et les relances, au même endroit.'],
      ['Les enseignants','Leur journée, leurs classes, l’appel et la saisie des notes. Rien d’autre.'],
      ['Les parents et les élèves','Ce qui concerne leur enfant ou eux-mêmes, dès que l’école le publie.'],
    ];
    const steps=[
      ['L’établissement vous ouvre un accès','Le personnel reçoit son compte du secrétariat. Un parent crée le sien avec le numéro de téléphone donné à l’école.'],
      ['Vous vous connectez','Avec votre e-mail ou votre numéro de téléphone, et votre mot de passe.'],
      ['Vous arrivez dans votre espace','Chacun ne voit que ce que son rôle lui permet.'],
    ];

    h.innerHTML=`
    <header class="hm-bar"><div class="hm-in">
      <a class="hm-brand" href="#/"><img src="img/brand/nece-on-light.png" alt="" width="34" height="32"><span>NANYA ÉTABLISSEMENT</span></a>
      <nav class="hm-nav"><a href="#hm-features">Fonctionnalités</a><a href="#hm-people">Pour qui</a><a href="#hm-steps">Comment ça marche</a><a href="#hm-contact">Contact</a></nav>
      <a class="btn btn-ink" href="#/connexion">Se connecter</a>
    </div></header>

    <section class="hm-hero"><div class="hm-in">
      <div class="hm-copy">
        <p class="hm-eyebrow">Gestion scolaire et universitaire</p>
        <h1>Toute la vie de l’école, <em>du premier jour de maternelle</em> jusqu’au jury de licence.</h1>
        <p class="hm-lead">Un seul outil pour la direction, le secrétariat, la comptabilité, les enseignants et les familles. Chacun y retrouve ce qui le concerne.</p>
        <div class="hm-cta"><a class="btn btn-ink btn-lg" href="#/connexion">Se connecter</a><a class="btn btn-line btn-lg" href="#hm-contact">Nous contacter</a></div>
      </div>
      <div class="hm-pics" aria-hidden="true"><div class="ph-a"></div><div class="ph-b"></div><div class="ph-c"></div></div>
    </div></section>

    <section class="hm-cycles"><div class="hm-in"><ol>${['Préscolaire','Primaire','Collège','Lycée','Université'].map((c,i)=>`<li><b>0${i+1}</b>${c}</li>`).join('')}</ol></div></section>

    <section class="hm-stats"><div class="hm-in">
      <div><b data-count="5">0</b><span>cycles, du préscolaire à l’université</span></div>
      <div><b data-count="6">0</b><span>grands modules à activer selon vos besoins</span></div>
      <div><b data-count="2">0</b><span>pays : Togo et Burundi, en FCFA et en FBu</span></div>
      <div><b data-count="1">0</b><span>seul outil pour toute l’équipe et les familles</span></div>
    </div></section>

    <section class="hm-sec" id="hm-features"><div class="hm-in">
      <h2>Ce que fait l’application</h2>
      <p class="hm-sub">Chaque établissement active les modules dont il a besoin.</p>
      <div class="hm-grid">${features.map(([i,t,d])=>`<article><span class="hm-ic">${ic(i)}</span><h3>${t}</h3><p>${d}</p></article>`).join('')}</div>
    </div></section>

    <section class="hm-sec hm-alt" id="hm-people"><div class="hm-in hm-split">
      <div><h2>Pour qui ?</h2><p class="hm-sub">Pour toute l’école, de la maternelle à l’université, au Togo et au Burundi.</p></div>
      <dl class="hm-people">${people.map(([t,d])=>`<div><dt>${t}</dt><dd>${d}</dd></div>`).join('')}</dl>
    </div></section>

    <section class="hm-sec" id="hm-steps"><div class="hm-in">
      <h2>Comment ça marche</h2>
      <ol class="hm-steps">${steps.map(([t,d],i)=>`<li><b>${i+1}</b><h3>${t}</h3><p>${d}</p></li>`).join('')}</ol>
    </div></section>

    <section class="hm-end" id="hm-contact"><div class="hm-in">
      <h2>Votre établissement est intéressé ?</h2>
      <p class="hm-end-lead">Parlons de vos besoins : une démonstration, les modules adaptés à votre école, la mise en place.</p>
      <div class="hm-contacts">
        <a class="hm-contact" href="tel:${PHONE.tel}"><span class="hm-ic">${PHONE_IC}</span><span><small>Appelez-nous</small><b>${PHONE.label}</b></span></a>
        <a class="hm-contact" href="mailto:${MAIL}?subject=${encodeURIComponent('Demande d’information : Nanya Établissement')}"><span class="hm-ic">${MAIL_IC}</span><span><small>Écrivez-nous</small><b>${MAIL}</b></span></a>
      </div>
      <p class="hm-end-acc">Vous avez déjà un accès ? <a href="#/connexion">Se connecter</a> · Parent : <a href="#/acces-famille">créer mon accès</a></p>
      <p class="muted">Mot de passe oublié ou pré-inscription : adressez-vous au secrétariat de votre établissement.</p>
    </div></section>

    <footer class="hm-foot"><div class="hm-in"><span>Nanya Établissement</span><span>Togo · Burundi</span><span><a href="tel:${PHONE.tel}">${PHONE.label}</a> · <a href="mailto:${MAIL}">${MAIL}</a></span></div></footer>`;

    this.animate(h);
    // In-page links scroll without touching the router.
    h.querySelectorAll('a[href^="#hm-"]').forEach(a=>a.addEventListener('click',e=>{ e.preventDefault(); $(a.getAttribute('href')).scrollIntoView({behavior:'smooth'}); }));
    window.scrollTo({top:0,behavior:'instant'});
  },

  /** Scroll effects: elements rise into view, figures count up, photos drift, the bar settles. */
  animate(h){
    const calm=matchMedia('(prefers-reduced-motion: reduce)').matches;
    const groups=['.hm-sec h2','.hm-sub','.hm-grid article','.hm-people>div','.hm-steps li','.hm-stats>.hm-in>div','.hm-cycles li','.hm-end h2','.hm-end-lead','.hm-contact','.hm-end p:not(.hm-end-lead)'];
    groups.forEach(sel=>h.querySelectorAll(sel).forEach((el,i)=>{ el.classList.add('rv'); el.style.setProperty('--i',[...el.parentElement.children].indexOf(el)); }));
    const count=el=>{ const n=+el.dataset.count; if(calm){ el.textContent=n; return; } const t0=performance.now(), d=900;
      const step=t=>{ const k=Math.min(1,(t-t0)/d); el.textContent=Math.round(n*(1-Math.pow(1-k,3))); if(k<1) requestAnimationFrame(step); }; requestAnimationFrame(step); };
    if(calm||!('IntersectionObserver' in window)){ h.querySelectorAll('.rv').forEach(el=>el.classList.add('in')); h.querySelectorAll('[data-count]').forEach(count); return; }
    const io=new IntersectionObserver(es=>es.forEach(e=>{ if(!e.isIntersecting) return; e.target.classList.add('in'); e.target.querySelectorAll?.('[data-count]').forEach(count); io.unobserve(e.target); }),{threshold:.15,rootMargin:'0px 0px -40px 0px'});
    h.querySelectorAll('.rv').forEach(el=>io.observe(el));
    const bar=h.querySelector('.hm-bar'), pics=[...h.querySelectorAll('.hm-pics>div')];
    let busy=false;
    const onScroll=()=>{ if(busy||h.hidden) return; busy=true; requestAnimationFrame(()=>{ const y=scrollY;
      bar.classList.toggle('scrolled',y>8);
      if(y<900) pics.forEach((p,i)=>p.style.transform=`translateY(${y*(i?-.06:.04)}px)`);
      busy=false; }); };
    addEventListener('scroll',onScroll,{passive:true}); onScroll();
  },
};
