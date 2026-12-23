package app.pikoja.extension.newx;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Runtime configuration for Piko NewX Handy's Liquid Glass tuning.
 * Defaults can be overridden at patch time via the default*() methods, and overridden at runtime
 * via SharedPreferences from the in-app "Handy設定 -> Liquid Glass" menu.
 */
@SuppressWarnings("unused")
public final class HandyGlassConfig {
    private static final String PREFS_NAME = "piko_handy_prefs";

    private static final String KEY_BLUR_DP = "lg_blur_dp";
    private static final String KEY_NAV_BAR_TRANSPARENCY = "lg_nav_bar_transparency";
    private static final String KEY_DARK_TRANSPARENCY = "lg_dark_transparency";
    private static final String KEY_LIGHT_TRANSPARENCY = "lg_light_transparency";
    private static final String KEY_REFRACTION_STRENGTH = "lg_refraction_strength";
    private static final String KEY_REFRACTION_DISPLACEMENT_DP = "lg_refraction_displacement_dp";
    private static final String KEY_SPECULAR_INTENSITY = "lg_specular_intensity";
    private static final String KEY_AMBIENT_RESPONSE = "lg_ambient_response";
    private static final String KEY_CHROMA_STRENGTH = "lg_chroma_strength";
    private static final String KEY_CHROMA_FULL = "lg_chroma_full";
    private static final String KEY_TOUCH_LENS = "lg_touch_lens";
    private static final String KEY_TOUCH_LENS_SIZE = "lg_touch_lens_size";
    private static final String KEY_TOUCH_LENS_BLUR_DP = "lg_touch_lens_blur_dp";
    private static final String KEY_TOUCH_LENS_TRANSPARENCY = "lg_touch_lens_transparency";

    private static volatile SharedPreferences prefs;

    private HandyGlassConfig() {}

    public static void init(Context context) {
        if (context != null && prefs == null) {
            prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }
    }

    // ---- Patch-time defaults (overridden by Morphe patches if options are customized) ----

    public static int defaultNavBarTransparency() {
        return 25;
    }

    public static int defaultDarkGlassTransparency() {
        return 50;
    }

    public static int defaultLightGlassTransparency() {
        return 60;
    }

    public static boolean defaultEnhancedRefraction() {
        return true;
    }

    public static float defaultBlurRadiusDp() {
        return defaultEnhancedRefraction() ? 1.25f : 16.0f;
    }

    public static float defaultRefractionStrength() {
        return defaultEnhancedRefraction() ? 0.95f : 0.10f;
    }

    public static float defaultRefractionDisplacementDp() {
        return defaultEnhancedRefraction() ? 56.0f : 0.0f;
    }

    public static float defaultSpecularIntensity() {
        return defaultEnhancedRefraction() ? 0.72f : 0.0f;
    }

    public static float defaultAmbientResponse() {
        return defaultEnhancedRefraction() ? 0.48f : 0.20f;
    }

    public static float defaultChromaStrength() {
        return defaultEnhancedRefraction() ? 0.90f : 0.0f;
    }

    public static boolean defaultChromaFull() {
        return defaultEnhancedRefraction();
    }

    public static boolean defaultTouchLensEnabled() {
        return true;
    }

    public static int defaultTouchLensSizePercent() {
        return 100;
    }

    public static float defaultTouchLensBlurDp() {
        return 0.50f;
    }

    public static int defaultTouchLensTransparency() {
        return 100;
    }

    // ---- Runtime getters used by patched DEX hooks ----

