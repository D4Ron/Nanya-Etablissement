/* Teaching: subjects and programmes, timetables, attendance, grades, results, deliberations, preschool, teacher space. */
'use strict';
const classBar = (cl,extra='') => `<div class="tools">${sel('cl',classOpts(cl),UI.cl)}${extra}</div>`;
const periodSel = ps => sel('pe',ps.map(p=>[p.id,p.name]),UI.pe);
const mine = () => D.get('mine','/api/academics/my-assignments');
/* Teachers see only their classes; the office sees them all. */
async function myClasses(){ if(App.space!=='teacher') return pickClass();
  const a=await mine(), seen=new Map(); a.forEach(x=>seen.set(x.classId,{id:x.classId,name:x.className})); const cl=[...seen.values()];
  if(!cl.some(c=>c.id===UI.cl)) UI.cl=cl[0]?.id; return cl; }

/* ---------------- Subjects and programmes ---------------- */
V.programmes=async el=>{ const [sj,lv]=await Promise.all([D.subjects(),D.levels()]), cl=await pickClass(), m=App.can('curriculum.manage');
  if(!lv.some(l=>l.id===UI.lv)) UI.lv=lv[0]?.id;
  const [cur,asg,staff]=await Promise.all([UI.lv?API.get(`/api/academics/levels/${UI.lv}/curriculum`):[],UI.cl?API.get(`/api/academics/classes/${UI.cl}/assignments`):[],m?D.staff():[]]);
  V._pg={cur,asg,sj,staff:staff.filter(s=>s.position==='TEACHER')};
  el.innerHTML=`${head('Pédagogie','Matières et programmes',m?btn('Nouvelle matière','btn-line','data-act="newSubject"','plus'):'')}
  <div class="cols c-11">${panel('Programme d’un niveau','Coefficients et heures par semaine',`<div class="tools">${sel('lv',lv.map(l=>[l.id,l.name]),UI.lv)}<span class="sp">${m?btn('Modifier','btn-line','data-act="editCur"','pen'):''}</span></div>${table(['Matière','>Coef.','>Crédits','>H/sem.'],cur.map(c=>row(`<td>${esc(c.subject)}</td><td class="right">${num(c.coefficient)}</td><td class="right">${c.credits??'—'}</td><td class="right">${num(c.weeklyHours)}</td>`)),'Aucune matière au programme.')}`,'','pb flush')}
  ${panel('Enseignants d’une classe','Qui enseigne quoi',`${classBar(cl,`<span class="sp">${m?btn('Modifier','btn-line','data-act="editAsg"','pen'):''}</span>`)}${table(['Matière','Enseignant','>H/sem.'],asg.map(a=>row(`<td>${esc(a.subject)}</td><td>${esc(a.teacher||'—')}</td><td class="right">${num(a.weeklyHours)}</td>`)),'Aucune affectation.')}`,'','pb flush')}</div>
  ${panel('Toutes les matières',`${sj.length}`,`<p>${sj.map(s=>esc(s.name)+(s.code?` <small class="muted">${esc(s.code)}</small>`:'')).join(' · ')||'<span class="muted">Aucune.</span>'}</p>`)}`; };
ACT.newSubject=()=>form('Nouvelle matière',fld('Nom',inp('name','','required'))+fld('Code',inp('code')),async v=>{ await API.post('/api/academics/subjects',{name:v.name,code:nn(v.code)}); closeAll(); changed(); });
ACT.editCur=()=>{ const {cur,sj}=V._pg, by=new Map(cur.map(c=>[c.subjectId,c]));
  form('Programme du niveau',`<p class="muted">Laissez le coefficient vide pour retirer une matière.</p>${table(['Matière','Coef.','Crédits','H/sem.'],sj.map(s=>{ const c=by.get(s.id)||{}; return row(`<td>${esc(s.name)}</td><td><input class="cell" name="co_${s.id}" value="${c.coefficient??''}" inputmode="decimal"></td><td><input class="cell" name="cr_${s.id}" value="${c.credits??''}" inputmode="numeric"></td><td><input class="cell" name="wh_${s.id}" value="${c.weeklyHours??''}" inputmode="decimal"></td>`); }))}`,
  async v=>{ const body=sj.filter(s=>v['co_'+s.id]!=='').map(s=>({subjectId:s.id,coefficient:+v['co_'+s.id].replace(',','.'),credits:nn(v['cr_'+s.id]),weeklyHours:nn(v['wh_'+s.id].replace(',','.')),teachingUnitId:by.get(s.id)?.teachingUnitId||null}));
    await API.put(`/api/academics/levels/${UI.lv}/curriculum`,body); closeAll(); toast('Programme enregistré'); App.reload(); },'Enregistrer',false); };
