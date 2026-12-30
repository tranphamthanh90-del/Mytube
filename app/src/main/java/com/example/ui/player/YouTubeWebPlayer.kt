package com.example.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.data.model.QualityId
import com.example.data.model.extractYouTubeId
import java.lang.ref.WeakReference
import java.net.URLEncoder
import kotlin.math.abs

private val SAFE_VIDEO_ID = Regex("^[a-zA-Z0-9_-]{11}$")
private const val EMBED_ORIGIN = "https://${BuildConfig.APPLICATION_ID}"
private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * Custom WebView that keeps Chromium's media pipeline active when the screen turns off
 * or the app moves to background, preventing the ~60-second background playback cutoff.
 */
private class BackgroundPlayWebView(context: Context) : WebView(context) {
    @Volatile
    var keepAliveInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAliveInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

class YouTubePlayerController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webViewRef: WeakReference<WebView>? = null
    @Volatile
    private var isDirectMode = true
    @Volatile
    private var isPlayerReady = false
    private var lastLoadedVideoId: String? = null
    private var lastLoadedIsShort: Boolean = false

    fun attach(webView: WebView, initialVideoId: String, directMode: Boolean, isShort: Boolean = false) {
        webViewRef = WeakReference(webView)
        isDirectMode = directMode
        isPlayerReady = false
        lastLoadedVideoId = initialVideoId
        lastLoadedIsShort = isShort
    }

    fun markReady() {
        isPlayerReady = true
    }

    fun detach() {
        isPlayerReady = false
        webViewRef = null
    }

    fun setKeepAliveInBackground(keepAlive: Boolean) {
        mainHandler.post {
            val view = webViewRef?.get() as? BackgroundPlayWebView ?: return@post
            view.keepAliveInBackground = keepAlive
            if (keepAlive) {
                view.resumeTimers()
            }
        }
    }

    private fun eval(js: String) {
        mainHandler.post {
            val view = webViewRef?.get() ?: return@post
            view.evaluateJavascript(js, null)
        }
    }

    fun loadVideo(videoId: String, quality: QualityId, isShort: Boolean = false) {
        if (!SAFE_VIDEO_ID.matches(videoId)) return
        if (videoId == lastLoadedVideoId && isShort == lastLoadedIsShort && isPlayerReady) return
        lastLoadedVideoId = videoId
        lastLoadedIsShort = isShort
        if (isDirectMode) {
            mainHandler.post {
                val view = webViewRef?.get() ?: return@post
                val targetUrl = if (isShort) {
                    "https://m.youtube.com/watch?v=$videoId&feature=share"
                } else {
                    "https://m.youtube.com/watch?v=$videoId"
                }
                view.loadUrl(targetUrl)
            }
        } else {
            eval("window.myTubeLoadVideo('$videoId', '${quality.key}');")
        }
    }

    fun play() {
        eval("window.myTubePlay && window.myTubePlay();")
    }

    fun pause() {
        eval("window.myTubePause && window.myTubePause();")
    }

    fun seekTo(seconds: Double) {
        val safeSec = seconds.coerceAtLeast(0.0)
        eval("window.myTubeSeekTo && window.myTubeSeekTo($safeSec);")
    }

    fun seekBy(deltaSeconds: Double) {
        eval("window.myTubeSeekBy && window.myTubeSeekBy($deltaSeconds);")
    }

    fun setPlaybackRate(rate: Float) {
        val safeRate = rate.coerceIn(0.25f, 2.0f)
        eval("window.myTubeSetRate && window.myTubeSetRate($safeRate);")
    }

    fun setVolume(volumePercent: Int, muted: Boolean) {
        val safeVol = volumePercent.coerceIn(0, 100)
        eval("window.myTubeSetVolume && window.myTubeSetVolume($safeVol, $muted);")
    }

    fun setQuality(quality: QualityId) {
        eval("window.myTubeSetQuality && window.myTubeSetQuality('${quality.key}');")
    }
}

