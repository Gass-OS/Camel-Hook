package com.camelos.app

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun CamelSplash(onFinished: () -> Unit) {
    var done by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun finishOnce() {
        if (!done) {
            done = true
            runCatching { player?.stop(); player?.release() }
            player = null
            onFinished()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { player?.stop(); player?.release() }
            player = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { finishOnce() }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val mp = MediaPlayer()
                            player = mp
                            runCatching {
                                mp.setDataSource(ctx, Uri.parse("android.resource://${ctx.packageName}/${R.raw.booting_animation}"))
                                mp.setSurface(Surface(st))
                                mp.setOnPreparedListener { m ->
                                    val vw = m.videoWidth.toFloat().coerceAtLeast(1f)
                                    val vh = m.videoHeight.toFloat().coerceAtLeast(1f)
                                    val scale = maxOf(w / vw, h / vh)
                                    val mtrx = Matrix().apply {
                                        setScale(scale * vw / w, scale * vh / h, w / 2f, h / 2f)
                                    }
                                    setTransform(mtrx)
                                    m.start()
                                }
                                mp.setOnCompletionListener { finishOnce() }
                                mp.setOnErrorListener { _, _, _ -> finishOnce(); true }
                                mp.prepareAsync()
                            }.onFailure { finishOnce() }
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            }
        )
        Text(
            text = "Tap to skip",
            color = Color(0x88FFFFFF),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }
}
