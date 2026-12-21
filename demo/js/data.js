/* Nanya Établissement — démonstration
   One shared data set for every space: what one role does, the others see.
   The school is generated from a fixed seed; only what changes is saved (localStorage). */
'use strict';

/* ---------------- seeded randomness ---------------- */
const hash = s => { let h=2166136261; for(let i=0;i<s.length;i++){ h^=s.charCodeAt(i); h=Math.imul(h,16777619); } return h>>>0; };
const rng = seed => { let a=seed>>>0; return () => { a=(a+0x6D2B79F5)|0; let t=Math.imul(a^a>>>15,1|a); t=t+Math.imul(t^t>>>7,61|t)^t; return ((t^t>>>14)>>>0)/4294967296; }; };
const rh = key => rng(hash(key))();                       // one stable number per key
const pickOf = (arr,r) => arr[Math.floor(r*arr.length)];

/* ---------------- calendar ---------------- */
const START = new Date(2026,11,10,8,20).getTime();        // jeudi 10 décembre 2026, 08:20
const p2 = n => String(n).padStart(2,'0');
const dKey = t => { const d=new Date(t); return `${d.getFullYear()}-${p2(d.getMonth()+1)}-${p2(d.getDate())}`; };
const hm = t => { const d=new Date(t); return `${p2(d.getHours())}:${p2(d.getMinutes())}`; };
const dm = t => { const d=new Date(t); return `${p2(d.getDate())}/${p2(d.getMonth()+1)}`; };
const dLong = t => { const s=new Date(t).toLocaleDateString('fr-FR',{weekday:'long',day:'numeric',month:'long',year:'numeric'}); return s[0].toUpperCase()+s.slice(1); };
const dMid = t => new Date(t).toLocaleDateString('fr-FR',{day:'numeric',month:'long'});
const at = iso => { const [y,m,d]=iso.split('-').map(Number); return new Date(y,m-1,d,9).getTime(); };
const START_DAY = dKey(START);
const wday = t => (new Date(t).getDay()+6)%7;             // 0 = lundi

/* ---------------- campuses, classes ---------------- */
const CAMPUS = {
  tokoin:{n:'Groupe Scolaire Nanya',s:'Tokoin',v:'Lomé — Tokoin',cur:'FCFA',pays:'Togo',img:'img/campus.jpg',pre:'NY'},
  agoe:{n:'Nanya Campus Agoè',s:'Agoè',v:'Lomé — Agoè-Nyivé',cur:'FCFA',pays:'Togo',img:'img/salle.jpg',pre:'NY'},
  kara:{n:'Nanya Kara',s:'Kara',v:'Kara — Centre',cur:'FCFA',pays:'Togo',img:'img/prescolaire.jpg',pre:'NY'},
  buj:{n:'Université Nanya',s:'Bujumbura',v:'Bujumbura — Rohero',cur:'BIF',pays:'Burundi',img:'img/universite.jpg',pre:'NB'},
};
const CYC = ['Préscolaire','Primaire','Collège','Lycée','Université'];
/* programme: [department, faculty, instalments] */
const PROG = {
  'Droit privé':['Droit privé','Faculté de Droit',[275000,150000,75000]],
  'Droit public':['Droit public','Faculté de Droit',[275000,150000,75000]],
  'Économie politique':['Économie','Faculté des Sciences économiques et de gestion',[300000,200000,100000]],
  'Gestion des entreprises':['Gestion','Faculté des Sciences économiques et de gestion',[300000,200000,100000]],
  'Comptabilité et audit':['Gestion','Faculté des Sciences économiques et de gestion',[300000,200000,100000]],
  'Informatique':['Informatique','Faculté des Sciences et technologies',[325000,225000,100000]],
  'Soins infirmiers':['Soins infirmiers','Institut des Sciences de la santé',[350000,250000,150000]],
};
const AFFILIATED = ['Institut des Sciences de la santé'];
const CLS = [];
const mkc = (campus,cycle,names) => names.forEach(n => { const [nm,prog] = Array.isArray(n)?n:[n]; CLS.push({id:CLS.length,campus,cycle,n:nm,prog}); });
mkc('tokoin','Préscolaire',['Petite Section','Moyenne Section','Grande Section']);
mkc('tokoin','Primaire',['CP1','CP2','CE1','CE2','CM1','CM2']);
mkc('tokoin','Collège',['6ème A','6ème B','5ème A','5ème B','4ème A','4ème B','3ème A','3ème B']);
mkc('tokoin','Lycée',['Seconde A4','Seconde C','1ère A4','1ère C','Terminale A4','Terminale D']);
mkc('agoe','Primaire',['CP1','CP2','CE1','CE2','CM1','CM2']);
mkc('agoe','Collège',['6ème','5ème','4ème','3ème']);
mkc('kara','Préscolaire',['Petite Section','Moyenne Section','Grande Section']);
mkc('kara','Primaire',['CP1','CP2','CE1','CE2','CM1','CM2']);
mkc('buj','Université',[['L1 Droit privé','Droit privé'],['L3 Droit privé','Droit privé'],['L2 Droit public','Droit public'],['L2 Économie','Économie politique'],['M1 Économie','Économie politique'],['L1 Gestion','Gestion des entreprises'],['L2 Comptabilité','Comptabilité et audit'],['L1 Informatique','Informatique'],['L2 Informatique','Informatique'],['L1 Soins infirmiers','Soins infirmiers']]);
const clsOf = (campus,n) => CLS.find(c=>c.campus===campus&&c.n===n).id;

