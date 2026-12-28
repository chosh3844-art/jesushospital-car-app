package kr.chosh.yesucar;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;

/** 전주 예수병원 배차 앱: 설치 화면 주소를 그대로 보여 주고, 종료·보내기·화면 켜 두기·엑셀 저장만 휴대폰 기능으로 처리 */
public class MainActivity extends Activity {
    private static final String HOME = "https://chosh3844-art.github.io/jesushospital-car-app/";
    private static final int REQ_SAVE = 7;
    /** 화면 안에서 만든 엑셀 파일을 휴대폰에 저장할 수 있게 앱으로 넘김 */
    private static final String SAVE_JS =
        "(function(){if(!window.AndroidCar||window.__yhSave)return;window.__yhSave=1;var m={},o=URL.createObjectURL;"
        + "URL.createObjectURL=function(b){var u=o.call(URL,b);m[u]=b;return u};"
        + "document.addEventListener('click',function(e){var a=e.target&&e.target.closest?e.target.closest('a[download]'):null;"
        + "if(!a||!m[a.href])return;e.preventDefault();var r=new FileReader();"
        + "r.onload=function(){AndroidCar.saveFile(a.download||'배차.xlsx',String(r.result).split(',')[1]||'')};"
        + "r.readAsDataURL(m[a.href])},true)})();";

    private WebView web;
    private byte[] toSave;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(0, 87, 184));
        getWindow().setNavigationBarColor(Color.rgb(0, 87, 184));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(143, 211, 255));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(true);
        s.setTextZoom(100);
        s.setUserAgentString(s.getUserAgentString() + " YesuCarApp/1");
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "AndroidCar");
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, SAVE_JS,
                new HashSet<>(Arrays.asList("https://*.googleusercontent.com", "https://script.google.com")));
        }
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                boolean http = "https".equals(u.getScheme()) || "http".equals(u.getScheme());
                if (http && (!req.isForMainFrame() || u.toString().startsWith(HOME))) return false;
                openOutside(u);
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) showOffline();
            }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                recreate();
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            /** 지도처럼 새 창으로 여는 주소는 휴대폰의 인터넷 앱으로 */
            @Override
            public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message msg) {
                WebView tmp = new WebView(MainActivity.this);
                tmp.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView t, WebResourceRequest req) {
                        openOutside(req.getUrl());
                        t.post(t::destroy);
                        return true;
                    }
                });
                ((WebView.WebViewTransport) msg.obj).setWebView(tmp);
                msg.sendToTarget();
                return true;
            }
        });
        web.loadUrl(HOME);
    }

    private void showOffline() {
        String h = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>"
            + "<body style='margin:0;height:100vh;display:flex;align-items:center;justify-content:center;text-align:center;font-family:sans-serif;background:#fff;color:#16202b'>"
            + "<div><h2>인터넷에 연결되어 있지 않습니다</h2><p>와이파이나 데이터를 켠 뒤 다시 눌러 주세요.</p>"
            + "<p><a href='" + HOME + "' style='display:inline-block;background:#0057b8;color:#fff;padding:16px 32px;border-radius:14px;text-decoration:none;font-weight:700'>다시 열기</a></p></div>"
            + "<script>setTimeout(function(){location.href='" + HOME + "'},5000)</script>";
        web.loadDataWithBaseURL(null, h, "text/html", "utf-8", null);
    }

    /** 전화, 문자, 메일, 지도만 밖에서 엶 */
    private void openOutside(Uri u) {
        String k = u.getScheme() == null ? "" : u.getScheme();
        Intent it;
        switch (k) {
            case "tel": it = new Intent(Intent.ACTION_DIAL, u); break;
            case "sms": case "smsto": case "mailto": it = new Intent(Intent.ACTION_SENDTO, u); break;
            case "http": case "https": it = new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE); break;
            default: return;
        }
        try { startActivity(it); } catch (Exception e) { toast("이 기기에는 열 수 있는 앱이 없습니다."); }
    }

    private void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    /** 뒤로 단추: 앱 화면이 처리(열린 창 닫기 → 첫 화면 → 종료 묻기). 화면이 아직 없으면 그냥 닫음 */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){try{return window.appBack?appBack():'no'}catch(e){return 'no'}})()", v -> {
            if (v == null || !v.contains("ok")) finishAndRemoveTask();
        });
    }

    @Override
    protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }

    @Override
    protected void onDestroy() {
        if (web != null) { web.destroy(); web = null; }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ_SAVE) return;
        byte[] b = toSave;
        toSave = null;
        if (res != RESULT_OK || data == null || data.getData() == null || b == null) return;
        try (OutputStream o = getContentResolver().openOutputStream(data.getData())) {
            o.write(b);
            toast("엑셀 파일을 저장했습니다.");
        } catch (Exception e) { toast("저장하지 못했습니다. 다시 해 주세요."); }
    }

    public class Bridge {
        @JavascriptInterface
        public void exitApp() { runOnUiThread(() -> finishAndRemoveTask()); }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent it = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
                try { startActivity(Intent.createChooser(it, "보낼 앱 고르기")); } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void keepAwake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void saveFile(String name, String b64) {
            runOnUiThread(() -> {
                try {
                    toSave = Base64.decode(b64, Base64.DEFAULT);
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        .putExtra(Intent.EXTRA_TITLE, name), REQ_SAVE);
                } catch (Exception e) { toSave = null; toast("저장 창을 열지 못했습니다."); }
            });
        }
    }
}
