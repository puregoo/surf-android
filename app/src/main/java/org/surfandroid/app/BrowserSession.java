package org.surfandroid.app;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
public final class BrowserSession {
 private static final PlatformAdapter platform=new AvitoAdapter();
 static final String HOME=platform.homeUrl();
 static String health="Waiting for JS check";
 private static WebView web;
 private static final DomObserver observer=new DomObserver();
 private static final TaskScheduler tasks=new TaskScheduler();
 private static String taskUrl,restoreUrl,result;
 private static java.util.List<String> scripts;
 private static int step,scrollX,scrollY;
 private static String slot;
 static long scenarioTimeoutMs=20000;
 private static org.json.JSONArray results;
 private static ValueCallback<String> callback;
 private static Runnable taskDone;
 private static boolean restoring,executing;
 private static int generation;
 private static final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
 private static final Runnable timeout=()->{if(restoring)complete(null);else restore(null);};
 private static long navigationId;
 private static String pageKind(String url){String path=Uri.parse(url).getPath();if(path==null)return "other";if(path.startsWith("/profile/messenger"))return "messenger";if(path.startsWith("/service/booking"))return "booking";return "other";}
 static boolean detached(){return web!=null&&web.getParent()==null;}
 static boolean busy(){return tasks.busy();}
 // Serialize in-document operations with navigation scenarios on the main thread.
 static boolean runExclusive(TaskScheduler.Task action){return !tasks.busy()&&tasks.submit(action);}
 static boolean visit(Context c,String url){return executeLocal(c,url,"document.title",value->{});}
 // Only trusted in-process callers; no network command receiver.
 static boolean executeLocal(Context c,String url,String js,ValueCallback<String> output){
 return executeScenario(c,url,java.util.Collections.singletonList(js),output);
 }
 static boolean executeScenario(Context c,String url,java.util.List<String> steps,ValueCallback<String> output){
 return executeScenario(c,url,steps,scenarioTimeoutMs,output);
 }
 static boolean executeLocal(Context c,String url,String js,long timeoutMs,ValueCallback<String> output){
 return executeScenario(c,url,java.util.Collections.singletonList(js),timeoutMs,output);
 }
 static boolean isCurrentScenario(WebView v,String url){
 return v==web&&taskDone!=null&&!restoring&&url.equals(taskUrl)&&url.equals(v.getUrl());
 }
 private static boolean executeScenario(Context c,String url,java.util.List<String> steps,long timeoutMs,ValueCallback<String> output){
 if(url==null||steps==null||steps.isEmpty()||steps.size()>32||output==null)return false;
 java.util.List<String> copy=new java.util.ArrayList<>(steps);
 for(String js:copy)if(js==null||js.length()>65536)return false;
 Uri uri=Uri.parse(url);if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)return false;
 Context context=c.getApplicationContext();
 return tasks.submit(done->{WebView v=get(context);restoreUrl=v.getUrl();if(restoreUrl==null||!platform.allowsNavigation(Uri.parse(restoreUrl)))restoreUrl=HOME;
 scrollX=v.getScrollX();scrollY=v.getScrollY();observer.stop();DiagnosticLog.add("CORE","Scenario started");taskUrl=url;scripts=copy;step=0;results=new org.json.JSONArray();callback=output;taskDone=done;restoring=false;executing=false;generation++;handler.postDelayed(timeout,Math.max(1000L,Math.min(120000L,timeoutMs)));v.onResume();v.loadUrl(url);});
 }
 private static void restore(String value){
 if(taskDone==null||restoring)return;
 handler.removeCallbacks(timeout);generation++;result=value;restoring=true;
 if(web==null){complete(null);return;}
 web.stopLoading();handler.postDelayed(timeout,20000);web.loadUrl(restoreUrl);
 }
 private static void complete(String value){
 if(taskDone==null)return;
 handler.removeCallbacks(timeout);generation++;Runnable done=taskDone;ValueCallback<String> output=callback;
 taskDone=null;callback=null;taskUrl=null;restoreUrl=null;scripts=null;results=null;result=null;restoring=false;executing=false;
 health=value==null?"Task failed or interrupted":"Task complete";DiagnosticLog.add("CORE",health);
 try{output.onReceiveValue(value);}finally{done.run();}
 }
 private static boolean sameHost(String url,String expected){
 Uri u=Uri.parse(url),e=Uri.parse(expected);return "https".equals(u.getScheme())&&java.util.Objects.equals(u.getHost(),e.getHost())&&u.getPort()==e.getPort();
 }
 private static void runStep(WebView v,int token){
 if(token!=generation||restoring||v!=web)return;
 if(!taskUrl.equals(v.getUrl())){restore(null);return;}
 if(step==scripts.size()){restore(results.toString());return;}
 String js=scripts.get(step++);
 slot="__surf_"+java.util.UUID.randomUUID().toString().replace("-","");
 String key=org.json.JSONObject.quote(slot);
 String wrapped="(()=>{const k="+key+";window[k]={state:'pending'};Promise.resolve().then(()=> (0,eval)("+org.json.JSONObject.quote(js)+")).then(v=>{try{window[k]={state:'ok',value:JSON.stringify(v)??'null'}}catch(e){window[k]={state:'error'}}},()=>{window[k]={state:'error'}});return true})()";
 v.evaluateJavascript(wrapped,value->{if(token==generation&&!restoring)pollStep(v,token,key);});
 }
 private static void pollStep(WebView v,int token,String key){
 if(token!=generation||restoring||v!=web)return;
 if(!taskUrl.equals(v.getUrl())){restore(null);return;}
 v.evaluateJavascript("(()=>{const k="+key+",r=window[k];if(r&&r.state!=='pending')delete window[k];return r||null})()",raw->{
 if(token!=generation||restoring)return;
 try{
 org.json.JSONObject response=new org.json.JSONObject(raw);
 String state=response.optString("state");
 if("ok".equals(state)){results.put(response.getString("value"));handler.post(()->runStep(v,token));}
 else if("pending".equals(state))handler.postDelayed(()->pollStep(v,token,key),100);
 else restore(null);
 }catch(Exception e){restore(null);}
 });
 }
 // Deterministic in-process fixture for instrumentation; never set by remote input.
 static volatile boolean localFixture;
 private static Context app;
 static WebView get(Context c){
 if(web!=null)return web;
 app=c.getApplicationContext();
 ResearchLog.add("LIFECYCLE","webview.create");web=new WebView(new ContextThemeWrapper(app,android.R.style.Theme_Material_Light_NoActionBar));
 web.getSettings().setUseWideViewPort(true);web.getSettings().setLoadWithOverviewMode(false);web.getSettings().setSupportZoom(false);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 CookieManager.getInstance().setAcceptCookie(true);
 web.setWebViewClient(new WebViewClient(){
 @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
 if(localFixture&&request.isForMainFrame())return new WebResourceResponse("text/html","UTF-8",new java.io.ByteArrayInputStream("<html><body><div id='value'>0</div></body></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
 return null;
 }
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&!(taskUrl!=null&&!restoring?sameHost(r.getUrl().toString(),taskUrl):platform.allowsNavigation(r.getUrl()));}
 @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(v==web){navigationId++;Uri destination=Uri.parse(url);String path=destination.getPath();if(!platform.allowsNavigation(destination)||path==null||path.matches("(?i).*(login|logout|signout|switch.account|auth).*"))ObservedEvent.reset();if(BuildConfig.DEBUG)DiagnosticLog.add("ACTION","navigation.start id="+navigationId+" page="+pageKind(url)+" source="+(busy()?"scenario":"browser"));observer.abandon();}}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();DiagnosticLog.add("WEB","Page loaded");if(v!=web)return;if(taskDone==null&&AccountResolver.URL.equals(url)&&url.equals(v.getUrl()))AccountResolver.observeProfile(v);if(BuildConfig.DEBUG)DiagnosticLog.add("ACTION","navigation.finish id="+navigationId+" page="+pageKind(url));if(taskDone==null){if(!localFixture&&platform.allowsNavigation(Uri.parse(url))&&url.equals(v.getUrl())){observer.start(v);if(BuildConfig.DEBUG){long nav=navigationId;for(long delay:new long[]{1500,5000,15000})handler.postDelayed(()->{if(nav==navigationId&&v==web&&url.equals(v.getUrl())&&!busy()){DomInspector.inspect(v);NotificationResearch.inspect(v);}},delay);}}return;}
 if(restoring){if(restoreUrl.equals(url)&&url.equals(v.getUrl())){v.scrollTo(scrollX,scrollY);complete(result);if(!localFixture&&taskDone==null&&platform.allowsNavigation(Uri.parse(url)))observer.start(v);}return;}
 if(!executing&&url.equals(taskUrl)&&url.equals(v.getUrl())){executing=true;BookingCollection.documentReady(v);BookingDetailsCollection.documentReady(v);runStep(v,generation);}}
 @Override public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){if(v==web&&taskDone!=null&&request.isForMainFrame()&&request.getUrl().toString().equals(restoring?restoreUrl:taskUrl)){if(restoring)complete(null);else restore(null);}}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){ResearchLog.add("LIFECYCLE","renderer.gone crash="+d.didCrash()+" priority="+d.rendererPriorityAtExit());
 recoverRenderer(v);return true;
 }
 });BookingResearch.install(web);web.loadUrl(localFixture?HOME:AccountResolver.URL);return web;
 }
 static void recoverRenderer(WebView v){
 if(v!=web)return;
 observer.abandon();
 ViewGroup parent=(ViewGroup)v.getParent();String target=restoreUrl!=null?restoreUrl:v.getUrl();if(target==null||!platform.allowsNavigation(Uri.parse(target)))target=HOME;
 boolean active=taskDone!=null;
 if(parent!=null)parent.removeView(v);v.destroy();web=null;
 health="Renderer stopped";DiagnosticLog.add("WARN",health);
 if(new ProfileManager(app).recovery()&&(active||parent!=null||SurfCoreService.running)){
 WebView replacement=get(app);if(parent!=null)parent.addView(replacement,new android.widget.LinearLayout.LayoutParams(-1,0,1));
 if(!active&&!HOME.equals(target))replacement.loadUrl(target);
 if(active){handler.removeCallbacks(timeout);generation++;result=null;restoring=true;restoreUrl=target==null?HOME:target;handler.postDelayed(timeout,20000);replacement.loadUrl(restoreUrl);return;}
 }
 complete(null);
 }
 static void attach(Context c,android.widget.LinearLayout parent){WebView v=get(c);detach();parent.addView(v,new android.widget.LinearLayout.LayoutParams(-1,0,1));v.onResume();ResearchLog.add("LIFECYCLE","webview.resume");if(!localFixture&&!busy()&&v.getUrl()!=null&&platform.allowsNavigation(Uri.parse(v.getUrl())))observer.start(v);}
 static void background(ViewGroup owner,boolean active){if(web==null||web.getParent()!=owner)return;detach();ResearchLog.add("LIFECYCLE","webview.detach active="+active+" busy="+busy());if(!active&&!busy()){observer.stop();web.onPause();ResearchLog.add("LIFECYCLE","webview.pause");}CookieManager.getInstance().flush();if(active)SurfCoreService.browserDetached();}
 static void detach(){if(web!=null&&web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);}
 static void releaseIfDetached(){if(web!=null&&web.getParent()==null){observer.abandon();ObservedEvent.reset();DiagnosticLog.clear();WebView old=web;web=null;CookieManager.getInstance().flush();old.destroy();ResearchLog.add("LIFECYCLE","webview.destroy detached");complete(null);}}
}