/* ---------------- people ---------------- */
const NM = {
  tM:['Kossi','Komlan','Yao','Edem','Mawuli','Kodjo','Koffi','Kokou','Elom','Sélom','Kafui','Dodzi','Yawo','Messan','Ayao','Folly','Esso','Ibrahim','Rachid','Kwami'],
  tF:['Ama','Essi','Afi','Abla','Akouvi','Dédé','Délali','Adjo','Yawa','Kékéli','Mawusi','Enyonam','Rachida','Nadia','Massan','Prisca','Mélissa','Adjoa'],
  tL:['Agbéko','Lawson','Amegah','Adjovi','Tchalla','Gbeassor','Kouassi','Assiongbon','Ayivi','Atsu','Tsogbé','Ouro','Bruce','Tchakpélé','Koudawo','Ahiadzro','Palanga','Akakpo','Sossou','Fiagbé','Laré','Djossou','Gnassou','Klutsé','Agbodjan','Tagba','Bamaze','Kpatcha','Afeli'],
  bM:['Claude','Fabrice','Jean-Bosco','Désiré','Éric','Thierry','Olivier','Pacifique','Arsène','Innocent','Bienvenu','Dieudonné'],
  bF:['Diane','Grâce','Nadège','Aline','Chantal','Divine','Espérance','Inès','Clarisse','Béatrice'],
  bL:['Ndayishimiye','Nkurunziza','Hakizimana','Irakoze','Manirakiza','Nahimana','Bizimana','Ntahobari','Habonimana','Nshimirimana','Sindayigaya','Kaneza','Bigirimana','Niyonzima'],
};
const nameFor = (r,buj) => { const f=r()<.5, a=buj?'b':'t'; return {g:f?'F':'M', n:pickOf(NM[a+(f?'F':'M')],r())+' '+pickOf(NM[a+'L'],r())}; };
const AGE = {'Petite Section':3,'Moyenne Section':4,'Grande Section':5,CP1:6,CP2:7,CE1:8,CE2:9,CM1:10,CM2:11,'6':12,'5':13,'4':14,'3':15,Se:16,'1è':17,Te:18,L1:19,L2:20,L3:21,M1:23};
const ageFor = n => AGE[n] ?? AGE[n.slice(0,2)] ?? AGE[n[0]] ?? 12;
/* people the demo follows: first names in their class list */
const CAST = { [clsOf('tokoin','3ème A')]:[['Akossiwa Mensah','F',14.1,'ok'],['Yao Kpodar','M',9.6,'late']], [clsOf('tokoin','1ère C')]:[['Afi Dogbé','F',14.4,'ok']],
  [clsOf('tokoin','CM2')]:[['Ama Lawson','F',15,'ok']], [clsOf('tokoin','Terminale D')]:[['Kossi Agbéko','M',11.5,'part']], [clsOf('agoe','CE1')]:[['Sena Mensah','F',15,'ok']],
  [clsOf('buj','L3 Droit privé')]:[['Ange Niyonzima','F',13.4,'part']], [clsOf('buj','M1 Économie')]:[['Claude Ndayishimiye','M',12.8,'ok']], [clsOf('tokoin','Moyenne Section')]:[['Essi Adjovi','F',14,'ok']] };
const STU = [];
(function(){ const seq={NY:0,NB:0}; CLS.forEach(c=>{ const r=rng(hash('cls'+c.id)), buj=c.campus==='buj', size=(buj?26:21)+Math.floor(r()*9), pre=CAMPUS[c.campus].pre; const used=new Set();
  for(let k=0;k<size;k++){ const cast=(CAST[c.id]||[])[k]; let who=nameFor(r,buj); for(let x=0;used.has(who.n)&&x<20;x++) who=nameFor(r,buj); const wr=r(), ab=8.6+r()*7.4;
    const s={id:STU.length,n:cast?cast[0]:who.n,g:cast?cast[1]:who.g,cl:c.id,m:`${pre}-26-${String(++seq[pre]).padStart(5,'0')}`,age:ageFor(c.n)+(r()<.2?1:0),ab:cast?cast[2]:ab,w:cast?cast[3]:wr<.66?'ok':wr<.72?'full':wr<.89?'part':'late'};
    used.add(s.n); STU.push(s); } }); window.SEQ=seq; })();