ACT.editAsg=()=>{ const {asg,sj,staff}=V._pg, by=new Map(asg.map(a=>[a.subjectId,a]));
  form('Enseignants de la classe',`<p class="muted">Choisissez « — » pour retirer une matière de la classe.</p>${table(['Matière','Enseignant','H/sem.'],sj.map(s=>{ const a=by.get(s.id); return row(`<td>${esc(s.name)}</td><td><select class="cell" name="t_${s.id}"><option value="">—</option><option value="none" ${a&&!a.teacherId?'selected':''}>Sans enseignant</option>${staff.map(t=>`<option value="${t.id}" ${a?.teacherId===t.id?'selected':''}>${esc(t.name)}</option>`).join('')}</select></td><td><input class="cell" name="h_${s.id}" value="${a?.weeklyHours??''}" inputmode="decimal"></td>`); }))}`,
  async v=>{ const body=sj.filter(s=>v['t_'+s.id]).map(s=>({subjectId:s.id,teacherId:v['t_'+s.id]==='none'?null:v['t_'+s.id],weeklyHours:nn(v['h_'+s.id].replace(',','.'))}));
    await API.put(`/api/academics/classes/${UI.cl}/assignments`,body); closeAll(); D.clear(); toast('Affectations enregistrées'); App.reload(); },'Enregistrer',false); };

/* ---------------- Timetables ---------------- */
const week = slots => { const days=[1,2,3,4,5,6].filter(d=>d<6||slots.some(s=>s.weekday===d));
  return `<div class="wk">${days.map(d=>`<div class="day"><h5>${WEEKDAYS[d]}</h5>${slots.filter(s=>s.weekday===d).sort((a,b)=>String(a.startsAt).localeCompare(b.startsAt)).map(s=>`<div class="slot"><b>${hm(s.startsAt)}–${hm(s.endsAt)}</b> ${esc(s.subject)}<small>${esc([App.space==='teacher'?s.className:s.teacher,s.room].filter(Boolean).join(' · '))}</small>${App.can('timetable.manage')&&s.id?`<button class="btn-text" data-act="delSlot" data-id="${s.id}" style="font-size:12px">Retirer</button>`:''}</div>`).join('')||'<small class="muted">—</small>'}</div>`).join('')}</div>`; };
V.edt=async el=>{
  if(App.space==='teacher'){ const s=await API.get('/api/academics/my-timetable'); el.innerHTML=`${head('Mon travail','Mon emploi du temps')}${panel('Semaine','',week(s))}`; return; }
  const cl=await pickClass(), s=UI.cl?await API.get(`/api/academics/classes/${UI.cl}/timetable`):[];
  el.innerHTML=`${head('Pédagogie','Emplois du temps',App.can('timetable.manage')&&UI.cl?btn('Ajouter un cours','btn-ink','data-act="newSlot"','plus'):'')}${classBar(cl)}${panel('Semaine','',week(s))}`; };
ACT.newSlot=async()=>{ const [asg,rm]=await Promise.all([API.get(`/api/academics/classes/${UI.cl}/assignments`),D.rooms()]);
  form('Ajouter un cours',`${fld('Matière',pick('assignmentId',asg.map(a=>[a.id,a.subject+(a.teacher?' · '+a.teacher:'')]),'','Choisir','required'))}<div class="grid-form">${fld('Jour',pick('weekday',[1,2,3,4,5,6].map(d=>[d,WEEKDAYS[d]]),1))}${fld('Salle',pick('roomId',rm.map(r=>[r.id,r.name]),'','—'))}${fld('Début',inp('startsAt','08:00','type="time" required'))}${fld('Fin',inp('endsAt','10:00','type="time" required'))}</div><p class="muted">Le serveur refuse un cours qui chevauche un autre cours de la classe, de l’enseignant ou de la salle.</p>`,
  async v=>{ await API.post('/api/academics/timetable',{...v,weekday:+v.weekday,roomId:nn(v.roomId)}); closeAll(); toast('Cours ajouté'); App.reload(); }); };
ACT.delSlot=async d=>{ if(!confirm('Retirer ce cours de l’emploi du temps ?')) return; await API.del('/api/academics/timetable/'+d.id); App.reload(); };

