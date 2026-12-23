package org.surfandroid.app;
import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.security.*;
final class AdapterStore {
 private static final Object LOCK=new Object();
 private final Context context;
 private final PublicKey key;
 AdapterStore(Context c,PublicKey key){context=c.getApplicationContext();this.key=key;}
 private AtomicFile file(String module){if(!"messaging".equals(module)&&!"appointments".equals(module)&&!"dialogs".equals(module)&&!"account".equals(module)&&!"structured".equals(module))throw new IllegalArgumentException();return new AtomicFile(new File(context.getFilesDir(),"adapter-"+module+".json"));}
 private JSONObject verify(String module,JSONObject envelope)throws Exception{
 String payload=envelope.getString("payload");
 if(key==null)throw new GeneralSecurityException("No trusted key");
 Signature sig=Signature.getInstance("SHA256withRSA");sig.initVerify(key);sig.update(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
 if(!sig.verify(android.util.Base64.decode(envelope.getString("signature"),android.util.Base64.DEFAULT)))throw new GeneralSecurityException("Invalid signature");
 return AdapterRuntime.parse(payload,module);
 }
 private JSONObject state(String module)throws Exception{return new JSONObject(new String(file(module).readFully(),java.nio.charset.StandardCharsets.UTF_8));}
 JSONObject load(String module)throws Exception{synchronized(LOCK){
 JSONObject baseline=AdapterRuntime.load(context,module);for(String slot:new String[]{"current","previous"}){try{JSONObject candidate=verify(module,state(module).getJSONObject(slot));if(candidate.getInt("revision")>=baseline.getInt("revision"))return candidate;}catch(Exception ignored){}}return baseline;
 }}
 private void write(String module,JSONObject state)throws Exception{
 AtomicFile f=file(module);FileOutputStream out=f.startWrite();try{out.write(state.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
 }
 boolean install(String module,JSONObject envelope)throws Exception{synchronized(LOCK){
 JSONObject candidate=verify(module,envelope);JSONObject old=new JSONObject();try{old=state(module);}catch(Exception ignored){}
 int revision=candidate.getInt("revision");if(revision<=Math.max(load(module).getInt("revision"),old.optInt("high_water",0)))return false;
 JSONObject next=new JSONObject().put("current",envelope).put("high_water",revision);
 for(String slot:new String[]{"current","previous"}){try{verify(module,old.getJSONObject(slot));next.put("previous",old.getJSONObject(slot));break;}catch(Exception ignored){}}
 write(module,next);return true;
 }}
 boolean rollbackIfCurrent(String module,int revision)throws Exception{synchronized(LOCK){
 JSONObject old;try{old=state(module);}catch(java.io.FileNotFoundException e){return false;}
 if(!old.has("current")||verify(module,old.getJSONObject("current")).getInt("revision")!=revision)return false;
 rollback(module);return true;
 }}
 void rollback(String module)throws Exception{synchronized(LOCK){
 JSONObject old=state(module),next=new JSONObject().put("high_water",old.optInt("high_water",0));
 if(old.has("previous")){verify(module,old.getJSONObject("previous"));next.put("current",old.getJSONObject("previous"));}
 write(module,next);
 }}
}
