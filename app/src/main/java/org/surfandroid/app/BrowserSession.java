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
 private static String taskUrl,restoreUrl;
 private static Runnable taskDone;
 private static final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
 private static final Runnable timeout=()->finishTask(false);
 static boolean busy(){return tasks.busy();}
 // Local prototype: HTTPS navigation only, no remote command ingress.
 static boolean visit(Context c,String url){
 Uri uri=Uri.parse(url);if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)return false;
 Context context=c.getApplicationContext();return tasks.submit(done->{WebView v=get(context);restoreUrl=v.getUrl();taskUrl=url;taskDone=done;handler.postDelayed(timeout,20000);v.loadUrl(url);});
 }
 private static void finishTask(boolean loaded){
 if(taskDone==null)return;handler.removeCallbacks(timeout);Runnable done=taskDone;taskDone=null;taskUrl=null;
 String target=restoreUrl;restoreUrl=null;
 if(web!=null){web.stopLoading();web.loadUrl(target!=null&&platform.allowsNavigation(Uri.parse(target))?target:HOME);}
 health=loaded?"Task loaded; restoring":"Task interrupted; restoring";done.run();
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
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame()&&!(taskUrl!=null?"https".equals(r.getUrl().getScheme())&&java.util.Objects.equals(Uri.parse(taskUrl).getHost(),r.getUrl().getHost()):platform.allowsNavigation(r.getUrl()));}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();if(taskUrl!=null&&taskUrl.equals(url))finishTask(true);}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
 ViewGroup parent=(ViewGroup)v.getParent();if(parent!=null)parent.removeView(v);v.destroy();web=null;finishTask(false);health="Renderer stopped";
 if(new ProfileManager(app).recovery()&&(parent!=null||SurfCoreService.running)){WebView replacement=get(app);if(parent!=null)parent.addView(replacement,new android.widget.LinearLayout.LayoutParams(-1,0,1));}return true;
 }
 });web.loadUrl(HOME);return web;
 }
 static void attach(Context c,android.widget.LinearLayout parent){WebView v=get(c);detach();parent.addView(v,new android.widget.LinearLayout.LayoutParams(-1,0,1));v.onResume();}
 static void detach(){if(web!=null&&web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);}
 static void releaseIfDetached(){if(web!=null&&web.getParent()==null){finishTask(false);CookieManager.getInstance().flush();web.destroy();web=null;}}
}
