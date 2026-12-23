package org.surfandroid.app;
import android.content.Context;
import org.json.JSONObject;
final class SelectorConfig {
 static final String[] KEYS={"messages","appointments","body","services"};
 static final String[] DEFAULTS={AvitoMessaging.SELECTOR,AvitoAppointments.SELECTOR,"[data-message-text]","[data-service-id],[data-service-name]"};
 static String[] load(Context c){String[] values=DEFAULTS.clone();for(int i=0;i<KEYS.length;i++)values[i]=c.getSharedPreferences("surf_selectors",0).getString(KEYS[i],values[i]);return values;}
 static void save(Context c,String[] values){if(values.length!=KEYS.length)throw new IllegalArgumentException();for(String v:values)if(v==null||v.trim().isEmpty()||v.length()>512)throw new IllegalArgumentException("Invalid selector length");android.content.SharedPreferences.Editor e=c.getSharedPreferences("surf_selectors",0).edit();for(int i=0;i<KEYS.length;i++)e.putString(KEYS[i],values[i]);e.apply();}
 static String validationScript(String[] values){StringBuilder s=new StringBuilder("(()=>{try{");for(String v:values)s.append("document.querySelector(").append(JSONObject.quote(v)).append(");");return s.append("return true}catch(e){return false}})()").toString();}
}