const BASE_STU = STU.length;
const C_ = s => CLS[s.cl], campusOf = s => CLS[s.cl].campus, isUni = s => campusOf(s)==='buj';
const who = n => STU.find(s=>s.n===n);
const guardian = s => { const L=s.n.split(' ').at(-1); if(s.n.endsWith(' Mensah')&&(s.n.startsWith('Ako')||s.n.startsWith('Sena'))) return 'Kodjo Mensah'; return pickOf(NM[isUni(s)?'bM':'tM'],rh('g'+s.m))+' '+L; };
const phoneOf = s => { const r=rng(hash('p'+s.m)), n=()=>p2(Math.floor(r()*90)+10); return isUni(s)?`+257 7${Math.floor(r()*9)} ${n()} ${n()} ${n()}`:`+228 9${Math.floor(r()*4)} ${n()} ${n()} ${n()}`; };
const CL_OF = cl => STU.filter(s=>s.cl===cl);

/* ---------------- saved state ---------------- */
const KEY='nanya-demo-4';
let S;
const seedState = () => ({ now:START, rc:4512, pays:[], slips:[], lines:[], att:{}, notes:{}, pub:{}, hw:[], msgs:[], lect:{}, adm:[], stu:[], fees:[], progs:[], sms:[], log:[], seen:{}, done:{}, closed:[], uid:1, docs:{} });
let saveT; const save = () => { clearTimeout(saveT); saveT=setTimeout(()=>{ try{ localStorage.setItem(KEY,JSON.stringify(S)); }catch{} },250); };
const uid = () => S.uid++;
const today = () => dKey(S.now);

/* ---------------- fees, payments ---------------- */
const TR = ['2026-09-01','2026-10-15','2027-01-15','2027-04-15','2026-12-15'], TRN=['Inscription','1re tranche','2e tranche','3e tranche','Frais d’examen'];
const FEE = {'Préscolaire':[25000,50000,40000,25000],'Primaire':[25000,65000,45000,45000],'Collège':[35000,100000,85000,65000,5000],'Lycée':[40000,120000,100000,80000,5000]};
const TRU = ['2026-10-05','2027-01-15','2027-04-30'];
const progFees = p => (PROG[p]||S.progs.find(x=>x.n===p)?.v||[0,0,[300000,200000,100000]])[2];
function feesOf(s){ const c=C_(s); const f = c.cycle==='Université' ? progFees(c.prog).map((a,i)=>[TRN[i+1],TRU[i],a]) : FEE[c.cycle].map((a,i)=>[TRN[i],TR[i],a]);
  (S?.fees||[]).forEach(x=>{ if(x.to===c.cycle||x.to===c.prog) f.push([x.n,x.due,x.a]); }); return f.sort((a,b)=>a[1]<b[1]?-1:1); }
const annual = s => feesOf(s).reduce((t,f)=>t+f[2],0);
const dueNow = s => { const d=today(); return feesOf(s).reduce((t,f)=>t+(f[1]<=d?f[2]:0),0); };
const BANKS = ['Banque A','Banque B'];
const BASEP = [], PAID = [];
(function(){ S={now:START,fees:[],progs:[]}; let n=1000; STU.forEach(s=>{ const r=rng(hash('pay'+s.m)), uni=isUni(s); PAID[s.id]=0;
  let goal = s.w==='full'?annual(s):s.w==='ok'?dueNow(s):s.w==='part'?Math.round(dueNow(s)*(.55+r()*.3)/5000)*5000:uni?Math.round(dueNow(s)*.25/25000)*25000:feesOf(s)[0][2];
  if(s.n==='Ange Niyonzima') goal=125000;
  const push=(amt,iso,met)=>{ const t=Math.min(at(iso)+Math.floor(r()*38)*864e5, START-864e5*(1+Math.floor(r()*4)))+Math.floor(r()*7)*36e5; BASEP.push({id:'b'+(++n),sid:s.id,amt,t,met,ref:'RC-26-'+String(n).padStart(5,'0'),by:uni?'Relevé bancaire':'Comptabilité'}); PAID[s.id]+=amt; };
  if(uni){ while(goal>0){ const a=Math.min(goal,pickOf([50000,75000,100000,150000],r())); push(a,'2026-10-01','Versement bancaire'); goal-=a; } }
  else feesOf(s).forEach(f=>{ if(goal<=0) return; const a=Math.min(goal,f[2]); push(a,f[1]>START_DAY?'2026-11-02':f[1],pickOf(['T-Money','T-Money','Flooz','Espèces','Espèces','Virement'],r())); goal-=a; }); }); BASEP.sort((a,b)=>a.t-b.t); })();
