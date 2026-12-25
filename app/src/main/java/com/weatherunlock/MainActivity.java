package com.weatherunlock;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * WeatherUnlock S25U v2.0 UI:
 * Full realistic day/sunset/night climate composition + lightning + AI watermark removal.
 */
public final class MainActivity extends Activity {

    private SharedPreferences prefs;
    private boolean worldReadableOk = false;

    @SuppressWarnings("deprecation")
    private SharedPreferences openPrefs() {
        try {
            SharedPreferences p = getSharedPreferences(WeatherPrefs.PREF_NAME, Context.MODE_WORLD_READABLE);
            worldReadableOk = true;
            return p;
        } catch (SecurityException e) {
            worldReadableOk = false;
            return getSharedPreferences(WeatherPrefs.PREF_NAME, Context.MODE_PRIVATE);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = openPrefs();
        buildUi();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#F5F7FA"));
        scroll.setFitsSystemWindows(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(32));
        scroll.addView(root);

        // Header
        TextView title = new TextView(this);
        title.setText("WeatherUnlock S25U v2.2");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#111827"));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(worldReadableOk
                ? "全气候实景联动 · 日出日落自动昼夜 · 雷电闪电 · 去AI水印"
                : "提示：请在 LSPosed 中启用本模块后重新打开，以激活跨进程参数读取");
        sub.setTextSize(13);
        sub.setTextColor(worldReadableOk ? Color.parseColor("#059669") : Color.parseColor("#D97706"));
        sub.setPadding(0, dp(4), 0, dp(14));
        root.addView(sub);

        // Card 1: Preview / Force Weather Mode + Global Toggles
        LinearLayout cardMode = makeCard(root, "场景模式与全局开关");
        TextView modeHint = new TextView(this);
        modeHint.setText("日常保持「跟随真实天气」，会根据三星天气的实时天气和当地日出/日落时间自动切换所有昼夜场景。");
        modeHint.setTextSize(12);
        modeHint.setTextColor(Color.parseColor("#6B7280"));
        modeHint.setPadding(0, 0, 0, dp(8));
        cardMode.addView(modeHint);

        final String[] modeLabels = new String[]{
                "跟随真实天气（全自动 + 强弱分档）",
                "天气：晴天（太阳 / 夕阳 / 圆月繁星）",
                "天气：晴间多云（白云半遮日月）",
                "天气：多云（银白云 / 火烧云 / 夜云）",
                "天气：阴天（厚重乌云 + 整体压暗）",
                "天气：雾霾 / 扬沙",
                "天气：大风 / 台风",
                "天气：三星原厂纯雾",
                "天气：下雨（室外雨滴）",
                "天气：下雨（玻璃滑落雨滴）",
                "天气：雷阵雨（暴雨 + 闪电脉冲）",
                "天气：下雪"
        };
        TextView wLabel = new TextView(this);
        wLabel.setText("维度 1：天气类型");
        wLabel.setTextSize(13);
        wLabel.setTextColor(Color.parseColor("#374151"));
        cardMode.addView(wLabel);
        addSpinner(cardMode, modeLabels, WeatherPrefs.KEY_FORCE_MODE, WeatherPrefs.MODE_REAL);

        TextView tLabel = new TextView(this);
        tLabel.setText("维度 2：昼夜时段（可与任意天气自由组合）");
        tLabel.setTextSize(13);
        tLabel.setTextColor(Color.parseColor("#374151"));
        cardMode.addView(tLabel);
        addSpinner(cardMode, new String[]{
                "跟随真实日出/日落自动切换（默认）",
                "强制时段：白天",
                "强制时段：日出 / 日落黄昏（晚霞火烧云）",
                "强制时段：夜晚（日转夜暗化 + 月亮繁星）"
        }, WeatherPrefs.KEY_FORCE_TIME, WeatherPrefs.TIME_AUTO);

        addCheckBox(cardMode, "隐藏左下角「AI 生成」水印",
                WeatherPrefs.KEY_HIDE_WATERMARK, WeatherPrefs.DEF_HIDE_WATERMARK);
        addCheckBox(cardMode, "雨雪天气同步叠加阴沉 / 夜晚暗化氛围滤镜",
                WeatherPrefs.KEY_RAIN_SNOW_ATMOSPHERE, WeatherPrefs.DEF_RAIN_SNOW_ATMOSPHERE);

        // Card 2: Sun / Moon / Night
        LinearLayout cardMoon = makeCard(root, "太阳 / 月亮 / 夜晚暗化滤镜参数");
        addSlider(cardMoon, "夜晚暗度（日转夜滤镜强度）", WeatherPrefs.KEY_MOON_DARKNESS,
                WeatherPrefs.DEF_MOON_DARKNESS, 0.00f, 1.00f, "");
        addSlider(cardMoon, "太阳 / 月亮光晕与晚霞强度", WeatherPrefs.KEY_MOON_GLOW,
                WeatherPrefs.DEF_MOON_GLOW, 0.10f, 1.00f, "");
        addSlider(cardMoon, "夜晚繁星密度与亮度", WeatherPrefs.KEY_MOON_STARS,
                WeatherPrefs.DEF_MOON_STARS, 0.00f, 1.00f, "");
        addSlider(cardMoon, "光束 / 星光动态速度", WeatherPrefs.KEY_MOON_SPEED,
                WeatherPrefs.DEF_MOON_SPEED, 0.20f, 3.00f, "x");

        // Card 3: Cloudy / Overcast
        LinearLayout cardCloudy = makeCard(root, "多云 / 阴天云层参数");
        addSlider(cardCloudy, "云层浓度（基准值）", WeatherPrefs.KEY_CLOUDY_OPACITY,
                WeatherPrefs.DEF_CLOUDY_OPACITY, 0.15f, 1.00f, "");
        addSlider(cardCloudy, "云层飘动速度", WeatherPrefs.KEY_CLOUDY_SPEED,
                WeatherPrefs.DEF_CLOUDY_SPEED, 0.20f, 3.00f, "x");
        addSlider(cardCloudy, "天空覆盖高度", WeatherPrefs.KEY_CLOUDY_SKY_HEIGHT,
                WeatherPrefs.DEF_CLOUDY_SKY_HEIGHT, 0.35f, 1.00f, "");

        // Card 4: Rain (Native + Glass + Lightning)
        LinearLayout cardRain = makeCard(root, "下雨 / 雷阵雨特效参数（自动同步小/中/大雨）");
        TextView glassLabel = new TextView(this);
        glassLabel.setText("雨滴样式（室内玻璃雨滴 / 室外下落雨滴）");
        glassLabel.setTextSize(13);
        glassLabel.setTextColor(Color.parseColor("#374151"));
        glassLabel.setPadding(0, 0, 0, dp(4));
        cardRain.addView(glassLabel);
        addSpinner(cardRain, new String[]{
                "跟随系统自动判断（默认）",
                "始终使用：室外下落雨滴",
                "始终使用：玻璃窗滑落雨滴"
        }, WeatherPrefs.KEY_RAIN_GLASS_MODE, WeatherPrefs.RAIN_GLASS_AUTO);

        TextView dripLabel = new TextView(this);
        dripLabel.setText("玻璃滑落水珠大小档位");
        dripLabel.setTextSize(13);
        dripLabel.setTextColor(Color.parseColor("#374151"));
        dripLabel.setPadding(0, dp(2), 0, dp(4));
        cardRain.addView(dripLabel);
        addSpinner(cardRain, new String[]{
                "自动随雨量分档（小/中/大）",
                "细腻小水珠（档位 0）",
                "中等水珠（档位 1）",
                "饱满粗大水珠（档位 2）"
        }, WeatherPrefs.KEY_GLASS_DRIP_SIZE, WeatherPrefs.GLASS_DRIP_AUTO);

        addSlider(cardRain, "玻璃雨滴数量（0.60=原厂，>1.0超密）", WeatherPrefs.KEY_GLASS_RAIN_COUNT,
                WeatherPrefs.DEF_GLASS_RAIN_COUNT, 0.15f, 1.50f, "");
        addSlider(cardRain, "雨滴大小倍率", WeatherPrefs.KEY_RAIN_SIZE,
                WeatherPrefs.DEF_RAIN_SIZE, 0.50f, 2.20f, "x");
        addSlider(cardRain, "下落速度倍率", WeatherPrefs.KEY_RAIN_SPEED,
                WeatherPrefs.DEF_RAIN_SPEED, 0.40f, 2.50f, "x");
        addSlider(cardRain, "雨滴密度倍率", WeatherPrefs.KEY_RAIN_DENSITY,
                WeatherPrefs.DEF_RAIN_DENSITY, 0.30f, 2.00f, "x");

        // Card 5: Snow
        LinearLayout cardSnow = makeCard(root, "下雪特效参数（自动同步小/中/大雪）");
        addSlider(cardSnow, "雪花大小倍率", WeatherPrefs.KEY_SNOW_SIZE,
                WeatherPrefs.DEF_SNOW_SIZE, 0.50f, 2.20f, "x");
        addSlider(cardSnow, "飘落速度倍率", WeatherPrefs.KEY_SNOW_SPEED,
                WeatherPrefs.DEF_SNOW_SPEED, 0.40f, 2.50f, "x");
        addSlider(cardSnow, "雪花密度倍率", WeatherPrefs.KEY_SNOW_DENSITY,
                WeatherPrefs.DEF_SNOW_DENSITY, 0.40f, 2.00f, "x");
        addSlider(cardSnow, "飘落风向倾角（0=原厂随机）", WeatherPrefs.KEY_SNOW_ANGLE,
                WeatherPrefs.DEF_SNOW_ANGLE, -1.00f, 1.00f, "");

        // Card 6: Haze
        LinearLayout cardHaze = makeCard(root, "雾霾 / 扬沙特效参数");
        addSlider(cardHaze, "雾霾浓度", WeatherPrefs.KEY_HAZE_DENSITY,
                WeatherPrefs.DEF_HAZE_DENSITY, 0.10f, 1.00f, "");
        addSlider(cardHaze, "流动速度", WeatherPrefs.KEY_HAZE_SPEED,
                WeatherPrefs.DEF_HAZE_SPEED, 0.20f, 3.00f, "x");
        addSlider(cardHaze, "偏黄暖度（0偏灰 ~ 1偏黄）", WeatherPrefs.KEY_HAZE_WARMTH,
                WeatherPrefs.DEF_HAZE_WARMTH, 0.00f, 1.00f, "");

        // Card 7: Wind
        LinearLayout cardWind = makeCard(root, "大风 / 台风特效参数");
        addSlider(cardWind, "风带明显度", WeatherPrefs.KEY_WIND_STRENGTH,
                WeatherPrefs.DEF_WIND_STRENGTH, 0.10f, 1.00f, "");
        addSlider(cardWind, "风速", WeatherPrefs.KEY_WIND_SPEED,
                WeatherPrefs.DEF_WIND_SPEED, 0.30f, 3.00f, "x");
        addSlider(cardWind, "空气尘粒数量", WeatherPrefs.KEY_WIND_MOTES,
                WeatherPrefs.DEF_WIND_MOTES, 0.00f, 1.00f, "");

        // Action buttons
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(8), 0, 0);
        root.addView(btnRow);

