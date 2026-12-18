package com.camelos.app

import android.content.SharedPreferences
import java.io.File

data class GpuBackend(val name: String, val env: Map<String, String>, val dxvk: Boolean)
data class ProbeResult(val ok: Boolean, val log: String)

object GpuSelector {
    private val BAD = listOf("Failed to get a GL context", "vkCreateInstance failed",
        "Found no drivers", "err:d3d", "err:module")

    fun candidates(libs: File): List<GpuBackend> {
        val icd = "${libs.absolutePath}/freedreno_icd.json"
        return listOf(
            GpuBackend("system", emptyMap(), true),
            GpuBackend("turnip", mapOf("VK_ICD_FILENAMES" to icd, "VK_DRIVER_FILES" to icd), true),
            GpuBackend("zink", mapOf("GALLIUM_DRIVER" to "zink", "MESA_LOADER_DRIVER_OVERRIDE" to "zink",
                "VK_ICD_FILENAMES" to icd), false),
            GpuBackend("virgl", mapOf("GALLIUM_DRIVER" to "virpipe"), false),
            GpuBackend("llvmpipe", mapOf("GALLIUM_DRIVER" to "llvmpipe", "LIBGL_ALWAYS_SOFTWARE" to "1", "__GLX_VENDOR_LIBRARY_NAME" to "mesa", "LIBGL_DRIVERS_PATH" to libs.absolutePath), false)
        )
    }

    fun looksOk(r: ProbeResult) = r.ok && BAD.none { r.log.contains(it) }

    /** probe() runs the D3D test exe with the backend's env (timeout ~8s) and returns its result. */
    fun pick(libs: File, prefs: SharedPreferences, force: Boolean = false,
             probe: (GpuBackend) -> ProbeResult): GpuBackend {
        val all = candidates(libs)
        if (!force) prefs.getString("gpu_backend", null)?.let { n ->
            all.firstOrNull { it.name == n }?.let { return it }
        }
        val chosen = all.firstOrNull { looksOk(probe(it)) } ?: all.last()
        prefs.edit().putString("gpu_backend", chosen.name).apply()
        return chosen
    }

    fun current(ctx: android.content.Context, libs: File): GpuBackend {
        val profile = com.winlator.core.GpuAutoProfile.detect(ctx)
        val tier = profile.resolveActiveTier(ctx)
        return when (tier) {
            com.winlator.core.GpuAutoProfile.Tier.VIRGL_ZINK -> GpuBackend(
                "virgl-zink",
                mapOf("GALLIUM_DRIVER" to "zink", "LIBGL_DRIVERS_PATH" to libs.absolutePath),
                false
            )
            com.winlator.core.GpuAutoProfile.Tier.LLVMPIPE -> GpuBackend(
                "llvmpipe",
                mapOf("GALLIUM_DRIVER" to "llvmpipe", "LIBGL_ALWAYS_SOFTWARE" to "1", "LIBGL_DRIVERS_PATH" to libs.absolutePath),
                false
            )
            else -> GpuBackend("auto-${tier.id}", emptyMap(), true)
        }
    }
}
