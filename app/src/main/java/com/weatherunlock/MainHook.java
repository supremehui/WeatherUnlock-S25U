package com.weatherunlock;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * WeatherUnlock v2.0-S25U:
 * Full realistic multi-layer climate & day/sunset/night composition engine + AI watermark removal.
 */
public final class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "WeatherUnlock: ";
    private static final String PKG_DRESSROOM = "com.samsung.android.app.dressroom";
    private static final String PKG_SPRITE = "com.samsung.android.wallpaper.live";
    private static final String FF_CLASS = "com.samsung.android.feature.SemFloatingFeature";
    private static final String FF_WALLPAPER_STYLE =
            "SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE";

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

    // Time-of-day phases derived from Samsung Weather's exact sunrise/sunset timestamps
    private static final int TIME_DAY = 0;
    private static final int TIME_TWILIGHT = 1; // SUNRISE / SUNSET
    private static final int TIME_NIGHT = 2;    // EVENING / NIGHT / MIDNIGHT

    private static final AtomicBoolean LOGGED_FF = new AtomicBoolean(false);
    private static final AtomicBoolean LOGGED_FEATURE = new AtomicBoolean(false);
    private static final AtomicBoolean LOGGED_FLAG = new AtomicBoolean(false);

    private static volatile int sLastWeatherIconId = -1;
    private static volatile int sTimePhase = -1; // -1 = fallback to local clock until J1.a.c() fires
    private static XSharedPreferences sPrefs;

    // In-memory cached preferences (zero disk IO on per-frame render hot path)
    private static volatile int cForceMode = WeatherPrefs.MODE_REAL;
    private static volatile int cForceTime = WeatherPrefs.TIME_AUTO;
    private static volatile boolean cHideWatermark = WeatherPrefs.DEF_HIDE_WATERMARK;
    private static volatile boolean cRainSnowAtmo = WeatherPrefs.DEF_RAIN_SNOW_ATMOSPHERE;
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

    private static synchronized void reloadCachedPrefs() {
        if (sPrefs == null) {
            sPrefs = new XSharedPreferences(WeatherPrefs.MODULE_PKG, WeatherPrefs.PREF_NAME);
        }
        sPrefs.reload();
        cForceMode = sPrefs.getInt(WeatherPrefs.KEY_FORCE_MODE, WeatherPrefs.MODE_REAL);
        cForceTime = sPrefs.getInt(WeatherPrefs.KEY_FORCE_TIME, WeatherPrefs.TIME_AUTO);
        cHideWatermark = sPrefs.getBoolean(WeatherPrefs.KEY_HIDE_WATERMARK, WeatherPrefs.DEF_HIDE_WATERMARK);
        cRainSnowAtmo = sPrefs.getBoolean(WeatherPrefs.KEY_RAIN_SNOW_ATMOSPHERE, WeatherPrefs.DEF_RAIN_SNOW_ATMOSPHERE);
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
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null) return;
        if (PKG_DRESSROOM.equals(lpparam.packageName)) {
            log("loaded pkg=" + lpparam.packageName + " (v2.0-S25U)");
            hookFloatingFeature(lpparam.classLoader);
            hookAicoreCapability(lpparam.classLoader);
            hookPluginFlag(lpparam.classLoader);
        } else if (PKG_SPRITE.equals(lpparam.packageName)) {
            reloadCachedPrefs();
            log("loaded pkg=" + lpparam.packageName + " (v2.0-S25U ClimateEngine)");
            hookSpriteWeatherMapping(lpparam.classLoader);
            hookSpriteOutdoorGuard(lpparam.classLoader);
            hookSpriteShaderLoader(lpparam.classLoader);
            hookRuntimeShaderUniforms();
            hookWatermarkRemoval(lpparam.classLoader);
        }
    }

    // ==================== DressRoom Hooks ====================

    private void hookFloatingFeature(ClassLoader cl) {
        Class<?> ffClass = XposedHelpers.findClassIfExists(FF_CLASS, cl);
        if (ffClass == null) return;
        XC_MethodHook callback = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length < 1) return;
                if (!FF_WALLPAPER_STYLE.equals(param.args[0])) return;
                Object res = param.getResult();
                String s = (res instanceof String) ? (String) res : "";
                if (!s.contains("GENWEATHER")) {
                    String patched = s.isEmpty() ? "GENWEATHER" : (s + ",GENWEATHER");
                    param.setResult(patched);
                    if (LOGGED_FF.compareAndSet(false, true)) {
                        log("SemFloatingFeature " + FF_WALLPAPER_STYLE + " -> " + patched);
                    }
                }
            }
        };
        try { XposedHelpers.findAndHookMethod(ffClass, "getString", String.class, callback); } catch (Throwable ignored) {}
        try { XposedHelpers.findAndHookMethod(ffClass, "getString", String.class, String.class, callback); } catch (Throwable ignored) {}
    }

    private void hookAicoreCapability(ClassLoader cl) {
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
        if (!hook(cl, "M8.a", "a", callback, Context.class, String.class)) {
            hook(cl, "K8.a", "a", callback, Context.class, String.class);
        }
    }

    private void hookPluginFlag(ClassLoader cl) {
        Class<?> cls = XposedHelpers.findClassIfExists("h4.L", cl);
        if (cls == null) return;
        try {
            XposedBridge.hookAllConstructors(cls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    pinFlag(param.thisObject);
                }
            });
        } catch (Throwable ignored) {}
        try {
            XposedHelpers.findAndHookMethod(cls, "b0", boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.args[0] = Boolean.TRUE;
                }
            });
        } catch (Throwable ignored) {}
    }

    private void pinFlag(Object controller) {
        int changed = 0;
        for (Class<?> c = controller.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() != boolean.class || Modifier.isStatic(f.getModifiers())) continue;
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

    private void hookWatermarkRemoval(ClassLoader cl) {
        XC_MethodHook suppress = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (cHideWatermark) {
                    param.setResult(null);
                }
            }
        };
        hook(cl, "a3.b", "c", suppress, Canvas.class, float.class, float.class, float.class);
        hook(cl, "N2.a", "a", suppress, Canvas.class);
        hook(cl, "L2.f", "i", suppress, Canvas.class, boolean.class, boolean.class);
    }

    // ==================== Weather Classification Helpers ====================

    private static int parseTimePhase(Object weatherTime) {
        if (weatherTime == null) return TIME_DAY;
        String name = weatherTime.toString();
        if ("EVENING".equals(name) || "NIGHT".equals(name) || "MIDNIGHT".equals(name)) {
            return TIME_NIGHT;
        }
        if ("SUNRISE".equals(name) || "SUNSET".equals(name)) {
            return TIME_TWILIGHT;
        }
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
        if (sTimePhase >= 0) return sTimePhase;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 19 || h < 6) return TIME_NIGHT;
        if (h == 6 || h == 17 || h == 18) return TIME_TWILIGHT;
        return TIME_DAY;
    }

    // Resolve the pure weather type (independent of time-of-day!)
    private static int resolveWeatherType() {
        if (cForceMode != WeatherPrefs.MODE_REAL) {
            return cForceMode;
        }
        int id = sLastWeatherIconId;
        if (isClearIcon(id)) return WeatherPrefs.MODE_SUNNY;
        if (isPartlyCloudyIcon(id)) return WeatherPrefs.MODE_PARTLY_CLOUDY;
        if (isCloudyIcon(id)) return WeatherPrefs.MODE_CLOUDY;
        if (isOvercastIcon(id)) return WeatherPrefs.MODE_OVERCAST;
        if (isHazeIcon(id)) return WeatherPrefs.MODE_HAZE;
        if (isWindIcon(id)) return WeatherPrefs.MODE_WIND;
        return WeatherPrefs.MODE_STOCK_FOG;
    }

    // ==================== SpriteWallpaper Hooks ====================

    private void hookSpriteWeatherMapping(ClassLoader cl) {
        String contractName = "com.samsung.android.wallpaper.live.weather.effects.provider.WallpaperInfoContract";
        String effectName = contractName + "$WeatherEffect";
        Class<?> contractCls = XposedHelpers.findClassIfExists(contractName, cl);
        final Class<?> effectCls = XposedHelpers.findClassIfExists(effectName, cl);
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

                            if (isSkyCustomRouted(iconId)) {
                                param.setResult(effFog);
                            } else if (isThunderIcon(iconId)) {
                                param.setResult(effRainOutdoor);
                            }
                        }
                    });

            // Capture exact sunrise/sunset WeatherTime from CurrentWeatherData (J1.a)
            Class<?> weatherDataCls = XposedHelpers.findClassIfExists("J1.a", cl);
            if (weatherDataCls != null) {
                XposedHelpers.findAndHookMethod(weatherDataCls, "c", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        reloadCachedPrefs();
                        try {
                            Field fd = param.thisObject.getClass().getDeclaredField("d");
                            fd.setAccessible(true);
                            sLastWeatherIconId = fd.getInt(param.thisObject);
                        } catch (Throwable ignored) {}
                        try {
                            Object wt = param.thisObject.getClass().getMethod("b").invoke(param.thisObject);
                            sTimePhase = parseTimePhase(wt);
                        } catch (Throwable ignored) {}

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
                });
            }
        } catch (Throwable t) {
            log("hook convertToWeatherEffect failed: " + t);
        }
    }

    private void hookSpriteOutdoorGuard(ClassLoader cl) {
        Class<?> engineCls = XposedHelpers.findClassIfExists("a3.s", cl);
        String effectName = "com.samsung.android.wallpaper.live.weather.effects.provider.WallpaperInfoContract$WeatherEffect";
        Class<?> effectCls = XposedHelpers.findClassIfExists(effectName, cl);
        if (engineCls == null || effectCls == null) return;
        try {
            final Object effFog = Enum.valueOf((Class) effectCls, "FOG");
            final Object effSunny = Enum.valueOf((Class) effectCls, "SUNNY");
            final Object effRain = Enum.valueOf((Class) effectCls, "RAIN");
            final Object effRainOutdoor = Enum.valueOf((Class) effectCls, "RAIN_OUTDOOR");
            final Object effRainIndoor = Enum.valueOf((Class) effectCls, "RAIN_INDOOR");
            final Object effSnow = Enum.valueOf((Class) effectCls, "SNOW");

            XposedHelpers.findAndHookMethod(
                    engineCls, "l",
                    Bitmap.class, Bitmap.class, Rect.class, effectCls,
                    boolean.class, boolean.class, boolean.class, boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            reloadCachedPrefs();

                            // DIRECT cold-start override so "Apply & Refresh" takes effect INSTANTLY
                            // even when SpriteWallpaper restores a stale cached WeatherEffect from disk!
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
                            // If cold-started with cached SUNNY, route through our safe unified sky pipeline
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
        } catch (Throwable t) {
            log("hook a3.s.l failed: " + t);
        }
    }

    private void hookSpriteShaderLoader(ClassLoader cl) {
        if (Build.VERSION.SDK_INT < 33) return;
        Class<?> loaderCls = XposedHelpers.findClassIfExists("E0.f", cl);
        if (loaderCls == null) return;
        try {
            Method target = null;
            for (Method m : loaderCls.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers())
                        && m.getReturnType() == RuntimeShader.class
                        && m.getParameterTypes().length == 2
                        && m.getParameterTypes()[0] == AssetManager.class
                        && m.getParameterTypes()[1] == String.class) {
                    target = m;
                    break;
                }
            }
            if (target == null) return;
            XposedHelpers.findAndHookMethod(loaderCls, target.getName(), AssetManager.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            String path = (String) param.args[1];
                            AssetManager am = (AssetManager) param.args[0];

                            if ("shaders/rain_effect.agsl".equals(path)) {
                                handleRainShaderPatch(param, am, path);
                                return;
                            }
                            if ("shaders/snow_effect.agsl".equals(path)) {
                                handleSnowShaderPatch(param, am, path);
                                return;
                            }
                            if ("shaders/fog_effect.agsl".equals(path)) {
                                handleSkyCustomShader(param);
                            }
                        }
                    });
        } catch (Throwable t) {
            log("hook E0.f shader loader failed: " + t);
        }
    }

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
            if (isThunder || tier == 2) {
                overcastDim = 0.42f;
            } else if (tier == 1) {
                overcastDim = 0.18f;
            } else if (phase == TIME_TWILIGHT) {
                twilightAmt = 0.55f; // light rain at twilight gets subtle warm dusk
            }
            if (phase == TIME_NIGHT) {
                nightDk = cMoonDarkness * 0.85f;
            }
        }
        if (!patchGlassCount && overcastDim <= 0.01f && nightDk <= 0.01f && twilightAmt <= 0.01f && !isThunder) {
            return;
        }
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
        if (weather == WeatherPrefs.MODE_STOCK_FOG) return;

        int phase = getEffectiveTimePhase();
        boolean isNight = (phase == TIME_NIGHT);
        boolean isTwilight = (phase == TIME_TWILIGHT);
        float nightDk = isNight ? cMoonDarkness : 0.0f;
        float twAmt = isTwilight ? 0.70f : 0.0f;
        int celestial = isNight ? 3 : (isTwilight ? 2 : 1);
        String customSrc = null;

        switch (weather) {
            case WeatherPrefs.MODE_SUNNY:
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        isTwilight ? 0.16f * cCloudyOpacity : 0.0f,
                        isTwilight ? 0.12f : 0.0f,
                        cCloudySpeed, cCloudySkyHeight,
                        cMoonGlow,
                        isNight ? cMoonStars : 0.0f,
                        cMoonSpeed, nightDk, 0.0f);
                break;
            case WeatherPrefs.MODE_PARTLY_CLOUDY:
                // 白天=白云半遮太阳；黄昏=晚霞云半遮夕阳；夜晚=夜云半遮月亮+微星
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        cCloudyOpacity * 0.75f,
                        isNight ? 0.86f : (isTwilight ? 0.25f : 0.08f),
                        cCloudySpeed, cCloudySkyHeight,
                        cMoonGlow * 0.90f,
                        isNight ? cMoonStars * 0.65f : 0.0f,
                        cMoonSpeed, nightDk, isNight ? 0.0f : 0.08f);
                break;
            case WeatherPrefs.MODE_CLOUDY:
                // 白天=银白云层+微降亮；黄昏=火烧云；夜晚=深蓝夜云半遮月亮
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        celestial,
                        Math.min(0.95f, cCloudyOpacity * 1.05f),
                        isNight ? 0.90f : (isTwilight ? 0.35f : 0.35f),
                        cCloudySpeed, cCloudySkyHeight + 0.06f,
                        cMoonGlow * (isTwilight ? 0.85f : 0.65f),
                        isNight ? cMoonStars * 0.35f : 0.0f,
                        cMoonSpeed, nightDk, isNight ? 0.0f : (isTwilight ? 0.12f : 0.25f));
                break;
            case WeatherPrefs.MODE_OVERCAST:
                // 阴天：白天/黄昏=厚重乌云+压暗（不违和）；夜晚=深邃黑云+暗化（无星月）
                customSrc = CustomWeatherShaders.buildUnifiedSkyAgsl(
                        0,
                        Math.min(0.98f, cCloudyOpacity * 1.30f),
                        isNight ? 0.96f : 0.82f,
                        cCloudySpeed * 1.1f, Math.min(1.0f, cCloudySkyHeight + 0.14f),
                        0.0f, 0.0f, cMoonSpeed,
                        isNight ? Math.min(1.0f, cMoonDarkness * 1.10f) : 0.0f,
                        isNight ? 0.20f : 0.58f);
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
        if (customSrc == null) return;
        try {
            param.setResult(new RuntimeShader(customSrc));
        } catch (Throwable t) {
            log("custom AGSL compile failed (weather=" + weather + ", phase=" + phase + "): " + t);
        }
    }

    // ==================== Rain & Snow Tier & Uniform Tuning ====================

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
            XposedHelpers.findAndHookMethod(
                    RuntimeShader.class, "setFloatUniform", String.class, float.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            String name = (String) param.args[0];
                            if (name == null) return;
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

    // ==================== Utilities ====================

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