/* ---------------- Attendance ---------------- */
V.presences=async el=>{ const cl=await myClasses(); if(UI.dayOn!==today()){ UI.day=UI.dayOn=today(); }   // an application left open overnight starts on the new day
  if(!UI.cl){ el.innerHTML=`${head('Pédagogie','Présences')}${empty('Aucune classe.')}`; return; }
  const [pupils,done0]=await Promise.all([API.get(`/api/school/classes/${UI.cl}/students`),API.get(`/api/academics/classes/${UI.cl}/attendance`+q({date:UI.day})).catch(e=>{ if(e.status===0) return null; throw e; })]);
  // Offline: today can start from a blank sheet; another day not on this device may already have its roll call, so it is not offered.
  const unknown=!done0&&UI.day!==today(), done=done0||[];
  const by=new Map(done.map(r=>[r.studentId,r])), canRec=App.can('attendance.record')&&!unknown, canJust=App.can('attendance.view');
  el.innerHTML=`${head(App.space==='teacher'?'Mon travail':'Pédagogie','Présences')}
  ${classBar(cl,`<input type="date" class="sel" data-ui="day" value="${UI.day}"><span class="sp muted">${done.length?`${done.filter(r=>r.status!=='PRESENT').length} absent(s) ou retard(s) enregistrés`:unknown?'L’appel de ce jour n’est pas sur cet appareil : ouvrez-le avec internet':'Appel pas encore fait'}</span>`)}
  ${canRec?`<form data-form="roll">`:''}${panel('Appel',`${pupils.length} élèves`,table(['Élève','Statut','Retard (min)','Motif',''],pupils.map(p=>{ const r=by.get(p.id), s=r?.status||'PRESENT';
    return row(`<td>${person(p.firstName+' '+p.lastName,p.matricule)}</td><td>${canRec?`<select class="cell" name="s_${p.id}">${opts(enumOpts(L.att),s)}</select>`:esc(L.att[s])}</td><td>${canRec?`<input class="cell" name="m_${p.id}" value="${r?.minutesLate??''}" inputmode="numeric">`:(r?.minutesLate??'')}</td><td>${canRec?`<input class="cell" style="width:180px;text-align:left" name="r_${p.id}" value="${esc(r?.reason||'')}">`:esc(r?.reason||'')}</td><td class="right">${r&&r.status!=='PRESENT'?(r.justified?st('ok','Justifiée'):canJust&&r.id?btn('Justifier','btn-text',`data-act="justify" data-id="${r.id}"`):''):''}</td>`); }),'Aucun élève dans cette classe.')+(canRec?`<div style="padding:12px 16px;display:flex;gap:10px;align-items:center">${btn('Enregistrer l’appel','btn-ink','type="submit"','check')}<span class="muted">Les familles des absents sont prévenues par SMS.</span><p class="err" id="fErr"></p></div>`:''),'','pb flush')}${canRec?'</form>':''}`;
  V._roll=pupils; };
FORMS.roll=async v=>{ const marks=V._roll.map(p=>({studentId:p.id,status:v['s_'+p.id],minutesLate:nn(v['m_'+p.id]),reason:nn(v['r_'+p.id])}));
  const r=await API.post('/api/academics/attendance',{classId:UI.cl,date:UI.day,marks}); if(r?.queued) return App.reload(); toast(`Appel enregistré${r.familiesTexted?` · ${r.familiesTexted} famille(s) prévenue(s)`:''}`); App.reload(); };
ACT.justify=d=>form('Justifier l’absence',fld('Motif',inp('reason','','required placeholder="Certificat médical…"')),async v=>{ await API.post(`/api/academics/attendance/${d.id}/justify`+q({reason:v.reason})); closeAll(); toast('Absence justifiée'); App.reload(); });

/* ---------------- Grades ---------------- */
V.notes=async(el,asmId)=>{ if(asmId) return gradeSheet(el,asmId);
  const cl=await myClasses(); const ps=await pickPeriod();
  if(!UI.cl){ el.innerHTML=`${head('Pédagogie','Notes')}${empty('Aucune classe.')}`; return; }
  let list=await API.get(`/api/academics/classes/${UI.cl}/assessments`);
  if(App.space==='teacher'){ const a=new Set((await mine()).map(x=>x.id)); list=list.filter(x=>a.has(x.assignmentId)); }
  if(UI.pe) list=list.filter(x=>x.periodId===UI.pe);
  el.innerHTML=`${head(App.space==='teacher'?'Mon travail':'Pédagogie','Notes',App.can('grades.enter')?btn('Nouvelle évaluation','btn-ink','data-act="newAsm"','plus'):'')}
  ${classBar(cl,periodSel(ps))}${panel('Évaluations',`${list.length}`,table(['Évaluation','Matière','Type','Date','>Sur','État',''],list.map(a=>row(`<td><b>${esc(a.title)}</b></td><td>${esc(a.subject)}</td><td>${esc(lab(L.asmt,a.type))}</td><td>${day(a.heldOn)}</td><td class="right">${num(a.maxScore)}</td><td>${a.publishedAt?st('ok','Publiée'):st('warn','Brouillon')}</td><td class="right">${btn('Saisir les notes','btn-text',`data-go="notes/${a.id}"`)}</td>`)),'Aucune évaluation pour cette période.'),'','pb flush')}`; };