const BASEPAID = PAID.slice();
const allPays = () => BASEP.concat(S.pays);
const paid = s => PAID[s.id]||0, balance = s => Math.max(0,annual(s)-paid(s)), overdue = s => Math.max(0,dueNow(s)-paid(s));
/* Fee colour (same rule as the platform): red = an instalment is past due beyond the grace days,
   yellow = one falls due within the warning window (or is past due within the grace days), green = up to date. */
const FS = () => S.fs ??= {warn:7, grace:0, block:true};
function standing(s){ const d=at(today()); let p=paid(s); for(const f of feesOf(s)){ if(p>=f[2]){ p-=f[2]; continue; }
    const days=Math.round((at(f[1])-d)/864e5);
    if(days<0) return -days>FS().grace?['bad','En retard',f]:['warn',`Échue le ${dm(at(f[1]))}`,f];
    return days<=FS().warn?['warn',`Échéance le ${dm(at(f[1]))}`,f]:['ok','À jour',f]; }
  return ['ok','Tout payé',null]; }
const payState = s => standing(s).slice(0,2);
const cash = (n,campus) => fmt(Math.round(n))+' '+CAMPUS[campus].cur;

/* ---------------- subjects, grades ---------------- */
const SUBJ = {'Collège':[['Mathématiques',4],['Français',4],['Anglais',2],['Histoire-Géo',2],['SVT',2],['Physique-Chimie',2],['EPS',1]],
  'Lycée':[['Mathématiques',5],['Physique-Chimie',5],['SVT',3],['Français',3],['Anglais',2],['Histoire-Géo',2],['EPS',1]]};
const EVN=['Interrogation','Devoir n° 1','Devoir n° 2'], EVW=[1,2,2];
const AMZ = ['3ème A','4ème B','1ère C','Terminale D'].map(n=>clsOf('tokoin',n));
const isPub = (cl,sj,e) => S.pub[`${cl}|${sj}|${e}`] ?? !(e===2 && sj==='Mathématiques' && AMZ.includes(cl));
function mark(s,sj,e){ const k=`${s.id}|${sj}|${e}`; if(k in S.notes) return S.notes[k]; if(e===2 && sj==='Mathématiques' && AMZ.includes(s.cl)) return null;
  const v=s.ab+(rh(s.m+sj)-.5)*5+(rh(k)-.5)*3.5; return Math.max(3,Math.min(19.5,Math.round(v*2)/2)); }
function avgSubj(s,sj,pubOnly=true){ let t=0,w=0; for(let e=0;e<3;e++){ if(pubOnly&&!isPub(s.cl,sj,e)) continue; const m=mark(s,sj,e); if(m==null) continue; t+=m*EVW[e]; w+=EVW[e]; } return w?t/w:null; }
function avgGen(s,pubOnly=true){ let t=0,w=0; (SUBJ[C_(s).cycle]||[]).forEach(([sj,c])=>{ const m=avgSubj(s,sj,pubOnly); if(m!=null){ t+=m*c; w+=c; } }); return w?t/w:0; }
function rankOf(s){ const all=CL_OF(s.cl).map(x=>avgGen(x)); const m=avgGen(s); return {r:all.filter(x=>x>m+1e-9).length+1,n:all.length,avg:all.reduce((a,b)=>a+b,0)/all.length}; }
const UE = {'Droit privé':['Droit des obligations','Procédure civile','Droit commercial','Droit international privé','Anglais juridique'],'Droit public':['Droit constitutionnel','Droit administratif','Finances publiques','Libertés publiques'],'Économie politique':['Microéconomie','Macroéconomie','Statistiques','Économie du développement'],'Gestion des entreprises':['Comptabilité générale','Marketing','Management','Mathématiques financières'],'Comptabilité et audit':['Audit','Comptabilité analytique','Fiscalité','Contrôle de gestion'],'Informatique':['Algorithmique','Bases de données','Réseaux','Génie logiciel'],'Soins infirmiers':['Anatomie','Soins de base','Pharmacologie','Santé publique']};

