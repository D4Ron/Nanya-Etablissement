'use strict';
Home.demo=true;
/* ---------------- landing page → sign-in → space, and the sign-in kept on this device ---------------- */
const KEEP='nanya-demo-session';
const kept=()=>{ try{ const s=JSON.parse(localStorage.getItem(KEEP)); return s&&s.until>Date.now()&&ROLES[s.role]?s.role:null; }catch{ return null; } };
const keepSession=r=>{ if($('#lgKeep').checked) localStorage.setItem(KEEP,JSON.stringify({role:r,until:Date.now()+30*864e5})); else localStorage.removeItem(KEEP); };
const showSignin=showLanding;                      // main.js draws the sign-in screen
const leaveHome=()=>Home.hide();
showLanding=function(){ const r=!entered&&kept(); if(r) return enter(r); if(tour) endTour(); closeAll(); Home.show(); };
const _enterSpace=enter; enter=function(r){ leaveHome(); keepSession(r); _enterSpace(r); };
const _homeRole=setRole; setRole=function(r,go=true){ if(entered||tour) leaveHome(); _homeRole(r,go); if(!$('#home').hidden){ $('#app').hidden=true; $('#family').hidden=true; } };
ACT.signin=()=>{ leaveHome(); showSignin(); };
ACT.landing=()=>{ $('#login').classList.add('hide'); Home.show(); };
document.addEventListener('click',e=>{ if(e.target.closest('[data-logout]')){ e.stopImmediatePropagation(); if(tour) endTour(); localStorage.removeItem(KEEP); entered=false; leaveHome(); showSignin(); } },true);
document.addEventListener('click',e=>{ const a=e.target.closest('#home a[href^="#/"]'); if(!a) return; e.preventDefault(); e.stopImmediatePropagation(); if(a.getAttribute('href')==='#/connexion') ACT.signin(); else scrollTo({top:0,behavior:'smooth'}); },true);
const _pulse=pulse; pulse=(...a)=>{ if($('#home').hidden) _pulse(...a); };   // no activity pop-ups over the landing page
