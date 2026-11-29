package com.moyi.tv.util;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

public final class Ui {

    private Ui() {
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static void chip(TextView view, boolean selected) {
        view.setSelected(selected);
    }

    public static void show(View view, boolean visible) {
        if (view != null) view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
