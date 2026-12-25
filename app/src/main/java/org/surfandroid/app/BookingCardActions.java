package org.surfandroid.app;
import android.content.Context;
import android.webkit.WebView;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
final class BookingCardActions {
 private static boolean running;
 static void run(Context c,String kind,android.webkit.ValueCallback<String> done){
 WebView w=BrowserSession.get(c);String url=w.getUrl();
 if(!BuildConfig.DEBUG||running||BrowserSession.busy()||url==null||!url.matches("https://(www|m)\\.avito\\.ru/service/booking/[0-9]{1,32}/?")){done.onReceiveValue("Откройте карточку тестовой записи");return;}
 if(!kind.equals("confirm")&&!kind.equals("cancel")&&!kind.equals("edit"))return;
 running=true;
 String marker="action-button-"+kind;
 click(w,url,marker,raw->{if(!"true".equals(raw)){running=false;done.onReceiveValue("Действие недоступно");return;}
 if(kind.equals("cancel")){new Handler(Looper.getMainLooper()).postDelayed(()->click(w,url,"cancel-dialog-button-0",result->{running=false;done.onReceiveValue("true".equals(result)?"Отмена отправлена; проверьте статус карточки":"Подтверждение отмены не найдено");}),700);}
 else {running=false;done.onReceiveValue(kind.equals("edit")?"Открыто изменение записи. Выберите следующий день и доступное время.":"Подтверждение отправлено; проверьте статус карточки");}
 });
 }
 private static void click(WebView w,String url,String marker,android.webkit.ValueCallback<String> done){
 w.evaluateJavascript("(()=>{if(location.href!=="+JSONObject.quote(url)+")return false;const a=[...document.querySelectorAll('[data-marker]')].filter(e=>e.getAttribute('data-marker')==="+JSONObject.quote(marker)+"&&e.getClientRects().length&&!e.disabled&&e.getAttribute('aria-disabled')!=='true');if(a.length!==1)return false;a[0].click();return true})()",done);
 }
}
