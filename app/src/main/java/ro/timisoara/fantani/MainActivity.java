package ro.timisoara.fantani;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.WebBackForwardList;
import android.webkit.WebChromeClient;
import android.webkit.WebHistoryItem;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Fântâni Timișoara – înveliș WebView peste assets/index.html.
 *
 * <p>Politica de navigare (securitate): în WebView se încarcă DOAR pagina
 * locală {@code file:///android_asset/index.html} (cu eventual query/fragment).
 * Orice link http/https legitim se deschide în aplicația externă
 * (browser / Google Maps / Waze / etc.), niciodată în WebView. Schemele
 * necunoscute sau periculoase (intent:, javascript:, data:, content:,
 * file: spre alte căi, about:, blob:, …) sunt blocate fără a deschide nimic.
 * {@code geo:} se deschide extern doar după validarea formatului simplu
 * coordonate/query, fără extras de tip Intent.
 *
 * <p>{@code shouldOverrideUrlLoading} privește navigările (click pe link,
 * redirect de cadru principal), NU subresursele: scripturile/CSS-urile locale
 * din {@code assets/vendor/}, tile-urile OpenStreetMap, Firebase și JSON-ul
 * Aquatim se încarcă normal ca subresurse/fetch și nu trec prin această
 * verificare. De aceea nu folosim {@code shouldInterceptRequest} pentru ele.
 *
 * <p>Nu migrăm la WebViewAssetLoader (androidx.webkit): ar cere o dependență
 * AndroidX nouă și ar schimba originul paginii din {@code file://} în
 * {@code https://appassets.androidplatform.net}, ceea ce ar muta
 * localStorage-ul (raportări locale, temă, limbă) pe alt origin și le-ar face
 * invizibile pentru utilizatorii existenți. Rămânem pe
 * {@code file:///android_asset/index.html}: cu
 * {@code setAllowFileAccess(false)} accesul la sistemul de fișiere e oprit,
 * dar resursele din {@code android_asset}/{@code android_res} rămân
 * accesibile (comportament documentat Android), deci pagina locală și
 * subresursele ei {@code vendor/} funcționează ca până acum.
 *
 * <p>Locația se cere doar când utilizatorul apasă „Cea mai apropiată”
 * (pagina declanșează cererea prin geolocation API), se acordă doar
 * originului local și nu părăsește dispozitivul.
 */
public class MainActivity extends Activity {

    private static final int REQ_LOCATION = 1001;
    private static final String LOCAL_PAGE_URL = "file:///android_asset/index.html";
    private static final String LOCAL_PAGE_PATH = "/android_asset/index.html";
    private static final String KEY_SAVED_URL = "ro.timisoara.fantani.SAVED_URL";

    /**
     * geo: simplu, RFC 5870 redus la ce generează/acceptăm noi:
     * {@code geo:lat,lon}, {@code geo:lat,lon?q=...} sau {@code geo:?q=...}.
     * Fără ';' (parametri/extras), fără '#' (fragmentul #Intent;...;end),
     * fără spații sau caractere de control. Intervalele lat/lon se verifică
     * numeric separat.
     */
    private static final Pattern GEO_PATTERN = Pattern.compile(
            "^(?:(-?\\d{1,3}(?:\\.\\d+)?),(-?\\d{1,3}(?:\\.\\d+)?)"
                    + "(?:,-?\\d+(?:\\.\\d+)?)?)?"
                    + "(?:\\?[A-Za-z0-9\\-._~%!$&'()*+,;=:@/?]*)?$");

    private WebView webView;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private boolean clearHistoryOnPageFinished;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);          // localStorage: raportări + temă
        settings.setGeolocationEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(false);
        settings.setSupportZoom(false);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSafeBrowsingEnabled(true);
        // Nu permitem acces la fișiere locale din pagină. Assets rămân
        // accesibile prin file:///android_asset (vezi nota din antetul clasei).
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // Explicit, deși sunt false implicit pe API-urile actuale:
        // pagina file:// nu poate citi alte fișiere locale și nu are acces
        // universal (cross-origin) din file://.
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleNavigation(request.getUrl(), request.isForMainFrame());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                // Varianta veche nu spune cadrul; o tratăm ca navigare principală.
                return handleNavigation(url == null ? null : Uri.parse(url), true);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (clearHistoryOnPageFinished) {
                    clearHistoryOnPageFinished = false;
                    // Istoricul restaurat conținea pagini externe vechi:
                    // îl ștergem ca Back să nu poată ajunge la ele.
                    view.clearHistory();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(
                    String origin, GeolocationPermissions.Callback callback) {
                // Geolocația se acordă DOAR paginii locale. Orice alt origin
                // (inclusiv o pagină externă ajunsă cumva în WebView) e refuzat
                // fără a cere permisiunea Android.
                if (!isLocalOrigin(origin)) {
                    callback.invoke(origin, false, false);
                    return;
                }
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false);
                } else {
                    // Cerem permisiunea Android abia acum, la utilizare.
                    pendingGeoCallback = callback;
                    pendingGeoOrigin = origin;
                    requestPermissions(
                            new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION},
                            REQ_LOCATION);
                }
            }
        });

        restoreOrLoadLocal(savedInstanceState);
    }

    /**
     * Restaurează starea salvată doar dacă pagina salvată e cea locală.
     * O stare veche (dinaintea acestei politici) ar putea conține o pagină
     * externă încărcată în WebView; în cazul acesta nu o restaurăm, ci
     * încărcăm pagina locală și ștergem istoricul.
     */
    private void restoreOrLoadLocal(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            webView.loadUrl(LOCAL_PAGE_URL);
            return;
        }
        String savedUrl = savedInstanceState.getString(KEY_SAVED_URL);
        if (savedUrl != null && !isLocalPage(Uri.parse(savedUrl))) {
            clearHistoryOnPageFinished = true;
            webView.loadUrl(LOCAL_PAGE_URL);
            return;
        }
        WebBackForwardList restored = webView.restoreState(savedInstanceState);
        if (restored == null || restored.getSize() == 0 || !historyIsLocalOnly(restored)) {
            // Stare legacy fără URL salvat de noi, sau istoric cu pagini
            // externe: oprim orice încărcare începută de restore și pornim
            // curat de la pagina locală.
            webView.stopLoading();
            clearHistoryOnPageFinished = true;
            webView.loadUrl(LOCAL_PAGE_URL);
        }
    }

    /** True doar dacă fiecare intrare din istoric e pagina locală. */
    private boolean historyIsLocalOnly(WebBackForwardList list) {
        for (int i = 0; i < list.getSize(); i++) {
            WebHistoryItem item = list.getItemAtIndex(i);
            String url = item == null ? null : item.getUrl();
            if (url == null || !isLocalPage(Uri.parse(url))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Decide o navigare. Returnează {@code false} (lasă WebView să încarce)
     * DOAR pentru pagina locală; {@code true} în toate celelalte cazuri —
     * fie că linkul s-a deschis extern, fie că a fost blocat.
     */
    private boolean handleNavigation(Uri uri, boolean isForMainFrame) {
        if (uri == null) {
            return true; // navigare fără URL valid: blocată
        }
        if (isLocalPage(uri)) {
            return false;
        }
        if (!isForMainFrame) {
            // Navigare de subcadru (iframe) spre altceva decât pagina locală:
            // blocată, fără a deschide aplicații externe din iframe-uri.
            // Subresursele (script/css/img/fetch) nu ajung aici.
            return true;
        }
        String scheme = uri.getScheme() == null
                ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        switch (scheme) {
            case "http":
            case "https":
                // Toate linkurile web legitime merg EXTERN, indiferent de
                // domeniu (aquatim.ro, google.com/maps, waze.com, revolut.me,
                // openstreetmap.org, opendatacommons.org, …): niciun http/https
                // nu se încarcă în WebView. Dacă vreodată o decizie ar depinde
                // de domeniu, comparația trebuie să fie exactă sau cu sufix
                // ".domeniu" (vezi hostIsOrSubdomain), niciodată un simplu
                // endsWith("google.com"), care ar accepta și "evilgoogle.com".
                if (isLegitimateWebUrl(uri)) {
                    openExternal(uri);
                }
                return true;
            case "geo":
                if (isValidGeoUri(uri)) {
                    openExternal(uri);
                }
                return true;
            default:
                // intent:, javascript:, data:, content:, file: spre alte căi,
                // about:, blob: și orice altceva: blocat, nu se deschide nimic.
                return true;
        }
    }

    /** Pagina locală a aplicației, cu eventual query/fragment (ex. #hartă). */
    private boolean isLocalPage(Uri uri) {
        if (uri == null || !"file".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        String host = uri.getHost();
        if (host != null && !host.isEmpty()) {
            return false;
        }
        // Calea trebuie să fie exact pagina noastră: fără "../", fără alte
        // fișiere din assets ca navigare (vendor/ sunt subresurse, nu pagini).
        return LOCAL_PAGE_PATH.equals(uri.getPath());
    }

    /**
     * Origin local de încredere pentru geolocație: pagina noastră file://
     * sau, defensiv, originul WebViewAssetLoader (dacă s-ar migra vreodată),
     * comparat exact.
     */
    private boolean isLocalOrigin(String origin) {
        if (origin == null) {
            return false;
        }
        Uri uri = Uri.parse(origin);
        String scheme = uri.getScheme() == null
                ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("file".equals(scheme)) {
            String host = uri.getHost();
            return host == null || host.isEmpty();
        }
        return "https".equals(scheme)
                && "appassets.androidplatform.net".equalsIgnoreCase(uri.getHost());
    }

    /**
     * Comparare corectă de domeniu: exact sau subdomeniu (sufix cu punct).
     * {@code hostIsOrSubdomain("www.google.com", "google.com")} e true,
     * {@code hostIsOrSubdomain("evilgoogle.com", "google.com")} e false.
     * Momentan nicio decizie de încărcare nu depinde de domeniu (tot
     * http/https merge extern); helperul există pentru decizii viitoare și
     * ca să nu se revină la endsWith simplu.
     */
    @SuppressWarnings("unused")
    private boolean hostIsOrSubdomain(String host, String domain) {
        if (host == null || domain == null) {
            return false;
        }
        String h = host.toLowerCase(Locale.ROOT);
        String d = domain.toLowerCase(Locale.ROOT);
        return h.equals(d) || h.endsWith("." + d);
    }

    /** http/https cu gazdă reală, fără userinfo înșelător și fără controale. */
    private boolean isLegitimateWebUrl(Uri uri) {
        String host = uri.getHost();
        if (host == null || host.isEmpty() || uri.getUserInfo() != null) {
            return false;
        }
        String raw = uri.toString();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c <= ' ' || c == 0x7f) {
                return false;
            }
        }
        return true;
    }

    /** geo: cu coordonate/query simplu; respinge extras de tip Intent. */
    private boolean isValidGeoUri(Uri uri) {
        // Fragmentul ar putea purta "#Intent;...;end": respins din start,
        // la fel și forma codificată a ';'/'#' în partea opacă.
        if (uri.getFragment() != null) {
            return false;
        }
        String part = uri.getSchemeSpecificPart();
        if (part == null || part.isEmpty()) {
            return false;
        }
        String lower = part.toLowerCase(Locale.ROOT);
        if (lower.contains(";") || lower.contains("#")
                || lower.contains("%3b") || lower.contains("%23")) {
            return false;
        }
        java.util.regex.Matcher m = GEO_PATTERN.matcher(part);
        if (!m.matches()) {
            return false;
        }
        // Cel puțin coordonate sau un query q=... trebuie să existe.
        boolean hasCoords = m.group(1) != null && m.group(2) != null;
        boolean hasQuery = part.contains("?q=") || part.contains("&q=");
        if (!hasCoords && !hasQuery) {
            return false;
        }
        if (hasCoords) {
            try {
                double lat = Double.parseDouble(m.group(1));
                double lon = Double.parseDouble(m.group(2));
                if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private void openExternal(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(intent);
        } catch (Exception ignored) {
            // Nicio aplicație nu poate deschide linkul; rămânem în pagină.
            // Nu încărcăm linkul în WebView ca rezervă.
        }
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION && pendingGeoCallback != null) {
            boolean granted = false;
            for (int r : grantResults) {
                if (r == PackageManager.PERMISSION_GRANTED) { granted = true; break; }
            }
            // Re-verificăm originul la acordare, nu doar la cerere.
            pendingGeoCallback.invoke(
                    pendingGeoOrigin, granted && isLocalOrigin(pendingGeoOrigin), false);
            pendingGeoCallback = null;
            pendingGeoOrigin = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
            // URL-ul curent, ca la restaurare să știm dacă starea e locală
            // înainte de a o restaura (vezi restoreOrLoadLocal).
            outState.putString(KEY_SAVED_URL, webView.getUrl());
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            WebBackForwardList list = webView.copyBackForwardList();
            int backIndex = list.getCurrentIndex() - 1;
            WebHistoryItem backItem = backIndex >= 0 ? list.getItemAtIndex(backIndex) : null;
            String backUrl = backItem == null ? null : backItem.getUrl();
            if (backUrl != null && isLocalPage(Uri.parse(backUrl))) {
                webView.goBack();
                return;
            }
            // Intrarea anterioară nu e pagina locală (istoric vechi): nu
            // navigăm la ea, revenim la pagina locală cu istoric curat.
            clearHistoryOnPageFinished = true;
            webView.loadUrl(LOCAL_PAGE_URL);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
