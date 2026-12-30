package org.surfandroid.app;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.webkit.WebView;
import org.json.*;
final class BookingPhoneResolver {

 static String normalize(String s){if(s==null||!s.matches("[+0-9 ()\\s\\u00a0\\u202f-]+"))return null;String d=s.replaceAll("[^0-9]","");return d.length()==11&&(d.startsWith("7")||d.startsWith("8"))?"+7"+d.substring(1):null;}
 static void observe(Context c,JSONObject row){
 String account=ObservedEvent.verifiedAccount();if(account!=null)ClientStore.observe(c,account,row);
 }
 static void rereadObserved(Context c,String id,JSONObject payload){
 try{observe(c,BookingDetailsParser.parse(payload,id));}catch(JSONException ignored){}
 }
 static void tick(Context c){ /* Contact data is stored by verified booking observations. */ }
}
