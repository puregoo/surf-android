package org.surfandroid.app;
import android.app.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import android.net.Uri;
public class MainActivity extends Activity {
 private WebView web;
 private ProfileManager profiles;
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Handler timer=new Handler(Looper.getMainLooper());
 private boolean visible;
 private final Runnable tick=new Runnable(){public void run(){
 if(!visible||!profiles.heartbeat())return;
 monitor.probe(web,ok->{status.setText(ok?"JS heartbeat: OK":"JS heartbeat: timeout/error");if(visible&&profiles.heartbeat())timer.postDelayed(this,profiles.interval()*1000L);});
 }}; 
 private void restartMonitor(){timer.removeCallbacks(tick);monitor.cancel();if(visible&&profiles.heartbeat())timer.post(tick);}
 private void settings(){
 LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(24,12,24,12);
 CheckBox active=new CheckBox(this);active.setText("Active profile (background service pending)");active.setChecked(profiles.active());layout.addView(active);
 CheckBox heartbeat=new CheckBox(this);heartbeat.setText("JavaScript heartbeat");heartbeat.setChecked(profiles.heartbeat());layout.addView(heartbeat);
 CheckBox recovery=new CheckBox(this);recovery.setText("Recover crashed renderer");recovery.setChecked(profiles.recovery());layout.addView(recovery);
 Spinner interval=new Spinner(this);interval.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"15 seconds","60 seconds","300 seconds"}));interval.setSelection(profiles.interval()==15?0:profiles.interval()==300?2:1);layout.addView(interval);
 new AlertDialog.Builder(this).setTitle("Surf settings").setView(layout).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{profiles.save(active.isChecked(),heartbeat.isChecked(),recovery.isChecked(),new int[]{15,60,300}[interval.getSelectedItemPosition()]);restartMonitor();}).show();
 }
 private TextView status;
 private static final String HOME="https://www.avito.ru/";
 private boolean allowed(Uri u) { String h=u.getHost(); return "https".equals(u.getScheme()) && h!=null && (h.equals("avito.ru")||h.endsWith(".avito.ru")); }
 @Override public void onCreate(Bundle state) {
 super.onCreate(state); profiles=new ProfileManager(this);
 LinearLayout root=new LinearLayout(this); root.setOrientation(1);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 LinearLayout bar=new LinearLayout(this);
 status=new TextView(this); status.setText("Surf Android 0.1.1");
 web=new WebView(this);
 web.getSettings().setJavaScriptEnabled(true); web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowFileAccess(false); web.getSettings().setAllowContentAccess(false);
 web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 CookieManager.getInstance().setAcceptCookie(true);
 web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){if(!r.isForMainFrame())return false; if(allowed(r.getUrl()))return false;status.setText("External navigation blocked");return true;}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){monitor.cancel();timer.removeCallbacks(tick);((android.view.ViewGroup)v.getParent()).removeView(v);v.destroy();web=null;if(profiles.recovery()){recreate();}else{finish();}return true;}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();status.setText("Page loaded");}
 @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())status.setText("Network error: "+e.getErrorCode());}
 });
 button(bar,"Back",()->{if(web.canGoBack())web.goBack();});
 button(bar,"Home",()->web.loadUrl(HOME));
 button(bar,"Reload",()->web.reload());
 button(bar,"Settings",()->settings());
 button(bar,"Info",()->new AlertDialog.Builder(this).setTitle("Diagnostics").setMessage("Android "+Build.VERSION.RELEASE+"\nWebView: "+(WebView.getCurrentWebViewPackage()==null?"unknown":WebView.getCurrentWebViewPackage().versionName)+"\nViewport: "+web.getWidth()+" x "+web.getHeight()+" px\nDensity: "+getResources().getDisplayMetrics().density+"\n"+status.getText()).setPositiveButton("OK",null).show());
 root.addView(bar);root.addView(status);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
 if(state==null||web.restoreState(state)==null)web.loadUrl(HOME);
 }
 private void button(LinearLayout bar,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(web!=null)web.saveState(b);}
 @Override protected void onPause(){visible=false;restartMonitor();CookieManager.getInstance().flush();if(web!=null)web.onPause();super.onPause();}
 @Override protected void onResume(){super.onResume();visible=true;if(web!=null){web.onResume();restartMonitor();}}
 @Override protected void onDestroy(){visible=false;restartMonitor();if(web!=null){web.destroy();web=null;}super.onDestroy();}
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
}