ACT.newAsm=async()=>{ let asg=App.space==='teacher'?(await mine()).filter(a=>a.classId===UI.cl):await API.get(`/api/academics/classes/${UI.cl}/assignments`); const ps=await D.periods();
  form('Nouvelle évaluation',`${fld('Matière',pick('assignmentId',asg.map(a=>[a.id,a.subject]),'','Choisir','required'))}${fld('Titre',inp('title','','required placeholder="Devoir n°1"'))}<div class="grid-form">${fld('Type',pick('type',enumOpts(L.asmt),'HOMEWORK'))}${fld('Période',pick('periodId',ps.map(p=>[p.id,p.name]),UI.pe))}${fld('Date',inp('heldOn',today(),'type="date"'))}${fld('Noté sur',inp('maxScore','20','inputmode="decimal"'))}${fld('Poids',inp('weight','1','inputmode="decimal"'))}</div>`,
  async v=>{ const a=await API.post('/api/academics/assessments',{...v,maxScore:+v.maxScore.replace(',','.'),weight:+v.weight.replace(',','.')}); closeAll(); App.go('notes/'+a.id); }); };
async function gradeSheet(el,id){ V._blank=false; const cl=await myClasses(), list=await API.get(`/api/academics/classes/${UI.cl}/assessments`).catch(()=>[]);
  let a=list.find(x=>x.id===id); if(!a){ for(const c of cl){ const l=await API.get(`/api/academics/classes/${c.id}/assessments`); a=l.find(x=>x.id===id); if(a){ UI.cl=c.id; break; } } }
  const [saved,roster]=await Promise.all([API.get(`/api/academics/assessments/${id}/grades`).catch(e=>{ if(e.status!==0) throw e; V._blank=true; return []; }),API.get(`/api/school/classes/${UI.cl}/students`)]), edit=App.can('grades.enter')&&!V._blank;   // saving a blank sheet would erase marks this device does not have
  // One row per pupil of the class, with the grade already entered if there is one.
  const by=new Map(saved.map(g=>[g.studentId,g]));
  const grades=roster.map(p=>({studentId:p.id,student:p.lastName+' '+p.firstName,score:null,absent:false,comment:null,...by.get(p.id)}));
  saved.filter(g=>!roster.some(p=>p.id===g.studentId)).forEach(g=>grades.push(g));
  el.innerHTML=`${head(`<a href="#/notes">Notes</a> › ${esc(a?.subject||'')}`,esc(a?.title||'Évaluation'),[a&&!a.publishedAt&&App.can('grades.publish')&&btn('Publier aux familles','btn-ink','data-act="publish" data-id="'+id+'"','msg')].filter(Boolean).join(''))}
  ${a?`<p class="muted" style="margin:-4px 0 14px">${esc(lab(L.asmt,a.type))} · ${day(a.heldOn)} · sur ${num(a.maxScore)} · ${esc(a.period)} · ${a.publishedAt?'publiée le '+when(a.publishedAt):'pas encore publiée (les familles ne la voient pas)'}</p>`:''}
  ${V._blank?'<p class="muted" style="margin:-4px 0 14px">Les notes déjà saisies ne sont pas sur cet appareil : ouvrez cette évaluation avec internet avant de la modifier.</p>':''}
  ${edit?'<form data-form="grades">':''}${panel('Notes',`${grades.length} élèves`,table(['Élève','>Note','Absent','Appréciation'],grades.map(g=>row(`<td>${esc(g.student)}</td><td class="right">${edit?`<input class="cell" name="n_${g.studentId}" value="${g.score??''}" inputmode="decimal">`:num(g.score)}</td><td>${edit?`<input type="checkbox" name="a_${g.studentId}" ${g.absent?'checked':''}>`:(g.absent?'Absent':'')}</td><td>${edit?`<input class="cell" style="width:220px;text-align:left" name="c_${g.studentId}" value="${esc(g.comment||'')}">`:esc(g.comment||'')}</td>`)))+(edit?`<div style="padding:12px 16px;display:flex;gap:10px;align-items:center">${btn('Enregistrer','btn-ink','type="submit"')}<p class="err" id="fErr"></p></div>`:''),'','pb flush')}${edit?'</form>':''}`;
  V._gr={id,grades,max:a?.maxScore}; }
FORMS.grades=async v=>{ const {id,grades,max}=V._gr; const body=grades.map(g=>{ const s=v['n_'+g.studentId].replace(',','.'); return {studentId:g.studentId,score:s===''?null:+s,absent:!!v['a_'+g.studentId],comment:nn(v['c_'+g.studentId])}; });
  const bad=body.find(b=>b.score!==null&&(isNaN(b.score)||b.score<0||(max&&b.score>max))); if(bad) return err(`Une note n’est pas valable (0 à ${num(max)}).`);
  const r=await API.put(`/api/academics/assessments/${id}/grades`,body); if(r?.queued) return App.reload(); toast('Notes enregistrées'); App.reload(); };
