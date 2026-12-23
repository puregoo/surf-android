package org.surfandroid.app;
import android.content.Context;
import android.os.PowerManager;
public final class PowerPolicyManager {
 private final PowerManager manager;
 private final PowerManager.WakeLock lock;
 public PowerPolicyManager(Context c){manager=c.getSystemService(PowerManager.class);lock=manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"SurfAndroid:health");lock.setReferenceCounted(false);}
 public void apply(boolean enabled){if(enabled){lock.acquire(120000L);}else release();}
 public void release(){if(lock.isHeld())lock.release();}
 public boolean held(){return lock.isHeld();}
}