private class YouTubeJsBridge(
    private val mainHandler: Handler,
    private val onReadyCallback: () -> Unit,
    private val onStateCallback: (Int) -> Unit,
    private val onProgressCallback: (Double, Double) -> Unit,
    private val onErrorCallback: (Int) -> Unit
) {
    @JavascriptInterface
    fun onReady() {
        mainHandler.post { onReadyCallback() }
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        mainHandler.post { onStateCallback(state) }
    }

    @JavascriptInterface
    fun onProgress(currentTime: Double, duration: Double) {
        mainHandler.post { onProgressCallback(currentTime, duration) }
    }

    @JavascriptInterface
    fun onError(code: Int) {
        mainHandler.post { onErrorCallback(code) }
    }
}

private class InAppSearchBridge(
    private val mainHandler: Handler,
    private val onPickVideoId: (String) -> Unit
) {
    @JavascriptInterface
    fun onVideoSelected(videoId: String) {
        if (SAFE_VIDEO_ID.matches(videoId)) {
            mainHandler.post { onPickVideoId(videoId) }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun YouTubeWebPlayer(
    videoId: String,
    isShort: Boolean = false,
    useNoCookie: Boolean,
    quality: QualityId,
    playbackRate: Float,
    volume: Int,
    isMuted: Boolean,
    controller: YouTubePlayerController,
    onReady: () -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onEnded: () -> Unit,
    onProgress: (Double, Double) -> Unit,
    onError: (Int) -> Unit,
    swipeDownEnabled: Boolean = false,
    doubleTapSeekEnabled: Boolean = false,
    onSwipeDragOffset: (Float) -> Unit = {},
    onSwipeDownToMinimize: () -> Unit = {},
    onDoubleTapSeek: (Double) -> Unit = {},
    onSingleTap: () -> Unit = {},
    onRequestFullscreen: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // useNoCookie == true => Direct YouTube Mobile Engine (m.youtube.com/watch) - plays ALL videos & Shorts
    // useNoCookie == false => Lightweight NoCookie IFrame Embed fallback
    val directYouTubeMode = useNoCookie

    val latestOnReady by rememberUpdatedState(onReady)
    val latestOnPlayingChanged by rememberUpdatedState(onPlayingChanged)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnError by rememberUpdatedState(onError)
    val latestQuality by rememberUpdatedState(quality)
    val latestRate by rememberUpdatedState(playbackRate)
    val latestVolume by rememberUpdatedState(volume)
    val latestMuted by rememberUpdatedState(isMuted)
    val latestSwipeDownEnabled = rememberUpdatedState(swipeDownEnabled)
    val latestDoubleTapSeekEnabled = rememberUpdatedState(doubleTapSeekEnabled)
    val latestOnSwipeDragOffset = rememberUpdatedState(onSwipeDragOffset)
    val latestOnSwipeDown = rememberUpdatedState(onSwipeDownToMinimize)
    val latestOnDoubleTapSeek = rememberUpdatedState(onDoubleTapSeek)
    val latestOnSingleTap = rememberUpdatedState(onSingleTap)
    val latestOnRequestFullscreen = rememberUpdatedState(onRequestFullscreen)

    LaunchedEffect(videoId, isShort, quality, directYouTubeMode) {
        controller.loadVideo(videoId, quality, isShort)
    }

    LaunchedEffect(playbackRate) {
        controller.setPlaybackRate(playbackRate)
    }

    LaunchedEffect(volume, isMuted) {
        controller.setVolume(volume, isMuted)
    }

    LaunchedEffect(quality) {
        controller.setQuality(quality)
    }

    key(directYouTubeMode) {
        var activeWebView: BackgroundPlayWebView? = null

        DisposableEffect(directYouTubeMode) {
            onDispose {
                controller.detach()
                activeWebView?.let { wv ->
                    wv.keepAliveInBackground = false
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.removeJavascriptInterface("AndroidBridge")
                    wv.destroy()
                }
                activeWebView = null
            }
        }

        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context ->
                val mainHandler = Handler(Looper.getMainLooper())
                val safeInitialId = if (SAFE_VIDEO_ID.matches(videoId)) videoId else "LXb3EKWsInQ"

                fun injectHook(wv: WebView?) {
                    if (directYouTubeMode && wv != null) {
                        wv.evaluateJavascript(
                            buildDirectYouTubeHookJs(
                                initialRate = latestRate,
                                initialVol = latestVolume,
                                initialMuted = latestMuted
                            ),
                            null
                        )
                    }
                }

                BackgroundPlayWebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)
                    keepAliveInBackground = true

                    val webView = this
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webView, true)
                    }

                    // Detect double-tap seek (+/-10s), single-tap HUD toggle, and downward swipe to minimize
                    var touchStartX = 0f
                    var touchStartY = 0f
                    var isSwipingDown = false
                    var doubleTapConsumed = false
                    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
                    val dismissThresholdPx = 72f * context.resources.displayMetrics.density

                    val gestureDetector = GestureDetector(
                        context,
                        object : GestureDetector.SimpleOnGestureListener() {
                            override fun onDoubleTap(e: MotionEvent): Boolean {
                                if (!latestDoubleTapSeekEnabled.value) return false
                                val width = webView.width.toFloat().coerceAtLeast(1f)
                                val ratio = e.x / width
                                return when {
                                    ratio < 0.45f -> {
                                        doubleTapConsumed = true
                                        latestOnDoubleTapSeek.value(-10.0)
                                        true
                                    }
                                    ratio > 0.55f -> {
                                        doubleTapConsumed = true
                                        latestOnDoubleTapSeek.value(10.0)
                                        true
                                    }
                                    else -> false
                                }
                            }

                            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                                if (latestDoubleTapSeekEnabled.value) {
                                    latestOnSingleTap.value()
                                }
                                return false
                            }
                        }
                    )

                    setOnTouchListener { v, event ->
                        val handledGesture = gestureDetector.onTouchEvent(event)
                        if (doubleTapConsumed) {
                            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                                doubleTapConsumed = false
                            }
                            val cancelEvent = MotionEvent.obtain(event).apply {
                                action = MotionEvent.ACTION_CANCEL
                            }
                            v.onTouchEvent(cancelEvent)
                            cancelEvent.recycle()
                            return@setOnTouchListener true
                        }
                        if (handledGesture) {
                            return@setOnTouchListener true
                        }

                        if (!latestSwipeDownEnabled.value) {
                            if (isSwipingDown) {
                                isSwipingDown = false
                                latestOnSwipeDragOffset.value(0f)
                            }
                            return@setOnTouchListener false
                        }
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                touchStartX = event.rawX
                                touchStartY = event.rawY
                                isSwipingDown = false
                                false
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = event.rawX - touchStartX
                                val dy = event.rawY - touchStartY
                                if (!isSwipingDown && dy > touchSlop * 2f && dy > abs(dx) * 1.4f) {
                                    isSwipingDown = true
                                    val cancelEvent = MotionEvent.obtain(event).apply {
                                        action = MotionEvent.ACTION_CANCEL
                                    }
                                    v.onTouchEvent(cancelEvent)
                                    cancelEvent.recycle()
                                }
                                if (isSwipingDown) {
                                    latestOnSwipeDragOffset.value(dy.coerceAtLeast(0f))
                                    true
                                } else {
                                    false
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                if (isSwipingDown) {
                                    val dy = event.rawY - touchStartY
                                    isSwipingDown = false
                                    latestOnSwipeDragOffset.value(0f)
                                    if (event.actionMasked == MotionEvent.ACTION_UP && dy >= dismissThresholdPx) {
                                        latestOnSwipeDown.value()
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    }

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadsImagesAutomatically = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = MOBILE_CHROME_UA
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            // Route YouTube's web fullscreen tap to our native fullscreen landscape player
                            callback?.onCustomViewHidden()
                            latestOnRequestFullscreen.value(true)
                        }

                        override fun onHideCustomView() {
                            latestOnRequestFullscreen.value(false)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString() ?: return true
                            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                return true
                            }
                            val host = request.url?.host?.lowercase() ?: return true
                            val isYouTube = host.endsWith("youtube.com") ||
                                host.endsWith("youtube-nocookie.com") ||
                                host.endsWith("youtu.be") ||
                                host.endsWith("googlevideo.com") ||
                                host.endsWith("ytimg.com") ||
                                host.endsWith("google.com") ||
                                host == BuildConfig.APPLICATION_ID
                            return !isYouTube
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            injectHook(view)
                        }

                        override fun doUpdateVisitedHistory(
                            view: WebView?,
                            url: String?,
                            isReload: Boolean
                        ) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            injectHook(view)
                        }
                    }

                    val bridge = YouTubeJsBridge(
                        mainHandler = mainHandler,
                        onReadyCallback = {
                            controller.markReady()
                            controller.setVolume(latestVolume, latestMuted)
                            controller.setPlaybackRate(latestRate)
                            controller.setQuality(latestQuality)
                            latestOnReady()
                        },
                        onStateCallback = { state ->
                            when (state) {
                                1 -> latestOnPlayingChanged(true)
                                2 -> latestOnPlayingChanged(false)
                                0 -> {
                                    latestOnPlayingChanged(false)
                                    latestOnEnded()
                                }
                            }
                        },
                        onProgressCallback = { t, d ->
                            latestOnProgress(t, d)
                        },
                        onErrorCallback = { code ->
                            latestOnPlayingChanged(false)
                            latestOnError(code)
                        }
                    )
                    addJavascriptInterface(bridge, "AndroidBridge")
                    controller.attach(this, safeInitialId, directYouTubeMode, isShort)
                    activeWebView = this

                    if (directYouTubeMode) {
                        val initialUrl = if (isShort) {
                            "https://m.youtube.com/watch?v=$safeInitialId&feature=share"
                        } else {
                            "https://m.youtube.com/watch?v=$safeInitialId"
                        }
                        loadUrl(initialUrl)
                    } else {
                        val html = buildNoCookieEmbedHtml(
                            appOrigin = EMBED_ORIGIN,
                            initialVideoId = safeInitialId,
                            initialQuality = quality.key
                        )
                        loadDataWithBaseURL(EMBED_ORIGIN, html, "text/html", "utf-8", null)
                    }
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppYouTubeSearchWebView(
    query: String,
    onSelectVideoId: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnSelect by rememberUpdatedState(onSelectVideoId)
    val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
    val searchUrl = "https://m.youtube.com/results?search_query=$encodedQuery&hl=vi&gl=VN"

    var searchWebView: WebView? = null

    DisposableEffect(Unit) {
        onDispose {
            searchWebView?.let { wv ->
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.removeJavascriptInterface("SearchBridge")
                wv.destroy()
            }
            searchWebView = null
        }
    }

    LaunchedEffect(searchUrl) {
        searchWebView?.loadUrl(searchUrl)
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            val mainHandler = Handler(Looper.getMainLooper())
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(Color.parseColor("#0F0F0F"))

                val webView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    loadsImagesAutomatically = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = MOBILE_CHROME_UA
                }
                webChromeClient = WebChromeClient()
                addJavascriptInterface(
                    InAppSearchBridge(mainHandler) { id -> latestOnSelect(id) },
                    "SearchBridge"
                )
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString() ?: return true
                        if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            return true
                        }
                        val pickedId = extractYouTubeId(url)
                        if (pickedId != null) {
                            latestOnSelect(pickedId)
                            return true
                        }
                        val host = request.url?.host?.lowercase() ?: return true
                        return !(host.endsWith("youtube.com") || host.endsWith("google.com"))
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(IN_APP_SEARCH_INTERCEPT_JS, null)
                    }
                }

                searchWebView = this
                loadUrl(searchUrl)
            }
        }
    )
}