ACT.publish=async d=>{ if(!confirm('Publier ces notes ? Les familles les verront et recevront un SMS.')) return; const r=await API.post(`/api/academics/assessments/${d.id}/publish`); toast(`Notes publiées · moyenne ${num(r.statistics?.mean)} · ${r.familiesTexted} SMS`); App.reload(); };

/* ---------------- Results and report cards ---------------- */
V.resultats=async el=>{ const cl=await pickClass(), ps=await pickPeriod();
  if(!UI.cl||!UI.pe){ el.innerHTML=`${head('Pédagogie','Résultats et bulletins')}${empty('Il faut une classe et une période.')}`; return; }
  const r=await API.get(`/api/academics/classes/${UI.cl}/results`+q({periodId:UI.pe})), pr=App.can('reports.print');
  el.innerHTML=`${head('Pédagogie','Résultats et bulletins')}${classBar(cl,periodSel(ps)+'<span class="sp"></span>'+btn('Rapport de fin d’année','btn-line','data-act="eoy"','dl'))}
  <section class="panel strip rise">${fig('Moyenne de la classe',r.classMean??0,2,'/20')}${fig('Élèves au-dessus de '+num(r.passMark),r.passed,0,'')}${fig('Élèves classés',r.students.length,0,'')}</section>
  ${panel('Moyennes','Seules les évaluations publiées comptent',table(['>Rang','Élève',...r.subjects.map(s=>'>'+esc(s.subject)+` <small class="muted">×${num(s.coefficient)}</small>`),'>Moyenne',''],r.students.map(s=>row(`<td class="right">${s.rank??'—'}</td><td>${esc(s.name)}</td>${r.subjects.map(c=>`<td class="right">${num(s.subjects[c.assignmentId])}</td>`).join('')}<td class="right"><b>${num(s.average)}</b></td><td class="right">${pr?btn('Bulletin','btn-text',`data-act="rcPdf" data-id="${s.studentId}"`):''}</td>`)),'Aucune note publiée pour cette période.'),'','pb flush')}`; };
ACT.rcPdf=d=>API.pdf(`/api/academics/students/${d.id}/report-card?periodId=${UI.pe}`);

/* End-of-year exam report for the inspection ("rapport de compo"): enrolled, absent, dropped out, sat, passed,
   failed per level and sex, and the range of marks per subject. Shown here, downloaded as the Excel model. */
ACT.eoy=async()=>{ const [cy,ps]=await Promise.all([D.cycles(),D.periods()]); const types=[...new Set(cy.filter(c=>c.type!=='PRESCHOOL').map(c=>c.type))];
  const def=types.includes('LOWER_SECONDARY')?'LOWER_SECONDARY':types[0];
  form('Rapport de fin d’année',`<p class="muted">Le rapport de compositions demandé par l’inspection : pour chaque niveau du cycle, inscrits, absents, abandons, élèves qui ont composé, admis et échoués (garçons, filles, total), puis la fourchette des notes par matière. Il s’ouvre ici et se télécharge au format Excel du modèle.</p>
    ${fld('Cycle',pick('cycle',types.map(t=>[t,cy.find(c=>c.type===t).name]),def))}
    ${fld('Période',pick('period',[['0','Année entière (moyenne des périodes)'],...ps.map(p=>[String(p.position),p.name])],'0'))}
    <label class="chk"><input type="checkbox" name="compositionsOnly" checked> Compositions seulement (évaluations de type examen)</label>
    ${App.me.superAdmin?`<label class="chk"><input type="checkbox" name="group"> Tous les établissements du groupe (une ligne chacun)</label>`:''}`,
    async v=>{ UI.eoyQ=q({cycle:v.cycle,period:v.period,compositionsOnly:v.compositionsOnly,group:v.group||false}); closeAll(); eoyShow(await API.get('/api/academics/end-of-year-report'+UI.eoyQ)); },'Voir le rapport',true); };
