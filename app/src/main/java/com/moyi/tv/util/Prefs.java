package com.moyi.tv.util;

import android.content.Context;
import android.content.SharedPreferences;

/** 全局设置存储。 */
public final class Prefs {

    private static final String FILE = "moyi";
    private static final String KEY_SITE = "last_site";
    private static final String KEY_SW_DECODE = "sw_decode";
    private static final String KEY_SPEED = "speed";
    private static final String KEY_AUTOPLAY = "autoplay";
    private static final String KEY_GRID = "grid_count";

    private Prefs() {
    }

    private static SharedPreferences sp(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static String lastSite(Context context) {
        return sp(context).getString(KEY_SITE, "");
    }

    public static void setLastSite(Context context, String key) {
        sp(context).edit().putString(KEY_SITE, key == null ? "" : key).apply();
    }

    /** true = 软解（兼容性好），false = 硬解。 */
    public static boolean softwareDecode(Context context) {
        return sp(context).getBoolean(KEY_SW_DECODE, false);
    }

    public static void setSoftwareDecode(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SW_DECODE, value).apply();
    }

    public static float speed(Context context) {
        return sp(context).getFloat(KEY_SPEED, 1f);
    }

    public static void setSpeed(Context context, float value) {
        sp(context).edit().putFloat(KEY_SPEED, value).apply();
    }

    public static boolean autoplay(Context context) {
        return sp(context).getBoolean(KEY_AUTOPLAY, true);
    }

    public static void setAutoplay(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_AUTOPLAY, value).apply();
    }

    /** 首页一行几列，2~4。 */
    public static int gridCount(Context context) {
        return sp(context).getInt(KEY_GRID, 3);
    }

    public static void setGridCount(Context context, int value) {
        sp(context).edit().putInt(KEY_GRID, Math.max(2, Math.min(4, value))).apply();
    }
}
