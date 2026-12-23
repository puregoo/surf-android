package org.surfandroid.app;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
public final class BrowserSession {
 static final String HOME="https://www.avito.ru/";
 static String health="Waiting for JS check";
 private static WebView web;
 private static Context app;
 static WebView get(Context c){
 if(web!=null)return web;
 app=c.getApplicationContext();
 web=new WebView(new ContextThemeWrapper(app,android.R.style.Theme_Material_Light_NoActionBar));
 web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 CookieManager.getInstance().setAcceptCookie(true);
 web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();String host=u.getHost();return r.isForMainFrame()&&!("https".equals(u.getScheme())&&host!=null&&(host.equals("avito.ru")||host.endsWith(".avito.ru")));}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();}
 @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
 ViewGroup parent=(ViewGroup)v.getParent();if(parent!=null)parent.removeView(v);v.destroy();web=null;health="Renderer stopped";
 if(new ProfileManager(app).recovery()&&(parent!=null||SurfCoreService.running)){WebView replacement=get(app);if(parent!=null)parent.addView(replacement,new android.widget.LinearLayout.LayoutParams(-1,0,1));}return true;
 }
 });web.loadUrl(HOME);return web;
 }
 static void attach(Context c,android.widget.LinearLayout parent){WebView v=get(c);detach();parent.addView(v,new android.widget.LinearLayout.LayoutParams(-1,0,1));v.onResume();}
 static void detach(){if(web!=null&&web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);}
 static void releaseIfDetached(){if(web!=null&&web.getParent()==null){CookieManager.getInstance().flush();web.destroy();web=null;}}
}
