import shutil, time, sys

F = "winehub/src/main/java/com/winlator/xenvironment/components/BionicWineLauncherComponent.java"
src = open(F, encoding="utf-8").read()
shutil.copy(F, F + ".bak-gpu-" + time.strftime("%Y%m%d-%H%M%S"))

def must_replace(s, old, new, label):
    if old not in s:
        print("ANCHOR NOT FOUND, nothing written:", label)
        sys.exit(1)
    return s.replace(old, new, 1)

# 1) force a fresh extraction of wine_libs and check the critical GPU files
src = must_replace(src, '".v12_done"', '".v13_done"', "marker name")
src = must_replace(
    src,
    '|| !new File(libsDir, "libEGL_mesa.so.0").exists()) {',
    '|| !new File(libsDir, "libEGL_mesa.so.0").exists()'
    ' || !new File(libsDir, "zink_dri.so").exists()'
    ' || !new File(libsDir, "libvulkan_wrapper.so").exists()'
    ' || !new File(libsDir, "wrapper_icd.aarch64.json").exists()'
    ' || !new File(libsDir, "libgallium-26.3.0-devel.so").exists()) {',
    "extraction condition")

# 2) remove the hard-coded libEGL size check
src = must_replace(src, 'eglLnk.length() != 73712L', 'eglLnk.length() == 0', "EGL size check")

# 3) set the EGL vendor file for every GPU tier
src = must_replace(
    src,
    'File wrapperDiagDir = new File(ctx.getExternalFilesDir(null), "dxvk-logs");',
    'env.put("__EGL_VENDOR_LIBRARY_FILENAMES", new File(libsDir, "50_mesa.json").getAbsolutePath());\n'
    '        File wrapperDiagDir = new File(ctx.getExternalFilesDir(null), "dxvk-logs");',
    "wrapperDiagDir")

# 4) write the final environment into wine.log before Wine starts
LOG = r'''try (java.io.FileWriter dbgFw = new java.io.FileWriter(logFile, true)) {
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
            '''
src = must_replace(src, 'proc = pb.start();', LOG + 'proc = pb.start();', "pb.start")

open(F, "w", encoding="utf-8").write(src)
print("OK: 4 patches applied")
