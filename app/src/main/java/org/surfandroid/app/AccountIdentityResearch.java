package org.surfandroid.app;
import org.json.*;
final class AccountIdentityResearch {
 private AccountIdentityResearch(){}
 static String script(){return """
 (id=>{const hits=[];let nodes=0;
 const sensitive=k=>/token|secret|password|cookie|authorization|csrf|session|credential|auth|jwt/i.test(k);
 const walk=(v,path,depth)=>{if(++nodes>20000||depth>12||hits.length>=100)return;
 if(typeof v==='number'||typeof v==='string'){if(String(v)===id)hits.push({path,type:typeof v});return;}
 if(!v||typeof v!=='object')return;
 for(const k of Object.keys(v)){if(sensitive(k))continue;const safe=/^[A-Za-z_][A-Za-z0-9_-]{0,63}$/.test(k)?k:/^[0-9]{1,6}$/.test(k)?'[]':'[field]';walk(v[k],path+'.'+safe,depth+1);}
 };
 for(const name of ['__NEXT_DATA__','__INITIAL_STATE__','__PRELOADED_STATE__']){try{const d=Object.getOwnPropertyDescriptor(window,name);if(d&&'value' in d)walk(d.value,name,0)}catch(e){}}
 for(const el of document.querySelectorAll('script[type="application/json"]')){try{if(el.textContent.length<=524288)walk(JSON.parse(el.textContent),'json_script',0)}catch(e){}}
 // Only explicitly public profile caches; never inspect credential/session stores.
 for(const source of ['localStorage','sessionStorage']){
  try{const store=window[source];for(const key of ['publicProfile','public_profile','profilePublicData','publicUserProfile']){
   const raw=store.getItem(key);if(raw===null||raw.length>524288)continue;
   try{walk(JSON.parse(raw),source+'.'+key,0)}catch(e){}
  }}catch(e){}
 }
 return hits;
 })
 """;}
 static void record(JSONObject result)throws JSONException{
 JSONArray hits=result.optJSONArray("identity_matches");if(hits==null)return;
 ResearchLog.add("RESEARCH",new JSONObject().put("scenario","account.identity.research").put("matches",hits).toString());
 }
}
