package com.weatherunlock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * WeatherUnlock v3.0 Universal UI:
 * - Adaptive Light/Dark One UI theme
 * - Top Status & Diagnostics card with one-tap Copy Diagnostic Report
 * - Floating bottom bar (Reset + Apply & Refresh) always accessible without scrolling
 */
public final class MainActivity extends Activity {

    private static final String PKG_DRESSROOM = "com.samsung.android.app.dressroom";
    private static final String PKG_SPRITE = "com.samsung.android.wallpaper.live";
    private static final String GITHUB_REPO_URL = "https://github.com/supremehui/WeatherUnlock-S25U";
    private static final String GITHUB_LATEST_API = "https://api.github.com/repos/supremehui/WeatherUnlock-S25U/releases/latest";

    private SharedPreferences prefs;
    private boolean worldReadableOk = false;
    private boolean isDark = false;
    private Button btnAbout;
    private String latestRemoteTag = null;
    private String latestRemoteNotes = null;
    private String latestDownloadUrl = null;

    // Theme palette
    private int cBg, cCard, cTextPrimary, cTextSecondary, cAccent, cAccentBg, cResetBg, cResetText, cBarBg, cDivider;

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
        int nightFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDark = (nightFlags == Configuration.UI_MODE_NIGHT_YES);
        setTheme(isDark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(savedInstanceState);
        initPalette();
        prefs = openPrefs();
        buildUi();
        checkGithubUpdate(true);
    }

    private void initPalette() {
        if (isDark) {
            cBg = Color.parseColor("#0B0F1A");
            cCard = Color.parseColor("#161D2F");
            cTextPrimary = Color.parseColor("#F3F4F6");
            cTextSecondary = Color.parseColor("#9CA3AF");
            cAccent = Color.parseColor("#60A5FA");
            cAccentBg = Color.parseColor("#2563EB");
            cResetBg = Color.parseColor("#243047");
            cResetText = Color.parseColor("#E5E7EB");
            cBarBg = Color.parseColor("#111726");
            cDivider = Color.parseColor("#253047");
        } else {
            cBg = Color.parseColor("#F3F5F9");
            cCard = Color.parseColor("#FFFFFF");
            cTextPrimary = Color.parseColor("#111827");
            cTextSecondary = Color.parseColor("#6B7280");
            cAccent = Color.parseColor("#2563EB");
            cAccentBg = Color.parseColor("#2563EB");
            cResetBg = Color.parseColor("#E5E7EB");
            cResetText = Color.parseColor("#1F2937");
            cBarBg = Color.parseColor("#FFFFFF");
            cDivider = Color.parseColor("#E5E7EB");
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String getSystemProp(String key, String def) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            String v = (String) get.invoke(null, key, def);
            return (v == null || v.isEmpty()) ? def : v;
        } catch (Throwable t) {
            return def;
        }
    }

    private String getPkgVersion(String pkg) {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(pkg, 0);
            return pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (PackageManager.NameNotFoundException e) {
            return "未安装";
        } catch (Throwable t) {
            return "未知";
        }
    }

    private String formatOneUiVersion() {
        String raw = getSystemProp("ro.build.version.oneui", "");
        if (raw.isEmpty()) return "未知";
        try {
            int v = Integer.parseInt(raw);
            int major = v / 10000;
            int minor = (v % 10000) / 100;
            return "One UI " + major + "." + minor + " (" + raw + ")";
        } catch (Throwable t) {
            return raw;
        }
    }

