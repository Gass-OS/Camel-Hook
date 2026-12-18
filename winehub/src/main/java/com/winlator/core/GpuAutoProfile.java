package com.winlator.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class GpuAutoProfile {
    public enum Family {
        ADRENO("Qualcomm Adreno"),
        MALI("ARM Mali"),
        XCLIPSE("Samsung Xclipse"),
        OTHER("Generic / Other");

        public final String label;
        Family(String label) { this.label = label; }
    }

    public enum Tier {
        ADRENO_TURNIP("adreno_turnip", "Adreno Turnip + Wrapper", true),
        MALI_WRAPPER("mali_wrapper", "Mali System Vulkan + Wrapper (BCn)", true),
        MALI_PANVK("mali_panvk", "Mali PanVK + Wrapper (BCn)", true),
        SYSTEM_WRAPPER("system_wrapper", "System Vulkan + Wrapper", true),
        VIRGL_ZINK("virgl_zink", "VirGL / Zink (WineD3D)", false),
        LLVMPIPE("llvmpipe", "LLVMpipe Software (WineD3D)", false);

        public final String id;
        public final String label;
        public final boolean usesDxvk;

        Tier(String id, String label, boolean usesDxvk) {
            this.id = id;
            this.label = label;
            this.usesDxvk = usesDxvk;
        }

        public static Tier fromId(String id) {
            for (Tier t : values()) {
                if (t.id.equals(id)) return t;
            }
            return null;
        }
    }

    public static final String PREF_FILE = "camel_cfg";
    public static final String KEY_MODE = "bionic_gpu_mode";
    public static final String KEY_FALLBACK_TIER = "bionic_auto_fallback_tier";
    public static final String KEY_LAST_RENDERER = "bionic_last_renderer";

    public final Family family;
    public final String renderer;
    public final String vendor;
    public final short adrenoModel;
    public final boolean hasKgsl;
    public final boolean hasMaliDev;
    public final List<Tier> chain;

    private GpuAutoProfile(Family family, String renderer, String vendor, short adrenoModel,
                           boolean hasKgsl, boolean hasMaliDev, List<Tier> chain) {
        this.family = family;
        this.renderer = renderer;
        this.vendor = vendor;
        this.adrenoModel = adrenoModel;
        this.hasKgsl = hasKgsl;
        this.hasMaliDev = hasMaliDev;
        this.chain = chain;
    }

    public static GpuAutoProfile detect(Context ctx) {
        String renderer = "";
        String vendor = "";
        short adrenoModel = 0;
        try {
            renderer = GPUHelper.glGetRenderer(ctx);
            vendor = GPUHelper.glGetVendor(ctx);
            adrenoModel = GPUHelper.getAdrenoModelId(ctx);
        } catch (Throwable ignored) {}

        String rLow = renderer == null ? "" : renderer.toLowerCase(Locale.ENGLISH);
        String vLow = vendor == null ? "" : vendor.toLowerCase(Locale.ENGLISH);
        boolean hasKgsl = new File("/dev/kgsl-3d0").exists();
        boolean hasMaliDev = new File("/dev/mali0").exists();

        Family family;
        if (adrenoModel > 0 || rLow.contains("adreno") || vLow.contains("qualcomm") || hasKgsl) {
            family = Family.ADRENO;
        } else if (rLow.contains("mali") || rLow.contains("immortalis") || vLow.contains("arm") || hasMaliDev) {
            family = Family.MALI;
        } else if (rLow.contains("xclipse") || rLow.contains("amd") || rLow.contains("radeon")) {
            family = Family.XCLIPSE;
        } else {
            family = Family.OTHER;
        }

        List<Tier> chain = new ArrayList<>();
        switch (family) {
            case ADRENO:
                chain.add(Tier.ADRENO_TURNIP);
                chain.add(Tier.SYSTEM_WRAPPER);
                chain.add(Tier.VIRGL_ZINK);
                chain.add(Tier.LLVMPIPE);
                break;
            case MALI:
                chain.add(Tier.MALI_WRAPPER);
                if (Build.VERSION.SDK_INT >= 31 && hasMaliDev) {
                    chain.add(Tier.MALI_PANVK);
                }
                chain.add(Tier.VIRGL_ZINK);
                chain.add(Tier.LLVMPIPE);
                break;
            case XCLIPSE:
            case OTHER:
            default:
                chain.add(Tier.SYSTEM_WRAPPER);
                chain.add(Tier.VIRGL_ZINK);
                chain.add(Tier.LLVMPIPE);
                break;
        }

        return new GpuAutoProfile(family, renderer, vendor, adrenoModel, hasKgsl, hasMaliDev, chain);
    }

    public static String getMode(Context ctx) {
        return ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .getString(KEY_MODE, "auto");
    }

    public static void setMode(Context ctx, String mode) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_MODE, mode).putInt(KEY_FALLBACK_TIER, 0).apply();
    }

    public Tier resolveActiveTier(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
        String mode = prefs.getString(KEY_MODE, "auto");
        if (!"auto".equals(mode)) {
            Tier manual = Tier.fromId(mode);
            if (manual != null) return manual;
        }

        String lastRenderer = prefs.getString(KEY_LAST_RENDERER, "");
        if (!renderer.isEmpty() && !renderer.equals(lastRenderer)) {
            prefs.edit()
                    .putString(KEY_LAST_RENDERER, renderer)
                    .putInt(KEY_FALLBACK_TIER, 0)
                    .apply();
        }

        int idx = prefs.getInt(KEY_FALLBACK_TIER, 0);
        if (idx < 0) idx = 0;
        if (idx >= chain.size()) idx = chain.size() - 1;
        return chain.get(idx);
    }

    public Tier advanceFallbackOnFailure(Context ctx, Tier failedTier) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
        if (!"auto".equals(prefs.getString(KEY_MODE, "auto"))) return null;
        int cur = chain.indexOf(failedTier);
        if (cur >= 0 && cur + 1 < chain.size()) {
            Tier next = chain.get(cur + 1);
            prefs.edit().putInt(KEY_FALLBACK_TIER, cur + 1).apply();
            return next;
        }
        return null;
    }

    public static String describe(Context ctx) {
        GpuAutoProfile p = detect(ctx);
        Tier t = p.resolveActiveTier(ctx);
        String gpuName = p.renderer.isEmpty() ? p.family.label : p.renderer;
        return "GPU: " + gpuName + " | Active: " + t.label;
    }
}
