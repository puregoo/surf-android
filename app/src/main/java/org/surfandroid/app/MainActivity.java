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
 private ScrollView logScroll;
 
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private LinearLayout logPanel;
 private long logRevision=-1;
 private final String logFilter="ALL";
 private final Runnable logTick=new Runnable(){public void run(){if(logPanel.getVisibility()!=android.view.View.VISIBLE)return;long rev=DiagnosticLog.revision();if(rev!=logRevision){logText.setText(renderLog(DiagnosticLog.snapshot(logFilter)));logScroll.post(()->logScroll.fullScroll(android.view.View.FOCUS_DOWN));logRevision=rev;}h.postDelayed(this,500);}};
 private final Handler h=new Handler(Looper.getMainLooper());
 private final WebHealthMonitor monitor=new WebHealthMonitor();
 private final Runnable tick=new Runnable(){public void run(){
 status.setText((SurfCoreService.running?"Active":"Passive")+" | "+BrowserSession.health);
 if(!SurfCoreService.running&&profiles.heartbeat()&&!BrowserSession.busy())monitor.probe(BrowserSession.get(MainActivity.this),ok->{BrowserSession.health=ok?"JS OK":"JS timeout/error";status.setText("Passive | "+BrowserSession.health);});
 h.postDelayed(this,profiles.interval()*1000L);
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);ResearchLog.init(this);ResearchLog.add("LIFECYCLE","activity.create");profiles=new ProfileManager(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff101319);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 LinearLayout bar=new LinearLayout(this);status=new TextView(this);status.setTextColor(0xffaab5c5);status.setPadding(dp(6),0,dp(6),0);status.setTextSize(11);
 button(bar,"‹ Назад",()->{WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();});
 button(bar,"⌂ Домой",()->BrowserSession.get(this).loadUrl(BrowserSession.HOME));
 button(bar,"↻ Обновить",()->BrowserSession.get(this).reload());
 button(bar,"⚙ Настройки",()->settings());
 button(bar,"ⓘ Статус",()->diagnostics());
 Button logs=new Button(this);logs.setText("Журнал");styleButton(logs);logs.setOnClickListener(v->{boolean show=logPanel.getVisibility()!=android.view.View.VISIBLE;logPanel.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);h.removeCallbacks(logTick);if(show)h.post(logTick);});
 TextView brand=new TextView(this);brand.setText("Surf  ·  0.1.7");brand.setTextColor(0xfff1f5f9);brand.setTextSize(22);brand.setPadding(dp(12),dp(8),dp(12),dp(4));brand.setTextSize(12);brand.setPadding(dp(6),0,dp(4),0);bar.setGravity(android.view.Gravity.CENTER_VERTICAL);bar.addView(brand,0,new LinearLayout.LayoutParams(-2,dp(48)));logs.setText("☰");logs.setContentDescription("Журнал");logs.setTooltipText("Журнал");bar.addView(logs,0,new LinearLayout.LayoutParams(0,dp(48),1));root.addView(bar);root.addView(status);LinearLayout proactive=new LinearLayout(this);button(proactive,"ID",()->ProactiveActions.profile(this,this::showActionResult));button(proactive,"Диалоги 10",()->ProactiveActions.dialogs(this,this::showActionResult));button(proactive,"Записи",()->new AlertDialog.Builder(this).setTitle("Период сбора").setItems(new String[]{"Текущий месяц","Текущий и предыдущий месяц","Последние 7 дней","Последние 3 дня"},(d,w)->refreshBookings(w)).show());if(BuildConfig.DEBUG){button(proactive,"Принять",()->BookingCardActions.run(this,"confirm",this::showActionResult));button(proactive,"Отмена",()->BookingCardActions.run(this,"cancel",this::showActionResult));button(proactive,"Время",()->BookingCardActions.run(this,"edit",this::showActionResult));button(proactive,"Слоты",()->AvailabilityCollector.refresh(this,this::showActionResult));}for(int i=0;i<proactive.getChildCount();i++)((Button)proactive.getChildAt(i)).setTextSize(14);root.addView(proactive);LinearLayout exportBar=new LinearLayout(this);button(exportBar,"Экспорт записей",()->exportDecember(4));if(BuildConfig.DEBUG)button(exportBar,"Исследование записей",()->ProactiveActions.bookings(this,this::showActionResult));root.addView(exportBar);logPanel=new LinearLayout(this);logPanel.setOrientation(LinearLayout.VERTICAL);LinearLayout actions=new LinearLayout(this);button(actions,"Clear",DiagnosticLog::clear);button(actions,"Inspect",()->DomInspector.inspect(BrowserSession.get(this)));if(BuildConfig.DEBUG){LinearLayout research=actions;button(research,"◎",()->{logPanel.setVisibility(android.view.View.GONE);h.removeCallbacks(logTick);ResearchEngine.select(BrowserSession.get(this));});button(research,"Экспорт исследования",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"surf-research-"+new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.ROOT).format(new java.util.Date())+".zip");startActivityForResult(i,71);});button(research,"Очистить исследование",()->new AlertDialog.Builder(this).setMessage("Удалить файл исследования?").setPositiveButton("Удалить",(d,w)->ResearchLog.clear()).setNegativeButton("Отмена",null).show());}logPanel.addView(actions);ScrollView scroll=new ScrollView(this);logScroll=scroll;logText=new TextView(this);logText.setTextIsSelectable(true);logText.setTextSize(13);logText.setTextColor(0xffe2e8f0);logText.setBackgroundColor(0xff1b2431);logText.setPadding(16,12,16,12);logText.setLineSpacing(6,1f);scroll.addView(logText);logPanel.addView(scroll,new LinearLayout.LayoutParams(-1,(int)(180*getResources().getDisplayMetrics().density)));root.addView(logPanel);logPanel.setVisibility(android.view.View.GONE);setContentView(root);handleToggle(getIntent());
 }
 static CharSequence renderLog(String raw){
 android.text.SpannableStringBuilder out=new android.text.SpannableStringBuilder();
 for(String line:raw.split("\\n")){
 int split=line.indexOf("] ");String category=split>=10&&line.length()>10?line.substring(10,split):"";
 String body=split>0?line.substring(split+2):line;
 String heading=category.equals("MSG")?"Сообщения и диалоги":category.equals("APPT")?"Онлайн-запись":category.equals("PREVIEW")?"Предварительное наблюдение":category.equals("WARN")?"Предупреждение":category;
 int color=category.equals("MSG")?0xff93c5fd:category.equals("APPT")?0xff6ee7b7:category.equals("PREVIEW")?0xffeab65d:category.equals("WARN")?0xfffca5a5:0xffaab5c5;
 if(category.equals("MSG")||category.equals("APPT"))try{
 org.json.JSONObject event=new org.json.JSONObject(body);
 StringBuilder readable=new StringBuilder();
 for(String[] field:new String[][]{{"sender_name","Отправитель"},{"client_name","Клиент"},{"listing_title","Объявление"},{"text","Сообщение"},{"start","Начало"},{"end","Окончание"},{"status","Статус"},{"unread_count","Непрочитанных"},{"conversation_id","Диалог"},{"id","ID"}}){
 if(!event.isNull(field[0]))readable.append(field[1]).append(": ").append(event.optString(field[0])).append('\n');
 }
 if(readable.length()>0)body=readable.toString().trim();
 }catch(org.json.JSONException ignored){}
 int start=out.length();out.append(split>=10?line.substring(0,8)+"  ·  "+heading:heading).append("\n");
 out.setSpan(new android.text.style.ForegroundColorSpan(color),start,out.length(),33);
 out.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),start,out.length(),33);
 out.append(body).append("\n\n");
 }return out;
 }
 private void styleButton(Button b){android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xff222832);bg.setCornerRadius(12*getResources().getDisplayMetrics().density);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),bg,null));b.setTextColor(0xffe2e8f0);b.setAllCaps(false);b.setTextSize(20);b.setMinHeight(0);b.setMinimumHeight(0);b.setSingleLine(true);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);}
 private void button(LinearLayout bar,String label,Runnable action){Button b=new Button(this);String glyph=label.equals("‹ Назад")?"‹":label.equals("⌂ Домой")?"⌂":label.equals("↻ Обновить")?"↻":label.equals("⚙ Настройки")?"⚙":label.equals("ⓘ Статус")?"ⓘ":label.equals("Copy")?"▣":label.equals("Clear")?"×":label.equals("Inspect")?"⌕":label.equals("Экспорт исследования")?"⇩":label.equals("Очистить исследование")?"⌫":label.equals("Развернуть")?"⛶":label.equals("Автопрокрутка")?"⇣":label;b.setText(glyph);b.setContentDescription(label);b.setTooltipText(label);styleButton(b);b.setOnClickListener(v->{if(!BrowserSession.busy())action.run();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(1),0,dp(1),0);bar.addView(b,lp);}
 private void handleToggle(Intent i){if("org.surfandroid.TOGGLE".equals(i.getAction())){i.setAction(null);profiles.save(!profiles.active(),profiles.heartbeat(),profiles.recovery(),profiles.interval());}}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleToggle(i);applyProfile();}
 private void applyProfile(){Intent i=new Intent(this,SurfCoreService.class);if(profiles.active()){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);startForegroundService(i);}else stopService(i);}
 private void showActionResult(String result){if(!isFinishing())new AlertDialog.Builder(this).setTitle("Результат сбора").setMessage(result).setPositiveButton("OK",null).show();}
 private void diagnostics(){new AlertDialog.Builder(this).setTitle("Resource diagnostics").setMessage(profiler.sample()+"\nWeb: "+BrowserSession.health).setPositiveButton("OK",null).show();}
 private void settings(){
 LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,12,24,12);
 CheckBox a=new CheckBox(this);a.setText("Active background mode");a.setChecked(profiles.active());l.addView(a);
 CheckBox j=new CheckBox(this);j.setText("JavaScript heartbeat");j.setChecked(profiles.heartbeat());l.addView(j);
 CheckBox r=new CheckBox(this);r.setText("Recover crashed renderer");r.setChecked(profiles.recovery());l.addView(r);
 CheckBox wake=new CheckBox(this);wake.setText("Wake CPU during background JS checks");wake.setChecked(profiles.wakeLock());l.addView(wake);
 Button battery=new Button(this);battery.setText(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())?"Battery optimization: exempt":"Battery optimization: enabled");battery.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(ActivityNotFoundException e){Toast.makeText(this,"Battery settings unavailable",Toast.LENGTH_SHORT).show();}});l.addView(battery);
 Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"15 seconds","60 seconds","300 seconds"}));s.setSelection(profiles.interval()==15?0:profiles.interval()==300?2:1);l.addView(s);
 new AlertDialog.Builder(this).setTitle("Surf settings").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{profiles.setWakeLock(wake.isChecked());profiles.save(a.isChecked(),j.isChecked(),r.isChecked(),new int[]{15,60,300}[s.getSelectedItemPosition()]);applyProfile();}).show();}
 private void refreshBookings(int period){
 java.time.LocalDate today=java.time.LocalDate.now(java.time.ZoneId.of("Europe/Moscow"));java.time.LocalDate from=period==2?today.minusDays(6):period==3?today.minusDays(2):today.withDayOfMonth(1).minusMonths(period==1?1:0);java.time.LocalDate to=period>=2?today:java.time.YearMonth.from(today).atEndOfMonth();
 String account=ObservedEvent.verifiedAccount();if(account==null){showActionResult("Аккаунт не подтверждён");return;}
 ClientStore.resumeContacts(this,account);
 CollectionScheduler q=new CollectionScheduler(this);try{q.enqueue(account,"bookings",from+"/"+to);}finally{q.close();}
 if(!profiles.active()){profiles.save(true,profiles.heartbeat(),profiles.recovery(),profiles.interval());}
 applyProfile();
 DiagnosticLog.add("CORE","Booking collection requested; background service enabled");
 showActionResult("Обновление записей поставлено в очередь. Сбор выполняется в фоновом режиме после сворачивания приложения.");
 }
 private String exportAccount;
 private java.time.YearMonth exportMonth;
 private java.time.LocalDate exportFrom,exportTo;
 private void exportDecember(int period){java.time.LocalDate today=java.time.LocalDate.now(java.time.ZoneId.of("Europe/Moscow"));exportMonth=java.time.YearMonth.from(today);exportFrom=period==2?today.minusDays(6):period==3?today.minusDays(2):(period==1?exportMonth.minusMonths(1):exportMonth).atDay(1);exportTo=period>=2?today:exportMonth.atEndOfMonth();if(period==4){exportFrom=null;exportTo=null;}exportAccount=ObservedEvent.verifiedAccount();if(exportAccount==null){showActionResult("Аккаунт не подтверждён");return;}startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Клиенты "+(period==4?"весь каталог "+today:period>=2?exportFrom+" — "+exportTo:(period==1?exportMonth.minusMonths(1).toString().replace('-',' ')+" — ":"")+exportMonth.toString().replace('-',' '))+".json"),72);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==72){String account=exportAccount;final java.time.YearMonth month=exportMonth;final java.time.LocalDate from=exportFrom,to=exportTo;exportAccount=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&account!=null&&account.equals(ObservedEvent.verifiedAccount())){android.net.Uri uri=data.getData();new Thread(()->{try{org.json.JSONObject snapshot=DecemberExport.snapshot(this,account,from,to,month);try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new java.io.IOException("No output");out.write(snapshot.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}runOnUiThread(()->{DiagnosticLog.add("CORE","Экспорт всего каталога"+": записей "+snapshot.optJSONArray("bookings").length()+", без телефона "+snapshot.optInt("missing_contacts"));showActionResult("Локальная выгрузка сохранена. Записей: "+snapshot.optJSONArray("bookings").length()+", без контакта: "+snapshot.optInt("missing_contacts")+". "+(snapshot.optBoolean("catalog_complete")?"Сбор каталога завершён.":"Сбор каталога не завершён: подробности в booking_progress."));});}catch(Exception e){runOnUiThread(()->showActionResult("Ошибка экспорта: "+e.getClass().getSimpleName()));}},"surf-december-export").start();}return;}if(request==71&&result==RESULT_OK&&data!=null&&data.getData()!=null){android.net.Uri uri=data.getData();new Thread(()->{try{ResearchLog.export(this,uri);runOnUiThread(()->Toast.makeText(this,"Файл сохранён",Toast.LENGTH_SHORT).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Ошибка экспорта",Toast.LENGTH_LONG).show());}},"surf-export").start();}}
 @Override protected void onResume(){super.onResume();ResearchLog.add("LIFECYCLE","activity.resume");BrowserSession.attach(this,root);applyProfile();h.removeCallbacks(tick);h.post(tick);h.removeCallbacks(logTick);if(logPanel.getVisibility()==android.view.View.VISIBLE)h.post(logTick);}
 @Override protected void onPause(){ResearchLog.add("LIFECYCLE","activity.pause");h.removeCallbacks(tick);h.removeCallbacks(logTick);monitor.cancel();CookieManager.getInstance().flush();super.onPause();}
 @Override protected void onStop(){ResearchLog.add("LIFECYCLE","activity.stop active="+profiles.active());BrowserSession.background(root,profiles.active());super.onStop();}
 @Override public void onBackPressed(){if(BrowserSession.busy())return;WebView w=BrowserSession.get(this);if(w.canGoBack())w.goBack();else super.onBackPressed();}
}
