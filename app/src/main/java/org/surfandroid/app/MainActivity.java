package org.surfandroid.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
public class MainActivity extends Activity {
 private ProfileManager profiles;
 private LinearLayout root;
 private TextView status;
 private final Handler h=new Handler(Looper.getMainLooper());
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Runnable tick=new Runnable(){public void run(){
 status.setText((SurfCoreService.running?"Active":"Passive")+" | "+BrowserSession.health);
 if(!SurfCoreService.running&&profiles.heartbeat())monitor.probe(BrowserSession.get(MainActivity.this),ok->{BrowserSession.health=ok?"JS OK":"JS timeout/error";status.setText("Passive | "+BrowserSession.health);});
 h.postDelayed(this,profiles.interval()*1000L);
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);profiles=new ProfileManager(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 LinearLayout bar=new LinearLayout(this);status=new TextView(this);
 button(bar,"Back",()->{WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();});
 button(bar,"Home",()->BrowserSession.get(this).loadUrl(BrowserSession.HOME));
 button(bar,"Reload",()->BrowserSession.get(this).reload());
 button(bar,"Settings",()->settings());
 root.addView(bar);root.addView(status);setContentView(root);handleToggle(getIntent());
 }
 private void button(LinearLayout bar,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
 private void handleToggle(Intent i){if("org.surfandroid.TOGGLE".equals(i.getAction())){i.setAction(null);profiles.save(!profiles.active(),profiles.heartbeat(),profiles.recovery(),profiles.interval());}}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleToggle(i);applyProfile();}
 private void applyProfile(){Intent i=new Intent(this,SurfCoreService.class);if(profiles.active()){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);startForegroundService(i);}else stopService(i);}
 private void settings(){
 LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,12,24,12);
 CheckBox a=new CheckBox(this);a.setText("Active background mode");a.setChecked(profiles.active());l.addView(a);
 CheckBox j=new CheckBox(this);j.setText("JavaScript heartbeat");j.setChecked(profiles.heartbeat());l.addView(j);
 CheckBox r=new CheckBox(this);r.setText("Recover crashed renderer");r.setChecked(profiles.recovery());l.addView(r);
 Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"15 seconds","60 seconds","300 seconds"}));s.setSelection(profiles.interval()==15?0:profiles.interval()==300?2:1);l.addView(s);
 new AlertDialog.Builder(this).setTitle("Surf settings").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{profiles.save(a.isChecked(),j.isChecked(),r.isChecked(),new int[]{15,60,300}[s.getSelectedItemPosition()]);applyProfile();}).show();}
 @Override protected void onResume(){super.onResume();BrowserSession.attach(this,root);applyProfile();h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){h.removeCallbacks(tick);monitor.cancel();CookieManager.getInstance().flush();super.onPause();}
 @Override protected void onStop(){BrowserSession.detach();if(!profiles.active()&&!SurfCoreService.running)BrowserSession.releaseIfDetached();super.onStop();}
 @Override public void onBackPressed(){WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();else super.onBackPressed();}
}
