/* Nanya Établissement — démonstration (données fictives) */
'use strict';
const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
const fmt = n => new Intl.NumberFormat('fr-FR').format(n);
const dec = (n, d = 2) => n.toFixed(d).replace('.', ',');

/* ---------------- icons (line) ---------------- */
const P = {
  home:'<path d="M3 11 12 4l9 7M5 10v10h14V10"/>',
  build:'<path d="M3 21h18M5 21V9l7-5 7 5v12M10 21v-5h4v5"/>',
  users:'<circle cx="9" cy="8" r="3"/><path d="M3 20v-1a5 5 0 0 1 10 0v1M16 11a3 3 0 1 0 0-6M21 20v-1a4 4 0 0 0-3-3.9"/>',
  inbox:'<path d="M4 13h4l2 3h4l2-3h4M5 5h14l2 8v6H3v-6z"/>',
  staff:'<rect x="3" y="7" width="18" height="13" rx="2"/><path d="M8 7V5h8v2"/>',
  cal:'<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4"/>',
  check:'<path d="M5 12l4 4 10-10"/>',
  roll:'<path d="M9 6h11M9 12h11M9 18h11M4 6l1 1 2-2M4 12l1 1 2-2M4 18h2"/>',
  grade:'<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5M9 13h6M9 17h4"/>',
  book:'<path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM19 19v2H6"/>',
  money:'<rect x="2" y="6" width="20" height="12" rx="2"/><circle cx="12" cy="12" r="2.5"/>',
  chart:'<path d="M3 3v18h18M7 15l4-4 3 3 5-6"/>',
  pen:'<path d="M4 20h4L19 9l-4-4L4 16zM14 6l4 4"/>',
  bell:'<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0"/>',
  plus:'<path d="M12 5v14M5 12h14"/>', dl:'<path d="M12 3v12M7 10l5 5 5-5M5 21h14"/>', up:'<path d="M12 15V3M7 8l5-5 5 5M5 21h14"/>',
  print:'<path d="M6 9V3h12v6M6 18H4v-7h16v7h-2M6 14h12v7H6z"/>', x:'<path d="M6 6l12 12M18 6 6 18"/>',
  star:'<path d="M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1L3.2 9.5l6.1-.9z"/>',
  task:'<rect x="4" y="4" width="16" height="16" rx="3"/><path d="M8 12l3 3 5-6"/>',
  doc:'<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5"/>',
  grad:'<path d="M22 10 12 5 2 10l10 5zM6 12v5c3 2 9 2 12 0v-5"/>',
  msg:'<path d="M4 5h16v11H8l-4 4z"/>', shield:'<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
};
const ic = (n, c = '') => `<svg class="i ${c}" viewBox="0 0 24 24">${P[n]}</svg>`;
const AVT = ['var(--t-blue)','var(--t-sage)','var(--t-sand)','var(--t-clay)','var(--t-lav)','var(--t-sea)'];
const ini = n => n.replace(/^(Dr\.|Prof\.)\s/,'').split(' ').map(w => w[0]).slice(0,2).join('').toUpperCase();
const av = (n, i = n.length, sz = '') => `<span class="av" style="background:${AVT[i % AVT.length]};${sz}">${ini(n)}</span>`;
const st = (k, t) => `<span class="st st-${k}">${t}</span>`;
const tick = () => `<svg class="tick" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10"/><path pathLength="1" d="M7.5 12.5l3 3 6-6.5"/></svg>`;

function toast(m){ const t=$('#toast'); t.textContent=m; t.classList.add('on'); clearTimeout(t._t); t._t=setTimeout(()=>t.classList.remove('on'),2800); }

/* ---------------- charts (soft, drawn) ---------------- */
const C = {blue:'#93abc6', sage:'#a7bfa3', sand:'#e0c79b', clay:'#d6a898', lav:'#b5afcf', sea:'#9cc2bd'};
function smooth(p){ return p.map((pt,i)=>{ if(!i) return `M${pt[0]},${pt[1]}`; const p0=p[i-2]||p[i-1],p1=p[i-1],p3=p[i+1]||pt;
  const c1=[p1[0]+(pt[0]-p0[0])/6,p1[1]+(pt[1]-p0[1])/6], c2=[pt[0]-(p3[0]-p1[0])/6,pt[1]-(p3[1]-p1[1])/6];
  return `C${c1[0].toFixed(1)},${c1[1].toFixed(1)} ${c2[0].toFixed(1)},${c2[1].toFixed(1)} ${pt[0].toFixed(1)},${pt[1].toFixed(1)}`; }).join(' '); }