    public static float getBlurRadiusDp() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_BLUR_DP, defaultBlurRadiusDp()) : defaultBlurRadiusDp();
        return clamp(value, 0.0f, 32.0f);
    }

    public static int getNavBarTransparency() {
        SharedPreferences p = prefs;
        int value = p != null ? p.getInt(KEY_NAV_BAR_TRANSPARENCY, defaultNavBarTransparency()) : defaultNavBarTransparency();
        return clampInt(value, 0, 100);
    }

    public static int getDarkGlassTransparency() {
        SharedPreferences p = prefs;
        int value = p != null ? p.getInt(KEY_DARK_TRANSPARENCY, defaultDarkGlassTransparency()) : defaultDarkGlassTransparency();
        return clampInt(value, 0, 100);
    }

    public static int getLightGlassTransparency() {
        SharedPreferences p = prefs;
        int value = p != null ? p.getInt(KEY_LIGHT_TRANSPARENCY, defaultLightGlassTransparency()) : defaultLightGlassTransparency();
        return clampInt(value, 0, 100);
    }

    public static float getNavBarAlpha() {
        return (100 - getNavBarTransparency()) / 100.0f;
    }

    public static float getDarkGlassAlpha() {
        return (100 - getDarkGlassTransparency()) / 100.0f;
    }

    public static float getLightGlassAlpha() {
        return (100 - getLightGlassTransparency()) / 100.0f;
    }

    public static float getRefractionStrength() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_REFRACTION_STRENGTH, defaultRefractionStrength()) : defaultRefractionStrength();
        return clamp(value, 0.0f, 1.0f);
    }

    public static float getRefractionFoldStrength() {
        return clamp(getRefractionStrength() * 0.76f, 0.0f, 0.85f);
    }

    /**
     * Kept strictly below 0.375f (= 0.75 * 0.5) so AGSL's `opticalFieldWeight()` stays 0.0 and
     * never morphs the rounded-rect capsule rim/specular silhouette.
     */
    public static float getRefractionHeightFraction() {
        float s = getRefractionStrength();
        if (s <= 0.01f) return 0.0f;
        return clamp(0.18f + 0.17f * s, 0.0f, 0.35f);
    }

    public static float getRefractionDisplacementDp() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_REFRACTION_DISPLACEMENT_DP, defaultRefractionDisplacementDp()) : defaultRefractionDisplacementDp();
        return clamp(value, 0.0f, 100.0f);
    }

    /**
     * Scaled displacement fed into GlassOptics.Clear, capped at 56dp so the refraction never
     * pulls past the capsule's render bounds (which caused the black border and pinched shape).
     */
    public static float getEffectiveRefractionDisplacementDp() {
        float base = getRefractionDisplacementDp();
        float s = getRefractionStrength();
        if (s <= 0.01f || base <= 0.01f) return 0.0f;
        return clamp(base * (0.55f + 0.45f * s), 0.0f, 56.0f);
    }

    /**
     * Preserves Chris Banes' empirical Clear edge refraction curve (`edgeRefractionWidth >= 0`),
     * which clamps displacement at `minSide * 0.5` so the capsule outline never warps or develops
     * a dark cutout border at high settings.
     */
    public static float resolveEdgeRefractionWidthPx(float originalPx) {
        return originalPx;
    }

    public static float getSpecularIntensity() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_SPECULAR_INTENSITY, defaultSpecularIntensity()) : defaultSpecularIntensity();
        return clamp(value, 0.0f, 1.0f);
    }

    public static float getAmbientResponse() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_AMBIENT_RESPONSE, defaultAmbientResponse()) : defaultAmbientResponse();
        return clamp(value, 0.0f, 1.0f);
    }

    public static float getChromaStrength() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_CHROMA_STRENGTH, defaultChromaStrength()) : defaultChromaStrength();
        return clamp(value, 0.0f, 1.0f);
    }

    public static boolean isChromaFull() {
        SharedPreferences p = prefs;
        return p != null ? p.getBoolean(KEY_CHROMA_FULL, defaultChromaFull()) : defaultChromaFull();
    }

    public static boolean isTouchLensEnabled() {
        SharedPreferences p = prefs;
        return p != null ? p.getBoolean(KEY_TOUCH_LENS, defaultTouchLensEnabled()) : defaultTouchLensEnabled();
    }

    public static int getTouchLensSizePercent() {
        SharedPreferences p = prefs;
        int value = p != null ? p.getInt(KEY_TOUCH_LENS_SIZE, defaultTouchLensSizePercent()) : defaultTouchLensSizePercent();
        return clampInt(value, 80, 160);
    }

    public static float getTouchLensBlurDp() {
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_TOUCH_LENS_BLUR_DP, defaultTouchLensBlurDp()) : defaultTouchLensBlurDp();
        return clamp(value, 0.0f, 20.0f);
    }

    public static int getTouchLensTransparency() {
        SharedPreferences p = prefs;
        int value = p != null ? p.getInt(KEY_TOUCH_LENS_TRANSPARENCY, defaultTouchLensTransparency()) : defaultTouchLensTransparency();
        return clampInt(value, 0, 100);
    }

    public static float getChromaModeFloat() {
        return isChromaFull() ? 1.0f : 0.0f;
    }

    public static float getContrast() {
        return getRefractionStrength() > 0.25f ? 0.10f : 0.0f;
    }

    public static float getChromaMultiplier() {
        return 1.0f + getChromaStrength() * 0.24f;
    }

    public static float getContentNormalBlend() {
        return clamp(getSpecularIntensity() * 0.20f, 0.0f, 1.0f);
    }

    public static float getSpecularExponent() {
        return 14.0f;
    }

    public static float getFresnelExponent() {
        return 2.4f;
    }

    // ---- Persistence ----

    public static void save(
            Context context,
            float blurDp,
            int navBarTransparency,
            int darkTransparency,
            int lightTransparency,
            float refractionStrength,
            float refractionDisplacementDp,
            float specularIntensity,
            float ambientResponse,
            float chromaStrength,
            boolean chromaFull,
            boolean touchLensEnabled,
            int touchLensSizePercent,
            float touchLensBlurDp,
            int touchLensTransparency
    ) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .putFloat(KEY_BLUR_DP, clamp(blurDp, 0.0f, 32.0f))
                .putInt(KEY_NAV_BAR_TRANSPARENCY, clampInt(navBarTransparency, 0, 100))
                .putInt(KEY_DARK_TRANSPARENCY, clampInt(darkTransparency, 0, 100))
                .putInt(KEY_LIGHT_TRANSPARENCY, clampInt(lightTransparency, 0, 100))
                .putFloat(KEY_REFRACTION_STRENGTH, clamp(refractionStrength, 0.0f, 1.0f))
                .putFloat(KEY_REFRACTION_DISPLACEMENT_DP, clamp(refractionDisplacementDp, 0.0f, 100.0f))
                .putFloat(KEY_SPECULAR_INTENSITY, clamp(specularIntensity, 0.0f, 1.0f))
                .putFloat(KEY_AMBIENT_RESPONSE, clamp(ambientResponse, 0.0f, 1.0f))
                .putFloat(KEY_CHROMA_STRENGTH, clamp(chromaStrength, 0.0f, 1.0f))
                .putBoolean(KEY_CHROMA_FULL, chromaFull)
                .putBoolean(KEY_TOUCH_LENS, touchLensEnabled)
                .putInt(KEY_TOUCH_LENS_SIZE, clampInt(touchLensSizePercent, 80, 160))
                .putFloat(KEY_TOUCH_LENS_BLUR_DP, clamp(touchLensBlurDp, 0.0f, 20.0f))
                .putInt(KEY_TOUCH_LENS_TRANSPARENCY, clampInt(touchLensTransparency, 0, 100))
                .commit();
    }

    public static void reset(Context context) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .remove(KEY_BLUR_DP)
                .remove(KEY_NAV_BAR_TRANSPARENCY)
                .remove(KEY_DARK_TRANSPARENCY)
                .remove(KEY_LIGHT_TRANSPARENCY)
                .remove(KEY_REFRACTION_STRENGTH)
                .remove(KEY_REFRACTION_DISPLACEMENT_DP)
                .remove(KEY_SPECULAR_INTENSITY)
                .remove(KEY_AMBIENT_RESPONSE)
                .remove(KEY_CHROMA_STRENGTH)
                .remove(KEY_CHROMA_FULL)
                .remove(KEY_TOUCH_LENS)
                .remove(KEY_TOUCH_LENS_SIZE)
                .remove(KEY_TOUCH_LENS_BLUR_DP)
                .remove(KEY_TOUCH_LENS_TRANSPARENCY)
                .commit();
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
