package org.surfandroid.app;
/** Bounded structured page-data diagnostics; excludes credentials and listing collections. */
final class InitialDataExtractor {
 private InitialDataExtractor(){}
 static String script(){return """
 (id=>{const hits=[],coverage={};let nodes=0,stat;
 const begin=source=>{stat=coverage[source]={records:0,nodes:0,fields:0,errors:0,skipped:0,limited:false};};
 const sensitive=k=>/token|secret|password|cookie|authorization|csrf|session|credential|auth|jwt/i.test(k);
 const decode=raw=>{if(typeof raw!=='string')return raw;if(raw.length>524288){stat.limited=true;return null;}try{return JSON.parse(raw);}catch(e){try{return JSON.parse(decodeURIComponent(raw));}catch(e2){stat.errors++;return null;}}};
 const walk=(v,path,depth)=>{if(++nodes>20000||depth>12||hits.length>=100){stat.limited=true;return;}stat.nodes++;
 if(typeof v==='number'||typeof v==='string'){if(String(v)===id)hits.push({path,type:typeof v});return;}
 if(!v||typeof v!=='object')return;
 for(const k of Object.keys(v)){stat.fields++;if(sensitive(k)||/^(items|listings|adverts|advertisements)$/i.test(k)){stat.skipped++;continue;}const safe=/^[A-Za-z_][A-Za-z0-9_-]{0,63}$/.test(k)?k:/^[0-9]{1,6}$/.test(k)?'[]':'[field]';walk(v[k],path+'.'+safe,depth+1);}
 };
 begin('page_state');
 for(const name of ['__initialData__','__NEXT_DATA__','__INITIAL_STATE__','__PRELOADED_STATE__']){try{const d=Object.getOwnPropertyDescriptor(window,name);if(d&&'value' in d){stat.records++;walk(decode(d.value),name,0)}}catch(e){stat.errors++;}}
 begin('profile_component_props');
 for(const el of document.querySelectorAll('messenger-mfe-c2cprofile[data-props]')){try{stat.records++;walk(decode(el.getAttribute('data-props')),'profile_component.props',0)}catch(e){stat.errors++;}}
 begin('json_script');
 for(const el of document.querySelectorAll('script[type="application/json"]')){try{stat.records++;if(el.textContent.length<=524288)walk(decode(el.textContent),'json_script',0);else stat.limited=true;}catch(e){stat.errors++;}}
 // Only explicitly public profile caches; never inspect credential/session stores.
 for(const source of ['localStorage','sessionStorage']){
  begin(source);try{const store=window[source];for(const key of ['publicProfile','public_profile','profilePublicData','publicUserProfile']){
   const raw=store.getItem(key);if(raw===null)continue;stat.records++;if(raw.length>524288){stat.limited=true;continue;}
   try{walk(decode(raw),source+'.'+key,0)}catch(e){stat.errors++;}
  }}catch(e){stat.errors++;}
 }
 return {matches:hits,coverage};
 })
 """;}
}
