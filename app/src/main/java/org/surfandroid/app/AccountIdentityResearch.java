package org.surfandroid.app;
import org.json.*;
final class AccountIdentityResearch {
 private AccountIdentityResearch(){}
 static String script(){return """
 (id=>{const hits=[],coverage={};let nodes=0,stat;
 const begin=source=>{stat=coverage[source]={records:0,nodes:0,fields:0,errors:0,skipped:0,limited:false};};
 const sensitive=k=>/token|secret|password|cookie|authorization|csrf|session|credential|auth|jwt/i.test(k);
 const walk=(v,path,depth)=>{if(++nodes>20000||depth>12||hits.length>=100){stat.limited=true;return;}stat.nodes++;
 if(typeof v==='number'||typeof v==='string'){if(String(v)===id)hits.push({path,type:typeof v});return;}
 if(!v||typeof v!=='object')return;
 for(const k of Object.keys(v)){stat.fields++;if(sensitive(k)){stat.skipped++;continue;}const safe=/^[A-Za-z_][A-Za-z0-9_-]{0,63}$/.test(k)?k:/^[0-9]{1,6}$/.test(k)?'[]':'[field]';walk(v[k],path+'.'+safe,depth+1);}
 };
 begin('page_state');
 for(const name of ['__NEXT_DATA__','__INITIAL_STATE__','__PRELOADED_STATE__']){try{const d=Object.getOwnPropertyDescriptor(window,name);if(d&&'value' in d){stat.records++;walk(d.value,name,0)}}catch(e){stat.errors++;}}
 begin('json_script');
 for(const el of document.querySelectorAll('script[type="application/json"]')){try{stat.records++;if(el.textContent.length<=524288)walk(JSON.parse(el.textContent),'json_script',0);else stat.limited=true;}catch(e){stat.errors++;}}
 // Only explicitly public profile caches; never inspect credential/session stores.
 for(const source of ['localStorage','sessionStorage']){
  begin(source);try{const store=window[source];for(const key of ['publicProfile','public_profile','profilePublicData','publicUserProfile']){
   const raw=store.getItem(key);if(raw===null)continue;stat.records++;if(raw.length>524288){stat.limited=true;continue;}
   try{walk(JSON.parse(raw),source+'.'+key,0)}catch(e){stat.errors++;}
  }}catch(e){stat.errors++;}
 }
 return {matches:hits,coverage};
 })
 """;}
 static void record(JSONObject result)throws JSONException{
 JSONObject report=result.optJSONObject("identity_matches");if(report==null)return;
 ResearchLog.add("RESEARCH",new JSONObject().put("scenario","account.identity.research").put("matches",report.getJSONArray("matches")).put("coverage",report.getJSONObject("coverage")).toString());
 }
}
