package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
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
import com.example.data.model.QualityId
import java.lang.ref.WeakReference

private val SAFE_VIDEO_ID = Regex("^[a-zA-Z0-9_-]{11}$")

class YouTubePlayerController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webViewRef: WeakReference<WebView>? = null
    @Volatile
    private var isPlayerReady = false
    private var lastLoadedVideoId: String? = null

    fun attach(webView: WebView, initialVideoId: String) {
        webViewRef = WeakReference(webView)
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
        eval("window.myTubeLoadVideo('$videoId', '${quality.key}');")
    }

    fun play() {
        eval("window.myTubePlay();")
    }

    fun pause() {
        eval("window.myTubePause();")
    }

    fun seekTo(seconds: Double) {
        val safeSec = seconds.coerceAtLeast(0.0)
        eval("window.myTubeSeekTo($safeSec);")
    }

    fun setPlaybackRate(rate: Float) {
        val safeRate = rate.coerceIn(0.25f, 2.0f)
        eval("window.myTubeSetRate($safeRate);")
    }

    fun setVolume(volumePercent: Int, muted: Boolean) {
        val safeVol = volumePercent.coerceIn(0, 100)
        eval("window.myTubeSetVolume($safeVol, $muted);")
    }

    fun setQuality(quality: QualityId) {
        eval("window.myTubeSetQuality('${quality.key}');")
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

@SuppressLint("SetJavaScriptEnabled")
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
    modifier: Modifier = Modifier
) {
    val latestOnReady by rememberUpdatedState(onReady)
    val latestOnPlayingChanged by rememberUpdatedState(onPlayingChanged)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnError by rememberUpdatedState(onError)
    val latestQuality by rememberUpdatedState(quality)
    val latestRate by rememberUpdatedState(playbackRate)
    val latestVolume by rememberUpdatedState(volume)
    val latestMuted by rememberUpdatedState(isMuted)

    LaunchedEffect(videoId, quality) {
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

    key(useNoCookie) {
        var activeWebView: WebView? = null

        DisposableEffect(useNoCookie) {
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
                val hostUrl = if (useNoCookie) {
                    "https://www.youtube-nocookie.com"
                } else {
                    "https://www.youtube.com"
                }
                val safeInitialId = if (SAFE_VIDEO_ID.matches(videoId)) videoId else "LXb3EKWsInQ"

                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        loadsImagesAutomatically = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()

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
                    controller.attach(this, safeInitialId)
                    activeWebView = this

                    val html = buildYouTubeIframeHtml(
                        hostUrl = hostUrl,
                        initialVideoId = safeInitialId,
                        initialQuality = quality.key
                    )
                    loadDataWithBaseURL(hostUrl, html, "text/html", "utf-8", null)
                }
            }
        )
    }
}

private fun buildYouTubeIframeHtml(
    hostUrl: String,
    initialVideoId: String,
    initialQuality: String
): String = """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>
    html, body {
      margin: 0;
      padding: 0;
      width: 100%;
      height: 100%;
      background-color: #000000;
      overflow: hidden;
    }
    #player {
      position: fixed;
      top: 0;
      left: 0;
      width: 100%;
      height: 100%;
    }
  </style>
</head>
<body>
  <div id="player"></div>
  <script>
    var player = null;
    var playerReady = false;
    var pendingVideo = null;
    var pendingQuality = '$initialQuality';
    var progressTimer = null;

    var tag = document.createElement('script');
    tag.src = 'https://www.youtube.com/iframe_api';
    var firstScriptTag = document.getElementsByTagName('script')[0];
    firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

    function onYouTubeIframeAPIReady() {
      player = new YT.Player('player', {
        host: '$hostUrl',
        width: '100%',
        height: '100%',
        videoId: '$initialVideoId',
        playerVars: {
          autoplay: 1,
          playsinline: 1,
          rel: 0,
          modestbranding: 1,
          enablejsapi: 1,
          fs: 1,
          origin: '$hostUrl'
        },
        events: {
          onReady: function(e) {
            playerReady = true;
            if (pendingVideo) {
              try {
                e.target.loadVideoById({ videoId: pendingVideo, suggestedQuality: pendingQuality });
              } catch (err) {}
              pendingVideo = null;
            }
            if (window.AndroidBridge) {
              window.AndroidBridge.onReady();
            }
            if (progressTimer) clearInterval(progressTimer);
            progressTimer = setInterval(function() {
              if (!player || !playerReady) return;
              try {
                var t = player.getCurrentTime ? (player.getCurrentTime() || 0) : 0;
                var d = player.getDuration ? (player.getDuration() || 0) : 0;
                if (window.AndroidBridge) {
                  window.AndroidBridge.onProgress(t, d);
                }
              } catch (err) {}
            }, 400);
          },
          onStateChange: function(e) {
            if (window.AndroidBridge) {
              window.AndroidBridge.onStateChange(e.data);
            }
          },
          onError: function(e) {
            if (window.AndroidBridge) {
              window.AndroidBridge.onError(e.data);
            }
          }
        }
      });
    }

    window.myTubeLoadVideo = function(videoId, quality) {
      pendingQuality = quality || 'default';
      if (player && playerReady && player.loadVideoById) {
        try {
          player.loadVideoById({ videoId: videoId, suggestedQuality: pendingQuality });
        } catch (err) {}
      } else {
        pendingVideo = videoId;
      }
    };

    window.myTubePlay = function() {
      if (player && playerReady && player.playVideo) {
        try { player.playVideo(); } catch (err) {}
      }
    };

    window.myTubePause = function() {
      if (player && playerReady && player.pauseVideo) {
        try { player.pauseVideo(); } catch (err) {}
      }
    };

    window.myTubeSeekTo = function(sec) {
      if (player && playerReady && player.seekTo) {
        try { player.seekTo(sec, true); } catch (err) {}
      }
    };

    window.myTubeSetRate = function(rate) {
      if (player && playerReady && player.setPlaybackRate) {
        try { player.setPlaybackRate(rate); } catch (err) {}
      }
    };

    window.myTubeSetVolume = function(vol, muted) {
      if (player && playerReady) {
        try {
          if (player.setVolume) player.setVolume(vol);
          if (muted && player.mute) player.mute();
          else if (!muted && player.unMute) player.unMute();
        } catch (err) {}
      }
    };

    window.myTubeSetQuality = function(q) {
      if (player && playerReady && q && q !== 'default' && player.setPlaybackQuality) {
        try { player.setPlaybackQuality(q); } catch (err) {}
      }
    };
  </script>
</body>
</html>
""".trimIndent()
