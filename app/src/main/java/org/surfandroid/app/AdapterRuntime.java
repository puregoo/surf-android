package org.surfandroid.app;
import android.content.Context;
import org.json.*;
import java.io.*;
final class AdapterRuntime {
 static JSONObject parse(String raw,String module) throws JSONException {
 if(raw.length()>65536)throw new JSONException("Package too large");
 JSONObject p=new JSONObject(raw);
 if(p.getInt("schema_version")!=1||!"avito".equals(p.getString("adapter_id"))||!module.equals(p.getString("module"))||p.getInt("revision")<1)throw new JSONException("Incompatible package");
 if("structured".equals(module)){StructuredRuntime.validate(p);return p;}
 validateObject(p,true);if(p.has("services"))validateObject(p.getJSONObject("services"),false);
 return p;
 }
 private static void validateObject(JSONObject p,boolean identity) throws JSONException {
 JSONArray selectors=p.getJSONArray("selectors");if(selectors.length()<1||selectors.length()>8)throw new JSONException("Selector count");
 for(int i=0;i<selectors.length();i++)check(selectors.getString(i));
 JSONObject fields=p.getJSONObject("fields");if(fields.length()>32||(identity&&!fields.has("id")))throw new JSONException("Fields");
 java.util.Iterator<String> keys=fields.keys();while(keys.hasNext()){
 String key=keys.next();if(!key.matches("[a-z][a-z0-9_-]{0,40}")||"constructor".equals(key)||"prototype".equals(key))throw new JSONException("Field name");
 JSONArray rules=fields.getJSONArray(key);if(rules.length()<1||rules.length()>8)throw new JSONException("Rules");
 for(int i=0;i<rules.length();i++){JSONObject rule=rules.getJSONObject(i);if(rule.has("selector"))check(rule.getString("selector"));if(rule.has("attribute")){if(!rule.getString("attribute").matches("data-[a-z0-9-]{1,60}"))throw new JSONException("Attribute");}else if(!rule.optBoolean("text"))throw new JSONException("Source");}
 }}
 private static void check(String s)throws JSONException{if(s.trim().isEmpty()||s.length()>512)throw new JSONException("Selector length");}
 static JSONObject load(Context c,String module)throws IOException,JSONException{
 try(InputStream in=c.getAssets().open("adapters/avito-"+module+".json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
 byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>65536)throw new IOException("Package too large");}return parse(out.toString("UTF-8"),module);}
 }
 static String script(JSONObject messages,JSONObject appointments){
 return script(messages,appointments,null);
 }
 static String script(JSONObject messages,JSONObject appointments,JSONObject dialogs){
 return script(messages,appointments,dialogs,null);
 }
 static String script(JSONObject messages,JSONObject appointments,JSONObject dialogs,JSONObject account){
 return "(()=>{const s=window.__surfDomObserver;if(!s)return null;"+
 "const nodes=(root,selectors)=>{const set=new Set();for(const q of selectors){try{for(const e of root.querySelectorAll(q))set.add(e)}catch(e){}}return Array.from(set)};"+
 "const fields=(e,rules)=>{const o=Object.create(null);for(const [key,choices] of Object.entries(rules)){for(const r of choices){let n=e;try{if(r.selector)n=e.querySelector(r.selector)}catch(err){continue}if(!n||n.closest(\"input,textarea,select,script,style,[contenteditable=true]\"))continue;const v=r.attribute?n.getAttribute(r.attribute):n.textContent;if(v!==null&&v.trim()!==''){o[key]=v;break}}}return o};"+
 "const read=(p,all,offset)=>{const rows=[],previews=[];let missingId=0,missingContent=0,recycled=0;for(const entry of all.slice(offset,offset+100)){const e=entry.node;if(!e.isConnected){recycled++;s.dirty=true;continue;}const identity=fields(e,{id:p.fields.id}).id;if(identity!==entry.id){recycled++;s.dirty=true;continue;}const o=fields(e,p.fields);if(p.module==='dialogs'&&e.hasAttribute('data-read')&&!/^(u2i|u2u)-[A-Za-z0-9_-]{1,128}$/.test(o.id||'')){missingId++;continue}if(!o.id){missingId++;if((p.module==='messaging'||p.module==='appointments')&&o.text)previews.push({text:o.text.slice(0,4096)});continue}if(p.module==='messaging'&&!o.text||p.module==='appointments'&&!o.status)missingContent++;if(p.services)o.services=nodes(e,p.services.selectors).map(n=>fields(n,p.services.fields));if(p.status_mapping&&o.status){const k=o.status.trim().toLowerCase();if(Object.prototype.hasOwnProperty.call(p.status_mapping,k))o.status=p.status_mapping[k]}rows.push(o);}return {count:all.length,rows,previews,missingId,missingContent,recycled}};"+
 "const account="+(account==null?"null":"JSON.parse("+JSONObject.quote(account.toString())+")")+";let identity=null;if(account){const ids=new Set(nodes(document,account.selectors).map(n=>fields(n,account.fields).id).filter(Boolean));if(ids.size===1)identity=Array.from(ids)[0];if(s.account!==identity){s.batch=null;s.dirty=true;s.account=identity;}}if(!s.dirty&&!s.batch)return {changes:0,account:identity};const mp=JSON.parse("+JSONObject.quote(messages.toString())+"),ap=JSON.parse("+JSONObject.quote(appointments.toString())+"),dp="+(dialogs==null?"null":"JSON.parse("+JSONObject.quote(dialogs.toString())+")")+";const snapshot=p=>nodes(document,p.selectors).map(node=>({node,id:fields(node,{id:p.fields.id}).id}));if(!s.batch){s.batch={m:snapshot(mp),a:snapshot(ap),d:dp?snapshot(dp):[],offset:0};s.dirty=false;}const b=s.batch;const safe=(p,all)=>{try{return read(p,all,b.offset)}catch(e){return {count:all.length,rows:[],error:true}}};const m=safe(mp,b.m),a=safe(ap,b.a),d=dp?safe(dp,b.d):{count:0,rows:[]};b.offset+=100;const more=b.offset<Math.max(b.m.length,b.a.length,b.d.length);if(!more)s.batch=null;const changes=s.changes;s.changes=0;return {changes,account:identity,more,recycled:(m.recycled||0)+(a.recycled||0)+(d.recycled||0),messages:m.count,appointments:a.count,dialogs:d.count,dialogRows:d.rows,dialogQuality:{missingId:d.missingId||0,missingContent:d.missingContent||0,error:!!d.error},messageRows:m.rows,messagePreviews:m.previews||[],appointmentRows:a.rows,appointmentPreviews:a.previews||[],messageQuality:{missingId:m.missingId||0,missingContent:m.missingContent||0,error:!!m.error},appointmentQuality:{missingId:a.missingId||0,missingContent:a.missingContent||0,error:!!a.error}}})()";
 }
}
