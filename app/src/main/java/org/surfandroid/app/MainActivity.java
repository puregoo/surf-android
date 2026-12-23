package org.surfandroid.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
public class MainActivity extends Activity {
 private ProfileManager profiles;
 private final ResourceProfiler profiler=new ResourceProfiler();
 private LinearLayout root;
 private TextView status,logText;
 private LinearLayout logPanel;
 private long logRevision=-1;
 private String logFilter="ALL";
 private final Runnable logTick=new Runnable(){public void run(){if(logPanel.getVisibility()!=android.view.View.VISIBLE)return;long rev=DiagnosticLog.revision();if(rev!=logRevision){logText.setText(DiagnosticLog.snapshot(logFilter));logRevision=rev;}h.postDelayed(this,500);}};
 private final Handler h=new Handler(Looper.getMainLooper());
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Runnable tick=new Runnable(){public void run(){
 status.setText((SurfCoreService.running?"Active":"Passive")+" | "+BrowserSession.health);
 if(!SurfCoreService.running&&profiles.heartbeat()&&!BrowserSession.busy())monitor.probe(BrowserSession.get(MainActivity.this),ok->{BrowserSession.health=ok?"JS OK":"JS timeout/error";status.setText("Passive | "+BrowserSession.health);});
 h.postDelayed(this,profiles.interval()*1000L);
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);profiles=new ProfileManager(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 LinearLayout bar=new LinearLayout(this);status=new TextView(this);
 button(bar,"Back",()->{WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();});
 button(bar,"Home",()->BrowserSession.get(this).loadUrl(BrowserSession.HOME));
 button(bar,"Reload",()->BrowserSession.get(this).reload());
 button(bar,"Settings",()->settings());
 button(bar,"Info",()->diagnostics());
 Button logs=new Button(this);logs.setText("Logs");logs.setOnClickListener(v->{boolean show=logPanel.getVisibility()!=android.view.View.VISIBLE;logPanel.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);h.removeCallbacks(logTick);if(show)h.post(logTick);});
 root.addView(bar);root.addView(status);root.addView(logs);logPanel=new LinearLayout(this);logPanel.setOrientation(LinearLayout.VERTICAL);LinearLayout actions=new LinearLayout(this);button(actions,"Copy",()->getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Surf diagnostics",DiagnosticLog.snapshot(logFilter))));button(actions,"Clear",DiagnosticLog::clear);button(actions,"Inspect",()->DomInspector.inspect(BrowserSession.get(this)));button(actions,"CSS",this::selectorSettings);logPanel.addView(actions);Spinner filter=new Spinner(this);String[] categories={"ALL","CORE","WEB","DOM","MSG","APPT","WARN"};filter.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,categories));filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,android.view.View v,int position,long id){logFilter=categories[position];logRevision=-1;}public void onNothingSelected(AdapterView<?> p){}});logPanel.addView(filter);ScrollView scroll=new ScrollView(this);logText=new TextView(this);logText.setTextIsSelectable(true);logText.setTypeface(android.graphics.Typeface.MONOSPACE);scroll.addView(logText);logPanel.addView(scroll,new LinearLayout.LayoutParams(-1,(int)(180*getResources().getDisplayMetrics().density)));root.addView(logPanel);logPanel.setVisibility(android.view.View.GONE);setContentView(root);handleToggle(getIntent());
 }
 private void button(LinearLayout bar,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->{if(!BrowserSession.busy())action.run();});bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
 private void handleToggle(Intent i){if("org.surfandroid.TOGGLE".equals(i.getAction())){i.setAction(null);profiles.save(!profiles.active(),profiles.heartbeat(),profiles.recovery(),profiles.interval());}}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleToggle(i);applyProfile();}
 private void applyProfile(){Intent i=new Intent(this,SurfCoreService.class);if(profiles.active()){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);startForegroundService(i);}else stopService(i);}
 private void diagnostics(){new AlertDialog.Builder(this).setTitle("Resource diagnostics").setMessage(profiler.sample()+"\nWeb: "+BrowserSession.health).setPositiveButton("OK",null).show();}
 private void selectorSettings(){
 LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
 String[] values=SelectorConfig.load(this);EditText[] fields=new EditText[values.length];
 for(int i=0;i<values.length;i++){TextView label=new TextView(this);label.setText(SelectorConfig.KEYS[i]);layout.addView(label);fields[i]=new EditText(this);fields[i].setSingleLine(true);fields[i].setText(values[i]);layout.addView(fields[i]);}
 new AlertDialog.Builder(this).setTitle("DOM selectors").setView(layout).setNegativeButton("Cancel",null).setNeutralButton("Reset",(d,w)->{SelectorConfig.save(this,SelectorConfig.DEFAULTS);BrowserSession.get(this).reload();}).setPositiveButton("Save",(d,w)->{
 String[] next=new String[fields.length];for(int i=0;i<fields.length;i++){next[i]=fields[i].getText().toString().trim();if(next[i].isEmpty()||next[i].length()>512){Toast.makeText(this,"Invalid selector length",Toast.LENGTH_SHORT).show();return;}}
 WebView web=BrowserSession.get(this);web.evaluateJavascript(SelectorConfig.validationScript(next),raw->{if("true".equals(raw)&&!BrowserSession.busy()){SelectorConfig.save(this,next);web.reload();}else Toast.makeText(this,"Invalid CSS selector or busy browser",Toast.LENGTH_SHORT).show();});
 }).show();
 }
 private void settings(){
 LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,12,24,12);
 CheckBox a=new CheckBox(this);a.setText("Active background mode");a.setChecked(profiles.active());l.addView(a);
 CheckBox j=new CheckBox(this);j.setText("JavaScript heartbeat");j.setChecked(profiles.heartbeat());l.addView(j);
 CheckBox r=new CheckBox(this);r.setText("Recover crashed renderer");r.setChecked(profiles.recovery());l.addView(r);
 CheckBox wake=new CheckBox(this);wake.setText("Wake CPU during background JS checks");wake.setChecked(profiles.wakeLock());l.addView(wake);
 Button battery=new Button(this);battery.setText(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())?"Battery optimization: exempt":"Battery optimization: enabled");battery.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(ActivityNotFoundException e){Toast.makeText(this,"Battery settings unavailable",Toast.LENGTH_SHORT).show();}});l.addView(battery);
 Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"15 seconds","60 seconds","300 seconds"}));s.setSelection(profiles.interval()==15?0:profiles.interval()==300?2:1);l.addView(s);
 new AlertDialog.Builder(this).setTitle("Surf settings").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{profiles.setWakeLock(wake.isChecked());profiles.save(a.isChecked(),j.isChecked(),r.isChecked(),new int[]{15,60,300}[s.getSelectedItemPosition()]);applyProfile();}).show();}
 @Override protected void onResume(){super.onResume();BrowserSession.attach(this,root);applyProfile();h.removeCallbacks(tick);h.post(tick);if(logPanel.getVisibility()==android.view.View.VISIBLE)h.post(logTick);}
 @Override protected void onPause(){h.removeCallbacks(tick);h.removeCallbacks(logTick);monitor.cancel();CookieManager.getInstance().flush();super.onPause();}
 @Override protected void onStop(){BrowserSession.detach();if(!profiles.active()&&!SurfCoreService.running)BrowserSession.releaseIfDetached();super.onStop();}
 @Override public void onBackPressed(){if(BrowserSession.busy())return;WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();else super.onBackPressed();}
}
