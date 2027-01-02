package com.weatherunlock;

public final class WeatherPrefs {
    public static final String MODULE_PKG = "com.weatherunlock";
    public static final String PREF_NAME = "weather_params";

    // Dimension 1: Weather type (orthogonal to time-of-day)
    public static final String KEY_FORCE_MODE = "force_mode";
    public static final int MODE_REAL = 0;
    public static final int MODE_SUNNY = 1;
    public static final int MODE_PARTLY_CLOUDY = 2;
    public static final int MODE_CLOUDY = 3;
    public static final int MODE_OVERCAST = 4;
    public static final int MODE_HAZE = 5;
    public static final int MODE_WIND = 6;
    public static final int MODE_STOCK_FOG = 7;
    public static final int MODE_RAIN_OUTDOOR = 8;
    public static final int MODE_RAIN_INDOOR = 9;
    public static final int MODE_THUNDERSTORM = 10;
    public static final int MODE_SNOW = 11;

    // Dimension 2: Time-of-day phase (orthogonal to weather type)
    public static final String KEY_FORCE_TIME = "force_time";
    public static final int TIME_AUTO = 0;     // Follow Samsung Weather sunrise/sunset
    public static final int TIME_DAY = 1;      // Force Daytime
    public static final int TIME_TWILIGHT = 2; // Force Sunrise / Sunset
    public static final int TIME_NIGHT = 3;    // Force Night

    // Global toggles
    public static final String KEY_HIDE_WATERMARK = "hide_watermark";
    public static final String KEY_RAIN_SNOW_ATMOSPHERE = "rain_snow_atmosphere";
    public static final String KEY_AUTO_REFRESH_WEATHER = "auto_refresh_weather";
    public static final boolean DEF_HIDE_WATERMARK = true;
    public static final boolean DEF_RAIN_SNOW_ATMOSPHERE = true;
    public static final boolean DEF_AUTO_REFRESH_WEATHER = true;

    // Rain tuning
    public static final String KEY_RAIN_SIZE = "rain_size";
    public static final String KEY_RAIN_SPEED = "rain_speed";
    public static final String KEY_RAIN_DENSITY = "rain_density";
    public static final String KEY_RAIN_GLASS_MODE = "rain_glass_mode";
    public static final String KEY_GLASS_DRIP_SIZE = "glass_drip_size";
    public static final String KEY_GLASS_RAIN_COUNT = "glass_rain_count";
    public static final float DEF_RAIN_SIZE = 1.00f;
    public static final float DEF_RAIN_SPEED = 1.00f;
    public static final float DEF_RAIN_DENSITY = 1.00f;
    public static final int RAIN_GLASS_AUTO = 0;
    public static final int RAIN_GLASS_OUTDOOR = 1;
    public static final int RAIN_GLASS_INDOOR = 2;
    public static final int GLASS_DRIP_AUTO = 0;
    public static final float DEF_GLASS_RAIN_COUNT = 0.60f;

    // Snow tuning
    public static final String KEY_SNOW_SIZE = "snow_size";
    public static final String KEY_SNOW_SPEED = "snow_speed";
    public static final String KEY_SNOW_DENSITY = "snow_density";
    public static final String KEY_SNOW_ANGLE = "snow_angle";
    public static final float DEF_SNOW_SIZE = 1.00f;
    public static final float DEF_SNOW_SPEED = 1.00f;
    public static final float DEF_SNOW_DENSITY = 1.00f;
    public static final float DEF_SNOW_ANGLE = 0.00f;

    // Cloudy / Overcast tuning
    public static final String KEY_CLOUDY_OPACITY = "cloudy_opacity";
    public static final String KEY_CLOUDY_SPEED = "cloudy_speed";
    public static final String KEY_CLOUDY_SKY_HEIGHT = "cloudy_sky_height";
    public static final float DEF_CLOUDY_OPACITY = 0.60f;
    public static final float DEF_CLOUDY_SPEED = 1.00f;
    public static final float DEF_CLOUDY_SKY_HEIGHT = 0.72f;

    // Haze tuning
    public static final String KEY_HAZE_DENSITY = "haze_density";
    public static final String KEY_HAZE_SPEED = "haze_speed";
    public static final String KEY_HAZE_WARMTH = "haze_warmth";
    public static final float DEF_HAZE_DENSITY = 0.45f;
    public static final float DEF_HAZE_SPEED = 1.00f;
    public static final float DEF_HAZE_WARMTH = 0.55f;

