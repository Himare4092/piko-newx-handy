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

    // Per-surface overrides (Reply bar, DM header/chat, Header/App bar band)
    private static final String KEY_REPLY_DARK_TRANSPARENCY = "lg_reply_dark_transparency";
    private static final String KEY_REPLY_LIGHT_TRANSPARENCY = "lg_reply_light_transparency";
    private static final String KEY_REPLY_BLUR_DP = "lg_reply_blur_dp";

    private static final String KEY_DM_DARK_TRANSPARENCY = "lg_dm_dark_transparency";
    private static final String KEY_DM_LIGHT_TRANSPARENCY = "lg_dm_light_transparency";
    private static final String KEY_DM_BLUR_DP = "lg_dm_blur_dp";

    private static final String KEY_HEADER_DARK_TRANSPARENCY = "lg_header_dark_transparency";
    private static final String KEY_HEADER_LIGHT_TRANSPARENCY = "lg_header_light_transparency";
    private static final String KEY_HEADER_BLUR_DP = "lg_header_blur_dp";

    private static final String KEY_HOME_HEADER_DARK_TRANSPARENCY = "lg_home_header_dark_transparency";
    private static final String KEY_HOME_HEADER_LIGHT_TRANSPARENCY = "lg_home_header_light_transparency";
    private static final String KEY_HOME_HEADER_BLUR_DP = "lg_home_header_blur_dp";

    // Per-surface optical overrides (refraction, specular, Fresnel, rainbow chromatic aberration)
    private static final String SUF_REFRACTION_STRENGTH = "_refraction_strength";
    private static final String SUF_REFRACTION_DISPLACEMENT = "_refraction_displacement_dp";
    private static final String SUF_SPECULAR = "_specular_intensity";
    private static final String SUF_AMBIENT = "_ambient_response";
    private static final String SUF_CHROMA = "_chroma_strength";
    private static final String SUF_CHROMA_FULL = "_chroma_full";

    public static final String SURFACE_NAVBAR = "navbar";
    public static final String SURFACE_REPLY = "reply";
    public static final String SURFACE_DM = "dm";
    public static final String SURFACE_HEADER = "header";
    public static final String SURFACE_HOME_HEADER = "home_header";
    public static final String SURFACE_OTHER = "other";

    private static final ThreadLocal<String> ACTIVE_SURFACE = new ThreadLocal<>();

    public static void pushNavBar() {
        ACTIVE_SURFACE.set(SURFACE_NAVBAR);
    }

    public static void pushReply() {
        ACTIVE_SURFACE.set(SURFACE_REPLY);
    }

    public static void pushDm() {
        ACTIVE_SURFACE.set(SURFACE_DM);
    }

    public static void pushHeader() {
        ACTIVE_SURFACE.set(SURFACE_HEADER);
    }

    public static void pushHomeHeader() {
        ACTIVE_SURFACE.set(SURFACE_HOME_HEADER);
    }

    public static void pushSurface(String surface) {
        ACTIVE_SURFACE.set(surface);
    }

    public static void popSurface() {
        ACTIVE_SURFACE.remove();
    }

    public static String getActiveSurface() {
        String s = ACTIVE_SURFACE.get();
        return s != null ? s : SURFACE_OTHER;
    }

    /**
     * Packs a Compose Color (ULong in high 32 bits) for the given surface's dark/light tint alpha.
     * Note: X's `XdsTheme.a` (`v8` in `n0->c`) is `isLight` (`true` = Light mode, `false` = Dark mode).
     */
    public static long getSurfaceTintColor(String surface, boolean isLight) {
        int transparency;
        if (SURFACE_NAVBAR.equals(surface)) {
            transparency = getNavBarTransparency();
        } else {
            transparency = isLight ? getSurfaceLightTransparency(surface) : getSurfaceDarkTransparency(surface);
        }
        int alpha = Math.round(((100 - transparency) / 100.0f) * 255.0f);
        if (alpha < 0) alpha = 0;
        if (alpha > 255) alpha = 255;
        int rgb = isLight ? 0xFFFFFF : 0x000000;
        int argb = (alpha << 24) | rgb;
        return ((long) argb) << 32;
    }

    public static float getSurfaceContrast(String surface) {
        return getSurfaceRefractionStrength(surface) > 0.25f ? 0.10f : 0.0f;
    }

    public static float getSurfaceChromaMultiplier(String surface) {
        return 1.0f + getSurfaceChromaStrength(surface) * 0.24f;
    }

    public static float getSurfaceContentNormalBlend(String surface) {
        return clamp(getSurfaceSpecularIntensity(surface) * 0.20f, 0.0f, 1.0f);
    }

    /**
     * If a per-surface context ("reply", "dm", "header") is active, replaces the Compose ULong
     * Color's alpha byte (bits 56..63) with that surface's configured dark/light transparency.
     */
    public static long resolveTintColor(long originalColor, boolean isDark) {
        String surface = ACTIVE_SURFACE.get();
        if (surface == null) return originalColor;
        int transparency = isDark ? getSurfaceDarkTransparency(surface) : getSurfaceLightTransparency(surface);
        int alpha = Math.round(((100 - transparency) / 100.0f) * 255.0f);
        if (alpha < 0) alpha = 0;
        if (alpha > 255) alpha = 255;
        long rgbMask = 0x00FFFFFFFFFFFFFFL;
        long alphaBits = ((long) alpha) << 56;
        return (originalColor & rgbMask) | alphaBits;
    }

    /**
     * Returns true if the active surface has an explicit per-surface blur override stored in prefs.
     */

    public static float getActiveSurfaceBlurDp() {
        String surface = ACTIVE_SURFACE.get();
        return surface != null ? getSurfaceBlurDp(surface) : getBlurRadiusDp();
    }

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
        String s = ACTIVE_SURFACE.get();
        if (s != null) return getSurfaceSpecularIntensity(s);
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_SPECULAR_INTENSITY, defaultSpecularIntensity()) : defaultSpecularIntensity();
        return clamp(value, 0.0f, 1.0f);
    }

    public static float getAmbientResponse() {
        String s = ACTIVE_SURFACE.get();
        if (s != null) return getSurfaceAmbientResponse(s);
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_AMBIENT_RESPONSE, defaultAmbientResponse()) : defaultAmbientResponse();
        return clamp(value, 0.0f, 1.0f);
    }

    public static float getChromaStrength() {
        String s = ACTIVE_SURFACE.get();
        if (s != null) return getSurfaceChromaStrength(s);
        SharedPreferences p = prefs;
        float value = p != null ? p.getFloat(KEY_CHROMA_STRENGTH, defaultChromaStrength()) : defaultChromaStrength();
        return clamp(value, 0.0f, 1.0f);
    }

    public static boolean isChromaFull() {
        String s = ACTIVE_SURFACE.get();
        if (s != null) return isSurfaceChromaFull(s);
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

    // ---- Per-surface getters (fallback to shared Normal / Blur defaults) ----

    public static int getSurfaceDarkTransparency(String surface) {
        SharedPreferences p = prefs;
        int fallback = getDarkGlassTransparency();
        if (p == null) return fallback;
        String key = surfaceDarkKey(surface);
        return key != null ? clampInt(p.getInt(key, fallback), 0, 100) : fallback;
    }

    public static int getSurfaceLightTransparency(String surface) {
        SharedPreferences p = prefs;
        int fallback = getLightGlassTransparency();
        if (p == null) return fallback;
        String key = surfaceLightKey(surface);
        return key != null ? clampInt(p.getInt(key, fallback), 0, 100) : fallback;
    }

    public static float getSurfaceBlurDp(String surface) {
        if (SURFACE_NAVBAR.equals(surface)) return getBlurRadiusDp();
        SharedPreferences p = prefs;
        float fallback = getBlurRadiusDp();
        if (p == null) return fallback;
        String key = surfaceBlurKey(surface);
        return key != null ? clamp(p.getFloat(key, fallback), 0.0f, 32.0f) : fallback;
    }

    public static float getSurfaceAlpha(String surface, boolean isDark) {
        int transparency = isDark ? getSurfaceDarkTransparency(surface) : getSurfaceLightTransparency(surface);
        return (100 - transparency) / 100.0f;
    }

    public static float getSurfaceRefractionStrength(String surface) {
        SharedPreferences p = prefs;
        float fallback = defaultRefractionStrength();
        if (p != null) {
            fallback = clamp(p.getFloat(KEY_REFRACTION_STRENGTH, fallback), 0.0f, 1.0f);
            String key = surfaceOpticsKey(surface, SUF_REFRACTION_STRENGTH);
            if (key != null && p.contains(key)) {
                return clamp(p.getFloat(key, fallback), 0.0f, 1.0f);
            }
        }
        return fallback;
    }

    public static float getSurfaceRefractionDisplacementDp(String surface) {
        SharedPreferences p = prefs;
        float fallback = defaultRefractionDisplacementDp();
        if (p != null) {
            fallback = clamp(p.getFloat(KEY_REFRACTION_DISPLACEMENT_DP, fallback), 0.0f, 100.0f);
            String key = surfaceOpticsKey(surface, SUF_REFRACTION_DISPLACEMENT);
            if (key != null && p.contains(key)) {
                return clamp(p.getFloat(key, fallback), 0.0f, 100.0f);
            }
        }
        return fallback;
    }

    public static float getSurfaceRefractionFoldStrength(String surface) {
        return clamp(getSurfaceRefractionStrength(surface) * 0.76f, 0.0f, 0.85f);
    }

    public static float getSurfaceRefractionHeightFraction(String surface) {
        float s = getSurfaceRefractionStrength(surface);
        if (s <= 0.01f) return 0.0f;
        return clamp(0.18f + 0.17f * s, 0.0f, 0.35f);
    }

    public static float getSurfaceEffectiveRefractionDisplacementDp(String surface) {
        float base = getSurfaceRefractionDisplacementDp(surface);
        float s = getSurfaceRefractionStrength(surface);
        if (s <= 0.01f || base <= 0.01f) return 0.0f;
        return clamp(base * (0.55f + 0.45f * s), 0.0f, 56.0f);
    }

    public static float getSurfaceSpecularIntensity(String surface) {
        SharedPreferences p = prefs;
        float fallback = defaultSpecularIntensity();
        if (p != null) {
            fallback = clamp(p.getFloat(KEY_SPECULAR_INTENSITY, fallback), 0.0f, 1.0f);
            String key = surfaceOpticsKey(surface, SUF_SPECULAR);
            if (key != null && p.contains(key)) {
                return clamp(p.getFloat(key, fallback), 0.0f, 1.0f);
            }
        }
        return fallback;
    }

    public static float getSurfaceAmbientResponse(String surface) {
        SharedPreferences p = prefs;
        float fallback = defaultAmbientResponse();
        if (p != null) {
            fallback = clamp(p.getFloat(KEY_AMBIENT_RESPONSE, fallback), 0.0f, 1.0f);
            String key = surfaceOpticsKey(surface, SUF_AMBIENT);
            if (key != null && p.contains(key)) {
                return clamp(p.getFloat(key, fallback), 0.0f, 1.0f);
            }
        }
        return fallback;
    }

    public static float getSurfaceChromaStrength(String surface) {
        SharedPreferences p = prefs;
        float fallback = defaultChromaStrength();
        if (p != null) {
            fallback = clamp(p.getFloat(KEY_CHROMA_STRENGTH, fallback), 0.0f, 1.0f);
            String key = surfaceOpticsKey(surface, SUF_CHROMA);
            if (key != null && p.contains(key)) {
                return clamp(p.getFloat(key, fallback), 0.0f, 1.0f);
            }
        }
        return fallback;
    }

    public static boolean isSurfaceChromaFull(String surface) {
        SharedPreferences p = prefs;
        boolean fallback = defaultChromaFull();
        if (p != null) {
            fallback = p.getBoolean(KEY_CHROMA_FULL, fallback);
            String key = surfaceOpticsKey(surface, SUF_CHROMA_FULL);
            if (key != null && p.contains(key)) {
                return p.getBoolean(key, fallback);
            }
        }
        return fallback;
    }

    private static String surfaceOpticsKey(String surface, String suffix) {
        if (SURFACE_REPLY.equals(surface)
                || SURFACE_DM.equals(surface)
                || SURFACE_HEADER.equals(surface)
                || SURFACE_HOME_HEADER.equals(surface)) {
            return "lg_" + surface + suffix;
        }
        return null;
    }

    public static float getActiveSurfaceRefractionStrength() {
        String s = ACTIVE_SURFACE.get();
        return s != null ? getSurfaceRefractionStrength(s) : getRefractionStrength();
    }

    public static float getActiveSurfaceRefractionHeightFraction() {
        String s = ACTIVE_SURFACE.get();
        return s != null ? getSurfaceRefractionHeightFraction(s) : getRefractionHeightFraction();
    }

    public static float getActiveSurfaceEffectiveDisplacementDp() {
        String s = ACTIVE_SURFACE.get();
        return s != null ? getSurfaceEffectiveRefractionDisplacementDp(s) : getEffectiveRefractionDisplacementDp();
    }

    public static float getActiveSurfaceRefractionFoldStrength() {
        String s = ACTIVE_SURFACE.get();
        return s != null ? getSurfaceRefractionFoldStrength(s) : getRefractionFoldStrength();
    }

    /**
     * Returns true if the active surface has an explicit blur or refraction override stored in prefs.
     */
    public static boolean hasActiveSurfaceBlurOverride() {
        String surface = ACTIVE_SURFACE.get();
        if (surface == null) return false;
        SharedPreferences p = prefs;
        if (p == null) return false;
        String blurKey = surfaceBlurKey(surface);
        String refKey = surfaceOpticsKey(surface, SUF_REFRACTION_STRENGTH);
        String dispKey = surfaceOpticsKey(surface, SUF_REFRACTION_DISPLACEMENT);
        return (blurKey != null && p.contains(blurKey))
                || (refKey != null && p.contains(refKey))
                || (dispKey != null && p.contains(dispKey));
    }

    private static String surfaceDarkKey(String surface) {
        if (SURFACE_REPLY.equals(surface)) return KEY_REPLY_DARK_TRANSPARENCY;
        if (SURFACE_DM.equals(surface)) return KEY_DM_DARK_TRANSPARENCY;
        if (SURFACE_HEADER.equals(surface)) return KEY_HEADER_DARK_TRANSPARENCY;
        if (SURFACE_HOME_HEADER.equals(surface)) return KEY_HOME_HEADER_DARK_TRANSPARENCY;
        return null;
    }

    private static String surfaceLightKey(String surface) {
        if (SURFACE_REPLY.equals(surface)) return KEY_REPLY_LIGHT_TRANSPARENCY;
        if (SURFACE_DM.equals(surface)) return KEY_DM_LIGHT_TRANSPARENCY;
        if (SURFACE_HEADER.equals(surface)) return KEY_HEADER_LIGHT_TRANSPARENCY;
        if (SURFACE_HOME_HEADER.equals(surface)) return KEY_HOME_HEADER_LIGHT_TRANSPARENCY;
        return null;
    }

    private static String surfaceBlurKey(String surface) {
        if (SURFACE_REPLY.equals(surface)) return KEY_REPLY_BLUR_DP;
        if (SURFACE_DM.equals(surface)) return KEY_DM_BLUR_DP;
        if (SURFACE_HEADER.equals(surface)) return KEY_HEADER_BLUR_DP;
        if (SURFACE_HOME_HEADER.equals(surface)) return KEY_HOME_HEADER_BLUR_DP;
        return null;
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

    public static void saveNavBar(
            Context context,
            int navBarTransparency,
            boolean touchLensEnabled,
            int touchLensSizePercent,
            float touchLensBlurDp,
            int touchLensTransparency
    ) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .putInt(KEY_NAV_BAR_TRANSPARENCY, clampInt(navBarTransparency, 0, 100))
                .putBoolean(KEY_TOUCH_LENS, touchLensEnabled)
                .putInt(KEY_TOUCH_LENS_SIZE, clampInt(touchLensSizePercent, 80, 160))
                .putFloat(KEY_TOUCH_LENS_BLUR_DP, clamp(touchLensBlurDp, 0.0f, 20.0f))
                .putInt(KEY_TOUCH_LENS_TRANSPARENCY, clampInt(touchLensTransparency, 0, 100))
                .commit();
    }

    public static void saveNavBarFull(
            Context context,
            int navBarTransparency,
            float blurDp,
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
                .putInt(KEY_NAV_BAR_TRANSPARENCY, clampInt(navBarTransparency, 0, 100))
                .putFloat(KEY_BLUR_DP, clamp(blurDp, 0.0f, 32.0f))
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

    public static void resetNavBar(Context context) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .remove(KEY_NAV_BAR_TRANSPARENCY)
                .remove(KEY_BLUR_DP)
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

    public static void saveSurface(
            Context context,
            String surface,
            int darkTransparency,
            int lightTransparency,
            float blurDp,
            float refractionStrength,
            float refractionDisplacementDp,
            float specularIntensity,
            float ambientResponse,
            float chromaStrength,
            boolean chromaFull
    ) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        String darkKey = surfaceDarkKey(surface);
        String lightKey = surfaceLightKey(surface);
        String blurKey = surfaceBlurKey(surface);
        String refKey = surfaceOpticsKey(surface, SUF_REFRACTION_STRENGTH);
        String dispKey = surfaceOpticsKey(surface, SUF_REFRACTION_DISPLACEMENT);
        String specKey = surfaceOpticsKey(surface, SUF_SPECULAR);
        String ambKey = surfaceOpticsKey(surface, SUF_AMBIENT);
        String chromaKey = surfaceOpticsKey(surface, SUF_CHROMA);
        String chromaFullKey = surfaceOpticsKey(surface, SUF_CHROMA_FULL);
        if (darkKey == null || lightKey == null || blurKey == null || refKey == null) return;
        p.edit()
                .putInt(darkKey, clampInt(darkTransparency, 0, 100))
                .putInt(lightKey, clampInt(lightTransparency, 0, 100))
                .putFloat(blurKey, clamp(blurDp, 0.0f, 32.0f))
                .putFloat(refKey, clamp(refractionStrength, 0.0f, 1.0f))
                .putFloat(dispKey, clamp(refractionDisplacementDp, 0.0f, 100.0f))
                .putFloat(specKey, clamp(specularIntensity, 0.0f, 1.0f))
                .putFloat(ambKey, clamp(ambientResponse, 0.0f, 1.0f))
                .putFloat(chromaKey, clamp(chromaStrength, 0.0f, 1.0f))
                .putBoolean(chromaFullKey, chromaFull)
                .commit();
    }

    public static void resetSurface(Context context, String surface) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        String darkKey = surfaceDarkKey(surface);
        String lightKey = surfaceLightKey(surface);
        String blurKey = surfaceBlurKey(surface);
        String refKey = surfaceOpticsKey(surface, SUF_REFRACTION_STRENGTH);
        String dispKey = surfaceOpticsKey(surface, SUF_REFRACTION_DISPLACEMENT);
        String specKey = surfaceOpticsKey(surface, SUF_SPECULAR);
        String ambKey = surfaceOpticsKey(surface, SUF_AMBIENT);
        String chromaKey = surfaceOpticsKey(surface, SUF_CHROMA);
        String chromaFullKey = surfaceOpticsKey(surface, SUF_CHROMA_FULL);
        if (darkKey == null || lightKey == null || blurKey == null || refKey == null) return;
        p.edit()
                .remove(darkKey)
                .remove(lightKey)
                .remove(blurKey)
                .remove(refKey)
                .remove(dispKey)
                .remove(specKey)
                .remove(ambKey)
                .remove(chromaKey)
                .remove(chromaFullKey)
                .commit();
    }

    public static void saveCommonOptics(
            Context context,
            float blurDp,
            int darkTransparency,
            int lightTransparency,
            float refractionStrength,
            float refractionDisplacementDp,
            float specularIntensity,
            float ambientResponse,
            float chromaStrength,
            boolean chromaFull
    ) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .putFloat(KEY_BLUR_DP, clamp(blurDp, 0.0f, 32.0f))
                .putInt(KEY_DARK_TRANSPARENCY, clampInt(darkTransparency, 0, 100))
                .putInt(KEY_LIGHT_TRANSPARENCY, clampInt(lightTransparency, 0, 100))
                .putFloat(KEY_REFRACTION_STRENGTH, clamp(refractionStrength, 0.0f, 1.0f))
                .putFloat(KEY_REFRACTION_DISPLACEMENT_DP, clamp(refractionDisplacementDp, 0.0f, 100.0f))
                .putFloat(KEY_SPECULAR_INTENSITY, clamp(specularIntensity, 0.0f, 1.0f))
                .putFloat(KEY_AMBIENT_RESPONSE, clamp(ambientResponse, 0.0f, 1.0f))
                .putFloat(KEY_CHROMA_STRENGTH, clamp(chromaStrength, 0.0f, 1.0f))
                .putBoolean(KEY_CHROMA_FULL, chromaFull)
                .commit();
    }

    public static void resetCommonOptics(Context context) {
        init(context);
        SharedPreferences p = prefs;
        if (p == null) return;
        p.edit()
                .remove(KEY_BLUR_DP)
                .remove(KEY_DARK_TRANSPARENCY)
                .remove(KEY_LIGHT_TRANSPARENCY)
                .remove(KEY_REFRACTION_STRENGTH)
                .remove(KEY_REFRACTION_DISPLACEMENT_DP)
                .remove(KEY_SPECULAR_INTENSITY)
                .remove(KEY_AMBIENT_RESPONSE)
                .remove(KEY_CHROMA_STRENGTH)
                .remove(KEY_CHROMA_FULL)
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
                .remove(KEY_REPLY_DARK_TRANSPARENCY)
                .remove(KEY_REPLY_LIGHT_TRANSPARENCY)
                .remove(KEY_REPLY_BLUR_DP)
                .remove(KEY_DM_DARK_TRANSPARENCY)
                .remove(KEY_DM_LIGHT_TRANSPARENCY)
                .remove(KEY_DM_BLUR_DP)
                .remove(KEY_HEADER_DARK_TRANSPARENCY)
                .remove(KEY_HEADER_LIGHT_TRANSPARENCY)
                .remove(KEY_HEADER_BLUR_DP)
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