/**
 * Unified Direct YouTube + Shorts DOM cleaner & playback bridge.
 * Fixes v1.4 Shorts black-screen bug: never places an empty #player-container-id over
 * /shorts/ players, picks the active <video> across Shorts reel sequences, and cleanly
 * hides mobile YouTube chrome & Shorts overlay buttons.
 */
private fun buildDirectYouTubeHookJs(
    initialRate: Float,
    initialVol: Int,
    initialMuted: Boolean
): String = """
(function() {
  // 1. Spoof Page Visibility API so m.youtube.com NEVER pauses audio when screen turns off or app goes to background
  if (!window.__myTubeVisibilityPatched) {
    window.__myTubeVisibilityPatched = true;
    try {
      Object.defineProperty(Document.prototype, 'hidden', { get: function() { return false; }, configurable: true });
      Object.defineProperty(Document.prototype, 'webkitHidden', { get: function() { return false; }, configurable: true });
      Object.defineProperty(Document.prototype, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
      Object.defineProperty(Document.prototype, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
    } catch (e) {}
    try {
      Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
      Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
    } catch (e) {}
    var blockEvent = function(ev) {
      try {
        ev.stopImmediatePropagation();
        ev.stopPropagation();
      } catch (e) {}
    };
    window.addEventListener('visibilitychange', blockEvent, true);
    document.addEventListener('visibilitychange', blockEvent, true);
    document.addEventListener('webkitvisibilitychange', blockEvent, true);
    window.addEventListener('pagehide', blockEvent, true);
    window.addEventListener('blur', blockEvent, true);
    window.__myTubeLastTouchMs = 0;
    document.addEventListener('touchstart', function() { window.__myTubeLastTouchMs = Date.now(); }, true);
    document.addEventListener('click', function() { window.__myTubeLastTouchMs = Date.now(); }, true);
  }

  var isShortsRoute = (location.pathname || '').indexOf('/shorts/') >= 0;

  var existingStyle = document.getElementById('mytube-direct-style');
  if (existingStyle) existingStyle.remove();

  var style = document.createElement('style');
  style.id = 'mytube-direct-style';
  style.textContent = isShortsRoute ? `
    html, body {
      margin: 0 !important;
      padding: 0 !important;
      background: #000 !important;
      overflow: hidden !important;
      height: 100vh !important;
      width: 100vw !important;
    }
    ytm-mobile-topbar-renderer,
    .mobile-topbar-header,
    ytm-pivot-bar-renderer,
    ytm-mealbar-promo-renderer,
    ytm-upsell-dialog-renderer,
    tp-yt-paper-dialog,
    .open-in-app-button,
    reel-player-overlay-renderer,
    .reel-player-overlay-actions,
    .reel-player-header-renderer,
    ytm-reel-player-overlay-renderer,
    .shorts-overlay-container,
    ytm-shorts-lockup-view-model {
      display: none !important;
      visibility: hidden !important;
    }
    #shorts-player,
    .reel-video-in-sequence[is-active],
    ytm-shorts-player,
    .html5-video-player {
      position: fixed !important;
      top: 0 !important;
      left: 0 !important;
      right: 0 !important;
      bottom: 0 !important;
      width: 100vw !important;
      height: 100vh !important;
      margin: 0 !important;
      padding: 0 !important;
      background: #000 !important;
      z-index: 9998 !important;
    }
    video.mytube-active-video {
      position: fixed !important;
      top: 0 !important;
      left: 0 !important;
      width: 100vw !important;
      height: 100vh !important;
      object-fit: contain !important;
      background: #000 !important;
      z-index: 9999 !important;
      display: block !important;
      visibility: visible !important;
    }
  ` : `
    html, body {
      margin: 0 !important;
      padding: 0 !important;
      background: #000 !important;
      overflow: hidden !important;
      height: 100vh !important;
      width: 100vw !important;
    }
    ytm-mobile-topbar-renderer,
    .mobile-topbar-header,
    ytm-pivot-bar-renderer,
    ytm-watch-below-the-player,
    ytm-item-section-renderer,
    ytm-promoted-sparkles-web-renderer,
    ytm-mealbar-promo-renderer,
    ytm-upsell-dialog-renderer,
    tp-yt-paper-dialog,
    .open-in-app-button,
    .ytm-autonav-bar,
    ytm-companion-slot {
      display: none !important;
      visibility: hidden !important;
    }
    #player-container-id,
    .player-container,
    #player,
    #movie_player,
    .html5-video-player {
      position: fixed !important;
      top: 0 !important;
      left: 0 !important;
      right: 0 !important;
      bottom: 0 !important;
      width: 100vw !important;
      height: 100vh !important;
      max-height: 100vh !important;
      margin: 0 !important;
      padding: 0 !important;
      background: #000 !important;
      z-index: 9999 !important;
    }
    video.html5-main-video, video.mytube-active-video {
      width: 100vw !important;
      height: 100vh !important;
      object-fit: contain !important;
      top: 0 !important;
      left: 0 !important;
    }
  `;
  document.head.appendChild(style);

  function getActiveVideo() {
    var activeReelVideo = document.querySelector('[is-active] video');
    if (activeReelVideo && (activeReelVideo.currentSrc || activeReelVideo.src || activeReelVideo.readyState > 0)) {
      return activeReelVideo;
    }
    var videos = Array.prototype.slice.call(document.querySelectorAll('video'));
    var best = null;
    var bestScore = -1;
    for (var i = 0; i < videos.length; i++) {
      var v = videos[i];
      if (!v.isConnected) continue;
      var score = 0;
      if (v.classList && v.classList.contains('html5-main-video')) score += 4;
      if (v.currentSrc || v.src) score += 5;
      if (v.readyState >= 2) score += 6;
      if (v.videoWidth > 0) score += 4;
      if (!v.paused && !v.ended) score += 8;
      if (score > bestScore) {
        bestScore = score;
        best = v;
      }
    }
    return best || document.querySelector('video.html5-main-video') || document.querySelector('video');
  }

  var hookedVideo = null;
  var readyNotified = false;
  var desiredRate = $initialRate;
  var desiredVol = ${initialVol / 100.0};
  var desiredMuted = $initialMuted;
  var playAttemptCount = 0;
  var lastResumeAttemptMs = 0;
  if (typeof window.__myTubeUserPaused !== 'boolean') {
    window.__myTubeUserPaused = false;
  }

  function applySettings(v) {
    if (!v) return;
    try {
      v.playsInline = true;
      v.setAttribute('playsinline', '');
      v.setAttribute('webkit-playsinline', '');
      if (Math.abs(v.playbackRate - desiredRate) > 0.01) v.playbackRate = desiredRate;
      v.volume = Math.max(0, Math.min(1, desiredVol));
      v.muted = desiredMuted;
    } catch (e) {}
  }

  function hookVideo() {
    var v = getActiveVideo();
    if (!v) return;

    // Mark active video so Shorts CSS promotes ONLY the live video element
    try {
      var all = document.querySelectorAll('video.mytube-active-video');
      for (var i = 0; i < all.length; i++) {
        if (all[i] !== v) all[i].classList.remove('mytube-active-video');
      }
      if (!v.classList.contains('mytube-active-video')) {
        v.classList.add('mytube-active-video');
      }
    } catch (e) {}

    if (v !== hookedVideo || !hookedVideo.isConnected) {
      hookedVideo = v;
      playAttemptCount = 0;
      window.__myTubeUserPaused = false;
      applySettings(v);
      if (!v.__myTubeListenersAttached) {
        v.__myTubeListenersAttached = true;
        v.addEventListener('play', function() {
          window.__myTubeUserPaused = false;
          if (window.AndroidBridge) window.AndroidBridge.onStateChange(1);
        });
        v.addEventListener('playing', function() {
          window.__myTubeUserPaused = false;
          if (window.AndroidBridge) window.AndroidBridge.onStateChange(1);
        });
        v.addEventListener('pause', function() {
          var sinceTouch = Date.now() - (window.__myTubeLastTouchMs || 0);
          // If YouTube/Chromium silently paused playback in background without any user touch or myTubePause(), auto-resume!
          if (!window.__myTubeUserPaused && !v.ended && v.currentTime > 0.3 && sinceTouch > 900) {
            setTimeout(function() {
              if (!window.__myTubeUserPaused && v.paused && !v.ended) {
                try {
                  var p = v.play();
                  if (p && p.catch) p.catch(function(){});
                } catch (e) {}
              }
            }, 220);
          } else if (sinceTouch <= 900) {
            window.__myTubeUserPaused = true;
          }
          if (window.AndroidBridge) window.AndroidBridge.onStateChange(2);
        });
        v.addEventListener('ended', function() {
          if (window.AndroidBridge) window.AndroidBridge.onStateChange(0);
        });
      }
      if (!readyNotified) {
        readyNotified = true;
        if (window.AndroidBridge) window.AndroidBridge.onReady();
      }
    }

    // Ensure initial autoplay starts cleanly on both Watch and Shorts
    if (v.paused && !v.ended && !window.__myTubeUserPaused && playAttemptCount < 6 && v.currentTime < 0.25) {
      playAttemptCount++;
      try {
        var playPromise = v.play();
        if (playPromise && playPromise.catch) {
          playPromise.catch(function() {
            var bigPlay = document.querySelector('.ytp-large-play-button, .ytp-play-button, button[aria-label="Play"], button[aria-label="Phát"]');
            if (bigPlay) bigPlay.click();
          });
        }
      } catch (e) {}
    }

    // Background anti-60s-cutoff watchdog: resume if silently paused while user did not pause
    var nowMs = Date.now();
    if (!window.__myTubeUserPaused && v.paused && !v.ended && v.currentTime > 0.3 && (nowMs - lastResumeAttemptMs) > 1500) {
      lastResumeAttemptMs = nowMs;
      try {
        var resumeP = v.play();
        if (resumeP && resumeP.catch) resumeP.catch(function(){});
      } catch (e) {}
    }

    // Auto-dismiss unmute, skip-ad, and "Continue watching?" confirm dialogs
    try {
      var unmuteBtn = document.querySelector('.ytp-unmute');
      if (unmuteBtn && unmuteBtn.offsetParent !== null && !desiredMuted) {
        unmuteBtn.click();
      }
      var skipAd = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button');
      if (skipAd) skipAd.click();
      var confirmBtn = document.querySelector('yt-confirm-dialog-renderer #confirm-button button, ytm-confirm-dialog-renderer button[aria-label="Yes"], ytm-confirm-dialog-renderer button[aria-label="Có"]');
      if (confirmBtn) confirmBtn.click();
    } catch (e) {}

    try {
      var t = isFinite(v.currentTime) ? v.currentTime : 0;
      var d = isFinite(v.duration) ? v.duration : 0;
      if (window.AndroidBridge) {
        window.AndroidBridge.onProgress(t, d);
        if (!v.paused && !v.ended) {
          window.AndroidBridge.onStateChange(1);
        }
      }
    } catch (e) {}
  }

  window.myTubePlay = function() {
    window.__myTubeUserPaused = false;
    var v = getActiveVideo();
    if (v) {
      try {
        var p = v.play();
        if (p && p.catch) p.catch(function(){});
      } catch (e) {}
    }
  };

  window.myTubePause = function() {
    window.__myTubeUserPaused = true;
    var v = getActiveVideo();
    if (v) { try { v.pause(); } catch (e) {} }
  };

  window.myTubeSeekTo = function(sec) {
    var v = getActiveVideo();
    if (v) { try { v.currentTime = sec; } catch (e) {} }
  };

  window.myTubeSeekBy = function(delta) {
    var v = getActiveVideo();
    if (v) {
      try {
        var dur = isFinite(v.duration) && v.duration > 0 ? v.duration : 1e9;
        var next = Math.max(0, Math.min(dur, (v.currentTime || 0) + delta));
        v.currentTime = next;
      } catch (e) {}
    }
  };

  window.myTubeSetRate = function(rate) {
    desiredRate = rate;
    var v = getActiveVideo();
    if (v) { try { v.playbackRate = rate; } catch (e) {} }
  };

  window.myTubeSetVolume = function(vol, muted) {
    desiredVol = Math.max(0, Math.min(1, vol / 100.0));
    desiredMuted = !!muted;
    var v = getActiveVideo();
    if (v) {
      try {
        v.volume = desiredVol;
        v.muted = desiredMuted;
      } catch (e) {}
    }
  };

  window.myTubeSetQuality = function(q) {};

  if (window.__myTubeInterval) clearInterval(window.__myTubeInterval);
  hookVideo();
  window.__myTubeInterval = setInterval(hookVideo, 450);
})();
""".trimIndent()

