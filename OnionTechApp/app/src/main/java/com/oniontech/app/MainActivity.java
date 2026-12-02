package com.oniontech.app;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.progressindicator.LinearProgressIndicator;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "oniontech_prefs";
    private static final String KEY_ADMIN_UNLOCKED = "admin_unlocked";

    private View root;
    private View content;
    private WebView webView;
    private SwipeRefreshLayout swipe;
    private LinearProgressIndicator progress;
    private BottomNavigationView bottomNav;
    private View navDivider;
    private View offlineView;

    private volatile boolean pageReady = false;
    private boolean loadFailed = false;
    private boolean adminMode = false;
    private boolean imeVisible = false;
    private int navBarInset = 0;
    private int imeInset = 0;

    private long lastBackPress = 0;
    private int versionTaps = 0;

    private ValueCallback<Uri[]> fileCallback;
    private ActivityResultLauncher<Intent> fileChooserLauncher;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);

        // পেজ লোড না হওয়া পর্যন্ত (সর্বোচ্চ ৩.৫ সেকেন্ড) স্প্ল্যাশ স্ক্রিন থাকবে
        final long start = SystemClock.uptimeMillis();
        splash.setKeepOnScreenCondition(() ->
                !pageReady && SystemClock.uptimeMillis() - start < 3500);

        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        root = findViewById(R.id.root);
        content = findViewById(R.id.content);
        webView = findViewById(R.id.webview);
        swipe = findViewById(R.id.swipe);
        progress = findViewById(R.id.progress);
        bottomNav = findViewById(R.id.bottom_nav);
        navDivider = findViewById(R.id.nav_divider);
        offlineView = findViewById(R.id.offline);

        setupWindow();
        setupFileChooser();
        setupWebView();
        setupSwipe();
        setupBottomNav();
        setupOfflineView();
        setupBack();

        String startUrl = Config.BASE_URL;
        Uri deepLink = getIntent() != null ? getIntent().getData() : null;
        if (deepLink != null && isInternal(deepLink)) startUrl = deepLink.toString();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else if (isOnline()) {
            webView.loadUrl(startUrl);
        } else {
            showOffline();
        }
    }

    // ---------------------------------------------------------------- Window

    private void setupWindow() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(true);
        controller.setAppearanceLightNavigationBars(true);
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Build.VERSION.SDK_INT >= 27 ? Color.WHITE : Color.BLACK);
        }

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            navBarInset = bars.bottom;
            imeInset = ime.bottom;
            imeVisible = ime.bottom > 0;
            applyBottomLayout();
            return insets;
        });
    }

    /** কিবোর্ড খুললে বা এডমিন প্যানেলে গেলে বটম মেনু লুকানো হয় */
    private void applyBottomLayout() {
        boolean showNav = !imeVisible && !adminMode;
        bottomNav.setVisibility(showNav ? View.VISIBLE : View.GONE);
        navDivider.setVisibility(showNav ? View.VISIBLE : View.GONE);
        int bottomPad = imeVisible ? imeInset : (adminMode ? navBarInset : 0);
        content.setPadding(0, 0, 0, bottomPad);
    }

    // ---------------------------------------------------------------- WebView

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setUserAgentString(s.getUserAgentString() + " OnionTechApp/" + BuildConfig.VERSION_NAME);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                loadFailed = false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                swipe.setRefreshing(false);
                if (!loadFailed) hideOffline();
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    loadFailed = true;
                    showOffline();
                }
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                onUrlChanged(url);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progress.setVisibility(View.VISIBLE);
                    progress.setProgressCompat(newProgress, true);
                } else {
                    progress.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    fileChooserLauncher.launch(intent);
                    return true;
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    toast(getString(R.string.no_app_found));
                    return false;
                }
            }
        });

        // ডাউনলোড লিংক ব্রাউজারে খুলবে
        webView.setDownloadListener((url, ua, cd, mime, len) -> openExternal(Uri.parse(url)));
    }

    /** ছবি/ফাইল আপলোড (এডমিন প্যানেলে প্রোডাক্টের ছবি দেওয়ার জন্য দরকার) */
    private void setupFileChooser() {
        fileChooserLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (fileCallback == null) return;
                    Uri[] uris = null;
                    Intent data = result.getData();
                    if (result.getResultCode() == RESULT_OK && data != null) {
                        ClipData clip = data.getClipData();
                        if (clip != null && clip.getItemCount() > 0) {
                            uris = new Uri[clip.getItemCount()];
                            for (int i = 0; i < clip.getItemCount(); i++) {
                                uris[i] = clip.getItemAt(i).getUri();
                            }
                        } else if (data.getData() != null) {
                            uris = new Uri[]{data.getData()};
                        }
                    }
                    fileCallback.onReceiveValue(uris);
                    fileCallback = null;
                });
    }

    private boolean isInternal(Uri uri) {
        String host = uri.getHost();
        return host != null && host.equalsIgnoreCase(Config.HOST);
    }

    /** true = অ্যাপ নিজে হ্যান্ডেল করেছে (বাইরে খুলেছে) */
    private boolean handleUrl(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (scheme.equals("http") || scheme.equals("https")) {
            if (isInternal(uri)) return false;
            openExternal(uri);
            return true;
        }
        if (scheme.equals("intent")) {
            try {
                Intent intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                try {
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    String fallback = intent.getStringExtra("browser_fallback_url");
                    if (fallback != null) openExternal(Uri.parse(fallback));
                }
            } catch (Exception ignored) {
            }
            return true;
        }
        if (scheme.equals("tel")) {
            safeStart(new Intent(Intent.ACTION_DIAL, uri));
            return true;
        }
        openExternal(uri); // mailto:, whatsapp:, sms: ইত্যাদি
        return true;
    }

    private void onUrlChanged(String url) {
        if (url == null) return;
        Uri uri = Uri.parse(url);
        if (!isInternal(uri)) return;
        String path = uri.getPath() == null ? "/" : uri.getPath();

        boolean admin = path.startsWith(Config.ADMIN_PATH);
        if (admin && !isAdminUnlocked()) {
            prefs.edit().putBoolean(KEY_ADMIN_UNLOCKED, true).apply();
        }
        if (admin != adminMode) {
            adminMode = admin;
            applyBottomLayout();
        }

        int id;
        if (path.equals("/") || path.isEmpty()) id = R.id.nav_home;
        else if (path.startsWith(Config.PATH_SHOP) || path.startsWith("/product")) id = R.id.nav_shop;
        else if (path.startsWith(Config.PATH_CART) || path.startsWith("/checkout")) id = R.id.nav_cart;
        else if (path.startsWith(Config.PATH_TRACK)) id = R.id.nav_track;
        else id = R.id.nav_more;
        bottomNav.getMenu().findItem(id).setChecked(true);
    }

    /**
     * পেজ রিলোড না করে দ্রুত নেভিগেশন: সাইটের নিজের লিংকে ক্লিক করানো হয়।
     * লিংক না পেলে সাধারণভাবে পেজ লোড হয়।
     */
    private void navigateTo(String path) {
        String current = webView.getUrl();
        if (!pageReady || loadFailed || current == null || !isInternal(Uri.parse(current))) {
            loadPath(path);
            return;
        }
        String js = "(function(p){try{"
                + "var a=document.querySelector('a[href=\"'+p+'\"]')"
                + "||document.querySelector('a[href=\"'+location.origin+p+'\"]');"
                + "if(a){a.click();setTimeout(function(){window.scrollTo(0,0);},60);return 'ok';}"
                + "}catch(e){}return 'none';})('" + path.replace("'", "") + "')";
        webView.evaluateJavascript(js, result -> {
            if (result == null || !result.contains("ok")) loadPath(path);
        });
    }

    private void loadPath(String path) {
        if (!isOnline()) {
            showOffline();
            return;
        }
        webView.loadUrl(Config.BASE_URL + path);
    }

    // ---------------------------------------------------------------- UI pieces

    private void setupSwipe() {
        swipe.setColorSchemeResources(R.color.brand, R.color.accent);
        swipe.setProgressViewOffset(false, 0, dp(64));
        swipe.setOnChildScrollUpCallback((parent, child) -> webView.getScrollY() > 0);
        swipe.setOnRefreshListener(() -> {
            if (isOnline()) webView.reload();
            else {
                swipe.setRefreshing(false);
                showOffline();
            }
        });
    }

    private void setupBottomNav() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) navigateTo(Config.PATH_HOME);
            else if (id == R.id.nav_shop) navigateTo(Config.PATH_SHOP);
            else if (id == R.id.nav_cart) navigateTo(Config.PATH_CART);
            else if (id == R.id.nav_track) navigateTo(Config.PATH_TRACK);
            else if (id == R.id.nav_more) {
                showMoreSheet();
                return false; // "আরও" সিলেক্টেড দেখাবে না
            }
            return true;
        });
        bottomNav.setOnItemReselectedListener(item -> {
            if (item.getItemId() == R.id.nav_more) showMoreSheet();
            else webView.evaluateJavascript("window.scrollTo({top:0,behavior:'smooth'})", null);
        });
    }

    private void showMoreSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.sheet_more, null);
        sheet.setContentView(v);

        v.findViewById(R.id.row_advisor).setOnClickListener(x -> {
            sheet.dismiss();
            navigateTo(Config.PATH_ADVISOR);
        });
        v.findViewById(R.id.row_blog).setOnClickListener(x -> {
            sheet.dismiss();
            navigateTo(Config.PATH_BLOG);
        });
        v.findViewById(R.id.row_contact).setOnClickListener(x -> {
            sheet.dismiss();
            navigateTo(Config.PATH_CONTACT);
        });
        v.findViewById(R.id.row_call).setOnClickListener(x -> {
            sheet.dismiss();
            callShop();
        });
        v.findViewById(R.id.row_whatsapp).setOnClickListener(x -> {
            sheet.dismiss();
            openExternal(Uri.parse("https://wa.me/" + Config.WHATSAPP));
        });
        v.findViewById(R.id.row_email).setOnClickListener(x -> {
            sheet.dismiss();
            safeStart(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Config.EMAIL)));
        });
        v.findViewById(R.id.row_share).setOnClickListener(x -> {
            sheet.dismiss();
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text) + "\n" + Config.BASE_URL);
            safeStart(Intent.createChooser(share, getString(R.string.share_app)));
        });

        View adminRow = v.findViewById(R.id.row_admin);
        adminRow.setVisibility(isAdminUnlocked() ? View.VISIBLE : View.GONE);
        adminRow.setOnClickListener(x -> {
            sheet.dismiss();
            loadPath(Config.ADMIN_PATH);
        });

        TextView version = v.findViewById(R.id.version);
        version.setText(getString(R.string.version_label, BuildConfig.VERSION_NAME));
        versionTaps = 0;
        version.setOnClickListener(x -> {
            if (isAdminUnlocked()) return;
            versionTaps++;
            if (versionTaps >= Config.ADMIN_UNLOCK_TAPS) {
                prefs.edit().putBoolean(KEY_ADMIN_UNLOCKED, true).apply();
                adminRow.setVisibility(View.VISIBLE);
                toast(getString(R.string.admin_unlocked));
            }
        });

        sheet.show();
    }

    private void setupOfflineView() {
        offlineView.findViewById(R.id.btn_retry).setOnClickListener(x -> {
            if (!isOnline()) {
                toast(getString(R.string.still_offline));
                return;
            }
            hideOffline();
            String url = webView.getUrl();
            if (url == null || url.startsWith("about:")) webView.loadUrl(Config.BASE_URL);
            else webView.reload();
        });
        offlineView.findViewById(R.id.btn_call).setOnClickListener(x -> callShop());
    }

    private void showOffline() {
        pageReady = true; // স্প্ল্যাশ সরিয়ে দাও
        swipe.setRefreshing(false);
        progress.setVisibility(View.GONE);
        offlineView.setVisibility(View.VISIBLE);
    }

    private void hideOffline() {
        offlineView.setVisibility(View.GONE);
    }

    private void setupBack() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (offlineView.getVisibility() == View.VISIBLE && webView.canGoBack()) {
                    hideOffline();
                    webView.goBack();
                    return;
                }
                if (webView.canGoBack()) {
                    webView.goBack();
                    return;
                }
                long now = SystemClock.uptimeMillis();
                if (now - lastBackPress < 2000) {
                    finish();
                } else {
                    lastBackPress = now;
                    toast(getString(R.string.press_again_exit));
                }
            }
        });
    }

    // ---------------------------------------------------------------- Helpers

    private boolean isAdminUnlocked() {
        return prefs.getBoolean(KEY_ADMIN_UNLOCKED, false);
    }

    private void callShop() {
        safeStart(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Config.PHONE)));
    }

    private void openExternal(Uri uri) {
        safeStart(new Intent(Intent.ACTION_VIEW, uri));
    }

    private void safeStart(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.no_app_found));
        }
    }

    private boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- Lifecycle

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Uri data = intent.getData();
        if (data != null && isInternal(data)) webView.loadUrl(data.toString());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }

    @Override
    protected void onPause() {
        webView.onPause();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
