package org.surfandroid.app;
import android.app.*;
import android.os.*;
import android.webkit.*;
import android.widget.*;
import android.view.*;
import android.net.Uri;
public class MainActivity extends Activity {
 private WebView web;
 private TextView status;
 private static final String HOME="https://www.avito.ru/";
 private boolean allowed(Uri u) { String h=u.getHost(); return "https".equals(u.getScheme()) && h!=null && (h.equals("avito.ru")||h.endsWith(".avito.ru")); }
 @Override public void onCreate(Bundle state) {
 super.onCreate(state);
 LinearLayout root=new LinearLayout(this); root.setOrientation(1);
 root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});
 LinearLayout bar=new LinearLayout(this);
 status=new TextView(this); status.setText("Surf Android 0.1");
 web=new WebView(this);
 web.getSettings().setJavaScriptEnabled(true); web.getSettings().setDomStorageEnabled(true);
 web.getSettings().setAllowFileAccess(false); web.getSettings().setAllowContentAccess(false);
 web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 CookieManager.getInstance().setAcceptCookie(true);
 web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){if(!r.isForMainFrame())return false; if(allowed(r.getUrl()))return false;status.setText("External navigation blocked");return true;}
 @Override public void onPageFinished(WebView v,String url){CookieManager.getInstance().flush();status.setText("Page loaded");}
 @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())status.setText("Network error: "+e.getErrorCode());}
 });
 button(bar,"Back",()->{if(web.canGoBack())web.goBack();});
 button(bar,"Home",()->web.loadUrl(HOME));
 button(bar,"Reload",()->web.reload());
 button(bar,"Info",()->new AlertDialog.Builder(this).setTitle("Diagnostics").setMessage("Android "+Build.VERSION.RELEASE+"\nWebView: "+(WebView.getCurrentWebViewPackage()==null?"unknown":WebView.getCurrentWebViewPackage().versionName)+"\nViewport: "+web.getWidth()+" x "+web.getHeight()+" px\nDensity: "+getResources().getDisplayMetrics().density+"\n"+status.getText()).setPositiveButton("OK",null).show());
 root.addView(bar);root.addView(status);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
 if(state==null||web.restoreState(state)==null)web.loadUrl(HOME);
 }
 private void button(LinearLayout bar,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setOnClickListener(v->action.run());bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);web.saveState(b);}
 @Override protected void onPause(){CookieManager.getInstance().flush();web.onPause();super.onPause();}
 @Override protected void onResume(){super.onResume();web.onResume();}
 @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
}
