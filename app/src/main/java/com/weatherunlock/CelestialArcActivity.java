package com.weatherunlock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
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

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

/**
 * WeatherUnlock v3.2 Secondary Settings Page:
 * Interactive 9:20 lock-screen preview canvas for:
 * 1. Dragging Sun / Moon Quadratic Bezier arc control points
 * 2. Hand-drawing custom mountain/building ridge occlusion curves
 * 3. Configuring auto sky/subject occlusion & Chinese Lunar calendar moon phases
 */
public final class CelestialArcActivity extends Activity {

    private static final int REQ_PICK_BG = 9001;
    private static final String BG_CACHE_FILE = "arc_preview_bg.jpg";

    private static final int EDIT_SUN_ARC = 0;
    private static final int EDIT_MOON_ARC = 1;
    private static final int EDIT_RIDGE = 2;

    private SharedPreferences prefs;
    private boolean isDark = false;
    private int cBg, cCard, cTextPrimary, cTextSecondary, cAccent, cAccentBg, cResetBg, cResetText, cBarBg, cDivider;

    // Live editable state
    private int editMode = EDIT_SUN_ARC;
    private boolean arcEnabled;
    private boolean moonSeparateArc;
    private float sunSx, sunSy, sunPx, sunPy, sunEx, sunEy;
    private float moonSx, moonSy, moonPx, moonPy, moonEx, moonEy;
    private float celestialScale;
    private int occlusionMode;
    private float horizonY;
    private float autoSkySens;
    private float[] ridgeCurve; // null or length 24
    private float[] ridgeUndoSnapshot; // snapshot before last stroke
    private boolean lunarAuto;
    private int lunarManualDay;
    private boolean lockPreviewProgress;
    private float previewProgress;

    private Bitmap previewBg;
    private ArcPreviewView previewView;
    private Button btnModeSun, btnModeMoon, btnModeRidge;
    private TextView tvModeHint, tvTimePreviewVal, tvLunarPreviewVal;
    private CheckBox cbMoonSeparate;

