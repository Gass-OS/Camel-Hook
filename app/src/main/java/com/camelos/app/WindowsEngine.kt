package com.camelos.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

class WindowsEngine(private val ctx: Context) {
    val baseDir = File(ctx.filesDir, "winlator").apply { mkdirs() }
    val wineDir = File(baseDir, "wine").apply { mkdirs() }
    val prefixDir = File(baseDir, "prefix").apply { mkdirs() }
    val libsDir = File(baseDir, "libs").apply { mkdirs() }
    val appsDir = File(baseDir, "apps").apply { mkdirs() }
    val tmpDir = File(ctx.filesDir, "tmp").apply { mkdirs() }

    fun ensureBionicLibs() {
        val marker = File(libsDir, ".v18_done")
        if (marker.exists() && File(libsDir, "libfreetype.so").exists() && File(libsDir, "xz").exists()) return
        val list = ctx.assets.list("wine_libs") ?: emptyArray()
        for (name in list) {
            val out = File(libsDir, name)
            ctx.assets.open("wine_libs/$name").use { ins -> FileOutputStream(out).use { ins.copyTo(it) } }
            runCatching { Os.chmod(out.absolutePath, 493) }
        }
        val links = mapOf(
            "libfreetype.so.6" to "libfreetype.so",
            "libfontconfig.so.1" to "libfontconfig.so",
            "libX11.so.6" to "libX11.so",
            "libXext.so.6" to "libXext.so",
            "libXrender.so.1" to "libXrender.so",
            "libXrandr.so.2" to "libXrandr.so",
            "libXcursor.so.1" to "libXcursor.so",
            "libXfixes.so.3" to "libXfixes.so",
            "libXi.so.6" to "libXi.so",
            "libXxf86vm.so.1" to "libXxf86vm.so",
            "libXcomposite.so.1" to "libXcomposite.so",
            "libXdamage.so.1" to "libXdamage.so",
            "libXinerama.so.1" to "libXinerama.so",
            "libxcb.so.1" to "libxcb.so",
            "libXau.so.6" to "libXau.so",
            "libXdmcp.so.6" to "libXdmcp.so",
            "zink_dri.so" to "libdril_dri.so",
            "kgsl_dri.so" to "libdril_dri.so",
            "swrast_dri.so" to "libdril_dri.so",
            "virpipe_dri.so" to "libdril_dri.so",
            "llvmpipe_dri.so" to "libdril_dri.so",
            "libEGL.so" to "libEGL.so.1",
            "libEGL_mesa.so" to "libEGL_mesa.so.0",
            "libGL.so" to "libGL.so.1",
            "libGLX.so" to "libGLX.so.0",
            "libGLX_mesa.so" to "libGLX_mesa.so.0",
            "libGLdispatch.so" to "libGLdispatch.so.0",
            "libvulkan.so" to "libvulkan.so.1"
        )
        links.forEach { (lnk, target) ->
            val f = File(libsDir, lnk)
            runCatching { Files.deleteIfExists(f.toPath()); Os.symlink(target, f.absolutePath) }
        }
        File(libsDir, "freedreno_icd.json").writeText(
            """{"file_format_version":"1.0.1","ICD":{"library_path":"${libsDir.absolutePath}/libvulkan_freedreno.so","api_version":"1.4.359"}}"""
        )
        File(libsDir, "fonts.conf").writeText(
            "<fontconfig><dir>/system/fonts</dir><cachedir>${tmpDir.absolutePath}/fc</cachedir></fontconfig>\n"
        )
        val tLink = File(ctx.dataDir, "t")
        runCatching { Files.deleteIfExists(tLink.toPath()); Os.symlink(tmpDir.absolutePath, tLink.absolutePath) }
        marker.writeText("ok")
    }

    fun wineBin(): File? {
        val exact = listOf(File(wineDir, "bin/wine"), File(wineDir, "bin/wine64"))
        return exact.firstOrNull { it.exists() }
            ?: wineDir.walkTopDown().maxDepth(3).firstOrNull { it.name == "wine" && it.isFile }
    }