function lineChart(series, labels, {max, min=0, h=210, w=620, ticks=4, unit=''}){
  const L=34,R=10,T=10,B=24, iw=w-L-R, ih=h-T-B, X=i=>L+i*iw/(labels.length-1), Y=v=>T+ih-(v-min)/(max-min)*ih;
  let s=`<svg class="chart" viewBox="0 0 ${w} ${h}">`;
  for(let k=0;k<=ticks;k++){ const v=min+(max-min)*k/ticks, y=Y(v); s+=`<line class="grid" x1="${L}" x2="${w-R}" y1="${y}" y2="${y}"/><text x="${L-8}" y="${y+3.5}" text-anchor="end">${Math.round(v)}${unit}</text>`; }
  labels.forEach((l,i)=> s+=`<text x="${X(i)}" y="${h-4}" text-anchor="middle">${l}</text>`);
  series.forEach((se,k)=>{ const pts=se.vals.map((v,i)=>v==null?null:[X(i),Y(v)]).filter(Boolean); const d=smooth(pts);
    if(se.area) s+=`<path class="fade" style="--d:${.6+k*.3}s" d="${d} L${pts.at(-1)[0]},${T+ih} L${pts[0][0]},${T+ih}Z" fill="${se.color}" fill-opacity=".16"/>`;
    s+=`<path class="ln" pathLength="1" style="--d:${.15+k*.35}s;--dur:1.5s" d="${d}" stroke="${se.color}" stroke-width="${se.w||2}" stroke-linecap="round"/>`;
    pts.forEach((p,i)=> s+=`<circle class="pt" style="animation-delay:${.4+k*.35+i*.18}s" cx="${p[0]}" cy="${p[1]}" r="3.2" fill="#fffefb" stroke="${se.color}" stroke-width="1.8"/>`);
  });
  return s+'</svg>';
}
const hbars = (items,max) => `<div class="hbars">${items.map(([l,v,c,lab],i)=>`<div class="hb"><span>${l}</span><span class="hb-t"><i style="width:${v/max*100}%;background:${c};animation-delay:${.1+i*.09}s"></i></span><span class="hb-v num">${lab??fmt(v)}</span></div>`).join('')}</div>`;
function donut(parts,label,sub,size=150){ const tot=parts.reduce((a,p)=>a+p[1],0); let off=0;
  return `<svg class="donut" style="width:${size}px;height:${size}px" viewBox="0 0 120 120"><circle cx="60" cy="60" r="46" fill="none" stroke="var(--sunk)" stroke-width="13"/>${parts.map(([,v,c],i)=>{ const len=v/tot*100; const e=`<circle cx="60" cy="60" r="46" pathLength="100" fill="none" stroke="${c}" stroke-width="13" stroke-dasharray="${Math.max(len-.8,0).toFixed(2)} 100" stroke-dashoffset="${(-off).toFixed(2)}" transform="rotate(-90 60 60)" style="animation-delay:${.15+i*.2}s"/>`; off+=len; return e; }).join('')}<text x="60" y="60" text-anchor="middle" font-family="Newsreader,serif" font-size="24" fill="#1f2b37">${label}</text><text x="60" y="76" text-anchor="middle" font-size="9" fill="#78828c">${sub}</text></svg>`; }
