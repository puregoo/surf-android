package org.surfandroid.app;
import android.content.*;
import android.os.Build;
import android.app.PendingIntent;
import android.service.quicksettings.*;
public final class SurfTileService extends TileService {
 @Override public void onStartListening(){super.onStartListening();Tile t=getQsTile();if(t==null)return;t.setState(SurfCoreService.running?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);t.setLabel("Surf Android");if(Build.VERSION.SDK_INT>=29)t.setSubtitle(SurfCoreService.running?BrowserSession.health:"Passive / stopped");t.updateTile();}
 @Override public void onClick(){super.onClick();Intent i=new Intent(this,MainActivity.class).setAction("org.surfandroid.TOGGLE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,2,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));else launchLegacy(i);}
 // Only called on Android 8–13; the legacy API is valid on those releases.
 @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
 @SuppressWarnings("deprecation")
 private void launchLegacy(Intent i){if(Build.VERSION.SDK_INT<34)startActivityAndCollapse(i);}
}
