package com.example.ui.player

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.LocalTrack
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.delay

class LocalPlayerController {
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared: Boolean = false

    fun attach(player: MediaPlayer) {
        mediaPlayer = player
        isPrepared = false
    }

    fun markPrepared() {
        isPrepared = true
    }

    fun detach() {
        isPrepared = false
        mediaPlayer = null
    }

    fun setSurface(surface: Surface?) {
        try {
            mediaPlayer?.setSurface(surface)
        } catch (_: Exception) {
        }
    }

    fun play() {
        val mp = mediaPlayer ?: return
        if (isPrepared && !mp.isPlaying) {
            try {
                mp.start()
            } catch (_: Exception) {
            }
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (isPrepared && mp.isPlaying) {
            try {
                mp.pause()
            } catch (_: Exception) {
            }
        }
    }

    fun seekTo(seconds: Double) {
        val mp = mediaPlayer ?: return
        if (isPrepared) {
            try {
                mp.seekTo((seconds * 1000.0).toInt().coerceAtLeast(0))
            } catch (_: Exception) {
            }
        }
    }

    fun setPlaybackRate(rate: Float) {
        val mp = mediaPlayer ?: return
        if (isPrepared) {
            try {
                val wasPlaying = mp.isPlaying
                mp.playbackParams = mp.playbackParams.setSpeed(rate.coerceIn(0.5f, 2.0f))
                if (!wasPlaying && mp.isPlaying) {
                    mp.pause()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun setVolume(volumePercent: Int, muted: Boolean) {
        val mp = mediaPlayer ?: return
        val level = if (muted) 0f else (volumePercent.coerceIn(0, 100) / 100f)
        try {
            mp.setVolume(level, level)
        } catch (_: Exception) {
        }
    }

    fun currentPositionSeconds(): Double {
        val mp = mediaPlayer ?: return 0.0
        return if (isPrepared) {
            try {
                mp.currentPosition / 1000.0
            } catch (_: Exception) {
                0.0
            }
        } else 0.0
    }

    fun durationSeconds(): Double {
        val mp = mediaPlayer ?: return 0.0
        return if (isPrepared) {
            try {
                val dur = mp.duration
                if (dur > 0) dur / 1000.0 else 0.0
            } catch (_: Exception) {
                0.0
            }
        } else 0.0
    }

    fun isPlaying(): Boolean {
        val mp = mediaPlayer ?: return false
        return try {
            isPrepared && mp.isPlaying
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun LocalMediaPlayerView(
    track: LocalTrack?,
    isPlaying: Boolean,
    playbackRate: Float,
    volume: Int,
    isMuted: Boolean,
    controller: LocalPlayerController,
    onPlayingChanged: (Boolean) -> Unit,
    onProgress: (Double, Double) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestOnPlayingChanged by rememberUpdatedState(onPlayingChanged)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnError by rememberUpdatedState(onError)
    val latestRate by rememberUpdatedState(playbackRate)
    val latestVolume by rememberUpdatedState(volume)
    val latestMuted by rememberUpdatedState(isMuted)

    var surfaceHolder by remember(track?.id) { mutableStateOf<Surface?>(null) }

    if (track == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF09090B)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.label_no_local_selected),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA1A1AA)
            )
        }
        return
    }

    DisposableEffect(track.id) {
        val mp = MediaPlayer()
        controller.attach(mp)
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(
                        if (track.isVideo) AudioAttributes.CONTENT_TYPE_MOVIE
                        else AudioAttributes.CONTENT_TYPE_MUSIC
                    )
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(context, Uri.parse(track.uriString))
            surfaceHolder?.let { if (track.isVideo) mp.setSurface(it) }
            mp.setOnPreparedListener { prepared ->
                controller.markPrepared()
                val vol = if (latestMuted) 0f else latestVolume / 100f
                prepared.setVolume(vol, vol)
                try {
                    prepared.playbackParams =
                        prepared.playbackParams.setSpeed(latestRate.coerceIn(0.5f, 2.0f))
                } catch (_: Exception) {
                }
                prepared.start()
                latestOnPlayingChanged(true)
                latestOnProgress(0.0, (prepared.duration.coerceAtLeast(0)) / 1000.0)
            }
            mp.setOnCompletionListener {
                latestOnPlayingChanged(false)
                latestOnEnded()
            }
            mp.setOnErrorListener { _, _, _ ->
                latestOnPlayingChanged(false)
                latestOnError("Không thể phát tệp ngoại tuyến này.")
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            latestOnPlayingChanged(false)
            latestOnError("Không thể mở tệp từ thiết bị. Vui lòng chọn lại tệp.")
        }

        onDispose {
            controller.detach()
            try {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(playbackRate, track.id) {
        controller.setPlaybackRate(playbackRate)
    }

    LaunchedEffect(volume, isMuted, track.id) {
        controller.setVolume(volume, isMuted)
    }

    LaunchedEffect(track.id) {
        while (true) {
            delay(400)
            val dur = controller.durationSeconds()
            val pos = controller.currentPositionSeconds()
            if (dur > 0.0 || pos > 0.0) {
                latestOnProgress(pos, dur)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF09090B)),
        contentAlignment = Alignment.Center
    ) {
        if (track.isVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                st: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                val s = Surface(st)
                                surfaceHolder = s
                                controller.setSurface(s)
                            }

                            override fun onSurfaceTextureSizeChanged(
                                st: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                controller.setSurface(null)
                                surfaceHolder?.release()
                                surfaceHolder = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                        }
                    }
                }
            )
        } else {
            val infiniteTransition = rememberInfiniteTransition(label = "discSpin")
            val spinAngle by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 12000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "spinAngle"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF23132B), Color(0xFF09090B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_audio_disc_art_1798551124856)
                    } else null

                    AsyncImage(
                        model = R.drawable.img_audio_disc_art_1798551124856,
                        contentDescription = stringResource(R.string.cd_audio_art),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .rotate(if (isPlaying) spinAngle else 0f)
                            .border(2.dp, RoseSoft.copy(alpha = 0.55f), CircleShape)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.label_offline_playing),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA1A1AA)
                    )
                }
            }
        }
    }
}
