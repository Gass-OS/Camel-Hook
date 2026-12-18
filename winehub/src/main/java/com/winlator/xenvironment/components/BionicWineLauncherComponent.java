package com.winlator.xenvironment.components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Process;
import android.system.Os;

import com.winlator.core.Callback;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.GpuAutoProfile;
import com.winlator.core.ZipUtils;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.WineRegistryEditor;
import com.winlator.win32.MSBitmap;
import com.winlator.win32.MSLink;

import org.json.JSONArray;
import org.json.JSONObject;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xenvironment.EnvironmentComponent;
import com.winlator.xenvironment.RootFS;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class BionicWineLauncherComponent extends EnvironmentComponent {
    private final String bionicCmd;
    private final String screenSize;
    private final EnvVars extraEnvVars;
    private Callback<Integer> terminationCallback;
    private int pid = -1;
    private java.lang.Process proc;
    private GpuAutoProfile activeProfile;
    private GpuAutoProfile.Tier activeTier;

    public BionicWineLauncherComponent(String bionicCmd, String screenSize, EnvVars extraEnvVars) {
        this.bionicCmd = bionicCmd;
        this.screenSize = screenSize;
        this.extraEnvVars = extraEnvVars;
    }

    private static File installA8xxTurnipDriver(Context ctx) throws java.io.IOException {
        String driverId = "Mesa Turnip v27.0.0-20261125-r2-A8xx";
        File componentDir = new File(ctx.getFilesDir(),
                "installed_components/adrenotools_driver");
        File driverDir = new File(componentDir, driverId);
        File driverLib = new File(driverDir, "libvulkan_freedreno.so");
        File meta = new File(driverDir, "meta.json");

        if (!driverDir.isDirectory() && !driverDir.mkdirs()) {
            throw new java.io.IOException("Cannot create A8xx driver directory: " + driverDir);
        }

        if (!driverLib.isFile() || driverLib.length() == 0 ||
                !meta.isFile() || meta.length() == 0) {
            String[] assets = {
                    "adrenotools_a8xx/libvulkan_freedreno.so",
                    "adrenotools_a8xx/meta.json"
            };

            for (String asset : assets) {
                String filename = asset.substring(asset.lastIndexOf('/') + 1);
                File output = new File(driverDir, filename);

                try (java.io.InputStream in = ctx.getAssets().open(asset);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(output)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                    }
                    out.getFD().sync();
                }
            }
        }

        if (!driverLib.isFile() || driverLib.length() == 0 ||
                !meta.isFile() || meta.length() == 0) {
            throw new java.io.IOException("A8xx Turnip driver installation is incomplete");
        }

        try {
            Os.chmod(driverLib.getAbsolutePath(), 493);
        } catch (Throwable ignored) {}

        return driverDir;
    }

    private static File installPanvkDriver(Context ctx) throws java.io.IOException {
        String driverId = "PanVK Mali Bifrost-Valhall (kbase) (Mesa 27.0.0-devel r8)";
        File componentDir = new File(ctx.getFilesDir(), "installed_components/adrenotools_driver");
        File driverDir = new File(componentDir, driverId);
        File driverLib = new File(driverDir, "libvulkan_panfrost.so");
        File meta = new File(driverDir, "meta.json");
        if (!driverDir.isDirectory()) driverDir.mkdirs();
        if (!driverLib.isFile() || driverLib.length() == 0 || !meta.isFile()) {
            ZipUtils.extract(ctx, "graphics_driver/mali-panvk-27.0.0-devel-r8.zip", driverDir);
        }
        try { Os.chmod(driverLib.getAbsolutePath(), 493); } catch (Throwable ignored) {}
        return driverDir;
    }

    private static void installBionicDxvk(Context ctx, File prefixDir) {
        File windowsDir = new File(prefixDir, "drive_c/windows");
        File marker = new File(prefixDir, ".camel_dxvk_241_vkd3d_30b");
        File d3d11 = new File(windowsDir, "system32/d3d11.dll");
        File dxgi = new File(windowsDir, "system32/dxgi.dll");
        File d3d12 = new File(windowsDir, "system32/d3d12.dll");
        File d3d12core = new File(windowsDir, "system32/d3d12core.dll");

        if (marker.isFile() && d3d11.isFile() && dxgi.isFile() && d3d12.isFile() && d3d12core.isFile()) return;

        if (!windowsDir.isDirectory() && !windowsDir.mkdirs()) {
            throw new IllegalStateException("Cannot create Bionic Wine windows directory");
        }

        boolean extracted = TarCompressorUtils.extract(
                TarCompressorUtils.Type.ZSTD, ctx, "dxwrapper/dxvk-2.4.1.tzst", windowsDir);
        if (!extracted) {
            throw new IllegalStateException("Failed to install DXVK 2.4.1 into Bionic Wine prefix");
        }
        TarCompressorUtils.extract(
                TarCompressorUtils.Type.ZSTD, ctx, "dxwrapper/vkd3d-3.0b.tzst", windowsDir);

        try (java.io.FileWriter writer = new java.io.FileWriter(marker)) {
            writer.write("DXVK 2.4.1 + VKD3D 3.0b installed");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot write Bionic DXVK marker", e);
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) deleteRecursive(c);
        }
        f.delete();
    }

    private static void copyIfExists(File src, File dst) {
        if (!src.isFile()) return;
        File parent = dst.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        } catch (Throwable ignored) {}
        try { Os.chmod(dst.getAbsolutePath(), 493); } catch (Throwable ignored) {}
    }

    private static void copyTree(File src, File dst) {
        if (src.isDirectory()) {
            if (!dst.isDirectory()) dst.mkdirs();
            File[] children = src.listFiles();
            if (children != null) {
                for (File c : children) copyTree(c, new File(dst, c.getName()));
            }
        } else {
            copyIfExists(src, dst);
        }
    }

    private static void createBionicMenuEntry(JSONObject item, File currentDir) throws Exception {
        if (item.has("children")) {
            File sub = new File(currentDir, item.getString("name"));
            sub.mkdirs();
            JSONArray children = item.getJSONArray("children");
            for (int i = 0; i < children.length(); i++) {
                createBionicMenuEntry(children.getJSONObject(i), sub);
            }
        } else {
            File outputFile = new File(currentDir, item.getString("name") + ".lnk");
            MSLink.LinkInfo linkInfo = new MSLink.LinkInfo();
            String path = item.getString("path").replace("Z:/opt/apps/", "C:/opt/apps/");
            linkInfo.targetPath = path;
            linkInfo.arguments = item.optString("cmdArgs");
            String iconLoc = item.optString("iconLocation", path);
            if (iconLoc.startsWith("Z:/opt/wine/")) iconLoc = path;
            else iconLoc = iconLoc.replace("Z:/opt/apps/", "C:/opt/apps/");
            linkInfo.iconLocation = iconLoc;
            linkInfo.iconIndex = item.optInt("iconIndex", 0);
            String showCmd = item.optString("showCommand", "");
            if ("SW_SHOWMAXIMIZED".equals(showCmd)) linkInfo.showCommand = MSLink.SW_SHOWMAXIMIZED;
            else if ("SW_SHOWMINNOACTIVE".equals(showCmd)) linkInfo.showCommand = MSLink.SW_SHOWMINNOACTIVE;
            MSLink.createFile(linkInfo, outputFile);
        }
    }

    private static void installWinlatorDesktopTools(Context ctx, File prefixDir) {
        File windowsDir = new File(prefixDir, "drive_c/windows");
        File wfm = new File(windowsDir, "wfm.exe");
        File winhandler = new File(windowsDir, "winhandler.exe");
        File libcdio = new File(windowsDir, "libcdio.dll");
        File startMenuDir = new File(prefixDir, "drive_c/ProgramData/Microsoft/Windows/Start Menu");
        File marker = new File(prefixDir, ".camel_desktop_tools_v3");

        File dos = new File(prefixDir, "dosdevices");
        if (!dos.isDirectory()) dos.mkdirs();
        String[][] drives = {{"c:", "../drive_c"}, {"d:", "/storage/emulated/0"}, {"z:", "/"}};
        for (String[] d : drives) {
            try {
                File link = new File(dos, d[0]);
                if (link.exists() || java.nio.file.Files.isSymbolicLink(link.toPath())) link.delete();
                Os.symlink(d[1], link.getAbsolutePath());
            } catch (Throwable ignored) {}
        }

        if (marker.isFile() && wfm.isFile() && winhandler.isFile() && libcdio.isFile()
                && new File(prefixDir, "drive_c/opt/apps/AIO-Graphics-Test-64bit.exe").isFile()
                && new File(startMenuDir, "System Tools/Test DirectX 11 & 12 (64-bit).lnk").isFile()) {
            return;
        }

        File stage = new File(prefixDir, ".patch_stage");
        deleteRecursive(stage);
        stage.mkdirs();
        if (TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, ctx, "rootfs_patches.tzst", stage)) {
            File srcDir = new File(stage, "home/xuser/.wine/drive_c/windows");
            copyIfExists(new File(srcDir, "wfm.exe"), wfm);
            copyIfExists(new File(srcDir, "winhandler.exe"), winhandler);
            copyIfExists(new File(srcDir, "libcdio.dll"), libcdio);
            copyIfExists(new File(srcDir, "libcdio.dll"), new File(windowsDir, "syswow64/libcdio.dll"));
            copyIfExists(new File(srcDir, "syswow64/mfc42.dll"), new File(windowsDir, "syswow64/mfc42.dll"));
            File fontsDir = new File(srcDir, "Fonts");
            if (fontsDir.isDirectory()) {
                copyTree(fontsDir, new File(windowsDir, "Fonts"));
            }
            File optApps = new File(stage, "opt/apps");
            if (optApps.isDirectory()) {
                copyTree(optApps, new File(prefixDir, "drive_c/opt/apps"));
            }
        }
        deleteRecursive(stage);

        try {
            startMenuDir.mkdirs();
            String json = FileUtils.readString(ctx, "wine_startmenu.json");
            if (json != null && !json.isEmpty()) {
                JSONArray data = new JSONArray(json);
                for (int i = 0; i < data.length(); i++) {
                    createBionicMenuEntry(data.getJSONObject(i), startMenuDir);
                }
            }
        } catch (Throwable ignored) {}

        String[] demoAssets = {"AIO-Graphics-Test-64bit.exe", "AIO-Graphics-Test-32bit.exe"};
        File dstAppsDir = new File(prefixDir, "drive_c/opt/apps");
        if (!dstAppsDir.isDirectory()) dstAppsDir.mkdirs();
        for (String assetName : demoAssets) {
            File out = new File(dstAppsDir, assetName);
            try (java.io.InputStream in = ctx.getAssets().open("apps/" + assetName);
                 FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) != -1) fos.write(buf, 0, n);
            } catch (Throwable ignored) {}
            try { Os.chmod(out.getAbsolutePath(), 493); } catch (Throwable ignored) {}
        }

        try (java.io.FileWriter fw = new java.io.FileWriter(marker)) {
            fw.write("v3");
        } catch (Throwable ignored) {}
    }

    private static void installBionicWallpaper(Context ctx, File prefixDir, String screenSize) {
        try {
            Bitmap srcBitmap = null;
            File sdcardPng = new File("/sdcard/Download/wine-bionic.png");
            if (sdcardPng.isFile() && sdcardPng.canRead()) {
                srcBitmap = BitmapFactory.decodeFile(sdcardPng.getAbsolutePath());
            }
            if (srcBitmap == null) {
                try (java.io.InputStream in = ctx.getAssets().open("wine-bionic.png")) {
                    srcBitmap = BitmapFactory.decodeStream(in);
                } catch (Throwable ignored) {}
            }
            if (srcBitmap == null) return;

            if (srcBitmap.getHeight() > srcBitmap.getWidth()) {
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.postRotate(-90f);
                Bitmap rotated = Bitmap.createBitmap(srcBitmap, 0, 0, srcBitmap.getWidth(), srcBitmap.getHeight(), m, true);
                if (rotated != srcBitmap) {
                    srcBitmap.recycle();
                    srcBitmap = rotated;
                }
            }

            int targetW = 1280, targetH = 720;
            try {
                String[] parts = screenSize.split("x");
                if (parts.length == 2) {
                    targetW = Math.max(320, Integer.parseInt(parts[0].trim()));
                    targetH = Math.max(240, Integer.parseInt(parts[1].trim()));
                }
            } catch (Throwable ignored) {}

            Bitmap output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);
            canvas.drawColor(0xFF000000);
            float scale = Math.max((float) targetW / srcBitmap.getWidth(), (float) targetH / srcBitmap.getHeight());
            float drawW = srcBitmap.getWidth() * scale;
            float drawH = srcBitmap.getHeight() * scale;
            float left = (targetW - drawW) * 0.5f;
            float top = (targetH - drawH) * 0.5f;
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(srcBitmap,
                    new Rect(0, 0, srcBitmap.getWidth(), srcBitmap.getHeight()),
                    new RectF(left, top, left + drawW, top + drawH), paint);
            srcBitmap.recycle();

            File bmpFile = new File(prefixDir, "drive_c/windows/wallpaper.bmp");
            MSBitmap.create(output, bmpFile);
            output.recycle();

            File userReg = new File(prefixDir, "user.reg");
            if (userReg.isFile()) {
                try (WineRegistryEditor reg = new WineRegistryEditor(userReg)) {
                    reg.setStringValue("Control Panel\\Desktop", "Wallpaper", "C:\\windows\\wallpaper.bmp");
                    reg.setStringValue("Control Panel\\Desktop", "WallpaperStyle", "2");
                    reg.setStringValue("Control Panel\\Desktop", "TileWallpaper", "0");
                }
            }
        } catch (Throwable ignored) {}
    }

    public void setTerminationCallback(Callback<Integer> terminationCallback) {
        this.terminationCallback = terminationCallback;
    }

    @Override
    public void start() {
        stop();
        Context ctx = environment.getContext();
        RootFS rootFS = environment.getRootFS();
        File rootDir = rootFS.getRootDir();

        File libsDir = new File(ctx.getFilesDir(), "winlator/libs");
        if (!libsDir.isDirectory()) libsDir.mkdirs();
        File marker = new File(libsDir, ".v13_done");
        if (!marker.exists() || !new File(libsDir, "libGLX_mesa.so.0").exists() || !new File(libsDir, "libEGL_mesa.so.0").exists() || !new File(libsDir, "zink_dri.so").exists() || !new File(libsDir, "libvulkan_wrapper.so").exists() || !new File(libsDir, "wrapper_icd.aarch64.json").exists() || !new File(libsDir, "libgallium-26.3.0-devel.so").exists()) {
            try {
                String[] list = ctx.getAssets().list("wine_libs");
                if (list != null) {
                    byte[] buf = new byte[16384];
                    for (String name : list) {
                        File out = new File(libsDir, name);
                        if (out.exists() || java.nio.file.Files.isSymbolicLink(out.toPath())) out.delete();
                        try (java.io.InputStream ins = ctx.getAssets().open("wine_libs/" + name);
                             java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                            int n;
                            while ((n = ins.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                        try { Os.chmod(out.getAbsolutePath(), 493); } catch (Throwable ignored) {}
                    }
                }
                String[][] links = {
                    {"libfreetype.so.6", "libfreetype.so"}, {"libfontconfig.so.1", "libfontconfig.so"},
                    {"libX11.so.6", "libX11.so"}, {"libXext.so.6", "libXext.so"},
                    {"libXrender.so.1", "libXrender.so"}, {"libXrandr.so.2", "libXrandr.so"},
                    {"libXcursor.so.1", "libXcursor.so"}, {"libXfixes.so.3", "libXfixes.so"},
                    {"libXi.so.6", "libXi.so"}, {"libXxf86vm.so.1", "libXxf86vm.so"},
                    {"libXcomposite.so.1", "libXcomposite.so"}, {"libXdamage.so.1", "libXdamage.so"},
                    {"libXinerama.so.1", "libXinerama.so"}, {"libxcb.so.1", "libxcb.so"},
                    {"libXau.so.6", "libXau.so"}, {"libXdmcp.so.6", "libXdmcp.so"},
                    {"zink_dri.so", "libdril_dri.so"}, {"kgsl_dri.so", "libdril_dri.so"},
                    {"swrast_dri.so", "libdril_dri.so"}
                };
                for (String[] l : links) {
                    try {
                        File f = new File(libsDir, l[0]);
                        if (f.exists()) f.delete();
                        Os.symlink(l[1], f.getAbsolutePath());
                    } catch (Throwable ignored) {}
                }
                try (java.io.FileWriter fw = new java.io.FileWriter(new File(libsDir, "freedreno_icd.json"))) {
                    fw.write("{\"file_format_version\":\"1.0.1\",\"ICD\":{\"library_path\":\"" + libsDir.getAbsolutePath() + "/libvulkan_freedreno.so\",\"api_version\":\"1.4.359\"}}");
                }
                try (java.io.FileWriter fw = new java.io.FileWriter(marker)) { fw.write("ok"); }
            } catch (Throwable ignored) {}
        }

        try {
            rootFS.getTmpDir().mkdirs();
            File tLink = new File(ctx.getDataDir(), "t");
            java.nio.file.Files.deleteIfExists(tLink.toPath());
            Os.symlink(rootFS.getTmpDir().getAbsolutePath(), tLink.getAbsolutePath());
        } catch (Throwable ignored) {}

        File baseDir = new File(ctx.getFilesDir(), "winlator");
        File wineDir = new File(baseDir, "wine");
        File prefixDir = new File(baseDir, "prefix");
        installBionicDxvk(ctx, prefixDir);
        installWinlatorDesktopTools(ctx, prefixDir);
        if ("desktop".equals(bionicCmd)) {
            installBionicWallpaper(ctx, prefixDir, screenSize);
        }

        File logDir = new File(ctx.getFilesDir(), "tmp");
        if (!logDir.isDirectory()) logDir.mkdirs();
        File logFile = new File(logDir, "wine.log");

        File wine = new File(wineDir, "bin/wine");
        if (!wine.exists()) wine = new File(wineDir, "bin/wine64");
        File binDir = wine.getParentFile();
        File unixDir = new File(wineDir, "lib/wine/aarch64-unix");

        List<String> cmd = new ArrayList<>();
        cmd.add(wine.getAbsolutePath());
        cmd.add("C:\\windows\\system32\\explorer.exe");
        if ("desktop".equals(bionicCmd)) {
            cmd.add("/desktop=shell," + screenSize);
            if (new File(prefixDir, "drive_c/windows/winhandler.exe").isFile()
                    && new File(prefixDir, "drive_c/windows/wfm.exe").isFile()) {
                cmd.add("C:\\windows\\winhandler.exe");
                cmd.add("/dir");
                cmd.add("C:\\windows");
                cmd.add("wfm.exe");
            } else {
                cmd.add("C:\\windows\\system32\\winefile.exe");
            }
        } else if ("winecfg".equals(bionicCmd)) {
            cmd.add("/desktop=CAMEL," + screenSize);
            cmd.add("C:\\windows\\system32\\winecfg.exe");
        } else {
            cmd.add("/desktop=CAMEL," + screenSize);
            cmd.add(bionicCmd);
        }

        try {
            activeProfile = GpuAutoProfile.detect(ctx);
            activeTier = activeProfile.resolveActiveTier(ctx);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            configureBionicEnv(ctx, rootFS, libsDir, wineDir, prefixDir, binDir, unixDir, wine, pb.environment(), activeTier);

            try (java.io.FileWriter fw = new java.io.FileWriter(logFile, false)) {
                StringBuilder glDiag = new StringBuilder();
                for (String u : new String[]{"win32u.so", "winex11.so", "opengl32.so"}) {
                    File uf = new File(unixDir, u);
                    if (uf.isFile()) {
                        byte[] ub = java.nio.file.Files.readAllBytes(uf.toPath());
                        String us = new String(ub, java.nio.charset.StandardCharsets.ISO_8859_1);
                        java.util.LinkedHashSet<String> hits = new java.util.LinkedHashSet<>();
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile("lib(?:GL|EGL|GLES|X11|xcb)[^\\x00\\s]{0,30}\\.so(?:\\.[0-9]+)*").matcher(us);
                        while (m.find() && hits.size() < 12) hits.add(m.group());
                        glDiag.append("[").append(u).append("] ").append(hits).append("\n");
                    }
                }
                File eglF = new File(libsDir, "libEGL.so.1");
                glDiag.append("libEGL.so.1 size=").append(eglF.length()).append(" symlink=").append(java.nio.file.Files.isSymbolicLink(eglF.toPath())).append("\n");
                fw.write("GPU=" + (activeProfile != null ? activeProfile.renderer : "?") + " | Tier=" + (activeTier != null ? activeTier.id : "?") + "\n" + glDiag + "Winlator XServer + Bionic Wine: " + String.join(" ", cmd) + "\n");
            } catch (Throwable ignored) {}

            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
            try (java.io.FileWriter dbgFw = new java.io.FileWriter(logFile, true)) {
                dbgFw.write("\n=== Bionic GPU Env ===\n");
                String[] dbgKeys = {"LD_LIBRARY_PATH","LIBGL_DRIVERS_PATH","__EGL_VENDOR_LIBRARY_FILENAMES",
                        "__GLX_VENDOR_LIBRARY_NAME","MESA_LOADER_DRIVER_OVERRIDE","GALLIUM_DRIVER",
                        "VK_ICD_FILENAMES","VK_DRIVER_FILES","ADRENOTOOLS_DRIVER_PATH",
                        "ADRENOTOOLS_HOOKS_PATH","ADRENOTOOLS_DRIVER_NAME","DISPLAY","TMPDIR",
                        "WINEDEBUG","WINEDLLOVERRIDES"};
                for (String dbgK : dbgKeys) dbgFw.write(dbgK + "=" + pb.environment().get(dbgK) + "\n");
                File dbgIcd = new File(libsDir, "wrapper_icd.aarch64.json");
                File dbgZink = new File(libsDir, "zink_dri.so");
                dbgFw.write("icd.exists=" + dbgIcd.isFile() + " zink.exists=" + dbgZink.isFile() + " zink.size=" + dbgZink.length() + "\n");
                dbgFw.write("======================\n");
            } catch (Throwable ignored) {}
            proc = pb.start();
            try {
                Field f = proc.getClass().getDeclaredField("pid");
                f.setAccessible(true);
                pid = f.getInt(proc);
                f.setAccessible(false);
            } catch (Throwable ignored) {}

            Executors.newSingleThreadExecutor().execute(() -> {
                try {
                    long startMs = System.currentTimeMillis();
                    int status = proc.waitFor();
                    long elapsedMs = System.currentTimeMillis() - startMs;
                    if (activeProfile != null && activeTier != null && activeTier != GpuAutoProfile.Tier.LLVMPIPE) {
                        boolean fatalGpuError = false;
                        try {
                            String txt = FileUtils.readString(logFile);
                            if (txt != null && (txt.contains("vkCreateInstance failed")
                                    || txt.contains("Failed to initialize Vulkan")
                                    || txt.contains("No adapter found")
                                    || txt.contains("Failed to get a GL context")
                                    || (status != 0 && elapsedMs < 6000))) {
                                fatalGpuError = true;
                            }
                        } catch (Throwable ignored) {}
                        if (fatalGpuError) {
                            GpuAutoProfile.Tier next = activeProfile.advanceFallbackOnFailure(ctx, activeTier);
                            if (next != null) {
                                try (java.io.FileWriter fw = new java.io.FileWriter(logFile, true)) {
                                    fw.write("\n[GpuAutoProfile] Auto-fallback armed for next launch: " + activeTier.id + " -> " + next.id + "\n");
                                } catch (Throwable ignored) {}
                            }
                        }
                    }
                    pid = -1;
                    if (terminationCallback != null) terminationCallback.call(status);
                } catch (InterruptedException ignored) {}
            });
        } catch (Exception e) {
            try (java.io.FileWriter fw = new java.io.FileWriter(logFile, true)) {
                fw.write("Bionic LAUNCH ERROR: " + e + "\n");
            } catch (Throwable ignored) {}
        }
    }

    private void configureBionicEnv(Context ctx, RootFS rootFS, File libsDir, File wineDir,
                                    File prefixDir, File binDir, File unixDir, File wine,
                                    Map<String, String> env, GpuAutoProfile.Tier tier) throws java.io.IOException {
        File rootDir = rootFS.getRootDir();
        if (extraEnvVars != null) {
            for (String k : extraEnvVars) env.put(k, extraEnvVars.get(k));
        }
        env.put("WINEPREFIX", prefixDir.getAbsolutePath());
        env.put("WINELOADER", wine.getAbsolutePath());
        env.put("WINELOADERNOEXEC", "1");
        File ws = new File(binDir, "wineserver");
        if (ws.exists()) env.put("WINESERVER", ws.getAbsolutePath());
        env.put("WINEDLLPATH", new File(wineDir, "lib/wine").getAbsolutePath());
        env.put("LD_LIBRARY_PATH", ctx.getApplicationInfo().nativeLibraryDir + ":" + libsDir.getAbsolutePath()
                + ":" + unixDir.getAbsolutePath() + ":" + wineDir.getAbsolutePath() + "/lib:"
                + wineDir.getAbsolutePath() + "/lib64:/system/lib64:/vendor/lib64");
        env.put("FONTCONFIG_FILE", libsDir.getAbsolutePath() + "/fonts.conf");
        String[][] glLinks = {
            {"libEGL.so", "libEGL.so.1"},
            {"libEGL_mesa.so", "libEGL_mesa.so.0"},
            {"libGL.so", "libGL.so.1"},
            {"libGLX.so", "libGLX.so.0"},
            {"libGLX_mesa.so", "libGLX_mesa.so.0"},
            {"libGLdispatch.so", "libGLdispatch.so.0"},
            {"libvulkan.so", "libvulkan.so.1"},
            {"zink_dri.so", "libdril_dri.so"},
            {"virpipe_dri.so", "libdril_dri.so"},
            {"swrast_dri.so", "libdril_dri.so"},
            {"llvmpipe_dri.so", "libdril_dri.so"}
        };
        for (String[] pair : glLinks) {
            File lnk = new File(libsDir, pair[0]);
            File tgt = new File(libsDir, pair[1]);
            if (tgt.exists() && !lnk.exists()) {
                try { android.system.Os.symlink(pair[1], lnk.getAbsolutePath()); } catch (Throwable ignored) {}
            }
        }

        try {
            File eglLnk = new File(libsDir, "libEGL.so.1");
            try (java.io.FileWriter fw = new java.io.FileWriter(new File(libsDir, "50_mesa.json"))) {
                fw.write("{\"file_format_version\":\"1.0.0\",\"ICD\":{\"library_path\":\"" + libsDir.getAbsolutePath() + "/libEGL_mesa.so.0\"}}");
            }
            if (!eglLnk.isFile() || eglLnk.length() == 0 || java.nio.file.Files.isSymbolicLink(eglLnk.toPath())) {
                eglLnk.delete();
                try (java.io.InputStream ins = ctx.getAssets().open("wine_libs/libEGL.so.1");
                     java.io.FileOutputStream fos = new java.io.FileOutputStream(eglLnk)) {
                    byte[] b = new byte[16384]; int n;
                    while ((n = ins.read(b)) > 0) fos.write(b, 0, n);
                }
                Os.chmod(eglLnk.getAbsolutePath(), 493);
            }
        } catch (Throwable ignored) {}

        env.put("__EGL_VENDOR_LIBRARY_FILENAMES", new File(libsDir, "50_mesa.json").getAbsolutePath());
        File wrapperDiagDir = new File(ctx.getExternalFilesDir(null), "dxvk-logs");
        wrapperDiagDir.mkdirs();

        if (tier == GpuAutoProfile.Tier.ADRENO_TURNIP) {
            env.put("VK_ICD_FILENAMES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("VK_DRIVER_FILES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("WRAPPER_VK_VERSION", "1.3.296");
            env.put("WRAPPER_RESOURCE_TYPE", "auto");
            env.put("WRAPPER_DISABLE_PRESENT_WAIT", "0");
            env.put("MESA_VK_WSI_PRESENT_MODE", "mailbox");
            env.put("WRAPPER_EMULATE_BCN", "1");
            env.put("WRAPPER_USE_BCN_CACHE", "1");
            env.put("WRAPPER_BCN_GPU", "0");
            env.put("GALLIUM_DRIVER", "zink");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "zink");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("ZINK_CONTEXT_THREADED", "1");
            env.put("ZINK_DESCRIPTORS", "lazy");
            env.put("ZINK_DEBUG", "compact");
            env.put("MESA_GL_VERSION_OVERRIDE", "4.6");
            env.put("MESA_GLSL_VERSION_OVERRIDE", "460");
            env.put("LIBGL_DEBUG", "verbose");
            File a8xxDriverDir = installA8xxTurnipDriver(ctx);
            env.put("ADRENOTOOLS_DRIVER_PATH", a8xxDriverDir.getAbsolutePath() + File.separator);
            env.put("ADRENOTOOLS_HOOKS_PATH", ctx.getApplicationInfo().nativeLibraryDir);
            env.put("ADRENOTOOLS_DRIVER_NAME", "libvulkan_freedreno.so");
            env.put("WRAPPER_LOG_LEVEL", "info");
            env.put("WRAPPER_DIAG", "1");
            env.put("WRAPPER_DIAG_FILE", new File(wrapperDiagDir, "wrapper_diag.txt").getAbsolutePath());
            env.put("WRAPPER_LOG_FILE", new File(wrapperDiagDir, "wrapper.log").getAbsolutePath());
            env.put("MESA_VK_WSI_DEBUG", "all");
            env.put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=n,b");
        } else if (tier == GpuAutoProfile.Tier.MALI_PANVK) {
            env.put("VK_ICD_FILENAMES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("VK_DRIVER_FILES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("WRAPPER_VK_VERSION", "1.3.296");
            env.put("WRAPPER_RESOURCE_TYPE", "auto");
            env.put("WRAPPER_DISABLE_PRESENT_WAIT", "1");
            env.put("MESA_VK_WSI_PRESENT_MODE", "mailbox");
            env.put("WRAPPER_EMULATE_BCN", "1");
            env.put("WRAPPER_USE_BCN_CACHE", "1");
            env.put("WRAPPER_BCN_ASTC", "4x4");
            env.put("WRAPPER_BCN_GPU", "0");
            env.put("WRAPPER_EMULATE_BGRA8", "1");
            env.put("WRAPPER_EMULATE_PUSH_DESCRIPTOR", "1");
            env.put("GALLIUM_DRIVER", "zink");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "zink");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("ZINK_CONTEXT_THREADED", "1");
            File panvkDir = installPanvkDriver(ctx);
            env.put("ADRENOTOOLS_DRIVER_PATH", panvkDir.getAbsolutePath() + File.separator);
            env.put("ADRENOTOOLS_HOOKS_PATH", ctx.getApplicationInfo().nativeLibraryDir);
            env.put("ADRENOTOOLS_DRIVER_NAME", "libvulkan_panfrost.so");
            env.put("WRAPPER_LOG_LEVEL", "info");
            env.put("WRAPPER_DIAG", "1");
            env.put("WRAPPER_DIAG_FILE", new File(wrapperDiagDir, "wrapper_diag.txt").getAbsolutePath());
            env.put("WRAPPER_LOG_FILE", new File(wrapperDiagDir, "wrapper.log").getAbsolutePath());
            env.put("MESA_VK_WSI_DEBUG", "all");
            env.put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=n,b");
        } else if (tier == GpuAutoProfile.Tier.MALI_WRAPPER || tier == GpuAutoProfile.Tier.SYSTEM_WRAPPER) {
            env.put("VK_ICD_FILENAMES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("VK_DRIVER_FILES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("WRAPPER_VK_VERSION", "1.3.296");
            env.put("WRAPPER_RESOURCE_TYPE", "auto");
            env.put("WRAPPER_DISABLE_PRESENT_WAIT", "1");
            env.put("MESA_VK_WSI_PRESENT_MODE", "mailbox");
            env.put("WRAPPER_EMULATE_BCN", tier == GpuAutoProfile.Tier.MALI_WRAPPER ? "1" : "auto");
            env.put("WRAPPER_USE_BCN_CACHE", "1");
            env.put("WRAPPER_BCN_ASTC", "4x4");
            env.put("WRAPPER_BCN_GPU", "0");
            env.put("WRAPPER_EMULATE_BGRA8", "1");
            env.put("WRAPPER_EMULATE_PUSH_DESCRIPTOR", "1");
            env.put("GALLIUM_DRIVER", "zink");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "zink");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("ZINK_CONTEXT_THREADED", "1");
            env.remove("ADRENOTOOLS_DRIVER_PATH");
            env.remove("ADRENOTOOLS_DRIVER_NAME");
            env.put("WRAPPER_LOG_LEVEL", "info");
            env.put("WRAPPER_DIAG", "1");
            env.put("WRAPPER_DIAG_FILE", new File(wrapperDiagDir, "wrapper_diag.txt").getAbsolutePath());
            env.put("WRAPPER_LOG_FILE", new File(wrapperDiagDir, "wrapper.log").getAbsolutePath());
            env.put("MESA_VK_WSI_DEBUG", "all");
            env.put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=n,b");
        } else if (tier == GpuAutoProfile.Tier.VIRGL_ZINK) {
            env.put("GALLIUM_DRIVER", "zink");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "zink");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("ZINK_CONTEXT_THREADED", "1");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "zink");
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("VK_ICD_FILENAMES", libsDir.getAbsolutePath() + "/wrapper_icd.aarch64.json");
            env.put("WRAPPER_EMULATE_BCN", "1");
            env.put("MESA_GL_VERSION_OVERRIDE", "4.3");
            env.put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=b");
        } else {
            env.put("GALLIUM_DRIVER", "llvmpipe");
            env.put("LIBGL_ALWAYS_SOFTWARE", "1");
            env.put("MESA_LOADER_DRIVER_OVERRIDE", "llvmpipe");
            env.put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
            env.put("LIBGL_DRIVERS_PATH", libsDir.getAbsolutePath());
            env.put("WINEDLLOVERRIDES", "d3d8,d3d9,d3d10core,d3d11,d3d12,d3d12core,dxgi=b");
        }

        env.put("ANDROID_DATA", "/data");
        env.put("ANDROID_ROOT", "/system");
        env.put("PATH", binDir.getAbsolutePath() + ":/system/bin");
        env.put("WINEPATH", "C:\\windows\\system32;C:\\windows");
        env.put("TMPDIR", rootFS.getTmpDir().getAbsolutePath());
        File baseDir = prefixDir.getParentFile();
        env.put("HOME", baseDir.getAbsolutePath());
        env.put("DISPLAY", ":0");
        env.put("ANDROID_SYSVSHM_SERVER", rootDir.getAbsolutePath() + UnixSocketConfig.SYSVSHM_SERVER_PATH);
        env.put("PULSE_SERVER", "unix:" + rootDir.getAbsolutePath() + UnixSocketConfig.PULSE_SERVER_PATH);
        env.put("WINEESYNC", "1");
        env.put("WINE_FAST_YIELD", "1");
        env.put("HODLL", "libwow64fex.dll");
        env.put("HODLL64", "libarm64ecfex.dll");
        env.put("WINEDEBUG", "+wgl,err+x11drv");
        env.put("__EGL_VENDOR_LIBRARY_FILENAMES", libsDir.getAbsolutePath() + "/50_mesa.json");
        env.put("EGL_PLATFORM", "x11");
        env.put("EGL_LOG_LEVEL", "debug");
        env.put("VKD3D_FEATURE_LEVEL", "12_1");
        env.put("VKD3D_SHADER_MODEL", "6_6");
        env.put("VKD3D_DEBUG", "none");
        if (!"winecfg".equals(bionicCmd)) env.put("DXVK_HUD", "fps,memory,gpuload");
    }

    public void execInSession(String windowsExePath) {
        if (environment == null || windowsExePath == null || windowsExePath.isEmpty()) return;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                Context ctx = environment.getContext();
                RootFS rootFS = environment.getRootFS();
                File libsDir = new File(ctx.getFilesDir(), "winlator/libs");
                File baseDir = new File(ctx.getFilesDir(), "winlator");
                File wineDir = new File(baseDir, "wine");
                File prefixDir = new File(baseDir, "prefix");
                File wine = new File(wineDir, "bin/wine");
                if (!wine.exists()) wine = new File(wineDir, "bin/wine64");
                File binDir = wine.getParentFile();
                File unixDir = new File(wineDir, "lib/wine/aarch64-unix");

                GpuAutoProfile profile = activeProfile != null ? activeProfile : GpuAutoProfile.detect(ctx);
                GpuAutoProfile.Tier tier = activeTier != null ? activeTier : profile.resolveActiveTier(ctx);

                List<String> cmd = new ArrayList<>();
                cmd.add(wine.getAbsolutePath());
                cmd.add(windowsExePath);

                ProcessBuilder pb = new ProcessBuilder(cmd);
                configureBionicEnv(ctx, rootFS, libsDir, wineDir, prefixDir, binDir, unixDir, wine, pb.environment(), tier);
                File logFile = new File(new File(ctx.getFilesDir(), "tmp"), "wine.log");
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
                pb.start();
            } catch (Throwable ignored) {}
        });
    }

    @Override
    public void stop() {
        if (pid != -1) {
            Process.killProcess(pid);
            pid = -1;
        }
        if (proc != null) {
            try { proc.destroyForcibly(); } catch (Throwable ignored) { proc.destroy(); }
            proc = null;
        }
        try {
            if (environment != null) {
                Context ctx = environment.getContext();
                File baseDir = new File(ctx.getFilesDir(), "winlator");
                File ws = new File(baseDir, "wine/bin/wineserver");
                File prefixDir = new File(baseDir, "prefix");
                if (ws.isFile()) {
                    ProcessBuilder pb = new ProcessBuilder(ws.getAbsolutePath(), "-k");
                    pb.environment().put("WINEPREFIX", prefixDir.getAbsolutePath());
                    pb.environment().put("LD_LIBRARY_PATH", ctx.getApplicationInfo().nativeLibraryDir + ":" + new File(baseDir, "libs").getAbsolutePath());
                    java.lang.Process kp = pb.start();
                    kp.waitFor(500, java.util.concurrent.TimeUnit.MILLISECONDS);
                    kp.destroyForcibly();
                }
            }
        } catch (Throwable ignored) {}
    }
}
