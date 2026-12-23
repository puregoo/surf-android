package org.surfandroid.app;
import android.content.*;
public final class ProfileManager {
 private final SharedPreferences p;
 public ProfileManager(Context c){p=c.getSharedPreferences("surf_profile",Context.MODE_PRIVATE);}
 public boolean wakeLock(){return p.getBoolean("wake_lock",false);}
 public void setWakeLock(boolean enabled){p.edit().putBoolean("wake_lock",enabled).apply();}
 public boolean active(){return p.getBoolean("active",false);}
 public boolean heartbeat(){return p.getBoolean("heartbeat",true);}
 public boolean recovery(){return p.getBoolean("recovery",true);}
 public int interval(){return p.getInt("interval",60);}
 public void save(boolean active,boolean heartbeat,boolean recovery,int interval){p.edit().putBoolean("active",active).putBoolean("heartbeat",heartbeat).putBoolean("recovery",recovery).putInt("interval",interval).apply();}
}
