package com.ttolmany.hojak.portal

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : AppCompatActivity() {

    companion object {
        private const val URL_DIARY = "https://jkeol-ubuntu.tail364926.ts.net:8790"
        private const val URL_BOATS = "https://jkeolham.github.io/hojak-boats/"
        private const val URL_TIDE = "https://jkeolham.github.io/sea-fishing-calendar/"
        private const val URL_SEASON = "https://jkeol-ubuntu.tail364926.ts.net:8790/season-2027/"
        private const val URL_OPENRUN = "https://jkeol-ubuntu.tail364926.ts.net:8790/season-2027/openrun.html"
        private const val URL_RECIPES = "https://jkeolham.github.io/hojak-recipes/"

        private const val TAB_DIARY = 0
        private const val TAB_BOATS = 1
        private const val TAB_TIDE = 2
        private const val TAB_SEASON = 3
        private const val TAB_OPENRUN = 4
        private const val TAB_RECIPES = 5

        private val HOJAK_DOMAINS = listOf(
            "tail364926.ts.net",
            "jkeolham.github.io",
            "localhost",
            "127.0.0.1"
        )
    }

    private data class NavTabViews(
        val container: LinearLayout,
        val icon: ImageView,
        val label: TextView
    )

    private lateinit var progressBar: ProgressBar
    private lateinit var webContainer: FrameLayout
    private lateinit var bottomNav: LinearLayout
    private lateinit var tvAppVersion: TextView
    private lateinit var btnAppUpdate: TextView
    private lateinit var appUpdater: AppUpdater

    // 6개 탭 각각의 독립된 컨테이너 (SwipeRefreshLayout + WebView)
    private lateinit var diarySwipe: SwipeRefreshLayout
    private lateinit var boatsSwipe: SwipeRefreshLayout
    private lateinit var tideSwipe: SwipeRefreshLayout
    private lateinit var seasonSwipe: SwipeRefreshLayout
    private lateinit var openrunSwipe: SwipeRefreshLayout
    private lateinit var recipesSwipe: SwipeRefreshLayout

    private lateinit var diaryWebView: WebView
    private lateinit var boatsWebView: WebView
    private lateinit var tideWebView: WebView
    private lateinit var seasonWebView: WebView
    private lateinit var openrunWebView: WebView
    private lateinit var recipesWebView: WebView

    private lateinit var navTabs: List<NavTabViews>
    private var currentTabIndex = TAB_DIARY
    private var lastBackPressTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rootLayout = findViewById<View>(R.id.rootLayout)
        progressBar = findViewById(R.id.progressBar)
        webContainer = findViewById(R.id.webContainer)
        bottomNav = findViewById(R.id.bottomNav)
        tvAppVersion = findViewById(R.id.tvAppVersion)
        btnAppUpdate = findViewById(R.id.btnAppUpdate)

        tvAppVersion.text = "⚓ 호작 v${BuildConfig.VERSION_NAME}"
        appUpdater = AppUpdater(this)
        btnAppUpdate.setOnClickListener {
            appUpdater.checkForUpdates(silent = false)
        }

        // 시스템 바(상단 상태바, 하단 제스처 내비게이션 바) 안전 영역(WindowInsets) 동적 패딩 적용
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navBarInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            rootLayout.updatePadding(top = statusBarInset.top)
            bottomNav.updatePadding(bottom = navBarInset.bottom)

            insets
        }

        setupWebViews()
        setupBottomNav()
        setupBackNavigation()

        // 앱 시작 시 백그라운드 버전 체크 (새 버전 발견 시 상단 버튼 강조 및 다이얼로그 안내)
        appUpdater.checkForUpdates(silent = true) { remote ->
            btnAppUpdate.text = "🆕 v${remote.versionName} 업데이트"
            btnAppUpdate.setBackgroundColor(ContextCompat.getColor(this, R.color.accent_amber))
            btnAppUpdate.setTextColor(ContextCompat.getColor(this, R.color.bg_navy))
        }
    }

    private fun setupWebViews() {
        // 1. 조행일지 (PWA)
        val (dSwipe, dWv) = createWebViewTab(URL_DIARY)
        diarySwipe = dSwipe
        diaryWebView = dWv
        webContainer.addView(diarySwipe)

        // 2. 선사정보 바로가기
        val (bSwipe, bWv) = createWebViewTab(URL_BOATS)
        boatsSwipe = bSwipe
        boatsWebView = bWv
        boatsSwipe.visibility = View.GONE
        webContainer.addView(boatsSwipe)

        // 3. 물때와날씨 (바다낚시 최적화 조석 달력)
        val (tSwipe, tWv) = createWebViewTab(URL_TIDE)
        tideSwipe = tSwipe
        tideWebView = tWv
        tideSwipe.visibility = View.GONE
        webContainer.addView(tideSwipe)

        // 4. 2027 쭈갑시즌 예약 추천일
        val (sSwipe, sWv) = createWebViewTab(URL_SEASON)
        seasonSwipe = sSwipe
        seasonWebView = sWv
        seasonSwipe.visibility = View.GONE
        webContainer.addView(seasonSwipe)

        // 5. 2027 쭈갑 오픈런 선사 예약 작전판
        val (oSwipe, oWv) = createWebViewTab(URL_OPENRUN)
        openrunSwipe = oSwipe
        openrunWebView = oWv
        openrunSwipe.visibility = View.GONE
        webContainer.addView(openrunSwipe)

        // 6. 집밥 레시피 노트 (맨 오른쪽 끝)
        val (rSwipe, rWv) = createWebViewTab(URL_RECIPES)
        recipesSwipe = rSwipe
        recipesWebView = rWv
        recipesSwipe.visibility = View.GONE
        webContainer.addView(recipesSwipe)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebViewTab(initialUrl: String): Pair<SwipeRefreshLayout, WebView> {
        val swipe = SwipeRefreshLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setColorSchemeColors(
                ContextCompat.getColor(this@MainActivity, R.color.accent_amber),
                ContextCompat.getColor(this@MainActivity, R.color.accent_dim)
            )
            setProgressBackgroundColorSchemeColor(
                ContextCompat.getColor(this@MainActivity, R.color.surface_card)
            )
        }

        val webView = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.bg_navy))

            CookieManager.getInstance().let { cm ->
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                allowFileAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view?.visibility == View.VISIBLE) {
                        if (newProgress < 100) {
                            progressBar.visibility = View.VISIBLE
                            progressBar.progress = newProgress
                        } else {
                            progressBar.visibility = View.GONE
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    return handleUrlNavigation(view, url)
                }

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    if (url == null) return false
                    return handleUrlNavigation(view, url)
                }

                private fun handleUrlNavigation(view: WebView?, url: String): Boolean {
                    val isHojakDomain = HOJAK_DOMAINS.any { domain -> url.contains(domain, ignoreCase = true) }
                    if (isHojakDomain) {
                        return false
                    }

                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                            addCategory(Intent.CATEGORY_BROWSABLE)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(intent)
                        return true
                    } catch (e: Exception) {
                        e.printStackTrace()
                        return false
                    }
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (view?.visibility == View.VISIBLE) {
                        progressBar.visibility = View.VISIBLE
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    swipe.isRefreshing = false
                    progressBar.visibility = View.GONE
                }

                @SuppressLint("WebViewClientOnReceivedSslError")
                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                    val host = Uri.parse(error?.url ?: "").host ?: ""
                    if (host.contains("tail364926.ts.net") || host.contains("localhost")) {
                        handler?.proceed()
                    } else {
                        super.onReceivedSslError(view, handler, error)
                    }
                }
            }
        }

        swipe.setOnChildScrollUpCallback { _, _ -> webView.scrollY > 0 }
        swipe.setOnRefreshListener { webView.reload() }
        swipe.addView(webView)

        webView.loadUrl(initialUrl)
        return Pair(swipe, webView)
    }

    private fun setupBottomNav() {
        navTabs = listOf(
            NavTabViews(findViewById(R.id.tabDiary), findViewById(R.id.iconDiary), findViewById(R.id.labelDiary)),
            NavTabViews(findViewById(R.id.tabBoats), findViewById(R.id.iconBoats), findViewById(R.id.labelBoats)),
            NavTabViews(findViewById(R.id.tabTide), findViewById(R.id.iconTide), findViewById(R.id.labelTide)),
            NavTabViews(findViewById(R.id.tabSeason), findViewById(R.id.iconSeason), findViewById(R.id.labelSeason)),
            NavTabViews(findViewById(R.id.tabOpenrun), findViewById(R.id.iconOpenrun), findViewById(R.id.labelOpenrun)),
            NavTabViews(findViewById(R.id.tabRecipes), findViewById(R.id.iconRecipes), findViewById(R.id.labelRecipes))
        )

        navTabs.forEachIndexed { index, tab ->
            tab.container.setOnClickListener {
                selectTab(index)
            }
        }

        selectTab(TAB_DIARY)
    }

    private fun selectTab(index: Int) {
        if (index == currentTabIndex && diarySwipe.visibility == View.VISIBLE && index == TAB_DIARY) {
            // 초기 설정 시에는 스크롤하지 않음, 이미 선택된 탭 재클릭 시에만 최상단 스크롤
        } else if (index == currentTabIndex) {
            getActiveWebView().scrollTo(0, 0)
            return
        }

        currentTabIndex = index
        val swipes = listOf(diarySwipe, boatsSwipe, tideSwipe, seasonSwipe, openrunSwipe, recipesSwipe)
        swipes.forEachIndexed { i, swipe ->
            swipe.visibility = if (i == index) View.VISIBLE else View.GONE
        }

        val activeColor = ContextCompat.getColor(this, R.color.accent_amber)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_dim)

        navTabs.forEachIndexed { i, tab ->
            val color = if (i == index) activeColor else inactiveColor
            ImageViewCompat.setImageTintList(tab.icon, ColorStateList.valueOf(color))
            tab.label.setTextColor(color)
        }

        progressBar.visibility = View.GONE
    }

    private fun getActiveWebView(): WebView {
        return when (currentTabIndex) {
            TAB_BOATS -> boatsWebView
            TAB_TIDE -> tideWebView
            TAB_SEASON -> seasonWebView
            TAB_OPENRUN -> openrunWebView
            TAB_RECIPES -> recipesWebView
            else -> diaryWebView
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val activeWv = getActiveWebView()

                if (activeWv.canGoBack()) {
                    activeWv.goBack()
                    return
                }

                if (currentTabIndex != TAB_DIARY) {
                    selectTab(TAB_DIARY)
                    return
                }

                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    finish()
                } else {
                    lastBackPressTime = now
                    Toast.makeText(this@MainActivity, "한 번 더 누르면 종료됩니다.", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
        if (::diaryWebView.isInitialized) diaryWebView.onPause()
        if (::boatsWebView.isInitialized) boatsWebView.onPause()
        if (::tideWebView.isInitialized) tideWebView.onPause()
        if (::seasonWebView.isInitialized) seasonWebView.onPause()
        if (::openrunWebView.isInitialized) openrunWebView.onPause()
        if (::recipesWebView.isInitialized) recipesWebView.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::diaryWebView.isInitialized) diaryWebView.onResume()
        if (::boatsWebView.isInitialized) boatsWebView.onResume()
        if (::tideWebView.isInitialized) tideWebView.onResume()
        if (::seasonWebView.isInitialized) seasonWebView.onResume()
        if (::openrunWebView.isInitialized) openrunWebView.onResume()
        if (::recipesWebView.isInitialized) recipesWebView.onResume()
    }

    override fun onDestroy() {
        super.onDestroy()
        CookieManager.getInstance().flush()
        if (::diaryWebView.isInitialized) diaryWebView.destroy()
        if (::boatsWebView.isInitialized) boatsWebView.destroy()
        if (::tideWebView.isInitialized) tideWebView.destroy()
        if (::seasonWebView.isInitialized) seasonWebView.destroy()
        if (::openrunWebView.isInitialized) openrunWebView.destroy()
        if (::recipesWebView.isInitialized) recipesWebView.destroy()
    }
}