    private String buildDiagReport() {
        String model = Build.MODEL;
        String oneUi = formatOneUiVersion();
        String csc = getSystemProp("ro.csc.sales_code", "unknown");
        String androidVer = Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
        String dressVer = getPkgVersion(PKG_DRESSROOM);
        String spriteVer = getPkgVersion(PKG_SPRITE);
        int mode = prefs.getInt(WeatherPrefs.KEY_FORCE_MODE, WeatherPrefs.MODE_REAL);
        int time = prefs.getInt(WeatherPrefs.KEY_FORCE_TIME, WeatherPrefs.TIME_AUTO);
        return "=== WeatherUnlock v3.4 诊断报告 ===\n"
                + "LSPosed 跨进程配置: " + (worldReadableOk ? "已激活" : "未激活") + "\n"
                + "机型: " + model + " | CSC: " + csc + "\n"
                + "系统: " + oneUi + " | Android " + androidVer + "\n"
                + "DressRoom: " + dressVer + "\n"
                + "SpriteWallpaper: " + spriteVer + "\n"
                + "当前设置: weatherMode=" + mode + ", timeMode=" + time
                + ", hideWm=" + prefs.getBoolean(WeatherPrefs.KEY_HIDE_WATERMARK, WeatherPrefs.DEF_HIDE_WATERMARK);
    }

    private void buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(cBg);
        outer.setFitsSystemWindows(true);

