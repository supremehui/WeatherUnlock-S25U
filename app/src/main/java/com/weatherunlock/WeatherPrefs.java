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
    public static final boolean DEF_HIDE_WATERMARK = true;
    public static final boolean DEF_RAIN_SNOW_ATMOSPHERE = true;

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

    private WeatherPrefs() {}
}