/* ---------------- timetable ---------------- */
const TEACH = {};                                          // name → {n,sj,campus,h,c}
function teacher(campus,cycle,sj,v=0){ const k=campus+cycle+sj+(v||''); if(!v&&campus==='tokoin'&&sj==='Mathématiques') return cycle==='Collège'?'Esso Palanga':'Kafui Klutsé'; const r=rng(hash('t'+k)); return (campus==='buj'?pickOf(['Dr. ','Prof. ','Me ',''],r()):'')+nameFor(r,campus==='buj').n; }
const AMZT = {[AMZ[0]]:[[0,7],[1,9],[3,7],[4,10]], [AMZ[1]]:[[0,8],[2,7],[3,8],[5,8]], [AMZ[2]]:[[0,15],[2,8],[3,9],[4,7]], [AMZ[3]]:[[1,7],[3,11],[4,8],[5,7]]};
const TTM = {}, BUSY = new Set();
/* First teacher of the subject who is free for the whole slot: nobody is in two rooms at once. */
const freeT = (campus,cycle,sj,d,h,len=1) => { for(let v=0;;v++){ const n=teacher(campus,cycle,sj,v), ks=Array.from({length:len},(_,i)=>`${n}|${d}|${h+i}`); if(n!=='Kokou Amouzou'&&!ks.some(k=>BUSY.has(k))){ ks.forEach(k=>BUSY.add(k)); return n; } } };
function tt(cl){ if(TTM[cl]) return TTM[cl]; const c=CLS[cl], r=rng(hash('tt'+cl)), out=[], room=c.campus==='buj'?(['Amphithéâtre A','Amphithéâtre B'][cl-CLS.find(x=>x.campus==='buj').id]||'Salle '+(200+cl)):'Salle '+(1+cl%24);
  const put=(d,h,len,sj,te,ro=room)=>out.push({cl,d,h,len,sj,te,ro});
  if(c.cycle==='Université'){ const ue=UE[c.prog]; let i=Math.floor(r()*4); for(let d=0;d<6;d++) [8,10,14].forEach((h,k)=>{ if((d===5&&k>0)||r()<.22) return; const sj=ue[i++%ue.length]; put(d,h,2,sj,freeT('buj',c.prog,sj,d,h,2)); }); }
  else if(SUBJ[c.cycle]){ const amz=AMZT[cl]||[]; const pool=SUBJ[c.cycle].flatMap(([s,w])=>AMZT[cl]&&s==='Mathématiques'?[]:Array(Math.ceil(w/1.4)).fill(s)); let i=Math.floor(r()*pool.length); const step=5;
    for(let d=0;d<6;d++) [7,8,9,10,11,15,16].forEach(h=>{ const a=amz.find(x=>x[0]===d&&x[1]===h); if(a) return put(d,h,1,'Mathématiques','Kokou Amouzou'); if((d===2||d===5)&&h>=(d===5?10:15)) return; if(r()<.1) return; const sj=pool[(i+=step)%pool.length]; put(d,h,1,sj,freeT(c.campus,c.cycle,sj,d,h),sj==='EPS'?'Terrain':sj==='Physique-Chimie'?'Labo PC':room); }); }
  else { const te=teacher(c.campus,c.cycle,'classe'+cl), pool=c.cycle==='Primaire'?['Lecture','Calcul','Écriture','Sciences','Éveil','Chant']:['Accueil','Langage','Jeux','Dessin','Comptines']; let i=0; for(let d=0;d<5;d++) [7,8,9,10,11,15].forEach(h=>{ if(d===2&&h>11) return; put(d,h,1,pool[(i++)%pool.length],te); }); }
  out.forEach(e=>{ const t=TEACH[e.te]??={n:e.te,sj:new Set(),campus:c.campus,cy:new Set(),h:0}; t.sj.add(c.cycle==='Primaire'||c.cycle==='Préscolaire'?'Maître de classe':e.sj); t.cy.add(c.cycle); t.h+=e.len; });
  return TTM[cl]=out; }
CLS.forEach(c=>tt(c.id));
const contract = n => n==='Kokou Amouzou'?'plein':rh('ct'+n)<(/^(Dr|Prof|Me)/.test(n)?.55:.18)?'partiel':'plein';
const coursesOn = (t,campus) => CLS.filter(c=>(campus==='all'||c.campus===campus)&&c.cycle!=='Primaire'&&c.cycle!=='Préscolaire').flatMap(c=>tt(c.id).filter(e=>e.d===wday(t))).sort((a,b)=>a.h-b.h);
const courseKey = e => `${today()}|${e.cl}|${e.h}`;
const lectOf = e => { const k=courseKey(e); if(k in S.lect) return S.lect[k]; const end=e.h+e.len; if(new Date(S.now).getHours()<end) return null; const r=rh(k+e.te); return r<.04?'A':r<.09?'R':'P'; };

/* ---------------- attendance ---------------- */
function attOf(cl){ const k=today()+'|'+cl; if(S.att[k]) return S.att[k]; if(today()!==START_DAY||cl%3===0||AMZ.includes(cl)||CLS[cl].cycle==='Université') return null;
  const A=[],R=[]; CL_OF(cl).forEach(s=>{ const x=rh('att'+k+s.m); if(CAST[cl]?.some(q=>q[0]===s.n)) return; if(x<.045) A.push(s.id); else if(x<.075) R.push(s.id); }); return {A,R,by:'Équipe'}; }