private const val IN_APP_SEARCH_INTERCEPT_JS = """
(function() {
  if (!document.getElementById('mytube-search-style')) {
    var style = document.createElement('style');
    style.id = 'mytube-search-style';
    style.textContent = `
      ytm-mobile-topbar-renderer,
      .mobile-topbar-header,
      ytm-pivot-bar-renderer,
      ytm-mealbar-promo-renderer,
      ytm-upsell-dialog-renderer,
      .open-in-app-button {
        display: none !important;
      }
      body { padding-top: 0 !important; }
    `;
    document.head.appendChild(style);
  }
  function extractId(href) {
    if (!href) return null;
    var m = href.match(/(?:watch\?.*v=|shorts\/|youtu\.be\/)([a-zA-Z0-9_-]{11})/);
    return m ? m[1] : null;
  }
  if (!window.__myTubeSearchHooked) {
    window.__myTubeSearchHooked = true;
    document.addEventListener('click', function(e) {
      var a = e.target && e.target.closest ? e.target.closest('a') : null;
      if (!a) return;
      var id = extractId(a.href || a.getAttribute('href'));
      if (id && window.SearchBridge) {
        e.preventDefault();
        e.stopPropagation();
        window.SearchBridge.onVideoSelected(id);
      }
    }, true);
  }
})();
"""

