package com.weatherunlock;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RuntimeShader;
import android.os.Build;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * WeatherUnlock v3.0 (Universal Auto-Adapter):
 * Uses DexFeatureFinder to automatically locate obfuscated classes & methods across
 * One UI 7 / 8 / 8.5 / 9 and Galaxy S23 / S24 / S25 / S26 without hardcoding R8 names.
 */
public final class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "WeatherUnlock: ";
    private static final String PKG_DRESSROOM = "com.samsung.android.app.dressroom";
    private static final String PKG_SPRITE = "com.samsung.android.wallpaper.live";
    private static final String FF_CLASS = "com.samsung.android.feature.SemFloatingFeature";
    private static final String FF_WALLPAPER_STYLE =
            "SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE";
    private static final String FF_TIME_WEATHER =
            "SEC_FLOATING_FEATURE_GENAI_SUPPORT_TIME_WEATHER_WALLPAPER";

    // Feature strings for automatic DEX discovery
    private static final String STR_AICORE_URI = "content://com.samsung.android.aicore.feature";
    private static final String STR_VISIONLVM = "visionlvm";
    private static final String STR_WEATHER_LANDING = "WeatherLandingController";
    private static final String STR_CURRENT_WEATHER = "CurrentWeatherData";
    private static final String STR_CREATE_EFFECT = "createWeatherEffect, weatherEffect=";
    private static final String STR_CREATE_EFFECT_V9 = "createWeatherEffect final weather effect=";
    private static final String STR_AGSL_INCLUDE = "[ \\t]*#include +\"([\\w\\d./]+)\"";
    private static final String STR_FOG_SHADER = "shaders/fog_effect.agsl";
    private static final String STR_AI_WATERMARK_NODE = "AiWatermarkNode";
    private static final String STR_FOG_EFFECT = "FogEffect";

    // WeatherIcon constants
    private static final int ICON_SUNNY = 0;
    private static final int ICON_CLEAR = 1;
    private static final int ICON_PARTLY_SUNNY = 2;
    private static final int ICON_PARTLY_CLEAR = 3;
    private static final int ICON_CLOUDY = 4;
    private static final int ICON_FOG = 5;
    private static final int ICON_RAIN = 6;
    private static final int ICON_SHOWER = 7;
    private static final int ICON_PARTLY_SUNNY_W_SHOWER = 8;
    private static final int ICON_THUNDER = 9;
    private static final int ICON_PARTLY_SUNNY_W_THUNDER = 10;
    private static final int ICON_FLURRIES = 11;
    private static final int ICON_PARTLY_SUNNY_W_FLURRIES = 12;
    private static final int ICON_SNOW = 13;
    private static final int ICON_RAIN_AND_SNOW = 14;
    private static final int ICON_HOT = 16;
    private static final int ICON_WINDY = 18;
    private static final int ICON_RAIN_W_THUNDER = 19;
    private static final int ICON_HEAVY_RAIN = 20;
    private static final int ICON_DUST = 21;
    private static final int ICON_HURRICANE = 22;
    private static final int ICON_MOSTLY_SUNNY = 23;
    private static final int ICON_MOSTLY_CLEAR = 24;
    private static final int ICON_MOSTLY_CLOUDY = 25;
    private static final int ICON_MOSTLY_CLOUDY_CLEAR = 26;
    private static final int ICON_HEAVY_SNOW = 27;
    private static final int ICON_RAIN_AND_SLEET = 28;
    private static final int ICON_HAIL = 29;

    // Time-of-day phases
    private static final int TIME_DAY = 0;
    private static final int TIME_TWILIGHT = 1;
    private static final int TIME_NIGHT = 2;

    private static final AtomicBoolean LOGGED_FF = new AtomicBoolean(false);
    private static final AtomicBoolean LOGGED_FEATURE = new AtomicBoolean(false);
    private static final AtomicBoolean LOGGED_FLAG = new AtomicBoolean(false);

    private static volatile int sLastWeatherIconId = -1;
    private static volatile int sTimePhase = -1;
    private static volatile long sSunriseMs = -1L;
    private static volatile long sSunsetMs = -1L;
    private static final long ARC_UPDATE_INTERVAL_MS = 30L * 60L * 1000L; // 30 minutes, wake-only (zero background wakeups)
    private static final long PHASE_CHECK_INTERVAL_MS = 2L * 60L * 1000L; // 2 minutes local clock check (5ns, zero IO)
    private static volatile ClassLoader sSpriteClassLoader = null;
    private static volatile Bitmap sFgCutout = null;
    private static volatile boolean sFgCutoutValid = false;
    private static volatile float[] sAutoDetectedRidge = null;
    private static volatile RuntimeShader sActiveSkyShader = null;
    private static volatile int sRenderedPhase = -1;
    private static volatile int sRenderedWeather = WeatherPrefs.MODE_STOCK_FOG;
    private static volatile long sLastArcUpdateMs = 0L;
    private static volatile long sLastPhaseCheckMs = 0L;
    // Cached RuntimeShader buffers & uniforms for seamless Day/Twilight/Night hot-swap
    private static volatile BitmapShader sCachedBgShader = null;
    private static volatile BitmapShader sCachedBlurShader = null;
    private static volatile float sCachedUvOffX = 0f, sCachedUvOffY = 0f;
    private static volatile float sCachedUvScaleX = 1f, sCachedUvScaleY = 1f;
    private static volatile float sCachedScreenW = 1440f, sCachedScreenH = 3120f;
    private static volatile float sCachedAspect = 0.4615f;
    private static volatile float sCachedDensityBG = 0.9f, sCachedSpeedBG = 4.0f;
    private static volatile int sCachedDeviceState = 0;
    private static XSharedPreferences sPrefs;

    // In-memory cached preferences (zero disk IO on per-frame render hot path)
    private static volatile int cForceMode = WeatherPrefs.MODE_REAL;
    private static volatile int cForceTime = WeatherPrefs.TIME_AUTO;
    private static volatile boolean cHideWatermark = WeatherPrefs.DEF_HIDE_WATERMARK;
    private static volatile boolean cRainSnowAtmo = WeatherPrefs.DEF_RAIN_SNOW_ATMOSPHERE;
    private static volatile boolean cAutoRefreshWeather = WeatherPrefs.DEF_AUTO_REFRESH_WEATHER;
    private static volatile float cRainSize = WeatherPrefs.DEF_RAIN_SIZE;
    private static volatile float cRainSpeed = WeatherPrefs.DEF_RAIN_SPEED;
    private static volatile float cRainDensity = WeatherPrefs.DEF_RAIN_DENSITY;
    private static volatile int cRainGlassMode = WeatherPrefs.RAIN_GLASS_AUTO;
    private static volatile int cGlassDripSize = WeatherPrefs.GLASS_DRIP_AUTO;
    private static volatile float cGlassRainCount = WeatherPrefs.DEF_GLASS_RAIN_COUNT;
    private static volatile float cSnowSize = WeatherPrefs.DEF_SNOW_SIZE;
    private static volatile float cSnowSpeed = WeatherPrefs.DEF_SNOW_SPEED;
    private static volatile float cSnowDensity = WeatherPrefs.DEF_SNOW_DENSITY;
    private static volatile float cSnowAngle = WeatherPrefs.DEF_SNOW_ANGLE;
    private static volatile float cCloudyOpacity = WeatherPrefs.DEF_CLOUDY_OPACITY;
    private static volatile float cCloudySpeed = WeatherPrefs.DEF_CLOUDY_SPEED;
    private static volatile float cCloudySkyHeight = WeatherPrefs.DEF_CLOUDY_SKY_HEIGHT;
    private static volatile float cHazeDensity = WeatherPrefs.DEF_HAZE_DENSITY;
    private static volatile float cHazeSpeed = WeatherPrefs.DEF_HAZE_SPEED;
    private static volatile float cHazeWarmth = WeatherPrefs.DEF_HAZE_WARMTH;
    private static volatile float cWindStrength = WeatherPrefs.DEF_WIND_STRENGTH;
    private static volatile float cWindSpeed = WeatherPrefs.DEF_WIND_SPEED;
    private static volatile float cWindMotes = WeatherPrefs.DEF_WIND_MOTES;
    private static volatile float cMoonDarkness = WeatherPrefs.DEF_MOON_DARKNESS;
    private static volatile float cMoonGlow = WeatherPrefs.DEF_MOON_GLOW;
    private static volatile float cMoonStars = WeatherPrefs.DEF_MOON_STARS;
    private static volatile float cMoonSpeed = WeatherPrefs.DEF_MOON_SPEED;
    private static volatile boolean cArcEnabled = WeatherPrefs.DEF_ARC_ENABLED;
    private static volatile boolean cMoonSeparateArc = WeatherPrefs.DEF_MOON_SEPARATE_ARC;
    private static volatile float cSunSx = WeatherPrefs.DEF_ARC_START_X;
    private static volatile float cSunSy = WeatherPrefs.DEF_ARC_START_Y;
    private static volatile float cSunPx = WeatherPrefs.DEF_ARC_PEAK_X;
    private static volatile float cSunPy = WeatherPrefs.DEF_ARC_PEAK_Y;
    private static volatile float cSunEx = WeatherPrefs.DEF_ARC_END_X;
    private static volatile float cSunEy = WeatherPrefs.DEF_ARC_END_Y;
    private static volatile float cMoonSx = WeatherPrefs.DEF_ARC_START_X;
    private static volatile float cMoonSy = WeatherPrefs.DEF_ARC_START_Y;
    private static volatile float cMoonPx = WeatherPrefs.DEF_ARC_PEAK_X;
    private static volatile float cMoonPy = WeatherPrefs.DEF_ARC_PEAK_Y;
    private static volatile float cMoonEx = WeatherPrefs.DEF_ARC_END_X;
    private static volatile float cMoonEy = WeatherPrefs.DEF_ARC_END_Y;
    private static volatile float cCelestialScale = WeatherPrefs.DEF_CELESTIAL_SCALE;
    private static volatile int cOcclusionMode = WeatherPrefs.DEF_OCCLUSION_MODE;
    private static volatile float cHorizonY = WeatherPrefs.DEF_HORIZON_Y;
    private static volatile float cAutoSkySens = WeatherPrefs.DEF_AUTO_SKY_SENS;
    private static volatile float[] cRidgeCurve = null;
    private static volatile boolean cLunarAuto = WeatherPrefs.DEF_LUNAR_AUTO;
    private static volatile int cLunarManualDay = WeatherPrefs.DEF_LUNAR_MANUAL_DAY;
    private static volatile boolean cLockPreviewProgress = WeatherPrefs.DEF_LOCK_PREVIEW_PROGRESS;
    private static volatile float cPreviewProgress = WeatherPrefs.DEF_PREVIEW_PROGRESS;

    private static synchronized void reloadCachedPrefs() {
        if (sPrefs == null) {
            sPrefs = new XSharedPreferences(WeatherPrefs.MODULE_PKG, WeatherPrefs.PREF_NAME);
        }
        sPrefs.reload();
        cForceMode = sPrefs.getInt(WeatherPrefs.KEY_FORCE_MODE, WeatherPrefs.MODE_REAL);
        cForceTime = sPrefs.getInt(WeatherPrefs.KEY_FORCE_TIME, WeatherPrefs.TIME_AUTO);
        cHideWatermark = sPrefs.getBoolean(WeatherPrefs.KEY_HIDE_WATERMARK, WeatherPrefs.DEF_HIDE_WATERMARK);
        cRainSnowAtmo = sPrefs.getBoolean(WeatherPrefs.KEY_RAIN_SNOW_ATMOSPHERE, WeatherPrefs.DEF_RAIN_SNOW_ATMOSPHERE);
        cAutoRefreshWeather = sPrefs.getBoolean(WeatherPrefs.KEY_AUTO_REFRESH_WEATHER, WeatherPrefs.DEF_AUTO_REFRESH_WEATHER);
        cRainSize = sPrefs.getFloat(WeatherPrefs.KEY_RAIN_SIZE, WeatherPrefs.DEF_RAIN_SIZE);
        cRainSpeed = sPrefs.getFloat(WeatherPrefs.KEY_RAIN_SPEED, WeatherPrefs.DEF_RAIN_SPEED);
        cRainDensity = sPrefs.getFloat(WeatherPrefs.KEY_RAIN_DENSITY, WeatherPrefs.DEF_RAIN_DENSITY);
        cRainGlassMode = sPrefs.getInt(WeatherPrefs.KEY_RAIN_GLASS_MODE, WeatherPrefs.RAIN_GLASS_AUTO);
        cGlassDripSize = sPrefs.getInt(WeatherPrefs.KEY_GLASS_DRIP_SIZE, WeatherPrefs.GLASS_DRIP_AUTO);
        cGlassRainCount = sPrefs.getFloat(WeatherPrefs.KEY_GLASS_RAIN_COUNT, WeatherPrefs.DEF_GLASS_RAIN_COUNT);
        cSnowSize = sPrefs.getFloat(WeatherPrefs.KEY_SNOW_SIZE, WeatherPrefs.DEF_SNOW_SIZE);
        cSnowSpeed = sPrefs.getFloat(WeatherPrefs.KEY_SNOW_SPEED, WeatherPrefs.DEF_SNOW_SPEED);
        cSnowDensity = sPrefs.getFloat(WeatherPrefs.KEY_SNOW_DENSITY, WeatherPrefs.DEF_SNOW_DENSITY);
        cSnowAngle = sPrefs.getFloat(WeatherPrefs.KEY_SNOW_ANGLE, WeatherPrefs.DEF_SNOW_ANGLE);
        cCloudyOpacity = sPrefs.getFloat(WeatherPrefs.KEY_CLOUDY_OPACITY, WeatherPrefs.DEF_CLOUDY_OPACITY);
        cCloudySpeed = sPrefs.getFloat(WeatherPrefs.KEY_CLOUDY_SPEED, WeatherPrefs.DEF_CLOUDY_SPEED);
        cCloudySkyHeight = sPrefs.getFloat(WeatherPrefs.KEY_CLOUDY_SKY_HEIGHT, WeatherPrefs.DEF_CLOUDY_SKY_HEIGHT);
        cHazeDensity = sPrefs.getFloat(WeatherPrefs.KEY_HAZE_DENSITY, WeatherPrefs.DEF_HAZE_DENSITY);
        cHazeSpeed = sPrefs.getFloat(WeatherPrefs.KEY_HAZE_SPEED, WeatherPrefs.DEF_HAZE_SPEED);
        cHazeWarmth = sPrefs.getFloat(WeatherPrefs.KEY_HAZE_WARMTH, WeatherPrefs.DEF_HAZE_WARMTH);
        cWindStrength = sPrefs.getFloat(WeatherPrefs.KEY_WIND_STRENGTH, WeatherPrefs.DEF_WIND_STRENGTH);
        cWindSpeed = sPrefs.getFloat(WeatherPrefs.KEY_WIND_SPEED, WeatherPrefs.DEF_WIND_SPEED);
        cWindMotes = sPrefs.getFloat(WeatherPrefs.KEY_WIND_MOTES, WeatherPrefs.DEF_WIND_MOTES);
        cMoonDarkness = sPrefs.getFloat(WeatherPrefs.KEY_MOON_DARKNESS, WeatherPrefs.DEF_MOON_DARKNESS);
        cMoonGlow = sPrefs.getFloat(WeatherPrefs.KEY_MOON_GLOW, WeatherPrefs.DEF_MOON_GLOW);
        cMoonStars = sPrefs.getFloat(WeatherPrefs.KEY_MOON_STARS, WeatherPrefs.DEF_MOON_STARS);
        cMoonSpeed = sPrefs.getFloat(WeatherPrefs.KEY_MOON_SPEED, WeatherPrefs.DEF_MOON_SPEED);
        cArcEnabled = sPrefs.getBoolean(WeatherPrefs.KEY_ARC_ENABLED, WeatherPrefs.DEF_ARC_ENABLED);
        cMoonSeparateArc = sPrefs.getBoolean(WeatherPrefs.KEY_MOON_SEPARATE_ARC, WeatherPrefs.DEF_MOON_SEPARATE_ARC);
        cSunSx = sPrefs.getFloat(WeatherPrefs.KEY_SUN_START_X, WeatherPrefs.DEF_ARC_START_X);
        cSunSy = sPrefs.getFloat(WeatherPrefs.KEY_SUN_START_Y, WeatherPrefs.DEF_ARC_START_Y);
        cSunPx = sPrefs.getFloat(WeatherPrefs.KEY_SUN_PEAK_X, WeatherPrefs.DEF_ARC_PEAK_X);
        cSunPy = sPrefs.getFloat(WeatherPrefs.KEY_SUN_PEAK_Y, WeatherPrefs.DEF_ARC_PEAK_Y);
        cSunEx = sPrefs.getFloat(WeatherPrefs.KEY_SUN_END_X, WeatherPrefs.DEF_ARC_END_X);
        cSunEy = sPrefs.getFloat(WeatherPrefs.KEY_SUN_END_Y, WeatherPrefs.DEF_ARC_END_Y);
        cMoonSx = sPrefs.getFloat(WeatherPrefs.KEY_MOON_START_X, cSunSx);
        cMoonSy = sPrefs.getFloat(WeatherPrefs.KEY_MOON_START_Y, cSunSy);
        cMoonPx = sPrefs.getFloat(WeatherPrefs.KEY_MOON_PEAK_X, cSunPx);
        cMoonPy = sPrefs.getFloat(WeatherPrefs.KEY_MOON_PEAK_Y, cSunPy);
        cMoonEx = sPrefs.getFloat(WeatherPrefs.KEY_MOON_END_X, cSunEx);
        cMoonEy = sPrefs.getFloat(WeatherPrefs.KEY_MOON_END_Y, cSunEy);
        cCelestialScale = sPrefs.getFloat(WeatherPrefs.KEY_CELESTIAL_SCALE, WeatherPrefs.DEF_CELESTIAL_SCALE);
        cOcclusionMode = sPrefs.getInt(WeatherPrefs.KEY_OCCLUSION_MODE, WeatherPrefs.DEF_OCCLUSION_MODE);
        cHorizonY = sPrefs.getFloat(WeatherPrefs.KEY_HORIZON_Y, WeatherPrefs.DEF_HORIZON_Y);
        cAutoSkySens = sPrefs.getFloat(WeatherPrefs.KEY_AUTO_SKY_SENS, WeatherPrefs.DEF_AUTO_SKY_SENS);
        cRidgeCurve = WeatherPrefs.parseRidgeCurve(sPrefs.getString(WeatherPrefs.KEY_RIDGE_CURVE, ""));
        cLunarAuto = sPrefs.getBoolean(WeatherPrefs.KEY_LUNAR_AUTO, WeatherPrefs.DEF_LUNAR_AUTO);
        cLunarManualDay = sPrefs.getInt(WeatherPrefs.KEY_LUNAR_MANUAL_DAY, WeatherPrefs.DEF_LUNAR_MANUAL_DAY);
        cLockPreviewProgress = sPrefs.getBoolean(WeatherPrefs.KEY_LOCK_PREVIEW_PROGRESS, WeatherPrefs.DEF_LOCK_PREVIEW_PROGRESS);
        cPreviewProgress = sPrefs.getFloat(WeatherPrefs.KEY_PREVIEW_PROGRESS, WeatherPrefs.DEF_PREVIEW_PROGRESS);
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null) return;
        String apkPath = (lpparam.appInfo != null) ? lpparam.appInfo.sourceDir : null;

        if (PKG_DRESSROOM.equals(lpparam.packageName)) {
            log("loaded DressRoom (v3.4 Universal), apk=" + apkPath);
            hookFloatingFeature(lpparam.classLoader);
            Map<String, List<String>> found = DexFeatureFinder.findClassesByStrings(
                    apkPath, STR_AICORE_URI, STR_VISIONLVM, STR_WEATHER_LANDING);
            hookAicoreCapabilityAuto(lpparam.classLoader, found.get(STR_AICORE_URI));
            hookPluginFlagAuto(lpparam.classLoader, found.get(STR_VISIONLVM), found.get(STR_WEATHER_LANDING));
        } else if (PKG_SPRITE.equals(lpparam.packageName)) {
            sSpriteClassLoader = lpparam.classLoader;
            reloadCachedPrefs();
            log("loaded SpriteWallpaper (v3.4 Universal), apk=" + apkPath);
            Map<String, List<String>> found = DexFeatureFinder.findClassesByStrings(
                    apkPath, STR_CURRENT_WEATHER, STR_CREATE_EFFECT, STR_CREATE_EFFECT_V9,
                    STR_AGSL_INCLUDE, STR_FOG_SHADER, STR_AI_WATERMARK_NODE, STR_FOG_EFFECT);
            hookSpriteWeatherMappingAuto(lpparam.classLoader, found.get(STR_CURRENT_WEATHER));
            hookSpriteOutdoorGuardAuto(lpparam.classLoader,
                    found.get(STR_CREATE_EFFECT), found.get(STR_CREATE_EFFECT_V9), found.get(STR_FOG_SHADER));
            hookSpriteShaderLoaderAuto(lpparam.classLoader, found.get(STR_AGSL_INCLUDE));
            hookFogForegroundOverlayAuto(lpparam.classLoader, found.get(STR_FOG_EFFECT));
            hookRuntimeShaderUniforms();
            hookWatermarkRemovalAuto(lpparam.classLoader, found.get(STR_AI_WATERMARK_NODE));
        }
    }

    // ==================== DressRoom Auto Hooks ====================

    private void hookFloatingFeature(ClassLoader cl) {
        Class<?> ffClass = XposedHelpers.findClassIfExists(FF_CLASS, cl);
        if (ffClass == null) return;
        XC_MethodHook callback = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length < 1) return;
                Object key = param.args[0];
                if (FF_WALLPAPER_STYLE.equals(key)) {
                    Object res = param.getResult();
                    String s = (res instanceof String) ? (String) res : "";
                    if (!s.contains("GENWEATHER")) {
                        String patched = s.isEmpty() ? "GENWEATHER" : (s + ",GENWEATHER");
                        param.setResult(patched);
                        if (LOGGED_FF.compareAndSet(false, true)) {
                            log("FloatingFeature WALLPAPER_STYLE -> " + patched);
                        }
                    }
                } else if (FF_TIME_WEATHER.equals(key)) {
                    // Also unlock S24 / older CHC models where TIME_WEATHER_WALLPAPER is "None" or empty
                    Object res = param.getResult();
                    String s = (res instanceof String) ? (String) res : "";
                    if (s.isEmpty() || "None".equalsIgnoreCase(s)) {
                        param.setResult("V2");
                    }
                }
            }
        };
        try { XposedHelpers.findAndHookMethod(ffClass, "getString", String.class, callback); } catch (Throwable ignored) {}
        try { XposedHelpers.findAndHookMethod(ffClass, "getString", String.class, String.class, callback); } catch (Throwable ignored) {}
    }

    private void hookAicoreCapabilityAuto(ClassLoader cl, List<String> candidates) {
        XC_MethodHook callback = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length < 2) return;
                Object feature = param.args[1];
                if ("FEATURE_WALLPAPER".equals(feature) || "FEATURE_DOWNLOAD".equals(feature)) {
                    param.setResult(0);
                    if (LOGGED_FEATURE.compareAndSet(false, true)) {
                        log("AICore " + feature + " -> 0");
                    }
                }
            }
        };
        if (candidates != null) {
            for (String clsName : candidates) {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (Method m : cls.getDeclaredMethods()) {
                    Class<?>[] pts = m.getParameterTypes();
                    if (Modifier.isStatic(m.getModifiers())
                            && m.getReturnType() == int.class
                            && pts.length == 2
                            && pts[0] == Context.class
                            && pts[1] == String.class) {
                        if (hook(cl, clsName, m.getName(), callback, Context.class, String.class)) {
                            log("auto-hooked AICore: " + clsName + "." + m.getName());
                            return;
                        }
                    }
                }
            }
        }
        // Fallback for known One UI 8.5 builds if DEX scan was skipped
        if (!hook(cl, "M8.a", "a", callback, Context.class, String.class)) {
            hook(cl, "K8.a", "a", callback, Context.class, String.class);
        }
    }

    private void hookPluginFlagAuto(ClassLoader cl, List<String> visionCandidates, List<String> landingCandidates) {
        boolean hookedAny = false;
        if (visionCandidates != null) {
            for (String clsName : visionCandidates) {
                if (tryHookLandingController(cl, clsName)) {
                    hookedAny = true;
                }
            }
        }
        if (!hookedAny && landingCandidates != null) {
            for (String clsName : landingCandidates) {
                if (tryHookLandingController(cl, clsName)) {
                    hookedAny = true;
                }
            }
        }
        if (!hookedAny) {
            tryHookLandingController(cl, "h4.L");
            tryHookLandingController(cl, "f9.p");
        }
    }

    private boolean tryHookLandingController(ClassLoader cl, String clsName) {
        Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
        if (cls == null) return false;
        // Must have at least one mutable (non-static, non-final) boolean field (visionlvm installed flag)
        boolean hasMutableBoolField = false;
        for (Field f : cls.getDeclaredFields()) {
            int mod = f.getModifiers();
            if (f.getType() == boolean.class && !Modifier.isStatic(mod) && !Modifier.isFinal(mod)) {
                hasMutableBoolField = true;
                break;
            }
        }
        if (!hasMutableBoolField) return false;

        boolean hookedAny = false;
        for (Method m : cls.getDeclaredMethods()) {
            Class<?>[] pts = m.getParameterTypes();
            int mod = m.getModifiers();
            // 1. One UI 8.5 style: instance void setter(boolean)
            if (!Modifier.isStatic(mod)
                    && m.getReturnType() == void.class
                    && pts.length == 1
                    && pts[0] == boolean.class) {
                try {
                    XposedHelpers.findAndHookMethod(cls, m.getName(), boolean.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            param.args[0] = Boolean.TRUE;
                        }
                    });
                    hookedAny = true;
                    log("auto-hooked visionlvm setter: " + clsName + "." + m.getName());
                } catch (Throwable ignored) {}
            }
            // 2. One UI 9.0 (and 8.5) async check: static or instance void check(Context, Consumer<Boolean>)
            if (m.getReturnType() == void.class
                    && pts.length == 2
                    && pts[0] == Context.class
                    && pts[1] == Consumer.class) {
                try {
                    XposedHelpers.findAndHookMethod(cls, m.getName(), Context.class, Consumer.class, new XC_MethodHook() {
                        @Override
                        @SuppressWarnings({"unchecked", "rawtypes"})
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args != null && param.args.length >= 2 && param.args[1] instanceof Consumer) {
                                try {
                                    ((Consumer) param.args[1]).accept(Boolean.TRUE);
                                    param.setResult(null);
                                    log("visionlvm async check -> Boolean.TRUE (" + clsName + "." + m.getName() + ")");
                                } catch (Throwable ignored) {}
                            }
                        }
                    });
                    hookedAny = true;
                    log("auto-hooked visionlvm check: " + clsName + "." + m.getName());
                } catch (Throwable ignored) {}
            }
        }

        try {
            XposedBridge.hookAllConstructors(cls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    pinFlag(param.thisObject);
                }
            });
            hookedAny = true;
            log("auto-hooked visionlvm constructors: " + clsName);
        } catch (Throwable ignored) {}
        return hookedAny;
    }

    private void pinFlag(Object controller) {
        int changed = 0;
        for (Class<?> c = controller.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                int mod = f.getModifiers();
                // Only pin mutable boolean fields; leave final booleans (e.g. isShopDemo) untouched
                if (f.getType() != boolean.class || Modifier.isStatic(mod) || Modifier.isFinal(mod)) continue;
                try {
                    f.setAccessible(true);
                    f.setBoolean(controller, true);
                    changed++;
                } catch (Throwable ignored) {}
            }
        }
        if (LOGGED_FLAG.compareAndSet(false, true)) {
            log("visionlvm flag pinned (" + changed + ")");
        }
    }

    // ==================== AI Watermark Removal Hooks ====================

    private void hookWatermarkRemovalAuto(ClassLoader cl, List<String> watermarkNodeCandidates) {
        XC_MethodHook suppress = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (cHideWatermark) {
                    param.setResult(null);
                }
            }
        };
        int hooked = 0;
        // 1. Discover watermarkGenerator class from unobfuscated WeatherThumbnailRenderer
        try {
            Class<?> rendererCls = XposedHelpers.findClassIfExists(
                    "com.samsung.android.wallpaper.live.weather.effects.provider.WeatherThumbnailRenderer", cl);
            if (rendererCls != null) {
                for (Field f : rendererCls.getDeclaredFields()) {
                    Class<?> ft = f.getType();
                    if (ft.isPrimitive()) continue;
                    String fn = ft.getName();
                    if (fn.startsWith("android.") || fn.startsWith("java.") || fn.startsWith("kotlin.")) continue;
                    for (Method m : ft.getDeclaredMethods()) {
                        if (Modifier.isStatic(m.getModifiers()) || m.getReturnType() != void.class) continue;
                        Class<?>[] pts = m.getParameterTypes();
                        boolean hasCanvas = false;
                        for (Class<?> pt : pts) {
                            if (pt == Canvas.class) { hasCanvas = true; break; }
                        }
                        if (hasCanvas) {
                            Object[] args = new Object[pts.length + 1];
                            System.arraycopy(pts, 0, args, 0, pts.length);
                            args[pts.length] = suppress;
                            try {
                                XposedHelpers.findAndHookMethod(ft, m.getName(), args);
                                hooked++;
                            } catch (Throwable ignored) {}
                        }
                    }
                    if (hooked > 0) {
                        log("auto-hooked watermarkGenerator: " + fn + " (" + hooked + " methods)");
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 2. Discover AiWatermarkNode via DEX string
        if (watermarkNodeCandidates != null) {
            for (String clsName : watermarkNodeCandidates) {
                if (hook(cl, clsName, "a", suppress, Canvas.class)) {
                    hooked++;
                    log("auto-hooked AiWatermarkNode: " + clsName + ".a");
                }
            }
        }

        // 3. One UI 8.5 fallbacks
        if (hooked == 0) {
            hook(cl, "a3.b", "c", suppress, Canvas.class, float.class, float.class, float.class);
            hook(cl, "N2.a", "a", suppress, Canvas.class);
            hook(cl, "L2.f", "i", suppress, Canvas.class, boolean.class, boolean.class);
        }
    }

    // ==================== Weather Classification Helpers ====================

    private static int parseTimePhase(Object weatherTime) {
        if (weatherTime == null) return TIME_DAY;
        String name = weatherTime.toString();
        if ("EVENING".equals(name) || "NIGHT".equals(name) || "MIDNIGHT".equals(name)) return TIME_NIGHT;
        if ("SUNRISE".equals(name) || "SUNSET".equals(name)) return TIME_TWILIGHT;
        return TIME_DAY;
    }

    private static boolean isClearIcon(int id) {
        return id == ICON_SUNNY || id == ICON_CLEAR || id == ICON_HOT
                || id == ICON_MOSTLY_SUNNY || id == ICON_MOSTLY_CLEAR;
    }

    private static boolean isPartlyCloudyIcon(int id) {
        return id == ICON_PARTLY_SUNNY || id == ICON_PARTLY_CLEAR;
    }

    private static boolean isCloudyIcon(int id) {
        return id == ICON_CLOUDY;
    }

    private static boolean isOvercastIcon(int id) {
        return id == ICON_MOSTLY_CLOUDY || id == ICON_MOSTLY_CLOUDY_CLEAR;
    }

    private static boolean isHazeIcon(int id) {
        return id == ICON_DUST;
    }

    private static boolean isWindIcon(int id) {
        return id == ICON_WINDY || id == ICON_HURRICANE;
    }

    private static boolean isThunderIcon(int id) {
        return id == ICON_THUNDER || id == ICON_PARTLY_SUNNY_W_THUNDER || id == ICON_RAIN_W_THUNDER;
    }

    private static boolean isSkyCustomRouted(int id) {
        return isClearIcon(id) || isPartlyCloudyIcon(id) || isCloudyIcon(id)
                || isOvercastIcon(id) || isHazeIcon(id) || isWindIcon(id);
    }

    private static int getEffectiveTimePhase() {
        if (cForceTime == WeatherPrefs.TIME_DAY) return TIME_DAY;
        if (cForceTime == WeatherPrefs.TIME_TWILIGHT) return TIME_TWILIGHT;
        if (cForceTime == WeatherPrefs.TIME_NIGHT) return TIME_NIGHT;

        // Live local-clock phase calculation using today's cached sunrise/sunset (never stuck on stale Weather cache!)
        Calendar nowCal = Calendar.getInstance();
        int nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE);
        if (sSunriseMs > 1000000000000L && sSunsetMs > sSunriseMs) {
            Calendar srCal = Calendar.getInstance();
            srCal.setTimeInMillis(sSunriseMs);
            int srMin = srCal.get(Calendar.HOUR_OF_DAY) * 60 + srCal.get(Calendar.MINUTE);
            Calendar ssCal = Calendar.getInstance();
            ssCal.setTimeInMillis(sSunsetMs);
            int ssMin = ssCal.get(Calendar.HOUR_OF_DAY) * 60 + ssCal.get(Calendar.MINUTE);
            if (ssMin > srMin + 120) {
                if ((nowMin >= srMin - 25 && nowMin <= srMin + 35)
                        || (nowMin >= ssMin - 35 && nowMin <= ssMin + 25)) {
                    return TIME_TWILIGHT;
                }
                if (nowMin > srMin + 35 && nowMin < ssMin - 35) {
                    return TIME_DAY;
                }
                return TIME_NIGHT;
            }
        }
        int h = nowCal.get(Calendar.HOUR_OF_DAY);
        if (h >= 19 || h < 6) return TIME_NIGHT;
        if (h == 6 || h == 17 || h == 18) return TIME_TWILIGHT;
        if (sTimePhase >= 0) return sTimePhase;
        return TIME_DAY;
    }

    private static int resolveWeatherType() {
        if (cForceMode != WeatherPrefs.MODE_REAL) return cForceMode;
        int id = sLastWeatherIconId;
        if (isClearIcon(id)) return WeatherPrefs.MODE_SUNNY;
        if (isPartlyCloudyIcon(id)) return WeatherPrefs.MODE_PARTLY_CLOUDY;
        if (isCloudyIcon(id)) return WeatherPrefs.MODE_CLOUDY;
        if (isOvercastIcon(id)) return WeatherPrefs.MODE_OVERCAST;
        if (isHazeIcon(id)) return WeatherPrefs.MODE_HAZE;
        if (isWindIcon(id)) return WeatherPrefs.MODE_WIND;
        return WeatherPrefs.MODE_STOCK_FOG;
    }

    // ==================== SpriteWallpaper Auto Hooks ====================

    private void hookSpriteWeatherMappingAuto(ClassLoader cl, List<String> weatherDataCandidates) {
        String contractName = "com.samsung.android.wallpaper.live.weather.effects.provider.WallpaperInfoContract";
        String effectName = contractName + "$WeatherEffect";
        String timeName = contractName + "$WeatherTime";
        Class<?> contractCls = XposedHelpers.findClassIfExists(contractName, cl);
        final Class<?> effectCls = XposedHelpers.findClassIfExists(effectName, cl);
        final Class<?> timeCls = XposedHelpers.findClassIfExists(timeName, cl);
        if (contractCls == null || effectCls == null) return;
        try {
            final Object effFog = Enum.valueOf((Class) effectCls, "FOG");
            final Object effRainOutdoor = Enum.valueOf((Class) effectCls, "RAIN_OUTDOOR");
            final Object effRainIndoor = Enum.valueOf((Class) effectCls, "RAIN_INDOOR");
            final Object effSnow = Enum.valueOf((Class) effectCls, "SNOW");

            XposedHelpers.findAndHookMethod(contractCls, "convertToWeatherEffect", int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            reloadCachedPrefs();
                            int iconId = (Integer) param.args[0];
                            sLastWeatherIconId = iconId;
                            applyWeatherOverride(param, effFog, effRainOutdoor, effRainIndoor, effSnow);
                        }
                    });

            // Auto-discover CurrentWeatherData class (J1.a in One UI 8.5, may vary in One UI 9)
            Class<?> weatherDataCls = null;
            if (weatherDataCandidates != null) {
                for (String cName : weatherDataCandidates) {
                    Class<?> c = XposedHelpers.findClassIfExists(cName, cl);
                    if (c != null && findZeroArgMethodReturning(c, effectCls) != null) {
                        weatherDataCls = c;
                        break;
                    }
                }
            }
            if (weatherDataCls == null) {
                weatherDataCls = XposedHelpers.findClassIfExists("J1.a", cl);
            }
            if (weatherDataCls != null) {
                Method getEffectMethod = findZeroArgMethodReturning(weatherDataCls, effectCls);
                final Method getTimeMethod = (timeCls != null) ? findZeroArgMethodReturning(weatherDataCls, timeCls) : null;
                final Field iconField = findFirstNonStaticIntField(weatherDataCls);
                if (getEffectMethod != null) {
                    XposedHelpers.findAndHookMethod(weatherDataCls, getEffectMethod.getName(), new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            reloadCachedPrefs();
                            if (iconField != null) {
                                try { sLastWeatherIconId = iconField.getInt(param.thisObject); } catch (Throwable ignored) {}
                            }
                            if (getTimeMethod != null) {
                                try { sTimePhase = parseTimePhase(getTimeMethod.invoke(param.thisObject)); } catch (Throwable ignored) {}
                            }
                            extractSunriseSunset(param.thisObject);
                            applyWeatherOverride(param, effFog, effRainOutdoor, effRainIndoor, effSnow);
                        }
                    });
                    log("auto-hooked CurrentWeatherData: " + weatherDataCls.getName() + "." + getEffectMethod.getName());
                }
            }
        } catch (Throwable t) {
            log("hook convertToWeatherEffect failed: " + t);
        }
    }

    private void applyWeatherOverride(XC_MethodHook.MethodHookParam param,
                                      Object effFog, Object effRainOutdoor, Object effRainIndoor, Object effSnow) {
        if (cForceMode != WeatherPrefs.MODE_REAL) {
            switch (cForceMode) {
                case WeatherPrefs.MODE_RAIN_OUTDOOR:
                case WeatherPrefs.MODE_THUNDERSTORM:
                    param.setResult(effRainOutdoor);
                    return;
                case WeatherPrefs.MODE_RAIN_INDOOR:
                    param.setResult(effRainIndoor);
                    return;
                case WeatherPrefs.MODE_SNOW:
                    param.setResult(effSnow);
                    return;
                default:
                    param.setResult(effFog);
                    return;
            }
        }
        if (isSkyCustomRouted(sLastWeatherIconId)) {
            param.setResult(effFog);
        } else if (isThunderIcon(sLastWeatherIconId)) {
            param.setResult(effRainOutdoor);
        }
    }

    private void hookSpriteOutdoorGuardAuto(ClassLoader cl,
                                            List<String> engineCandidates,
                                            List<String> engineCandidatesV9,
                                            List<String> fogCandidates) {
        String effectName = "com.samsung.android.wallpaper.live.weather.effects.provider.WallpaperInfoContract$WeatherEffect";
        Class<?> effectCls = XposedHelpers.findClassIfExists(effectName, cl);
        if (effectCls == null) return;

        Class<?> engineCls = null;
        Method targetMethod = null;
        List<?>[] candidateLists = new List<?>[] { engineCandidates, engineCandidatesV9, fogCandidates };
        for (List<?> list : candidateLists) {
            if (list == null || targetMethod != null) continue;
            for (Object obj : list) {
                String cName = (String) obj;
                Class<?> c = XposedHelpers.findClassIfExists(cName, cl);
                Method m = findCreateWeatherEffectMethod(c, effectCls);
                if (m != null) { engineCls = c; targetMethod = m; break; }
            }
        }
        if (targetMethod == null) {
            engineCls = XposedHelpers.findClassIfExists("a3.s", cl);
            targetMethod = findCreateWeatherEffectMethod(engineCls, effectCls);
        }
        if (targetMethod == null) {
            engineCls = XposedHelpers.findClassIfExists("u3.p", cl);
            targetMethod = findCreateWeatherEffectMethod(engineCls, effectCls);
        }
        if (engineCls == null || targetMethod == null) return;

        try {
            final Object effFog = Enum.valueOf((Class) effectCls, "FOG");
            final Object effSunny = Enum.valueOf((Class) effectCls, "SUNNY");
            final Object effRain = Enum.valueOf((Class) effectCls, "RAIN");
            final Object effRainOutdoor = Enum.valueOf((Class) effectCls, "RAIN_OUTDOOR");
            final Object effRainIndoor = Enum.valueOf((Class) effectCls, "RAIN_INDOOR");
            final Object effSnow = Enum.valueOf((Class) effectCls, "SNOW");

            XposedHelpers.findAndHookMethod(
                    engineCls, targetMethod.getName(),
                    Bitmap.class, Bitmap.class, Rect.class, effectCls,
                    boolean.class, boolean.class, boolean.class, boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            reloadCachedPrefs();
                            captureForegroundCutout(param.args[0], Boolean.TRUE.equals(param.args[6]));
                            captureAutoRidge(param.args[1]);
                            if (cForceMode != WeatherPrefs.MODE_REAL) {
                                switch (cForceMode) {
                                    case WeatherPrefs.MODE_RAIN_OUTDOOR:
                                    case WeatherPrefs.MODE_THUNDERSTORM:
                                        param.args[3] = effRainOutdoor;
                                        param.args[4] = Boolean.TRUE;
                                        return;
                                    case WeatherPrefs.MODE_RAIN_INDOOR:
                                        param.args[3] = effRainIndoor;
                                        param.args[4] = Boolean.FALSE;
                                        return;
                                    case WeatherPrefs.MODE_SNOW:
                                        param.args[3] = effSnow;
                                        return;
                                    default:
                                        param.args[3] = effFog;
                                        param.args[4] = Boolean.TRUE;
                                        return;
                                }
                            }
                            Object eff = param.args[3];
                            if (eff == effSunny) {
                                if (sLastWeatherIconId < 0) sLastWeatherIconId = ICON_SUNNY;
                                param.args[3] = effFog;
                                param.args[4] = Boolean.TRUE;
                                return;
                            }
                            if (eff == effFog && Boolean.FALSE.equals(param.args[4])) {
                                param.args[4] = Boolean.TRUE;
                            }
                            boolean isRainEff = (eff == effRain || eff == effRainOutdoor || eff == effRainIndoor);
                            if (isRainEff) {
                                if (cRainGlassMode == WeatherPrefs.RAIN_GLASS_INDOOR) {
                                    param.args[3] = effRainIndoor;
                                    param.args[4] = Boolean.FALSE;
                                } else if (cRainGlassMode == WeatherPrefs.RAIN_GLASS_OUTDOOR) {
                                    param.args[3] = effRainOutdoor;
                                    param.args[4] = Boolean.TRUE;
                                }
                            }
                        }
                    });
            log("auto-hooked createWeatherEffect: " + engineCls.getName() + "." + targetMethod.getName());
        } catch (Throwable t) {
            log("hook createWeatherEffect failed: " + t);
        }
    }

    private void hookSpriteShaderLoaderAuto(ClassLoader cl, List<String> loaderCandidates) {
        if (Build.VERSION.SDK_INT < 33) return;
        Class<?> loaderCls = null;
        Method target = null;
        if (loaderCandidates != null) {
            for (String cName : loaderCandidates) {
                Class<?> c = XposedHelpers.findClassIfExists(cName, cl);
                Method m = findShaderLoaderMethod(c);
                if (m != null) { loaderCls = c; target = m; break; }
            }
        }
        if (target == null) {
            loaderCls = XposedHelpers.findClassIfExists("E0.f", cl);
            target = findShaderLoaderMethod(loaderCls);
        }
        if (loaderCls == null || target == null) return;

        try {
            XposedHelpers.findAndHookMethod(loaderCls, target.getName(), AssetManager.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            String path = (String) param.args[1];
                            AssetManager am = (AssetManager) param.args[0];
                            if ("shaders/rain_effect.agsl".equals(path)) {
                                handleRainShaderPatch(param, am, path);
                            } else if ("shaders/snow_effect.agsl".equals(path)) {
                                handleSnowShaderPatch(param, am, path);
                            } else if ("shaders/fog_effect.agsl".equals(path)) {
                                handleSkyCustomShader(param);
                            }
                        }
                    });
            log("auto-hooked shader loader: " + loaderCls.getName() + "." + target.getName());
        } catch (Throwable t) {
            log("hook shader loader failed: " + t);
        }
    }

    // ==================== Shader Patching & Climate Composition ====================

    private void handleRainShaderPatch(XC_MethodHook.MethodHookParam param, AssetManager am, String path) {
        reloadCachedPrefs();
        int tier = getRainTier();
        float tierScale = (tier == 0) ? 0.75f : (tier == 2 ? 1.35f : 1.0f);
        float targetCount = Math.max(0.10f, Math.min(1.80f, cGlassRainCount * tierScale));
        boolean patchGlassCount = Math.abs(targetCount - 0.60f) > 0.02f;

        boolean isThunder = (cForceMode == WeatherPrefs.MODE_THUNDERSTORM)
                || (cForceMode == WeatherPrefs.MODE_REAL && isThunderIcon(sLastWeatherIconId));
        int phase = getEffectiveTimePhase();
        float overcastDim = 0.0f;
        float nightDk = 0.0f;
        float twilightAmt = 0.0f;
        if (cRainSnowAtmo) {
            if (isThunder || tier == 2) overcastDim = 0.42f;
            else if (tier == 1) overcastDim = 0.18f;
            else if (phase == TIME_TWILIGHT) twilightAmt = 0.55f;
            if (phase == TIME_NIGHT) nightDk = cMoonDarkness * 0.85f;
        }
        if (!patchGlassCount && overcastDim <= 0.01f && nightDk <= 0.01f && twilightAmt <= 0.01f && !isThunder) return;
        try {
            String src = loadAndExpandAgsl(am, path);
            if (patchGlassCount) {
                float intensity = Math.min(1.0f, targetCount);
                float gridScale = (targetCount > 1.0f) ? (1.0f + (targetCount - 1.0f) * 0.75f) : 1.0f;
                src = src.replace("/* rain intensity = */ 0.6)",
                        String.format(Locale.US, "/* rain intensity = */ %.3f)", intensity));
                if (gridScale > 1.01f) {
                    String gs = String.format(Locale.US, " * %.3f", gridScale);
                    src = src.replace("getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_NORMAL)",
                            "(getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_NORMAL)" + gs + ")");
                    src = src.replace("getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_MEDIUM)",
                            "(getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_MEDIUM)" + gs + ")");
                    src = src.replace("getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_THICKER)",
                            "(getGridSize(RAIN_TYPE_INDOOR, DRIP_SIZE_THICKER)" + gs + ")");
                }
            }
            String post = CustomWeatherShaders.buildAtmospherePostSnippet(overcastDim, nightDk, twilightAmt, isThunder);
            if (!post.isEmpty()) {
                int idx = src.lastIndexOf("return color;");
                if (idx > 0) {
                    src = src.substring(0, idx) + post + "\n    return color;" + src.substring(idx + "return color;".length());
                }
            }
            param.setResult(new RuntimeShader(src));
        } catch (Throwable t) {
            log("patch rain_effect.agsl failed: " + t);
        }
    }

    private void handleSnowShaderPatch(XC_MethodHook.MethodHookParam param, AssetManager am, String path) {
        reloadCachedPrefs();
        if (!cRainSnowAtmo) return;
        int phase = getEffectiveTimePhase();
        float nightDk = (phase == TIME_NIGHT) ? (cMoonDarkness * 0.80f) : 0.0f;
        float twilightAmt = (phase == TIME_TWILIGHT && getSnowTier() < 2) ? 0.50f : 0.0f;
        float overcastDim = (getSnowTier() == 2) ? 0.20f : 0.0f;
        if (nightDk <= 0.01f && overcastDim <= 0.01f && twilightAmt <= 0.01f) return;
        try {
            String src = loadAndExpandAgsl(am, path);
            String post = CustomWeatherShaders.buildAtmospherePostSnippet(overcastDim, nightDk, twilightAmt, false);
            int idx = src.lastIndexOf("return color;");
            if (idx > 0) {
                src = src.substring(0, idx) + post + "\n    return color;" + src.substring(idx + "return color;".length());
                param.setResult(new RuntimeShader(src));
            }
        } catch (Throwable t) {
            log("patch snow_effect.agsl failed: " + t);
        }
    }

    private void handleSkyCustomShader(XC_MethodHook.MethodHookParam param) {
        reloadCachedPrefs();
        int weather = resolveWeatherType();
        if (weather == WeatherPrefs.MODE_STOCK_FOG) {
            sActiveSkyShader = null;
            return;
        }
        int phase = getEffectiveTimePhase();
        RuntimeShader rs = buildSkyRuntimeShader(weather, phase);
        if (rs != null) {
            sRenderedWeather = weather;
            sRenderedPhase = phase;
            sLastArcUpdateMs = android.os.SystemClock.elapsedRealtime();
            sLastPhaseCheckMs = sLastArcUpdateMs;
            param.setResult(rs);
        }
    }

    private RuntimeShader buildSkyRuntimeShader(int weather, int phase) {
        boolean isNight = (phase == TIME_NIGHT);
        boolean isTwilight = (phase == TIME_TWILIGHT);
        float nightDk = isNight ? cMoonDarkness : 0.0f;
        float twAmt = isTwilight ? 0.70f : 0.0f;
        int celestial = isNight ? 3 : (isTwilight ? 2 : 1);
        float arcT = computeArcProgress(phase);
        float[] arcPts = getActiveArcPoints(isNight, isTwilight);
        float lunarPhase = LunarCalendarHelper.getEffectiveLunarPhase(cLunarAuto, cLunarManualDay);
        float[] activeRidge = (cRidgeCurve != null)
                ? cRidgeCurve
                : (cOcclusionMode == WeatherPrefs.OCCLUSION_AUTO_HYBRID ? sAutoDetectedRidge : null);
        String customSrc = null;
        boolean hasArcUniform = false;

        switch (weather) {
            case WeatherPrefs.MODE_SUNNY:
                hasArcUniform = true;
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        isTwilight ? 0.16f * cCloudyOpacity : 0.0f,
                        isTwilight ? 0.12f : 0.0f,
                        cCloudySpeed, cCloudySkyHeight,
                        cMoonGlow,
                        isNight ? cMoonStars : 0.0f,
                        cMoonSpeed, nightDk, 0.0f,
                        arcPts[0], arcPts[1], arcPts[2], arcPts[3], arcPts[4], arcPts[5],
                        cCelestialScale, lunarPhase,
                        cOcclusionMode, cHorizonY, cAutoSkySens, activeRidge);
                break;
            case WeatherPrefs.MODE_PARTLY_CLOUDY:
                hasArcUniform = true;
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        cCloudyOpacity * 0.75f,
                        isNight ? 0.86f : (isTwilight ? 0.25f : 0.08f),
                        cCloudySpeed, cCloudySkyHeight,
                        cMoonGlow * 0.90f,
                        isNight ? cMoonStars * 0.65f : 0.0f,
                        cMoonSpeed, nightDk, isNight ? 0.0f : 0.08f,
                        arcPts[0], arcPts[1], arcPts[2], arcPts[3], arcPts[4], arcPts[5],
                        cCelestialScale, lunarPhase,
                        cOcclusionMode, cHorizonY, cAutoSkySens, activeRidge);
                break;
            case WeatherPrefs.MODE_CLOUDY:
                hasArcUniform = true;
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        Math.min(0.95f, cCloudyOpacity * 1.05f),
                        isNight ? 0.90f : 0.35f,
                        cCloudySpeed, cCloudySkyHeight + 0.06f,
                        cMoonGlow * (isTwilight ? 0.85f : 0.65f),
                        isNight ? cMoonStars * 0.35f : 0.0f,
                        cMoonSpeed, nightDk, isNight ? 0.0f : (isTwilight ? 0.12f : 0.25f),
                        arcPts[0], arcPts[1], arcPts[2], arcPts[3], arcPts[4], arcPts[5],
                        cCelestialScale, lunarPhase,
                        cOcclusionMode, cHorizonY, cAutoSkySens, activeRidge);
                break;
            case WeatherPrefs.MODE_OVERCAST:
                hasArcUniform = true;
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        0,
                        Math.min(0.98f, cCloudyOpacity * 1.30f),
                        isNight ? 0.96f : 0.82f,
                        cCloudySpeed * 1.1f, Math.min(1.0f, cCloudySkyHeight + 0.14f),
                        0.0f, 0.0f, cMoonSpeed,
                        isNight ? Math.min(1.0f, cMoonDarkness * 1.10f) : 0.0f,
                        isNight ? 0.20f : 0.58f,
                        arcPts[0], arcPts[1], arcPts[2], arcPts[3], arcPts[4], arcPts[5],
                        cCelestialScale, lunarPhase,
                        WeatherPrefs.OCCLUSION_OFF, cHorizonY, cAutoSkySens, null);
                break;
            case WeatherPrefs.MODE_HAZE:
                customSrc = CustomWeatherShaders.buildHazeAgsl(cHazeDensity, cHazeSpeed, cHazeWarmth, nightDk, twAmt);
                break;
            case WeatherPrefs.MODE_WIND: {
                float tierSt = (cForceMode == WeatherPrefs.MODE_REAL && sLastWeatherIconId == ICON_HURRICANE) ? 1.35f : 1.0f;
                float tierSp = (cForceMode == WeatherPrefs.MODE_REAL && sLastWeatherIconId == ICON_HURRICANE) ? 1.45f : 1.0f;
                customSrc = CustomWeatherShaders.buildWindAgsl(cWindStrength * tierSt, cWindSpeed * tierSp, cWindMotes * tierSt, nightDk, twAmt);
                break;
            }
        }
        if (customSrc == null) {
            sActiveSkyShader = null;
            return null;
        }
        try {
            RuntimeShader rs = new RuntimeShader(customSrc);
            if (hasArcUniform) {
                rs.setFloatUniform("celestialProgress", arcT);
                sActiveSkyShader = rs;
            } else {
                sActiveSkyShader = null;
            }
            return rs;
        } catch (Throwable t) {
            sActiveSkyShader = null;
            log("custom AGSL compile failed (weather=" + weather + ", phase=" + phase + "): " + t);
            return null;
        }
    }

    // ==================== v3.2 Celestial Arc & Foreground Cutout Helpers ====================

    private static final Pattern PAT_SUNRISE = Pattern.compile("sunriseTime=(\\d+)");
    private static final Pattern PAT_SUNSET = Pattern.compile("sunsetTime=(\\d+)");

    private static void extractSunriseSunset(Object weatherData) {
        if (weatherData == null) return;
        try {
            String s = weatherData.toString();
            Matcher m1 = PAT_SUNRISE.matcher(s);
            if (m1.find()) {
                long v = Long.parseLong(m1.group(1));
                if (v > 1000000000000L) sSunriseMs = v;
            }
            Matcher m2 = PAT_SUNSET.matcher(s);
            if (m2.find()) {
                long v = Long.parseLong(m2.group(1));
                if (v > 1000000000000L) sSunsetMs = v;
            }
        } catch (Throwable ignored) {}
    }

    private static float computeArcProgress(int phase) {
        if (cLockPreviewProgress) {
            return Math.max(0.0f, Math.min(1.0f, cPreviewProgress));
        }
        if (cForceTime == WeatherPrefs.TIME_TWILIGHT) {
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            return (hour < 12) ? 0.04f : 0.96f;
        }
        if (cForceTime == WeatherPrefs.TIME_DAY || cForceTime == WeatherPrefs.TIME_NIGHT) {
            return 0.50f;
        }
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        float hourF = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0f;

        if (phase != TIME_NIGHT) {
            // Sun arc: sunrise -> sunset
            if (sSunriseMs > 0 && sSunsetMs > sSunriseMs && Math.abs(now - sSunriseMs) < 86400000L * 2) {
                float t = (float) (now - sSunriseMs) / (float) (sSunsetMs - sSunriseMs);
                return Math.max(0.02f, Math.min(0.98f, t));
            }
            float t = (hourF - 6.0f) / 12.0f;
            return Math.max(0.02f, Math.min(0.98f, t));
        } else {
            // Moon arc: sunset -> next sunrise
            if (sSunriseMs > 0 && sSunsetMs > sSunriseMs && Math.abs(now - sSunsetMs) < 86400000L * 2) {
                long start = sSunsetMs;
                long end = sSunriseMs + 86400000L;
                if (now < sSunriseMs) {
                    start = sSunsetMs - 86400000L;
                    end = sSunriseMs;
                }
                float t = (float) (now - start) / (float) Math.max(1L, end - start);
                return Math.max(0.02f, Math.min(0.98f, t));
            }
            float nightH = (hourF >= 18.0f) ? (hourF - 18.0f) : (hourF + 6.0f);
            float t = nightH / 12.0f;
            return Math.max(0.02f, Math.min(0.98f, t));
        }
    }

    private static float[] getActiveArcPoints(boolean isNight, boolean isTwilight) {
        if (!cArcEnabled) {
            float fx = isTwilight ? 0.80f : 0.83f;
            float fy = isTwilight ? 0.17f : 0.115f;
            return new float[] { fx, fy, fx, fy, fx, fy };
        }
        if (isNight && cMoonSeparateArc) {
            return new float[] { cMoonSx, cMoonSy, cMoonPx, cMoonPy, cMoonEx, cMoonEy };
        }
        return new float[] { cSunSx, cSunSy, cSunPx, cSunPy, cSunEx, cSunEy };
    }

    private static void captureAutoRidge(Object bgObj) {
        if (cOcclusionMode != WeatherPrefs.OCCLUSION_AUTO_HYBRID || cRidgeCurve != null) {
            return;
        }
        if (!(bgObj instanceof Bitmap)) return;
        try {
            sAutoDetectedRidge = WeatherPrefs.detectSmoothRidgeFromBitmap((Bitmap) bgObj, cHorizonY, cAutoSkySens);
        } catch (Throwable ignored) {}
    }

    private static void captureForegroundCutout(Object fgObj, boolean hasObject) {
        sFgCutout = null;
        sFgCutoutValid = false;
        if (!hasObject || !(fgObj instanceof Bitmap)) return;
        Bitmap fg = (Bitmap) fgObj;
        if (fg.isRecycled() || fg.getWidth() < 16 || fg.getHeight() < 16) return;
        try {
            // Only treat fg as a valid transparent subject cutout if top sky corners are transparent
            int aL = Color.alpha(fg.getPixel(2, 2));
            int aR = Color.alpha(fg.getPixel(fg.getWidth() - 3, 2));
            if (aL < 96 && aR < 96) {
                sFgCutout = fg;
                sFgCutoutValid = true;
            }
        } catch (Throwable ignored) {}
    }

    private void hookFogForegroundOverlayAuto(ClassLoader cl, List<String> fogEffectCandidates) {
        final Paint fgPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        final Rect dstRect = new Rect();
        XC_MethodHook drawOverlay = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                // Ultra-low-power wake-only check: runs ONLY when screen is awake & drawing,
                // zero background timers, zero wake locks!
                RuntimeShader rs = sActiveSkyShader;
                if (rs == null) return;
                long now = android.os.SystemClock.elapsedRealtime();

                // 1. Every 2 min (5ns timestamp check): auto hot-swap Day <-> Twilight <-> Night shader
                if (cForceTime == WeatherPrefs.TIME_AUTO && now - sLastPhaseCheckMs >= PHASE_CHECK_INTERVAL_MS) {
                    sLastPhaseCheckMs = now;
                    int livePhase = getEffectiveTimePhase();
                    if (livePhase != sRenderedPhase && sCachedBgShader != null) {
                        hotSwapSkyShader(param.thisObject, livePhase);
                        rs = sActiveSkyShader;
                        sLastArcUpdateMs = now;
                        if (cAutoRefreshWeather) {
                            triggerSamsungWeatherRefresh();
                        }
                        return;
                    }
                }

                // 2. Every 30 min: update arc position uniform + optional silent Samsung Weather refresh
                if (now - sLastArcUpdateMs >= ARC_UPDATE_INTERVAL_MS) {
                    sLastArcUpdateMs = now;
                    if (cArcEnabled && !cLockPreviewProgress && rs != null) {
                        try {
                            rs.setFloatUniform("celestialProgress", computeArcProgress(getEffectiveTimePhase()));
                        } catch (Throwable ignored) {}
                    }
                    if (cAutoRefreshWeather) {
                        triggerSamsungWeatherRefresh();
                    }
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (cOcclusionMode == WeatherPrefs.OCCLUSION_OFF) return;
                if (!sFgCutoutValid || sFgCutout == null || sFgCutout.isRecycled()) return;
                if (param.args == null || param.args.length < 1 || !(param.args[0] instanceof Canvas)) return;
                Canvas canvas = (Canvas) param.args[0];
                int cw = canvas.getWidth(), ch = canvas.getHeight();
                if (cw <= 0 || ch <= 0) return;

                // Match foreground subject brightness slightly to night grading so it blends naturally
                int phase = getEffectiveTimePhase();
                if (phase == TIME_NIGHT && cMoonDarkness > 0.05f) {
                    float scale = Math.max(0.28f, 1.0f - 0.62f * cMoonDarkness);
                    ColorMatrix cm = new ColorMatrix(new float[] {
                            scale * 0.88f, 0, 0, 0, 0,
                            0, scale * 0.92f, 0, 0, 0,
                            0, 0, scale * 1.08f, 0, 0,
                            0, 0, 0, 1, 0
                    });
                    fgPaint.setColorFilter(new ColorMatrixColorFilter(cm));
                } else {
                    fgPaint.setColorFilter(null);
                }
                dstRect.set(0, 0, cw, ch);
                try {
                    canvas.drawBitmap(sFgCutout, null, dstRect, fgPaint);
                } catch (Throwable ignored) {}
            }
        };

        boolean hooked = false;
        if (fogEffectCandidates != null) {
            for (String clsName : fogEffectCandidates) {
                Class<?> c = XposedHelpers.findClassIfExists(clsName, cl);
                if (c == null) continue;
                for (Method m : c.getDeclaredMethods()) {
                    Class<?>[] pts = m.getParameterTypes();
                    if (!Modifier.isStatic(m.getModifiers())
                            && m.getReturnType() == void.class
                            && pts.length == 1
                            && pts[0] == Canvas.class) {
                        if (hook(cl, clsName, m.getName(), drawOverlay, Canvas.class)) {
                            hooked = true;
                            log("auto-hooked FogEffect foreground overlay: " + clsName + "." + m.getName());
                        }
                    }
                }
            }
        }
        if (!hooked) {
            if (!hook(cl, "c4.a", "b", drawOverlay, Canvas.class)) {
                hook(cl, "I3.a", "b", drawOverlay, Canvas.class);
            }
        }
    }

    private void hotSwapSkyShader(Object fogEffect, int newPhase) {
        if (fogEffect == null || sCachedBgShader == null) return;
        try {
            RuntimeShader newRs = buildSkyRuntimeShader(sRenderedWeather, newPhase);
            if (newRs == null) return;

            // Replay cached Samsung buffers & uniforms onto the new phase shader
            newRs.setInputBuffer("background", sCachedBgShader);
            if (sCachedBlurShader != null) {
                newRs.setInputBuffer("blurredBackground", sCachedBlurShader);
            } else {
                newRs.setInputBuffer("blurredBackground", sCachedBgShader);
            }
            newRs.setFloatUniform("uvOffsetBgd", sCachedUvOffX, sCachedUvOffY);
            newRs.setFloatUniform("uvScaleBgd", sCachedUvScaleX, sCachedUvScaleY);
            newRs.setFloatUniform("screenSize", sCachedScreenW, sCachedScreenH);
            newRs.setFloatUniform("screenAspectRatio", sCachedAspect);
            newRs.setFloatUniform("densityBGFactor", sCachedDensityBG);
            newRs.setFloatUniform("speedBGFactor", sCachedSpeedBG);
            newRs.setIntUniform("deviceAndState", sCachedDeviceState);

            // Swap Paint.setShader(newRs) and the RuntimeShader holder field on FogEffect
            boolean swappedPaint = false;
            for (Field f : fogEffect.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object val = f.get(fogEffect);
                if (val == null) continue;
                if (val instanceof Paint) {
                    ((Paint) val).setShader(newRs);
                    swappedPaint = true;
                } else if (!(val instanceof Bitmap) && !f.getType().isPrimitive()) {
                    // Check if this holder (e.g. c4.b / I3.b extending U0.f) contains a RuntimeShader field
                    for (Class<?> hc = val.getClass(); hc != null && hc != Object.class; hc = hc.getSuperclass()) {
                        for (Field hf : hc.getDeclaredFields()) {
                            if (hf.getType() == RuntimeShader.class) {
                                hf.setAccessible(true);
                                hf.set(val, newRs);
                            }
                        }
                    }
                }
            }
            if (swappedPaint) {
                sRenderedPhase = newPhase;
                log("hot-swapped sky shader to phase=" + newPhase);
            }
        } catch (Throwable t) {
            log("hotSwapSkyShader failed: " + t);
        }
    }

    private static void triggerSamsungWeatherRefresh() {
        final ClassLoader cl = sSpriteClassLoader;
        if (cl == null) return;
        Thread t = new Thread(() -> {
            try {
                Class<?> atCls = Class.forName("android.app.ActivityThread");
                Object app = atCls.getMethod("currentApplication").invoke(null);
                if (!(app instanceof Context)) return;
                Class<?> apiCls = XposedHelpers.findClassIfExists(
                        "com.samsung.android.weather.api.command.WeatherCommandApi", cl);
                if (apiCls == null) return;
                Object instance = apiCls.getField("INSTANCE").get(null);
                Method refresh = apiCls.getMethod("refresh", Context.class);
                refresh.invoke(instance, (Context) app);
                log("triggered silent Samsung Weather background refresh (30-min wake)");
            } catch (Throwable ignored) {}
        }, "WU-WeatherRefresh");
        t.setDaemon(true);
        t.start();
    }

    // ==================== Rain & Snow Uniform Tuning ====================

    private static int getRainTier() {
        if (cForceMode == WeatherPrefs.MODE_THUNDERSTORM) return 2;
        if (cForceMode != WeatherPrefs.MODE_REAL) return 1;
        int id = sLastWeatherIconId;
        if (id == ICON_SHOWER || id == ICON_PARTLY_SUNNY_W_SHOWER || id == ICON_RAIN_AND_SLEET) return 0;
        if (id == ICON_HEAVY_RAIN || id == ICON_RAIN_W_THUNDER) return 2;
        return 1;
    }

    private static int getSnowTier() {
        if (cForceMode != WeatherPrefs.MODE_REAL) return 1;
        int id = sLastWeatherIconId;
        if (id == ICON_FLURRIES || id == ICON_PARTLY_SUNNY_W_FLURRIES || id == ICON_RAIN_AND_SNOW) return 0;
        if (id == ICON_HEAVY_SNOW || id == ICON_HAIL) return 2;
        return 1;
    }

    private void hookRuntimeShaderUniforms() {
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            // Cache background / blurredBackground BitmapShaders for seamless Day/Night hot-swap
            XposedHelpers.findAndHookMethod(
                    RuntimeShader.class, "setInputBuffer", String.class, BitmapShader.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.thisObject != sActiveSkyShader) return;
                            String name = (String) param.args[0];
                            if ("background".equals(name)) {
                                sCachedBgShader = (BitmapShader) param.args[1];
                            } else if ("blurredBackground".equals(name)) {
                                sCachedBlurShader = (BitmapShader) param.args[1];
                            }
                        }
                    });

            // Cache vec2 uniforms (uvOffsetBgd, uvScaleBgd, screenSize)
            XposedHelpers.findAndHookMethod(
                    RuntimeShader.class, "setFloatUniform", String.class, float.class, float.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.thisObject != sActiveSkyShader) return;
                            String name = (String) param.args[0];
                            if ("uvOffsetBgd".equals(name)) {
                                sCachedUvOffX = (Float) param.args[1];
                                sCachedUvOffY = (Float) param.args[2];
                            } else if ("uvScaleBgd".equals(name)) {
                                sCachedUvScaleX = (Float) param.args[1];
                                sCachedUvScaleY = (Float) param.args[2];
                            } else if ("screenSize".equals(name)) {
                                sCachedScreenW = (Float) param.args[1];
                                sCachedScreenH = (Float) param.args[2];
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(
                    RuntimeShader.class, "setFloatUniform", String.class, float.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            String name = (String) param.args[0];
                            if (name == null) return;
                            if (param.thisObject == sActiveSkyShader) {
                                if ("screenAspectRatio".equals(name)) {
                                    sCachedAspect = (Float) param.args[1];
                                    return;
                                } else if ("densityBGFactor".equals(name)) {
                                    sCachedDensityBG = (Float) param.args[1];
                                    return;
                                } else if ("speedBGFactor".equals(name)) {
                                    sCachedSpeedBG = (Float) param.args[1];
                                    return;
                                }
                            }
                            char first = name.charAt(0);
                            if (first != 'r' && first != 'f' && first != 's' && first != 'a') return;
                            switch (name) {
                                case "rainDropSize": {
                                    int tier = getRainTier();
                                    float ts = (tier == 0) ? 0.85f : (tier == 2 ? 1.25f : 1.0f);
                                    param.args[1] = ((Float) param.args[1]) * cRainSize * ts;
                                    break;
                                }
                                case "rainSpeed": {
                                    int tier = getRainTier();
                                    float ts = (tier == 0) ? 0.85f : (tier == 2 ? 1.25f : 1.0f);
                                    param.args[1] = ((Float) param.args[1]) * cRainSpeed * ts;
                                    break;
                                }
                                case "flakeSize": {
                                    int tier = getSnowTier();
                                    float ts = (tier == 0) ? 0.80f : (tier == 2 ? 1.30f : 1.0f);
                                    param.args[1] = ((Float) param.args[1]) * cSnowSize * ts;
                                    break;
                                }
                                case "speed": {
                                    int tier = getSnowTier();
                                    float ts = (tier == 0) ? 0.85f : (tier == 2 ? 1.20f : 1.0f);
                                    param.args[1] = ((Float) param.args[1]) * cSnowSpeed * ts;
                                    break;
                                }
                                case "angle":
                                    if (Math.abs(cSnowAngle) > 0.01f) param.args[1] = cSnowAngle;
                                    break;
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(
                    RuntimeShader.class, "setIntUniform", String.class, int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            String name = (String) param.args[0];
                            if (name == null) return;
                            if (param.thisObject == sActiveSkyShader && "deviceAndState".equals(name)) {
                                sCachedDeviceState = (Integer) param.args[1];
                                return;
                            }
                            switch (name) {
                                case "rainDepth": {
                                    int tier = getRainTier();
                                    float ts = (tier == 0) ? 0.65f : (tier == 2 ? 1.45f : 1.0f);
                                    int val = (Integer) param.args[1];
                                    param.args[1] = Math.max(1, Math.min(11, Math.round(val * cRainDensity * ts)));
                                    break;
                                }
                                case "rainGlassEffect":
                                    if (cForceMode == WeatherPrefs.MODE_RAIN_INDOOR || cRainGlassMode == WeatherPrefs.RAIN_GLASS_INDOOR) {
                                        param.args[1] = 1;
                                    } else if (cForceMode == WeatherPrefs.MODE_RAIN_OUTDOOR
                                            || cForceMode == WeatherPrefs.MODE_THUNDERSTORM
                                            || cRainGlassMode == WeatherPrefs.RAIN_GLASS_OUTDOOR) {
                                        param.args[1] = 0;
                                    }
                                    break;
                                case "dripSize":
                                    if (cGlassDripSize > 0) {
                                        param.args[1] = cGlassDripSize - 1;
                                    } else if (cForceMode == WeatherPrefs.MODE_REAL) {
                                        param.args[1] = getRainTier();
                                    }
                                    break;
                                case "bgLayerCount":
                                case "fgLayerCount": {
                                    int tier = getSnowTier();
                                    float ts = (tier == 0) ? 0.65f : (tier == 2 ? 1.50f : 1.0f);
                                    int val = (Integer) param.args[1];
                                    param.args[1] = Math.max(1, Math.min(6, Math.round(val * cSnowDensity * ts)));
                                    break;
                                }
                            }
                        }
                    });
        } catch (Throwable t) {
            log("hook RuntimeShader uniforms failed: " + t);
        }
    }

    // ==================== Reflection Helpers ====================

    private static Method findZeroArgMethodReturning(Class<?> cls, Class<?> retType) {
        if (cls == null || retType == null) return null;
        for (Method m : cls.getDeclaredMethods()) {
            if (!Modifier.isStatic(m.getModifiers())
                    && m.getParameterTypes().length == 0
                    && m.getReturnType() == retType) {
                return m;
            }
        }
        return null;
    }

    private static Field findFirstNonStaticIntField(Class<?> cls) {
        if (cls == null) return null;
        for (Field f : cls.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && f.getType() == int.class) {
                f.setAccessible(true);
                return f;
            }
        }
        return null;
    }

    private static Method findCreateWeatherEffectMethod(Class<?> cls, Class<?> effectCls) {
        if (cls == null || effectCls == null) return null;
        for (Method m : cls.getDeclaredMethods()) {
            Class<?>[] pts = m.getParameterTypes();
            if (!Modifier.isStatic(m.getModifiers())
                    && pts.length == 8
                    && pts[0] == Bitmap.class
                    && pts[1] == Bitmap.class
                    && pts[2] == Rect.class
                    && pts[3] == effectCls
                    && pts[4] == boolean.class
                    && pts[5] == boolean.class
                    && pts[6] == boolean.class
                    && pts[7] == boolean.class) {
                return m;
            }
        }
        return null;
    }

    private static Method findShaderLoaderMethod(Class<?> cls) {
        if (cls == null) return null;
        for (Method m : cls.getDeclaredMethods()) {
            Class<?>[] pts = m.getParameterTypes();
            if (Modifier.isStatic(m.getModifiers())
                    && m.getReturnType() == RuntimeShader.class
                    && pts.length == 2
                    && pts[0] == AssetManager.class
                    && pts[1] == String.class) {
                return m;
            }
        }
        return null;
    }

    private static final Pattern INCLUDE_PATTERN = Pattern.compile("[ \\t]*#include +\"([\\w\\d./]+)\"");

    private static String readAssetText(AssetManager am, String path) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = am.open(path);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private static String loadAndExpandAgsl(AssetManager am, String path) throws Exception {
        String src = readAssetText(am, path);
        Matcher m = INCLUDE_PATTERN.matcher(src);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(readAssetText(am, m.group(1))));
        }
        m.appendTail(out);
        return out.toString();
    }

    private boolean hook(ClassLoader cl, String className, String methodName,
                         XC_MethodHook callback, Object... parameterTypes) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(className, cl);
            if (cls == null) return false;
            Object[] args = new Object[parameterTypes.length + 1];
            System.arraycopy(parameterTypes, 0, args, 0, parameterTypes.length);
            args[parameterTypes.length] = callback;
            XposedHelpers.findAndHookMethod(cls, methodName, args);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void log(String message) {
        XposedBridge.log(TAG + message);
    }
}