const ring = (pct,color,inner='',stroke=8,delay=.1) => `<svg class="ringsvg" viewBox="0 0 84 84"><circle cx="42" cy="42" r="34" fill="none" stroke="var(--sunk)" stroke-width="${stroke}"/><circle cx="42" cy="42" r="34" pathLength="100" fill="none" stroke="${color}" stroke-width="${stroke}" stroke-linecap="round" stroke-dasharray="${pct} 100" transform="rotate(-90 42 42)" style="animation-delay:${delay}s"/>${inner}</svg>`;
function countUp(root){ root.querySelectorAll('[data-count]').forEach(el=>{ const to=+el.dataset.count, d=+(el.dataset.dec||0); if(STILL){ el.textContent=to.toLocaleString('fr-FR',{minimumFractionDigits:d,maximumFractionDigits:d}); return; } const t0=performance.now(), D=1200;
  const f=t=>{ const p=Math.min(1,(t-t0)/D), e=1-Math.pow(1-p,3); el.textContent=(to*e).toLocaleString('fr-FR',{minimumFractionDigits:d,maximumFractionDigits:d}); if(p<1) requestAnimationFrame(f); }; requestAnimationFrame(f); }); }

/* ---------------- building blocks ---------------- */
const head = (kick,title,actions='') => `<header class="ph"><div><p class="kick">${kick}</p><h1>${title}</h1><svg class="uline" viewBox="0 0 150 8" preserveAspectRatio="none"><path class="ln" pathLength="1" d="M2 5C40 2 90 7 148 3"/></svg></div><div class="act">${actions}</div></header>`;
const panel = (title,meta,body,cls='',pb='pb') => `<section class="panel ${cls}"><header><h3>${title}</h3><small>${meta}</small></header><div class="${pb}">${body}</div></section>`;
const fig = (lbl,val,d,unit,note='',meter) => `<div class="fig"><p class="lbl">${lbl}</p><p class="big"><span data-count="${val}" data-dec="${d}">0</span>${unit?`<small>${unit}</small>`:''}</p><p class="note">${note}</p>${meter!=null?`<div class="meter"><i style="width:${meter}%"></i></div>`:''}</div>`;
const btn = (label,cls='btn-line',attr='',icon='') => `<button class="btn ${cls}" ${attr}>${icon?ic(icon):''}${label}</button>`;
Object.assign(P,{lock:'<path d="M6 11h12v10H6zM8.5 11V7.5a3.5 3.5 0 0 1 7 0V11M12 15v2"/>',camera:'<path d="M4 8h3l2-3h6l2 3h3v11H4zM12 17a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7"/>',bank:'<path d="M3 10 12 4l9 6M4 10h16M6 10v8M10 10v8M14 10v8M18 10v8M3 20h18"/>',slip:'<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6"/>',layers:'<path d="m12 3 9 5-9 5-9-5zM3 13l9 5 9-5"/>',clip:'<path d="M8 12.5 14.5 6a3 3 0 0 1 4.2 4.2L10 19a5 5 0 0 1-7-7l8-8"/>',play:'<path d="M7 5v14l11-7z"/>',pause:'<path d="M8 5v14M16 5v14"/>',redo:'<path d="M4 12a8 8 0 1 1 3 6.2M4 20v-5h5"/>',clock:'<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',gear:'<circle cx="12" cy="12" r="3"/><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M5.6 18.4l2.1-2.1M16.3 7.7l2.1-2.1"/>',warn:'<path d="M12 4 2 20h20zM12 10v4M12 17h.01"/>',route:'<circle cx="6" cy="18" r="2.5"/><circle cx="18" cy="6" r="2.5"/><path d="M8.5 18H15a3 3 0 0 0 0-6H9a3 3 0 0 1 0-6h6.500"/>'});
const esc = s => String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
let STILL=false;   // true while a screen refreshes in place: no entrance animation

/* ---------- Registries filled by the screen files ---------- */
const V = {};      // screens: V[name] = async (el, ...args) => void
const ACT = {};    // buttons: <button data-act="name" data-...> → ACT[name](dataset, element)
const UI = {};     // screen filters kept while moving around (class, period, year...)
const OFFICE = ['DIRECTOR','ACADEMIC_OFFICER','HEAD_OF_DEPARTMENT','STUDENT_AFFAIRS','HR_OFFICER','QUALITY_OFFICER','BOARD_MEMBER','SECRETARY','ACCOUNTANT','CASHIER','GATEKEEPER'];