const eoyN = c => `<td class="right">${c.g}</td><td class="right">${c.f}</td><td class="right"><b>${c.t}</b></td>`;
const eoyP = (a,b) => b.t?num(a.t*100/b.t)+' %':'—';
function eoyShow(r){ const one=r.establishments.length===1;
  const body=r.establishments.map(e=>`${one?'':`<h4 style="margin:18px 0 6px">${esc(e.establishment)}</h4>`}${e.missingGender?`<p class="err">${e.missingGender} élève${e.missingGender>1?'s':''} sans sexe renseigné, non compté${e.missingGender>1?'s':''} : compléter leur fiche.</p>`:''}
    ${table(['Niveau','>Inscrits G','>F','>T','>Absents G','>F','>T','>Abandons G','>F','>T','>Composé G','>F','>T','>Admis G','>F','>T','>% admis'],
      [...e.levels,e.total].map(l=>row(`<td>${l.level==='TOTAL'?'<b>Total</b>':esc(l.level)}</td>${eoyN(l.enrolled)}${eoyN(l.absent)}${eoyN(l.dropped)}${eoyN(l.sat)}${eoyN(l.passed)}<td class="right"><b>${eoyP(l.passed,l.sat)}</b></td>`)),'Aucun niveau dans ce cycle.')}
    ${e.ranges.filter(x=>x.sat.t).map(x=>`<h4 style="margin:14px 0 6px">Fourchettes — ${esc(x.level)}</h4>${table(['Matière','>≥ 10','>Min','>Max','>Moyenne','>0–6','>6–10','>10–15','>15–20'],x.subjects.map(s=>row(`<td>${esc(s.name)}</td><td class="right">${s.atLeastTen}</td><td class="right">${num(s.min)}</td><td class="right">${num(s.max)}</td><td class="right">${num(s.mean)}</td><td class="right">${s.below6}</td><td class="right">${s.from6to10}</td><td class="right">${s.from10to15}</td><td class="right">${s.from15to20}</td>`)),'Aucune matière.')}`).join('')}`).join('');
  sheet(`<div class="paysheet"><div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px"><div><h3>Rapport ${esc(r.scope==='Année entière'?'de fin d’année':r.scope)} ${esc(r.year)}</h3><p class="muted">${esc(r.cycle)} · ${r.compositionsOnly?'compositions seulement':'toutes les évaluations'} · admis à partir de ${num(r.passMark)}/20</p></div><button type="button" class="ibtn" data-close>${ic('x')}</button></div>
    <div class="tools">${btn('Télécharger (Excel)','btn-ink','data-act="eoyXlsx"','dl')}</div>${body}</div>`,false); }
ACT.eoyXlsx=async()=>{ try{ const res=await API.call('GET','/api/academics/end-of-year-report.xlsx'+UI.eoyQ,undefined,{raw:true}); const b=await res.blob();
  const name=(/filename="([^"]+)"/.exec(res.headers.get('content-disposition')||'')||[])[1]||'rapport-fin-annee.xlsx';
  const a=document.createElement('a'); a.href=URL.createObjectURL(b); a.download=name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(()=>URL.revokeObjectURL(a.href),4000); }catch(e){ toast(e.message); } };

V.deliberations=async el=>{ const cl=await pickClass(); if(!UI.cl){ el.innerHTML=`${head('Pédagogie','Délibérations')}${empty('Aucune classe.')}`; return; }
  const rows=await API.get(`/api/academics/classes/${UI.cl}/deliberation`);
  el.innerHTML=`${head('Pédagogie','Délibérations de fin d’année')}${classBar(cl)}<p class="muted" style="margin:-4px 0 14px">La décision proposée vient de la moyenne annuelle et du seuil de passage. Le conseil peut la changer. Les admis passent au niveau suivant à l’inscription de l’année prochaine.</p>
  <form data-form="delib">${panel('Décisions',`${rows.length} élèves`,table(['>Rang','Élève','>Moyenne annuelle','Proposé','Décision du conseil'],rows.map(r=>row(`<td class="right">${r.rank??'—'}</td><td>${esc(r.student)}</td><td class="right">${num(r.annualAverage)}</td><td>${esc(lab(L.dec,r.suggested))}</td><td><select class="cell" name="d_${r.enrolmentId}">${opts(enumOpts(L.dec),r.decision||r.suggested)}</select></td>`)),'Aucun élève.')+`<div style="padding:12px 16px;display:flex;gap:10px">${btn('Enregistrer les décisions','btn-ink','type="submit"','check')}<p class="err" id="fErr"></p></div>`,'','pb flush')}</form>`; V._dl=rows; };
FORMS.delib=async v=>{ await API.put(`/api/academics/classes/${UI.cl}/deliberation`,V._dl.map(r=>({enrolmentId:r.enrolmentId,decision:v['d_'+r.enrolmentId],notes:null}))); toast('Décisions enregistrées'); App.reload(); };

