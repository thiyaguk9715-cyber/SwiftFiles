package com.swiftfiles.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;

public class AppTheme {
    public final boolean dark;
    public final int bg;
    public final int surface;
    public final int surfaceAlt;
    public final int border;
    public final int text;
    public final int muted;
    public final int accent;
    public final int accentSoft;
    public final int danger;
    public final int success;
    public final int warning;
    public final int selectedBg;
    public final int ripple;

    private AppTheme(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = Color.parseColor("#0F1117");
            surface = Color.parseColor("#181B24");
            surfaceAlt = Color.parseColor("#212533");
            border = Color.parseColor("#2A2F40");
            text = Color.parseColor("#F1F5F9");
            muted = Color.parseColor("#8B95A8");
            accent = Color.parseColor("#3B82F6");
            accentSoft = Color.parseColor("#1E2C47");
            danger = Color.parseColor("#EF4444");
            success = Color.parseColor("#10B981");
            warning = Color.parseColor("#F59E0B");
            selectedBg = Color.parseColor("#1D2D4A");
            ripple = Color.parseColor("#2AFFFFFF");
        } else {
            bg = Color.parseColor("#F6F7F9");
            surface = Color.parseColor("#FFFFFF");
            surfaceAlt = Color.parseColor("#ECEFF3");
            border = Color.parseColor("#DFE3EA");
            text = Color.parseColor("#111827");
            muted = Color.parseColor("#6B7280");
            accent = Color.parseColor("#2563EB");
            accentSoft = Color.parseColor("#E8F0FE");
            danger = Color.parseColor("#DC2626");
            success = Color.parseColor("#059669");
            warning = Color.parseColor("#D97706");
            selectedBg = Color.parseColor("#DBEAFE");
            ripple = Color.parseColor("#18000000");
        }
    }

    public static AppTheme of(boolean dark) {
        return new AppTheme(dark);
    }

    public int categoryColor(String category, boolean isDir) {
        if (isDir) return accent;
        if (category == null) return muted;
        switch (category) {
            case FileItem.CAT_IMAGES:
                return Color.parseColor(dark ? "#38BDF8" : "#0284C7");
            case FileItem.CAT_VIDEOS:
                return Color.parseColor(dark ? "#A78BFA" : "#7C3AED");
            case FileItem.CAT_AUDIO:
                return Color.parseColor(dark ? "#F472B6" : "#DB2777");
            case FileItem.CAT_DOCS:
                return Color.parseColor(dark ? "#34D399" : "#059669");
            case FileItem.CAT_ARCHIVES:
                return Color.parseColor(dark ? "#FBBF24" : "#D97706");
            case FileItem.CAT_APKS:
                return Color.parseColor(dark ? "#4ADE80" : "#16A34A");
            default:
                return muted;
        }
    }

    public int categoryBg(String category, boolean isDir) {
        int c = categoryColor(category, isDir);
        return Color.argb(dark ? 42 : 28, Color.red(c), Color.green(c), Color.blue(c));
    }

    public int dialogThemeRes() {
        return dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    public void applySystemBars(Activity activity) {
        Window w = activity.getWindow();
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    public static int dp(Context ctx, float value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable roundRect(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        return d;
    }

    public static GradientDrawable roundRectBorder(Context ctx, int fillColor, int strokeColor, float radiusDp, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(Math.max(1, dp(ctx, strokeDp)), strokeColor);
        return d;
    }

    public Drawable rippleCard(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable content = roundRect(ctx, fillColor, radiusDp);
        GradientDrawable mask = roundRect(ctx, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }

    public Drawable rippleCardBorder(Context ctx, int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable content = roundRectBorder(ctx, fillColor, strokeColor, radiusDp, 1f);
        GradientDrawable mask = roundRect(ctx, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, mask);
    }
}