const rolled = campus => CLS.filter(c=>(campus==='all'||c.campus===campus)&&c.cycle!=='Université'&&attOf(c.id));
function attRate(campus){ let n=0,a=0; rolled(campus).forEach(c=>{ n+=CL_OF(c.id).length; a+=attOf(c.id).A.length; }); return n?100-100*a/n:null; }
const attPast = (back,campus) => 92+4*rh('day'+back+campus);
const absences = s => Math.floor(rh('abs'+s.m)*rh('ab2'+s.m)*9) + Object.entries(S.att).filter(([k,v])=>v.A?.includes(s.id)).length;

/* ---------------- journal, SMS, notifications ---------------- */
const STAFF = ['admin','secretary','accountant','cashier'];
function log(a,b,roles=['admin'],go='',by=''){ S.log.unshift({t:S.now,a,b,r:roles,go,by}); S.log.length=Math.min(S.log.length,160); save(); }
function sms(to,text){ S.sms.unshift({t:S.now,to,text}); S.sms.length=Math.min(S.sms.length,80); save(); }
const contactOf = s => isUni(s)?`${s.n} · ${phoneOf(s)}`:`${guardian(s)} · ${phoneOf(s)}`;

/* ---------------- actions ---------------- */
function doPay(sid,amt,met,by,ref){ const s=STU[sid], rc='RC-26-'+String(++S.rc).padStart(5,'0'); const p={id:'n'+uid(),sid,amt,t:S.now,met,ref:rc,ext:ref||'',by}; S.pays.push(p); PAID[sid]=(PAID[sid]||0)+amt;
  sms(contactOf(s),`NANYA : paiement reçu. ${cash(amt,campusOf(s))} pour ${s.n}, reçu ${rc}. Reste à payer : ${cash(balance(s),campusOf(s))}.`);
  log(`Paiement reçu — ${met}`,`${s.n} · ${cash(amt,campusOf(s))}`,['admin','accountant',...(isUni(s)?['univ']:['parent'])],'fin',by); return p; }
const slipKey = r => String(r).toUpperCase().replace(/[^A-Z0-9]/g,'');
function addSlip(x,by){ const k=slipKey(x.ref); const dup=S.slips.find(q=>q.bank===x.bank&&slipKey(q.ref)===k); if(dup) return {err:`Ce bordereau a déjà été présenté par ${STU[dup.sid].n}.`};
  const sl={id:uid(),sid:x.sid,bank:x.bank,ref:x.ref,amt:x.amt,day:x.day||today(),st:'wait',issue:'',truth:x.truth||'ok',by,t:S.now}; S.slips.unshift(sl); log('Bordereau déposé',`${STU[x.sid].n} · ${cash(x.amt,'buj')} · n° ${x.ref}`,['admin','accountant'],'slips',by); return sl; }
function sampleStatement(){ const L=S.slips.filter(q=>q.st==='wait'&&q.truth!=='fake').map(q=>({bank:q.bank,day:q.day,ref:q.ref,amt:q.truth==='amount'?q.amt-50000:q.amt,lab:'VERSEMENT '+STU[q.sid].n.toUpperCase()}));
  const k=uid(); return L.concat([{bank:'Banque A',day:today(),ref:`BV-2026-${20400+k}`,amt:100000,lab:'VERSEMENT ESPECES SANS NOM'},{bank:'Banque B',day:today(),ref:`BV-2026-${20600+k}`,amt:150000,lab:'VERSEMENT MINERVAL'}]); }
function importLines(L){ let added=0,known=0; L.forEach(l=>{ if(S.lines.some(q=>q.bank===l.bank&&slipKey(q.ref)===slipKey(l.ref)&&q.amt===l.amt&&q.day===l.day)) known++; else { S.lines.unshift({id:uid(),...l,sid:null}); added++; } }); return {added,known}; }
function reconcile(){ const res=[]; S.slips.filter(q=>q.st==='wait').forEach(q=>{ const L=S.lines.filter(l=>l.bank===q.bank&&slipKey(l.ref)===slipKey(q.ref)), free=L.filter(l=>l.sid==null), ok=free.find(l=>l.amt===q.amt); const s=STU[q.sid];
    if(ok){ if(q.amt>balance(s)){ q.issue='Montant supérieur au reste à payer'; } else { ok.sid=q.sid; const p=doPay(q.sid,q.amt,'Versement bancaire','Rapprochement',q.ref); q.st='ok'; q.issue=''; q.rc=p.ref; } }
    else if(free.length) q.issue='Montant différent sur le relevé : '+cash(free[0].amt,'buj');
    else if(L.length) q.issue='Versement déjà utilisé pour un autre étudiant';
    else q.issue='Introuvable sur le relevé de la banque';
    res.push(q); });
  const ok=res.filter(q=>q.st==='ok').length, ko=res.length-ok; log('Relevé bancaire rapproché',`${ok} confirmé(s), ${ko} à examiner`,['admin','accountant','cashier'],'slips','Comptabilité'); save(); return res; }