    // Wind tuning
    public static final String KEY_WIND_STRENGTH = "wind_strength";
    public static final String KEY_WIND_SPEED = "wind_speed";
    public static final String KEY_WIND_MOTES = "wind_motes";
    public static final float DEF_WIND_STRENGTH = 0.55f;
    public static final float DEF_WIND_SPEED = 1.20f;
    public static final float DEF_WIND_MOTES = 0.40f;

    // Sun / Moon / Night grading tuning
    public static final String KEY_MOON_DARKNESS = "moon_darkness";
    public static final String KEY_MOON_GLOW = "moon_glow";
    public static final String KEY_MOON_STARS = "moon_stars";
    public static final String KEY_MOON_SPEED = "moon_speed";
    public static final float DEF_MOON_DARKNESS = 0.72f;
    public static final float DEF_MOON_GLOW = 0.62f;
    public static final float DEF_MOON_STARS = 0.65f;
    public static final float DEF_MOON_SPEED = 1.00f;

    // v3.2 Celestial Arc, Subject/Ridge Occlusion & Lunar Phase
    public static final String KEY_ARC_ENABLED = "arc_enabled";
    public static final boolean DEF_ARC_ENABLED = true;

    public static final String KEY_SUN_START_X = "sun_start_x";
    public static final String KEY_SUN_START_Y = "sun_start_y";
    public static final String KEY_SUN_PEAK_X = "sun_peak_x";
    public static final String KEY_SUN_PEAK_Y = "sun_peak_y";
    public static final String KEY_SUN_END_X = "sun_end_x";
    public static final String KEY_SUN_END_Y = "sun_end_y";
    public static final float DEF_ARC_START_X = 0.10f;
    public static final float DEF_ARC_START_Y = 0.43f;
    public static final float DEF_ARC_PEAK_X = 0.50f;
    public static final float DEF_ARC_PEAK_Y = 0.10f;
    public static final float DEF_ARC_END_X = 0.90f;
    public static final float DEF_ARC_END_Y = 0.43f;

    public static final String KEY_MOON_SEPARATE_ARC = "moon_separate_arc";
    public static final boolean DEF_MOON_SEPARATE_ARC = false;
    public static final String KEY_MOON_START_X = "moon_start_x";
    public static final String KEY_MOON_START_Y = "moon_start_y";
    public static final String KEY_MOON_PEAK_X = "moon_peak_x";
    public static final String KEY_MOON_PEAK_Y = "moon_peak_y";
    public static final String KEY_MOON_END_X = "moon_end_x";
    public static final String KEY_MOON_END_Y = "moon_end_y";

    public static final String KEY_CELESTIAL_SCALE = "celestial_scale";
    public static final float DEF_CELESTIAL_SCALE = 1.00f;

    public static final String KEY_OCCLUSION_MODE = "occlusion_mode";
    public static final int OCCLUSION_AUTO_HYBRID = 0; // Native foreground + Auto sky/ridge + Manual ridge
    public static final int OCCLUSION_MANUAL_ONLY = 1; // Native foreground + Manual ridge/horizon only
    public static final int OCCLUSION_OFF = 2;
    public static final int DEF_OCCLUSION_MODE = OCCLUSION_AUTO_HYBRID;

    public static final String KEY_HORIZON_Y = "horizon_y";
    public static final float DEF_HORIZON_Y = 0.44f;
    public static final String KEY_AUTO_SKY_SENS = "auto_sky_sens";
    public static final float DEF_AUTO_SKY_SENS = 0.55f;
    public static final String KEY_RIDGE_CURVE = "ridge_curve"; // 24 comma-separated floats in [0..1]
    public static final int RIDGE_SAMPLES = 24;

    public static final String KEY_LUNAR_AUTO = "lunar_auto";
    public static final boolean DEF_LUNAR_AUTO = true;
    public static final String KEY_LUNAR_MANUAL_DAY = "lunar_manual_day";
    public static final int DEF_LUNAR_MANUAL_DAY = 15;

    public static final String KEY_LOCK_PREVIEW_PROGRESS = "lock_preview_progress";
    public static final boolean DEF_LOCK_PREVIEW_PROGRESS = false;
    public static final String KEY_PREVIEW_PROGRESS = "preview_progress";
    public static final float DEF_PREVIEW_PROGRESS = 0.50f;

    /**
     * Evaluate a Quadratic Bezier passing through (startX, startY) at t=0,
     * (peakX, peakY) at t=0.5, and (endX, endY) at t=1.
     */
    public static float[] evalArc(float sx, float sy, float px, float py, float ex, float ey, float t) {
        float tc = Math.max(0f, Math.min(1f, t));
        float cx = 2f * px - 0.5f * (sx + ex);
        float cy = 2f * py - 0.5f * (sy + ey);
        float omt = 1f - tc;
        float x = omt * omt * sx + 2f * omt * tc * cx + tc * tc * ex;
        float y = omt * omt * sy + 2f * omt * tc * cy + tc * tc * ey;
        return new float[] { x, y };
    }

