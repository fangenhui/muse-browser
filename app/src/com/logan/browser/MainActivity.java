package com.logan.browser;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.File;
import java.net.URLEncoder;
import java.util.*;

public class MainActivity extends Activity {
    SharedPreferences prefs;
    boolean night, desktop, incognito, fullscreen, showingHome = true, webEn = true;
    int overlayTab = -1;
    String engine = "百度";
    String lang = "zh";
    String t(String zh, String en) { return "en".equals(lang) ? en : zh; }
    List<WebView> tabs = new ArrayList<>();
    int cur = 0;
    FrameLayout root, content, webBox, overlayBox;
    TextView exitFsBtn;
    LinearLayout topBar, bottomBar;
    EditText addressBar;
    TextView titleView, tabCountView;
    IconView backView, fwdView;
    ProgressBar progress;
    ValueCallback<Uri[]> fileCallback;
    View videoView;
    WebChromeClient.CustomViewCallback videoCallback;
    static final int REQ_FILE = 41, REQ_EXPORT = 43, REQ_IMPORT = 44;
    static final String DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    int[] palette = {0xFF9B59B6,0xFF5DA9C4,0xFF48C9B0,0xFFEC7063,0xFFF5B041,0xFF5D6D7E,0xFF2E86C1,0xFF27AE60,0xFFD64570,0xFF7DCEA0};