function assignLine(id,sid){ const l=S.lines.find(q=>q.id===id); if(!l||l.sid!=null) return; l.sid=sid; return doPay(sid,l.amt,'Versement bancaire','Comptabilité',l.ref); }
function setRoll(cl,A,R,by){ const prev=S.att[today()+'|'+cl]; S.att[today()+'|'+cl]={A,R,by}; const c=CLS[cl];
  A.filter(i=>!prev?.A.includes(i)).forEach(i=>{ const s=STU[i]; sms(contactOf(s),`NANYA : ${s.n} est absent(e) ce jour à ${hm(S.now)} (${c.n}). Merci de contacter l’établissement.`); if(s.n==='Akossiwa Mensah') log('Absence signalée',`${s.n} n’était pas en classe à ${hm(S.now)}`,['parent'],'accueil',by); });
  log(`Appel fait — ${c.n}`,`${CL_OF(cl).length-A.length} présents, ${A.length} absent(s)`,['admin','secretary'],'presences',by); }
function publish(cl,sj,e,by){ S.pub[`${cl}|${sj}|${e}`]=true; log('Notes publiées',`${sj} · ${EVN[e]} · ${CLS[cl].n}`,['admin','secretary',...(cl===AMZ[0]?['parent']:[]),...(cl===AMZ[2]?['lycee']:[])],'notes',by); }
function enrol(a){ const pre=CAMPUS[a.campus].pre; const s={id:STU.length,n:a.n,g:a.g,cl:a.cl,m:`${pre}-26-${String(++SEQ[pre]).padStart(5,'0')}`,age:ageFor(CLS[a.cl].n),ab:12,w:'new',nw:1}; STU.push(s); PAID[s.id]=0; S.stu.push(s); a.step=4; a.sid=s.id;
  sms(contactOf(s),`NANYA : bienvenue ! ${s.n} est inscrit(e) en ${CLS[a.cl].n}. Matricule ${s.m}.`); log('Nouvelle inscription',`${s.n} · ${CLS[a.cl].n} · ${s.m}`,['admin','accountant'],'eleves','Secrétariat'); return s; }
const ADM_STEPS=['Candidature','Pièces','Test ou entretien','Décision','Inscription'];
const DOCS={ecole:['Extrait de naissance','Dernier bulletin','Photos d’identité','Carnet de vaccination'],uni:['Diplôme ou attestation de réussite','Extrait d’acte de naissance','Copie de la carte d’identité','Photos d’identité']};
const docsFor = a => (a.campus==='buj'?DOCS.uni:DOCS.ecole).filter(d=>S.docs[d]!==false);
const docsMissing = a => docsFor(a).filter(d=>!a.docs.includes(d));
const newAdm = (n,g,cl,step,docs,t=S.now) => ({id:uid(),n,g,cl,campus:CLS[cl].campus,step,docs,t});
const addHw = (cl,sj,title,todo,due,t=S.now) => S.hw.unshift({id:uid(),cl,sj,title,todo,due,t});

