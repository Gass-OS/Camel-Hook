package com.camelos.app

import android.content.Context
import android.widget.FrameLayout
import com.winlator.widget.TouchpadView
import com.winlator.widget.XServerView
import com.winlator.xconnector.UnixSocketConfig
import com.winlator.xenvironment.components.SysVSharedMemoryComponent
import com.winlator.xenvironment.components.XServerComponent
import com.winlator.xserver.ScreenInfo
import com.winlator.xserver.XServer

/** Winlator's Java X server for the bionic Wine. Sockets live in files/tmp, like Lorie's did. */
class BionicXServer(ctx: Context, width: Int, height: Int) {
    val xServer = XServer(null, ScreenInfo(width, height))
    val view = XServerView(ctx, xServer)
    val touchpad = TouchpadView(ctx, xServer, true)
    val root = FrameLayout(ctx).apply { addView(view); addView(touchpad) }
    private val base = ctx.filesDir.path
    private val shm = SysVSharedMemoryComponent(xServer, UnixSocketConfig.create(base, UnixSocketConfig.SYSVSHM_SERVER_PATH))
    private val x11 = XServerComponent(xServer, UnixSocketConfig.create(base, UnixSocketConfig.XSERVER_PATH))

    init { xServer.setRenderer(view.renderer) }
    fun start() { shm.start(); x11.start() }
    fun stop() { x11.stop(); shm.stop() }
}