        // Scrollable content area (weight = 1)
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(scroll);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(20));
        scroll.addView(root);

        // Header row: Title on left + About button on top-right
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("WeatherUnlock v3.4");
        title.setTextSize(23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(cTextPrimary);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        headerRow.addView(title);

        btnAbout = makeButton("关于", cResetBg, cResetText);
        btnAbout.setTextSize(13);
        btnAbout.setTypeface(Typeface.DEFAULT_BOLD);
        btnAbout.setPadding(dp(14), 0, dp(14), 0);
        btnAbout.setMinWidth(0);
        btnAbout.setMinimumWidth(0);
        btnAbout.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)));
        btnAbout.setOnClickListener(v -> showAboutDialog());
        headerRow.addView(btnAbout);

        root.addView(headerRow);

        TextView sub = new TextView(this);
        sub.setText("通用自动适配版 · One UI 8 / 8.5 / 9 全气候实景引擎");
        sub.setTextSize(13);
        sub.setTextColor(cTextSecondary);
        sub.setPadding(0, dp(3), 0, dp(14));
        root.addView(sub);

        // Card 0: Diagnostics & Status Card
        LinearLayout cardDiag = makeCard(root, "运行状态与环境诊断");
        TextView tvStatus = new TextView(this);
        tvStatus.setText(worldReadableOk
                ? "✅ LSPosed 跨进程配置已激活（DEX 自动特征扫描已就绪）"
                : "⚠️ 未在 LSPosed 中启用本模块，请启用并勾选 DressRoom 与 SpriteWallpaper 后重开本页");
        tvStatus.setTextSize(13);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setTextColor(worldReadableOk ? Color.parseColor("#10B981") : Color.parseColor("#F59E0B"));
        tvStatus.setPadding(0, 0, 0, dp(8));
        cardDiag.addView(tvStatus);

        TextView tvEnv = new TextView(this);
        String envSummary = String.format(Locale.US,
                "机型：%s (%s) · %s\nDressRoom：%s\nSpriteWallpaper：%s",
                Build.MODEL,
                getSystemProp("ro.csc.sales_code", "?"),
                formatOneUiVersion(),
                getPkgVersion(PKG_DRESSROOM),
                getPkgVersion(PKG_SPRITE));
        tvEnv.setText(envSummary);
        tvEnv.setTextSize(12);
        tvEnv.setTextColor(cTextSecondary);
        tvEnv.setLineSpacing(dp(3), 1f);
        tvEnv.setPadding(0, 0, 0, dp(10));
        cardDiag.addView(tvEnv);

        Button btnCopyDiag = makeButton("一键复制诊断报告（反馈排查用）", cResetBg, cResetText);
        btnCopyDiag.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40)));
        btnCopyDiag.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("WeatherUnlockDiag", buildDiagReport()));
                Toast.makeText(this, "诊断报告已复制到剪贴板", Toast.LENGTH_SHORT).show();
            }
        });
        cardDiag.addView(btnCopyDiag);

        // Card 1: 2D Weather x Time Mode + Global Toggles
        LinearLayout cardMode = makeCard(root, "场景模式与全局开关");
        TextView modeHint = new TextView(this);
        modeHint.setText("日常保持两项均为第 1 项，将根据三星天气与当地日出/日落全自动切换。");
        modeHint.setTextSize(12);
        modeHint.setTextColor(cTextSecondary);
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
        addFieldLabel(cardMode, "维度 1：天气类型");
        addSpinner(cardMode, modeLabels, WeatherPrefs.KEY_FORCE_MODE, WeatherPrefs.MODE_REAL);

        addFieldLabel(cardMode, "维度 2：昼夜时段（可与任意天气自由组合）");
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
        addCheckBox(cardMode, "亮屏每 30 分钟顺带静默刷新三星天气（零后台唤醒，自动同步实况）",
                WeatherPrefs.KEY_AUTO_REFRESH_WEATHER, WeatherPrefs.DEF_AUTO_REFRESH_WEATHER);

        // Card 2: Sun / Moon / Night
        LinearLayout cardMoon = makeCard(root, "太阳 / 月亮 / 夜晚暗化滤镜参数");

        // Secondary page entry: Celestial Arc + Subject/Ridge Occlusion + Chinese Lunar Phase
        boolean arcOn = prefs.getBoolean(WeatherPrefs.KEY_ARC_ENABLED, WeatherPrefs.DEF_ARC_ENABLED);
        int occMode = prefs.getInt(WeatherPrefs.KEY_OCCLUSION_MODE, WeatherPrefs.DEF_OCCLUSION_MODE);
        boolean hasRidge = !prefs.getString(WeatherPrefs.KEY_RIDGE_CURVE, "").isEmpty();
        TextView tvArcSummary = new TextView(this);
        String occTxt = occMode == WeatherPrefs.OCCLUSION_OFF ? "遮挡已关闭"
                : (hasRidge ? "已启用手绘山脊遮挡" : (occMode == WeatherPrefs.OCCLUSION_AUTO_HYBRID ? "自动天空+前景遮挡" : "基准地平线遮挡"));
        tvArcSummary.setText((arcOn ? "弧线移动已开启" : "固定右上角")
                + " · " + occTxt + "\n" + LunarCalendarHelper.getTodayLunarSummary());
        tvArcSummary.setTextSize(12);
        tvArcSummary.setTextColor(cTextSecondary);
        tvArcSummary.setLineSpacing(dp(3), 1f);
        tvArcSummary.setPadding(0, 0, 0, dp(8));
        cardMoon.addView(tvArcSummary);

        Button btnOpenArc = makeButton("☀️🌙 太阳/月亮弧线 · 主体遮挡 · 农历月相（二级设置）", cAccentBg, Color.WHITE);
        LinearLayout.LayoutParams arcBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
        arcBtnLp.bottomMargin = dp(10);
        btnOpenArc.setLayoutParams(arcBtnLp);
        btnOpenArc.setOnClickListener(v -> startActivity(new Intent(this, CelestialArcActivity.class)));
        cardMoon.addView(btnOpenArc);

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

        // Card 4: Rain
        LinearLayout cardRain = makeCard(root, "下雨 / 雷阵雨特效参数（自动同步小/中/大雨）");
        addFieldLabel(cardRain, "雨滴样式（室内玻璃雨滴 / 室外下落雨滴）");
        addSpinner(cardRain, new String[]{
                "跟随系统自动判断（默认）",
                "始终使用：室外下落雨滴",
                "始终使用：玻璃窗滑落雨滴"
        }, WeatherPrefs.KEY_RAIN_GLASS_MODE, WeatherPrefs.RAIN_GLASS_AUTO);

        addFieldLabel(cardRain, "玻璃滑落水珠大小档位");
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

        // Persistent Floating Bottom Action Bar
        View divider = new View(this);
        divider.setBackgroundColor(cDivider);
        divider.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        outer.addView(divider);

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(cBarBg);
        bottomBar.setPadding(dp(16), dp(10), dp(16), dp(12));
        outer.addView(bottomBar);

        Button btnReset = makeButton("恢复默认", cResetBg, cResetText);
        LinearLayout.LayoutParams lpReset = new LinearLayout.LayoutParams(0, dp(46), 1f);
        lpReset.setMargins(0, 0, dp(10), 0);
        btnReset.setLayoutParams(lpReset);
        btnReset.setOnClickListener(v -> {
            prefs.edit().clear().commit();
            Toast.makeText(this, "已恢复默认参数", Toast.LENGTH_SHORT).show();
            buildUi();
        });
        bottomBar.addView(btnReset);

        Button btnApply = makeButton("应用并刷新壁纸", cAccentBg, Color.WHITE);
        LinearLayout.LayoutParams lpApply = new LinearLayout.LayoutParams(0, dp(46), 1.8f);
        btnApply.setLayoutParams(lpApply);
        btnApply.setOnClickListener(v -> refreshWallpaper());
        bottomBar.addView(btnApply);

        setContentView(outer);
    }

    private void addFieldLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(cTextPrimary);
        tv.setPadding(0, dp(2), 0, dp(4));
        parent.addView(tv);
    }

    private void addCheckBox(LinearLayout parent, String label, final String key, boolean defVal) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextSize(13);
        cb.setTextColor(cTextPrimary);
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
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(cTextPrimary);
                }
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
        bg.setColor(cCard);
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(lp);

        TextView header = new TextView(this);
        header.setText(headerText);
        header.setTextSize(15);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(cTextPrimary);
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
        tvLabel.setTextColor(cTextSecondary);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvLabel);

        float curVal = prefs.getFloat(key, defVal);
        final TextView tvVal = new TextView(this);
        tvVal.setText(String.format(Locale.US, "%.2f%s", curVal, suffix));
        tvVal.setTextSize(13);
        tvVal.setTypeface(Typeface.MONOSPACE);
        tvVal.setTextColor(cAccent);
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

    private Button makeButton(String text, int bgColor, int textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(14);
        btn.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        return btn;
    }

    private void refreshWallpaper() {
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

    // ==================== About Dialog & Auto GitHub Update Checker ====================

    private String getCurrentVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return (pi.versionName != null) ? pi.versionName : "3.4-Universal";
        } catch (Throwable t) {
            return "3.4-Universal";
        }
    }

    private void showAboutDialog() {
        String curVer = getCurrentVersionName();
        StringBuilder msg = new StringBuilder();
        msg.append("当前版本：v").append(curVer).append("\n");
        msg.append("开源协议：MIT 免费开源\n");
        msg.append("适配系统：One UI 8.5 (Android 16) / One UI 9.0 (Android 17)\n");
        msg.append("项目主页：").append(GITHUB_REPO_URL).append("\n\n");
        if (latestRemoteTag != null && compareVersions(latestRemoteTag, curVer) > 0) {
            msg.append("🔔 检测到新版本：").append(latestRemoteTag);
        } else {
            msg.append("支持纯 LSPosed 零分区写入解锁、自定义日月弧线、山脊磁力吸附遮挡与真实中国农历月相。");
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("关于 WeatherUnlock")
                .setMessage(msg.toString())
                .setNegativeButton("关闭", null)
                .setNeutralButton("GitHub 主页", (d, w) -> openUrl(GITHUB_REPO_URL));

        if (latestRemoteTag != null && compareVersions(latestRemoteTag, curVer) > 0) {
            builder.setPositiveButton("下载 " + latestRemoteTag, (d, w) ->
                    showUpdateAvailableDialog(latestRemoteTag, latestRemoteNotes, latestDownloadUrl));
        } else {
            builder.setPositiveButton("检查更新", (d, w) -> {
                Toast.makeText(this, "正在连接 GitHub 检查更新...", Toast.LENGTH_SHORT).show();
                checkGithubUpdate(false);
            });
        }
        builder.show();
    }

    private void checkGithubUpdate(final boolean silent) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(GITHUB_LATEST_API);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "WeatherUnlock-Android");

                if (conn.getResponseCode() != 200) {
                    if (!silent) {
                        runOnUiThread(() -> Toast.makeText(MainActivity.this,
                                "检查更新失败 (HTTP)，请检查网络或访问 GitHub", Toast.LENGTH_SHORT).show());
                    }
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }

                JSONObject json = new JSONObject(sb.toString());
                final String tag = json.optString("tag_name", "").trim();
                final String body = json.optString("body", "").trim();
                final String htmlUrl = json.optString("html_url", GITHUB_REPO_URL + "/releases");
                String apkUrl = htmlUrl;
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset != null) {
                            String name = asset.optString("name", "");
                            String dl = asset.optString("browser_download_url", "");
                            if (name.endsWith(".apk") && !dl.isEmpty()) {
                                apkUrl = dl;
                                break;
                            }
                        }
                    }
                }
                final String finalDownloadUrl = apkUrl;
                final String curVer = getCurrentVersionName();

                if (tag.isEmpty()) return;
                latestRemoteTag = tag;
                latestRemoteNotes = body;
                latestDownloadUrl = finalDownloadUrl;

                final boolean hasNew = compareVersions(tag, curVer) > 0;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (hasNew) {
                        if (btnAbout != null) {
                            btnAbout.setText("关于 · 有更新");
                            GradientDrawable bg = new GradientDrawable();
                            bg.setColor(cAccentBg);
                            bg.setCornerRadius(dp(12));
                            btnAbout.setBackground(bg);
                            btnAbout.setTextColor(Color.WHITE);
                        }
                        showUpdateAvailableDialog(tag, body, finalDownloadUrl);
                    } else if (!silent) {
                        Toast.makeText(MainActivity.this,
                                "当前已是最新版本 (v" + curVer + ")", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Throwable t) {
                if (!silent) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this,
                            "检查更新失败，请检查网络连接", Toast.LENGTH_SHORT).show());
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void showUpdateAvailableDialog(String tag, String notes, final String downloadUrl) {
        String cleanNotes = (notes == null || notes.isEmpty())
                ? "请前往 GitHub Release 页面查看详细更新日志并下载新版 APK。"
                : (notes.length() > 500 ? notes.substring(0, 500) + "..." : notes);
        new AlertDialog.Builder(this)
                .setTitle("发现新版本 " + tag)
                .setMessage(cleanNotes)
                .setNegativeButton("稍后再说", null)
                .setNeutralButton("发布页", (d, w) -> openUrl(GITHUB_REPO_URL + "/releases"))
                .setPositiveButton("直接下载 APK", (d, w) -> openUrl(downloadUrl))
                .show();
    }

    private void openUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开浏览器：" + url, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Compare version strings such as "V3.3" vs "3.2-Universal".
     * Returns >0 if remote is newer, 0 if equal, <0 if older.
     */
    private static int compareVersions(String remote, String local) {
        int[] r = parseVersionNums(remote);
        int[] l = parseVersionNums(local);
        int len = Math.max(r.length, l.length);
        for (int i = 0; i < len; i++) {
            int rv = (i < r.length) ? r[i] : 0;
            int lv = (i < l.length) ? l[i] : 0;
            if (rv != lv) return Integer.compare(rv, lv);
        }
        return 0;
    }

    private static int[] parseVersionNums(String v) {
        if (v == null) return new int[]{0};
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash > 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String digits = parts[i].replaceAll("[^0-9]", "");
            try {
                out[i] = digits.isEmpty() ? 0 : Integer.parseInt(digits);
            } catch (Throwable t) {
                out[i] = 0;
            }
        }
        return out;
    }
}