        Button btnReset = makeButton("恢复默认", "#E5E7EB", "#1F2937");
        LinearLayout.LayoutParams lpReset = new LinearLayout.LayoutParams(0, dp(48), 1f);
        lpReset.setMargins(0, 0, dp(8), 0);
        btnReset.setLayoutParams(lpReset);
        btnReset.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            Toast.makeText(this, "已恢复默认参数", Toast.LENGTH_SHORT).show();
            buildUi();
        });
        btnRow.addView(btnReset);

        Button btnApply = makeButton("应用并刷新壁纸", "#2563EB", "#FFFFFF");
        LinearLayout.LayoutParams lpApply = new LinearLayout.LayoutParams(0, dp(48), 1.6f);
        btnApply.setLayoutParams(lpApply);
        btnApply.setOnClickListener(v -> refreshWallpaper());
        btnRow.addView(btnApply);

        setContentView(scroll);
    }

    private void addCheckBox(LinearLayout parent, String label, final String key, boolean defVal) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextSize(13);
        cb.setTextColor(Color.parseColor("#1F2937"));
        cb.setChecked(prefs.getBoolean(key, defVal));
        cb.setOnCheckedChangeListener((buttonView, isChecked) -> prefs.edit().putBoolean(key, isChecked).apply());
        parent.addView(cb);
    }

    private void addSpinner(LinearLayout parent, String[] labels, final String key, int defVal) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        spinner.setAdapter(adapter);
        int cur = prefs.getInt(key, defVal);
        if (cur >= 0 && cur < labels.length) {
            spinner.setSelection(cur);
        }
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View view, int pos, long id) {
                prefs.edit().putInt(key, pos).apply();
            }

            @Override
            public void onNothingSelected(AdapterView<?> p) {}
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        spinner.setLayoutParams(lp);
        parent.addView(spinner);
    }

    private LinearLayout makeCard(LinearLayout parent, String headerText) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(14));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(lp);

        TextView header = new TextView(this);
        header.setText(headerText);
        header.setTextSize(15);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#111827"));
        header.setPadding(0, 0, 0, dp(8));
        card.addView(header);

        parent.addView(card);
        return card;
    }

    private void addSlider(LinearLayout parent, final String label, final String key,
                           float defVal, final float minVal, final float maxVal, final String suffix) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(13);
        tvLabel.setTextColor(Color.parseColor("#374151"));
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvLabel);

        float curVal = prefs.getFloat(key, defVal);
        final TextView tvVal = new TextView(this);
        tvVal.setText(String.format(Locale.US, "%.2f%s", curVal, suffix));
        tvVal.setTextSize(13);
        tvVal.setTypeface(Typeface.MONOSPACE);
        tvVal.setTextColor(Color.parseColor("#2563EB"));
        row.addView(tvVal);

        parent.addView(row);

        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        int progress = Math.round(((curVal - minVal) / (maxVal - minVal)) * 100f);
        sb.setProgress(Math.max(0, Math.min(100, progress)));
        sb.setPadding(dp(4), dp(2), dp(4), dp(10));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                float val = minVal + (p / 100f) * (maxVal - minVal);
                tvVal.setText(String.format(Locale.US, "%.2f%s", val, suffix));
                if (fromUser) {
                    prefs.edit().putFloat(key, val).apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    private Button makeButton(String text, String bgHex, String textHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(14);
        btn.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        return btn;
    }

    private void refreshWallpaper() {
        // Synchronously flush SharedPreferences to disk BEFORE restarting SpriteWallpaper!
        prefs.edit().putLong("_last_flush_ts", System.currentTimeMillis()).commit();
        new Thread(() -> {
            boolean ok = false;
            try {
                Process p = Runtime.getRuntime().exec(new String[]{
                        "su", "-c", "am force-stop com.samsung.android.wallpaper.live"
                });
                ok = (p.waitFor() == 0);
            } catch (Throwable ignored) {}
            final boolean success = ok;
            runOnUiThread(() -> Toast.makeText(
                    MainActivity.this,
                    success ? "已落盘并瞬间刷新壁纸服务，直接锁屏看效果！" : "请授予 Root 权限，或手动重启壁纸服务",
                    Toast.LENGTH_SHORT).show());
        }).start();
    }
}
