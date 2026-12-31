package com.weatherunlock;

import android.icu.util.Calendar;
import android.icu.util.ChineseCalendar;

/**
 * Zero-dependency Chinese Lunar Calendar & continuous lunar phase helper
 * powered by Android framework's android.icu.util.ChineseCalendar (API 24+).
 */
public final class LunarCalendarHelper {

    private static final String[] LUNAR_MONTHS = {
            "正月", "二月", "三月", "四月", "五月", "六月",
            "七月", "八月", "九月", "十月", "冬月", "腊月"
    };

    private static final String[] LUNAR_DAYS = {
            "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
            "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
            "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    };

    public static int getTodayLunarDay() {
        try {
            ChineseCalendar cc = new ChineseCalendar();
            int day = cc.get(Calendar.DAY_OF_MONTH);
            return Math.max(1, Math.min(30, day));
        } catch (Throwable t) {
            // Fallback: approximate synodic cycle from known new moon (2000-01-06 18:14 UTC)
            double daysSince = (System.currentTimeMillis() - 947182440000L) / 86400000.0;
            double synodic = 29.530588853;
            double age = ((daysSince % synodic) + synodic) % synodic;
            return Math.max(1, Math.min(30, (int) Math.floor(age) + 1));
        }
    }

    /**
     * Continuous lunar phase in [0.0, 1.0):
     * 0.00 = New Moon (初一), 0.25 = First Quarter (初七/初八),
     * 0.50 = Full Moon (十五/十六), 0.75 = Last Quarter (廿二/廿三).
     */
    public static float lunarDayToPhase(int lunarDay) {
        int d = Math.max(1, Math.min(30, lunarDay));
        float p = (d - 1.0f) / 29.53059f;
        if (p < 0f) p = 0f;
        if (p >= 1f) p -= 1f;
        return p;
    }

    public static float getEffectiveLunarPhase(boolean autoLunar, int manualDay) {
        int day = autoLunar ? getTodayLunarDay() : Math.max(1, Math.min(30, manualDay));
        return lunarDayToPhase(day);
    }

    public static String getDayName(int lunarDay) {
        int idx = Math.max(1, Math.min(30, lunarDay)) - 1;
        return LUNAR_DAYS[idx];
    }

    public static String getPhaseName(int lunarDay) {
        int d = Math.max(1, Math.min(30, lunarDay));
        if (d == 1 || d == 30) return "新月 (朔)";
        if (d <= 6) return "娥眉月 (弯月牙)";
        if (d <= 8) return "上弦月 (右半月)";
        if (d <= 14) return "盈凸月";
        if (d <= 16) return "满月 (望)";
        if (d <= 21) return "亏凸月";
        if (d <= 23) return "下弦月 (左半月)";
        return "残月 (弯月牙)";
    }

    public static String getTodayLunarSummary() {
        try {
            ChineseCalendar cc = new ChineseCalendar();
            int month = cc.get(Calendar.MONTH); // 0..11
            int isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH);
            int day = Math.max(1, Math.min(30, cc.get(Calendar.DAY_OF_MONTH)));
            String mStr = (month >= 0 && month < 12) ? LUNAR_MONTHS[month] : ((month + 1) + "月");
            return "农历" + (isLeap == 1 ? "闰" : "") + mStr + getDayName(day) + " · " + getPhaseName(day);
        } catch (Throwable t) {
            int day = getTodayLunarDay();
            return "农历" + getDayName(day) + " · " + getPhaseName(day);
        }
    }

    private LunarCalendarHelper() {}
}
