package com.camelos.app

import android.content.Context
import android.system.Os
import java.io.File
import java.io.FileOutputStream

class AudioEngine(private val ctx: Context) {
    private val paDir = File(ctx.filesDir, "pa")
    private val runDir = File(paDir, "run")
    private val stateDir = File(paDir, "state")
    private val tmpDir = File(ctx.filesDir, "tmp").apply { mkdirs() }
    private var proc: Process? = null

    private fun extractAssets(assetDir: String, outDir: File) {
        val list = ctx.assets.list(assetDir) ?: return
        if (list.isEmpty()) {
            outDir.parentFile?.mkdirs()
            ctx.assets.open(assetDir).use { ins -> FileOutputStream(outDir).use { ins.copyTo(it) } }
            runCatching { Os.chmod(outDir.absolutePath, 493) }
        } else {
            outDir.mkdirs()
            for (name in list) extractAssets("$assetDir/$name", File(outDir, name))
        }
    }

    fun start(): String {
        stop()
        val bin = File(paDir, "pulseaudio")
        if (!bin.exists() || !File(paDir, "modules/module-aaudio-sink.so").exists()) {
            extractAssets("pa", paDir)
        }
        runDir.mkdirs(); runCatching { Os.chmod(runDir.absolutePath, 448) }
        stateDir.mkdirs()
        val modDir = File(paDir, "modules")
        val logFile = File(tmpDir, "pa_native.log")

        val pb = ProcessBuilder(
            bin.absolutePath,
            "-n", "--disallow-exit", "--exit-idle-time=-1",
            "--dl-search-path=${modDir.absolutePath}",
            "--load=module-aaudio-sink",
            "--load=module-native-protocol-tcp listen=127.0.0.1 port=4713 auth-ip-acl=127.0.0.1 auth-anonymous=1",
            "--load=module-native-protocol-unix socket=${tmpDir.absolutePath}/pa.sock auth-anonymous=1"
        )
        pb.environment().apply {
            put("LD_LIBRARY_PATH", "${paDir.absolutePath}:${modDir.absolutePath}")
            put("HOME", paDir.absolutePath)
            put("TMPDIR", tmpDir.absolutePath)
            put("XDG_RUNTIME_DIR", runDir.absolutePath)
            put("PULSE_RUNTIME_PATH", runDir.absolutePath)
            put("PULSE_STATE_PATH", stateDir.absolutePath)
            put("PULSE_CONFIG_PATH", paDir.absolutePath)
        }
        pb.redirectErrorStream(true)
        pb.redirectOutput(logFile)
        proc = pb.start()
        return if (proc?.isAlive == true) "PA-AAudio:LIVE" else "PA-AAudio:ERR"
    }

    fun readLog(): String {
        val f = File(tmpDir, "pa_native.log")
        return if (f.exists()) f.readLines().takeLast(4).joinToString("\n") else ""
    }

    fun stop() {
        proc?.destroyForcibly()
        proc = null
    }
}
