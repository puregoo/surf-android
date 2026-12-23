package org.surfandroid.app;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
final class SurfNotifications {
 private final Context context;
 private final NotificationManager manager;
 private final NotificationPolicy policy;
 SurfNotifications(Context c){context=c.getApplicationContext();manager=context.getSystemService(NotificationManager.class);policy=new NotificationPolicy(context);}
 boolean publish(String eventId,NotificationPolicy.Category category,String title,String body){
 if(eventId==null||eventId.isEmpty()||category==null||!policy.enabled(category))return false;
 if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
 if(!manager.areNotificationsEnabled())return false;
 String channel="surf_event_"+category.name().toLowerCase(java.util.Locale.ROOT);
 manager.createNotificationChannel(new NotificationChannel(channel,category.name(),NotificationManager.IMPORTANCE_DEFAULT));
 NotificationChannel settings=manager.getNotificationChannel(channel);
 if(settings==null||settings.getImportance()==NotificationManager.IMPORTANCE_NONE)return false;
 Notification n=new Notification.Builder(context,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setAutoCancel(true).build();
 manager.notify("surf_event:"+eventId,1,n);return true;
 }
}