    int bg() { return night ? Color.rgb(18,18,20) : Color.WHITE; }
    int fg() { return night ? Color.rgb(235,235,235) : Color.rgb(30,30,30); }
    int sub() { return night ? Color.rgb(160,160,160) : Color.rgb(120,120,120); }
    int pillBg() { return night ? Color.rgb(38,38,42) : Color.rgb(245,245,245); }
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 28)
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        prefs = getSharedPreferences("browser", MODE_PRIVATE);
        night = prefs.getBoolean("night", false);
        desktop = prefs.getBoolean("desktop", false);
        engine = prefs.getString("engine", "百度");
        lang = prefs.getString("lang", "zh");
        webEn = "en".equals(lang);
        tabs.add(makeWebView());
        buildUI();
        handleIntent(getIntent());
    }
    float swipeDownX, swipeDownY;
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (overlayTab >= 0 && !bmEdit) {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                swipeDownX = e.getX(); swipeDownY = e.getY();
            } else if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                float dx = e.getX() - swipeDownX, dy = e.getY() - swipeDownY;
                if (Math.abs(dx) > dp(80) && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                    int next = dx < 0 ? overlayTab + 1 : overlayTab - 1;
                    if (next >= 0 && next <= 2) {
                        bmSelected.clear();
                        showListPage(next);
                        return true;
                    }
                }
            }
        }
        return super.dispatchTouchEvent(e);
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); handleIntent(i); }
    void handleIntent(Intent i) {
        if (i != null && Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null) {
            loadUrl(i.getData().toString());
        }
    }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }

    WebView web() { return tabs.get(cur); }

    void buildUI() {
        getWindow().setStatusBarColor(bg());
        getWindow().setNavigationBarColor(bg());
        int vis = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!night) vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(vis);
        root = new FrameLayout(this);
        root.setBackgroundColor(bg());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(10), dp(14), dp(6));
        col.addView(topBar, new LinearLayout.LayoutParams(-1, -2));
        buildTopBar();

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100); progress.setVisibility(View.GONE);
        col.addView(progress, new LinearLayout.LayoutParams(-1, dp(2)));

        content = new FrameLayout(this);
        col.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        webBox = new FrameLayout(this);
        content.addView(webBox, new FrameLayout.LayoutParams(-1, -1));
        attachWeb();
        content.addView(buildHome(), new FrameLayout.LayoutParams(-1, -1));
        updateHomeVisibility();

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(6), dp(2), dp(6), dp(6));
        col.addView(bottomBar, new LinearLayout.LayoutParams(-1, -2));
        backView = bottomBtn("back", v -> goBack());
        fwdView = bottomBtn("forward", v -> { if (web().canGoForward()) web().goForward(); });
        bottomBtn("home", v -> showHome());
        FrameLayout tabBox = new FrameLayout(this);
        tabCountView = new TextView(this);
        tabCountView.setText(String.valueOf(tabs.size()));
        tabCountView.setTextSize(14); tabCountView.setTextColor(night ? Color.rgb(190,190,190) : Color.rgb(95,95,95));
        tabCountView.setGravity(Gravity.CENTER);
        GradientDrawable td = new GradientDrawable();
        td.setStroke(dp(2), night ? Color.rgb(190,190,190) : Color.rgb(95,95,95)); td.setCornerRadius(dp(6));
        tabCountView.setBackground(td);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(dp(22), dp(22));
        tlp.gravity = Gravity.CENTER;
        tabBox.addView(tabCountView, tlp);
        tabBox.setOnClickListener(v -> showTabs());
        bottomBar.addView(tabBox, new LinearLayout.LayoutParams(0, dp(34), 1));
        bottomBtn("menu", v -> showMenu());

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (topBar != null) topBar.setPadding(dp(14), dp(10) + insets.getSystemWindowInsetTop(), dp(14), dp(6));
            if (bottomBar != null) bottomBar.setPadding(dp(6), dp(2), dp(6), dp(6) + insets.getSystemWindowInsetBottom());
            if (overlayBox != null) overlayBox.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        exitFsBtn = new TextView(this);
        exitFsBtn.setText(t("退出全屏","Exit fullscreen"));
        exitFsBtn.setTextSize(13);
        exitFsBtn.setTextColor(Color.WHITE);
        exitFsBtn.setGravity(Gravity.CENTER);
        exitFsBtn.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable efd = new GradientDrawable();
        efd.setColor(Color.argb(140, 0, 0, 0));
        efd.setCornerRadius(dp(20));
        exitFsBtn.setBackground(efd);
        exitFsBtn.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        exitFsBtn.setOnClickListener(v -> { fullscreen = false; applyFullscreen(); });
        FrameLayout.LayoutParams efLp = new FrameLayout.LayoutParams(-2, -2);
        efLp.gravity = Gravity.BOTTOM | Gravity.END;
        efLp.setMargins(0, 0, dp(16), dp(28));
        root.addView(exitFsBtn, efLp);
        overlayBox = new FrameLayout(this);
        overlayBox.setVisibility(View.GONE);
        root.addView(overlayBox, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.requestApplyInsets();
        if (fullscreen) applyFullscreen();
        refreshNav();
    }

    IconView bottomBtn(String type, View.OnClickListener l) {
        FrameLayout box = new FrameLayout(this);
        IconView t = new IconView(this, type, fg());
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(22), dp(22));
        ilp.gravity = Gravity.CENTER;
        box.addView(t, ilp);
        box.setOnClickListener(l);
        bottomBar.addView(box, new LinearLayout.LayoutParams(0, dp(34), 1));
        return t;
    }

    void buildTopBar() {
        topBar.removeAllViews();
        if (showingHome) {
            IconView search = new IconView(this, "search", fg());
            topBar.addView(search, new LinearLayout.LayoutParams(dp(24), dp(24)));
            titleView = new TextView(this);
            titleView.setText(incognito ? t("主页 · 隐身","Home · Incognito") : t("主页","Home"));
            titleView.setTextSize(19); titleView.setTextColor(fg());
            titleView.setPadding(dp(10), 0, 0, 0);
            topBar.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        } else {
            addressBar = new EditText(this);
            addressBar.setSingleLine(true);
            addressBar.setTextSize(14); addressBar.setTextColor(fg());
            addressBar.setHintTextColor(sub());
            addressBar.setHint(t("搜索或输入网址","Search or enter URL"));
            addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
            addressBar.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(pillBg()); gd.setCornerRadius(dp(22));
            addressBar.setBackground(gd);
            addressBar.setPadding(dp(16), dp(8), dp(16), dp(8));
            addressBar.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            String u = web().getUrl();
            String ttl = web().getTitle();
            if (ttl != null && !ttl.isEmpty()) addressBar.setText(ttl);
            else if (u != null && !u.equals("about:blank")) addressBar.setText(u);
            addressBar.setOnEditorActionListener((v, actionId, ev) -> {
                loadInput(addressBar.getText().toString()); return true;
            });
            addressBar.setOnFocusChangeListener((v, has) -> {
                if (has) {
                    String cu = web().getUrl();
                    if (cu != null && !cu.equals("about:blank")) addressBar.setText(cu);
                    addressBar.selectAll();
                } else {
                    String ttl2 = web().getTitle();
                    if (ttl2 != null && !ttl2.isEmpty()) addressBar.setText(ttl2);
                }
            });
            topBar.addView(addressBar, new LinearLayout.LayoutParams(0, -2, 1));
            IconView reload = new IconView(this, "reload", night ? Color.rgb(170,170,170) : Color.rgb(150,150,150));
            reload.setPadding(dp(8), dp(8), dp(2), dp(8));
            reload.setOnClickListener(v -> web().reload());
            LinearLayout.LayoutParams reloadLp = new LinearLayout.LayoutParams(dp(30), dp(30));
            reloadLp.leftMargin = dp(6);
            topBar.addView(reload, reloadLp);
        }
    }

    View buildHome() {
        ScrollView sv = new ScrollView(this);
        sv.setTag("home");
        sv.setBackgroundColor(bg());
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(18), dp(30), dp(18), dp(20));
        sv.addView(col);
        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(-1, dp(70)));
        LogoView logo = new LogoView(this);
        logo.setOnClickListener(v -> showListPage(0));
        col.addView(logo, new LinearLayout.LayoutParams(dp(110), dp(80)));
        EditText box = new EditText(this);
        box.setSingleLine(true); box.setTextSize(16); box.setTextColor(fg());
        box.setHintTextColor(sub());
        box.setHint(t("搜索或输入网址","Search or enter URL"));
        box.setImeOptions(EditorInfo.IME_ACTION_GO);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(night ? Color.rgb(30,30,34) : Color.WHITE); gd.setStroke(dp(1), night ? Color.rgb(70,70,76) : Color.rgb(226,228,232));
        gd.setCornerRadius(dp(28));
        box.setBackground(gd);
        box.setPadding(dp(22), dp(15), dp(22), dp(15));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(34); blp.bottomMargin = dp(26);
        col.addView(box, blp);
        box.setOnEditorActionListener((v, a, e) -> { loadInput(box.getText().toString()); return true; });
        col.addView(buildShortcutGrid());
        return sv;
    }

    View buildShortcutGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        JSONArray arr = shortcuts();
        int total = arr.length() + 1;
        for (int r = 0; r * 5 < total; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 5; c++) {
                int idx = r * 5 + c;
                if (idx < arr.length()) {
                    JSONObject o = arr.optJSONObject(idx);
                    row.addView(shortcutTile(o.optString("name"), o.optString("url"), idx),
                            new LinearLayout.LayoutParams(0, -2, 1));
                } else if (idx == arr.length()) {
                    row.addView(addTile(), new LinearLayout.LayoutParams(0, -2, 1));
                } else {
                    row.addView(new View(this), new LinearLayout.LayoutParams(0, -2, 1));
                }
            }
            grid.addView(row);
        }
        return grid;
    }

    View shortcutTile(String name, String url, int idx) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(2), dp(10), dp(2), dp(10));
        TextView circle = new TextView(this);
        String ini = name.trim().isEmpty() ? "?" : name.trim().substring(0, 1);
        circle.setText(ini); circle.setTextColor(Color.WHITE); circle.setTextSize(20);
        circle.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(palette[Math.abs(name.hashCode()) % palette.length]);
        circle.setBackground(gd);
        tile.addView(circle, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView label = new TextView(this);
        label.setText(name); label.setTextSize(12); label.setTextColor(fg());
        label.setSingleLine(true); label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.topMargin = dp(6);
        tile.addView(label, llp);
        tile.setOnClickListener(v -> loadUrl(url));
        tile.setOnLongClickListener(v -> { editShortcut(idx); return true; });
        return tile;
    }

    View addTile() {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(2), dp(10), dp(2), dp(10));
        TextView circle = new TextView(this);
        circle.setText("+"); circle.setTextColor(sub()); circle.setTextSize(20);
        circle.setGravity(Gravity.CENTER);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL); gd.setColor(pillBg());
        circle.setBackground(gd);
        tile.addView(circle, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView label = new TextView(this);
        label.setText(t("添加","Add")); label.setTextSize(12); label.setTextColor(sub());
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
        llp.topMargin = dp(6);
        tile.addView(label, llp);
        tile.setOnClickListener(v -> editShortcut(-1));
        return tile;
    }

    class LogoView extends View {
        LogoView(Context c) { super(c); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(w * 0.145f);
            // M with rainbow gradient
            p.setStrokeWidth(w * 0.16f);
            p.setShader(new LinearGradient(0, 0, w, h,
                new int[]{Color.rgb(230,30,30), Color.rgb(245,130,0), Color.rgb(245,190,0),
                          Color.rgb(40,180,90), Color.rgb(30,100,220), Color.rgb(140,60,200)},
                null, Shader.TileMode.CLAMP));
            canvas.drawLine(w*.14f, h*.88f, w*.14f, h*.14f, p);
            Path mid = new Path();
            mid.moveTo(w*.14f, h*.14f); mid.lineTo(w*.50f, h*.62f); mid.lineTo(w*.86f, h*.14f);
            canvas.drawPath(mid, p);
            canvas.drawLine(w*.86f, h*.14f, w*.86f, h*.88f, p);
        }
    }

    void attachWeb() {
        webBox.removeAllViews();
        WebView w = web();
        if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w);
        webBox.addView(w, new FrameLayout.LayoutParams(-1, -1));
    }
    void updateHomeVisibility() {
        for (int i = 0; i < content.getChildCount(); i++) {
            View v = content.getChildAt(i);
            if ("home".equals(v.getTag())) v.setVisibility(showingHome ? View.VISIBLE : View.GONE);
        }
        webBox.setVisibility(showingHome ? View.GONE : View.VISIBLE);
    }
    void showHome() { showingHome = true; buildTopBar(); updateHomeVisibility(); refreshNav(); }
    void showWeb() { showingHome = false; buildTopBar(); updateHomeVisibility(); refreshNav(); }
    void applyFullscreen() {
        if (topBar != null) topBar.setVisibility(fullscreen ? View.GONE : View.VISIBLE);
        if (bottomBar != null) bottomBar.setVisibility(fullscreen ? View.GONE : View.VISIBLE);
        if (exitFsBtn != null) exitFsBtn.setVisibility(fullscreen ? View.VISIBLE : View.GONE);
        View decor = getWindow().getDecorView();
        if (fullscreen) {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            toast(t("已全屏，边缘上滑或按返回退出","Fullscreen. Swipe from edge or press Back to exit"));
        } else {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | (night ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        }
    }
    void refreshNav() {
        if (tabCountView != null) tabCountView.setText(String.valueOf(tabs.size()));
        if (backView != null) backView.setColor(web().canGoBack() || !showingHome ? fg() : sub());
        if (fwdView != null) fwdView.setColor(web().canGoForward() ? fg() : sub());
    }
    void goBack() {
        if (videoView != null) { if (videoCallback != null) videoCallback.onCustomViewHidden(); return; }
        if (fullscreen) { fullscreen = false; applyFullscreen(); return; }
        if (overlayBox.getVisibility() == View.VISIBLE) { closeOverlay(); return; }
        if (!showingHome && web().canGoBack()) web().goBack();
        else if (!showingHome) showHome();
        else finish();
    }
    @Override public void onBackPressed() { goBack(); }

    WebView makeWebView() {
        WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        if (desktop) { s.setUserAgentString(DESKTOP_UA); }
        else if (webEn) { String ua = s.getUserAgentString(); if (ua != null) s.setUserAgentString(ua.replace("zh-CN","en-US").replace("zh_CN","en_US")); }
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("about:") || u.startsWith("data:") || u.startsWith("blob:")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                catch (Exception e) { toast(t("打不开这个链接","Cannot open this link")); }
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap fav) { spoofLang(view); }
            @Override public void onPageFinished(WebView view, String url) {
                spoofLang(view);
                if (view == web() && !showingHome) {
                    if (addressBar != null && !addressBar.hasFocus()) {
                        String ttl = view.getTitle();
                        addressBar.setText(ttl != null && !ttl.isEmpty() ? ttl : url);
                    }
                    refreshNav();
                }
                if (!incognito && url != null && url.startsWith("http")) {
                    addRecord("history", view.getTitle(), url);
                }
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
                new StyledBuilder(MainActivity.this)
                    .setTitle(t("证书有问题","Certificate problem"))
                    .setMessage(t("这个站点的证书不受信任（自签证书常见）。继续打开吗？","This site's certificate is not trusted (common with self-signed certs). Continue?"))
                    .setPositiveButton(t("继续","Continue"), (d, i) -> handler.proceed())
                    .setNegativeButton(t("取消","Cancel"), (d, i) -> handler.cancel())
                    .show();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int p) {
                if (view != web() || progress == null) return;
                progress.setProgress(p);
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                fileCallback = cb;
                try { startActivityForResult(params.createIntent(), REQ_FILE); }
                catch (Exception e) { fileCallback = null; return false; }
                return true;
            }
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                if (videoView != null) { cb.onCustomViewHidden(); return; }
                videoView = view; videoCallback = cb;
                view.setBackgroundColor(Color.BLACK);
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
            @Override public void onHideCustomView() {
                if (videoView == null) return;
                root.removeView(videoView);
                videoView = null; videoCallback = null;
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                applyFullscreen();
            }
            @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new StyledBuilder(MainActivity.this).setMessage(message)
                    .setPositiveButton(t("好","OK"), (d, i) -> result.confirm())
                    .setOnCancelListener(d -> result.cancel()).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new StyledBuilder(MainActivity.this).setMessage(message)
                    .setPositiveButton(t("好","OK"), (d, i) -> result.confirm())
                    .setNegativeButton(t("取消","Cancel"), (d, i) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel()).show();
                return true;
            }
        });
        w.setDownloadListener((url, ua, cd, mime, len) -> startDownload(url, ua, cd, mime));
        return w;
    }

    void startDownload(String url, String ua, String cd, String mime) {
        String name = null;
        if (cd != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("filename\\*?=(?:UTF-8''|\")?([^\";]+)").matcher(cd);
            if (m.find()) { try { name = java.net.URLDecoder.decode(m.group(1).trim(), "UTF-8"); } catch (Exception e) { name = m.group(1).trim(); } }
        }
        if (name == null || name.isEmpty()) {
            String path = Uri.parse(url).getLastPathSegment();
            if (path != null && path.contains(".")) { try { name = java.net.URLDecoder.decode(path, "UTF-8"); } catch (Exception e) { name = path; } }
        }
        if (name == null || name.isEmpty()) name = URLUtil.guessFileName(url, cd, mime);
        JSONArray a = readArr("downloads");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && url.equals(o.optString("url"))
                    && "downloading".equals(o.optString("status"))) {
                toast(t("正在下载，不要重复点", "Already downloading"));
                return;
            }
        }
        final String guessedName = name;
        EditText nameEt = new EditText(this);
        nameEt.setText(name); nameEt.setSingleLine(true);
        nameEt.setSelection(0, name.contains(".") ? name.lastIndexOf('.') : name.length());
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        TextView hint = new TextView(this);
        hint.setText(t("文件名可修改，确认下载吗？", "Edit the file name if needed. Download?"));
        hint.setTextColor(sub()); hint.setTextSize(14);
        form.addView(hint); form.addView(nameEt);
        new StyledBuilder(this).setTitle(t("下载文件", "Download file")).setView(form)
            .setPositiveButton(t("下载", "Download"), (d, w) -> {
                String fn = nameEt.getText().toString().trim();
                if (fn.isEmpty()) fn = guessedName;
                beginDownload(url, ua, fn, mime);
            })
            .setNegativeButton(t("取消", "Cancel"), null).show();
    }
    void beginDownload(String url, String ua, String name, String mime) {
        JSONArray a = readArr("downloads");
        java.util.Set<String> used = new java.util.HashSet<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) used.add(o.optString("title"));
        }
        if (used.contains(name)) {
            String base = name, ext = "";
            int dot = name.lastIndexOf('.');
            if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
            int n = 1;
            while (used.contains(base + "(" + n + ")" + ext)) n++;
            name = base + "(" + n + ")" + ext;
        }
        final long id = System.currentTimeMillis();
        try {
            JSONObject rec = new JSONObject();
            rec.put("id", id); rec.put("title", name); rec.put("url", url);
            rec.put("time", id); rec.put("status", "downloading"); rec.put("progress", 0);
            JSONArray out = new JSONArray(); out.put(rec);
            for (int i = 0; i < a.length() && out.length() < 200; i++) out.put(a.optJSONObject(i));
            writeArr("downloads", out);
        } catch (Exception ignored) {}
        toast(t("开始下载：", "Downloading: ") + name);
        final String finalName = name;
        new Thread(() -> doDownload(id, url, ua, finalName, mime)).start();
    }
    void updateDownload(long id, String status, int progress, String uri) { updateDownload(id, status, progress, uri, -1, -1); }
    void updateDownload(long id, String status, int progress, String uri, long size, long speed) {
        JSONArray a = readArr("downloads");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("id") == id) {
                try {
                    if (status != null) o.put("status", status);
                    o.put("progress", progress);
                    if (uri != null) o.put("uri", uri);
                    if (size >= 0) o.put("size", size);
                    if (speed >= 0) o.put("speed", speed);
                } catch (Exception ignored) {}
            }
        }
        writeArr("downloads", a);
    }
    void doDownload(long id, String url, String ua, String name, String mime) {
        java.io.OutputStream out = null;
        Uri destUri = null;
        try {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(20000); conn.setReadTimeout(60000);
            if (ua != null) conn.setRequestProperty("User-Agent", ua);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) conn.setRequestProperty("Cookie", cookie);
            conn.connect();
            int total = conn.getContentLength();
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                if (mime != null) cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                cv.put(MediaStore.Downloads.IS_PENDING, 1);
                destUri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                out = getContentResolver().openOutputStream(destUri);
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                File f = new File(dir, name);
                destUri = Uri.fromFile(f);
                out = new java.io.FileOutputStream(f);
            }
            java.io.InputStream in = conn.getInputStream();
            byte[] buf = new byte[16384];
            long done = 0; int n; int lastPct = -1;
            long lastTime = System.currentTimeMillis(), lastBytes = 0;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n); done += n;
                long now = System.currentTimeMillis();
                if (now - lastTime >= 500) {
                    long speed = (done - lastBytes) * 1000 / Math.max(1, now - lastTime);
                    int pct = total > 0 ? (int) (done * 100 / total) : 0;
                    updateDownload(id, null, pct, null, total > 0 ? total : done, speed);
                    lastTime = now; lastBytes = done; lastPct = pct;
                }
            }
            final long finalSize = done;
            in.close(); out.close(); out = null;
            if (Build.VERSION.SDK_INT >= 29 && destUri != null) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(destUri, cv, null, null);
            }
            updateDownload(id, "done", 100, destUri == null ? "" : destUri.toString(), finalSize, 0);
            runOnUiThread(() -> toast(t("下载完成：", "Downloaded: ") + name));
        } catch (Exception e) {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
            updateDownload(id, "failed", 0, null);
            runOnUiThread(() -> toast(t("下载失败：", "Download failed: ") + name));
        }
    }
    void confirmDeleteDownload(JSONObject o, Runnable after) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(4));
        TextView msg = new TextView(this);
        msg.setText(t("删除这条下载记录吗？", "Delete this downloaded task?"));
        msg.setTextSize(17); msg.setTextColor(fg());
        form.addView(msg);
        CheckBox cb = new CheckBox(this);
        cb.setText(t("同时删除已下载的文件", "Including the downloaded file"));
        cb.setTextSize(16); cb.setTextColor(sub());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = dp(36);
        form.addView(cb, clp);
        new StyledBuilder(this).setTitle(t("删除", "Delete")).setView(form)
            .setPositiveButton("OK", (d, w) -> {
                if (cb.isChecked()) {
                    String uri = o.optString("uri");
                    if (!uri.isEmpty()) {
                        try { getContentResolver().delete(Uri.parse(uri), null, null); } catch (Exception ignored) {}
                    }
                }
                removeDownloadRecord(o); after.run();
                toast(t("已删除", "Deleted"));
            })
            .setNegativeButton(t("取消", "Cancel"), null).show();
    }
    void removeDownloadRecord(JSONObject o) {
        JSONArray a = readArr("downloads"); JSONArray out = new JSONArray();
        boolean removed = false;
        for (int j = 0; j < a.length(); j++) {
            JSONObject x = a.optJSONObject(j);
            if (x == null) continue;
            boolean same = o.optLong("id") != 0
                    ? x.optLong("id") == o.optLong("id")
                    : o.optString("url").equals(x.optString("url"))
                      && o.optString("title").equals(x.optString("title"));
            if (same && !removed) { removed = true; continue; }
            out.put(x);
        }
        writeArr("downloads", out);
    }
    void renameDownload(JSONObject o, Runnable after) {
        EditText et = new EditText(this);
        et.setText(o.optString("title")); et.setSingleLine(true);
        String cur = o.optString("title");
        et.setSelection(0, cur.contains(".") ? cur.lastIndexOf('.') : cur.length());
        new StyledBuilder(this).setTitle(t("修改名称", "Rename")).setView(et)
            .setPositiveButton(t("保存", "Save"), (d, w) -> {
                String fn = et.getText().toString().trim();
                if (fn.isEmpty()) return;
                JSONArray a = readArr("downloads");
                for (int j = 0; j < a.length(); j++) {
                    JSONObject x = a.optJSONObject(j);
                    if (x != null && x.optLong("id") == o.optLong("id")
                            && o.optString("url").equals(x.optString("url"))) {
                        try { x.put("title", fn); } catch (Exception ignored) {}
                    }
                }
                writeArr("downloads", a);
                String uri = o.optString("uri");
                if (!uri.isEmpty() && uri.startsWith("content://")) {
                    try {
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.Downloads.DISPLAY_NAME, fn);
                        getContentResolver().update(Uri.parse(uri), cv, null, null);
                    } catch (Exception ignored) {}
                }
                toast(t("已改名", "Renamed"));
                after.run();
            })
            .setNegativeButton(t("取消", "Cancel"), null).show();
    }
    String fmtSize(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(java.util.Locale.US, "%.2f GB", b / 1073741824.0);
    }
    String downloadStatus(JSONObject o) {
        String st = o.optString("status");
        if ("downloading".equals(st)) {
            String sp = fmtSize(o.optLong("speed")) + "/s";
            long sz = o.optLong("size");
            return t("下载中 ","Downloading ") + o.optInt("progress") + "% · " + sp
                    + (sz > 0 ? " · " + fmtSize(sz) : "");
        }
        if ("done".equals(st)) {
            long tm = o.optLong("time");
            if (tm > 0) {
                String when = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(tm));
                long sz = o.optLong("size");
                return sz > 0 ? when + " · " + fmtSize(sz) : when;
            }
            return t("已完成","Done");
        }
        if ("failed".equals(st)) return t("下载失败 · 点按重试","Failed · tap to retry");
        return o.optString("url");
    }
    void openDownload(JSONObject o) {
        String uri = o.optString("uri");
        if (uri.isEmpty()) { toast(t("文件不在了", "File missing")); return; }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(uri), getContentResolver().getType(Uri.parse(uri)));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            toast(t("打不开这个文件，已在系统下载目录", "Cannot open; saved in Downloads"));
        }
    }

    String normalize(String input) {
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) return null;
        if (q.startsWith("http://") || q.startsWith("https://") || q.startsWith("about:")) return q;
        boolean looksUrl = !q.contains(" ") && (q.contains(".") || q.startsWith("localhost"));
        if (!looksUrl) {
            try {
                String enc = URLEncoder.encode(q, "UTF-8");
                if (engine.equals("Google")) return "https://www.google.com/search?q=" + enc;
                if (engine.equals("Bing")) return "https://www.bing.com/search?q=" + enc;
                return "https://www.baidu.com/s?wd=" + enc;
            } catch (Exception e) { return "https://www.baidu.com"; }
        }
        String host = q.split("/")[0];
        boolean localish = host.matches(".*:\\d+") || host.startsWith("192.168.") || host.startsWith("10.")
                || host.startsWith("172.") || host.contains("localhost") || host.endsWith(".local");
        return (localish ? "http://" : "https://") + q;
    }
    void loadInput(String input) {
        String u = normalize(input);
        if (u != null) loadUrl(u);
    }
    void spoofLang(WebView v) {
        if (!webEn) return;
        v.evaluateJavascript("try{Object.defineProperty(navigator,'language',{get:function(){return 'en-US'}});Object.defineProperty(navigator,'languages',{get:function(){return ['en-US','en']}});}catch(e){}", null);
    }
    void loadUrl(String url) {
        showWeb();
        if (webEn) { java.util.Map<String,String> h = new java.util.HashMap<>(); h.put("Accept-Language", "en-US,en;q=0.9"); web().loadUrl(url, h); }
        else web().loadUrl(url);
        if (addressBar != null) addressBar.setText(url);
    }

    // ---------- storage ----------
    JSONArray readArr(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    void writeArr(String key, JSONArray a) { prefs.edit().putString(key, a.toString()).apply(); }
    void addRecord(String key, String title, String url) {
        if (url == null) return;
        JSONArray a = readArr(key);
        JSONArray out = new JSONArray();
        try {
            JSONObject o = new JSONObject();
            o.put("title", title == null || title.isEmpty() ? url : title);
            o.put("url", url); o.put("time", System.currentTimeMillis());
            out.put(o);
            for (int i = 0; i < a.length() && out.length() < 200; i++) {
                JSONObject x = a.optJSONObject(i);
                if (x != null && !url.equals(x.optString("url"))) out.put(x);
            }
        } catch (Exception ignored) {}
        writeArr(key, out);
    }
    JSONArray shortcuts() {
        return readArr("shortcuts");
    }
    void editShortcut(int idx) {
        if (idx < 0) {
            new StyledBuilder(this).setTitle(t("添加快捷方式","Add shortcut"))
                .setItems(new String[]{t("从书签选择","Pick from bookmarks"), t("手动输入","Manual entry")}, (d, i) -> {
                    if (i == 0) pickBookmarkShortcut();
                    else editShortcutForm(-1);
                }).show();
            return;
        }
        editShortcutForm(idx);
    }
    void offerHomeShortcut(String title, String url) {
        JSONArray a = shortcuts();
        for (int j = 0; j < a.length(); j++) {
            JSONObject x = a.optJSONObject(j);
            if (x != null && url.equals(x.optString("url"))) return;
        }
        new StyledBuilder(this)
            .setTitle(t("同时添加到首页快捷方式？","Also add to home shortcuts?"))
            .setPositiveButton(t("添加","Add"), (d, i) -> {
                try {
                    JSONObject sc = new JSONObject();
                    sc.put("name", title == null || title.isEmpty() ? url : title);
                    sc.put("url", url);
                    a.put(sc);
                } catch (Exception ignored) {}
                writeArr("shortcuts", a);
                buildUI();
                toast(t("已添加到首页","Added to home"));
            })
            .setNegativeButton(t("不用","No thanks"), null)
            .show();
    }
    void pickBookmarkShortcut() {
        JSONArray bm = readArr("bookmarks");
        if (bm.length() == 0) { toast(t(t("书签里还没有，先添加书签","No bookmarks yet"), "No bookmarks yet")); return; }
        overlayTab = -1;
        overlayBox.removeAllViews();
        overlayBox.setVisibility(View.VISIBLE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(bg());
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(12), dp(14), dp(8));
        IconView back = new IconView(this, "arrowleft", fg());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        backLp.rightMargin = dp(16);
        back.setOnClickListener(v -> closeOverlay());
        head.addView(back, backLp);
        TextView title = new TextView(this);
        title.setText(t(t("从书签选择","Pick from bookmarks"), "Pick from bookmarks"));
        title.setTextSize(19); title.setTextColor(fg());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView count = new TextView(this);
        count.setText(bm.length() + t(t(" 条",""), ""));
        count.setTextSize(14); count.setTextColor(sub());
        head.addView(count);
        page.addView(head);
        EditText search = new EditText(this);
        search.setHint(t(t("搜索书签","Search bookmarks"), "Search bookmarks"));
        search.setSingleLine(true);
        search.setTextSize(15); search.setTextColor(fg()); search.setHintTextColor(sub());
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(pillBg()); gd.setCornerRadius(dp(24));
        search.setBackground(gd);
        search.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(dp(14), dp(4), dp(14), dp(8));
        page.addView(search, slp);
        ScrollView scroll = new ScrollView(this);
        LinearLayout rowsBox = new LinearLayout(this);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        rowsBox.setPadding(dp(12), dp(2), dp(12), dp(16));
        scroll.addView(rowsBox);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        overlayBox.addView(page, new FrameLayout.LayoutParams(-1, -1));
        Runnable render = () -> {
            rowsBox.removeAllViews();
            String q = search.getText().toString().toLowerCase();
            JSONArray shortcutsArr = shortcuts();
            java.util.Set<String> onHome = new java.util.HashSet<>();
            for (int j = 0; j < shortcutsArr.length(); j++) {
                JSONObject x = shortcutsArr.optJSONObject(j);
                if (x != null) onHome.add(x.optString("url"));
            }
            int shown = 0;
            for (int i = 0; i < bm.length(); i++) {
                JSONObject o = bm.optJSONObject(i);
                if (o == null) continue;
                String bmTitle = o.optString("title");
                String url = o.optString("url");
                String folder = o.optString("folder");
                if (!q.isEmpty() && !(bmTitle + url + folder).toLowerCase().contains(q)) continue;
                shown++;
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(dp(16), dp(13), dp(16), dp(13));
                GradientDrawable cd = new GradientDrawable();
                cd.setColor(pillBg());
                cd.setCornerRadius(dp(16));
                card.setBackground(cd);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
                clp.setMargins(0, dp(4), 0, dp(4));
                card.setLayoutParams(clp);
                IconView star = new IconView(this, "star", fg());
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
                ilp.rightMargin = dp(16);
                card.addView(star, ilp);
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView tv = new TextView(this);
                tv.setText(bmTitle); tv.setTextSize(16); tv.setTextColor(fg());
                tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(tv);
                TextView sv = new TextView(this);
                sv.setText((folder.isEmpty() ? "" : folder + "  ·  ") + url.replaceFirst("^https?://", ""));
                sv.setTextSize(13); sv.setTextColor(sub());
                sv.setSingleLine(true); sv.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(sv);
                card.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
                TextView badge = new TextView(this);
                boolean already = onHome.contains(url);
                badge.setText(already ? t(t("已在首页","On home"), "On home") : "+");
                badge.setTextSize(already ? 13 : 22);
                badge.setTextColor(already ? sub() : Color.rgb(25, 90, 200));
                badge.setPadding(dp(10), 0, 0, 0);
                card.addView(badge);
                card.setOnClickListener(v -> {
                    if (already) { toast(t(t("首页已经有这个了","Already on home"), "Already on home")); return; }
                    JSONArray a = shortcuts();
                    try {
                        JSONObject sc = new JSONObject();
                        sc.put("name", bmTitle);
                        sc.put("url", url);
                        a.put(sc);
                    } catch (Exception ignored) {}
                    writeArr("shortcuts", a);
                    closeOverlay();
                    buildUI();
                    toast(t(t("已添加到首页","Added to home"), "Added to home"));
                });
                rowsBox.addView(card);
            }
            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(t(t("没搜到","No results"), "No results"));
                empty.setTextColor(sub()); empty.setTextSize(15);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(40), 0, dp(40));
                rowsBox.addView(empty);
            }
        };
        render.run();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { render.run(); }
            public void afterTextChanged(Editable s) {}
        });
    }
    void editShortcutForm(int idx) {
        JSONArray a = shortcuts();
        JSONObject curObj = idx >= 0 ? a.optJSONObject(idx) : null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);
        EditText nameEt = new EditText(this); nameEt.setHint(t("名称","Name"));
        EditText urlEt = new EditText(this); urlEt.setHint(t("网址，如 example.com","URL, e.g. example.com"));
        if (curObj != null) { nameEt.setText(curObj.optString("name")); urlEt.setText(curObj.optString("url")); }
        form.addView(nameEt); form.addView(urlEt);
        AlertDialog.Builder b = new StyledBuilder(this)
            .setTitle(idx >= 0 ? t("编辑快捷方式","Edit shortcut") : t("添加快捷方式","Add shortcut"))
            .setView(form)
            .setPositiveButton(t("保存","Save"), (d, i) -> {
                String name = nameEt.getText().toString().trim();
                String url = normalize(urlEt.getText().toString());
                if (name.isEmpty() || url == null) { toast(t("名称和网址都要填","Name and URL required")); return; }
                try {
                    JSONObject o = new JSONObject(); o.put("name", name); o.put("url", url);
                    if (idx >= 0) a.put(idx, o); else a.put(o);
                } catch (Exception ignored) {}
                writeArr("shortcuts", a);
                buildUI();
            })
            .setNegativeButton(t("取消","Cancel"), null);
        if (idx >= 0) b.setNeutralButton(t("删除","Delete"), (d, i) -> {
            a.remove(idx); writeArr("shortcuts", a); buildUI();
        });
        b.show();
    }

    class StyledBuilder extends AlertDialog.Builder {
        StyledBuilder(Context c) { super(c); }
        @Override public AlertDialog show() {
            AlertDialog d = super.show();
            styleDialog(d);
            return d;
        }
    }
    void styleDialog(AlertDialog d) {
        try {
            android.view.Window win = d.getWindow();
            if (win != null) {
                GradientDrawable gd = new GradientDrawable();
                gd.setColor(bg());
                gd.setCornerRadius(dp(24));
                win.setBackgroundDrawable(gd);
                android.view.WindowManager.LayoutParams lp = win.getAttributes();
                lp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
                lp.dimAmount = 0.45f;
                win.setAttributes(lp);
                win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            }
            TextView title = d.findViewById(getResources().getIdentifier("alertTitle", "id", "android"));
            if (title != null) { title.setTextColor(fg()); title.setTextSize(19); }
            TextView msg = d.findViewById(android.R.id.message);
            if (msg != null) { msg.setTextColor(fg()); msg.setTextSize(16); }
            ListView list = d.getListView();
            if (list != null) {
                list.setDivider(new android.graphics.drawable.ColorDrawable(
                    night ? Color.rgb(45,45,50) : Color.rgb(238,238,238)));
                list.setDividerHeight(1);
                list.setPadding(dp(6), dp(4), dp(6), dp(10));
                if (list.getAdapter() != null) {
                    List<String> items = new ArrayList<>();
                    for (int i = 0; i < list.getAdapter().getCount(); i++)
                        items.add(String.valueOf(list.getAdapter().getItem(i)));
                    list.setAdapter(new ArrayAdapter<String>(this, 0, items) {
                        @Override public View getView(int pos, View convert, ViewGroup parent) {
                            TextView tv = new TextView(MainActivity.this);
                            tv.setText(items.get(pos));
                            tv.setTextSize(16);
                            tv.setTextColor(fg());
                            tv.setPadding(dp(18), dp(15), dp(18), dp(15));
                            return tv;
                        }
                    });
                }
            }
            for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
                Button btn = d.getButton(which);
                if (btn != null) {
                    btn.setTextColor(Color.rgb(25, 90, 200));
                    btn.setTextSize(16);
                }
            }
        } catch (Exception ignored) {}
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---------- menu ----------
    void showMenu() { overlayTab = -1;
        overlayBox.removeAllViews();
        overlayBox.setVisibility(View.VISIBLE);
        View dim = new View(this);
        dim.setBackgroundColor(Color.argb(90, 0, 0, 0));
        dim.setOnClickListener(v -> closeOverlay());
        overlayBox.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bg());
        gd.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
        sheet.setBackground(gd);
        sheet.setPadding(dp(10), dp(18), dp(10), dp(14));
        String[][] items = {
            {"sun", night ? t("日间模式","Day") : t("夜间模式","Night")},{"star",t("书签","Bookmarks")},{"clock",t("历史","History")},{"download",t("下载","Downloads")},{"incognito",t("隐身","Incognito")},
            {"fullscreen", fullscreen ? t("退出全屏","Exit FS") : t("全屏","Fullscreen")},{"starplus",t("添加书签","Add BM")},{"monitor",t("电脑模式","Desktop")},{"toolbox",t("工具箱","Toolbox")},{"gear",t("设置","Settings")}};
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 5; c++) {
                String[] it = items[r * 5 + c];
                row.addView(menuItem(it[0], it[1]), new LinearLayout.LayoutParams(0, -2, 1));
            }
            sheet.addView(row);
        }
        FrameLayout collapseBox = new FrameLayout(this);
        IconView collapse = new IconView(this, "chevdown", sub());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(24), dp(24));
        clp.gravity = Gravity.CENTER;
        collapseBox.addView(collapse, clp);
        collapseBox.setPadding(0, dp(8), 0, 0);
        collapseBox.setOnClickListener(v -> closeOverlay());
        sheet.addView(collapseBox);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.BOTTOM;
        overlayBox.addView(sheet, lp);
    }
    View menuItem(String icon, String label) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(dp(2), dp(10), dp(2), dp(10));
        boolean active = ((label.equals("夜间模式") || label.equals("Night")) && night) || ((label.equals("电脑模式") || label.equals("Desktop")) && desktop)
                || ((label.equals("隐身") || label.equals("Incognito")) && incognito);
        IconView ic = new IconView(this, icon, active ? Color.rgb(25, 90, 200) : fg());
        item.addView(ic, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView lb = new TextView(this);
        lb.setText(label); lb.setTextSize(12);
        lb.setTextColor(active ? Color.rgb(25, 90, 200) : fg());
        lb.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(4);
        item.addView(lb, lp);
        item.setOnClickListener(v -> menuAction(label));
        return item;
    }
    void menuAction(String label) {
        switch (label) {
            case "夜间模式":
            case "Night":
            case "日间模式":
            case "Day":
                night = !night; prefs.edit().putBoolean("night", night).apply();
                closeOverlay(); buildUI(); break;
            case "书签":
            case "Bookmarks": showListPage(0); break;
            case "历史":
            case "History": showListPage(1); break;
            case "下载":
            case "Downloads": showListPage(2); break;
            case "隐身":
            case "Incognito":
                incognito = !incognito;
                if (!incognito) CookieManager.getInstance().removeSessionCookies(null);
                closeOverlay(); buildUI();
                toast(incognito ? t("隐身模式：不记历史","Incognito: history off") : t("已退出隐身","Incognito off"));
                break;
            case "全屏":
            case "Fullscreen":
            case "退出全屏":
            case "Exit FS":
                closeOverlay();
                fullscreen = !fullscreen;
                applyFullscreen();
                break;
            case "添加书签":
            case "Add BM": {
                closeOverlay();
                String u = web().getUrl();
                if (u == null || u.equals("about:blank")) toast(t("先打开一个网页","Open a web page first"));
                else pickFolder(t("添加到书签","Add bookmark"), folder -> {
                    JSONArray bm = readArr("bookmarks");
                    for (int j = 0; j < bm.length(); j++) {
                        JSONObject o = bm.optJSONObject(j);
                        if (o != null && u.equals(o.optString("url"))) {
                            try { o.put("folder", folder); } catch (Exception ignored) {}
                            writeArr("bookmarks", bm); toast(t("已移动到","Moved to ") + (folder.isEmpty() ? t("根目录","Root") : folder));
                            offerHomeShortcut(web().getTitle(), u); return;
                        }
                    }
                    try {
                        JSONObject o = new JSONObject();
                        o.put("title", web().getTitle() == null ? u : web().getTitle());
                        o.put("url", u); o.put("folder", folder);
                        o.put("time", System.currentTimeMillis());
                        JSONArray out = new JSONArray(); out.put(o);
                        for (int j = 0; j < bm.length(); j++) out.put(bm.optJSONObject(j));
                        writeArr("bookmarks", out);
                    } catch (Exception ignored) {}
                    toast(t("已添加书签","Bookmark added") + (folder.isEmpty() ? "" : t("到 "," to ") + folder));
                    offerHomeShortcut(web().getTitle(), u);
                });
                break;
            }
            case "电脑模式":
            case "Desktop":
                desktop = !desktop; prefs.edit().putBoolean("desktop", desktop).apply();
                for (WebView w : tabs) {
                    w.getSettings().setUserAgentString(desktop ? DESKTOP_UA : null);
                }
                closeOverlay();
                if (!showingHome) web().reload();
                toast(desktop ? t("电脑模式开","Desktop mode on") : t("电脑模式关","Desktop mode off"));
                break;
            case "工具箱":
            case "Toolbox": showToolbox(); break;
            case "设置":
            case "Settings": showSettings(); break;
        }
    }
    void shareCurrent() {
        String u = web().getUrl();
        if (u == null || u.equals("about:blank")) { toast(t("先打开一个网页","Open a web page first")); return; }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, (web().getTitle() == null ? "" : web().getTitle() + "\n") + u);
        startActivity(Intent.createChooser(i, t("分享","Share")));
    }
    void showToolbox() {
        String[] opts = {t("复制链接","Copy link"), t("用其他浏览器打开","Open in other browser"), t("页面查找","Find in page"), t("清除缓存","Clear cache"), t("清除 Cookie","Clear cookies")};
        new StyledBuilder(this).setTitle(t("工具箱","Toolbox")).setItems(opts, (d, i) -> {
            closeOverlay();
            String u = web().getUrl();
            if (i == 0) {
                if (u == null) { toast(t("没有链接","No link")); return; }
android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("url", u));
                toast(t("链接已复制","Link copied"));
            } else if (i == 1) {
                if (u == null) { toast(t("没有链接","No link")); return; }
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                catch (Exception e) { toast(t("打不开","Cannot open")); }
            } else if (i == 2) {
                EditText et = new EditText(this); et.setHint(t("要找的文字","Text to find"));
                new StyledBuilder(this).setTitle(t("页面查找","Find in page")).setView(et)
                    .setPositiveButton(t("找","Find"), (dd, ii) -> web().findAllAsync(et.getText().toString()))
                    .setNegativeButton(t("取消","Cancel"), null).show();
            } else if (i == 3) {
                for (WebView w : tabs) w.clearCache(true);
                toast(t("缓存已清除","Cache cleared"));
            } else if (i == 4) {
                showClearCookieDialog();
            }
        }).show();
    }

    void showClearCookieDialog() {
        new StyledBuilder(this).setTitle(t("清除 Cookie","Clear cookies"))
            .setItems(new String[]{t("清除全部 Cookie","Clear all cookies"), t("选择单个网站清除","Clear one site")}, (d, i) -> {
                if (i == 0) {
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    toast(t("全部 Cookie 已清除","All cookies cleared"));
                } else pickCookieSite();
            }).show();
    }
    String hostOf(String url) {
        try {
            String h = Uri.parse(url).getHost();
            return h == null ? "" : h;
        } catch (Exception e) { return ""; }
    }
    void pickCookieSite() {
        String curHost = hostOf(web().getUrl() == null ? "" : web().getUrl());
        List<String> labels = new ArrayList<>();
        if (!curHost.isEmpty()) labels.add(curHost + t("（当前网站）"," (current site)"));
        // only recent history sites, newest first — not the whole bookmark library
        java.util.Set<String> seen = new java.util.HashSet<>();
        if (!curHost.isEmpty()) seen.add(curHost);
        JSONArray hist = readArr("history");
        for (int i = 0; i < hist.length() && labels.size() < 16; i++) {
            JSONObject o = hist.optJSONObject(i);
            if (o == null) continue;
            String h = hostOf(o.optString("url"));
            if (h.isEmpty() || seen.contains(h)) continue;
            seen.add(h);
            labels.add(h);
        }
        labels.add(t("手动输入域名","Enter domain"));
        new StyledBuilder(this).setTitle(t("选择要清除 Cookie 的网站","Pick a site to clear cookies"))
            .setItems(labels.toArray(new String[0]), (d, i) -> {
                if (i == labels.size() - 1) {
                    EditText et = new EditText(this);
                    et.setHint(t("如 example.com","e.g. example.com"));
                    new StyledBuilder(this).setTitle(t("输入域名","Enter domain")).setView(et)
                        .setPositiveButton(t("清除","Clear"), (dd, ii) -> {
                            String h = et.getText().toString().trim()
                                .replaceFirst("^https?://", "").split("/")[0].split(":")[0];
                            if (h.isEmpty()) { toast(t("域名不能为空","Domain cannot be empty")); return; }
                            clearCookiesForHost(h);
                        }).setNegativeButton(t("取消","Cancel"), null).show();
                } else {
                    clearCookiesForHost(labels.get(i).replace(t("（当前网站）"," (current site)"), ""));
                }
            }).show();
    }
    void clearCookiesForHost(String host) {
        CookieManager cm = CookieManager.getInstance();
        // host variants: itself, www. toggle, parent domain
        java.util.LinkedHashSet<String> hosts = new java.util.LinkedHashSet<>();
        hosts.add(host);
        if (host.startsWith("www.")) hosts.add(host.substring(4));
        else hosts.add("www." + host);
        String[] parts = host.split("\\.");
        if (parts.length > 2) {
            String parent = parts[parts.length - 2] + "." + parts[parts.length - 1];
            hosts.add(parent);
            hosts.add("www." + parent);
        }
        // paths this host is known to use (path-scoped cookies hide from the root URL)
        java.util.LinkedHashSet<String> paths = new java.util.LinkedHashSet<>();
        paths.add("/");
        List<String> knownUrls = new ArrayList<>();
        if (web().getUrl() != null) knownUrls.add(web().getUrl());
        for (String key : new String[]{"history", "bookmarks"}) {
            JSONArray a = readArr(key);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) knownUrls.add(o.optString("url"));
            }
        }
        for (String u : knownUrls) {
            if (!hosts.contains(hostOf(u))) continue;
            try {
                String path = Uri.parse(u).getPath();
                if (path != null && !path.isEmpty()) {
                    paths.add(path);
                    int slash = path.lastIndexOf('/');
                    while (slash > 0) {
                        paths.add(path.substring(0, slash + 1));
                        slash = path.lastIndexOf('/', slash - 1);
                    }
                }
            } catch (Exception ignored) {}
        }
        // collect cookie names from every host/path combination
        java.util.Set<String> names = new java.util.HashSet<>();
        for (String h : hosts) {
            for (String scheme : new String[]{"https://", "http://"}) {
                for (String path : paths) {
                    String cookies = cm.getCookie(scheme + h + path);
                    if (cookies == null) continue;
                    for (String part : cookies.split(";")) {
                        String name = part.trim().split("=")[0].trim();
                        if (!name.isEmpty()) names.add(name);
                    }
                }
            }
        }
        if (names.isEmpty()) { toast(host + t(" 没有 Cookie"," has no cookies")); return; }
        // expire each cookie under every domain/path variant it could have been set with
        for (String name : names) {
            for (String h : hosts) {
                for (String scheme : new String[]{"https://", "http://"}) {
                    String base = scheme + h;
                    for (String path : paths) {
                        String exp = name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=" + path;
                        cm.setCookie(base, exp);
                        cm.setCookie(base, exp + "; Domain=" + h);
                        cm.setCookie(base, exp + "; Domain=." + h);
                    }
                }
            }
        }
        cm.flush();
        // verify
        java.util.Set<String> left = new java.util.HashSet<>();
        for (String h : hosts) {
            for (String scheme : new String[]{"https://", "http://"}) {
                for (String path : paths) {
                    String cookies = cm.getCookie(scheme + h + path);
                    if (cookies == null) continue;
                    for (String part : cookies.split(";")) {
                        String name = part.trim().split("=")[0].trim();
                        if (!name.isEmpty()) left.add(name);
                    }
                }
            }
        }
        if (left.isEmpty()) toast(t("已清除 ","Cleared ") + host + t(" 的 Cookie（"," cookies (") + names.size() + t(" 个）",")"));
        else toast(host + t(" 还剩 "," still has ") + left.size() + t(" 个 Cookie 没清掉，刷新页面再试"," cookies left, refresh and retry"));
    }

    void showSettings() {
        String[] opts = {t("搜索引擎：","Search engine: ") + engine, t("备份书签","Export bookmarks"), t("导入书签","Import bookmarks"), t("清除历史记录","Clear history"), t("清除缓存","Clear cache"), t("清除 Cookie","Clear cookies"), t("语言：中文","Language: English")};
        new StyledBuilder(this).setTitle(t("设置","Settings")).setItems(opts, (d, i) -> {
            closeOverlay();
            if (i == 0) {
                String[] engines = {"百度", "Google", "Bing"};
                new StyledBuilder(this).setTitle(t("搜索引擎","Search engine")).setItems(engines, (dd, ii) -> {
                    engine = engines[ii]; prefs.edit().putString("engine", engine).apply();
                    toast("搜索引擎：" + engine);
                }).show();
            } else if (i == 1) {
                startExport();
            } else if (i == 2) {
                startImport();
            } else if (i == 3) {
                writeArr("history", new JSONArray()); toast(t("历史已清除","History cleared"));
            } else if (i == 4) {
                for (WebView w : tabs) w.clearCache(true); toast(t("缓存已清除","Cache cleared"));
            } else if (i == 5) {
                showClearCookieDialog();
            } else if (i == 6) {
                new StyledBuilder(this).setTitle(t("语言","Language"))
                    .setItems(new String[]{"中文", "English"}, (dd, ii) -> {
                        lang = ii == 1 ? "en" : "zh";
                        webEn = ii == 1;
                        prefs.edit().putString("lang", lang).apply();
                        for (WebView w : tabs) { String ua = w.getSettings().getUserAgentString(); if (ua != null && !desktop) w.getSettings().setUserAgentString(webEn ? ua.replace("zh-CN","en-US").replace("zh_CN","en_US") : ua.replace("en-US","zh-CN").replace("en_US","zh_CN")); }
                        buildUI();
                        toast(ii == 1 ? "Language: English" : "语言：中文");
                    }).show();
            }
        }).show();
    }

    // ---------- bookmarks / history / downloads ----------
    void closeOverlay() { overlayTab = -1; overlayBox.setVisibility(View.GONE); overlayBox.removeAllViews(); overlayBox.setBackgroundColor(Color.TRANSPARENT); overlayBox.setOnClickListener(null); }

    // ---------- bookmarks page (folders, drag sort, multi-select delete) ----------
    boolean bmEdit = false;
    java.util.Set<String> bmSelected = new java.util.HashSet<>();
    List<JSONObject> bmRows = new ArrayList<>();
    String bmQuery = "";
    int bmSavedScroll = -1;

    void addTabSwipe(View v, int tab) {
        final float[] down = new float[2];
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                down[0] = e.getX(); down[1] = e.getY();
            } else if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                float dx = e.getX() - down[0], dy = e.getY() - down[1];
                if (Math.abs(dx) > dp(70) && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                    int next = dx < 0 ? tab + 1 : tab - 1;
                    if (next >= 0 && next <= 2) { bmEdit = false; bmSelected.clear(); showListPage(next); }
                    return true;
                }
            }
            return false;
        });
    }
    void showBookmarksPage() { overlayTab = 0;
        overlayBox.removeAllViews();
        overlayBox.setVisibility(View.VISIBLE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(bg());
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(12), dp(14), dp(8));
        IconView back = new IconView(this, "arrowleft", fg());
        back.setPadding(0, dp(8), dp(18), dp(8));
        back.setOnClickListener(v -> { bmEdit = false; bmSelected.clear(); closeOverlay(); });
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        backLp.rightMargin = dp(16);
        head.addView(back, backLp);
        String[] names = {t("书签","Bookmarks"), t("历史","History"), t("下载","Downloads")};
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(this);
            t.setText(names[i]); t.setTextSize(18);
            t.setTextColor(i == 0 ? fg() : sub());
            if (i == 0) t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(0, 0, dp(22), 0);
            final int ti = i;
            t.setOnClickListener(v -> { if (ti != 0) { bmEdit = false; bmSelected.clear(); showListPage(ti); } });
            head.addView(t);
        }
        page.addView(head);
        EditText search = new EditText(this);
        search.setHint(t("搜索","Search")); search.setSingleLine(true);
        search.setText(bmQuery);
        search.setTextSize(15); search.setTextColor(fg()); search.setHintTextColor(sub());
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(pillBg()); gd.setCornerRadius(dp(24));
        search.setBackground(gd);
        search.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(dp(14), dp(4), dp(14), dp(8));
        page.addView(search, slp);
        ScrollView scroll = new ScrollView(this);
        LinearLayout rowsBox = new LinearLayout(this);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rowsBox);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        addTabSwipe(scroll, 0);
        // bottom bar
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(dp(18), dp(10), dp(18), dp(20));
        TextView leftBtn = new TextView(this);
        leftBtn.setTextSize(17); leftBtn.setTextColor(fg());
        foot.addView(leftBtn, new LinearLayout.LayoutParams(0, -2, 1));
        TextView midBtn = new TextView(this);
        midBtn.setTextSize(17); midBtn.setTextColor(Color.rgb(220, 40, 40));
        midBtn.setGravity(Gravity.CENTER);
        foot.addView(midBtn, new LinearLayout.LayoutParams(0, -2, 1));
        TextView rightBtn = new TextView(this);
        rightBtn.setTextSize(17); rightBtn.setTextColor(fg());
        rightBtn.setGravity(Gravity.END);
        foot.addView(rightBtn, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(foot);
        overlayBox.addView(page, new FrameLayout.LayoutParams(-1, -1));

        final Runnable[] renderBox = new Runnable[1];
        Runnable render = () -> {
            // build rows
            bmRows = new ArrayList<>();
            JSONArray a = readArr("bookmarks");
            String q = bmQuery.toLowerCase();
            try {
                if (q.isEmpty()) {
                    if (!bmFolder.isEmpty()) {
                        JSONObject up = new JSONObject();
                        up.put("_type", "up"); up.put("title", ".."); up.put("url", bmFolder);
                        bmRows.add(up);
                    }
                    List<String> folders = new ArrayList<>();
                    for (String f : allFolders()) if (parentFolder(f).equals(bmFolder)) folders.add(f);
                    JSONArray order = readArr("folder_order");
                    folders.sort((x, y) -> {
                        int ix = indexOfStr(order, x), iy = indexOfStr(order, y);
                        if (ix < 0) ix = 9999; if (iy < 0) iy = 9999;
                        return ix != iy ? ix - iy : x.compareTo(y);
                    });
                    for (String f : folders) {
                        JSONObject fo = new JSONObject();
                        fo.put("_type", "folder"); fo.put("title", folderName(f)); fo.put("url", f);
                        int cnt = 0;
                        for (int i = 0; i < a.length(); i++) {
                            JSONObject o = a.optJSONObject(i);
                            if (o != null && (f.equals(o.optString("folder")) || o.optString("folder").startsWith(f + "/"))) cnt++;
                        }
                        fo.put("count", cnt);
                        bmRows.add(fo);
                    }
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject o = a.optJSONObject(i);
                        if (o != null && bmFolder.equals(o.optString("folder"))) bmRows.add(o);
                    }
                } else {
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject o = a.optJSONObject(i);
                        if (o != null && (o.optString("title") + o.optString("url") + o.optString("folder")).toLowerCase().contains(q)) bmRows.add(o);
                    }
                }
            } catch (Exception ignored) {}
            rowsBox.removeAllViews();
            for (JSONObject o : bmRows) rowsBox.addView(bookmarkRow(o, rowsBox, renderBox));
            if (bmRows.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText(q.isEmpty() ? t("这里还没有书签","No bookmarks here") : t("没搜到","No results"));
                empty.setTextColor(sub()); empty.setTextSize(15);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(40), 0, dp(40));
                rowsBox.addView(empty);
            }
            // bottom bar state
            if (!bmEdit) {
                leftBtn.setText(t("更多","More")); midBtn.setText(""); rightBtn.setText(t("编辑","Edit"));
                leftBtn.setOnClickListener(v -> new StyledBuilder(this)
                    .setItems(new String[]{t("新建文件夹","New folder"), t("备份书签（HTML）","Export bookmarks (HTML)"), t("导入书签","Import bookmarks")}, (d, i) -> {
                        if (i == 0) createFolderDialog(() -> renderBox[0].run());
                        else if (i == 1) startExport();
                        else startImport();
                    }).show());
                midBtn.setOnClickListener(null);
                rightBtn.setOnClickListener(v -> { bmEdit = true; bmSelected.clear(); renderBox[0].run(); });
            } else {
                int selectable = 0;
                for (JSONObject o : bmRows) if (!o.optString("_type").equals("up")) selectable++;
                boolean allSelected = selectable > 0 && bmSelected.size() >= selectable;
                leftBtn.setText(allSelected ? t("取消全选","Deselect") : t("全选","Select all"));
                midBtn.setText(t("删除","Delete") + (bmSelected.isEmpty() ? "" : " (" + bmSelected.size() + ")"));
                rightBtn.setText(t("完成","Done"));
                leftBtn.setOnClickListener(v -> {
                    if (allSelected) bmSelected.clear();
                    else for (JSONObject o : bmRows) if (!o.optString("_type").equals("up")) bmSelected.add(rowKey(o));
                    renderBox[0].run();
                });
                midBtn.setOnClickListener(v -> {
                    if (bmSelected.isEmpty()) { toast(t("先勾选要删除的","Select items first")); return; }
                    new StyledBuilder(this)
                        .setTitle(t("删除选中的 ","Delete ") + bmSelected.size() + t(" 项？"," items?"))
                        .setMessage(t("选中的文件夹会连同里面的书签一起删除。","Selected folders will be deleted with their bookmarks."))
                        .setPositiveButton(t("删除","Delete"), (d, i) -> {
                            deleteSelectedBookmarks();
                            bmSelected.clear();
                            renderBox[0].run();
                            toast(t("已删除","Deleted"));
                        }).setNegativeButton(t("取消","Cancel"), null).show();
                });
                rightBtn.setOnClickListener(v -> { bmEdit = false; bmSelected.clear(); renderBox[0].run(); });
            }
        };
        renderBox[0] = render;
        render.run();
        if (bmSavedScroll >= 0) {
            final int sy = bmSavedScroll;
            bmSavedScroll = -1;
            scroll.post(() -> scroll.scrollTo(0, sy));
        }
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { bmQuery = s.toString(); render.run(); }
            public void afterTextChanged(Editable s) {}
        });
    }
    int indexOfStr(JSONArray a, String v) {
        for (int i = 0; i < a.length(); i++) if (v.equals(a.optString(i))) return i;
        return -1;
    }
    String rowKey(JSONObject o) {
        return o.optString("_type").equals("folder") ? "folder:" + o.optString("url") : "bm:" + o.optString("url");
    }
    void deleteSelectedBookmarks() {
        java.util.Set<String> delUrls = new java.util.HashSet<>();
        List<String> delFolders = new ArrayList<>();
        for (String k : bmSelected) {
            if (k.startsWith("folder:")) delFolders.add(k.substring(7));
            else if (k.startsWith("bm:")) delUrls.add(k.substring(3));
        }
        JSONArray bm = readArr("bookmarks"); JSONArray out = new JSONArray();
        for (int i = 0; i < bm.length(); i++) {
            JSONObject o = bm.optJSONObject(i);
            if (o == null || delUrls.contains(o.optString("url"))) continue;
            boolean inDeleted = false;
            for (String f : delFolders) {
                String of = o.optString("folder");
                if (of.equals(f) || of.startsWith(f + "/")) inDeleted = true;
            }
            if (!inDeleted) out.put(o);
        }
        writeArr("bookmarks", out);
        JSONArray fs = readArr("folders"); JSONArray fout = new JSONArray();
        for (int i = 0; i < fs.length(); i++) {
            String f = fs.optString(i);
            boolean gone = false;
            for (String df : delFolders) if (f.equals(df) || f.startsWith(df + "/")) gone = true;
            if (!gone) fout.put(f);
        }
        writeArr("folders", fout);
    }
    void persistBookmarkOrder() {
        // folder order
        JSONArray order = new JSONArray();
        List<JSONObject> orderedBms = new ArrayList<>();
        for (JSONObject o : bmRows) {
            if (o.optString("_type").equals("folder")) order.put(o.optString("url"));
            else if (!o.optString("_type").equals("up")) orderedBms.add(o);
        }
        JSONArray oldOrder = readArr("folder_order");
        for (int i = 0; i < oldOrder.length(); i++) {
            String f = oldOrder.optString(i);
            if (indexOfStr(order, f) < 0) order.put(f);
        }
        writeArr("folder_order", order);
        // rewrite this folder's bookmarks in dragged order, other folders untouched
        if (!bmQuery.isEmpty()) return;
        JSONArray all = readArr("bookmarks");
        java.util.Queue<JSONObject> queue = new java.util.ArrayDeque<>(orderedBms);
        JSONArray out = new JSONArray();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            if (bmFolder.equals(o.optString("folder")) && !queue.isEmpty()) out.put(queue.poll());
            else out.put(o);
        }
        writeArr("bookmarks", out);
    }
    void editBookmarkDialog(JSONObject o) {
        String oldUrl = o.optString("url");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);
        EditText nameEt = new EditText(this);
        nameEt.setHint(t("名称","Name")); nameEt.setText(o.optString("title"));
        EditText urlEt = new EditText(this);
        urlEt.setHint(t("网址","URL")); urlEt.setText(oldUrl);
        form.addView(nameEt); form.addView(urlEt);
        new StyledBuilder(this).setTitle(t("编辑书签","Edit bookmark")).setView(form)
            .setPositiveButton(t("保存","Save"), (d, i) -> {
                String name = nameEt.getText().toString().trim();
                String url = normalize(urlEt.getText().toString());
                if (name.isEmpty() || url == null) { toast(t("名称和网址都要填","Name and URL required")); return; }
                JSONArray bm = readArr("bookmarks");
                for (int j = 0; j < bm.length(); j++) {
                    JSONObject x = bm.optJSONObject(j);
                    if (x != null && oldUrl.equals(x.optString("url"))) {
                        try { x.put("title", name); x.put("url", url); } catch (Exception ignored) {}
                    }
                }
                writeArr("bookmarks", bm);
                showBookmarksPage();
                toast(t("已保存","Saved"));
            })
            .setNegativeButton(t("取消","Cancel"), null).show();
    }
    View bookmarkRow(JSONObject o, LinearLayout rowsBox, Runnable[] renderBox) {
        String type = o.optString("_type");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(13), dp(14), dp(13));
        row.setTag(o);
        if (bmEdit && !type.equals("up")) {
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setChecked(bmSelected.contains(rowKey(o)));
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) bmSelected.add(rowKey(o)); else bmSelected.remove(rowKey(o));
                renderBox[0].run();
            });
            LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(dp(40), dp(40));
            row.addView(cb, cblp);
        }
        IconView icon = new IconView(this, type.equals("folder") || type.equals("up") ? "folder" : "star", fg());
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
        ilp.rightMargin = dp(18);
        row.addView(icon, ilp);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(o.optString("title")); title.setTextSize(15); title.setTextColor(fg());
        title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(title);
        TextView subT = new TextView(this);
        subT.setText(type.equals("folder") ? o.optInt("count") + t(" 项"," items")
                : type.equals("up") ? t("上一级","Up")
                : o.optString("url").replaceFirst("^https?://", ""));
        subT.setTextSize(12); subT.setTextColor(sub());
        subT.setSingleLine(true); subT.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(subT);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        if (bmEdit && !type.equals("up") && bmQuery.isEmpty()) {
            TextView handle = new TextView(this);
            handle.setText("≡"); handle.setTextSize(24); handle.setTextColor(sub());
            handle.setGravity(Gravity.CENTER);
            handle.setPadding(dp(14), dp(6), dp(6), dp(6));
            handle.setOnTouchListener(new View.OnTouchListener() {
                float startY; int startIndex; int targetIndex;
                @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                    switch (e.getAction()) {
                        case android.view.MotionEvent.ACTION_DOWN:
                            startY = e.getRawY();
                            startIndex = rowsBox.indexOfChild(row);
                            targetIndex = startIndex;
                            row.setBackgroundColor(pillBg());
                            row.setElevation(dp(6));
                            android.view.ViewParent parent = v.getParent();
                            while (parent != null) {
                                parent.requestDisallowInterceptTouchEvent(true);
                                parent = parent.getParent();
                            }
                            return true;
                        case android.view.MotionEvent.ACTION_MOVE: {
                            int h = row.getHeight();
                            if (h <= 0) return true;
                            float dy = e.getRawY() - startY;
                            row.setTranslationY(dy);
                            int min = (!bmRows.isEmpty() && bmRows.get(0).optString("_type").equals("up")) ? 1 : 0;
                            targetIndex = Math.max(min, Math.min(rowsBox.getChildCount() - 1,
                                    startIndex + Math.round(dy / h)));
                            return true;
                        }
                        case android.view.MotionEvent.ACTION_UP:
                        case android.view.MotionEvent.ACTION_CANCEL:
                            row.setTranslationY(0);
                            row.setElevation(0);
                            row.setBackgroundColor(Color.TRANSPARENT);
                            android.view.ViewParent parent2 = v.getParent();
                            while (parent2 != null) {
                                parent2.requestDisallowInterceptTouchEvent(false);
                                parent2 = parent2.getParent();
                            }
                            if (targetIndex != startIndex
                                    && startIndex >= 0 && startIndex < bmRows.size()
                                    && targetIndex >= 0 && targetIndex < bmRows.size()) {
                                JSONObject moved = bmRows.remove(startIndex);
                                bmRows.add(targetIndex, moved);
                                persistBookmarkOrder();
                                android.view.ViewParent sp = rowsBox.getParent();
                                if (sp instanceof ScrollView) bmSavedScroll = ((ScrollView) sp).getScrollY();
                                row.post(() -> showBookmarksPage());
                            }
                            return true;
                    }
                    return false;
                }
            });
            row.addView(handle);
        }
        row.setOnClickListener(v -> {
            if (bmEdit) {
                if (type.equals("up")) return;
                String k = rowKey(o);
                if (bmSelected.contains(k)) bmSelected.remove(k); else bmSelected.add(k);
                renderBox[0].run();
            } else if (type.equals("folder")) { bmFolder = o.optString("url"); bmQuery = ""; showBookmarksPage(); }
            else if (type.equals("up")) { bmFolder = parentFolder(bmFolder); showBookmarksPage(); }
            else { closeOverlay(); loadUrl(o.optString("url")); }
        });
        row.setOnLongClickListener(v -> {
            if (bmEdit || type.equals("up")) return true;
            if (type.equals("folder")) {
                String path = o.optString("url");
                new StyledBuilder(this).setTitle(path)
                    .setItems(new String[]{t("打开","Open"), t("重命名","Rename"), t("删除文件夹（书签移到根目录）","Delete folder (bookmarks to root)"), t("删除文件夹和里面书签","Delete folder and bookmarks")}, (d, i) -> {
                        if (i == 0) { bmFolder = path; showBookmarksPage(); }
                        else if (i == 1) renameFolderDialog(path, () -> showBookmarksPage());
                        else if (i == 2) deleteFolder(path, false, () -> showBookmarksPage());
                        else deleteFolder(path, true, () -> showBookmarksPage());
                    }).show();
            } else {
                String url = o.optString("url");
                new StyledBuilder(this).setTitle(o.optString("title"))
                    .setItems(new String[]{t("编辑","Edit"), t("删除","Delete"), t("复制链接","Copy link"), t("移动到文件夹","Move to folder")}, (d, i) -> {
                        if (i == 0) {
                            editBookmarkDialog(o);
                        } else if (i == 1) {
                            JSONArray a2 = readArr("bookmarks"); JSONArray out = new JSONArray();
                            for (int j = 0; j < a2.length(); j++) {
                                JSONObject x = a2.optJSONObject(j);
                                if (x != null && !url.equals(x.optString("url"))) out.put(x);
                            }
                            writeArr("bookmarks", out); showBookmarksPage();
                        } else if (i == 2) {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(ClipData.newPlainText("url", url));
                            toast(t("链接已复制","Link copied"));
                        } else {
                            pickFolder(t("移动到文件夹","Move to folder"), folder -> {
                                JSONArray bm = readArr("bookmarks");
                                for (int j = 0; j < bm.length(); j++) {
                                    JSONObject x = bm.optJSONObject(j);
                                    if (x != null && url.equals(x.optString("url"))) {
                                        try { x.put("folder", folder); } catch (Exception ignored) {}
                                    }
                                }
                                writeArr("bookmarks", bm); showBookmarksPage();
                                toast(t("已移动到","Moved to ") + (folder.isEmpty() ? t("根目录","Root") : folder));
                            });
                        }
                    }).show();
            }
            return true;
        });
        return row;
    }

    void showListPage(int tab) {
        if (tab == 0) { showBookmarksPage(); return; }
        overlayTab = tab;
        overlayBox.removeAllViews();
        overlayBox.setVisibility(View.VISIBLE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(bg());
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(12), dp(14), dp(8));
        IconView back = new IconView(this, "arrowleft", fg());
        back.setPadding(0, dp(8), dp(18), dp(8));
        back.setOnClickListener(v -> closeOverlay());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        backLp.rightMargin = dp(16);
        head.addView(back, backLp);
        String[] names = {t("书签","Bookmarks"), t("历史","History"), t("下载","Downloads")};
        for (int i = 0; i < 3; i++) {
            TextView t = new TextView(this);
            t.setText(names[i]); t.setTextSize(18);
            t.setTextColor(i == tab ? fg() : sub());
            if (i == tab) t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(0, 0, dp(22), 0);
            final int ti = i;
            t.setOnClickListener(v -> showListPage(ti));
            head.addView(t);
        }
        page.addView(head);
        EditText search = new EditText(this);
        search.setHint(t("搜索","Search")); search.setSingleLine(true);
        search.setTextSize(15); search.setTextColor(fg()); search.setHintTextColor(sub());
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(pillBg()); gd.setCornerRadius(dp(24));
        search.setBackground(gd);
        search.setPadding(dp(18), dp(10), dp(18), dp(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(dp(14), dp(4), dp(14), dp(8));
        page.addView(search, slp);
        ListView list = new ListView(this);
        list.setDivider(null);
        page.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        addTabSwipe(list, tab);
        String key = tab == 0 ? "bookmarks" : tab == 1 ? "history" : "downloads";
        final Runnable[] fillBox = new Runnable[1];
        Runnable fill = () -> {
            String q = search.getText().toString().toLowerCase();
            JSONArray a = readArr(key);
            List<JSONObject> rows = new ArrayList<>();
            if (tab == 0 && q.isEmpty()) {
                try {
                    if (!bmFolder.isEmpty()) {
                        JSONObject up = new JSONObject();
                        up.put("_type", "up"); up.put("title", "..");
                        up.put("url", bmFolder);
                        rows.add(up);
                    }
                    for (String f : allFolders()) {
                        if (!parentFolder(f).equals(bmFolder)) continue;
                        JSONObject fo = new JSONObject();
                        fo.put("_type", "folder"); fo.put("title", folderName(f));
                        fo.put("url", f);
                        int cnt = 0;
                        for (int i = 0; i < a.length(); i++) {
                            JSONObject o = a.optJSONObject(i);
                            if (o != null && (f.equals(o.optString("folder")) || o.optString("folder").startsWith(f + "/"))) cnt++;
                        }
                        fo.put("count", cnt);
                        rows.add(fo);
                    }
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject o = a.optJSONObject(i);
                        if (o != null && bmFolder.equals(o.optString("folder"))) rows.add(o);
                    }
                } catch (Exception ignored) {}
            } else {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    if (!q.isEmpty() && !(o.optString("title") + o.optString("url") + o.optString("folder")).toLowerCase().contains(q)) continue;
                    rows.add(o);
                }
            }
            list.setAdapter(new ArrayAdapter<JSONObject>(this, 0, rows) {
                @Override public View getView(int pos, View convert, ViewGroup parent) {
                    JSONObject o = rows.get(pos);
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(16), dp(12), dp(16), dp(12));
                    String rowType = o.optString("_type");
                    IconView star = new IconView(MainActivity.this, rowType.equals("folder") || rowType.equals("up") ? "folder" : tab == 2 ? "download" : "star", fg());
                    LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(dp(22), dp(22));
                    stlp.rightMargin = dp(16);
                    row.addView(star, stlp);
                    LinearLayout texts = new LinearLayout(MainActivity.this);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    TextView title = new TextView(MainActivity.this);
                    title.setText(o.optString("title")); title.setTextSize(16); title.setTextColor(fg());
                    title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
                    texts.addView(title);
                    TextView url = new TextView(MainActivity.this);
                    url.setText(tab == 2 ? downloadStatus(o)
                            : rowType.equals("folder") ? o.optInt("count") + t(" 条书签"," bookmarks")
                            : rowType.equals("up") ? t("上一级","Up")
                            : o.optString("url") + (o.optString("folder").isEmpty() ? "" : "  ·  " + o.optString("folder")));
                    url.setTextSize(13); url.setTextColor(sub());
                    url.setSingleLine(true); url.setEllipsize(TextUtils.TruncateAt.END);
                    texts.addView(url);
                    row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
                    return row;
                }
            });
            list.setOnItemClickListener((p, v, pos, id) -> {
                JSONObject o = rows.get(pos);
                String type = o.optString("_type");
                if (type.equals("folder")) { bmFolder = o.optString("url"); fillBox[0].run(); }
                else if (type.equals("up")) { bmFolder = parentFolder(bmFolder); fillBox[0].run(); }
                else if (tab == 2) {
                    if ("done".equals(o.optString("status"))) openDownload(o);
                    else if ("failed".equals(o.optString("status"))) startDownload(o.optString("url"), null, null, null);
                    else toast(t("正在下载 ","Downloading ") + o.optInt("progress") + "%");
                }
                else { closeOverlay(); loadUrl(o.optString("url")); }
            });
            list.setOnItemLongClickListener((p, v, pos, id) -> {
                JSONObject rowObj = rows.get(pos);
                if (rowObj.optString("_type").equals("folder")) {
                    String path = rowObj.optString("url");
                    new StyledBuilder(MainActivity.this)
                        .setTitle(path)
                        .setItems(new String[]{t("打开","Open"), t("重命名","Rename"), t("删除文件夹（书签移到根目录）","Delete folder (bookmarks to root)"), t("删除文件夹和里面书签","Delete folder and bookmarks")}, (d, i) -> {
                            if (i == 0) { bmFolder = path; fillBox[0].run(); }
                            else if (i == 1) renameFolderDialog(path, () -> fillBox[0].run());
                            else if (i == 2) deleteFolder(path, false, () -> fillBox[0].run());
                            else deleteFolder(path, true, () -> fillBox[0].run());
                        }).show();
                    return true;
                }
                if (rowObj.optString("_type").equals("up")) return true;
                String url = rowObj.optString("url");
                String[] longOpts = tab == 0 ? new String[]{t("删除","Delete"), t("复制链接","Copy link"), t("移动到文件夹","Move to folder")}
                        : tab == 2 ? new String[]{t("修改名称","Rename"), t("删除","Delete"), t("复制链接","Copy link")}
                        : new String[]{t("删除","Delete"), t("复制链接","Copy link")};
                new StyledBuilder(MainActivity.this)
                    .setTitle(rowObj.optString("title"))
                    .setItems(longOpts, (d, i) -> {
                        if (tab == 2 && i == 0) { renameDownload(rowObj, () -> fillBox[0].run()); return; }
                        if (tab == 2 && i == 1) { confirmDeleteDownload(rowObj, () -> fillBox[0].run()); return; }
                        if (tab == 2) i = i - 1;
                        if (i == 2) {
                            pickFolder(t("移动到文件夹","Move to folder"), folder -> {
                                JSONArray bm = readArr("bookmarks");
                                for (int j = 0; j < bm.length(); j++) {
                                    JSONObject o = bm.optJSONObject(j);
                                    if (o != null && url.equals(o.optString("url"))) {
                                        try { o.put("folder", folder); } catch (Exception ignored) {}
                                    }
                                }
                                writeArr("bookmarks", bm); fillBox[0].run();
                                toast(t("已移动到","Moved to ") + (folder.isEmpty() ? t("根目录","Root") : folder));
                            });
                            return;
                        }
                        if (i == 0) {
                            JSONArray a2 = readArr(key); JSONArray out = new JSONArray();
                            for (int j = 0; j < a2.length(); j++) {
                                JSONObject x = a2.optJSONObject(j);
                                if (x != null && !url.equals(x.optString("url"))) out.put(x);
                            }
                            writeArr(key, out); fillBox[0].run();
                        } else {
android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(ClipData.newPlainText("url", url));
                            toast(t("链接已复制","Link copied"));
                        }
                    }).show();
                return true;
            });
        };
        fillBox[0] = fill;
        fill.run();
        if (tab == 2) {
            Handler h = new Handler(Looper.getMainLooper());
            Runnable[] tick = new Runnable[1];
            tick[0] = () -> { if (overlayTab == 2) { fill.run(); h.postDelayed(tick[0], 1000); } };
            h.postDelayed(tick[0], 1000);
        }
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { fill.run(); }
            public void afterTextChanged(Editable s) {}
        });
        if (tab == 0) {
            LinearLayout foot = new LinearLayout(this);
            foot.setOrientation(LinearLayout.HORIZONTAL);
            foot.setPadding(dp(14), dp(8), dp(14), dp(18));
            TextView newFolder = new TextView(this);
            newFolder.setText(t("新建文件夹","New folder")); newFolder.setTextSize(16); newFolder.setTextColor(fg());
            newFolder.setGravity(Gravity.CENTER); newFolder.setPadding(0, dp(10), 0, dp(10));
            newFolder.setOnClickListener(v -> createFolderDialog(() -> fill.run()));
            foot.addView(newFolder, new LinearLayout.LayoutParams(0, -2, 1));
            TextView exp = new TextView(this);
            exp.setText(t("备份书签","Export")); exp.setTextSize(16); exp.setTextColor(fg());
            exp.setGravity(Gravity.CENTER); exp.setPadding(0, dp(10), 0, dp(10));
            exp.setOnClickListener(v -> startExport());
            foot.addView(exp, new LinearLayout.LayoutParams(0, -2, 1));
            TextView imp = new TextView(this);
            imp.setText(t("导入书签","Import bookmarks")); imp.setTextSize(16); imp.setTextColor(fg());
            imp.setGravity(Gravity.CENTER); imp.setPadding(0, dp(10), 0, dp(10));
            imp.setOnClickListener(v -> startImport());
            foot.addView(imp, new LinearLayout.LayoutParams(0, -2, 1));
            page.addView(foot);
        }
        overlayBox.addView(page, new FrameLayout.LayoutParams(-1, -1));
    }



    // ---------- bookmark folders ----------
    String bmFolder = "";
    List<String> allFolders() {
        java.util.TreeSet<String> set = new java.util.TreeSet<>();
        JSONArray f = readArr("folders");
        for (int i = 0; i < f.length(); i++) if (!f.optString(i).isEmpty()) set.add(f.optString(i));
        JSONArray bm = readArr("bookmarks");
        for (int i = 0; i < bm.length(); i++) {
            JSONObject o = bm.optJSONObject(i);
            if (o != null && !o.optString("folder").isEmpty()) set.add(o.optString("folder"));
        }
        // include parent paths
        List<String> extra = new ArrayList<>();
        for (String path : set) {
            String[] parts = path.split("/");
            String acc = "";
            for (int i = 0; i < parts.length - 1; i++) {
                acc = acc.isEmpty() ? parts[i] : acc + "/" + parts[i];
                extra.add(acc);
            }
        }
        set.addAll(extra);
        return new ArrayList<>(set);
    }
    void ensureFolder(String path) {
        if (path == null || path.isEmpty()) return;
        JSONArray f = readArr("folders");
        for (int i = 0; i < f.length(); i++) if (path.equals(f.optString(i))) return;
        f.put(path); writeArr("folders", f);
    }
    String parentFolder(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? "" : path.substring(0, i);
    }
    String folderName(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }
    void pickFolder(String title, java.util.function.Consumer<String> cb) {
        List<String> folders = allFolders();
        List<String> labels = new ArrayList<>();
        labels.add(t("根目录（不放文件夹）","Root (no folder)"));
        labels.addAll(folders);
        labels.add(t("+ 新建文件夹","+ New folder"));
        new StyledBuilder(this).setTitle(title)
            .setItems(labels.toArray(new String[0]), (d, i) -> {
                if (i == 0) cb.accept("");
                else if (i <= folders.size()) cb.accept(folders.get(i - 1));
                else {
                    EditText et = new EditText(this);
                    et.setHint(t("文件夹名，可用 / 建子文件夹","Folder name, use / for subfolder"));
                    if (!bmFolder.isEmpty()) et.setText(bmFolder + "/");
                    new StyledBuilder(this).setTitle(t("新建文件夹","New folder")).setView(et)
                        .setPositiveButton(t("好","OK"), (dd, ii) -> {
                            String name = et.getText().toString().trim();
                            if (name.isEmpty()) { toast(t("名字不能为空","Name cannot be empty")); return; }
                            ensureFolder(name); cb.accept(name);
                        }).setNegativeButton(t("取消","Cancel"), null).show();
                }
            }).show();
    }
    void createFolderDialog(Runnable after) {
        EditText et = new EditText(this);
        et.setHint(t("文件夹名","Folder name"));
        if (!bmFolder.isEmpty()) et.setText(bmFolder + "/");
        new StyledBuilder(this).setTitle(t("新建文件夹","New folder")).setView(et)
            .setPositiveButton(t("好","OK"), (d, i) -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) { toast(t("名字不能为空","Name cannot be empty")); return; }
                ensureFolder(name); toast(t("已建文件夹：","Folder created: ") + name); after.run();
            }).setNegativeButton(t("取消","Cancel"), null).show();
    }
    void renameFolderDialog(String path, Runnable after) {
        EditText et = new EditText(this);
        et.setText(path);
        new StyledBuilder(this).setTitle(t("重命名文件夹","Rename folder")).setView(et)
            .setPositiveButton(t("好","OK"), (d, i) -> {
                String name = et.getText().toString().trim();
                if (name.isEmpty()) { toast(t("名字不能为空","Name cannot be empty")); return; }
                JSONArray bm = readArr("bookmarks");
                for (int j = 0; j < bm.length(); j++) {
                    JSONObject o = bm.optJSONObject(j);
                    if (o == null) continue;
                    String f = o.optString("folder");
                    try {
                        if (f.equals(path)) o.put("folder", name);
                        else if (f.startsWith(path + "/")) o.put("folder", name + f.substring(path.length()));
                    } catch (Exception ignored) {}
                }
                writeArr("bookmarks", bm);
                JSONArray fs = readArr("folders"); JSONArray out = new JSONArray();
                for (int j = 0; j < fs.length(); j++) {
                    String f = fs.optString(j);
                    if (f.equals(path)) out.put(name);
                    else if (f.startsWith(path + "/")) out.put(name + f.substring(path.length()));
                    else out.put(f);
                }
                writeArr("folders", out);
                ensureFolder(name);
                if (bmFolder.equals(path)) bmFolder = name;
                after.run();
            }).setNegativeButton(t("取消","Cancel"), null).show();
    }
    void deleteFolder(String path, boolean deleteContents, Runnable after) {
        JSONArray bm = readArr("bookmarks"); JSONArray out = new JSONArray();
        for (int j = 0; j < bm.length(); j++) {
            JSONObject o = bm.optJSONObject(j);
            if (o == null) continue;
            String f = o.optString("folder");
            boolean inside = f.equals(path) || f.startsWith(path + "/");
            if (inside && deleteContents) continue;
            if (inside) { try { o.put("folder", ""); } catch (Exception ignored) {} }
            out.put(o);
        }
        writeArr("bookmarks", out);
        JSONArray fs = readArr("folders"); JSONArray fout = new JSONArray();
        for (int j = 0; j < fs.length(); j++) {
            String f = fs.optString(j);
            if (!f.equals(path) && !f.startsWith(path + "/")) fout.put(f);
        }
        writeArr("folders", fout);
        if (bmFolder.equals(path) || bmFolder.startsWith(path + "/")) bmFolder = parentFolder(path);
        after.run();
    }
    String escHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
    void writeFolderHtml(StringBuilder sb, String folder, int depth) {
        String indent = "";
        for (int i = 0; i < depth; i++) indent += "    ";
        JSONArray bm = readArr("bookmarks");
        for (int i = 0; i < bm.length(); i++) {
            JSONObject o = bm.optJSONObject(i);
            if (o == null || !folder.equals(o.optString("folder"))) continue;
            sb.append(indent).append("<DT><A HREF=\"").append(escHtml(o.optString("url")))
              .append("\">").append(escHtml(o.optString("title"))).append("</A>\n");
        }
        for (String f : allFolders()) {
            if (!parentFolder(f).equals(folder)) continue;
            sb.append(indent).append("<DT><H3>").append(escHtml(folderName(f))).append("</H3>\n");
            sb.append(indent).append("<DL><p>\n");
            writeFolderHtml(sb, f, depth + 1);
            sb.append(indent).append("</DL><p>\n");
        }
    }
    JSONArray parseHtmlBookmarks(String text) {
        JSONArray arr = new JSONArray();
        java.util.Deque<String> stack = new java.util.ArrayDeque<>();
        String pendingFolder = null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "<DT><H3[^>]*>([^<]*)</H3>|<DL>|</DL>|<DT><A[^>]+HREF=\"([^\"]+)\"[^>]*>([^<]*)</A>",
            java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text);
        while (m.find()) {
            String tok = m.group(0).toLowerCase();
            if (m.group(1) != null) {
                pendingFolder = unescHtml(m.group(1).trim());
            } else if (tok.startsWith("<dl")) {
                if (pendingFolder != null) {
                    String parent = stack.isEmpty() ? "" : stack.peek();
                    stack.push(parent.isEmpty() ? pendingFolder : parent + "/" + pendingFolder);
                    pendingFolder = null;
                } else stack.push(stack.isEmpty() ? "" : stack.peek());
            } else if (tok.startsWith("</dl")) {
                if (!stack.isEmpty()) stack.pop();
            } else if (m.group(2) != null) {
                String u = unescHtml(m.group(2));
                if (!u.startsWith("http")) continue;
                try {
                    JSONObject o = new JSONObject();
                    String title = unescHtml(m.group(3).trim());
                    o.put("title", title.isEmpty() ? u : title);
                    o.put("url", u);
                    o.put("folder", stack.isEmpty() ? "" : stack.peek());
                    arr.put(o);
                } catch (Exception ignored) {}
            }
        }
        return arr;
    }
    String unescHtml(String s) {
        return s.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&#39;", "'").replace("&amp;", "&");
    }

    // ---------- bookmark backup / import ----------
    void startExport() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/html");
        i.putExtra(Intent.EXTRA_TITLE, "muse-bookmarks.html");
        try { startActivityForResult(i, REQ_EXPORT); }
        catch (Exception e) { toast(t("打不开文件选择器","Cannot open file picker")); }
    }
    void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try { startActivityForResult(i, REQ_IMPORT); }
        catch (Exception e) { toast(t("打不开文件选择器","Cannot open file picker")); }
    }
    void exportBackup(Uri uri) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n");
            sb.append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n");
            sb.append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n");
            writeFolderHtml(sb, "", 1);
            sb.append("</DL><p>\n");
            java.io.OutputStream out = getContentResolver().openOutputStream(uri);
            out.write(sb.toString().getBytes("UTF-8"));
            out.close();
            toast(t("备份好了（HTML）：书签 ","Exported (HTML): ") + readArr("bookmarks").length() + t(" 条",""));
        } catch (Exception e) { toast(t("备份失败","Export failed")); }
    }
    int mergeRecords(String key, JSONArray incoming, String urlField) {
        JSONArray cur = readArr(key);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < cur.length(); i++) {
            JSONObject o = cur.optJSONObject(i);
            if (o != null) seen.add(o.optString(urlField));
        }
        int added = 0;
        for (int i = 0; i < incoming.length(); i++) {
            JSONObject o = incoming.optJSONObject(i);
            if (o == null) continue;
            String u = o.optString(urlField);
            if (u.isEmpty() || seen.contains(u)) continue;
            cur.put(o); seen.add(u); added++;
        }
        writeArr(key, cur);
        return added;
    }
    void importBackup(Uri uri) {
        try {
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            String text = new String(bos.toByteArray(), "UTF-8").trim();
            int addedBm = 0, addedSc = 0;
            if (text.startsWith("{")) {
                JSONObject root = new JSONObject(text);
                addedBm = mergeRecords("bookmarks", root.optJSONArray("bookmarks") == null ? new JSONArray() : root.optJSONArray("bookmarks"), "url");
                JSONArray sc = root.optJSONArray("shortcuts");
                if (sc != null) addedSc = mergeRecords("shortcuts", sc, "url");
                JSONArray hi = root.optJSONArray("history");
                if (hi != null) mergeRecords("history", hi, "url");
            } else if (text.startsWith("[")) {
                addedBm = mergeRecords("bookmarks", new JSONArray(text), "url");
            } else {
                addedBm = mergeRecords("bookmarks", parseHtmlBookmarks(text), "url");
            }
            JSONArray allBm = readArr("bookmarks");
            for (int i = 0; i < allBm.length(); i++) {
                JSONObject o = allBm.optJSONObject(i);
                if (o != null) ensureFolder(o.optString("folder"));
            }
            toast(t("导入完成：新增书签 ","Imported: ") + addedBm + t(" 条","") + (addedSc > 0 ? t("，快捷方式 ",", shortcuts ") + addedSc + t(" 个","") : ""));
            buildUI();
        } catch (Exception e) { toast(t("导入失败，文件格式不对","Import failed, bad file format")); }
    }

    // ---------- tabs ----------
    void showTabs() { overlayTab = -1;
        overlayBox.removeAllViews();
        overlayBox.setVisibility(View.VISIBLE);
        overlayBox.setBackgroundColor(Color.argb(90, 0, 0, 0));
        overlayBox.setOnClickListener(v -> closeOverlay());
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sd = new GradientDrawable();
        sd.setColor(night ? Color.rgb(32,32,36) : Color.rgb(238,238,240));
        sd.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
        sheet.setBackground(sd);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        sheet.setOnClickListener(v -> {});
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, Math.min(maxH, dp(64) * tabs.size() + dp(8))));
        for (int i = 0; i < tabs.size(); i++) list.addView(tabRow(i));
        TextView plus = new TextView(this);
        plus.setText("+"); plus.setTextSize(34); plus.setTextColor(fg());
        plus.setGravity(Gravity.CENTER);
        plus.setPadding(0, dp(10), 0, dp(4));
        plus.setOnClickListener(v -> {
            tabs.add(makeWebView());
            closeOverlay(); switchTab(tabs.size() - 1); showHome();
        });
        plus.setOnLongClickListener(v -> {
            for (WebView wv : tabs) wv.destroy();
            tabs.clear(); tabs.add(makeWebView()); cur = 0;
            closeOverlay(); switchTab(0); showHome();
            toast(t("标签已全部关闭","All tabs closed"));
            return true;
        });
        sheet.addView(plus, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.BOTTOM;
        overlayBox.addView(sheet, lp);
    }
    View tabRow(int i) {
        WebView w = tabs.get(i);
        String url = w.getUrl();
        boolean isHome = url == null || url.equals("about:blank");
        String host = isHome ? t("主页","Home") : hostOf(url);
        String title = w.getTitle();
        if (title == null || title.isEmpty()) title = host;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(12), dp(6), dp(12));
        if (i == cur) {
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(night ? Color.rgb(45,55,80) : Color.rgb(220,232,250));
            gd.setCornerRadius(dp(14));
            row.setBackground(gd);
        }
        Bitmap fav = w.getFavicon();
        if (fav != null && !isHome) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(fav);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(34), dp(34));
            ilp.rightMargin = dp(16);
            row.addView(iv, ilp);
        } else {
            TextView avatar = new TextView(this);
            avatar.setText(isHome ? "M" : host.substring(0, 1).toUpperCase());
            avatar.setTextSize(16); avatar.setTextColor(Color.WHITE);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable ad = new GradientDrawable();
            ad.setShape(GradientDrawable.OVAL);
            ad.setColor(palette[Math.abs(host.hashCode()) % palette.length]);
            avatar.setBackground(ad);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(34), dp(34));
            alp.rightMargin = dp(16);
            row.addView(avatar, alp);
        }
        TextView tv = new TextView(this);
        tv.setText(title); tv.setTextSize(17);
        tv.setTextColor(i == cur ? Color.rgb(70, 110, 190) : fg());
        tv.setSingleLine(true); tv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(this);
        close.setText("✕"); close.setTextSize(20); close.setTextColor(fg());
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(14), dp(4), dp(6), dp(4));
        close.setOnClickListener(v -> closeTab(i));
        row.addView(close);
        row.setOnClickListener(v -> { closeOverlay(); switchTab(i); });
        final float[] startX = new float[1];
        final boolean[] swiping = {false};
        row.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    startX[0] = e.getRawX(); swiping[0] = false; return false;
                case android.view.MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - startX[0];
                    if (Math.abs(dx) > dp(12)) swiping[0] = true;
                    if (swiping[0]) {
                        row.setTranslationX(dx);
                        row.setAlpha(Math.max(0.25f, 1f - Math.abs(dx) / dp(220)));
                        return true;
                    }
                    return false;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    float dx = e.getRawX() - startX[0];
                    if (swiping[0] && Math.abs(dx) > dp(80)) {
                        row.animate().translationX(dx > 0 ? dp(420) : -dp(420)).alpha(0f)
                            .setDuration(160).withEndAction(() -> closeTab(i)).start();
                        return true;
                    }
                    row.animate().translationX(0).alpha(1f).setDuration(160).start();
                    return swiping[0];
                }
            }
            return false;
        });
        return row;
    }
    View tabCard(int i) {
        WebView w = tabs.get(i);
        String url = w.getUrl();
        boolean isHome = url == null || url.equals("about:blank");
        String host = isHome ? t("主页","Home") : hostOf(url);
        String t = w.getTitle();
        if (t == null || t.isEmpty()) t = isHome ? t("主页","Home") : host;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setAlpha(1f); card.setTranslationX(0); card.setTranslationY(0);
        card.setPadding(dp(14), dp(12), dp(10), dp(12));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(pillBg());
        gd.setCornerRadius(dp(20));
        if (i == cur) gd.setStroke(dp(2), Color.rgb(25, 90, 200));
        card.setBackground(gd);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1);
        clp.setMargins(dp(5), dp(5), dp(5), dp(5));
        card.setLayoutParams(clp);
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        Bitmap fav = w.getFavicon();
        if (fav != null && !isHome) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(fav);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
            ilp.rightMargin = dp(10);
            topRow.addView(iv, ilp);
        } else {
            TextView avatar = new TextView(this);
            avatar.setText(isHome ? "M" : host.substring(0, 1).toUpperCase());
            avatar.setTextSize(14); avatar.setTextColor(Color.WHITE);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable ad = new GradientDrawable();
            ad.setShape(GradientDrawable.OVAL);
            ad.setColor(palette[Math.abs(host.hashCode()) % palette.length]);
            avatar.setBackground(ad);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(26), dp(26));
            alp.rightMargin = dp(10);
            topRow.addView(avatar, alp);
        }
        TextView hostView = new TextView(this);
        hostView.setText(host); hostView.setTextSize(13); hostView.setTextColor(sub());
        hostView.setSingleLine(true); hostView.setEllipsize(TextUtils.TruncateAt.END);
        topRow.addView(hostView, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = new TextView(this);
        close.setText("✕"); close.setTextSize(16); close.setTextColor(sub());
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(8), dp(2), dp(4), dp(6));
        close.setOnClickListener(v -> closeTab(i));
        topRow.addView(close);
        card.addView(topRow);
        TextView titleView = new TextView(this);
        titleView.setText(t); titleView.setTextSize(15); titleView.setTextColor(fg());
        titleView.setMaxLines(2); titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, 0, 1);
        tlp.topMargin = dp(10);
        card.addView(titleView, tlp);
        if (i == cur) {
            TextView badge = new TextView(this);
            badge.setText(t("当前","Current")); badge.setTextSize(11);
            badge.setTextColor(Color.rgb(25, 90, 200));
            card.addView(badge);
        }
        card.setOnClickListener(v -> { closeOverlay(); switchTab(i); });
        final float[] startY = new float[1];
        final boolean[] swiping = {false};
        card.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    startY[0] = e.getRawX(); swiping[0] = false;
                    return false;
                case android.view.MotionEvent.ACTION_MOVE: {
                    float dy = e.getRawX() - startY[0];
                    if (Math.abs(dy) > dp(12)) swiping[0] = true;
                    if (swiping[0]) {
                        card.setTranslationX(dy);
                        card.setAlpha(Math.max(0.25f, 1f - Math.abs(dy) / dp(220)));
                        return true;
                    }
                    return false;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    float dy = e.getRawX() - startY[0];
                    if (swiping[0] && Math.abs(dy) > dp(80)) {
                        card.animate().translationX(dy > 0 ? dp(420) : -dp(420)).alpha(0f)
                            .setDuration(160).withEndAction(() -> closeTab(i)).start();
                        return true;
                    }
                    card.animate().translationX(0).alpha(1f).setDuration(160).start();
                    return swiping[0];
                }
            }
            return false;
        });
        return card;
    }
    void closeTab(int i) {
        if (tabs.size() <= 1) {
            tabs.get(0).loadUrl("about:blank");
            cur = 0; switchTab(0); showTabs();
            return;
        }
        WebView removed = tabs.remove(i);
        removed.destroy();
        if (cur > i) cur--;
        if (cur >= tabs.size()) cur = tabs.size() - 1;
        attachWeb(); refreshNav();
        showTabs();
    }
    void switchTab(int i) {
        cur = i;
        attachWeb();
        String u = web().getUrl();
        if (u == null || u.equals("about:blank")) showHome(); else showWeb();
        refreshNav();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == REQ_FILE) {
            Uri[] uris = null;
            if (result == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    uris = new Uri[data.getClipData().getItemCount()];
                    for (int i = 0; i < uris.length; i++) uris[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) uris = new Uri[]{data.getData()};
            }
            if (fileCallback != null) { fileCallback.onReceiveValue(uris); fileCallback = null; }
        } else if (code == REQ_EXPORT && result == RESULT_OK && data != null && data.getData() != null) {
            exportBackup(data.getData());
        } else if (code == REQ_IMPORT && result == RESULT_OK && data != null && data.getData() != null) {
            importBackup(data.getData());
        }
    }
}
