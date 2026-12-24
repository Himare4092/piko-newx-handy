package app.pikoja.extension.newx;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.Locale;

import kotlin.jvm.functions.Function0;

/**
 * In-app "Handy設定" / "Handy Settings" entry bridge & native settings dialogs.
 * Renders a scalable category list (starting with "Liquid Glass") without colliding with Piko's
 * AuthorizeAppActivity settings hook.
 */
@SuppressWarnings("unused")
public final class HandySettingsBridge {
    private static volatile WeakReference<Activity> currentActivityRef = new WeakReference<>(null);
    private static volatile Context appContext = null;
    private static volatile int cachedHandyIconResId = -1;
    private static volatile boolean lifecycleRegistered = false;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final Function0<Object> DRAWER_CLICK_ACTION = new Function0<Object>() {
        @Override
        public Object invoke() {
            openSettings();
            return null;
        }
    };

    private HandySettingsBridge() {}

    public static void onMainActivityCreated(Activity activity) {
        if (activity == null) return;
        appContext = activity.getApplicationContext();
        HandyGlassConfig.init(activity);
        currentActivityRef = new WeakReference<>(activity);
        if (!lifecycleRegistered) {
            Application app = activity.getApplication();
            if (app != null) {
                lifecycleRegistered = true;
                app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                    @Override
                    public void onActivityCreated(Activity a, Bundle savedInstanceState) {
                        HandyGlassConfig.init(a);
                        currentActivityRef = new WeakReference<>(a);
                    }

                    @Override
                    public void onActivityStarted(Activity a) {
                        currentActivityRef = new WeakReference<>(a);
                    }

                    @Override
                    public void onActivityResumed(Activity a) {
                        currentActivityRef = new WeakReference<>(a);
                    }

                    @Override
                    public void onActivityPaused(Activity a) {}

                    @Override
                    public void onActivityStopped(Activity a) {}

                    @Override
                    public void onActivitySaveInstanceState(Activity a, Bundle outState) {}

                    @Override
                    public void onActivityDestroyed(Activity a) {}
                });
            }
        }
    }

    public static String drawerTitle() {
        return isJapanese() ? "Handy設定" : "Handy Settings";
    }

    public static int handyIconResId(int fallbackResId) {
        int cached = cachedHandyIconResId;
        if (cached > 0) return cached;
        Context ctx = appContext;
        if (ctx != null) {
            int id = ctx.getResources().getIdentifier("ic_handy_settings", "drawable", ctx.getPackageName());
            if (id != 0) {
                cachedHandyIconResId = id;
                return id;
            }
        }
        return fallbackResId;
    }

    public static Function0<Object> drawerClickAction() {
        return DRAWER_CLICK_ACTION;
    }

    public static void openSettings() {
        MAIN_HANDLER.post(() -> {
            Activity activity = currentActivityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            showTopLevelDialog(activity);
        });
    }

    private static void showTopLevelDialog(Activity activity) {
        boolean ja = isJapanese();
        boolean dark = isDarkMode(activity);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 16);
        root.setPadding(pad, dp(activity, 12), pad, dp(activity, 8));

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(dark))
                .setTitle(ja ? "Handy設定" : "Handy Settings")
                .setView(root)
                .setNegativeButton(ja ? "閉じる" : "Close", null)
                .create();

        addCategoryRow(
                activity,
                root,
                dark,
                "Liquid Glass",
                ja ? "ぼかし量・透明度・歪み度・反射度・虹色リム" : "Blur, transparency, refraction, specular & rainbow rim",
                () -> {
                    dialog.dismiss();
                    showLiquidGlassDialog(activity);
                }
        );

        dialog.show();
    }

    private static void addCategoryRow(
            Activity activity,
            LinearLayout parent,
            boolean dark,
            String title,
            String subtitle,
            Runnable onClick
    ) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int hPad = dp(activity, 14);
        int vPad = dp(activity, 12);
        card.setPadding(hPad, vPad, hPad, vPad);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(activity, 12));
        bg.setColor(dark ? Color.parseColor("#1D2024") : Color.parseColor("#F1F3F5"));
        bg.setStroke(dp(activity, 1), dark ? Color.parseColor("#2F3336") : Color.parseColor("#DADCE0"));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(activity, 8);
        card.setLayoutParams(lp);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textCol.setLayoutParams(textLp);

        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(dark ? Color.WHITE : Color.parseColor("#0F1419"));
        textCol.addView(titleView);

        TextView subView = new TextView(activity);
        subView.setText(subtitle);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subView.setTextColor(dark ? Color.parseColor("#8B98A5") : Color.parseColor("#536471"));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subLp.topMargin = dp(activity, 2);
        subView.setLayoutParams(subLp);
        textCol.addView(subView);

        TextView chevron = new TextView(activity);
        chevron.setText("›");
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        chevron.setTextColor(dark ? Color.parseColor("#8B98A5") : Color.parseColor("#536471"));
        chevron.setPadding(dp(activity, 8), 0, 0, 0);

        card.addView(textCol);
        card.addView(chevron);
        card.setOnClickListener(v -> onClick.run());
        parent.addView(card);
    }

    private static void showLiquidGlassDialog(Activity activity) {
        boolean ja = isJapanese();
        boolean dark = isDarkMode(activity);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 16);
        root.setPadding(pad, dp(activity, 12), pad, dp(activity, 8));
        scroll.addView(root);

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(dark))
                .setTitle("Liquid Glass")
                .setView(scroll)
                .setNegativeButton(ja ? "← 戻る" : "← Back", (d, w) -> showTopLevelDialog(activity))
                .create();

        addCategoryRow(
                activity, root, dark,
                ja ? "ナビゲーションバー" : "Navigation bar",
                ja ? "透明度・ぼかし・歪み・反射・虹色リム・拡大ガラスレンズ" : "Transparency, blur, refraction, rim & magnifying touch lens",
                () -> {
                    dialog.dismiss();
                    showNavBarGlassDialog(activity);
                }
        );

        addCategoryRow(
                activity, root, dark,
                ja ? "返信をポストバー" : "Reply / Quick post bar",
                ja ? "透明度・ぼかし・歪み・反射・虹色リムを個別設定" : "Independent transparency, blur, refraction & rim",
                () -> {
                    dialog.dismiss();
                    showSurfaceGlassDialog(
                            activity,
                            HandyGlassConfig.SURFACE_REPLY,
                            ja ? "返信をポストバー" : "Reply / Quick post bar"
                    );
                }
        );

        addCategoryRow(
                activity, root, dark,
                ja ? "DM会話ヘッダー・チャット" : "DM header & chat",
                ja ? "透明度・ぼかし・歪み・反射・虹色リムを個別設定" : "Independent transparency, blur, refraction & rim",
                () -> {
                    dialog.dismiss();
                    showSurfaceGlassDialog(
                            activity,
                            HandyGlassConfig.SURFACE_DM,
                            ja ? "DM会話ヘッダー・チャット" : "DM header & chat"
                    );
                }
        );

        addCategoryRow(
                activity, root, dark,
                ja ? "ホーム上部ヘッダー（おすすめ・フォロー中）" : "Home top tab header",
                ja ? "タイムライン上部のタブ帯の透明度・ぼかし・光学設定" : "Independent transparency, blur, refraction & rim for the top tab bar",
                () -> {
                    dialog.dismiss();
                    showSurfaceGlassDialog(
                            activity,
                            HandyGlassConfig.SURFACE_HOME_HEADER,
                            ja ? "ホーム上部ヘッダー" : "Home top tab header"
                    );
                }
        );

        addCategoryRow(
                activity, root, dark,
                ja ? "ヘッダー・アプリバー帯" : "Header & app bar band",
                ja ? "透明度・ぼかし・歪み・反射・虹色リムを個別設定" : "Independent transparency, blur, refraction & rim",
                () -> {
                    dialog.dismiss();
                    showSurfaceGlassDialog(
                            activity,
                            HandyGlassConfig.SURFACE_HEADER,
                            ja ? "ヘッダー・アプリバー帯" : "Header & app bar band"
                    );
                }
        );

        dialog.show();
    }

    private static void showNavBarGlassDialog(Activity activity) {
        boolean ja = isJapanese();
        boolean dark = isDarkMode(activity);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 18);
        container.setPadding(pad, dp(activity, 12), pad, dp(activity, 12));
        scroll.addView(container);

        final int[] navTrans = { HandyGlassConfig.getNavBarTransparency() };
        final float[] blurDp = { HandyGlassConfig.getBlurRadiusDp() };
        final float[] refraction = { HandyGlassConfig.getRefractionStrength() };
        final float[] displacement = { HandyGlassConfig.getRefractionDisplacementDp() };
        final float[] specular = { HandyGlassConfig.getSpecularIntensity() };
        final float[] ambient = { HandyGlassConfig.getAmbientResponse() };
        final float[] chroma = { HandyGlassConfig.getChromaStrength() };
        final boolean[] chromaFull = { HandyGlassConfig.isChromaFull() };
        final boolean[] touchLens = { HandyGlassConfig.isTouchLensEnabled() };
        final int[] lensSize = { HandyGlassConfig.getTouchLensSizePercent() };
        final float[] lensBlur = { HandyGlassConfig.getTouchLensBlurDp() };
        final int[] lensTrans = { HandyGlassConfig.getTouchLensTransparency() };

        SliderHandle sNavTrans = addSlider(
                activity, container, dark,
                ja ? "ナビバー透明度" : "Navigation bar transparency",
                100, navTrans[0],
                p -> p + "%",
                p -> navTrans[0] = p
        );

        SliderHandle sBlur = addSlider(
                activity, container, dark,
                ja ? "ぼかし量 (Blur)" : "Blur radius",
                80, Math.round(blurDp[0] * 4f),
                p -> String.format(Locale.US, "%.2f dp", p / 4f),
                p -> blurDp[0] = p / 4f
        );

        SliderHandle sRefraction = addSlider(
                activity, container, dark,
                ja ? "歪み度（屈折強度）" : "Refraction strength",
                100, Math.round(refraction[0] * 100f),
                p -> p + "%",
                p -> refraction[0] = p / 100f
        );

        SliderHandle sDisplacement = addSlider(
                activity, container, dark,
                ja ? "歪み度（曲がり幅）" : "Refraction displacement",
                100, Math.round(displacement[0]),
                p -> p + " dp",
                p -> displacement[0] = (float) p
        );

        SliderHandle sSpecular = addSlider(
                activity, container, dark,
                ja ? "反射・光沢度（立体リム）" : "Specular rim reflection",
                100, Math.round(specular[0] * 100f),
                p -> p + "%",
                p -> specular[0] = p / 100f
        );

        SliderHandle sAmbient = addSlider(
                activity, container, dark,
                ja ? "縁の発光（フレネル）" : "Fresnel rim glow",
                100, Math.round(ambient[0] * 100f),
                p -> p + "%",
                p -> ambient[0] = p / 100f
        );

        SliderHandle sChroma = addSlider(
                activity, container, dark,
                ja ? "虹色の色収差（強度）" : "Rainbow chromatic aberration",
                100, Math.round(chroma[0] * 100f),
                p -> p + "%",
                p -> chroma[0] = p / 100f
        );

        Switch swChromaFull = addSwitchRow(
                activity, container, dark,
                ja ? "7色フルスペクトル分光" : "Full 7-band rainbow spectrum",
                chromaFull[0],
                checked -> chromaFull[0] = checked
        );

        Switch swTouchLens = addSwitchRow(
                activity, container, dark,
                ja ? "タッチ・スライド時の拡大ガラスレンズ" : "Touch & slide magnifying glass lens",
                touchLens[0],
                checked -> touchLens[0] = checked
        );

        SliderHandle sLensSize = addSlider(
                activity, container, dark,
                ja ? "拡大レンズのサイズ" : "Magnifying lens size",
                80, lensSize[0] - 80,
                p -> (p + 80) + "%",
                p -> lensSize[0] = p + 80
        );

        SliderHandle sLensBlur = addSlider(
                activity, container, dark,
                ja ? "拡大レンズのぼかし量 (Blur)" : "Magnifying lens blur radius",
                80, Math.round(lensBlur[0] * 4f),
                p -> String.format(Locale.US, "%.2f dp", p / 4f),
                p -> lensBlur[0] = p / 4f
        );

        SliderHandle sLensTrans = addSlider(
                activity, container, dark,
                ja ? "拡大レンズの透明度" : "Magnifying lens transparency",
                100, lensTrans[0],
                p -> p + "%",
                p -> lensTrans[0] = p
        );

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(dark))
                .setTitle(ja ? "ナビゲーションバー" : "Navigation bar")
                .setView(scroll)
                .setPositiveButton(ja ? "保存して再起動" : "Save & Restart", (d, w) -> {
                    HandyGlassConfig.saveNavBarFull(
                            activity,
                            navTrans[0],
                            blurDp[0],
                            refraction[0],
                            displacement[0],
                            specular[0],
                            ambient[0],
                            chroma[0],
                            chromaFull[0],
                            touchLens[0],
                            lensSize[0],
                            lensBlur[0],
                            lensTrans[0]
                    );
                    restartApp(activity);
                })
                .setNeutralButton(ja ? "初期値に戻す" : "Reset", null)
                .setNegativeButton(ja ? "← 戻る" : "← Back", (d, w) -> showLiquidGlassDialog(activity))
                .create();

        dialog.setOnShowListener(di -> {
            View neutralBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neutralBtn != null) {
                neutralBtn.setOnClickListener(v -> {
                    HandyGlassConfig.resetNavBar(activity);
                    navTrans[0] = HandyGlassConfig.getNavBarTransparency();
                    blurDp[0] = HandyGlassConfig.getBlurRadiusDp();
                    refraction[0] = HandyGlassConfig.getRefractionStrength();
                    displacement[0] = HandyGlassConfig.getRefractionDisplacementDp();
                    specular[0] = HandyGlassConfig.getSpecularIntensity();
                    ambient[0] = HandyGlassConfig.getAmbientResponse();
                    chroma[0] = HandyGlassConfig.getChromaStrength();
                    chromaFull[0] = HandyGlassConfig.isChromaFull();
                    touchLens[0] = HandyGlassConfig.isTouchLensEnabled();
                    lensSize[0] = HandyGlassConfig.getTouchLensSizePercent();
                    lensBlur[0] = HandyGlassConfig.getTouchLensBlurDp();
                    lensTrans[0] = HandyGlassConfig.getTouchLensTransparency();

                    sNavTrans.setProgress(navTrans[0]);
                    sBlur.setProgress(Math.round(blurDp[0] * 4f));
                    sRefraction.setProgress(Math.round(refraction[0] * 100f));
                    sDisplacement.setProgress(Math.round(displacement[0]));
                    sSpecular.setProgress(Math.round(specular[0] * 100f));
                    sAmbient.setProgress(Math.round(ambient[0] * 100f));
                    sChroma.setProgress(Math.round(chroma[0] * 100f));
                    swChromaFull.setChecked(chromaFull[0]);
                    swTouchLens.setChecked(touchLens[0]);
                    sLensSize.setProgress(lensSize[0] - 80);
                    sLensBlur.setProgress(Math.round(lensBlur[0] * 4f));
                    sLensTrans.setProgress(lensTrans[0]);

                    Toast.makeText(
                            activity,
                            ja ? "初期値に戻しました。「保存して再起動」で反映されます。" : "Reset to defaults. Tap Save & Restart to apply.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        });

        dialog.show();
    }

    private static void showSurfaceGlassDialog(Activity activity, String surface, String title) {
        boolean ja = isJapanese();
        boolean dark = isDarkMode(activity);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 18);
        container.setPadding(pad, dp(activity, 12), pad, dp(activity, 12));
        scroll.addView(container);

        final int[] darkTrans = { HandyGlassConfig.getSurfaceDarkTransparency(surface) };
        final int[] lightTrans = { HandyGlassConfig.getSurfaceLightTransparency(surface) };
        final float[] blurDp = { HandyGlassConfig.getSurfaceBlurDp(surface) };
        final float[] refraction = { HandyGlassConfig.getSurfaceRefractionStrength(surface) };
        final float[] displacement = { HandyGlassConfig.getSurfaceRefractionDisplacementDp(surface) };
        final float[] specular = { HandyGlassConfig.getSurfaceSpecularIntensity(surface) };
        final float[] ambient = { HandyGlassConfig.getSurfaceAmbientResponse(surface) };
        final float[] chroma = { HandyGlassConfig.getSurfaceChromaStrength(surface) };
        final boolean[] chromaFull = { HandyGlassConfig.isSurfaceChromaFull(surface) };

        SliderHandle sDarkTrans = addSlider(
                activity, container, dark,
                ja ? "透明度（ダーク）" : "Transparency (Dark)",
                100, darkTrans[0],
                p -> p + "%",
                p -> darkTrans[0] = p
        );

        SliderHandle sLightTrans = addSlider(
                activity, container, dark,
                ja ? "透明度（ライト）" : "Transparency (Light)",
                100, lightTrans[0],
                p -> p + "%",
                p -> lightTrans[0] = p
        );

        SliderHandle sBlur = addSlider(
                activity, container, dark,
                ja ? "ぼかし量 (Blur)" : "Blur radius",
                80, Math.round(blurDp[0] * 4f),
                p -> String.format(Locale.US, "%.2f dp", p / 4f),
                p -> blurDp[0] = p / 4f
        );

        SliderHandle sRefraction = addSlider(
                activity, container, dark,
                ja ? "歪み度（屈折強度）" : "Refraction strength",
                100, Math.round(refraction[0] * 100f),
                p -> p + "%",
                p -> refraction[0] = p / 100f
        );

        SliderHandle sDisplacement = addSlider(
                activity, container, dark,
                ja ? "歪み度（曲がり幅）" : "Refraction displacement",
                100, Math.round(displacement[0]),
                p -> p + " dp",
                p -> displacement[0] = (float) p
        );

        SliderHandle sSpecular = addSlider(
                activity, container, dark,
                ja ? "反射・光沢度（立体リム）" : "Specular rim reflection",
                100, Math.round(specular[0] * 100f),
                p -> p + "%",
                p -> specular[0] = p / 100f
        );

        SliderHandle sAmbient = addSlider(
                activity, container, dark,
                ja ? "縁の発光（フレネル）" : "Fresnel rim glow",
                100, Math.round(ambient[0] * 100f),
                p -> p + "%",
                p -> ambient[0] = p / 100f
        );

        SliderHandle sChroma = addSlider(
                activity, container, dark,
                ja ? "虹色の色収差（強度）" : "Rainbow chromatic aberration",
                100, Math.round(chroma[0] * 100f),
                p -> p + "%",
                p -> chroma[0] = p / 100f
        );

        Switch swChromaFull = addSwitchRow(
                activity, container, dark,
                ja ? "7色フルスペクトル分光" : "Full 7-band rainbow spectrum",
                chromaFull[0],
                checked -> chromaFull[0] = checked
        );

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(dark))
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(ja ? "保存して再起動" : "Save & Restart", (d, w) -> {
                    HandyGlassConfig.saveSurface(
                            activity,
                            surface,
                            darkTrans[0],
                            lightTrans[0],
                            blurDp[0],
                            refraction[0],
                            displacement[0],
                            specular[0],
                            ambient[0],
                            chroma[0],
                            chromaFull[0]
                    );
                    restartApp(activity);
                })
                .setNeutralButton(ja ? "初期値に戻す" : "Reset", null)
                .setNegativeButton(ja ? "← 戻る" : "← Back", (d, w) -> showLiquidGlassDialog(activity))
                .create();

        dialog.setOnShowListener(di -> {
            View neutralBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neutralBtn != null) {
                neutralBtn.setOnClickListener(v -> {
                    HandyGlassConfig.resetSurface(activity, surface);
                    darkTrans[0] = HandyGlassConfig.getSurfaceDarkTransparency(surface);
                    lightTrans[0] = HandyGlassConfig.getSurfaceLightTransparency(surface);
                    blurDp[0] = HandyGlassConfig.getSurfaceBlurDp(surface);
                    refraction[0] = HandyGlassConfig.getSurfaceRefractionStrength(surface);
                    displacement[0] = HandyGlassConfig.getSurfaceRefractionDisplacementDp(surface);
                    specular[0] = HandyGlassConfig.getSurfaceSpecularIntensity(surface);
                    ambient[0] = HandyGlassConfig.getSurfaceAmbientResponse(surface);
                    chroma[0] = HandyGlassConfig.getSurfaceChromaStrength(surface);
                    chromaFull[0] = HandyGlassConfig.isSurfaceChromaFull(surface);

                    sDarkTrans.setProgress(darkTrans[0]);
                    sLightTrans.setProgress(lightTrans[0]);
                    sBlur.setProgress(Math.round(blurDp[0] * 4f));
                    sRefraction.setProgress(Math.round(refraction[0] * 100f));
                    sDisplacement.setProgress(Math.round(displacement[0]));
                    sSpecular.setProgress(Math.round(specular[0] * 100f));
                    sAmbient.setProgress(Math.round(ambient[0] * 100f));
                    sChroma.setProgress(Math.round(chroma[0] * 100f));
                    swChromaFull.setChecked(chromaFull[0]);

                    Toast.makeText(
                            activity,
                            ja ? "初期値に戻しました。「保存して再起動」で反映されます。" : "Reset to defaults. Tap Save & Restart to apply.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        });

        dialog.show();
    }

    private static void showCommonOpticsDialog(Activity activity) {
        boolean ja = isJapanese();
        boolean dark = isDarkMode(activity);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 18);
        container.setPadding(pad, dp(activity, 12), pad, dp(activity, 12));
        scroll.addView(container);

        final float[] blurDp = { HandyGlassConfig.getBlurRadiusDp() };
        final int[] darkTrans = { HandyGlassConfig.getDarkGlassTransparency() };
        final int[] lightTrans = { HandyGlassConfig.getLightGlassTransparency() };
        final float[] refraction = { HandyGlassConfig.getRefractionStrength() };
        final float[] displacement = { HandyGlassConfig.getRefractionDisplacementDp() };
        final float[] specular = { HandyGlassConfig.getSpecularIntensity() };
        final float[] ambient = { HandyGlassConfig.getAmbientResponse() };
        final float[] chroma = { HandyGlassConfig.getChromaStrength() };
        final boolean[] chromaFull = { HandyGlassConfig.isChromaFull() };

        SliderHandle sBlur = addSlider(
                activity, container, dark,
                ja ? "ぼかし量（全体デフォルト）" : "Blur radius (Global default)",
                80, Math.round(blurDp[0] * 4f),
                p -> String.format(Locale.US, "%.2f dp", p / 4f),
                p -> blurDp[0] = p / 4f
        );

        SliderHandle sDarkTrans = addSlider(
                activity, container, dark,
                ja ? "その他のガラス透明度（ダーク）" : "Other glass transparency (Dark)",
                100, darkTrans[0],
                p -> p + "%",
                p -> darkTrans[0] = p
        );

        SliderHandle sLightTrans = addSlider(
                activity, container, dark,
                ja ? "その他のガラス透明度（ライト）" : "Other glass transparency (Light)",
                100, lightTrans[0],
                p -> p + "%",
                p -> lightTrans[0] = p
        );

        SliderHandle sRefraction = addSlider(
                activity, container, dark,
                ja ? "歪み度（屈折強度）" : "Refraction strength",
                100, Math.round(refraction[0] * 100f),
                p -> p + "%",
                p -> refraction[0] = p / 100f
        );

        SliderHandle sDisplacement = addSlider(
                activity, container, dark,
                ja ? "歪み度（曲がり幅）" : "Refraction displacement",
                100, Math.round(displacement[0]),
                p -> p + " dp",
                p -> displacement[0] = (float) p
        );

        SliderHandle sSpecular = addSlider(
                activity, container, dark,
                ja ? "反射・光沢度（立体リム）" : "Specular rim reflection",
                100, Math.round(specular[0] * 100f),
                p -> p + "%",
                p -> specular[0] = p / 100f
        );

        SliderHandle sAmbient = addSlider(
                activity, container, dark,
                ja ? "縁の発光（フレネル）" : "Fresnel rim glow",
                100, Math.round(ambient[0] * 100f),
                p -> p + "%",
                p -> ambient[0] = p / 100f
        );

        SliderHandle sChroma = addSlider(
                activity, container, dark,
                ja ? "虹色の色収差（強度）" : "Rainbow chromatic aberration",
                100, Math.round(chroma[0] * 100f),
                p -> p + "%",
                p -> chroma[0] = p / 100f
        );

        Switch swChromaFull = addSwitchRow(
                activity, container, dark,
                ja ? "7色フルスペクトル分光" : "Full 7-band rainbow spectrum",
                chromaFull[0],
                checked -> chromaFull[0] = checked
        );

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme(dark))
                .setTitle(ja ? "共通の光学・質感" : "Common optics & finish")
                .setView(scroll)
                .setPositiveButton(ja ? "保存して再起動" : "Save & Restart", (d, w) -> {
                    HandyGlassConfig.saveCommonOptics(
                            activity,
                            blurDp[0],
                            darkTrans[0],
                            lightTrans[0],
                            refraction[0],
                            displacement[0],
                            specular[0],
                            ambient[0],
                            chroma[0],
                            chromaFull[0]
                    );
                    restartApp(activity);
                })
                .setNeutralButton(ja ? "初期値に戻す" : "Reset", null)
                .setNegativeButton(ja ? "← 戻る" : "← Back", (d, w) -> showLiquidGlassDialog(activity))
                .create();

        dialog.setOnShowListener(di -> {
            View neutralBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neutralBtn != null) {
                neutralBtn.setOnClickListener(v -> {
                    HandyGlassConfig.resetCommonOptics(activity);
                    blurDp[0] = HandyGlassConfig.getBlurRadiusDp();
                    darkTrans[0] = HandyGlassConfig.getDarkGlassTransparency();
                    lightTrans[0] = HandyGlassConfig.getLightGlassTransparency();
                    refraction[0] = HandyGlassConfig.getRefractionStrength();
                    displacement[0] = HandyGlassConfig.getRefractionDisplacementDp();
                    specular[0] = HandyGlassConfig.getSpecularIntensity();
                    ambient[0] = HandyGlassConfig.getAmbientResponse();
                    chroma[0] = HandyGlassConfig.getChromaStrength();
                    chromaFull[0] = HandyGlassConfig.isChromaFull();

                    sBlur.setProgress(Math.round(blurDp[0] * 4f));
                    sDarkTrans.setProgress(darkTrans[0]);
                    sLightTrans.setProgress(lightTrans[0]);
                    sRefraction.setProgress(Math.round(refraction[0] * 100f));
                    sDisplacement.setProgress(Math.round(displacement[0]));
                    sSpecular.setProgress(Math.round(specular[0] * 100f));
                    sAmbient.setProgress(Math.round(ambient[0] * 100f));
                    sChroma.setProgress(Math.round(chroma[0] * 100f));
                    swChromaFull.setChecked(chromaFull[0]);

                    Toast.makeText(
                            activity,
                            ja ? "初期値に戻しました。「保存して再起動」で反映されます。" : "Reset to defaults. Tap Save & Restart to apply.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
            }
        });

        dialog.show();
    }

    private interface IntFormatter {
        String format(int progress);
    }

    private interface IntConsumer {
        void accept(int progress);
    }

    private interface BoolConsumer {
        void accept(boolean value);
    }

    private static final class SliderHandle {
        final SeekBar seekBar;
        final TextView valueView;
        final IntFormatter formatter;

        SliderHandle(SeekBar seekBar, TextView valueView, IntFormatter formatter) {
            this.seekBar = seekBar;
            this.valueView = valueView;
            this.formatter = formatter;
        }

        void setProgress(int progress) {
            int clamped = Math.max(0, Math.min(seekBar.getMax(), progress));
            seekBar.setProgress(clamped);
            valueView.setText(formatter.format(clamped));
        }
    }

    private static SliderHandle addSlider(
            Activity activity,
            LinearLayout parent,
            boolean dark,
            String label,
            int max,
            int initial,
            IntFormatter formatter,
            IntConsumer onChanged
    ) {
        int clampedInitial = Math.max(0, Math.min(max, initial));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hLp.topMargin = dp(activity, 8);
        header.setLayoutParams(hLp);

        TextView labelView = new TextView(activity);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        labelView.setTextColor(dark ? Color.parseColor("#E7E9EA") : Color.parseColor("#0F1419"));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(activity);
        valueView.setText(formatter.format(clampedInitial));
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(Color.parseColor("#1D9BF0"));

        header.addView(labelView);
        header.addView(valueView);
        parent.addView(header);

        SeekBar seekBar = new SeekBar(activity);
        seekBar.setMax(max);
        seekBar.setProgress(clampedInitial);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                valueView.setText(formatter.format(progress));
                onChanged.accept(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {}

            @Override
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        parent.addView(seekBar);

        return new SliderHandle(seekBar, valueView, formatter);
    }

    private static Switch addSwitchRow(
            Activity activity,
            LinearLayout parent,
            boolean dark,
            String label,
            boolean initial,
            BoolConsumer onChanged
    ) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = dp(activity, 12);
        row.setLayoutParams(lp);

        TextView labelView = new TextView(activity);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        labelView.setTextColor(dark ? Color.parseColor("#E7E9EA") : Color.parseColor("#0F1419"));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(activity);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((btn, isChecked) -> onChanged.accept(isChecked));

        row.addView(labelView);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private static void restartApp(Activity activity) {
        Context appContext = activity.getApplicationContext();
        Intent launch = appContext.getPackageManager().getLaunchIntentForPackage(appContext.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            appContext.startActivity(launch);
        }
        activity.finishAffinity();
        Runtime.getRuntime().exit(0);
    }

    private static boolean isJapanese() {
        return "ja".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }

    private static boolean isDarkMode(Context context) {
        int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private static int dialogTheme(boolean dark) {
        return dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
