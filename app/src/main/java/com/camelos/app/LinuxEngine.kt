package com.camelos.app

import android.content.Context
import android.os.Build
import android.os.Environment
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class LinuxEngine(private val ctx: Context) {
    val nativeDir = File(ctx.applicationInfo.nativeLibraryDir)
    fun activeProfile(): LinuxProfile {
        val (list, activeId) = ProfileStore.load(ctx)
        return list.firstOrNull { it.id == activeId } ?: list[0]
    }

    fun rootfsFor(distro: String): File {
        val folder = when {
            distro.contains("Ubuntu", true) -> "ubuntu_rootfs"
            distro.contains("Kali", true) -> "kali_rootfs"
            else -> "debian_rootfs"
        }
        val target = File(ctx.filesDir, folder)
        if (folder == "debian_rootfs") {
            val old = File(ctx.filesDir, "rootfs")
            if (!File(target, "etc/debian_version").exists() && File(old, "etc/debian_version").exists()) {
                if (target.exists()) target.deleteRecursively()
                old.renameTo(target)
            }
        }
        return target.apply { mkdirs() }
    }

    val rootfsDir: File get() = rootfsFor(activeProfile().distro)
    val l2sDir: File get() = File(rootfsDir, ".l2s").apply { mkdirs() }
    val tmpDir = File(ctx.filesDir, "tmp").apply { mkdirs() }
    val shmDir = File(ctx.filesDir, "shm").apply { mkdirs() }

    private var audioServer: Process? = null

    fun hasTrixie(): Boolean =
        (File(rootfsDir, "etc/debian_version").exists() || File(rootfsDir, "etc/os-release").exists()) &&
            File(rootfsDir, "usr/share/dpkg/cputable").exists()

    fun hasDesktop(): Boolean =
        (File(rootfsDir, "usr/bin/xfce4-session").exists() || File(rootfsDir, "usr/bin/startplasma-x11").exists()) &&
            File(rootfsDir, "usr/bin/dbus-launch").exists()

    fun statusSummary(): String {
        l2sDir.mkdirs()
        val prof = activeProfile()
        val proot = File(nativeDir, "libproot.so").exists()
        val x11 = File(nativeDir, "libXlorie.so").exists()
        val osName = when {
            !hasTrixie() -> "EMPTY"
            prof.distro.contains("Ubuntu", true) -> "Ubuntu ARM64"
            prof.distro.contains("Kali", true) -> "Kali Linux"
            else -> "Debian Trixie"
        }
        val desk = when {
            File(rootfsDir, "usr/bin/startplasma-x11").exists() && prof.de.contains("KDE", true) -> "+KDE Plasma"
            File(rootfsDir, "usr/bin/xfce4-session").exists() -> "+XFCE4"
            File(rootfsDir, "usr/bin/startplasma-x11").exists() -> "+KDE Plasma"
            else -> ""
        }
        return "PRoot:${if (proot) "OK" else "MISS"} | X11:${if (x11) "OK" else "MISS"} | $osName$desk"
    }

    private fun openFollow(urlStr: String, token: String? = null, accept: String? = null): HttpURLConnection {
        var cur = urlStr
        var auth = token
        for (hop in 0 until 6) {
            val c = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15000
                readTimeout = 60000
                if (auth != null) setRequestProperty("Authorization", "Bearer $auth")
                if (accept != null) setRequestProperty("Accept", accept)
            }
            val code = c.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val next = c.getHeaderField("Location") ?: return c
                c.disconnect()
                cur = if (next.startsWith("http")) next else URL(URL(cur), next).toString()
                auth = null // Strip Bearer token on cross-host CDN redirect
                continue
            }
            return c
        }
        error("Too many redirects for $urlStr")
    }

    private fun runSystemTar(args: List<String>, onLine: (String) -> Unit): Int {
        val p = ProcessBuilder(listOf("/system/bin/tar") + args).redirectErrorStream(true).start()
        p.inputStream.bufferedReader().forEachLine { onLine(it) }
        return p.waitFor()
    }

    suspend fun setupDebianDesktop(onLine: (String) -> Unit): String = withContext(Dispatchers.IO) {
        val prof = activeProfile()
        val targetDistro = prof.distro
        val isUbuntu = targetDistro.contains("Ubuntu", true)
        val isKali = targetDistro.contains("Kali", true)
        val isKde = prof.de.contains("KDE", true)

        if (!hasTrixie()) {
            onLine("Preparing $targetDistro ARM64 rootfs...")
            rootfsDir.deleteRecursively()
            rootfsDir.mkdirs()

            val assetList = ctx.assets.list("")?.toSet() ?: emptySet()
            val bundled = if (!isUbuntu && !isKali) listOf("debian-trixie.tar.xz", "debian-trixie.tar.gz").firstOrNull { it in assetList } else null

            if (bundled != null) {
                val flag = if (bundled.endsWith(".xz")) "-xJf" else "-xzf"
                onLine("Extracting bundled $bundled...")
                val tmpTar = File(tmpDir, bundled)
                ctx.assets.open(bundled).use { ins -> FileOutputStream(tmpTar).use { ins.copyTo(it) } }
                val code = runSystemTar(listOf(flag, tmpTar.absolutePath, "-C", rootfsDir.absolutePath), onLine)
                tmpTar.delete()
                onLine("tar exit=$code")
            } else {
                val repo = if (isUbuntu) "library/ubuntu" else "library/debian"
                val tags = if (isUbuntu) listOf("26.04", "24.04", "noble") else listOf("trixie-slim")
                onLine("Fetching $repo ARM64 token...")
                val tokJson = openFollow("https://auth.docker.io/token?service=registry.docker.io&scope=repository:$repo:pull")
                    .inputStream.bufferedReader().readText()
                val token = JSONObject(tokJson).getString("token")
                val accept = "application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json"
                var idxJson: JSONObject? = null
                for (t in tags) {
                    val res = runCatching {
                        JSONObject(openFollow("https://registry-1.docker.io/v2/$repo/manifests/$t", token, accept).inputStream.bufferedReader().readText())
                    }.getOrNull()
                    if (res != null) { idxJson = res; onLine("Using $repo:$t"); break }
                }
                val idx = requireNotNull(idxJson) { "Failed to fetch $repo manifest" }
                val manifestJson = if (idx.has("manifests")) {
                    val arr = idx.getJSONArray("manifests")
                    var armDigest: String? = null
                    for (i in 0 until arr.length()) {
                        val m = arr.getJSONObject(i)
                        val plat = m.optJSONObject("platform")
                        if (plat?.optString("architecture") == "arm64" && plat.optString("os") == "linux") {
                            armDigest = m.getString("digest"); break
                        }
                    }
                    requireNotNull(armDigest) { "No linux/arm64 manifest found for $repo" }
                    JSONObject(openFollow("https://registry-1.docker.io/v2/$repo/manifests/$armDigest", token, accept).inputStream.bufferedReader().readText())
                } else idx

                val layers = manifestJson.getJSONArray("layers")
                for (i in 0 until layers.length()) {
                    val digest = layers.getJSONObject(i).getString("digest")
                    val blobFile = File(tmpDir, "layer_$i.tar.gz")
                    onLine("Downloading $targetDistro layer ${i + 1}/${layers.length()}...")
                    openFollow("https://registry-1.docker.io/v2/$repo/blobs/$digest", token)
                        .inputStream.use { ins -> FileOutputStream(blobFile).use { ins.copyTo(it) } }
                    onLine("Extracting layer ${i + 1}...")
                    val code = runSystemTar(listOf("-xzf", blobFile.absolutePath, "-C", rootfsDir.absolutePath), onLine)
                    blobFile.delete()
                    onLine("Extract exit=$code")
                }
            }
        }

        File(rootfsDir, "etc/resolv.conf").apply { parentFile?.mkdirs(); writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n") }
        File(rootfsDir, "etc/apt/apt.conf.d/99camel-proot").apply {
            parentFile?.mkdirs(); writeText("APT::Sandbox::User \"root\";\nAcquire::ForceIPv4 \"true\";\n")
        }
        File(rootfsDir, "root/.config/xfce4/xfconf/xfce-perchannel-xml/xfwm4.xml").apply {
            parentFile?.mkdirs()
            writeText("""<?xml version="1.0" encoding="UTF-8"?>
<channel name="xfwm4" version="1.0">
  <property name="general" type="empty">
    <property name="use_compositing" type="bool" value="false"/>
    <property name="theme" type="string" value="Kali-Dark"/>
  </property>
</channel>
""")
        }
        File(rootfsDir, "root/.config/xfce4/xfconf/xfce-perchannel-xml/xsettings.xml").apply {
            parentFile?.mkdirs()
            writeText("""<?xml version="1.0" encoding="UTF-8"?>
<channel name="xsettings" version="1.0">
  <property name="Net" type="empty">
    <property name="ThemeName" type="string" value="Kali-Dark"/>
    <property name="IconThemeName" type="string" value="Papirus-Dark"/>
  </property>
  <property name="Xft" type="empty">
    <property name="DPI" type="int" value="80"/>
  </property>
  <property name="Gdk" type="empty">
    <property name="WindowScalingFactor" type="int" value="2"/>
  </property>
</channel>
""")
        }

        val kaliStep = if (isKali) """
            if ! grep -q "http.kali.org" /etc/apt/sources.list 2>/dev/null; then
              apt-get update && apt-get install -y --no-install-recommends git wget tar nano sudo curl gnupg ca-certificates
              echo "deb http://http.kali.org/kali kali-rolling main contrib non-free non-free-firmware" > /etc/apt/sources.list
              echo "deb-src http://http.kali.org/kali kali-rolling main contrib non-free non-free-firmware" >> /etc/apt/sources.list
              mkdir -p /etc/apt/trusted.gpg.d
              curl -fsSL https://archive.kali.org/archive-key.asc | gpg --dearmor -o /etc/apt/trusted.gpg.d/kali-archive.gpg || \
                apt-key adv --keyserver keyserver.ubuntu.com --recv-keys ED444FF07D8D0BF6 || true
            fi
        """ else ""

        val dePackages = if (isKde) {
            "kde-plasma-desktop plasma-workspace kwin-x11 konsole dolphin systemsettings dbus-x11 x11-xserver-utils x11-utils pulseaudio vulkan-tools vkmark mesa-utils mesa-vulkan-drivers libgl1 libglx-mesa0 libegl-mesa0 libgbm1 git wget curl unzip sudo locales dialog man-db fastfetch fontconfig xz-utils 7zip"
        } else {
            val kaliExtras = if (isKali) "xfce4-goodies " else ""
            "mesa-utils mesa-utils-bin mesa-vulkan-drivers vulkan-tools vkmark " +
            "libgl1 libglx-mesa0 libegl-mesa0 libgbm1 " +
            "libx11-6 libx11-xcb1 libxcb1 libxcb-dri3-0 libxcb-present0 libxcb-shm0 libxcb-glx0 libxshmfence1 " +
            "x11-utils x11-xserver-utils dbus dbus-x11 pulseaudio " +
            "xfce4 $kaliExtras xfce4-terminal xfce4-taskmanager mousepad ristretto plank " +
            "fastfetch locales dialog man-db sudo debianutils curl wget ca-certificates " +
            "git unzip gtk2-engines-murrine gtk2-engines-pixbuf sassc xfconf fontconfig xsettingsd xz-utils desktop-file-utils xdg-utils python3 7zip " +
            "adwaita-icon-theme librsvg2-common shared-mime-info fonts-dejavu-core"
        }

        val kaliPost = if (isKali && !isKde) "apt-get install -y --no-install-recommends kali-desktop-xfce || true" else ""

        val wineStep = if (!isKali) """
            if ! command -v wine >/dev/null 2>&1; then
              HO_URL=$(python3 -c "import json,urllib.request; d=json.loads(urllib.request.urlopen('https://api.github.com/repos/AndreRH/hangover/releases/latest').read()); print(next(a['browser_download_url'] for a in d['assets'] if 'debian13' in a['name'].lower() and 'arm64' in a['name'].lower() and a['name'].endswith('.tar')))" 2>/dev/null)
              if [ -n "${'$'}HO_URL" ]; then
                curl -fSL "${'$'}HO_URL" -o /tmp/hangover.tar && \
                  rm -rf /tmp/ho && mkdir -p /tmp/ho && tar -xf /tmp/hangover.tar -C /tmp/ho && \
                  apt-get install -y /tmp/ho/*.deb || true
                rm -f /usr/share/applications/wine.desktop && update-desktop-database /usr/share/applications 2>/dev/null || true
                WINEDEBUG=-all wineboot -u >/dev/null 2>&1 || true
                wine reg add 'HKCU\Control Panel\Desktop' /v LogPixels /t REG_DWORD /d 120 /f || true
                wine reg add 'HKCU\Control Panel\Desktop' /v Win8DpiScaling /t REG_DWORD /d 1 /f || true
                wineserver -k || true
                rm -rf /tmp/ho /tmp/hangover.tar
              fi
            fi
        """ else ""

        onLine("Running apt update, upgrade & installing $targetDistro (${prof.de})...")
        val cmd = """
            export DEBIAN_FRONTEND=noninteractive
            mkdir -p /var/lib/apt/lists/partial /var/cache/apt/archives/partial /tmp /var/lib/dbus
            chmod 1777 /tmp /dev/shm 2>/dev/null || true
            $kaliStep
            apt-get update && apt-get upgrade -y && apt-get install -y --no-install-recommends $dePackages
            $kaliPost
            apt-get install -y --no-install-recommends xwayland || true
            apt-get install -y --no-install-recommends lsd glmark2 || apt-get install -y --no-install-recommends glmark2-x11 || true
            (
              mkdir -p /root/.local/share/fonts/ComicShannsMono /root/.themes /root/.icons /root/.local/share/kali-theme
              if [ ! -f /root/.local/share/fonts/ComicShannsMono/ComicShannsMonoNerdFont-Regular.ttf ]; then
                cd /root/.local/share/fonts/ComicShannsMono && \
                  wget -qO ComicShannsMono.zip https://github.com/ryanoasis/nerd-fonts/releases/latest/download/ComicShannsMono.zip && \
                  unzip -o ComicShannsMono.zip && rm -f ComicShannsMono.zip && fc-cache -f || true
              fi
              if [ ! -d /root/.themes/Qogir ] && [ ! -d /root/.themes/Qogir-Dark ]; then
                cd /root && rm -rf /root/Qogir-theme && \
                  git clone --depth=1 https://github.com/vinceliuice/Qogir-theme.git /root/Qogir-theme && \
                  cd /root/Qogir-theme && (bash install.sh -d /root/.themes || bash install.sh) && \
                  cd /root && rm -rf /root/Qogir-theme || true
              fi
              if [ ! -d /root/.themes/Kali-Dark ]; then
                cd /root/.local/share/kali-theme && \
                  (wget -qO kali-themes-common.deb https://http.kali.org/pool/main/k/kali-themes/kali-themes-common_2026.4.3_all.deb || \
                   wget -qO kali-themes-common.deb "$(curl -fsSL https://http.kali.org/pool/main/k/kali-themes/ | grep -oE 'kali-themes-common_[^"]+\_all\.deb' | tail -n 1 | sed 's|^|https://http.kali.org/pool/main/k/kali-themes/|')") && \
                  rm -rf extracted && dpkg-deb -x kali-themes-common.deb extracted && \
                  cp -a extracted/usr/share/themes/Kali-Dark /root/.themes/ && \
                  rm -rf /root/.local/share/kali-theme || true
              fi
            )
            $wineStep
            sed -i 's/# en_US.UTF-8 UTF-8/en_US.UTF-8 UTF-8/' /etc/locale.gen 2>/dev/null || true
            locale-gen 2>/dev/null || true
            dbus-uuidgen --ensure=/etc/machine-id
            cp /etc/machine-id /var/lib/dbus/machine-id 2>/dev/null || true
        """.trimIndent()
        val res = runInProotStreaming(cmd, onLine)
        ensureBundledMesaKgsl(onLine, force = true)
        ensureBundledPapirusIcons(onLine, force = true)
        ensureVkmarkWrapper()
        ensureTerminalDefaults(force = true)
        ensureWineDesktopIntegration(force = true)
        ensureDefaultWallpaper(force = true)
        res
    }
    private fun copyAudioAssetTree(assetPath: String, destination: File) {
        val entries = ctx.assets.list(assetPath) ?: emptyArray()

        if (entries.isEmpty()) {
            destination.parentFile?.mkdirs()
            ctx.assets.open(assetPath).use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } else {
            destination.mkdirs()
            entries.forEach { entry ->
                copyAudioAssetTree(
                    "$assetPath/$entry",
                    File(destination, entry)
                )
            }
        }
    }

    @Synchronized
    fun startAudioServer(): Boolean {
        if (audioServer?.isAlive == true) return true

        try {
            val audioRuntimeDir = File(ctx.filesDir, "audio-runtime")
            val marker = File(audioRuntimeDir, ".installed-v1")
            val binary = File(audioRuntimeDir, "bin/pulseaudio")
            val config = File(audioRuntimeDir, "default.pa")
            val modules = File(audioRuntimeDir, "lib/pulseaudio/modules")

            if (!marker.isFile || !binary.isFile || !config.isFile ||
                !File(modules, "module-sles-sink.so").isFile ||
                !File(modules, "module-native-protocol-tcp.so").isFile
            ) {
                // This deletes only CAMEL OS's private audio-runtime directory.
                audioRuntimeDir.deleteRecursively()
                audioRuntimeDir.mkdirs()

                copyAudioAssetTree("audio/bin", File(audioRuntimeDir, "bin"))
                copyAudioAssetTree("audio/lib", File(audioRuntimeDir, "lib"))
                copyAudioAssetTree("audio/default.pa", config)

                check(binary.setExecutable(true, true)) {
                    "Could not make bundled PulseAudio executable"
                }
                marker.createNewFile()
            }

            val libs = File(audioRuntimeDir, "lib")
            val runtime = File(ctx.filesDir, "audio-run")
            runtime.mkdirs()

            val log = File(ctx.filesDir, "pulseaudio.log")
            val pb = ProcessBuilder(
                binary.absolutePath,
                "-n",
                "--daemonize=no",
                "--use-pid-file=no",
                "--exit-idle-time=-1",
                "--dl-search-path=${modules.absolutePath}",
                "--file=${config.absolutePath}"
            )

            pb.environment().apply {
                put("HOME", ctx.filesDir.absolutePath)
                put(
                    "LD_LIBRARY_PATH",
                    "${libs.absolutePath}:${modules.absolutePath}"
                )
                put("PULSE_RUNTIME_PATH", runtime.absolutePath)
            }

            pb.redirectErrorStream(true)
            pb.redirectOutput(log)

            val process = pb.start()
            audioServer = process

            Thread.sleep(700)

            if (!process.isAlive) {
                val exitCode = runCatching { process.exitValue() }.getOrNull()
                android.util.Log.e(
                    "CamelAudio",
                    "PulseAudio exited during startup: $exitCode; log=${log.absolutePath}"
                )
                audioServer = null
                return false
            }

            android.util.Log.i(
                "CamelAudio",
                "Bundled PulseAudio started; TCP port 4714"
            )
            return true
        } catch (t: Throwable) {
            audioServer?.destroyForcibly()
            audioServer = null
            android.util.Log.e("CamelAudio", "Audio startup failed", t)
            return false
        }
    }

    @Synchronized
    fun stopAudioServer() {
        val process = audioServer
        audioServer = null

        if (process != null) {
            runCatching {
                process.destroy()
                if (!process.waitFor(
                    500,
                    java.util.concurrent.TimeUnit.MILLISECONDS
                )) {
                    process.destroyForcibly()
                }
            }.onFailure {
                process.destroyForcibly()
            }
        }
    }

    private fun buildProot(cmd: String): ProcessBuilder {
        l2sDir.mkdirs()
        val proot = File(nativeDir, "libproot.so")

        val fakeProcStat = File(tmpDir, "proc_stat").apply {
            writeText(
                "cpu  1000 0 500 8500 0 0 0 0 0 0\n" +
                "cpu0 250 0 125 2125 0 0 0 0 0 0\n" +
                "intr 0\nctxt 1000\nbtime 1700000000\nprocesses 100\nprocs_running 1\nprocs_blocked 0\n"
            )
        }
        val fakeProcUptime = File(tmpDir, "proc_uptime").apply { writeText("1000.00 4000.00\n") }
        val fakeProcLoadavg = File(tmpDir, "proc_loadavg").apply { writeText("0.10 0.10 0.10 1/100 100\n") }

        val command = mutableListOf(
            proot.absolutePath,
            "--link2symlink", "--kill-on-exit", "-L", "-0",
            "-r", rootfsDir.canonicalPath,
            "-b", "/dev", "-b", "/proc", "-b", "/sys",
            "-b", "/dev/urandom:/dev/random",
            "-b", "/proc/self/fd:/dev/fd",
            "-b", "${shmDir.canonicalPath}:/dev/shm",
            "-b", "${tmpDir.canonicalPath}:/tmp",
            "-b", "/dev/null:/proc/sys/kernel/cap_last_cap",
            "-b", "${fakeProcStat.canonicalPath}:/proc/stat",
            "-b", "${fakeProcUptime.canonicalPath}:/proc/uptime",
            "-b", "${fakeProcLoadavg.canonicalPath}:/proc/loadavg"
        )

        val sharedStorage = File("/storage/emulated/0")
        val canAccessSharedStorage =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Environment.isExternalStorageManager() &&
            sharedStorage.isDirectory

        if (canAccessSharedStorage) {
            File(rootfsDir, "mnt/shared").mkdirs()
            command.addAll(listOf(
                "-b", "${sharedStorage.canonicalPath}:/mnt/shared"
            ))
        }

        command.addAll(listOf("-w", "/root", "/bin/sh", "-c", cmd))

        val pb = ProcessBuilder(command)
        pb.environment().apply {
            put("PROOT_TMP_DIR", tmpDir.absolutePath)
            put("PROOT_L2S_DIR", "${rootfsDir.canonicalPath}/.l2s")
            put("PROOT_LOADER", File(nativeDir, "libproot_loader.so").absolutePath)
            put("PROOT_LOADER_32", File(nativeDir, "libproot_loader32.so").absolutePath)
            put("LD_LIBRARY_PATH", nativeDir.absolutePath)
            put("TMPDIR", "/tmp")
            put("DISPLAY", ":0")
            put("PULSE_SERVER", "127.0.0.1")
            val rawGfx = ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE).getString("gfx", "KGSL Freedreno")
            val gfx = if (activeProfile().distro.contains("Kali", true) && rawGfx == "KGSL Freedreno") "Zink Vulkan" else rawGfx
            if (gfx == "Zink Vulkan" || gfx == "VirGL") {
                put("GALLIUM_DRIVER", "zink")
                put("MESA_LOADER_DRIVER_OVERRIDE", "zink")
                put("TURNIP_KMD", "kgsl")
                put("TU_DEBUG", "noconform")
                put("MESA_VK_WSI_PRESENT_MODE", "immediate")
                put("VK_ICD_FILENAMES", "/usr/share/vulkan/icd.d/freedreno_icd.aarch64.json")
                put("ZINK_DESCRIPTORS", "lazy")
                put("vblank_mode", "0")
                put("MESA_NO_ERROR", "1")
            } else if (gfx == "LLVMpipe") {
                put("GALLIUM_DRIVER", "llvmpipe")
                put("LIBGL_ALWAYS_SOFTWARE", "1")
                put("VK_ICD_FILENAMES", "/usr/share/vulkan/icd.d/lvp_icd.json")
                put("vblank_mode", "0")
                put("MESA_NO_ERROR", "1")
            } else {
                put("GALLIUM_DRIVER", "freedreno")
                put("MESA_LOADER_DRIVER_OVERRIDE", "kgsl")
                put("TURNIP_KMD", "kgsl")
                put("FD_FORCE_KGSL", "1")
                put("XWAYLAND_FORCE_KGSL_SURFACELESS", "1")
                put("VK_ICD_FILENAMES", "/usr/share/vulkan/icd.d/freedreno_icd.aarch64.json")
                put("TU_DEBUG", "noconform")
                put("MESA_VK_WSI_PRESENT_MODE", "mailbox")
                put("mesa_glthread", "true")
                put("vblank_mode", "0")
                put("MESA_NO_ERROR", "1")
            }
            put("PULSE_SERVER", "tcp:127.0.0.1:4714")
            put("HOME", "/root")
            put("LANG", "C.UTF-8")
            put("TERM", "xterm-256color")
            put("XDG_RUNTIME_DIR", "/tmp/runtime-root")
            put("XDG_CACHE_HOME", "/root/.cache")
            put("XDG_CONFIG_HOME", "/root/.config")
            put("XDG_DATA_HOME", "/root/.local/share")
            put("ICEAUTHORITY", "/tmp/.ICEauthority")
            put("NO_AT_BRIDGE", "1")
            put("MOZ_DISABLE_CONTENT_SANDBOX", "1")
            put("MOZ_DISABLE_RDD_SANDBOX", "1")
            put("MOZ_DISABLE_GMP_SANDBOX", "1")
            put("MOZ_DISABLE_SOCKET_PROCESS_SANDBOX", "1")
            put("MOZ_DISABLE_UTILITY_SANDBOX", "1")
            put("PATH", "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin")
        }
        pb.redirectErrorStream(true)
        return pb
    }

    suspend fun runInProotStreaming(cmd: String, onLine: (String) -> Unit): String = withContext(Dispatchers.IO) {
        if (!File(nativeDir, "libproot.so").exists()) return@withContext "libproot.so missing"
        if (!File(rootfsDir, "bin/sh").exists() && !File(rootfsDir, "usr/bin/sh").exists()) {
            return@withContext "Rootfs empty. Tap 'Setup Trixie XFCE4' first."
        }
        val p = buildProot(cmd).start()
        p.inputStream.bufferedReader().forEachLine { onLine(it) }
        val code = p.waitFor()
        onLine("Exit $code")
        "Exit $code"
    }

    fun stopDesktop() {
        runCatching {
            val f = File(tmpDir, "desktop.pids")
            if (f.exists()) {
                f.readLines().mapNotNull { it.trim().toIntOrNull() }.forEach { pid ->
                    runCatching { Os.kill(pid, 9) }
                }
                f.delete()
            }
        }
        stopAudioServer()
    }

    fun ensureBundledMesaKgsl(onLine: ((String) -> Unit)? = null, force: Boolean = false) {
        val logFile = File(tmpDir, "mesa_install.log")
        fun log(msg: String) {
            runCatching { logFile.appendText(msg + "\n") }
            onLine?.invoke(msg)
        }
        if (!hasTrixie()) { log("skip: no trixie"); return }
        if (activeProfile().distro.contains("Ubuntu", true)) { log("skip bundled debian mesa on Ubuntu"); return }
        val mesaVer = ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE).getString("mesa_ver", "27.0") ?: "27.0"
        val marker = File(rootfsDir, ".camel_mesa_ver")
        val icdOk = File(rootfsDir, "usr/share/vulkan/icd.d/freedreno_icd.aarch64.json").exists()
        if (!force && icdOk && marker.exists() && marker.readText().trim() == mesaVer) return

        logFile.writeText("=== Mesa install start: target=$mesaVer force=$force ===\n")
        val assetList = ctx.assets.list("")?.toSet() ?: emptySet()
        log("assets=" + assetList.filter { it.startsWith("mesa") })
        val assetName = listOf(
            "mesa-$mesaVer.tar.gz", "mesa-$mesaVer.tar",
            "mesa-27.0.tar.gz", "mesa-27.0.tar",
            "mesa-26.3.tar.gz", "mesa-26.3.tar",
            "mesa-26.2.tar.gz", "mesa-26.2.tar",
            "mesa-kgsl.tar.gz", "mesa-kgsl.tar"
        ).firstOrNull { it in assetList }
        if (assetName == null) {
            log("ERROR: no mesa asset found in APK assets!")
            return
        }

        log("Installing bundled $assetName via GNU tar...")
        val tmpTar = File(tmpDir, "mesa_install.tar.gz")
        try {
            ctx.assets.open(assetName).use { ins ->
                FileOutputStream(tmpTar).use { ins.copyTo(it) }
            }
            log("copied tmpTar size=" + tmpTar.length())
            val installCmd = "set -x; rm -f /usr/lib/aarch64-linux-gnu/libgallium-*.so /usr/lib/aarch64-linux-gnu/libGLX_mesa* /usr/lib/aarch64-linux-gnu/libEGL_mesa* /usr/lib/aarch64-linux-gnu/libgbm.so* /usr/lib/aarch64-linux-gnu/libvulkan_freedreno.so /usr/lib/aarch64-linux-gnu/dri/*_dri.so && tar --no-same-owner --overwrite -xf /tmp/mesa_install.tar.gz -C / && ldconfig"
            val proc = buildProot(installCmd).start()
            proc.inputStream.bufferedReader().forEachLine { line -> log(line) }
            val code = proc.waitFor()
            log("proot tar exit=$code")
            if (code == 0) {
                marker.writeText("$mesaVer\n")
                log("Bundled Mesa $mesaVer installed OK.")
            }
        } catch (t: Throwable) {
            log("EXCEPTION: " + t.stackTraceToString())
        } finally {
            tmpTar.delete()
        }
    }

    private fun ensureVkmarkWrapper() {
        val bin = File(rootfsDir, "usr/bin/vkmark")
        val wrap = File(rootfsDir, "usr/local/bin/vkmark")
        if (bin.exists() && !wrap.exists()) {
            wrap.parentFile?.mkdirs()
            wrap.writeText(
                "#!/bin/sh\n" +
                "for a in \"\$@\"; do\n" +
                "  case \"\$a\" in\n" +
                "    --winsys|--winsys=*|-w|-h|--help|--version|-v) exec /usr/bin/vkmark \"\$@\" ;;\n" +
                "  esac\n" +
                "done\n" +
                "exec /usr/bin/vkmark --winsys xcb \"\$@\"\n"
            )
            wrap.setExecutable(true, false)
        }
    }

    private fun ensureTerminalDefaults(force: Boolean = false) {
        val marker = File(rootfsDir, ".camel_term_90x30")
        if (!force && marker.exists()) return
        File(rootfsDir, "root/.config/xfce4/xfconf/xfce-perchannel-xml/xfce4-terminal.xml").apply {
            parentFile?.mkdirs()
            writeText(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<channel name=\"xfce4-terminal\" version=\"1.0\">\n" +
                "  <property name=\"font-name\" type=\"string\" value=\"Monospace 9\"/>\n" +
                "  <property name=\"font-use-system\" type=\"bool\" value=\"false\"/>\n" +
                "  <property name=\"misc-default-geometry\" type=\"string\" value=\"90x30\"/>\n" +
                "</channel>\n"
            )
        }
        marker.writeText("ok\n")
    }

    fun ensureBundledPapirusIcons(onLine: ((String) -> Unit)? = null, force: Boolean = false) {
        if (!hasTrixie()) return
        val marker = File(rootfsDir, ".camel_papirus_v1")
        val iconOk = File(rootfsDir, "usr/share/icons/Papirus-Dark/index.theme").exists()
        if (!force && iconOk && marker.exists()) return
        val assetList = ctx.assets.list("")?.toSet() ?: emptySet()
        val assetName = listOf("papirus-icons.tar.gz", "papirus-icons.tar").firstOrNull { it in assetList } ?: return

        onLine?.invoke("Installing bundled Papirus icon theme via GNU tar...")
        val tmpTar = File(tmpDir, "papirus_install.tar")
        runCatching {
            ctx.assets.open(assetName).use { ins ->
                FileOutputStream(tmpTar).use { ins.copyTo(it) }
            }
            val proc = buildProot("tar --no-same-owner --overwrite -xf /tmp/papirus_install.tar -C / && (gtk-update-icon-cache -f /usr/share/icons/Papirus-Dark 2>/dev/null || true)").start()
            proc.inputStream.bufferedReader().forEachLine { line -> onLine?.invoke(line) }
            val code = proc.waitFor()
            if (code == 0) {
                marker.writeText("ok\n")
                android.util.Log.i("CamelLinux", "Bundled Papirus icons installed")
                onLine?.invoke("Bundled Papirus icons installed.")
            } else {
                android.util.Log.e("CamelLinux", "Papirus extract exit=$code")
                onLine?.invoke("Bundled Papirus extract exit=$code")
            }
        }.onFailure {
            android.util.Log.e("CamelLinux", "Papirus failed", it)
            onLine?.invoke("Bundled Papirus failed: ${it.message}")
        }
        tmpTar.delete()
    }

    private fun ensureWineDesktopIntegration(force: Boolean = false) {
        val marker = File(rootfsDir, ".camel_wine_menu_v17")
        if (!force && marker.exists()) return
        try {
            listOf(
                "usr/local/bin/winehub-run",
                "usr/local/bin/install-steam-legacy",
                "usr/local/bin/install-steam-legacy-worker",
                "root/Desktop/Install Steam (Legacy).desktop",
                "usr/share/applications/steam-legacy.desktop",
                "opt/apps/winaddons.exe",
                "usr/share/applications/wine.desktop"
            ).forEach { File(rootfsDir, it).delete() }
            File(rootfsDir, "opt/apps/7-Zip").deleteRecursively()
            runCatching { java.nio.file.Files.deleteIfExists(File(rootfsDir, "data/data/com.camelos.app/r").toPath()) }

            val assetList = ctx.assets.list("")?.toSet() ?: emptySet()
            for (appFile in listOf("wfm.exe", "libcdio.dll", "TestD3D.exe", "GPUInfo.exe")) {
                if (appFile in assetList) {
                    File(rootfsDir, "opt/apps/$appFile").apply {
                        parentFile?.mkdirs()
                        ctx.assets.open(appFile).use { ins -> FileOutputStream(this).use { ins.copyTo(it) } }
                        setExecutable(true, false)
                    }
                }
            }

            File(rootfsDir, "usr/local/bin/wine-run").apply {
                parentFile?.mkdirs()
                writeText(
                    "#!/bin/sh\n" +
                    "[ -z \"\$1\" ] && exit 1\n" +
                    "export DISPLAY=\"\${DISPLAY:-:0}\"\n" +
                    "export WINEDEBUG=\"\${WINEDEBUG:--all}\"\n" +
                    "export WINEESYNC=\"\${WINEESYNC:-1}\"\n" +
                    "export WINEDLLOVERRIDES=\"\${WINEDLLOVERRIDES:-d3d8,d3d9=b;d3d10core,d3d11,d3d12,d3d12core,dxgi=n,b}\"\n" +
                    "export VKD3D_CONFIG=\"\${VKD3D_CONFIG:-skip_application_workarounds,no_upload_hvv,nodxr,no_staggered_submit}\"\n" +
                    "export VKD3D_FEATURE_LEVEL=\"\${VKD3D_FEATURE_LEVEL:-12_1}\"\n" +
                    "export VKD3D_SHADER_MODEL=\"\${VKD3D_SHADER_MODEL:-6_6}\"\n" +
                    "export VKD3D_DEBUG=none\n" +
                    "export MESA_VK_WSI_PRESENT_MODE=\"\${MESA_VK_WSI_PRESENT_MODE:-immediate}\"\n" +
                    "export STAGING_SHARED_MEMORY=1\n" +
                    "export DXVK_HUD=\"\${DXVK_HUD:-fps,memory,gpuload}\"\n" +
                    "export BOX64_DYNAREC_SAFEFLAGS=1\n" +
                    "export BOX64_DYNAREC_FASTNAN=1\n" +
                    "export BOX64_DYNAREC_FASTROUND=1\n" +
                    "export BOX64_DYNAREC_BIGBLOCK=2\n" +
                    "export BOX64_DYNAREC_FORWARD=512\n" +
                    "export BOX64_DYNAREC_WAIT=1\n" +
                    "export BOX64_AVX=1\n" +
                    "export BOX64_UNITYPLAYER=1\n" +
                    "export MESA_SHADER_CACHE_DISABLE=false\n" +
                    "export MESA_SHADER_CACHE_MAX_SIZE=512MB\n" +
                    "if [ ! -f /root/.wine/.camel_wined3d_v7 ]; then\n" +
                    "  wineboot -u >/dev/null 2>&1 || true\n" +
                    "  mkdir -p /root/.wine/dosdevices /root/.wine/drive_c/windows\n" +
                    "  [ -d /mnt/shared/Download ] && ln -sfn /mnt/shared/Download /root/.wine/dosdevices/d:\n" +
                    "  mkdir -p /root/.wine/drive_c/windows/system32\n" +
                    "  [ -f /opt/apps/wfm.exe ] && cp -f /opt/apps/wfm.exe /root/.wine/drive_c/windows/wfm.exe\n" +
                    "  [ -f /opt/apps/libcdio.dll ] && cp -f /opt/apps/libcdio.dll /root/.wine/drive_c/windows/libcdio.dll && cp -f /opt/apps/libcdio.dll /root/.wine/drive_c/windows/system32/libcdio.dll\n" +
                    "  wine reg add 'HKCU\\Control Panel\\Desktop' /v LogPixels /t REG_DWORD /d 120 /f >/dev/null 2>&1 || true\n" +
                    "  wine reg add 'HKCU\\Control Panel\\Desktop' /v Win8DpiScaling /t REG_DWORD /d 1 /f >/dev/null 2>&1 || true\n" +
                    "  wineserver -k >/dev/null 2>&1 || true\n" +
                    "  SM=\"/root/.wine/drive_c/ProgramData/Microsoft/Windows/Start Menu/Programs\"\n" +
                    "  WD=\"/root/.wine/drive_c/users/root/Desktop\"\n" +
                    "  mkdir -p \"\$SM\" \"\$WD\"\n" +
                    "  [ -f /opt/apps/TestD3D.exe ] && cp -f /opt/apps/TestD3D.exe \"\$SM/TestD3D.exe\" && cp -f /opt/apps/TestD3D.exe \"\$WD/TestD3D.exe\"\n" +
                    "  [ -f /opt/apps/GPUInfo.exe ] && cp -f /opt/apps/GPUInfo.exe \"\$SM/GPUInfo.exe\" && cp -f /opt/apps/GPUInfo.exe \"\$WD/GPUInfo.exe\"\n" +
                    "  touch /root/.wine/.camel_wined3d_v7\n" +
                    "fi\n" +
                    "if [ -e \"\$1\" ]; then\n" +
                    "  TARGET=\"\$(readlink -f \"\$1\" 2>/dev/null || printf '%s' \"\$1\")\"\n" +
                    "  cd \"\$(dirname \"\$TARGET\")\" 2>/dev/null || true\n" +
                    "else\n" +
                    "  TARGET=\"\$1\"\n" +
                    "fi\n" +
                    "shift\n" +
                    "case \"\$TARGET\" in\n" +
                    "  *.msi|*.MSI) exec wine msiexec /i \"\$TARGET\" \"\$@\" ;;\n" +
                    "  *) exec wine \"\$TARGET\" \"\$@\" ;;\n" +
                    "esac\n"
                )
                setExecutable(true, false)
            }

            File(rootfsDir, "usr/local/bin/wine-desktop").apply {
                parentFile?.mkdirs()
                writeText(
                    "#!/bin/sh\n" +
                    "FM=\"winefile\"\n" +
                    "[ -f /opt/apps/wfm.exe ] && FM=\"/opt/apps/wfm.exe\"\n" +
                    "echo \"1280x720\" > /tmp/.camel_res_override\n" +
                    "sleep 0.5\n" +
                    "(sleep 1.2; xprop -name \"shell - Wine Desktop\" -f _NET_WM_STATE 32a -set _NET_WM_STATE _NET_WM_STATE_FULLSCREEN 2>/dev/null || true) &\n" +
                    "/usr/local/bin/wine-run explorer.exe /desktop=shell,1280x720 \"\$FM\"\n" +
                    "rm -f /tmp/.camel_res_override\n"
                )
                setExecutable(true, false)
            }

            val wineRunDesktop = "[Desktop Entry]\nVersion=1.0\nType=Application\nName=Run with Wine 🍷\nComment=Launch Windows executable with Hangover Wine (Freedreno)\nExec=/usr/local/bin/wine-run %f\nIcon=wine\nTerminal=false\nCategories=System;Emulator;\nMimeType=application/x-ms-dos-executable;application/x-dosexec;application/x-msdownload;application/vnd.microsoft.portable-executable;application/x-msi;\n"
            val wineDeskEntry = "[Desktop Entry]\nVersion=1.0\nType=Application\nName=Wine Hangover Desktop\nComment=Open Wine Desktop (Start Taskbar + Computer File Manager)\nExec=/usr/local/bin/wine-desktop\nIcon=wine\nTerminal=false\nCategories=System;Emulator;\n"

            File(rootfsDir, "usr/share/applications/wine-run.desktop").apply { parentFile?.mkdirs(); writeText(wineRunDesktop) }
            File(rootfsDir, "usr/share/applications/wine-desktop.desktop").apply { parentFile?.mkdirs(); writeText(wineDeskEntry) }
            File(rootfsDir, "usr/share/applications/testd3d-wine.desktop").apply {
                parentFile?.mkdirs()
                writeText("[Desktop Entry]\nVersion=1.0\nType=Application\nName=TestD3D (Wine)\nExec=/usr/local/bin/wine-run /opt/apps/TestD3D.exe\nIcon=wine\nTerminal=false\nCategories=System;\n")
            }
            File(rootfsDir, "usr/share/applications/gpuinfo-wine.desktop").apply {
                parentFile?.mkdirs()
                writeText("[Desktop Entry]\nVersion=1.0\nType=Application\nName=GPUInfo (Wine)\nExec=/usr/local/bin/wine-run /opt/apps/GPUInfo.exe\nIcon=wine\nTerminal=false\nCategories=System;\n")
            }
            File(rootfsDir, "root/Desktop/Wine Hangover Desktop.desktop").apply { parentFile?.mkdirs(); writeText(wineDeskEntry); setExecutable(true, false) }

            File(rootfsDir, "root/.config/mimeapps.list").apply {
                parentFile?.mkdirs()
                val cur = if (exists()) readText() else ""
                if (!cur.contains("wine-run.desktop")) {
                    writeText(
                        "[Default Applications]\n" +
                        "application/x-ms-dos-executable=wine-run.desktop\n" +
                        "application/x-dosexec=wine-run.desktop\n" +
                        "application/x-msdownload=wine-run.desktop\n" +
                        "application/vnd.microsoft.portable-executable=wine-run.desktop\n" +
                        "application/x-msi=wine-run.desktop\n"
                    )
                }
            }
            File(rootfsDir, "root/.config/Thunar/uca.xml").apply {
                parentFile?.mkdirs()
                val act = "<action>\n  <icon>wine</icon>\n  <name>Run with Wine 🍷</name>\n  <submenu></submenu>\n  <unique-id>1700000001-1</unique-id>\n  <command>/usr/local/bin/wine-run %f</command>\n  <description>Run Windows executable with Hangover Wine</description>\n  <range>*</range>\n  <patterns>*.exe;*.EXE;*.msi;*.MSI</patterns>\n  <other-files/>\n</action>"
                val cur = if (exists()) readText() else ""
                if (!cur.contains("/usr/local/bin/wine-run")) {
                    if (cur.contains("</actions>")) writeText(cur.replace("</actions>", "$act\n</actions>"))
                    else writeText("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<actions>\n$act\n</actions>\n")
                }
            }
            marker.writeText("ok\n")
        } catch (t: Throwable) {
            android.util.Log.e("CamelLinux", "wine integration failed", t)
        }
    }
    private fun ensureDefaultWallpaper(force: Boolean = false) {
        if (!hasTrixie()) return
        val marker = File(rootfsDir, ".camel_bg_v1")
        if (!force && marker.exists()) return
        runCatching {
            val assetList = ctx.assets.list("")?.toSet() ?: emptySet()
            if ("camel-hook-background.png" !in assetList) return
            val bgFile = File(rootfsDir, "usr/share/backgrounds/camel-hook-background.png").apply {
                parentFile?.mkdirs()
                ctx.assets.open("camel-hook-background.png").use { ins -> FileOutputStream(this).use { ins.copyTo(it) } }
            }
            val bgPath = "/usr/share/backgrounds/camel-hook-background.png"
            val wsXml = (0..3).joinToString("\n") { ws ->
                """      <property name="workspace$ws" type="empty">
        <property name="color-style" type="int" value="0"/>
        <property name="image-style" type="int" value="5"/>
        <property name="last-image" type="string" value="$bgPath"/>
      </property>"""
            }
            val deskXml = """<?xml version="1.0" encoding="UTF-8"?>
<channel name="xfce4-desktop" version="1.0">
  <property name="backdrop" type="empty">
    <property name="screen0" type="empty">
      <property name="monitorCAMEL-OS" type="empty">
$wsXml
      </property>
      <property name="monitor0" type="empty">
$wsXml
      </property>
    </property>
  </property>
</channel>
"""
            File(rootfsDir, "root/.config/xfce4/xfconf/xfce-perchannel-xml/xfce4-desktop.xml").apply {
                parentFile?.mkdirs()
                writeText(deskXml)
            }
            File(tmpDir, ".camel_apply_bg").writeText("1")
            if (bgFile.exists()) marker.writeText("ok\n")
        }
    }

    fun startDesktopBackground(): java.lang.Process? {
        if (!hasTrixie() || !hasDesktop()) return null
        stopDesktop()
        runCatching { File(tmpDir, ".camel_res_override").delete() }
        ensureWineDesktopIntegration()
        ensureDefaultWallpaper()
        ensureBundledMesaKgsl()
        ensureBundledPapirusIcons()
        ensureVkmarkWrapper()
        ensureTerminalDefaults()

        // Audio failure must not prevent XFCE from starting.
        if (!startAudioServer()) {
            android.util.Log.e(
                "CamelAudio",
                "PulseAudio unavailable; starting XFCE without audio"
            )
        }

        val useKde = activeProfile().de.contains("KDE", true) && File(rootfsDir, "usr/bin/startplasma-x11").exists() ||
            (!File(rootfsDir, "usr/bin/xfce4-session").exists() && File(rootfsDir, "usr/bin/startplasma-x11").exists())

        val launch = if (useKde) """
            exec > /tmp/desktop.log 2>&1
            rm -f /tmp/.X0-lock /tmp/desktop.pids 2>/dev/null || true
            chmod 1777 /tmp /dev/shm 2>/dev/null || true
            [ -s /etc/machine-id ] || dbus-uuidgen --ensure=/etc/machine-id 2>/dev/null || true
            export DISPLAY=:0
            export PULSE_SERVER=tcp:127.0.0.1:4714
            export XWAYLAND_FORCE_KGSL_SURFACELESS=1
            export EGL_PLATFORM=surfaceless
            export XDG_RUNTIME_DIR=/tmp/runtime-Gass
            mkdir -p "${'$'}XDG_RUNTIME_DIR" /root/.cache /root/.config /root/.local/share
            chmod 700 "${'$'}XDG_RUNTIME_DIR"
            exec dbus-launch --exit-with-session startplasma-x11
        """.trimIndent() else """
            exec > /tmp/desktop.log 2>&1
            rm -f /tmp/.X0-lock /tmp/desktop.pids 2>/dev/null || true
            chmod 1777 /tmp /dev/shm 2>/dev/null || true
            [ -s /etc/machine-id ] || dbus-uuidgen --ensure=/etc/machine-id 2>/dev/null || true
            export DISPLAY=:0
            mkdir -p /tmp/runtime-root /root/.cache /root/.config /root/.local/share
            chmod 700 /tmp/runtime-root
            export XDG_RUNTIME_DIR=/tmp/runtime-root
            xsetroot -solid "#0E1628" 2>/dev/null || true
            exec dbus-launch --exit-with-session sh -c '
              xfwm4 --compositor=off & echo ${'$'}! >> /tmp/desktop.pids
              sleep 0.4
              xfsettingsd & echo ${'$'}! >> /tmp/desktop.pids
              xfce4-panel & echo ${'$'}! >> /tmp/desktop.pids
              xfdesktop & echo ${'$'}! >> /tmp/desktop.pids
              update-desktop-database /usr/share/applications 2>/dev/null || true
              if [ -f /tmp/.camel_apply_bg ]; then
                (sleep 2; xfconf-query -c xfce4-desktop -l 2>/dev/null | grep last-image | while read p; do xfconf-query -c xfce4-desktop -p "${'$'}p" -s /usr/share/backgrounds/camel-hook-background.png 2>/dev/null; done; rm -f /tmp/.camel_apply_bg) &
              fi
              wait
            '
        """.trimIndent()
        return buildProot(launch).start()
    }

    fun readDesktopLog(): String {
        val f = File(tmpDir, "desktop.log")
        val desk = if (f.exists()) f.readLines().takeLast(6).joinToString("\n") else "No desktop.log yet"
        val lorie = runCatching {
            val proc = ProcessBuilder("logcat", "-d", "-v", "brief", "-t", "150").redirectErrorStream(true).start()
            val lines = proc.inputStream.bufferedReader().readLines()
                .filter { it.contains("lorie", true) || it.contains("dri3", true) || it.contains("hardwarebuffer", true) || it.contains("gles-renderer", true) }
                .takeLast(6)
            proc.waitFor(300, java.util.concurrent.TimeUnit.MILLISECONDS)
            lines.joinToString("\n")
        }.getOrDefault("")
        return if (lorie.isNotEmpty()) "$desk\n--- XLORIE ---\n$lorie" else desk
    }
}