/* ---------- Shared screen helpers (same as the demo) ---------- */
const row = cells => `<tr>${cells}</tr>`;
const table = (heads,rows,empty='Rien à afficher.') => `<div class="tbl-wrap"><table><thead><tr>${heads.map(h=>h.startsWith('>')?`<th class="right">${h.slice(1)}</th>`:`<th>${h}</th>`).join('')}</tr></thead><tbody>${rows.length?rows.join(''):`<tr><td colspan="${heads.length}" class="muted" style="padding:26px 16px">${empty}</td></tr>`}</tbody></table></div>`;
const person = (n,sub,i=(n||'').length) => `<div class="who">${av(n||'?',i)}<div><b>${esc(n)}</b>${sub?`<small>${esc(sub)}</small>`:''}</div></div>`;
const opts = (list,cur,blank) => (blank!==undefined?`<option value="">${esc(blank)}</option>`:'')+list.map(([v,l])=>`<option value="${esc(v)}" ${String(v)===String(cur??'')?'selected':''}>${esc(l)}</option>`).join('');
const sel = (id,list,cur,blank) => `<select class="sel" data-ui="${id}">${opts(list,cur,blank)}</select>`;
const fld = (l,inner,cls='') => `<div class="field ${cls}"><label>${l}</label>${inner}</div>`;
const inp = (name,val='',attrs='') => `<input name="${name}" value="${esc(val??'')}" ${attrs}>`;
const pick = (name,list,cur,blank,attrs='') => `<select name="${name}" ${attrs}>${opts(list,cur,blank)}</select>`;
const area = (name,val='',attrs='') => `<textarea name="${name}" rows="3" ${attrs}>${esc(val??'')}</textarea>`;
const empty = m => `<div class="empty">${esc(m)}</div>`;
const loading = () => `<div class="loading">Chargement…</div>`;
function openLayer(s){ $(s).classList.add('on'); $('#scrim').classList.add('on'); }
function closeAll(){ ['#modal','#scrim','#notif','#side'].forEach(s=>$(s).classList.remove('on')); }
function sheet(html,small=true){ $('#sheet').className='sheet'+(small?' sm':''); $('#sheet').innerHTML=html; $('#sheet').scrollTop=0; openLayer('#modal'); $('#sheet').querySelector('input:not([type=hidden]),select,textarea')?.focus({preventScroll:true}); }
/* A form in a sheet. onSubmit(values) may return a promise; an error is shown in the sheet. */
const FORMS = {};
function form(title,body,onSubmit,ok='Enregistrer',wide=false){ const id='f'+Math.random().toString(36).slice(2,8); FORMS[id]=onSubmit;
  sheet(`<form class="paysheet" data-form="${id}"><div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px"><h3>${title}</h3><button type="button" class="ibtn" data-close>${ic('x')}</button></div>${body}<p class="err" id="fErr"></p>${btn(ok,'btn-ink btn-lg','type="submit"')}</form>`,!wide); }
const err = m => { const e=$('#fErr'); if(e) e.textContent=m; };
function values(f){ const o={}; new FormData(f).forEach((v,k)=>{ if(k in o){ o[k]=[].concat(o[k],v); } else o[k]=v; }); f.querySelectorAll('input[type=checkbox][name]').forEach(c=>{ if(!c.dataset.multi) o[c.name]=c.checked; }); return o; }
const nn = v => v===''||v===undefined?null:v;   // empty field → null

