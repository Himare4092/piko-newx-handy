package app.pikoja.extension.newx;

/**
 * Pure geometry and animation math for the iOS 26-style overflowing Liquid Glass touch/slide lens
 * rendered over NewX's bottom navigation bar.
 */
@SuppressWarnings("unused")
public final class HandyGlassLensBridge {
    private static final float LENS_WIDTH_TAB_MULTIPLIER = 1.24f;
    private static final float LENS_HEIGHT_BAR_MULTIPLIER = 1.34f;
    private static final float MIN_SCALE = 0.86f;

    private static volatile Object clearOpticsPreset;
    private static volatile Object customLensOptics;
    private static final Object[] SURFACE_OPTICS_RING = new Object[32];
    private static int surfaceOpticsCursor = 0;

    private HandyGlassLensBridge() {}

    public static void setClearOpticsPreset(Object preset) {
        clearOpticsPreset = preset;
    }

    public static void setCustomLensOptics(Object optics) {
        customLensOptics = optics;
    }

    public static Object getCustomLensOptics() {
        return customLensOptics;
    }

    public static synchronized void registerSurfaceOptics(String surface, Object optics) {
        if (optics == null) return;
        SURFACE_OPTICS_RING[surfaceOpticsCursor] = optics;
        surfaceOpticsCursor = (surfaceOpticsCursor + 1) % SURFACE_OPTICS_RING.length;
    }

    /**
     * Preserves our dedicated touch-lens and per-surface GlassOptics (with independent blur/refraction)
     * across multiple simultaneous glass pills on screen, while redirecting unhooked X surfaces to Clear.
     */
    public static Object resolveOptics(Object current) {
        if (current != null) {
            if (current == customLensOptics) return current;
            for (int i = 0; i < SURFACE_OPTICS_RING.length; i++) {
                if (SURFACE_OPTICS_RING[i] == current) return current;
            }
        }
        Object clear = clearOpticsPreset;
        return clear != null ? clear : current;
    }

    /**
     * Packs a Compose Color (ULong in high 32 bits) for the lens Layer A tint based on the user's
     * touch lens transparency (100% = fully clear 0L, 0% = opaque dark/light glass tint).
     * Note: `XdsTheme.a` is `isLight` (`true` = Light mode, `false` = Dark mode).
     */
    public static long computeLensTintColor(boolean isLight) {
        int transparency = HandyGlassConfig.getTouchLensTransparency();
        if (transparency >= 100) return 0L;
        int alpha = Math.round(((100 - transparency) / 100.0f) * 255.0f);
        if (alpha <= 0) return 0L;
        if (alpha > 255) alpha = 255;
        int rgb = isLight ? 0xFFFFFF : 0x000000;
        int argb = (alpha << 24) | rgb;
        return ((long) argb) << 32;
    }

    public static float computeLensAlpha(float liftProgress, float expansionProgress) {
        if (!HandyGlassConfig.isTouchLensEnabled()) return 0.0f;
        float lift = clamp01(liftProgress);
        float exp = clamp01(expansionProgress);
        if (lift <= 0.005f || exp <= 0.5f) return 0.0f;
        float liftAlpha = clamp01(lift * 1.45f);
        float expAlpha = clamp01((exp - 0.5f) * 2.0f);
        return liftAlpha * expAlpha;
    }

    public static float computeLensScale(float liftProgress) {
        float lift = clamp01(liftProgress);
        return MIN_SCALE + (1.0f - MIN_SCALE) * lift;
    }

    public static int computeLensWidthPx(int barWidth, int tabCount) {
        if (barWidth <= 0 || tabCount <= 0) return 0;
        float sizeScale = HandyGlassConfig.getTouchLensSizePercent() / 100.0f;
        float tabSlot = (float) barWidth / (float) tabCount;
        int w = Math.round(tabSlot * LENS_WIDTH_TAB_MULTIPLIER * sizeScale);
        if (w < 1) return 1;
        return Math.min(w, barWidth);
    }

    public static int computeLensHeightPx(int barHeight) {
        if (barHeight <= 0) return 0;
        float sizeScale = HandyGlassConfig.getTouchLensSizePercent() / 100.0f;
        int h = Math.round((float) barHeight * LENS_HEIGHT_BAR_MULTIPLIER * sizeScale);
        return Math.max(h, Math.round(barHeight * 0.8f));
    }

    public static int computeLensOffsetX(int barWidth, int lensWidth, int tabCount, float activeTabFloat) {
        if (barWidth <= 0 || lensWidth <= 0 || tabCount <= 0) return 0;
        float maxTab = (float) (tabCount - 1);
        float tab = Float.isNaN(activeTabFloat) || Float.isInfinite(activeTabFloat)
                ? 0.0f
                : Math.max(0.0f, Math.min(maxTab, activeTabFloat));
        float tabSlot = (float) barWidth / (float) tabCount;
        float centerX = (tab + 0.5f) * tabSlot;
        int rawX = Math.round(centerX - lensWidth * 0.5f);
        int edgeOverhang = lensWidth / 12;
        int minX = -edgeOverhang;
        int maxX = barWidth - lensWidth + edgeOverhang;
        if (minX > maxX) return (barWidth - lensWidth) / 2;
        return Math.max(minX, Math.min(maxX, rawX));
    }

    public static int computeLensOffsetY(int barHeight, int lensHeight) {
        return (barHeight - lensHeight) / 2;
    }

    private static float clamp01(float v) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return 0.0f;
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
