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
 private static final TaskScheduler tasks=new TaskScheduler();
 private static String taskUrl,restoreUrl,script,result;
 private static ValueCallback<String> callback;
 private static Runnable taskDone;
 private static boolean restoring,executing;
 private static int generation;
 private static final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
 private static final Runnable timeout=()->{if(restoring)complete(null);else restore(null);};
 static boolean busy(){return tasks.busy();}
 static boolean visit(Context c,String url){return executeLocal(c,url,"document.title",value->{});}
 // Only trusted in-process callers; no network command receiver.
 static boolean executeLocal(Context c,String url,String js,ValueCallback<String> output){
 if(url==null||js==null||output==null)return false;
 Uri uri=Uri.parse(url);if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)return false;
 Context context=c.getApplicationContext();
 return tasks.submit(done->{WebView v=get(context);restoreUrl=v.getUrl();if(restoreUrl==null||!platform.allowsNavigation(Uri.parse(restoreUrl)))restoreUrl=HOME;
 taskUrl=url;script=js;callback=output;taskDone=done;restoring=false;executing=false;generation++;handler.postDelayed(timeout,20000);v.loadUrl(url);});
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
 taskDone=null;callback=null;taskUrl=null;restoreUrl=null;script=null;result=null;restoring=false;executing=false;
 health=value==null?"Task failed or interrupted":"Task complete";
 try{output.onReceiveValue(value);}finally{done.run();}
 }
 private static boolean sameHost(String url,String expected){
 Uri u=Uri.parse(url),e=Uri.parse(expected);return "https".equals(u.getScheme())&&java.util.Objects.equals(u.getHost(),e.getHost())&&u.getPort()==e.getPort();
 }
 private static Context app;
 static WebView get(Context c){
 if(web!=null)return web;
 app=c.getApplicationContext();
 web=new WebView(new ContextThemeWrapper(app,android.R.style.Theme_Material_Light_NoActionBar));
 web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 CookieManager.getInstance().setAcceptCookie(true);
 web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&!(taskUrl!=null&&!restoring?sameHost(r.getUrl().toString(),taskUrl):platform.allowsNavigation(r.getUrl()));}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();if(taskDone==null||v!=web)return;
 if(restoring){if(platform.allowsNavigation(Uri.parse(url)))complete(result);return;}
 if(!executing&&sameHost(url,taskUrl)){executing=true;int token=generation;v.evaluateJavascript(script,value->{if(token==generation&&!restoring)restore(value);});}}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
 ViewGroup parent=(ViewGroup)v.getParent();if(parent!=null)parent.removeView(v);v.destroy();web=null;complete(null);health="Renderer stopped";
 if(new ProfileManager(app).recovery()&&(parent!=null||SurfCoreService.running)){WebView replacement=get(app);if(parent!=null)parent.addView(replacement,new android.widget.LinearLayout.LayoutParams(-1,0,1));}return true;
 }
 });web.loadUrl(HOME);return web;
 }
 static void attach(Context c,android.widget.LinearLayout parent){WebView v=get(c);detach();parent.addView(v,new android.widget.LinearLayout.LayoutParams(-1,0,1));v.onResume();}
 static void detach(){if(web!=null&&web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);}
 static void releaseIfDetached(){if(web!=null&&web.getParent()==null){complete(null);CookieManager.getInstance().flush();web.destroy();web=null;}}
}