V.bulletins=async el=>{ const s=await API.get('/api/academics/report-settings');
  el.innerHTML=`${head('Réglages','Modèle de bulletin')}<div class="cols c-21">${panel('Présentation','',`<form class="paysheet" data-form="rs" style="padding:0">${fld('Style',pick('style',[["COEFFICIENTS","Moyenne pondérée par coefficients"],["SIMPLE","Moyenne simple"]],s.style))}${fld('Ligne du ministère (en-tête)',inp('ministryLine',s.ministryLine))}${fld('Devise',inp('motto',s.motto))}${fld('Seuil de passage (/20)',inp('passMark',s.passMark,'inputmode="decimal"'))}<label class="chk"><input type="checkbox" name="showRank" ${s.showRank?'checked':''}> Afficher le rang de l’élève</label><p class="err" id="fErr"></p>${btn('Enregistrer','btn-ink','type="submit"')}</form>`)}
  ${panel('Aperçu','',`<p class="muted">Imprimez un bulletin depuis Résultats et bulletins pour voir le rendu.</p>`)}</div>`; };
FORMS.rs=async v=>{ await API.put('/api/academics/report-settings',{...v,ministryLine:nn(v.ministryLine),motto:nn(v.motto),passMark:+String(v.passMark).replace(',','.')}); toast('Modèle enregistré'); };

/* ---------------- Teacher presence ---------------- */
V.heures=async el=>{ const to=UI.hto||today(), from=UI.hfrom||to.slice(0,8)+'01'; const rows=await API.get('/api/academics/teaching-hours'+q({from,to}));
  el.innerHTML=`${head('Pédagogie','Présence des enseignants',btn('Pointer un cours','btn-ink','data-act="check"','check'))}<div class="tools"><input type="date" class="sel" data-ui="hfrom" value="${from}"><input type="date" class="sel" data-ui="hto" value="${to}"></div>
  ${panel('Heures assurées','Pour la paie des vacataires',table(['Enseignant','>Cours pointés','>Absences','>Heures'],rows.map(r=>row(`<td>${esc(r.teacher)}</td><td class="right">${r.lectures}</td><td class="right">${r.absent}</td><td class="right"><b>${num(r.hoursTaught,1)}</b></td>`)),'Aucun cours pointé sur la période.'),'','pb flush')}`; };
ACT.check=async()=>{ const cl=await pickClass(), slots=(await Promise.all(cl.map(c=>API.get(`/api/academics/classes/${c.id}/timetable`)))).flat().filter(s=>s.weekday===((new Date().getDay()+6)%7)+1);
  form('Pointer un cours',`${fld('Cours d’aujourd’hui',pick('slotId',slots.map(s=>[s.id,`${hm(s.startsAt)} ${s.className} · ${s.subject} · ${s.teacher||''}`]),'','Choisir','required'))}<div class="grid-form">${fld('Statut',pick('status',[['PRESENT','Présent'],['LATE','En retard'],['ABSENT','Absent']],'PRESENT'))}${fld('Arrivé à',inp('arrivedAt','','type="time"'))}</div>`,
  async v=>{ const r=await API.post('/api/academics/lecture-checks',{slotId:v.slotId,date:today(),status:v.status,arrivedAt:nn(v.arrivedAt)}); closeAll(); if(!r?.queued) toast('Cours pointé'); App.reload(); }); };

/* ---------------- Preschool skills ---------------- */
V.competences=async el=>{ const cl=await pickClass(), ps=await pickPeriod(); const pupils=UI.cl?await API.get(`/api/school/classes/${UI.cl}/students`):[];
  if(!pupils.some(p=>p.id===UI.kid)) UI.kid=pupils[0]?.id;
  const sk=UI.kid&&UI.pe?await API.get(`/api/academics/students/${UI.kid}/skills`+q({periodId:UI.pe})).catch(e=>{ if(e.status!==0) throw e; return null; }):[];
  el.innerHTML=`${head('Préscolaire','Livret de compétences',UI.kid?btn('Évaluer une compétence','btn-ink','data-act="skill"','plus'):'')}${classBar(cl,periodSel(ps)+(pupils.length?sel('kid',pupils.map(p=>[p.id,p.firstName+' '+p.lastName]),UI.kid):''))}
  <p class="muted" style="margin:-4px 0 14px">Au préscolaire, pas de notes : chaque compétence est acquise, en cours ou non acquise.${sk?'':' <b>Le livret de cet élève n’est pas encore sur cet appareil.</b>'}</p>
  <div class="cols c-11">${Object.entries(L.skillD).map(([k,l])=>panel(l,'',(sk||[]).filter(s=>s.domain===k).map(s=>`<p style="margin:6px 0">${s.level==='ACQUIRED'?st('ok','Acquis'):s.level==='IN_PROGRESS'?st('warn','En cours'):st('bad','Non acquis')} ${esc(s.skill)}${s.comment?`<br><small class="muted">${esc(s.comment)}</small>`:''}</p>`).join('')||'<p class="muted">Rien d’évalué.</p>')).join('')}</div>`; };