/* ---------------- load or start ---------------- */
function freshState(){ S=seedState(); STU.length=BASE_STU; PAID.length=0; BASEPAID.forEach((v,i)=>PAID[i]=v);
  const back=(m)=>START-m*6e4, L=clsOf('buj','L3 Droit privé'), uni=STU.filter(s=>isUni(s)&&balance(s)>200000);
  // bank slips: some confirmed, some waiting (one altered, one the bank never saw)
  const mk=(sid,bank,ref,amt,day,st,truth='ok',issue='')=>S.slips.push({id:uid(),sid,bank,ref,amt,day,st,issue,truth,by:'Caisse Bujumbura',t:at(day)});
  mk(uni[5].id,'Banque A','BV-2026-19874',150000,'2026-12-09','wait'); mk(uni[31].id,'Banque B','BV-2026-19902',100000,'2026-12-09','wait');
  mk(uni[62].id,'Banque A','BV-2026-19911',200000,'2026-12-09','wait','amount'); mk(uni[97].id,'Banque A','BV-2026-99999',150000,'2026-12-08','wait','fake'); mk(uni[121].id,'Banque B','BV-2026-19760',75000,'2026-12-08','wait');
  BASEP.filter(p=>isUni(STU[p.sid])).slice(-7).reverse().forEach((p,i)=>{ const day=dKey(p.t), ref=`BV-2026-${19400-i*37}`; mk(p.sid,BANKS[i%2],ref,p.amt,day,'ok'); S.lines.push({id:uid(),bank:BANKS[i%2],day,ref,amt:p.amt,lab:'VERSEMENT '+STU[p.sid].n.toUpperCase(),sid:p.sid}); });
  S.lines.unshift({id:uid(),bank:'Banque A',day:'2026-12-07',ref:'BV-2026-19655',amt:100000,lab:'VERSEMENT ESPECES SANS NOM',sid:null});
  // admissions
  const all=DOCS.ecole, au=DOCS.uni;
  [['Mélissa Ahiadzro','F',clsOf('tokoin','6ème A'),3,all],['Diane Irakoze','F',clsOf('buj','L1 Droit privé'),3,au.slice(0,2)],['Jonas Koudawo','M',clsOf('buj','L1 Informatique'),2,au],['Prisca Nikiema','F',clsOf('tokoin','CP1'),3,all],['Eli Kpatcha','M',clsOf('tokoin','Seconde C'),1,all.slice(0,1)],['Fabrice Hakizimana','M',clsOf('buj','L1 Soins infirmiers'),3,au],['Nadia Gnassou','F',clsOf('kara','Petite Section'),2,all],['Sélom Afeli','M',clsOf('agoe','4ème'),0,[]],['Grâce Kaneza','F',clsOf('buj','L1 Gestion'),1,au.slice(0,3)]].forEach((x,i)=>S.adm.push(newAdm(x[0],x[1],x[2],x[3],x[4].slice(),back(600+i*700))));
  // homework
  addHw(AMZ[0],'Mathématiques','Équations du second degré','Exercices 4 à 9, page 61','2026-12-14',back(1440)); addHw(AMZ[0],'Français','Le texte argumentatif','Rédiger une introduction','2026-12-11',back(1500));
  addHw(AMZ[1],'Mathématiques','Théorème de Thalès','Exercices 12 et 14, page 87','2026-12-12',back(1600)); addHw(AMZ[2],'Mathématiques','Fonctions dérivées','Exercices 21 à 25, page 132','2026-12-14',back(1300)); addHw(AMZ[2],'Histoire-Géo','La révolution industrielle','Exposé en binôme','2026-12-15',back(1800)); addHw(AMZ[2],'Physique-Chimie','Oxydoréduction','Compte rendu de TP','2026-12-16',back(1900));
  const cm2=clsOf('tokoin','CM2'); addHw(cm2,'Lecture','Lecture','Lire les pages 12 et 13','2026-12-11',back(1300)); addHw(cm2,'Calcul','Tables','Apprendre la table de 8','2026-12-11',back(1310)); addHw(cm2,'Sciences','Les plantes','Dessiner une plante et ses racines','2026-12-14',back(1320));
  S.msgs=[{id:uid(),t:back(1500),to:'all',a:'Kermesse de fin d’année',b:'Samedi 19 décembre à partir de 9 h. Venez nombreux !'},{id:uid(),t:back(3000),to:AMZ[0],a:'Conseil de classe',b:'Lundi 14 décembre à 15 h, en salle 12.'}];
  // journal
  const h=(min,a,b,r,go)=>S.log.push({t:back(min),a,b,r,go,by:''});
  h(6,'Cours commencé','4ème B · Mathématiques · Salle 9',['admin'],'cours'); h(14,'Paiement reçu — T-Money','Kossi Agbéko · 60 000 FCFA',['admin','accountant'],'fin'); h(21,'Bordereau déposé',`${STU[uni[31].id].n} · 100 000 BIF`,['admin','accountant'],'slips'); h(33,'Appel fait — 6ème A','24 présents, 1 absent',['admin','secretary'],'presences'); h(47,'Enfant récupéré','Essi Adjovi · par sa tante, pièce vérifiée',['admin','secretary'],''); h(58,'Dossier d’admission complet','Fabrice Hakizimana · L1 Soins infirmiers',['admin','secretary'],'admissions'); h(70,'Ouverture de la journée','4 campus connectés',['admin'],'');
  S.sms=[{t:back(14),to:'Parent de Kossi Agbéko',text:'NANYA : paiement reçu. 60 000 FCFA pour Kossi Agbéko.'},{t:back(1200),to:'Parents de 3ème A',text:'NANYA : conseil de classe le 14 décembre à 15 h.'}];
}
(function load(){ let x; try{ x=JSON.parse(localStorage.getItem(KEY)); }catch{}
  if(!x||!x.now){ freshState(); return; } S={...seedState(),...x};
  S.stu.forEach(s=>{ STU[s.id]=s; PAID[s.id]=0; const pre=CAMPUS[campusOf(s)].pre; SEQ[pre]++; }); S.pays.forEach(p=>PAID[p.sid]=(PAID[p.sid]||0)+p.amt); })();
function resetDemo(){ try{ localStorage.removeItem(KEY); }catch{} clearTimeout(saveT); location.reload(); }
