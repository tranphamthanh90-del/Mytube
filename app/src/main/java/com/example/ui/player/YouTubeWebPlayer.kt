package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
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

class YouTubePlayerController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webViewRef: WeakReference<WebView>? = null
    @Volatile
    private var isDirectMode = true
    @Volatile
    private var isPlayerReady = false
    private var lastLoadedVideoId: String? = null

    fun attach(webView: WebView, initialVideoId: String, directMode: Boolean) {
        webViewRef = WeakReference(webView)
        isDirectMode = directMode
        isPlayerReady = false
        lastLoadedVideoId = initialVideoId
    }

    fun markReady() {
        isPlayerReady = true
    }

    fun detach() {
        isPlayerReady = false
        webViewRef = null
    }

    private fun eval(js: String) {
        mainHandler.post {
            val view = webViewRef?.get() ?: return@post
            view.evaluateJavascript(js, null)
        }
    }

    fun loadVideo(videoId: String, quality: QualityId) {
        if (!SAFE_VIDEO_ID.matches(videoId)) return
        if (videoId == lastLoadedVideoId && isPlayerReady) return
        lastLoadedVideoId = videoId
        if (isDirectMode) {
            mainHandler.post {
                val view = webViewRef?.get() ?: return@post
                view.loadUrl("https://m.youtube.com/watch?v=$videoId")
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
    onSwipeDragOffset: (Float) -> Unit = {},
    onSwipeDownToMinimize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // useNoCookie == true => Direct YouTube Mobile Engine (m.youtube.com/watch) - plays ALL videos with zero embed blocks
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
    val latestOnSwipeDragOffset = rememberUpdatedState(onSwipeDragOffset)
    val latestOnSwipeDown = rememberUpdatedState(onSwipeDownToMinimize)

    LaunchedEffect(videoId, quality, directYouTubeMode) {
        controller.loadVideo(videoId, quality)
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
        var activeWebView: WebView? = null

        DisposableEffect(directYouTubeMode) {
            onDispose {
                controller.detach()
                activeWebView?.let { wv ->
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

                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)

                    val webView = this
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webView, true)
                    }

                    // Detect downward swipe directly on the video stage to dock into MiniPlayer
                    var touchStartX = 0f
                    var touchStartY = 0f
                    var isSwipingDown = false
                    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
                    val dismissThresholdPx = 72f * context.resources.displayMetrics.density

                    setOnTouchListener { v, event ->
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
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString() ?: return true
                            // Never allow intent://, vnd.youtube://, or external Chrome launches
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
                            if (directYouTubeMode && view != null) {
                                view.evaluateJavascript(
                                    buildDirectYouTubeHookJs(
                                        initialRate = latestRate,
                                        initialVol = latestVolume,
                                        initialMuted = latestMuted
                                    ),
                                    null
                                )
                            }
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
                    controller.attach(this, safeInitialId, directYouTubeMode)
                    activeWebView = this

                    if (directYouTubeMode) {
                        loadUrl("https://m.youtube.com/watch?v=$safeInitialId")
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

private fun buildDirectYouTubeHookJs(
    initialRate: Float,
    initialVol: Int,
    initialMuted: Boolean
): String = """
(function() {
  if (!document.getElementById('mytube-direct-style')) {
    var style = document.createElement('style');
    style.id = 'mytube-direct-style';
    style.textContent = `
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
      video.html5-main-video, video {
        width: 100vw !important;
        height: 100vh !important;
        object-fit: contain !important;
        top: 0 !important;
        left: 0 !important;
      }
    `;
    document.head.appendChild(style);
  }

  function getVideo() {
    return document.querySelector('video.html5-main-video') || document.querySelector('video');
  }

  var hookedVideo = null;
  var readyNotified = false;
  var desiredRate = $initialRate;
  var desiredVol = ${initialVol / 100.0};
  var desiredMuted = $initialMuted;

  function applySettings(v) {
    if (!v) return;
    try {
      if (Math.abs(v.playbackRate - desiredRate) > 0.01) v.playbackRate = desiredRate;
      v.volume = Math.max(0, Math.min(1, desiredVol));
      v.muted = desiredMuted;
    } catch (e) {}
  }

  function hookVideo() {
    var v = getVideo();
    if (!v) return;
    if (v !== hookedVideo) {
      hookedVideo = v;
      applySettings(v);
      v.addEventListener('play', function() {
        if (window.AndroidBridge) window.AndroidBridge.onStateChange(1);
      });
      v.addEventListener('playing', function() {
        if (window.AndroidBridge) window.AndroidBridge.onStateChange(1);
      });
      v.addEventListener('pause', function() {
        if (window.AndroidBridge) window.AndroidBridge.onStateChange(2);
      });
      v.addEventListener('ended', function() {
        if (window.AndroidBridge) window.AndroidBridge.onStateChange(0);
      });
      if (!readyNotified) {
        readyNotified = true;
        if (window.AndroidBridge) window.AndroidBridge.onReady();
      }
      try {
        var playPromise = v.play();
        if (playPromise && playPromise.catch) playPromise.catch(function(){});
      } catch (e) {}
    }

    // Dismiss YouTube unmute / play overlay buttons automatically if shown
    try {
      var unmuteBtn = document.querySelector('.ytp-unmute');
      if (unmuteBtn && unmuteBtn.offsetParent !== null && !desiredMuted) {
        unmuteBtn.click();
      }
      var skipAd = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button');
      if (skipAd) skipAd.click();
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
    var v = getVideo();
    if (v) {
      try {
        var p = v.play();
        if (p && p.catch) p.catch(function(){});
      } catch (e) {}
    }
  };

  window.myTubePause = function() {
    var v = getVideo();
    if (v) { try { v.pause(); } catch (e) {} }
  };

  window.myTubeSeekTo = function(sec) {
    var v = getVideo();
    if (v) { try { v.currentTime = sec; } catch (e) {} }
  };

  window.myTubeSetRate = function(rate) {
    desiredRate = rate;
    var v = getVideo();
    if (v) { try { v.playbackRate = rate; } catch (e) {} }
  };

  window.myTubeSetVolume = function(vol, muted) {
    desiredVol = Math.max(0, Math.min(1, vol / 100.0));
    desiredMuted = !!muted;
    var v = getVideo();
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