ACT.skill=()=>form('Évaluer une compétence',`${fld('Domaine',pick('domain',enumOpts(L.skillD),'LANGUAGE'))}${fld('Compétence',inp('skill','','required placeholder="Reconnaît les couleurs"'))}${fld('Niveau',pick('level',enumOpts(L.skillL),'IN_PROGRESS'))}${fld('Observation',area('comment'))}`,
  async v=>{ const r=await API.post('/api/academics/skills',{...v,studentId:UI.kid,periodId:UI.pe,comment:nn(v.comment)}); closeAll(); if(!r?.queued) toast('Enregistré'); App.reload(); });

/* ---------------- Teacher space ---------------- */
V.jour=async el=>{ const [slots,asg]=await Promise.all([API.get('/api/academics/my-timetable'),mine()]), wd=((new Date().getDay()+6)%7)+1, todays=slots.filter(s=>s.weekday===wd).sort((a,b)=>String(a.startsAt).localeCompare(b.startsAt));
  el.innerHTML=`${head(dayLong(new Date()),'Bonjour '+esc(App.me.name.split(' ')[0]))}
  <div class="cols c-21">${panel('Mes cours aujourd’hui',`${todays.length}`,todays.length?`<section class="big-rows">${todays.map(s=>`<div>${ic('cal','muted')}<span><b style="font-weight:600">${hm(s.startsAt)}–${hm(s.endsAt)} · ${esc(s.subject)}</b><small>${esc(s.className)}${s.room?' · '+esc(s.room):''}</small></span>${btn('Faire l’appel','btn-line',`data-act="rollFor" data-c="${esc(asg.find(a=>a.id===s.assignmentId)?.classId||'')}"`)}</div>`).join('')}</section>`:'<p class="muted">Pas de cours aujourd’hui.</p>')}
  ${panel('Raccourcis','',`<div style="display:flex;flex-direction:column;gap:10px">${btn('Saisir des notes','btn-line','data-go="notes"','grade')}${btn('Cahier de textes','btn-line','data-go="classes"','book')}${btn('Envoyer une annonce','btn-line','data-go="annonces"','msg')}</div>`)}</div>`; };
ACT.rollFor=d=>{ if(d.c) UI.cl=d.c; UI.day=UI.dayOn=today(); App.go('presences'); };
V.classes=async el=>{ const asg=await mine();
  el.innerHTML=`${head('Mon travail','Mes classes')}${panel('Mes enseignements',`${asg.length}`,asg.length?`<section class="big-rows">${asg.map(a=>`<div>${ic('book','muted')}<span><b style="font-weight:600">${esc(a.className)} · ${esc(a.subject)}</b><small>${num(a.weeklyHours)} h par semaine</small></span><span style="margin-left:auto;display:flex;gap:6px">${btn('Appel','btn-text',`data-act="rollFor" data-c="${a.classId}"`)}${btn('Notes','btn-text',`data-act="notesFor" data-c="${a.classId}"`)}${btn('Cahier de textes','btn-text',`data-act="lessons" data-id="${a.id}" data-n="${esc(a.className+' · '+a.subject)}"`)}</span></div>`).join('')}</section>`:'<p class="muted">Aucune classe ne vous est encore attribuée. Voyez le service académique.</p>')}`; };
ACT.notesFor=d=>{ UI.cl=d.c; App.go('notes'); };
ACT.lessons=async d=>{ const l=await API.get(`/api/academics/assignments/${d.id}/lessons`);
  form(`Cahier de textes · ${esc(d.n)}`,`${l.slice(0,5).map(x=>`<p style="margin:4px 0"><b>${day(x.taughtOn)}</b> ${esc(x.title)}${x.homework?`<br><small class="muted">Devoir pour le ${day(x.homeworkDueOn)} : ${esc(x.homework)}</small>`:''}</p>`).join('')||'<p class="muted">Rien encore.</p>'}<h4 style="margin:14px 0 4px">Nouvelle séance</h4>${fld('Date',inp('taughtOn',today(),'type="date"'))}${fld('Titre',inp('title','','required'))}${fld('Contenu',area('content'))}${fld('Devoir à faire',area('homework'))}${fld('Pour le',inp('homeworkDueOn','','type="date"'))}<p class="muted">Le devoir apparaît dans l’espace des familles.</p>`,
  async v=>{ const r=await API.post('/api/academics/lessons',{assignmentId:d.id,taughtOn:nn(v.taughtOn),title:v.title,content:nn(v.content),homework:nn(v.homework),homeworkDueOn:nn(v.homeworkDueOn)}); closeAll(); if(!r?.queued) toast('Séance enregistrée'); },'Enregistrer',false); };