/* ---------- Formats ---------- */
const day = d => d?new Date(d+(String(d).length===10?'T00:00:00':'')).toLocaleDateString('fr-FR'):'—';
const dayLong = d => new Date(d).toLocaleDateString('fr-FR',{weekday:'long',day:'numeric',month:'long'});
const when = d => d?new Date(d).toLocaleString('fr-FR',{day:'2-digit',month:'2-digit',hour:'2-digit',minute:'2-digit'}):'—';
const today = () => new Date().toISOString().slice(0,10);
const num = (v,d=2) => v===null||v===undefined?'—':Number(v).toLocaleString('fr-FR',{maximumFractionDigits:d});
const WEEKDAYS=['','Lundi','Mardi','Mercredi','Jeudi','Vendredi','Samedi','Dimanche'];
const hm = t => t?String(t).slice(0,5):'';
const L = {
  role:{DIRECTOR:'Direction',ACADEMIC_OFFICER:'Service académique',HEAD_OF_DEPARTMENT:'Chef de département',STUDENT_AFFAIRS:'Affaires estudiantines',HR_OFFICER:'Chargé du personnel',QUALITY_OFFICER:'Assurance qualité',BOARD_MEMBER:"Conseil d'administration",SECRETARY:'Secrétariat',ACCOUNTANT:'Comptabilité',CASHIER:'Caisse',GATEKEEPER:'Accueil et contrôle d’accès',TEACHER:'Enseignant',PARENT:'Parent',STUDENT:'Élève ou étudiant'},
  cycle:{PRESCHOOL:'Préscolaire',PRIMARY:'Primaire',LOWER_SECONDARY:'Collège',UPPER_SECONDARY:'Lycée',UNIVERSITY:'Université',PROFESSIONAL:'Formation professionnelle'},
  period:{TRIMESTER:'Trimestres',SEMESTER:'Semestres'},
  room:{CLASSROOM:'Salle de classe',LABORATORY:'Laboratoire',AMPHITHEATRE:'Amphithéâtre',COMPUTER_ROOM:'Salle informatique',LIBRARY:'Bibliothèque',SPORTS_FIELD:'Terrain de sport',OTHER:'Autre'},
  rel:{FATHER:'Père',MOTHER:'Mère',LEGAL_GUARDIAN:'Tuteur légal',GRANDPARENT:'Grand-parent',UNCLE:'Oncle',AUNT:'Tante',SIBLING:'Frère ou sœur',OTHER:'Autre'},
  enrol:{NEW:'Nouvelle inscription',RE_ENROLMENT:'Réinscription',TRANSFER:'Transfert'},
  status:{ACTIVE:'Actif',LEFT:'Parti',GRADUATED:'Diplômé',SUSPENDED:'Suspendu',ANONYMIZED:'Anonymisé'},
  adm:{SUBMITTED:'Reçue',UNDER_REVIEW:'En examen',TEST_SCHEDULED:'Test prévu',ACCEPTED:'Acceptée',WAITLISTED:"Liste d'attente",REJECTED:'Refusée',ENROLLED:'Inscrit'},
  pos:{TEACHER:'Enseignant',SUPERVISOR:'Surveillant',EDUCATOR:'Éducateur',AGENT:'Agent'},
  contract:{PERMANENT:'Permanent',PART_TIME:'Vacataire'},
  att:{PRESENT:'Présent',ABSENT:'Absent',LATE:'En retard',EXCUSED:'Excusé'},
  asmt:{QUIZ:'Interrogation',HOMEWORK:'Devoir',EXAM:'Composition',PRACTICAL:'Travaux pratiques',FINAL:'Examen final'},
  dec:{PENDING:'En attente',PROMOTED:'Admis',REPEAT:'Redouble',GRADUATED:'Diplômé',EXCLUDED:'Exclu'},
  pay:{CASH:'Espèces',MOBILE_MONEY:'Mobile Money',BANK_TRANSFER:'Virement',BANK_DEPOSIT:'Versement bancaire',CHEQUE:'Chèque',ONLINE:'Paiement en ligne'},
  slip:{PENDING:'À vérifier',MATCHED:'Rapproché',REJECTED:'Rejeté'},
  fac:{FACULTY:'Faculté',INSTITUTE:'Institut'},
  track:{LICENCE:'Licence',MASTER:'Master',DOCTORATE:'Doctorat',PROFESSIONAL:'Formation professionnelle'},
  skillD:{LANGUAGE:'Langage',MOTOR:'Motricité',SOCIAL:'Vivre ensemble',DISCOVERY:'Découverte du monde',ARTS:'Arts'},
  skillL:{ACQUIRED:'Acquis',IN_PROGRESS:'En cours',NOT_YET:'Non acquis'},
  kind:{SCHOOL:'École',UNIVERSITY:'Université'},
  fee:{GREEN:'À jour',YELLOW:'Échéance proche',RED:'En retard'},
};
/* Fee standing colour: green fine, yellow due soon, red late. */
const feeSt = lvl => st({GREEN:'ok',YELLOW:'warn',RED:'bad'}[lvl]||'mute', L.fee[lvl]||'—');
const enumOpts = map => Object.entries(map);
const lab = (map,k) => map[k]||k||'—';