private fun buildNoCookieEmbedHtml(
    appOrigin: String,
    initialVideoId: String,
    initialQuality: String
): String {
    val iframeSrc =
        "https://www.youtube-nocookie.com/embed/$initialVideoId?enablejsapi=1&playsinline=1&rel=0&modestbranding=1&autoplay=1&fs=1&origin=$appOrigin&widget_referrer=$appOrigin"
    return """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="referrer" content="strict-origin-when-cross-origin" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>
    html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
    #player { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; }
  </style>
</head>
<body>
  <iframe
    id="player"
    src="$iframeSrc"
    referrerpolicy="strict-origin-when-cross-origin"
    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
    allowfullscreen
  ></iframe>
  <script>
    var player = null;
    var playerReady = false;
    var pendingVideo = null;
    var pendingQuality = '$initialQuality';
    var progressTimer = null;
    var tag = document.createElement('script');
    tag.src = 'https://www.youtube.com/iframe_api';
    document.getElementsByTagName('script')[0].parentNode.insertBefore(tag, document.getElementsByTagName('script')[0]);

    function onYouTubeIframeAPIReady() {
      player = new YT.Player('player', {
        events: {
          onReady: function(e) {
            playerReady = true;
            if (pendingVideo) {
              try { e.target.loadVideoById({ videoId: pendingVideo, suggestedQuality: pendingQuality }); } catch (err) {}
              pendingVideo = null;
            }
            if (window.AndroidBridge) window.AndroidBridge.onReady();
            if (progressTimer) clearInterval(progressTimer);
            progressTimer = setInterval(function() {
              if (!player || !playerReady) return;
              try {
                var t = player.getCurrentTime ? (player.getCurrentTime() || 0) : 0;
                var d = player.getDuration ? (player.getDuration() || 0) : 0;
                if (window.AndroidBridge) window.AndroidBridge.onProgress(t, d);
              } catch (err) {}
            }, 400);
          },
          onStateChange: function(e) { if (window.AndroidBridge) window.AndroidBridge.onStateChange(e.data); },
          onError: function(e) { if (window.AndroidBridge) window.AndroidBridge.onError(e.data); }
        }
      });
    }
    window.myTubeLoadVideo = function(videoId, quality) {
      pendingQuality = quality || 'default';
      if (player && playerReady && player.loadVideoById) {
        try { player.loadVideoById({ videoId: videoId, suggestedQuality: pendingQuality }); } catch (err) {}
      } else {
        pendingVideo = videoId;
      }
    };
    window.myTubePlay = function() { if (player && playerReady && player.playVideo) try { player.playVideo(); } catch (e) {} };
    window.myTubePause = function() { if (player && playerReady && player.pauseVideo) try { player.pauseVideo(); } catch (e) {} };
    window.myTubeSeekTo = function(sec) { if (player && playerReady && player.seekTo) try { player.seekTo(sec, true); } catch (e) {} };
    window.myTubeSeekBy = function(delta) {
      if (player && playerReady && player.getCurrentTime && player.seekTo) {
        try {
          var cur = player.getCurrentTime() || 0;
          var dur = player.getDuration ? (player.getDuration() || 1e9) : 1e9;
          player.seekTo(Math.max(0, Math.min(dur, cur + delta)), true);
        } catch (e) {}
      }
    };
    window.myTubeSetRate = function(rate) { if (player && playerReady && player.setPlaybackRate) try { player.setPlaybackRate(rate); } catch (e) {} };
    window.myTubeSetVolume = function(vol, muted) {
      if (player && playerReady) {
        try {
          if (player.setVolume) player.setVolume(vol);
          if (muted && player.mute) player.mute(); else if (!muted && player.unMute) player.unMute();
        } catch (e) {}
      }
    };
    window.myTubeSetQuality = function(q) { if (player && playerReady && q && q !== 'default' && player.setPlaybackQuality) try { player.setPlaybackQuality(q); } catch (e) {} };
  </script>
</body>
</html>
""".trimIndent()
}
