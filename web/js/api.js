/* Talks to the server API. The token and the chosen establishment are kept in the browser. */
'use strict';
const API = {
  get token(){ return localStorage.getItem('nanya.token'); },
  set token(v){ v?localStorage.setItem('nanya.token',v):localStorage.removeItem('nanya.token'); },
  get est(){ return localStorage.getItem('nanya.est'); },
  set est(v){ v?localStorage.setItem('nanya.est',v):localStorage.removeItem('nanya.est'); },

  async call(method,path,body,{noEst=false,raw=false,formData=null,text=false}={}){
    const h={};
    if(this.token) h.Authorization='Bearer '+this.token;
    if(this.est&&!noEst) h['X-Establishment']=this.est;
    let payload;
    if(formData) payload=formData;
    else if(text){ h['Content-Type']='text/plain'; payload=body; }
    else if(body!==undefined){ h['Content-Type']='application/json'; payload=JSON.stringify(body); }
    // Offline: reads fall back to the copy kept on this device, classroom writes wait in a queue (offline.js).
    const est=noEst?null:this.est, kept=method==='GET'&&!raw&&path.startsWith('/api/')&&!path.startsWith('/api/auth/');
    const label=method!=='GET'&&!formData&&!text&&Offline.queueable(method,path.split('?')[0]), key=label?Offline.newKey():null;
    if(key) h['Idempotency-Key']=key;
    const fallback=async()=>{ if(kept){ const c=await Offline.recall(path,est); if(c){ Offline.stale(c.at); return {data:c.data}; } }
      if(label){ await Offline.enqueue(method,path,body,est,key,label); return {data:{queued:true}}; } return null; };
    let res;
    try{ res=await fetch(path,{method,headers:h,body:payload}); }
    catch{ const f=await fallback(); if(f) return f.data; throw new ApiError('Le serveur ne répond pas. Vérifiez la connexion internet.',0); }
    if(res.status===502||res.status===503||res.status===504){ const f=await fallback(); if(f) return f.data; }
    if(res.status===401&&!path.startsWith('/api/auth/')){ App.signOut('Votre session a expiré. Reconnectez-vous.'); throw new ApiError('Session expirée',401); }
    if(!res.ok){ let m='Erreur '+res.status, fields=null;
      try{ const j=await res.json(); m=j.message||m; fields=j.fieldErrors; }catch{}
      if(fields&&Object.keys(fields).length) m+=' — '+Object.entries(fields).map(([k,v])=>`${k} : ${v}`).join(' ; ');
      throw new ApiError(m,res.status); }
    if(raw) return res;
    if(res.status===204) return null;
    const ct=res.headers.get('content-type')||'';
    if(!ct.includes('json')) return res.text();
    const data=await res.json();
    if(kept){ if(path==='/api/me'&&data?.id) localStorage.setItem('nanya.uid',data.id); Offline.keep(path,est,data); Offline.fresh(); }
    return data;
  },
  get(p,o){ return this.call('GET',p,undefined,o); },
  post(p,b,o){ return this.call('POST',p,b===undefined?{}:b,o); },
  put(p,b,o){ return this.call('PUT',p,b,o); },
  del(p,o){ return this.call('DELETE',p,undefined,o); },
  /* Opens a PDF (report card, receipt, transcript) in a new tab. */
  async pdf(p){ const w=window.open('','_blank'); try{ const r=await this.call('GET',p,undefined,{raw:true}); const b=await r.blob(); const u=URL.createObjectURL(b); if(w) w.location=u; else location.href=u; }catch(e){ w?.close(); toast(e.message); } },
};
class ApiError extends Error{ constructor(m,status){ super(m); this.status=status; } }
const q = o => '?'+Object.entries(o).filter(([,v])=>v!==null&&v!==undefined&&v!=='').map(([k,v])=>`${k}=${encodeURIComponent(v)}`).join('&');