    public static float[] parseRidgeCurve(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String[] parts = raw.split(",");
        if (parts.length != RIDGE_SAMPLES) return null;
        float[] out = new float[RIDGE_SAMPLES];
        try {
            for (int i = 0; i < RIDGE_SAMPLES; i++) {
                float v = Float.parseFloat(parts[i].trim());
                out[i] = Math.max(0.05f, Math.min(0.98f, v));
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    public static String encodeRidgeCurve(float[] ridge) {
        if (ridge == null || ridge.length != RIDGE_SAMPLES) return "";
        StringBuilder sb = new StringBuilder(RIDGE_SAMPLES * 7);
        for (int i = 0; i < RIDGE_SAMPLES; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(java.util.Locale.US, "%.4f", ridge[i]));
        }
        return sb.toString();
    }

    /**
     * Smooth a 24-sample ridge curve with a gentle [0.22, 0.56, 0.22] kernel to remove hand jitter or spikes.
     */
    public static float[] smoothRidge(float[] src, int passes) {
        if (src == null || src.length != RIDGE_SAMPLES) return src;
        float[] cur = src.clone();
        float[] next = new float[RIDGE_SAMPLES];
        for (int p = 0; p < passes; p++) {
            next[0] = cur[0] * 0.72f + cur[1] * 0.28f;
            for (int i = 1; i < RIDGE_SAMPLES - 1; i++) {
                next[i] = cur[i - 1] * 0.22f + cur[i] * 0.56f + cur[i + 1] * 0.22f;
            }
            next[RIDGE_SAMPLES - 1] = cur[RIDGE_SAMPLES - 1] * 0.72f + cur[RIDGE_SAMPLES - 2] * 0.28f;
            System.arraycopy(next, 0, cur, 0, RIDGE_SAMPLES);
        }
        return cur;
    }

    /**
     * Fast, stripe-free CPU mountain/building ridge detector (< 3ms).
     * Scans 24 horizontal strips top-down on the wallpaper Bitmap, detects the first strong sky->terrain
     * transition, and applies horizontal smoothing so the resulting AGSL ridge is 100% artifact-free.
     */
    public static float[] detectSmoothRidgeFromBitmap(android.graphics.Bitmap bmp, float horizonFallback, float sensitivity) {
        if (bmp == null || bmp.isRecycled()) return null;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w < 32 || h < 32) return null;

        float[] ridge = new float[RIDGE_SAMPLES];
        float sens = Math.max(0.10f, Math.min(1.0f, sensitivity));
        float maxScanY = Math.max(0.35f, Math.min(0.78f, horizonFallback + 0.18f));
        float lumaDropRatio = 0.86f - (1.0f - sens) * 0.22f;
        float colorJumpThresh = 0.28f - sens * 0.12f;
        int ySteps = 44;

        for (int col = 0; col < RIDGE_SAMPLES; col++) {
            float fx = (col + 0.5f) / RIDGE_SAMPLES;
            int cx = Math.max(2, Math.min(w - 3, Math.round(fx * w)));
            int dx = Math.max(1, w / (RIDGE_SAMPLES * 3));

            float[] prev = sampleStripRgb(bmp, cx, dx, Math.round(h * 0.06f), w, h);
            float maxSkyLuma = Math.max(0.12f, prev[0] * 0.299f + prev[1] * 0.587f + prev[2] * 0.114f);
            float foundY = horizonFallback;

            for (int step = 1; step <= ySteps; step++) {
                float sy = 0.08f + (maxScanY - 0.08f) * ((float) step / ySteps);
                int py = Math.max(0, Math.min(h - 1, Math.round(sy * h)));
                float[] cur = sampleStripRgb(bmp, cx, dx, py, w, h);
                float curLuma = cur[0] * 0.299f + cur[1] * 0.587f + cur[2] * 0.114f;
                float prevLuma = Math.max(0.05f, prev[0] * 0.299f + prev[1] * 0.587f + prev[2] * 0.114f);
                float dr = cur[0] - prev[0], dg = cur[1] - prev[1], db = cur[2] - prev[2];
                float dist = (float) Math.sqrt(dr * dr + dg * dg + db * db);

                boolean darkDrop = (curLuma < maxSkyLuma * lumaDropRatio) && (curLuma < prevLuma * 0.92f);
                boolean foliageOrRock = (cur[1] > cur[2] + 0.035f) && (curLuma < maxSkyLuma * 0.95f);
                boolean sharpEdge = (dist > colorJumpThresh) && (curLuma < prevLuma * 0.96f || sy > 0.24f);

                if (darkDrop || foliageOrRock || sharpEdge) {
                    foundY = sy;
                    break;
                }
                if (curLuma > maxSkyLuma) maxSkyLuma = curLuma;
                prev = cur;
            }
            ridge[col] = Math.max(0.10f, Math.min(0.85f, foundY));
        }
        return smoothRidge(ridge, 2);
    }

    /**
     * Guided Magnetic Snap ("先大致手绘，再自动吸附优化"):
     * Searches only within a narrow band (+/- 7.5% height) around the user's rough hand-drawn ridge,
     * snapping each of the 24 columns to the strongest vertical sky-to-mountain color gradient edge
     * (completely ignoring lock-screen clocks, clouds, or upper-screen UI elements!).
     */
    public static float[] refineRidgeAroundGuide(android.graphics.Bitmap bmp, float[] roughRidge) {
        if (bmp == null || bmp.isRecycled() || roughRidge == null || roughRidge.length != RIDGE_SAMPLES) {
            return roughRidge;
        }
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w < 32 || h < 32) return roughRidge;

        float[] refined = new float[RIDGE_SAMPLES];
        float halfBand = 0.075f; // search +/- 7.5% around rough sketch
        int steps = 28;
        int dyPx = Math.max(2, Math.round(h * 0.008f));

        for (int col = 0; col < RIDGE_SAMPLES; col++) {
            float fx = (col + 0.5f) / RIDGE_SAMPLES;
            int cx = Math.max(2, Math.min(w - 3, Math.round(fx * w)));
            int dx = Math.max(1, w / (RIDGE_SAMPLES * 3));
            float guideY = roughRidge[col];
            float yMin = Math.max(0.06f, guideY - halfBand);
            float yMax = Math.min(0.92f, guideY + halfBand);

            float bestY = guideY;
            float bestScore = -1f;

            for (int s = 0; s <= steps; s++) {
                float sy = yMin + (yMax - yMin) * ((float) s / steps);
                int py = Math.max(dyPx, Math.min(h - 1 - dyPx, Math.round(sy * h)));
                float[] above = sampleStripRgb(bmp, cx, dx, py - dyPx, w, h);
                float[] below = sampleStripRgb(bmp, cx, dx, py + dyPx, w, h);

                // Vertical color contrast across the candidate edge
                float dr = above[0] - below[0];
                float dg = above[1] - below[1];
                float db = above[2] - below[2];
                float grad = (float) Math.sqrt(dr * dr + dg * dg + db * db);

                // Slight bonus when above is bluer or brighter than below (typical sky -> mountain/building)
                float aboveBlue = above[2] - (above[0] + above[1]) * 0.5f;
                float belowBlue = below[2] - (below[0] + below[1]) * 0.5f;
                float skyBonus = Math.max(0f, aboveBlue - belowBlue) * 0.55f;

                // Gentle Gaussian distance weight so it prefers the true ridge closest to user's rough stroke
                float distFromGuide = (sy - guideY) / halfBand;
                float prior = (float) Math.exp(-0.65 * distFromGuide * distFromGuide);

                float score = (grad + skyBonus) * (0.45f + 0.55f * prior);
                if (score > bestScore) {
                    bestScore = score;
                    bestY = sy;
                }
            }
            // Only snap if a clear edge was found; otherwise stay close to user's stroke
            refined[col] = (bestScore > 0.045f) ? bestY : guideY;
        }
        return smoothRidge(refined, 1);
    }

    private static float[] sampleStripRgb(android.graphics.Bitmap bmp, int cx, int dx, int y, int w, int h) {
        int x0 = Math.max(0, cx - dx);
        int x2 = Math.min(w - 1, cx + dx);
        int c0 = bmp.getPixel(x0, y);
        int c1 = bmp.getPixel(cx, y);
        int c2 = bmp.getPixel(x2, y);
        float r = (android.graphics.Color.red(c0) + android.graphics.Color.red(c1) + android.graphics.Color.red(c2)) / (3f * 255f);
        float g = (android.graphics.Color.green(c0) + android.graphics.Color.green(c1) + android.graphics.Color.green(c2)) / (3f * 255f);
        float b = (android.graphics.Color.blue(c0) + android.graphics.Color.blue(c1) + android.graphics.Color.blue(c2)) / (3f * 255f);
        return new float[] { r, g, b };
    }

    private WeatherPrefs() {}
}