    fun isWineReady() = wineBin() != null
    fun hasFex() = wineDir.walkTopDown().maxDepth(5).any { it.name.contains("fex", true) && it.extension == "dll" }
    fun hasDxvk() = File(prefixDir, "drive_c/windows/system32/d3d11.dll").exists()
    fun hasPrefix() = File(prefixDir, "system.reg").exists()

    fun statusSummary(): String =
        "Wine:${if (isWineReady()) "OK" else "MISSING"} | FEX:${if (hasFex()) "OK" else "NONE"} | Prefix:${if (hasPrefix()) "OK" else "NEW"} | DXVK:${if (hasDxvk()) "ON" else "OFF"}"

    private fun openFollow(urlStr: String): HttpURLConnection {
        var cur = urlStr
        for (i in 0 until 6) {
            val c = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 15000; readTimeout = 60000
                setRequestProperty("User-Agent", "CamelOS/1.0")
            }
            if (c.responseCode in listOf(301, 302, 303, 307, 308)) {
                val next = c.getHeaderField("Location") ?: return c
                c.disconnect(); cur = if (next.startsWith("http")) next else URL(URL(cur), next).toString(); continue
            }
            return c
        }
        error("Too many redirects")
    }

    private fun extractArchive(archive: File, dest: File, onLine: (String) -> Unit): Int {
        ensureBionicLibs(); dest.mkdirs()
        val hdr = ByteArray(4); archive.inputStream().use { it.read(hdr) }
        val isXz = hdr[0] == 0xFD.toByte() && hdr[1] == 0x37.toByte() && hdr[2] == 0x7A.toByte()
        val isGz = hdr[0] == 0x1F.toByte() && hdr[1] == 0x8B.toByte()
        val isZst = hdr[0] == 0x28.toByte() && hdr[1] == 0xB5.toByte() && hdr[2] == 0x2F.toByte()
        val pb = when {
            isZst -> ProcessBuilder("/system/bin/sh", "-c", "\"${libsDir.absolutePath}/zstd\" -dc \"${archive.absolutePath}\" | /system/bin/tar -xf - -C \"${dest.absolutePath}\"")
            isXz -> ProcessBuilder("/system/bin/sh", "-c", "\"${libsDir.absolutePath}/xz\" -dc \"${archive.absolutePath}\" | /system/bin/tar -xf - -C \"${dest.absolutePath}\"")
            isGz -> ProcessBuilder("/system/bin/tar", "-xzf", archive.absolutePath, "-C", dest.absolutePath)
            else -> ProcessBuilder("/system/bin/tar", "-xf", archive.absolutePath, "-C", dest.absolutePath)
        }
        pb.environment()["LD_LIBRARY_PATH"] = libsDir.absolutePath
        pb.redirectErrorStream(true)
        val p = pb.start()
        p.inputStream.bufferedReader().forEachLine { if (it.isNotBlank()) onLine(it) }
        return p.waitFor()
    }

    private fun installStaged(stage: File, onLine: (String) -> Unit, only32: Boolean = false) {
        val sys32 = File(prefixDir, "drive_c/windows/system32").apply { mkdirs() }
        val syswow = File(prefixDir, "drive_c/windows/syswow64").apply { mkdirs() }
        val hasWineBin = stage.walkTopDown().maxDepth(3).any { it.name == "wine" && it.isFile }
        val hasD3d = stage.walkTopDown().maxDepth(4).any { it.name.equals("d3d11.dll", true) }
        val hasFex = stage.walkTopDown().maxDepth(4).any { it.name.contains("fex", true) && it.extension == "dll" }

        if (hasWineBin) {
            onLine("Installing Bionic Proton Wine runtime...")
            val root = stage.walkTopDown().maxDepth(3).firstOrNull { File(it, "bin/wine").exists() } ?: stage
            root.copyRecursively(wineDir, overwrite = true)
            wineDir.walkTopDown().filter { it.isFile }.forEach {
                if (it.parentFile?.name == "bin" || it.extension == "so" || it.name.contains(".so.")) runCatching { Os.chmod(it.absolutePath, 493) }
            }
            val pfxPack = File(wineDir, "prefixPack.txz")
            if (pfxPack.exists() && !hasPrefix()) { onLine("Extracting prefixPack.txz..."); extractArchive(pfxPack, prefixDir, onLine) }
        }
        if (hasFex && !hasWineBin) {
            onLine("Installing FEXCore...")
            val aarchWin = File(wineDir, "lib/wine/aarch64-windows").apply { mkdirs() }
            val aarchUnix = File(wineDir, "lib/wine/aarch64-unix").apply { mkdirs() }
            stage.walkTopDown().filter { it.isFile }.forEach { f ->
                when (f.extension.lowercase()) {
                    "dll" -> { f.copyTo(File(aarchWin, f.name), true); f.copyTo(File(sys32, f.name), true) }
                    "so" -> { f.copyTo(File(aarchUnix, f.name), true); runCatching { Os.chmod(File(aarchUnix, f.name).absolutePath, 493) } }
                }
            }
        }
        if (hasD3d && !hasWineBin) {
            var cnt = 0
            stage.walkTopDown().filter { it.isFile && it.extension.equals("dll", true) }.forEach { dll ->
                val p = dll.parentFile?.name?.lowercase() ?: ""
                val is32 = (p == "x32" || p == "win32" || p.contains("x86") || p.contains("wow"))
                if (only32) { if (is32) { dll.copyTo(File(syswow, dll.name), true); cnt++ } }
                else { dll.copyTo(File(if (is32) syswow else sys32, dll.name), true); cnt++ }
            }
            onLine("Installed $cnt DXVK/VKD3D DLLs.")
        }
    }

    private fun setupDosDevices() {
        val dos = File(prefixDir, "dosdevices").apply { mkdirs() }
        mapOf("c:" to "../drive_c", "d:" to "/sdcard/Download", "z:" to "/").forEach { (drv, target) ->
            val f = File(dos, drv); runCatching { Files.deleteIfExists(f.toPath()); Os.symlink(target, f.absolutePath) }
        }
    }

    fun patchGamenativePaths(): Int {
        val imgDir = File(ctx.filesDir, "image1").apply { mkdirs() }
        mapOf("usr" to wineDir.absolutePath, "bin" to "${wineDir.absolutePath}/bin",
              "lib" to "${wineDir.absolutePath}/lib", "share" to "${wineDir.absolutePath}/share").forEach { (k, v) ->
            val f = File(imgDir, k); if (!f.exists()) runCatching { Os.symlink(v, f.absolutePath) }
        }
        val wLink = File(ctx.dataDir, "w")
        runCatching { Files.deleteIfExists(wLink.toPath()); Os.symlink("${wineDir.absolutePath}/lib", wLink.absolutePath) }

        val oldG = "/data/data/app.gamenative/files/imagefs".toByteArray(Charsets.US_ASCII)
        val newG = "/data/data/com.camelos.app/files/image1".toByteArray(Charsets.US_ASCII)
        val oldT = "/data/data/com.termux/files/usr/lib".toByteArray(Charsets.US_ASCII)
        val brokenW = "/data/data/com.camelos.app/w/\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val newW = "/data/data/com.camelos.app/w".toByteArray(Charsets.US_ASCII)
        val newWSlash = "/data/data/com.camelos.app/w/".toByteArray(Charsets.US_ASCII)

        fun matchAt(bytes: ByteArray, pos: Int, pat: ByteArray): Boolean {
            if (pos + pat.size > bytes.size) return false
            for (j in pat.indices) if (bytes[pos + j] != pat[j]) return false
            return true
        }

        var patched = 0
        wineDir.walkTopDown().filter { it.isFile && (it.parentFile?.name == "bin" || it.extension == "so") }.forEach { f ->
            val bytes = f.readBytes()
            var changed = false
            var i = 0
            while (i < bytes.size) {
                when {
                    matchAt(bytes, i, oldG) -> {
                        System.arraycopy(newG, 0, bytes, i, newG.size)
                        changed = true; patched++; i += oldG.size
                    }
                    matchAt(bytes, i, oldT) -> {
                        var end = i + oldT.size
                        while (end < bytes.size && bytes[end] != 0.toByte()) end++
                        val sufLen = end - (i + oldT.size)
                        System.arraycopy(newW, 0, bytes, i, newW.size)
                        if (sufLen > 0) System.arraycopy(bytes, i + oldT.size, bytes, i + newW.size, sufLen)
                        for (k in (i + newW.size + sufLen) until end) bytes[k] = 0
                        changed = true; patched++; i = end + 1
                    }
                    matchAt(bytes, i, brokenW) -> {
                        var end = i + brokenW.size
                        while (end < bytes.size && bytes[end] != 0.toByte()) end++
                        val sufLen = end - (i + brokenW.size)
                        System.arraycopy(newWSlash, 0, bytes, i, newWSlash.size)
                        if (sufLen > 0) System.arraycopy(bytes, i + brokenW.size, bytes, i + newWSlash.size, sufLen)
                        for (k in (i + newWSlash.size + sufLen) until end) bytes[k] = 0
                        changed = true; patched++; i = end + 1
                    }
                    else -> i++
                }
            }
            if (changed) { f.writeBytes(bytes); runCatching { Os.chmod(f.absolutePath, 493) } }
        }
        return patched
    }

    suspend fun setupBionicWinlator(onLine: (String) -> Unit): String = withContext(Dispatchers.IO) {
        ensureBionicLibs()
        val stage = File(tmpDir, "win_stage"); val dl = File(tmpDir, "win_dl.bin")
        suspend fun fetchAndInstall(url: String, label: String, only32: Boolean = false) {
            onLine("Downloading $label...")
            openFollow(url).inputStream.use { ins -> FileOutputStream(dl).use { ins.copyTo(it) } }
            stage.deleteRecursively(); stage.mkdirs()
            onLine("Extracting $label...")
            val code = extractArchive(dl, stage, onLine); dl.delete()
            if (code != 0) onLine("tar exit=$code")
            installStaged(stage, onLine, only32); stage.deleteRecursively()
        }
        if (!isWineReady()) {
            onLine("Fetching GameNative/proton-wine latest Bionic ARM64EC...")
            val relJson = JSONObject(openFollow("https://api.github.com/repos/GameNative/proton-wine/releases/latest").inputStream.bufferedReader().readText())
            val assets = relJson.getJSONArray("assets")
            var wineUrl: String? = null
            for (i in 0 until assets.length()) {
                val n = assets.getJSONObject(i).getString("name")
                if (n.contains("arm64ec", true) && (n.endsWith(".wcp.xz") || n.endsWith(".wcp"))) {
                    wineUrl = assets.getJSONObject(i).getString("browser_download_url")
                    if (n.contains("sdk28", true) || n.endsWith(".wcp.xz")) break
                }
            }
            requireNotNull(wineUrl) { "No arm64ec.wcp found" }
            fetchAndInstall(wineUrl, "Proton Wine ARM64EC")
        }
        onLine("Fetching FEXCore + DXVK + VKD3D from WinlatorWCPHub...")
        val packArr = JSONArray(openFollow("https://raw.githubusercontent.com/Arihany/WinlatorWCPHub/refs/heads/main/pack.json").inputStream.bufferedReader().readText())
        var fexUrl: String? = null; var dxArm: String? = null; var dx32: String? = null; var vkd3d: String? = null
        for (i in 0 until packArr.length()) {
            val o = packArr.getJSONObject(i)
            val t = o.optString("type"); val v = o.optString("verName"); val u = o.optString("remoteUrl")
            if (t.equals("FEXCore", true) && fexUrl == null) fexUrl = u
            if (t.equals("DXVK", true)) {
                if (v.contains("arm64ec", true) && !v.contains("sarek", true) && (v.contains("2.4") || v.contains("2.5") || v.contains("2.6") || dxArm == null)) dxArm = u
                else if (!v.contains("arm64ec", true) && dx32 == null) dx32 = u
            }
            if (t.equals("VKD3D", true) && vkd3d == null && v.contains("arm64ec", true)) vkd3d = u
        }
        if (fexUrl != null && !hasFex()) fetchAndInstall(fexUrl, "FEXCore")
        if (dxArm != null && !hasDxvk()) fetchAndInstall(dxArm, "DXVK ARM64EC")
        if (dx32 != null) fetchAndInstall(dx32, "DXVK x86 (32-bit)", only32 = true)
        if (vkd3d != null) fetchAndInstall(vkd3d, "VKD3D-Proton (DX12)")
        setupDosDevices(); patchGamenativePaths()
        onLine("Initializing Wine prefix & registry overrides...")
        launchExe(listOf("wineboot", "-u"), hud = false)?.waitFor()
        for (dll in listOf("d3d8", "d3d9", "d3d10core", "d3d11", "d3d12", "d3d12core", "dxgi")) {
            launchExe(listOf("reg", "add", "HKCU\\Software\\Wine\\DllOverrides", "/v", dll, "/t", "REG_SZ", "/d", "native,builtin", "/f"), hud = false)?.waitFor()
        }
        launchExe(listOf("reg", "add", "HKCU\\Software\\Wine\\Drivers", "/v", "Audio", "/t", "REG_SZ", "/d", "pulse", "/f"), hud = false)?.waitFor()
        onLine("Ready: ${statusSummary()}")
        statusSummary()
    }

    suspend fun importWcp(uri: Uri, onLine: (String) -> Unit): String = withContext(Dispatchers.IO) {
        ensureBionicLibs()
        val pkg = File(tmpDir, "imp.wcp"); val stage = File(tmpDir, "win_stage").apply { deleteRecursively(); mkdirs() }
        ctx.contentResolver.openInputStream(uri)?.use { ins -> FileOutputStream(pkg).use { ins.copyTo(it) } } ?: return@withContext "Cannot open file"
        extractArchive(pkg, stage, onLine); pkg.delete()
        installStaged(stage, onLine); stage.deleteRecursively()
        setupDosDevices(); patchGamenativePaths()
        onLine("Imported: ${statusSummary()}"); statusSummary()
    }

    fun copyExeFromUri(uri: Uri, name: String = "game.exe"): File? {
        val out = File(appsDir, name)
        ctx.contentResolver.openInputStream(uri)?.use { ins -> FileOutputStream(out).use { ins.copyTo(it) } } ?: return null
        return out
    }


    fun copyExeToWineDesktop(uri: Uri): String {
        val displayName = ctx.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Imported.exe"

        val safeName = displayName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .map {
                if (it in listOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')) '_' else it
            }
            .joinToString("")
            .trim()
            .ifBlank { "Imported.exe" }

        val usersDir = File(prefixDir, "drive_c/users")
        val users = usersDir.listFiles()
            ?.filter {
                it.isDirectory && it.name.lowercase() !in
                    setOf("public", "all users", "default", "default user")
            }
            .orEmpty()

        val desktopUsers = users.filter { File(it, "Desktop").isDirectory }

        val userDir = when {
            desktopUsers.size == 1 -> desktopUsers.first()
            desktopUsers.size > 1 ->
                throw IllegalStateException("Multiple Wine Desktop folders found.")
            users.size == 1 -> users.first()
            users.isEmpty() ->
                throw IllegalStateException("No Wine user folder found in the prefix.")
            else ->
                throw IllegalStateException("Cannot safely identify the Wine user.")
        }

        val desktop = File(userDir, "Desktop").apply { mkdirs() }
        val destination = File(desktop, safeName)

        val input = ctx.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open selected Android document.")

        input.use { stream ->
            FileOutputStream(destination).use { output ->
                stream.copyTo(output)
            }
        }

        return destination.absolutePath
    }

    fun launchExe(exeArgs: List<String>, hud: Boolean = true): Process? {
        ensureBionicLibs()
        val pCount = patchGamenativePaths()
        setupDosDevices()
        val logFile = File(tmpDir, "wine.log")
        logFile.writeText("STARTING launchExe...\n")
        val wine = wineBin() ?: run { logFile.writeText("Wine not installed yet.\n"); return null }
        val binDir = wine.parentFile!!; val root = binDir.parentFile!!
        binDir.listFiles()?.forEach { if (it.isFile) runCatching { Os.chmod(it.absolutePath, 493) } }
        File(root, "lib/wine/aarch64-unix").listFiles()?.forEach { if (it.isFile) runCatching { Os.chmod(it.absolutePath, 493) } }
        runCatching { Files.deleteIfExists(File(binDir, "ntdll.so").toPath()) }
        val wine64 = File(binDir, "wine64")
        if (!wine64.exists()) runCatching { Os.symlink("wine", wine64.absolutePath) }
        val pre64 = File(binDir, "wine64-preloader")
        if (!pre64.exists() && File(binDir, "wine-preloader").exists()) runCatching { Os.symlink("wine-preloader", pre64.absolutePath) }

        val ntdllFile = File(root, "lib/wine/aarch64-unix/ntdll.so").takeIf { it.exists() }
            ?: wineDir.walkTopDown().firstOrNull { it.name == "ntdll.so" && it.parentFile?.name != "bin" }
        val unixDir = ntdllFile?.parentFile?.absolutePath ?: "${root.absolutePath}/lib/wine/aarch64-unix"
        val dllRoot = ntdllFile?.parentFile?.parentFile?.absolutePath ?: "${root.absolutePath}/lib/wine"

        if (ntdllFile != null) {
            listOf("x86_64-unix", "arm64ec-unix").forEach { archDir ->
                val f = File(dllRoot, archDir)
                if (!f.exists()) runCatching { Os.symlink("aarch64-unix", f.absolutePath) }
            }
            listOf("x86_64-windows", "arm64ec-windows").forEach { archWin ->
                val f = File(dllRoot, archWin)
                if (!f.exists()) runCatching { Os.symlink("aarch64-windows", f.absolutePath) }
            }
            val lib64 = File(root, "lib64")
            if (!lib64.exists()) runCatching { Os.symlink("lib", lib64.absolutePath) }
            val binNtdll = File(binDir, "ntdll.so")
            if (!binNtdll.exists()) runCatching { Os.symlink(ntdllFile.absolutePath, binNtdll.absolutePath) }
            listOf("aarch64-windows" to "lib/wine/aarch64-windows",
                   "x86_64-windows" to "lib/wine/aarch64-windows",
                   "i386-windows" to "lib/wine/i386-windows",
                   "aarch64-unix" to "lib/wine/aarch64-unix").forEach { (k, v) ->
                val linkF = File(root, k)
                if (!linkF.exists() && File(root, v).exists()) runCatching { Os.symlink(v, linkF.absolutePath) }
            }
        }

        val sys32 = File(prefixDir, "drive_c/windows/system32").apply { mkdirs() }
        val syswow = File(prefixDir, "drive_c/windows/syswow64").apply { mkdirs() }
        File(root, "lib/wine/aarch64-windows").listFiles()?.forEach { f ->
            val dst = File(sys32, f.name)
            if (!dst.exists()) runCatching { Os.symlink(f.absolutePath, dst.absolutePath) }
        }
        File(root, "lib/wine/i386-windows").listFiles()?.forEach { f ->
            val dst = File(syswow, f.name)
            if (!dst.exists()) runCatching { Os.symlink(f.absolutePath, dst.absolutePath) }
        }

        val x11Drv = File(sys32, "winex11.drv").exists()
        val x11So = File(unixDir, "winex11.so").exists()
        val uregFile = File(prefixDir, "user.reg")
        if (uregFile.exists()) {
            val ut = uregFile.readText().replace("[Software\\Wine\\Drivers]", "[Software\\\\Wine\\\\Drivers]")
            if (!ut.contains("\"Graphics\"=\"x11\"")) {
                uregFile.writeText(ut + "\n[Software\\\\Wine\\\\Drivers] 1795533847\n\"Audio\"=\"pulse\"\n\"Graphics\"=\"x11\"\n")
            } else if (ut != uregFile.readText()) {
                uregFile.writeText(ut)
            }
        }
        val ureg = uregFile.takeIf { it.exists() }?.readLines()
            ?.filter { it.contains("Drivers") || it.contains("Graphics") || it.contains("Audio") }
            ?.joinToString(" | ") ?: "no user.reg"
        val gpu = GpuSelector.current(ctx, libsDir)
        val gfxSelection = ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE)
            .getString("gfx", "Default Mesa") ?: "Default Mesa"

        val pb = ProcessBuilder(listOf(wine.absolutePath) + exeArgs)
        pb.environment().apply {
            put("WINEPREFIX", prefixDir.absolutePath); put("WINELOADER", wine.absolutePath)
            put("WINELOADERNOEXEC", "1")
                        File(binDir, "wineserver").takeIf { it.exists() }?.let { put("WINESERVER", it.absolutePath) }
            put("WINEDLLPATH", dllRoot)
            put("LD_LIBRARY_PATH", "${ctx.applicationInfo.nativeLibraryDir}:${libsDir.absolutePath}:$unixDir:${root.absolutePath}/lib:${root.absolutePath}/lib64:/system/lib64:/vendor/lib64")
            put("FONTCONFIG_FILE", "${libsDir.absolutePath}/fonts.conf")
            put("ANDROID_DATA", "/data"); put("ANDROID_ROOT", "/system")
            put("PATH", "${binDir.absolutePath}:/system/bin")
            put("TMPDIR", tmpDir.absolutePath); put("HOME", baseDir.absolutePath)
            put("DISPLAY", ":0"); put("ANDROID_SYSVSHM_SERVER", "${tmpDir.absolutePath}/.sysvshm/SM0"); put("PULSE_SERVER", "unix:${tmpDir.absolutePath}/pa.sock")
            put("WINEESYNC", "1"); put("WINE_FAST_YIELD", "1")
            put("HODLL", "libwow64fex.dll"); put("HODLL64", "libarm64ecfex.dll")
            gpu.env.forEach { (k, v) -> put(k, v) }
            put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=" + if (gpu.dxvk) "n,b" else "b")
            put("WINEPATH", "C:\\windows\\system32;C:\\windows")
            put("WINEDEBUG", "err+all")
            if (hud) put("DXVK_HUD", "fps,devinfo")
        }

        val tLink = File(ctx.dataDir, "t")
        if (!tLink.exists()) runCatching { Os.symlink(tmpDir.absolutePath, tLink.absolutePath) }
        val x11Needs = runCatching {
            Regex("lib[A-Za-z0-9_+.-]+\\.so(\\.[0-9]+)*").findAll(File(unixDir, "winex11.so").readBytes().toString(Charsets.ISO_8859_1))
                .map { it.value }.distinct().joinToString(",")
        }.getOrDefault("")
        val fexFiles = wineDir.walkTopDown().filter { it.isFile && (it.name.contains("fex", true) || it.name.contains("wow64", true)) }
            .map { "${it.parentFile?.name}/${it.name}" }.distinct().joinToString(",")
        logFile.writeText("gfxSelection=$gfxSelection\ngpuBackend=${gpu.name}\ngpuDXVK=${gpu.dxvk}\ngpuEnv=${gpu.env}\nfex=$fexFiles\nx11Needs=$x11Needs\nBionic Wine: ${wine.absolutePath} ${exeArgs.joinToString(" ")}\n")
        pb.redirectErrorStream(true); pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile))
        return pb.start()
    }

    fun readWineLog(): String {
        val f = File(tmpDir, "wine.log")
        return if (f.exists()) run {
            val lines = f.readLines()
            val head = lines.take(15)
            val interesting = lines.drop(15).filter {
                it.contains("x11", true) || it.contains("err:", true) || it.contains("nodrv", true) || it.contains("dlopen", true) || it.contains("seh", true) || it.contains("vulkan", true) || it.contains("d3d", true) || it.contains("dxvk", true) || it.contains("info:", true) || it.contains("warn:", true) || it.contains("libGL", true) || it.contains("egl", true) || it.contains("dri", true) || it.contains("wgl", true) || it.contains("zink", true) || it.contains("mesa", true) || it.contains("loader", true) || it.contains("wrapper", true) || it.contains("ERROR:", true) || it.contains("WARNING:", true)
            }.takeLast(60)
            (head + interesting).joinToString("\n")
        } else "No wine.log yet"
    }
}
