package com.camelos.app

import android.app.Service
import android.content.Intent
import android.os.*
import android.system.Os
import android.view.Surface
import com.termux.x11.CmdEntryPoint
import java.io.File
import java.io.FileOutputStream

class X11Service : Service() {
    companion object {
        const val MSG_INIT = 1
        const val MSG_SURFACE = 2
        const val MSG_XFD = 3
        const val MSG_CURSOR_SURFACE = 5
        const val MSG_SURFACE_ACK = 6
    }

    private var cmd: CmdEntryPoint? = null
    private var client: Messenger? = null
    private var serverReady = false
    private var xfdSent = false
    private var queuedSurface: Surface? = null
    private var queuedCursor: Surface? = null

    private val handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            when (msg.what) {
                MSG_INIT -> { client = msg.replyTo; startX11() }
                MSG_SURFACE -> {
                    val s = getSurface(msg)
                    if (!serverReady) { queuedSurface = s; return }
                    cmd?.windowChanged(s)
                    if (s != null) runCatching { client?.send(Message.obtain(null, MSG_SURFACE_ACK)) }
                }
                MSG_CURSOR_SURFACE -> {
                    val s = getSurface(msg)
                    if (!serverReady) { queuedCursor = s; return }
                    cmd?.cursorWindowChanged(s)
                }
            }
        }
    }

    private fun getSurface(msg: Message): Surface? =
        if (Build.VERSION.SDK_INT >= 33) msg.data.getParcelable("surface", Surface::class.java)
        else @Suppress("DEPRECATION") msg.data.getParcelable("surface")

    private fun extractAssets(assetDir: String, outDir: File) {
        val list = assets.list(assetDir) ?: return
        if (list.isEmpty()) {
            outDir.parentFile?.mkdirs()
            assets.open(assetDir).use { ins -> FileOutputStream(outDir).use { ins.copyTo(it) } }
        } else {
            outDir.mkdirs()
            for (name in list) extractAssets("$assetDir/$name", File(outDir, name))
        }
    }

    private fun startX11() {
        if (cmd != null) { if (serverReady) sendXfdOnce(); return }
        val xkbDir = File(filesDir, "xkb")
        if (!File(xkbDir, "rules/evdev").exists()) extractAssets("xkb", xkbDir)

        val tmp = File(filesDir, "tmp").apply { mkdirs() }
        val x11Unix = File(tmp, ".X11-unix").apply { mkdirs() }
        File(x11Unix, "X0").delete()
        Os.setenv("TMPDIR", tmp.absolutePath, true)
        Os.setenv("XKB_CONFIG_ROOT", xkbDir.absolutePath, true)

        System.loadLibrary("Xlorie")
        cmd = CmdEntryPoint().apply { start(arrayOf(":0", "-ac", "-nolisten", "tcp")) }

        Thread {
            val x0 = File(x11Unix, "X0")
            for (i in 0 until 40) { if (x0.exists()) break; Thread.sleep(100) }
            Thread.sleep(150)
            handler.post {
                serverReady = true
                sendXfdOnce()
                queuedCursor?.let { cmd?.cursorWindowChanged(it); queuedCursor = null }
                queuedSurface?.let { s ->
                    cmd?.windowChanged(s)
                    queuedSurface = null
                    runCatching { client?.send(Message.obtain(null, MSG_SURFACE_ACK)) }
                }
            }
        }.start()
    }

    private fun sendXfdOnce() {
        if (xfdSent) return
        val pfd = cmd?.getXConnection() ?: return
        xfdSent = true
        val m = Message.obtain(null, MSG_XFD).apply { data = Bundle().apply { putParcelable("pfd", pfd) } }
        runCatching { client?.send(m) }
    }

    override fun onBind(intent: Intent?): IBinder = Messenger(handler).binder

    override fun onUnbind(intent: Intent?): Boolean {
        Process.killProcess(Process.myPid())
        return false
    }
}
