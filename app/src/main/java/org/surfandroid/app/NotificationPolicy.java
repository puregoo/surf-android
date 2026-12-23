package org.surfandroid.app;
import android.content.Context;
import android.content.SharedPreferences;
final class NotificationPolicy {
 enum Category { MESSAGE, BOOKING_NEW, BOOKING_CHANGED, BOOKING_CANCELLED, AGENT_REPLY, INTERVENTION, AUTH, CRITICAL }
 enum Profile { GATEWAY, HYBRID, FULL, CUSTOM }
 private final SharedPreferences prefs;
 NotificationPolicy(Context context){prefs=context.getSharedPreferences("surf_notifications",Context.MODE_PRIVATE);}
 boolean enabled(Category category){return prefs.getBoolean(category.name(),defaultEnabled(Profile.GATEWAY,category));}
 void setEnabled(Category category,boolean enabled){prefs.edit().putBoolean(category.name(),enabled).putString("profile",Profile.CUSTOM.name()).apply();}
 void apply(Profile profile){
 if(profile==Profile.CUSTOM)return;
 SharedPreferences.Editor editor=prefs.edit().putString("profile",profile.name());
 for(Category category:Category.values())editor.putBoolean(category.name(),defaultEnabled(profile,category));
 editor.apply();
 }
 static boolean defaultEnabled(Profile profile,Category category){
 if(profile==Profile.FULL)return true;
 if(profile==Profile.HYBRID)return category!=Category.AGENT_REPLY;
 return category==Category.AUTH||category==Category.CRITICAL;
 }
}
