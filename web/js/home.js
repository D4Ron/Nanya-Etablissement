/*
 * Landing page, shown before sign-in: what the application does, for whom, and how to get in.
 * web/js/home.js and demo/js/home.js are the same file (as are web/home.css and demo/home.css);
 * the demo sets Home.demo in demo/js/landing.js.
 */
'use strict';
const PHONE={tel:'+22893749566',label:'+228 93 74 95 66'}, MAIL='info@nanya-nece.com';
const PHONE_IC='<svg class="i" viewBox="0 0 24 24"><path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2"/></svg>';
const MAIL_IC='<svg class="i" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg>';
const TICK='<svg class="hm-tick" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>';

const Home = {
  demo:false,

  show(){
    ['#login','#public','#app','#family'].forEach(s=>{ const el=$(s); if(!el) return; if(s==='#login') el.classList.add('hide'); else el.hidden=true; });
    const h=$('#home'); h.hidden=false; document.body.classList.add('at-home'); document.title='Nanya Établissement';
    window.scrollTo({top:0,behavior:'instant'});
    if(h.dataset.ready){ this.measure?.(); return; }
    h.dataset.ready='1'; h.innerHTML=this.html(); this.animate(h);
  },
  hide(){ $('#home').hidden=true; document.body.classList.remove('at-home'); },

  /* ---------------- content ---------------- */
  html(){
    const words=(t,em)=>t.split(' ').map(w=>`<span class="w"><span>${em?`<em>${w}</em>`:w}</span></span>`).join(' ');
    const roll=[['Afi Kouma','ok','Présente'],['Komla Adjavon','ok','Présent'],['Essi Lawson','late','Absente'],['Yao Agbeko','ok','Présent']];
    const rollCard=`<div class="hm-ui ui-roll"><header><b>Appel du matin</b><small>3e A</small></header><ul>${roll.map(([n,s,l],i)=>`<li class="${s}" style="--n:${i}"><span>${n}</span><i>${s==='ok'?TICK:''}${l}</i></li>`).join('')}</ul></div>`;
    const sms=`<div class="hm-ui ui-sms">${ic('msg')}<p><b>SMS à la famille</b>Essi est absente ce matin.</p></div>`;

    const cycles=[
      ['prescolaire','Préscolaire','Pas de notes : un livret où chaque compétence est acquise, en cours ou à revoir.'],
      ['hero','Primaire','L’appel du matin, les compositions, un bulletin à chaque période.'],
      ['salle','Collège','Un professeur par matière, des coefficients, un emploi du temps par classe.'],
      ['campus','Lycée','Les moyennes, les rangs, puis la délibération de fin d’année.'],
      ['universite','Université','Des UE, des crédits, la compensation et le jury de semestre.'],
    ];
    const marks=[['Mathématiques','14,5',72],['Français','12',60],['SVT','15,5',78],['Histoire-Géo','13',65]];
    const fees=[['1re tranche','Payée','g',100],['2e tranche','À payer bientôt','y',55],['3e tranche','En retard','r',18]];
    const shows=[
      ['L’appel se fait en classe, la famille le sait aussitôt.','L’enseignant coche sa liste sur son téléphone. Une absence ou un retard part par SMS aux parents.',`<div class="hm-duo">${rollCard}${sms}</div>`],
      ['Les notes entrent une fois. Le bulletin est prêt.','Chaque professeur saisit ses notes. Les moyennes, les coefficients et les rangs se calculent, et le bulletin sort en PDF.',`<div class="hm-ui ui-marks"><header><b>Bulletin du 1er trimestre</b><small>Afi Kouma</small></header><ul>${marks.map(([m,n,w],i)=>`<li style="--n:${i};--w:${w}%"><span>${m}</span><u></u><b>${n}</b></li>`).join('')}</ul><footer><span>Moyenne générale</span><b data-count="13.75" data-dec="2">13,75</b></footer></div>`],
      ['Vert, jaune, rouge : les frais se lisent d’un coup d’œil.','La caisse, les bordereaux bancaires et le paiement en ligne remplissent le même compte. Chacun voit où il en est avant l’échéance.',`<div class="hm-ui ui-fees"><header><b>Frais de scolarité</b><small>Année en cours</small></header><ul>${fees.map(([t,s,c,w],i)=>`<li class="${c}" style="--n:${i};--w:${w}%"><span>${t}</span><i>${s}</i><u></u></li>`).join('')}</ul></div>`],
      ['Les parents suivent tout depuis leur téléphone.','Notes, absences, devoirs, emploi du temps et paiements, dès que l’école les publie.',`<div class="hm-phone"><div class="hm-screen"><p class="hm-hello">Bonjour,<b>voici la semaine d’Afi</b></p>${[['grade','Nouvelle note','Mathématiques : 14,5'],['task','Devoir pour jeudi','Rédaction, une page'],['cal','Demain à 7 h 30','Français, salle 4'],['money','Paiement reçu','Reçu disponible']].map(([i,t,d],n)=>`<div class="hm-note" style="--n:${n}">${ic(i)}<p><b>${t}</b>${d}</p></div>`).join('')}</div></div>`],
    ];
    const shots=['enseignant','lecture','bureau','parent'];
    const more=[
      ['Inscriptions en ligne','La famille dépose sa demande, le secrétariat l’étudie, le dossier est créé.'],
      ['Emplois du temps','Par classe et par enseignant, sans deux cours dans la même salle.'],
      ['Badges à l’entrée','Un badge par élève, vérifié au portail en une seconde.'],
      ['Reçus et rapports','Un reçu numéroté par paiement, un rapport de caisse chaque soir.'],
    ];
    const people=[
      ['La direction','Effectifs, présences, résultats et encaissements du jour, sur un seul écran.'],
      ['Le secrétariat et la comptabilité','Les inscriptions, la caisse, les impayés et les relances, au même endroit.'],
      ['Les enseignants','Leur journée, leurs classes, l’appel et les notes. Rien d’autre.'],
      ['Les parents et les élèves','Ce qui les concerne, dès que l’école le publie.'],
    ];
    const steps=[
      ['L’école ouvre votre accès',`Le personnel reçoit son compte du secrétariat. Un parent crée le sien avec le numéro de téléphone donné à l’école.`],
      ['Vous vous connectez une fois','Avec votre e-mail ou votre téléphone. L’appareil reste ensuite connecté, même sans internet.'],
      ['Vous êtes dans votre espace','Chacun voit ce que son rôle lui permet, et seulement cela.'],
    ];
    const queue=['Appel de la 3e A','Notes de mathématiques','Cahier de textes'];

    return `
    <header class="hm-bar"><div class="hm-in">
      <a class="hm-brand" href="#/"><img src="img/brand/nece-on-light.png" alt="NECE" width="34" height="32"><span>NANYA ÉTABLISSEMENT</span></a>
      <nav class="hm-nav" aria-label="Sections"><a href="#hm-cycles">Les cycles</a><a href="#hm-shows">Au quotidien</a><a href="#hm-offline">Sans internet</a><a href="#hm-contact">Contact</a></nav>
      <a class="btn btn-ink" href="#/connexion">Se connecter</a>
    </div><i class="hm-prog"></i></header>

    <section class="hm-hero"><div class="hm-in">
      <div class="hm-copy">
        <h1>${words('Toute la vie de l’école,')} ${words('du premier jour de maternelle',true)} ${words('au jury de licence.')}</h1>
        <p class="hm-lead">Un seul outil pour la direction, le secrétariat, la comptabilité, les enseignants et les familles.</p>
        <div class="hm-cta"><a class="btn btn-ink btn-lg" href="#/connexion">Se connecter</a>${this.demo?'<button class="btn btn-line btn-lg" type="button" data-act="tours">Suivre une visite guidée</button>':'<a class="btn btn-line btn-lg" href="#hm-cycles">Découvrir</a>'}${Install.button('btn-text btn-lg')}</div>
      </div>
      <div class="hm-scene" aria-hidden="true">
        <div class="hm-photo"><img src="img/hero.jpg" alt=""></div>
        <div class="hm-float f-roll" data-depth="-.10">${rollCard}</div>
        <div class="hm-float f-sms" data-depth="-.2">${sms}</div>
      </div>
    </div></section>

    <section class="hm-journey" id="hm-cycles"><div class="hm-pin">
      <div class="hm-track">
        <div class="hm-intro"><h2>Le même outil,<br>à chaque âge.</h2><p>De la petite section à la licence, l’application s’adapte à la façon dont on évalue à chaque cycle.</p></div>
        ${cycles.map(([img,t,d])=>`<article class="hm-cycle"><div class="hm-cimg"><img src="img/${img}.jpg" alt="" loading="lazy"></div><h3>${t}</h3><p>${d}</p></article>`).join('')}
      </div>
      <ol class="hm-line" aria-hidden="true"><i></i>${cycles.map(c=>`<li>${c[1]}</li>`).join('')}</ol>
    </div></section>

    <section class="hm-shows" id="hm-shows"><div class="hm-in">
      ${shows.map(([t,d,ui],i)=>`<div class="hm-show${i%2?' flip':''}"><div class="hm-say" data-in="${i%2?'right':'left'}"><h2>${t}</h2><p>${d}</p></div><div class="hm-stage s${i}" data-in="${i%2?'left':'right'}" aria-hidden="true"><div class="hm-shot"><img src="img/${shots[i]}.jpg" alt="" loading="lazy"></div>${ui}</div></div>`).join('')}
      <div class="hm-shot hm-band" data-in="up"><img src="img/lyceens.jpg" alt="Quatre lycéens en uniforme dans la cour de leur école" loading="lazy"></div>
      <dl class="hm-more">${more.map(([t,d],i)=>`<div data-in="up" style="--i:${i}"><dt>${t}</dt><dd>${d}</dd></div>`).join('')}</dl>
    </div></section>

    <section class="hm-off" id="hm-offline" data-net="on"><div class="hm-in">
      <div class="hm-offhead" data-in="up"><h2>Le réseau tombe.<br>L’école continue.</h2>
        <p>Une fois installée, l’application s’ouvre sans internet. Ce que vous saisissez attend sur l’appareil et part dès que la connexion revient.</p></div>
      <div class="hm-wire" data-in="up" aria-hidden="true">
        <div class="hm-ui hm-dev"><header><b>Votre appareil</b><small class="hm-state"></small></header><ul>${queue.map((x,i)=>`<li style="--n:${i}"><span>${x}</span><i><s>en attente</s><b>${TICK}envoyé</b></i></li>`).join('')}</ul></div>
        <div class="hm-link"><u></u><span></span><span></span><span></span></div>
        <div class="hm-ui hm-srv"><header><b>L’école</b></header><div class="hm-db"><i></i><i></i><i></i></div><p>et sa copie de secours</p></div>
      </div>
      <button class="btn btn-line hm-cut" type="button">Couper la connexion</button>
      <ul class="hm-facts">
        <li data-in="up" style="--i:0"><b>30 jours</b>connecté sur votre appareil, sans retaper le mot de passe.</li>
        <li data-in="up" style="--i:1"><b>15 minutes</b>entre deux mises à jour quand l’application est ouverte et en ligne.</li>
        <li data-in="up" style="--i:2"><b>2 bases</b>de données possibles : si la première tombe, la copie de secours prend le relais.</li>
      </ul>
    </div></section>

    <section class="hm-who"><div class="hm-in">
      <div class="hm-shot" data-in="left"><img src="img/classe.jpg" alt="Une élève lit debout devant sa classe" loading="lazy"></div>
      <div><h2 data-in="up">Chacun son espace</h2>
      <dl>${people.map(([t,d],i)=>`<div data-in="right" style="--i:${i}"><dt>${t}</dt><dd>${d}</dd></div>`).join('')}</dl></div></div></section>

    <section class="hm-start"><div class="hm-in"><h2 data-in="up">Pour commencer</h2>
      <ol>${steps.map(([t,d],i)=>`<li data-in="up" style="--i:${i}"><b>${i+1}</b><h3>${t}</h3><p>${d}</p></li>`).join('')}</ol></div></section>

    <section class="hm-end" id="hm-contact"><div class="hm-in"><div>
      <h2 data-in="up">Parlons de votre établissement.</h2>
      <p class="hm-lead" data-in="up">Une démonstration, les modules qui vous conviennent, la mise en place.</p>
      <div class="hm-contacts">
        <a data-in="left" href="tel:${PHONE.tel}">${PHONE_IC}<span><small>Appelez-nous</small><b>${PHONE.label}</b></span></a>
        <a data-in="right" href="mailto:${MAIL}?subject=${encodeURIComponent('Demande d’information : Nanya Établissement')}">${MAIL_IC}<span><small>Écrivez-nous</small><b>${MAIL}</b></span></a>
      </div>
      <p class="hm-acc" data-in="up">Vous avez déjà un accès ? <a href="#/connexion">Se connecter</a>${this.demo?'':' · Parent : <a href="#/acces-famille">créer mon accès</a>'}</p>
      </div><div class="hm-shot" data-in="right"><img src="img/diplomes.jpg" alt="Deux diplômés en toge" loading="lazy"></div>
    </div></section>

    <footer class="hm-foot"><div class="hm-in"><span>Nanya Établissement${this.demo?' · démonstration, données fictives':''}</span><span>Togo · Burundi</span></div></footer>`;
  },

  /* ---------------- motion ---------------- */
  animate(h){
    const calm=matchMedia('(prefers-reduced-motion: reduce)').matches||!('IntersectionObserver' in window);
    const $$h=s=>[...h.querySelectorAll(s)];
    h.classList.toggle('calm',calm);
    $$h('.hm-hero h1 .w').forEach((w,i)=>w.style.setProperty('--w',i));
    // In-page links scroll without touching the router.
    $$h('a[href^="#hm-"]').forEach(a=>a.addEventListener('click',e=>{ e.preventDefault(); $(a.getAttribute('href')).scrollIntoView({behavior:calm?'auto':'smooth'}); }));
    this.offline(h,calm);

    const bar=h.querySelector('.hm-bar'), prog=h.querySelector('.hm-prog');
    const journey=h.querySelector('.hm-journey'), track=h.querySelector('.hm-track'), line=h.querySelector('.hm-line'), stops=$$h('.hm-line li'), cards=$$h('.hm-cycle');
    const floats=$$h('[data-depth]'), photo=h.querySelector('.hm-photo img'), shots=$$h('.hm-shot');
    const wide=matchMedia('(min-width:901px)');
    let travel=0, busy=false;

    // Pinned journey: the page is made taller by the distance the track has to travel.
    this.measure=()=>{ const pin=wide.matches&&!calm; journey.classList.toggle('pinned',pin);
      travel=pin?Math.max(0,track.scrollWidth-journey.clientWidth):0; journey.style.setProperty('--travel',travel+'px'); if(!pin) track.style.transform=''; paint(); };
    const paint=()=>{ busy=false; if(h.hidden) return; const y=scrollY, max=document.documentElement.scrollHeight-innerHeight;
      bar.classList.toggle('scrolled',y>8); prog.style.transform=`scaleX(${max>0?Math.min(1,y/max):0})`;
      if(calm) return;
      if(y<innerHeight*1.2){ floats.forEach(f=>f.style.setProperty('--y',y*f.dataset.depth+'px')); photo.style.setProperty('--y',y*.08+'px'); }
      shots.forEach(s=>{ const r=s.getBoundingClientRect(); if(r.bottom>-100&&r.top<innerHeight+100) s.style.setProperty('--y',(Math.max(-.9,Math.min(.9,(r.top+r.height/2)/innerHeight-.5))*-7).toFixed(2)+'%'); });
      if(travel){ const top=journey.getBoundingClientRect().top-bar.getBoundingClientRect().bottom, p=Math.min(1,Math.max(0,-top/travel)), vw=journey.clientWidth;
        track.style.transform=`translate3d(${-p*travel}px,0,0)`; line.style.setProperty('--p',p);
        stops.forEach((s,i)=>s.classList.toggle('on',p>=i/(stops.length-1)-.02));
        cards.forEach(c=>{ const r=c.getBoundingClientRect(); if(r.right>-200&&r.left<vw+200) c.style.setProperty('--x',((r.left+r.width/2)/vw-.5)*-9+'%'); }); }
    };
    const ask=()=>{ if(!busy){ busy=true; requestAnimationFrame(paint); } };
    addEventListener('scroll',ask,{passive:true}); addEventListener('resize',()=>this.measure()); document.fonts?.ready.then(()=>this.measure()); this.measure();

    if(calm){ $$h('[data-in]').forEach(el=>el.classList.add('in')); return; }
    const count=el=>{ const n=+el.dataset.count, dec=+el.dataset.dec||0, t0=performance.now(); const step=t=>{ const k=Math.min(1,(t-t0)/1300); el.textContent=(n*(1-Math.pow(1-k,3))).toLocaleString('fr-FR',{minimumFractionDigits:dec,maximumFractionDigits:dec}); if(k<1) requestAnimationFrame(step); }; requestAnimationFrame(step); };
    const io=new IntersectionObserver(es=>es.forEach(e=>{ if(!e.isIntersecting) return; io.unobserve(e.target); e.target.classList.add('in'); e.target.querySelectorAll('[data-count]').forEach(count); }),{threshold:.2,rootMargin:'0px 0px -6% 0px'});
    $$h('[data-in]').forEach(el=>io.observe(el));

    // The hero cards lean slightly towards the pointer.
    const scene=h.querySelector('.hm-scene');
    if(matchMedia('(hover:hover)').matches) h.querySelector('.hm-hero').addEventListener('pointermove',e=>{ scene.style.setProperty('--mx',(e.clientX/innerWidth-.5).toFixed(3)); scene.style.setProperty('--my',(e.clientY/innerHeight-.5).toFixed(3)); });
  },

  /** The offline scene plays by itself while visible, until the visitor takes the switch. */
  offline(h,calm){
    const box=h.querySelector('.hm-off'), cut=h.querySelector('.hm-cut'), state=h.querySelector('.hm-state'); let timer=null;
    const set=v=>{ box.dataset.net=v; state.textContent=v==='off'?'hors connexion':'à jour'; cut.textContent=v==='off'?'Rétablir la connexion':'Couper la connexion'; };
    const flip=()=>set(box.dataset.net==='off'?'back':'off');
    set('on'); cut.addEventListener('click',()=>{ clearInterval(timer); timer=-1; flip(); });
    if(calm) return;
    new IntersectionObserver(([e])=>{ if(timer===-1) return; clearInterval(timer); timer=e.isIntersecting?setInterval(()=>{ if(!h.hidden) flip(); },3600):null; },{threshold:.35}).observe(h.querySelector('.hm-wire'));
  },
};