    @SuppressWarnings("deprecation")
    private SharedPreferences openPrefs() {
        try {
            return getSharedPreferences(WeatherPrefs.PREF_NAME, Context.MODE_WORLD_READABLE);
        } catch (SecurityException e) {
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
        loadStateFromPrefs();
        loadCachedBg();
        buildUi();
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

    private void loadStateFromPrefs() {
        arcEnabled = prefs.getBoolean(WeatherPrefs.KEY_ARC_ENABLED, WeatherPrefs.DEF_ARC_ENABLED);
        moonSeparateArc = prefs.getBoolean(WeatherPrefs.KEY_MOON_SEPARATE_ARC, WeatherPrefs.DEF_MOON_SEPARATE_ARC);
        sunSx = prefs.getFloat(WeatherPrefs.KEY_SUN_START_X, WeatherPrefs.DEF_ARC_START_X);
        sunSy = prefs.getFloat(WeatherPrefs.KEY_SUN_START_Y, WeatherPrefs.DEF_ARC_START_Y);
        sunPx = prefs.getFloat(WeatherPrefs.KEY_SUN_PEAK_X, WeatherPrefs.DEF_ARC_PEAK_X);
        sunPy = prefs.getFloat(WeatherPrefs.KEY_SUN_PEAK_Y, WeatherPrefs.DEF_ARC_PEAK_Y);
        sunEx = prefs.getFloat(WeatherPrefs.KEY_SUN_END_X, WeatherPrefs.DEF_ARC_END_X);
        sunEy = prefs.getFloat(WeatherPrefs.KEY_SUN_END_Y, WeatherPrefs.DEF_ARC_END_Y);

        moonSx = prefs.getFloat(WeatherPrefs.KEY_MOON_START_X, sunSx);
        moonSy = prefs.getFloat(WeatherPrefs.KEY_MOON_START_Y, sunSy);
        moonPx = prefs.getFloat(WeatherPrefs.KEY_MOON_PEAK_X, sunPx);
        moonPy = prefs.getFloat(WeatherPrefs.KEY_MOON_PEAK_Y, sunPy);
        moonEx = prefs.getFloat(WeatherPrefs.KEY_MOON_END_X, sunEx);
        moonEy = prefs.getFloat(WeatherPrefs.KEY_MOON_END_Y, sunEy);

        celestialScale = prefs.getFloat(WeatherPrefs.KEY_CELESTIAL_SCALE, WeatherPrefs.DEF_CELESTIAL_SCALE);
        occlusionMode = prefs.getInt(WeatherPrefs.KEY_OCCLUSION_MODE, WeatherPrefs.DEF_OCCLUSION_MODE);
        horizonY = prefs.getFloat(WeatherPrefs.KEY_HORIZON_Y, WeatherPrefs.DEF_HORIZON_Y);
        autoSkySens = prefs.getFloat(WeatherPrefs.KEY_AUTO_SKY_SENS, WeatherPrefs.DEF_AUTO_SKY_SENS);
        ridgeCurve = WeatherPrefs.parseRidgeCurve(prefs.getString(WeatherPrefs.KEY_RIDGE_CURVE, ""));

        lunarAuto = prefs.getBoolean(WeatherPrefs.KEY_LUNAR_AUTO, WeatherPrefs.DEF_LUNAR_AUTO);
        lunarManualDay = prefs.getInt(WeatherPrefs.KEY_LUNAR_MANUAL_DAY, WeatherPrefs.DEF_LUNAR_MANUAL_DAY);
        lockPreviewProgress = prefs.getBoolean(WeatherPrefs.KEY_LOCK_PREVIEW_PROGRESS, WeatherPrefs.DEF_LOCK_PREVIEW_PROGRESS);
        previewProgress = prefs.getFloat(WeatherPrefs.KEY_PREVIEW_PROGRESS, WeatherPrefs.DEF_PREVIEW_PROGRESS);
    }

    private void saveAllToPrefs() {
        prefs.edit()
                .putBoolean(WeatherPrefs.KEY_ARC_ENABLED, arcEnabled)
                .putBoolean(WeatherPrefs.KEY_MOON_SEPARATE_ARC, moonSeparateArc)
                .putFloat(WeatherPrefs.KEY_SUN_START_X, sunSx)
                .putFloat(WeatherPrefs.KEY_SUN_START_Y, sunSy)
                .putFloat(WeatherPrefs.KEY_SUN_PEAK_X, sunPx)
                .putFloat(WeatherPrefs.KEY_SUN_PEAK_Y, sunPy)
                .putFloat(WeatherPrefs.KEY_SUN_END_X, sunEx)
                .putFloat(WeatherPrefs.KEY_SUN_END_Y, sunEy)
                .putFloat(WeatherPrefs.KEY_MOON_START_X, moonSx)
                .putFloat(WeatherPrefs.KEY_MOON_START_Y, moonSy)
                .putFloat(WeatherPrefs.KEY_MOON_PEAK_X, moonPx)
                .putFloat(WeatherPrefs.KEY_MOON_PEAK_Y, moonPy)
                .putFloat(WeatherPrefs.KEY_MOON_END_X, moonEx)
                .putFloat(WeatherPrefs.KEY_MOON_END_Y, moonEy)
                .putFloat(WeatherPrefs.KEY_CELESTIAL_SCALE, celestialScale)
                .putInt(WeatherPrefs.KEY_OCCLUSION_MODE, occlusionMode)
                .putFloat(WeatherPrefs.KEY_HORIZON_Y, horizonY)
                .putFloat(WeatherPrefs.KEY_AUTO_SKY_SENS, autoSkySens)
                .putString(WeatherPrefs.KEY_RIDGE_CURVE, WeatherPrefs.encodeRidgeCurve(ridgeCurve))
                .putBoolean(WeatherPrefs.KEY_LUNAR_AUTO, lunarAuto)
                .putInt(WeatherPrefs.KEY_LUNAR_MANUAL_DAY, lunarManualDay)
                .putBoolean(WeatherPrefs.KEY_LOCK_PREVIEW_PROGRESS, lockPreviewProgress)
                .putFloat(WeatherPrefs.KEY_PREVIEW_PROGRESS, previewProgress)
                .commit();
    }

    private void loadCachedBg() {
        try {
            File f = new File(getFilesDir(), BG_CACHE_FILE);
            if (f.exists()) {
                previewBg = BitmapFactory.decodeFile(f.getAbsolutePath());
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_BG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                if (bmp != null) {
                    int maxDim = 960;
                    if (bmp.getWidth() > maxDim || bmp.getHeight() > maxDim) {
                        float scale = Math.min((float) maxDim / bmp.getWidth(), (float) maxDim / bmp.getHeight());
                        Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                                Math.max(1, Math.round(bmp.getWidth() * scale)),
                                Math.max(1, Math.round(bmp.getHeight() * scale)), true);
                        bmp.recycle();
                        bmp = scaled;
                    }
                    try (FileOutputStream fos = new FileOutputStream(new File(getFilesDir(), BG_CACHE_FILE))) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 86, fos);
                    }
                    if (previewBg != null && !previewBg.isRecycled()) previewBg.recycle();
                    previewBg = bmp;
                    if (previewView != null) previewView.invalidate();
                    Toast.makeText(this, "已加载参考壁纸，可拖动弧线或手绘山脊遮挡线", Toast.LENGTH_SHORT).show();
                }
            } catch (Throwable t) {
                Toast.makeText(this, "加载图片失败：" + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(cBg);
        outer.setFitsSystemWindows(true);

        // Top bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), dp(12), dp(16), dp(10));
        Button btnBack = makeSmallButton("← 返回", cResetBg, cResetText);
        btnBack.setOnClickListener(v -> finish());
        topBar.addView(btnBack);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("天体轨迹 · 遮挡 · 农历月相");
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(cTextPrimary);
        tvTitle.setPadding(dp(12), 0, 0, 0);
        topBar.addView(tvTitle);
        outer.addView(topBar);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(scroll);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(20));
        scroll.addView(root);

        // Card 1: Interactive 9:20 Preview Canvas
        LinearLayout cardCanvas = makeCard(root, "交互预览画板（9:20 锁屏比例）");

        // Mode switcher pills
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, 0, 0, dp(10));
        btnModeSun = makeModePill("☀️ 太阳弧线", EDIT_SUN_ARC);
        btnModeMoon = makeModePill("🌙 月亮弧线", EDIT_MOON_ARC);
        btnModeRidge = makeModePill("⛰️ 手绘山脊", EDIT_RIDGE);
        modeRow.addView(btnModeSun, pillLp(0, 4));
        modeRow.addView(btnModeMoon, pillLp(4, 4));
        modeRow.addView(btnModeRidge, pillLp(4, 0));
        cardCanvas.addView(modeRow);

        tvModeHint = new TextView(this);
        tvModeHint.setTextSize(12);
        tvModeHint.setTextColor(cTextSecondary);
        tvModeHint.setPadding(0, 0, 0, dp(8));
        cardCanvas.addView(tvModeHint);
        updateModePillStyles();

        // Larger centered preview canvas matching the device's EXACT real screen aspect ratio (1:1 lock-screen mapping!)
        previewView = new ArcPreviewView(this);
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        float realRatio = (dm.widthPixels > 0 && dm.heightPixels > 0)
                ? ((float) dm.heightPixels / (float) dm.widthPixels)
                : (19.5f / 9f);
        int canvasW = Math.min(dp(310), Math.round(dm.widthPixels * 0.82f));
        int canvasH = Math.round(canvasW * realRatio);
        LinearLayout.LayoutParams canvasLp = new LinearLayout.LayoutParams(canvasW, canvasH);
        canvasLp.gravity = Gravity.CENTER_HORIZONTAL;
        canvasLp.bottomMargin = dp(10);
        cardCanvas.addView(previewView, canvasLp);

        // Row 1: Reference wallpaper tools
        LinearLayout toolRow1 = new LinearLayout(this);
        toolRow1.setOrientation(LinearLayout.HORIZONTAL);
        toolRow1.setPadding(0, 0, 0, dp(6));
        Button btnPickBg = makeSmallButton("🖼️ 选择壁纸底图", cResetBg, cResetText);
        btnPickBg.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_BG);
        });
        Button btnAutoRidge = makeSmallButton("🧲 吸附优化山脊", cResetBg, cResetText);
        btnAutoRidge.setOnClickListener(v -> {
            if (previewBg == null || previewBg.isRecycled()) {
                Toast.makeText(this, "请先点左侧「选择壁纸底图」加载你的壁纸", Toast.LENGTH_SHORT).show();
                return;
            }
            ridgeUndoSnapshot = (ridgeCurve != null) ? ridgeCurve.clone() : null;
            if (ridgeCurve != null) {
                // Guided Magnetic Snap: refine around the user's rough hand-drawn ridge!
                ridgeCurve = WeatherPrefs.refineRidgeAroundGuide(previewBg, ridgeCurve);
                Toast.makeText(this, "已沿你的手绘草图智能吸附贴合山脊边缘！不满意可点撤销", Toast.LENGTH_SHORT).show();
            } else {
                // No rough sketch yet -> full auto-detect as starting line
                ridgeCurve = WeatherPrefs.detectSmoothRidgeFromBitmap(previewBg, horizonY, autoSkySens);
                Toast.makeText(this, "已自动生成初始山脊；建议先大致手绘一遍再点「吸附优化」更精准", Toast.LENGTH_LONG).show();
            }
            editMode = EDIT_RIDGE;
            updateModePillStyles();
            previewView.invalidate();
        });
        toolRow1.addView(btnPickBg, pillLp(0, 4));
        toolRow1.addView(btnAutoRidge, pillLp(4, 0));
        cardCanvas.addView(toolRow1);

        // Row 2: Ridge editing tools (Undo / Smooth / Clear Ridge / Clear Bg)
        LinearLayout toolRow2 = new LinearLayout(this);
        toolRow2.setOrientation(LinearLayout.HORIZONTAL);
        Button btnUndo = makeSmallButton("↩️ 撤销", cResetBg, cResetText);
        btnUndo.setOnClickListener(v -> {
            if (ridgeUndoSnapshot != null) {
                ridgeCurve = ridgeUndoSnapshot.clone();
                ridgeUndoSnapshot = null;
                previewView.invalidate();
                Toast.makeText(this, "已撤销上一步山脊修改", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "没有可撤销的步骤", Toast.LENGTH_SHORT).show();
            }
        });
        Button btnSmooth = makeSmallButton("〰️ 平滑", cResetBg, cResetText);
        btnSmooth.setOnClickListener(v -> {
            if (ridgeCurve != null) {
                ridgeUndoSnapshot = ridgeCurve.clone();
                ridgeCurve = WeatherPrefs.smoothRidge(ridgeCurve, 2);
                previewView.invalidate();
            }
        });
        Button btnClearRidge = makeSmallButton("清空山脊", cResetBg, cResetText);
        btnClearRidge.setOnClickListener(v -> {
            ridgeUndoSnapshot = (ridgeCurve != null) ? ridgeCurve.clone() : null;
            ridgeCurve = null;
            previewView.invalidate();
            Toast.makeText(this, "已清空手绘山脊", Toast.LENGTH_SHORT).show();
        });
        Button btnClearBg = makeSmallButton("清除底图", cResetBg, cResetText);
        btnClearBg.setOnClickListener(v -> {
            File f = new File(getFilesDir(), BG_CACHE_FILE);
            if (f.exists()) f.delete();
            if (previewBg != null && !previewBg.isRecycled()) previewBg.recycle();
            previewBg = null;
            previewView.invalidate();
        });
        toolRow2.addView(btnUndo, pillLp(0, 3));
        toolRow2.addView(btnSmooth, pillLp(3, 3));
        toolRow2.addView(btnClearRidge, pillLp(3, 3));
        toolRow2.addView(btnClearBg, pillLp(3, 0));
        cardCanvas.addView(toolRow2);

        // Time preview slider
        LinearLayout timeHeader = new LinearLayout(this);
        timeHeader.setOrientation(LinearLayout.HORIZONTAL);
        timeHeader.setPadding(0, dp(12), 0, dp(2));
        TextView tvTimeLbl = new TextView(this);
        tvTimeLbl.setText("时间预览进度（拖动看半日出/半日落）");
        tvTimeLbl.setTextSize(13);
        tvTimeLbl.setTextColor(cTextPrimary);
        tvTimeLbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        timeHeader.addView(tvTimeLbl);

        tvTimePreviewVal = new TextView(this);
        tvTimePreviewVal.setTextSize(13);
        tvTimePreviewVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvTimePreviewVal.setTextColor(cAccent);
        timeHeader.addView(tvTimePreviewVal);
        cardCanvas.addView(timeHeader);

        SeekBar sbTime = new SeekBar(this);
        sbTime.setMax(100);
        sbTime.setProgress(Math.round(previewProgress * 100f));
        updateTimePreviewLabel();
        sbTime.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                previewProgress = progress / 100f;
                updateTimePreviewLabel();
                previewView.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        cardCanvas.addView(sbTime);

        CheckBox cbLockPreview = makeCheckBox("锁定上述预览进度到锁屏（方便直接测试日出/日落半遮挡）", lockPreviewProgress);
        cbLockPreview.setOnCheckedChangeListener((b, checked) -> lockPreviewProgress = checked);
        cardCanvas.addView(cbLockPreview);

        // Card 2: Arc & Size Options
        LinearLayout cardArc = makeCard(root, "轨迹与天体参数");
        CheckBox cbArc = makeCheckBox("启用太阳/月亮沿弧线按时间自动移动", arcEnabled);
        cbArc.setOnCheckedChangeListener((b, checked) -> {
            arcEnabled = checked;
            previewView.invalidate();
        });
        cardArc.addView(cbArc);

        cbMoonSeparate = makeCheckBox("月亮使用独立弧线（关闭时与太阳共用）", moonSeparateArc);
        cbMoonSeparate.setOnCheckedChangeListener((b, checked) -> {
            moonSeparateArc = checked;
            previewView.invalidate();
        });
        cardArc.addView(cbMoonSeparate);

        addFloatSlider(cardArc, "太阳 / 月亮尺寸大小", 0.60f, 1.60f, celestialScale, "%d%%", 100f, val -> {
            celestialScale = val;
            previewView.invalidate();
        });

        // Card 3: Subject & Mountain Ridge Occlusion
        LinearLayout cardOcc = makeCard(root, "主体与山脊遮挡设置");
        Spinner spOcc = new Spinner(this);
        String[] occLabels = new String[] {
                "自动混合识别（推荐：前景抠图 + 自动天空山脊 + 手绘优先）",
                "仅手动遮挡（系统前景抠图 + 手绘山脊/基准地平线）",
                "关闭主体/山脊遮挡"
        };
        ArrayAdapter<String> occAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, occLabels);
        occAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spOcc.setAdapter(occAdapter);
        spOcc.setSelection(Math.max(0, Math.min(2, occlusionMode)));
        spOcc.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                occlusionMode = pos;
                previewView.invalidate();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        cardOcc.addView(spOcc);

        addFloatSlider(cardOcc, "自动天空/山脊识别灵敏度", 0.10f, 1.00f, autoSkySens, "%d%%", 100f, val -> autoSkySens = val);
        addFloatSlider(cardOcc, "基准地平线高度（未手绘山脊时生效）", 0.18f, 0.80f, horizonY, "%d%%", 100f, val -> {
            horizonY = val;
            previewView.invalidate();
        });

        // Card 4: Chinese Lunar Phase
        LinearLayout cardLunar = makeCard(root, "农历月相自动演算");
        TextView tvTodayLunar = new TextView(this);
        tvTodayLunar.setText("今日真实农历：" + LunarCalendarHelper.getTodayLunarSummary());
        tvTodayLunar.setTextSize(13);
        tvTodayLunar.setTypeface(Typeface.DEFAULT_BOLD);
        tvTodayLunar.setTextColor(cAccent);
        tvTodayLunar.setPadding(0, 0, 0, dp(6));
        cardLunar.addView(tvTodayLunar);

        CheckBox cbLunarAuto = makeCheckBox("自动按系统真实农历渲染月相（初一新月 ~ 十五满月 ~ 三十残月）", lunarAuto);
        cbLunarAuto.setOnCheckedChangeListener((b, checked) -> {
            lunarAuto = checked;
            updateLunarPreviewLabel();
            previewView.invalidate();
        });
        cardLunar.addView(cbLunarAuto);

        LinearLayout lunarRow = new LinearLayout(this);
        lunarRow.setOrientation(LinearLayout.HORIZONTAL);
        lunarRow.setPadding(0, dp(6), 0, dp(2));
        TextView tvLunarLbl = new TextView(this);
        tvLunarLbl.setText("手动指定农历日期（关闭自动时生效）");
        tvLunarLbl.setTextSize(13);
        tvLunarLbl.setTextColor(cTextPrimary);
        tvLunarLbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        lunarRow.addView(tvLunarLbl);

        tvLunarPreviewVal = new TextView(this);
        tvLunarPreviewVal.setTextSize(13);
        tvLunarPreviewVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvLunarPreviewVal.setTextColor(cAccent);
        lunarRow.addView(tvLunarPreviewVal);
        cardLunar.addView(lunarRow);

        SeekBar sbLunar = new SeekBar(this);
        sbLunar.setMax(29);
        sbLunar.setProgress(Math.max(0, Math.min(29, lunarManualDay - 1)));
        updateLunarPreviewLabel();
        sbLunar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                lunarManualDay = progress + 1;
                if (fromUser && lunarAuto) {
                    lunarAuto = false;
                    cbLunarAuto.setChecked(false);
                }
                if (fromUser && editMode == EDIT_SUN_ARC) {
                    editMode = EDIT_MOON_ARC;
                    updateModePillStyles();
                }
                updateLunarPreviewLabel();
                previewView.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        cardLunar.addView(sbLunar);

        // Persistent Bottom Action Bar
        View divider = new View(this);
        divider.setBackgroundColor(cDivider);
        outer.addView(divider, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(cBarBg);
        bottomBar.setPadding(dp(14), dp(10), dp(14), dp(12));

        Button btnReset = makeSmallButton("恢复默认", cResetBg, cResetText);
        btnReset.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
        btnReset.setOnClickListener(v -> {
            arcEnabled = WeatherPrefs.DEF_ARC_ENABLED;
            moonSeparateArc = WeatherPrefs.DEF_MOON_SEPARATE_ARC;
            sunSx = WeatherPrefs.DEF_ARC_START_X; sunSy = WeatherPrefs.DEF_ARC_START_Y;
            sunPx = WeatherPrefs.DEF_ARC_PEAK_X; sunPy = WeatherPrefs.DEF_ARC_PEAK_Y;
            sunEx = WeatherPrefs.DEF_ARC_END_X; sunEy = WeatherPrefs.DEF_ARC_END_Y;
            moonSx = sunSx; moonSy = sunSy; moonPx = sunPx; moonPy = sunPy; moonEx = sunEx; moonEy = sunEy;
            celestialScale = WeatherPrefs.DEF_CELESTIAL_SCALE;
            occlusionMode = WeatherPrefs.DEF_OCCLUSION_MODE;
            horizonY = WeatherPrefs.DEF_HORIZON_Y;
            autoSkySens = WeatherPrefs.DEF_AUTO_SKY_SENS;
            ridgeCurve = null;
            lunarAuto = WeatherPrefs.DEF_LUNAR_AUTO;
            lunarManualDay = WeatherPrefs.DEF_LUNAR_MANUAL_DAY;
            lockPreviewProgress = WeatherPrefs.DEF_LOCK_PREVIEW_PROGRESS;
            previewProgress = WeatherPrefs.DEF_PREVIEW_PROGRESS;
            saveAllToPrefs();
            Toast.makeText(this, "已恢复默认轨迹与月相设置", Toast.LENGTH_SHORT).show();
            recreate();
        });

        View gap = new View(this);
        Button btnApply = makeSmallButton("保存并刷新锁屏", cAccentBg, Color.WHITE);
        btnApply.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1.6f));
        btnApply.setOnClickListener(v -> {
            saveAllToPrefs();
            try {
                Process p = Runtime.getRuntime().exec(new String[]{
                        "su", "-c", "am force-stop com.samsung.android.wallpaper.live"
                });
                int exit = p.waitFor();
                if (exit == 0) {
                    Toast.makeText(this, "已保存并刷新动态壁纸！熄屏亮屏即可查看", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "配置已保存，请手动强行停止 SpriteWallpaper 后亮屏", Toast.LENGTH_LONG).show();
                }
            } catch (Throwable t) {
                Toast.makeText(this, "配置已保存（未获取 Root 自动刷新）", Toast.LENGTH_LONG).show();
            }
        });

        bottomBar.addView(btnReset);
        bottomBar.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
        bottomBar.addView(btnApply);
        outer.addView(bottomBar);

        setContentView(outer);
    }

    private void updateTimePreviewLabel() {
        if (tvTimePreviewVal == null) return;
        boolean isMoonMode = (editMode == EDIT_MOON_ARC);
        int baseHour = isMoonMode ? 18 : 6;
        int totalMin = Math.round(previewProgress * 12f * 60f);
        int hh = (baseHour + totalMin / 60) % 24;
        int mm = totalMin % 60;
        tvTimePreviewVal.setText(String.format(Locale.US, "%02d:%02d (%d%%)", hh, mm, Math.round(previewProgress * 100f)));
    }

    private void updateLunarPreviewLabel() {
        if (tvLunarPreviewVal == null) return;
        int d = lunarAuto ? LunarCalendarHelper.getTodayLunarDay() : lunarManualDay;
        tvLunarPreviewVal.setText(LunarCalendarHelper.getDayName(d) + " · " + LunarCalendarHelper.getPhaseName(d));
    }

    private void updateModePillStyles() {
        stylePill(btnModeSun, editMode == EDIT_SUN_ARC);
        stylePill(btnModeMoon, editMode == EDIT_MOON_ARC);
        stylePill(btnModeRidge, editMode == EDIT_RIDGE);
        if (tvModeHint != null) {
            if (editMode == EDIT_RIDGE) {
                tvModeHint.setText("⛰️ 手绘山脊：先用手指沿山峰大致描一遍，再点「🧲 吸附优化山脊」即可精准贴合山体边缘（支持撤销）");
            } else if (editMode == EDIT_MOON_ARC) {
                tvModeHint.setText("🌙 月亮弧线：拖动「月升 / 子夜 / 月落」圆点调整月亮运动轨迹");
            } else {
                tvModeHint.setText("☀️ 太阳弧线：拖动「日出 / 正午 / 日落」圆点调整太阳运动轨迹");
            }
        }
        updateTimePreviewLabel();
        if (previewView != null) previewView.invalidate();
    }

    private void stylePill(Button btn, boolean active) {
        if (btn == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(active ? cAccentBg : cResetBg);
        btn.setBackground(bg);
        btn.setTextColor(active ? Color.WHITE : cResetText);
    }

    private Button makeModePill(String label, final int targetMode) {
        Button b = makeSmallButton(label, cResetBg, cResetText);
        b.setOnClickListener(v -> {
            editMode = targetMode;
            if (targetMode == EDIT_MOON_ARC && !moonSeparateArc) {
                moonSeparateArc = true;
                if (cbMoonSeparate != null) cbMoonSeparate.setChecked(true);
            }
            updateModePillStyles();
        });
        return b;
    }

    private LinearLayout.LayoutParams pillLp(int leftDp, int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        lp.leftMargin = dp(leftDp);
        lp.rightMargin = dp(rightDp);
        return lp;
    }

    private LinearLayout makeCard(LinearLayout parent, String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cCard);
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);

        TextView tv = new TextView(this);
        tv.setText(heading);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(cTextPrimary);
        tv.setPadding(0, 0, 0, dp(8));
        card.addView(tv);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        parent.addView(card, lp);
        return card;
    }

    private CheckBox makeCheckBox(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setChecked(checked);
        cb.setTextSize(13);
        cb.setTextColor(cTextPrimary);
        cb.setPadding(dp(4), dp(4), 0, dp(4));
        return cb;
    }

    private Button makeSmallButton(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setPadding(dp(8), 0, dp(8), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(bgColor);
        b.setBackground(bg);
        return b;
    }

    private interface FloatCallback { void onChange(float value); }

    private void addFloatSlider(LinearLayout parent, String label, final float min, final float max,
                                float initial, final String fmt, final float mult, final FloatCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, dp(2));
        TextView tvL = new TextView(this);
        tvL.setText(label);
        tvL.setTextSize(13);
        tvL.setTextColor(cTextPrimary);
        tvL.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvL);

        final TextView tvV = new TextView(this);
        tvV.setTextSize(13);
        tvV.setTypeface(Typeface.DEFAULT_BOLD);
        tvV.setTextColor(cAccent);
        tvV.setText(String.format(Locale.US, fmt, Math.round(initial * mult)));
        row.addView(tvV);
        parent.addView(row);

        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(Math.max(0, Math.min(100, Math.round((initial - min) / (max - min) * 100f))));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float v = min + (max - min) * (progress / 100f);
                tvV.setText(String.format(Locale.US, fmt, Math.round(v * mult)));
                cb.onChange(v);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    // ==================== Interactive 9:20 Lock-Screen Canvas ====================

    private final class ArcPreviewView extends View {
        private final Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pArc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pHandle = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pRidgeFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pRidgeLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pCelestial = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tmpPath = new Path();
        private final RectF clipRect = new RectF();

        private int activeHandle = -1; // 0=start, 1=peak, 2=end
        private int lastRidgeBucket = -1;
        private float lastRidgeY = 0.5f;
        private boolean isDrawingRidge = false;
        private float cursorX = -1f, cursorY = -1f;

        ArcPreviewView(Context ctx) {
            super(ctx);
            pArc.setStyle(Paint.Style.STROKE);
            pArc.setStrokeWidth(dp(2));
            pArc.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(5)}, 0));

            pRidgeFill.setStyle(Paint.Style.FILL);
            pRidgeLine.setStyle(Paint.Style.STROKE);
            pRidgeLine.setStrokeWidth(dp(2));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return false;
            float nx = Math.max(0.01f, Math.min(0.99f, ev.getX() / w));
            // In ridge mode, offset target slightly ABOVE thumb (-26dp) so finger never hides the mountain edge!
            float rawY = (editMode == EDIT_RIDGE) ? (ev.getY() - dp(26)) : ev.getY();
            float ny = Math.max(0.05f, Math.min(0.88f, rawY / h));

            // Prevent parent ScrollView from stealing drag gestures inside canvas
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                getParent().requestDisallowInterceptTouchEvent(true);
                if (editMode == EDIT_RIDGE) {
                    ridgeUndoSnapshot = (ridgeCurve != null) ? ridgeCurve.clone() : null;
                    isDrawingRidge = true;
                }
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                getParent().requestDisallowInterceptTouchEvent(false);
                if (editMode == EDIT_RIDGE && isDrawingRidge && ridgeCurve != null) {
                    // Gentle 1-pass smoothing on finger lift to remove micro jitter
                    ridgeCurve = WeatherPrefs.smoothRidge(ridgeCurve, 1);
                }
                activeHandle = -1;
                lastRidgeBucket = -1;
                isDrawingRidge = false;
                invalidate();
                return true;
            }

            if (editMode == EDIT_RIDGE) {
                if (ridgeCurve == null) {
                    ridgeCurve = new float[WeatherPrefs.RIDGE_SAMPLES];
                    Arrays.fill(ridgeCurve, horizonY);
                }
                cursorX = nx * w;
                cursorY = ny * h;
                int bucket = Math.max(0, Math.min(WeatherPrefs.RIDGE_SAMPLES - 1,
                        Math.round(nx * (WeatherPrefs.RIDGE_SAMPLES - 1))));
                if (ev.getAction() == MotionEvent.ACTION_DOWN || lastRidgeBucket < 0) {
                    ridgeCurve[bucket] = ny;
                } else {
                    int lo = Math.min(lastRidgeBucket, bucket);
                    int hi = Math.max(lastRidgeBucket, bucket);
                    for (int i = lo; i <= hi; i++) {
                        float frac = (hi == lo) ? 1f : (float) (i - lastRidgeBucket) / (bucket - lastRidgeBucket);
                        ridgeCurve[i] = lastRidgeY + (ny - lastRidgeY) * frac;
                    }
                }
                lastRidgeBucket = bucket;
                lastRidgeY = ny;
                invalidate();
                return true;
            }

            // Arc handle dragging
            boolean isMoon = (editMode == EDIT_MOON_ARC);
            float sx = isMoon ? moonSx : sunSx, sy = isMoon ? moonSy : sunSy;
            float px = isMoon ? moonPx : sunPx, py = isMoon ? moonPy : sunPy;
            float ex = isMoon ? moonEx : sunEx, ey = isMoon ? moonEy : sunEy;

            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                float hitR = dp(34);
                float d0 = (float) Math.hypot(ev.getX() - sx * w, ev.getY() - sy * h);
                float d1 = (float) Math.hypot(ev.getX() - px * w, ev.getY() - py * h);
                float d2 = (float) Math.hypot(ev.getX() - ex * w, ev.getY() - ey * h);
                float best = Math.min(d0, Math.min(d1, d2));
                if (best <= hitR) {
                    activeHandle = (best == d0) ? 0 : (best == d1 ? 1 : 2);
                } else {
                    activeHandle = -1;
                }
            }

            if (activeHandle >= 0) {
                if (isMoon) {
                    if (activeHandle == 0) { moonSx = nx; moonSy = ny; }
                    else if (activeHandle == 1) { moonPx = nx; moonPy = ny; }
                    else { moonEx = nx; moonEy = ny; }
                } else {
                    if (activeHandle == 0) { sunSx = nx; sunSy = ny; }
                    else if (activeHandle == 1) { sunPx = nx; sunPy = ny; }
                    else { sunEx = nx; sunEy = ny; }
                    if (!moonSeparateArc) {
                        moonSx = sunSx; moonSy = sunSy;
                        moonPx = sunPx; moonPy = sunPy;
                        moonEx = sunEx; moonEy = sunEy;
                    }
                }
                invalidate();
                return true;
            }
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            clipRect.set(0, 0, w, h);
            tmpPath.reset();
            tmpPath.addRoundRect(clipRect, dp(22), dp(22), Path.Direction.CW);
            canvas.save();
            canvas.clipPath(tmpPath);

            // 1. Background wallpaper or default sky+mountain illustration
            boolean isMoonPreview = (editMode == EDIT_MOON_ARC);
            if (previewBg != null && !previewBg.isRecycled()) {
                float bw = previewBg.getWidth(), bh = previewBg.getHeight();
                float scale = Math.max(w / bw, h / bh);
                float dw = bw * scale, dh = bh * scale;
                float left = (w - dw) / 2f, top = (h - dh) / 2f;
                canvas.drawBitmap(previewBg, null, new RectF(left, top, left + dw, top + dh), pBg);
                if (isMoonPreview) {
                    pBg.setShader(null);
                    pBg.setColor(Color.argb(120, 8, 18, 42));
                    canvas.drawRect(0, 0, w, h, pBg);
                }
            } else {
                pBg.setShader(new LinearGradient(0, 0, 0, h,
                        isMoonPreview ? Color.parseColor("#0B1633") : Color.parseColor("#1D8FE1"),
                        isMoonPreview ? Color.parseColor("#1B2D52") : Color.parseColor("#7CC7F7"),
                        Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, pBg);
                pBg.setShader(null);
                // Default stylized snow-mountain silhouette at ~horizonY
                Path mt = new Path();
                mt.moveTo(0, h * (horizonY + 0.04f));
                mt.lineTo(w * 0.22f, h * (horizonY + 0.08f));
                mt.lineTo(w * 0.50f, h * (horizonY - 0.04f));
                mt.lineTo(w * 0.78f, h * (horizonY + 0.07f));
                mt.lineTo(w, h * (horizonY + 0.01f));
                mt.lineTo(w, h);
                mt.lineTo(0, h);
                mt.close();
                pBg.setColor(isMoonPreview ? Color.parseColor("#182538") : Color.parseColor("#3B5266"));
                canvas.drawPath(mt, pBg);
            }

            // 2. Draw active Sun or Moon at current previewProgress, CLIPPED by ridge/horizon!
            float sx = isMoonPreview ? moonSx : sunSx, sy = isMoonPreview ? moonSy : sunSy;
            float px = isMoonPreview ? moonPx : sunPx, py = isMoonPreview ? moonPy : sunPy;
            float ex = isMoonPreview ? moonEx : sunEx, ey = isMoonPreview ? moonEy : sunEy;
            float[] pos = arcEnabled
                    ? WeatherPrefs.evalArc(sx, sy, px, py, ex, ey, previewProgress)
                    : new float[] { 0.83f, 0.115f };
            float cx = pos[0] * w;
            float cy = pos[1] * h;
            float radius = w * (isMoonPreview ? 0.082f : 0.092f) * celestialScale;

            // Clip celestial disc above ridge/horizon when occlusion is enabled
            canvas.save();
            if (occlusionMode != WeatherPrefs.OCCLUSION_OFF) {
                Path skyClip = buildSkyClipPath(w, h);
                canvas.clipPath(skyClip);
            }
            if (isMoonPreview) {
                drawPreviewMoon(canvas, cx, cy, radius);
            } else {
                drawPreviewSun(canvas, cx, cy, radius);
            }
            canvas.restore();

            // 3. Draw lock-screen clock mockup ONLY when using default illustration (don't clutter user's own wallpaper)
            if (previewBg == null) {
                pText.setColor(Color.argb(175, 255, 255, 255));
                pText.setTextAlign(Paint.Align.CENTER);
                pText.setTypeface(Typeface.DEFAULT_BOLD);
                pText.setTextSize(w * 0.22f);
                canvas.drawText(isMoonPreview ? "22:30" : "17:09", w * 0.5f, h * 0.24f, pText);
            }

            // 4. Draw ridge/horizon line overlay
            if (occlusionMode != WeatherPrefs.OCCLUSION_OFF) {
                Path ridgePath = buildRidgeLinePath(w, h);
                if (editMode == EDIT_RIDGE) {
                    Path fillPath = new Path(ridgePath);
                    fillPath.lineTo(w, h);
                    fillPath.lineTo(0, h);
                    fillPath.close();
                    pRidgeFill.setColor(Color.argb(72, 239, 68, 68));
                    canvas.drawPath(fillPath, pRidgeFill);
                }
                pRidgeLine.setColor(ridgeCurve != null ? Color.parseColor("#EF4444") : Color.argb(150, 255, 255, 255));
                canvas.drawPath(ridgePath, pRidgeLine);
                // Precision offset crosshair when actively tracing ridge
                if (editMode == EDIT_RIDGE && isDrawingRidge && cursorX >= 0) {
                    pHandle.setColor(Color.WHITE);
                    canvas.drawCircle(cursorX, cursorY, dp(7), pHandle);
                    pHandle.setColor(Color.parseColor("#EF4444"));
                    canvas.drawCircle(cursorX, cursorY, dp(4), pHandle);
                }
            }

            // 5. Draw Quadratic Bezier arc & 3 draggable handles
            if (arcEnabled) {
                Path arcPath = new Path();
                float ctrlX = (2f * px - 0.5f * (sx + ex)) * w;
                float ctrlY = (2f * py - 0.5f * (sy + ey)) * h;
                arcPath.moveTo(sx * w, sy * h);
                arcPath.quadTo(ctrlX, ctrlY, ex * w, ey * h);
                pArc.setColor(isMoonPreview ? Color.parseColor("#93C5FD") : Color.parseColor("#FDE047"));
                canvas.drawPath(arcPath, pArc);

                if (editMode != EDIT_RIDGE) {
                    drawHandle(canvas, sx * w, sy * h, isMoonPreview ? "月升" : "日出", isMoonPreview);
                    drawHandle(canvas, px * w, py * h, isMoonPreview ? "子夜" : "正午", isMoonPreview);
                    drawHandle(canvas, ex * w, ey * h, isMoonPreview ? "月落" : "日落", isMoonPreview);
                }
            }

            // Border stroke
            pHandle.setStyle(Paint.Style.STROKE);
            pHandle.setStrokeWidth(dp(2));
            pHandle.setColor(cDivider);
            canvas.drawRoundRect(clipRect, dp(22), dp(22), pHandle);
            pHandle.setStyle(Paint.Style.FILL);
            canvas.restore();
        }

        private Path buildRidgeLinePath(int w, int h) {
            Path p = new Path();
            if (ridgeCurve != null && ridgeCurve.length == WeatherPrefs.RIDGE_SAMPLES) {
                for (int i = 0; i < ridgeCurve.length; i++) {
                    float x = (float) i / (ridgeCurve.length - 1) * w;
                    float y = ridgeCurve[i] * h;
                    if (i == 0) p.moveTo(x, y);
                    else p.lineTo(x, y);
                }
            } else {
                p.moveTo(0, horizonY * h);
                p.lineTo(w, horizonY * h);
            }
            return p;
        }

        private Path buildSkyClipPath(int w, int h) {
            Path p = buildRidgeLinePath(w, h);
            p.lineTo(w, 0);
            p.lineTo(0, 0);
            p.close();
            return p;
        }

        private void drawPreviewSun(Canvas canvas, float cx, float cy, float r) {
            pCelestial.setShader(new RadialGradient(cx, cy, r * 2.8f,
                    new int[]{Color.argb(220, 255, 224, 120), Color.argb(90, 255, 168, 70), Color.TRANSPARENT},
                    new float[]{0.25f, 0.55f, 1.0f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r * 2.8f, pCelestial);
            pCelestial.setShader(new RadialGradient(cx, cy, r,
                    Color.parseColor("#FFFCE8"), Color.parseColor("#FBBF24"), Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, pCelestial);
            pCelestial.setShader(null);
        }

        private void drawPreviewMoon(Canvas canvas, float cx, float cy, float r) {
            float phase = LunarCalendarHelper.getEffectiveLunarPhase(lunarAuto, lunarManualDay);
            float theta = phase * 6.2831853f;
            float illum = 0.5f * (1f - (float) Math.cos(theta));

            // Halo
            pCelestial.setShader(new RadialGradient(cx, cy, r * 2.4f,
                    Color.argb(Math.round(50 + 130 * illum), 180, 215, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r * 2.4f, pCelestial);
            pCelestial.setShader(null);

            // Earthshine base disc
            pCelestial.setColor(Color.argb(90, 50, 68, 102));
            canvas.drawCircle(cx, cy, r, pCelestial);

            // Accurate lit crescent / quarter / gibbous / full phase via scanline strips
            pCelestial.setColor(Color.parseColor("#F1F5F9"));
            float sinT = (float) Math.sin(theta);
            float cosT = (float) (-Math.cos(theta));
            int steps = Math.max(16, Math.round(r * 2f));
            for (int i = 0; i < steps; i++) {
                float ny = -1f + 2f * (i + 0.5f) / steps;
                float halfW = (float) Math.sqrt(Math.max(0f, 1f - ny * ny));
                float y = cy + ny * r;
                // Solve sinT * x + cosT * sqrt(1 - ny^2 - x^2) >= 0 along horizontal chord
                float xLeft = -halfW, xRight = halfW;
                if (phase < 0.5f) {
                    // Waxing (right side lit): terminator at x = -halfW * cos(theta)
                    xLeft = halfW * (float) Math.cos(theta);
                } else {
                    // Waning (left side lit): terminator at x = -halfW * cos(theta)
                    xRight = -halfW * (float) Math.cos(theta);
                }
                if (xRight > xLeft) {
                    canvas.drawLine(cx + xLeft * r, y, cx + xRight * r, y, pCelestial);
                }
            }
        }

        private void drawHandle(Canvas canvas, float x, float y, String label, boolean isMoon) {
            pHandle.setColor(Color.argb(220, 255, 255, 255));
            canvas.drawCircle(x, y, dp(11), pHandle);
            pHandle.setColor(isMoon ? Color.parseColor("#3B82F6") : Color.parseColor("#F59E0B"));
            canvas.drawCircle(x, y, dp(8), pHandle);
            pText.setTextSize(dp(10));
            pText.setColor(Color.WHITE);
            pText.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(label, x, y - dp(14), pText);
        }
    }
}
