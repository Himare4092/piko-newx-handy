package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Logger

private const val ANDROID_MAIN_SCOPE = "Lcom/x/android/main/"
private const val MAIN_SCOPE = "Lcom/x/main/"
private const val ANDROID_HAZE_SCOPE = "Lcom/x/android/haze/"
private const val HAZE_SCOPE = "Lcom/x/haze/"
internal const val HAZE_GLASS_SCOPE = "Ldev/chrisbanes/haze/glass/"
private const val FAB_UI_SCOPE = "Lcom/x/composer/fab/ui/"
internal const val GLASS_UI_SCOPE = "Lcom/x/ui/common/glass/"

internal const val GLASS_BOTTOM_NAV_FLAG = "android_x_lite_glass_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_FLAG = "android_x_lite_persistent_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_DM_FLAG = "android_x_lite_persistent_bottom_nav_dm_enabled"
internal const val HAZE_BLUR_INFRA_FLAG = "x_lite_infra_haze_blur_enabled"
internal const val HAZE_ADAPTIVE_PERF_FLAG = "x_lite_infra_haze_adaptive_performance_enabled"
internal const val LEAN_CLEAR_GLASS_FLAG = "x_android_performance_lean_clear_glass_enabled"
internal const val LEAN_GLASS_HAZE_FLAG = "x_android_performance_lean_media_open_and_glass_haze_enabled"
internal const val LEAN_HOME_HEADER_PILL_HAZE_FLAG = "x_android_performance_lean_home_header_and_pill_haze_enabled"
internal const val QUARTER_RES_CHROME_HAZE_FLAG = "x_android_performance_quarter_res_chrome_haze_enabled"
internal const val LEAN_GLASS_BOTTOM_BAR_LAYERS_FLAG = "x_android_performance_lean_glass_bottom_bar_layers_enabled"
internal const val CACHED_GLASS_RIM_OVERLAY_FLAG = "x_android_performance_cached_glass_rim_and_overlay_enabled"
internal const val COMPOSER_LEAN_GLASS_FLAG = "x_android_performance_composer_lean_frame_one_and_glass_enabled"
internal const val LEAN_EXPANDED_CHROME_FLAG = "x_android_performance_lean_expanded_chrome_enabled"

internal const val GLASS_OPTICS_MARKER = "GlassOptics(refractionStrength="
internal const val RESOLVED_OPTICS_MARKER = "ResolvedGlassOptics(refractionStrength="
internal const val RESOLVED_STYLE_MARKER = "ResolvedGlassStyle(resolvedOptics="
internal const val RESOLVED_OPTICS_FLOAT_FIELD_COUNT = 8
private const val GLASS_BOTTOM_BAR_PRESS_MARKER = "GlassBottomBarPress"

internal val MAIN_LEAN_GLASS_FLAGS = listOf(
    LEAN_GLASS_BOTTOM_BAR_LAYERS_FLAG,
    CACHED_GLASS_RIM_OVERLAY_FLAG,
    COMPOSER_LEAN_GLASS_FLAG,
    LEAN_EXPANDED_CHROME_FLAG,
)

internal val HAZE_LEAN_GLASS_FLAGS = listOf(
    HAZE_ADAPTIVE_PERF_FLAG,
    LEAN_CLEAR_GLASS_FLAG,
    LEAN_GLASS_HAZE_FLAG,
    LEAN_HOME_HEADER_PILL_HAZE_FLAG,
    QUARTER_RES_CHROME_HAZE_FLAG,
)

private val STOCK_CLEAR_BLUR_BITS = java.lang.Float.floatToRawIntBits(1.25f)
private val STOCK_CLEAR_REFRACTION_BITS = java.lang.Float.floatToRawIntBits(0.85f)
private val STOCK_CLEAR_FOLD_BITS = java.lang.Float.floatToRawIntBits(0.76f)
private val STOCK_CLEAR_HEIGHT_FRACTION_BITS = java.lang.Float.floatToRawIntBits(0.35f)
private val STOCK_CLEAR_DISPLACEMENT_BITS = java.lang.Float.floatToRawIntBits(56.0f)

internal const val ENHANCED_REFRACTION_STRENGTH = 0.95f
internal const val ENHANCED_REFRACTION_FOLD_STRENGTH = 0.88f
internal const val ENHANCED_REFRACTION_HEIGHT_FRACTION = 0.42f
internal const val ENHANCED_REFRACTION_DISPLACEMENT_DP = 72.0f

internal const val ENHANCED_SPECULAR_INTENSITY = 0.72f
internal const val ENHANCED_AMBIENT_RESPONSE = 0.48f
internal const val ENHANCED_CHROMATIC_ABERRATION_STRENGTH = 0.90f
internal const val FULL_CHROMATIC_ABERRATION_MODE = 1.0f // ChromaticAberrationMode.Full (7-band spectrum)
internal const val ENHANCED_CONTRAST = 0.10f
internal const val ENHANCED_CHROMA_MULTIPLIER = 1.22f
internal const val ENHANCED_CONTENT_NORMAL_BLEND = 0.14f
internal const val ENHANCED_SPECULAR_EXPONENT = 14.0f
internal const val ENHANCED_FRESNEL_EXPONENT = 2.4f
internal const val RESOLVED_STYLE_FLOAT_FIELD_COUNT = 13
internal const val TRANSLUCENT_FAB_ALPHA = 0.75f

internal const val DEFAULT_NAV_BAR_GLASS_TRANSPARENCY = 25 // X official: 0.75f opacity
internal const val DEFAULT_DARK_GLASS_TRANSPARENCY = 50 // X official: 0.50f opacity
internal const val DEFAULT_LIGHT_GLASS_TRANSPARENCY = 60 // X official: 0.40f opacity

private val DOCK_DEFAULT_ALPHA_BITS = java.lang.Float.floatToRawIntBits(0.75f)
private val NORMAL_DARK_DEFAULT_ALPHA_BITS = java.lang.Float.floatToRawIntBits(0.50f)
private val NORMAL_LIGHT_DEFAULT_ALPHA_BITS = java.lang.Float.floatToRawIntBits(0.40f)
private const val COMPOSE_BLACK_BITS = -0x100000000000000L // 0xff00000000000000
private const val COMPOSE_WHITE_BITS = -0x100000000L // 0xffffffff00000000

internal data class GlassAlphaSlots(
    val dockIndices: List<Int>,
    val normalDarkIndices: List<Int>,
    val normalLightIndices: List<Int>,
)

private val resolvedGlassAlphaSlots = ConcurrentHashMap<String, GlassAlphaSlots>()

internal fun resetGlassAlphaSlotCache() {
    resolvedGlassAlphaSlots.clear()
}

@Suppress("unused")
val liquidGlassNavBarPatch = patch(
    name = "Enable Liquid Glass navigation bar",
    description = "Enables NewX's rounded Liquid Glass bottom navigation bar, adds in-app Handy Settings for live tuning, disables persistent subscreen bottom nav to prevent keyboard overlap, and lets you customize the navigation bar glass transparency.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)
    dependsOn(handySettingsPatch)

    val navBarTransparency by intOption(
        key = "navBarTransparency",
        default = DEFAULT_NAV_BAR_GLASS_TRANSPARENCY,
        values = mapOf(
            "X default (25%)" to 25,
            "Frosted (40%)" to 40,
            "Balanced (55%)" to 55,
            "Clear (70%)" to 70,
            "Crystal clear (85%)" to 85,
        ),
        title = "Navigation bar glass transparency (%)",
        description = "Transparency of the Liquid Glass bottom navigation bar (0 = opaque, 100 = fully clear; X default is 25%).",
        required = true,
    ) { it != null && it in 0..100 }

    val keepNavBarExpanded by booleanOption(
        key = "keepNavBarExpanded",
        default = false,
        title = "Keep navigation bar expanded while scrolling",
        description = "Prevents the Liquid Glass navigation bar from collapsing into the bottom-left pill when scrolling the timeline.",
        required = true,
    )

    val enhancedRefraction by booleanOption(
        key = "enhancedRefraction",
        default = true,
        title = "Enhanced optical refraction & prismatic rim",
        description = "Disables lean glass performance downgrades and boosts lens refraction and prismatic rainbow chromatic aberration (iOS 26 style).",
        required = true,
    )

    val translucentPostButton by booleanOption(
        key = "translucentPostButton",
        default = true,
        title = "Translucent glass-style Post (+) button",
        description = "Makes the floating Post (+) button semi-translucent so the timeline softly shows through behind it.",
        required = true,
    )

    execute {
        val logger = Logger.getLogger("LiquidGlassNavBarPatch")
        val targetTransparency = navBarTransparency ?: DEFAULT_NAV_BAR_GLASS_TRANSPARENCY
        val alwaysExpanded = keepNavBarExpanded == true
        val enableEnhancedRefraction = enhancedRefraction != false
        val enableTranslucentFab = translucentPostButton != false

        val glassBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavDmTargets = mutableListOf<Pair<ClassDef, String>>()
        val leanFlagTargets = mutableListOf<Triple<ClassDef, String, String>>()
        val hazeBlurTargets = mutableListOf<Pair<ClassDef, String>>()
        val glassPaletteTargets = mutableListOf<ClassDef>()
        val bottomBarVariantTargets = mutableListOf<Pair<ClassDef, String>>()
        val expansionCheckTargets = mutableListOf<Pair<ClassDef, String>>()
        val samsungLiftInPlaceTargets = mutableListOf<Pair<ClassDef, String>>()
        val hazeAllClasses = mutableListOf<ClassDef>()
        val hazeGlassClasses = mutableListOf<ClassDef>()
        val surfaceCandidateClasses = mutableListOf<ClassDef>()
        val glassUiClasses = mutableListOf<ClassDef>()
        var glassOpticsClass: ClassDef? = null
        var resolvedOpticsClass: ClassDef? = null
        var resolvedStyleClass: ClassDef? = null
        var fabRendererRef: MethodReference? = null
        var colorCopyRef: MethodReference? = null

        classDefForEach { classDef ->
            val type = classDef.type
            when {
                type.startsWith(ANDROID_MAIN_SCOPE) || type.startsWith(MAIN_SCOPE) -> {
                    for (method in classDef.methods) {
                        val key = methodKey(method)
                        if (methodContainsString(method, GLASS_BOTTOM_NAV_FLAG)) {
                            glassBottomNavTargets.add(classDef to key)
                        }
                        if (methodContainsString(method, PERSISTENT_BOTTOM_NAV_FLAG)) {
                            persistentBottomNavTargets.add(classDef to key)
                        }
                        if (methodContainsString(method, PERSISTENT_BOTTOM_NAV_DM_FLAG)) {
                            persistentBottomNavDmTargets.add(classDef to key)
                        }
                        for (leanFlag in MAIN_LEAN_GLASS_FLAGS) {
                            if (methodReadsFeatureFlagBoolean(method, leanFlag)) {
                                leanFlagTargets.add(Triple(classDef, key, leanFlag))
                            }
                        }
                    }
                }

                type.startsWith(ANDROID_HAZE_SCOPE) || type.startsWith(HAZE_SCOPE) -> {
                    for (method in classDef.methods) {
                        val key = methodKey(method)
                        if (methodReadsFeatureFlagBoolean(method, HAZE_BLUR_INFRA_FLAG)) {
                            hazeBlurTargets.add(classDef to key)
                        }
                        for (leanFlag in HAZE_LEAN_GLASS_FLAGS) {
                            if (methodReadsFeatureFlagBoolean(method, leanFlag)) {
                                leanFlagTargets.add(Triple(classDef, key, leanFlag))
                            }
                        }
                    }
                }

                isGlassPaletteClass(classDef) -> {
                    resolveGlassAlphaSlots(classDef)
                    glassPaletteTargets.add(classDef)
                    if (colorCopyRef == null) {
                        colorCopyRef = findComposeColorCopyRef(classDef)
                    }
                }

                type.startsWith("Lcom/x/composer/minimal/") || type.startsWith("Lcom/x/dm/") -> {
                    surfaceCandidateClasses.add(classDef)
                }

                type.startsWith(GLASS_UI_SCOPE) -> {
                    glassUiClasses.add(classDef)
                    surfaceCandidateClasses.add(classDef)
                    findGlassBottomBarExpansionCheck(classDef)?.let { key ->
                        expansionCheckTargets.add(classDef to key)
                    }
                    for (method in classDef.methods) {
                        val key = methodKey(method)
                        if (methodContainsSamsungLiftCheck(method)) {
                            samsungLiftInPlaceTargets.add(classDef to key)
                        }
                        if (methodContainsString(method, GLASS_BOTTOM_BAR_PRESS_MARKER)) {
                            bottomBarVariantTargets.add(classDef to key)
                        }
                    }
                }

                type.startsWith(HAZE_GLASS_SCOPE) -> {
                    hazeAllClasses.add(classDef)
                    hazeGlassClasses.add(classDef)
                    if (glassOpticsClass == null && classToStringContains(classDef, GLASS_OPTICS_MARKER)) {
                        glassOpticsClass = classDef
                    }
                    if (resolvedOpticsClass == null && classToStringContains(classDef, RESOLVED_OPTICS_MARKER)) {
                        resolvedOpticsClass = classDef
                    }
                    if (resolvedStyleClass == null && classToStringContains(classDef, RESOLVED_STYLE_MARKER)) {
                        resolvedStyleClass = classDef
                    }
                }

                type.startsWith("Ldev/chrisbanes/haze/") -> {
                    hazeAllClasses.add(classDef)
                }

                type.startsWith(FAB_UI_SCOPE) && fabRendererRef == null -> {
                    fabRendererRef = findFabRendererCall(classDef)
                }
            }
        }

        if (glassBottomNavTargets.isEmpty()) {
            throw PatchException(
                "Could not find Liquid Glass bottom navigation bar flag ($GLASS_BOTTOM_NAV_FLAG).",
            )
        }

        var glassNavPatched = 0
        for ((classDef, key) in glassBottomNavTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (!patchFeatureFlagReadToBoolean(method, GLASS_BOTTOM_NAV_FLAG, true)) {
                throw PatchException("Could not patch $GLASS_BOTTOM_NAV_FLAG read in ${classDef.type}->$key")
            }
            glassNavPatched++
        }

        // Optional: removed in NewX 12.53.0+, still present in earlier builds (e.g. 12.48.x).
        var persistentNavPatched = 0
        for ((classDef, key) in persistentBottomNavTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchFeatureFlagReadToBoolean(method, PERSISTENT_BOTTOM_NAV_FLAG, false)) {
                persistentNavPatched++
            }
        }

        var persistentDmNavPatched = 0
        for ((classDef, key) in persistentBottomNavDmTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchFeatureFlagReadToBoolean(method, PERSISTENT_BOTTOM_NAV_DM_FLAG, false)) {
                persistentDmNavPatched++
            }
        }

        var hazeBlurPatched = 0
        for ((classDef, key) in hazeBlurTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchFeatureFlagReadToBoolean(method, HAZE_BLUR_INFRA_FLAG, true)) {
                hazeBlurPatched++
            }
        }

        classDefByOrNull(HANDY_GLASS_CONFIG_TYPE)?.let { configCd ->
            val mutConfig = mutableClassDefBy(configCd)
            patchHandyConfigIntDefault(mutConfig, "defaultNavBarTransparency", targetTransparency)
            patchHandyConfigBooleanDefault(mutConfig, "defaultEnhancedRefraction", enableEnhancedRefraction)
        }

        var bottomBarVariantPatched = 0
        var touchLensPatched = 0
        var perSurfaceHooksPatched = 0
        for ((classDef, key) in bottomBarVariantTargets) {
            val mutClass = mutableClassDefBy(classDef)
            val method = mutClass.methods.first { methodKey(it) == key }
            bottomBarVariantPatched += patchBottomBarVariantToDock(method)

            val graphicsFnCd = classDefByOrNull(HANDY_LENS_GRAPHICS_FN_TYPE)
            val placeFnCd = classDefByOrNull(HANDY_LENS_PLACE_FN_TYPE)
            val layoutFnCd = classDefByOrNull(HANDY_LENS_LAYOUT_FN_TYPE)
            val styleFnCd = classDefByOrNull(HANDY_LENS_STYLE_FN_TYPE)
            val surfaceStyleFnCd = classDefByOrNull(HANDY_SURFACE_STYLE_FN_TYPE)
            if (touchLensPatched == 0 && graphicsFnCd != null && placeFnCd != null &&
                layoutFnCd != null && styleFnCd != null && surfaceStyleFnCd != null
            ) {
                val lensRefs = discoverTouchLensRefs(
                    glassBottomBarClass = classDef,
                    glassBottomBarMethod = method,
                    classByType = { t -> classDefByOrNull(t) },
                    hazeClasses = hazeAllClasses,
                )
                if (lensRefs != null && installTouchLensOverlay(
                        refs = lensRefs,
                        glassBottomBarClass = mutClass,
                        glassBottomBarMethod = method,
                        graphicsFnClass = mutableClassDefBy(graphicsFnCd),
                        placeFnClass = mutableClassDefBy(placeFnCd),
                        layoutFnClass = mutableClassDefBy(layoutFnCd),
                        styleFnClass = mutableClassDefBy(styleFnCd),
                    )
                ) {
                    touchLensPatched++
                    wireHandySurfaceStyleFn(lensRefs, mutableClassDefBy(surfaceStyleFnCd))
                    val applySurfaceStyleRef = addHandyApplySurfaceStyleMethod(lensRefs, mutClass)
                    val n0Type = lensRefs.transparentStyleFactoryRef.definingClass
                    classDefByOrNull(n0Type)?.let { n0Cd ->
                        if (patchN0CSurfaceHooks(mutableClassDefBy(n0Cd), applySurfaceStyleRef, lensRefs.glassStyleType)) {
                            for (callerCd in surfaceCandidateClasses) {
                                val surface = surfaceKeyForCallerType(callerCd.type, classDef.type, n0Type) ?: continue
                                val hasCall = callerCd.methods.any { m ->
                                    m.implementation?.instructions?.any { insn ->
                                        val r = (insn as? ReferenceInstruction)?.reference as? MethodReference
                                        r != null && isN0GlassModifierCall(r, n0Type)
                                    } == true
                                }
                                if (!hasCall) continue
                                val callerMut = mutableClassDefBy(callerCd)
                                for (m in callerMut.methods) {
                                    perSurfaceHooksPatched += wrapN0CallsWithSurface(m, n0Type, surface)
                                }
                            }
                        }
                    }
                    for (glassCd in glassUiClasses) {
                        if (glassCd.type == n0Type) continue
                        if (patchHomeTopBarSurfaceHook(mutableClassDefBy(glassCd), applySurfaceStyleRef, lensRefs.glassStyleType)) {
                            perSurfaceHooksPatched++
                            break
                        }
                    }
                }
            }
        }

        var expansionPatched = 0
        if (alwaysExpanded) {
            if (expansionCheckTargets.isEmpty()) {
                throw PatchException(
                    "Could not find Liquid Glass bottom navigation bar expansion state in $GLASS_UI_SCOPE.",
                )
            }
            for ((classDef, key) in expansionCheckTargets) {
                val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
                patchMethodToReturnTrue(method)
                expansionPatched++
            }
        }

        var moveToTabPatched = 0
        for ((classDef, key) in samsungLiftInPlaceTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchSamsungCheckToFalse(method)) {
                moveToTabPatched++
            }
        }

        var leanOffPatched = 0
        var opticsBoosted = 0
        var opticsRedirected = 0
        var styleFieldsBoosted = 0
        for ((classDef, key, leanFlag) in leanFlagTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchFeatureFlagReadToBoolean(method, leanFlag, false)) {
                leanOffPatched++
            }
        }

        val opticsCd = glassOpticsClass
            ?: throw PatchException("Could not find GlassOptics class in $HAZE_GLASS_SCOPE.")
        val clearFieldRef = findClearGlassOpticsField(opticsCd)
            ?: throw PatchException("Could not find GlassOptics.Clear preset field in ${opticsCd.type}.")
        opticsBoosted += boostClearGlassOpticsClinit(mutableClassDefBy(opticsCd))

        for (hazeCd in hazeGlassClasses) {
            if (hazeCd.type == opticsCd.type) continue
            if (classReadsExternalOpticsField(hazeCd, clearFieldRef.type)) {
                opticsRedirected += redirectGlassOpticsReadsToClear(mutableClassDefBy(hazeCd), clearFieldRef)
            }
        }
        if (opticsRedirected == 0) {
            throw PatchException("Could not redirect GlassOptics resolution to GlassOptics.Clear.")
        }

        // Per-surface optical/specular/rainbow properties are now written directly onto GlassStyleValues
        // by HandySurfaceStyleFn & HandyLensStyleFn (instead of globally overwriting ResolvedGlassStyle),
        // so each surface (NavBar, Reply bar, DM header, Header/App bar) renders independently!
        styleFieldsBoosted = perSurfaceHooksPatched

        val resolvedOpticsCd = resolvedOpticsClass
            ?: throw PatchException("Could not find ResolvedGlassOptics class in $HAZE_GLASS_SCOPE.")
        if (patchResolvedOpticsEdgeWidthMode(mutableClassDefBy(resolvedOpticsCd)) == 0) {
            throw PatchException("Could not hook ResolvedGlassOptics edgeRefractionWidthPx.")
        }

        var fabPatched = 0
        val resolvedFabRef = fabRendererRef
        val resolvedColorCopyRef = colorCopyRef
        if (enableTranslucentFab && resolvedFabRef != null && resolvedColorCopyRef != null) {
            val targetClass = mutableClassDefBy(resolvedFabRef.definingClass)
            val fabMethod = targetClass.methods.firstOrNull { m ->
                m.name == resolvedFabRef.name &&
                    m.returnType == resolvedFabRef.returnType &&
                    m.parameterTypes == resolvedFabRef.parameterTypes
            }
            if (fabMethod != null && patchFabContainerAlpha(fabMethod, resolvedColorCopyRef, TRANSLUCENT_FAB_ALPHA)) {
                fabPatched++
            }
        }

        logger.info(
            "Enable Liquid Glass navigation bar applied: glassBottomNav=$glassNavPatched, " +
                "persistentNavOff=$persistentNavPatched, persistentDmNavOff=$persistentDmNavPatched, " +
                "hazeBlur=$hazeBlurPatched, navBarTransparencyDefault=$targetTransparency% " +
                "(barDockVariant=$bottomBarVariantPatched, touchLens=$touchLensPatched, perSurfaceHooks=$perSurfaceHooksPatched), " +
                "keepExpanded=$alwaysExpanded (patched=$expansionPatched), moveToTab=$moveToTabPatched, " +
                "enhancedRefractionDefault=$enableEnhancedRefraction " +
                "(leanOff=$leanOffPatched, clearOptics=$opticsBoosted, opticsRedirect=$opticsRedirected, styleFields=$styleFieldsBoosted), " +
                "translucentFab=$enableTranslucentFab (patched=$fabPatched).",
        )
    }
}

internal fun patchMethodToReturnTrue(method: MutableMethod) {
    method.addInstructions(
        0,
        listOf(
            BuilderInstruction11n(Opcode.CONST_4, 0, 1),
            BuilderInstruction11x(Opcode.RETURN, 0),
        ),
    )
}

/**
 * Identifies the `GlassBottomBarExpansionState` helper class in `Lcom/x/ui/common/glass/`
 * (holding a `MutableState<Boolean>` + `Lcom/x/navigation/` tab + `Function0<Boolean>`),
 * and returns the `methodKey` of its `isExpanded(): Boolean` method (`h1->a()Z` in 12.53.0).
 */
internal fun findGlassBottomBarExpansionCheck(classDef: ClassDef): String? {
    if (!classDef.type.startsWith(GLASS_UI_SCOPE)) return null
    val hasNavTabCtor = classDef.methods.any { m ->
        m.name == "<init>" &&
            m.parameterTypes.size == 3 &&
            m.parameterTypes.any { it.toString().startsWith("Landroidx/compose/runtime/") } &&
            m.parameterTypes.any { it.toString().startsWith("Lcom/x/navigation/") }
    }
    if (!hasNavTabCtor) return null

    // Find the sibling expand() method that calls `isExpanded()Z` and sets MutableState to Boolean.TRUE.
    for (method in classDef.methods) {
        if (method.parameterTypes.isNotEmpty() || method.returnType != "Z") continue
        val instructions = method.implementation?.instructions ?: continue
        var selfBoolCallKey: String? = null
        var readsBooleanTrue = false
        var callsSetValue = false

        for (insn in instructions) {
            val ref = (insn as? ReferenceInstruction)?.reference ?: continue
            when (ref) {
                is MethodReference -> {
                    if (ref.definingClass == classDef.type &&
                        ref.parameterTypes.isEmpty() &&
                        ref.returnType == "Z" &&
                        ref.name != method.name
                    ) {
                        selfBoolCallKey = "${ref.name}()Z"
                    }
                    if (ref.name == "setValue" &&
                        ref.parameterTypes == listOf("Ljava/lang/Object;") &&
                        ref.returnType == "V"
                    ) {
                        callsSetValue = true
                    }
                }
                is FieldReference -> {
                    if (ref.definingClass == "Ljava/lang/Boolean;" && ref.name == "TRUE") {
                        readsBooleanTrue = true
                    }
                }
            }
        }

        if (selfBoolCallKey != null && readsBooleanTrue && callsSetValue) {
            return selfBoolCallKey
        }
    }
    return null
}

internal fun transparencyToAlpha(transparencyPercent: Int): Float =
    ((100 - transparencyPercent.coerceIn(0, 100)) / 100f)

/**
 * Matches Liquid Glass palette classes inside `Lcom/x/ui/common/glass/` whose `<clinit>` builds
 * Dark (Black) and Light (White) glass tints via `Color.copy(alpha, color)`.
 * Remains stable even if another patch has already overwritten one of the float alpha constants.
 */
internal fun isGlassPaletteClass(classDef: ClassDef): Boolean {
    if (!classDef.type.startsWith(GLASS_UI_SCOPE)) return false
    val clinit = classDef.methods.firstOrNull {
        it.name == "<clinit>" && it.parameterTypes.isEmpty() && it.returnType == "V"
    } ?: return false
    val instructions = clinit.implementation?.instructions ?: return false

    var hasBlack = false
    var hasWhite = false
    var hasColorCopy = false
    for (insn in instructions) {
        when (insn.opcode) {
            Opcode.CONST_WIDE_HIGH16, Opcode.CONST_WIDE, Opcode.CONST_WIDE_32 -> {
                val lit = (insn as? WideLiteralInstruction)?.wideLiteral ?: continue
                if (lit == COMPOSE_BLACK_BITS) hasBlack = true
                if (lit == COMPOSE_WHITE_BITS) hasWhite = true
            }
            Opcode.INVOKE_STATIC -> {
                val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (ref.parameterTypes == listOf("F", "J") && ref.returnType == "J" &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/graphics/")
                ) {
                    hasColorCopy = true
                }
            }
            else -> Unit
        }
    }
    return hasBlack && hasWhite && hasColorCopy
}

/**
 * Resolves and caches the `<clinit>` instruction indices for Dock (`0.75f`), Normal Dark (`0.50f`),
 * and Normal Light (`0.40f`) glass tint alphas before any patch mutates them.
 */
internal fun resolveGlassAlphaSlots(classDef: ClassDef): GlassAlphaSlots {
    return resolvedGlassAlphaSlots.computeIfAbsent(classDef.type) {
        val clinit = classDef.methods.firstOrNull {
            it.name == "<clinit>" && it.parameterTypes.isEmpty() && it.returnType == "V"
        } ?: return@computeIfAbsent GlassAlphaSlots(emptyList(), emptyList(), emptyList())

        val dock = mutableListOf<Int>()
        val normalDark = mutableListOf<Int>()
        val normalLight = mutableListOf<Int>()

        clinit.implementation?.instructions?.forEachIndexed { index, insn ->
            if (insn.opcode != Opcode.CONST && insn.opcode != Opcode.CONST_HIGH16) return@forEachIndexed
            val bits = (insn as? NarrowLiteralInstruction)?.narrowLiteral ?: return@forEachIndexed
            when (bits) {
                DOCK_DEFAULT_ALPHA_BITS -> dock.add(index)
                NORMAL_DARK_DEFAULT_ALPHA_BITS -> normalDark.add(index)
                NORMAL_LIGHT_DEFAULT_ALPHA_BITS -> normalLight.add(index)
            }
        }

        GlassAlphaSlots(dock, normalDark, normalLight)
    }
}

internal fun replaceFloatConstantsAt(
    method: MutableMethod,
    indices: List<Int>,
    newFloatValue: Float,
): Int {
    val instructions = method.implementation?.instructions ?: return 0
    val rawBits = java.lang.Float.floatToRawIntBits(newFloatValue)
    var count = 0
    for (index in indices) {
        val existing = instructions.getOrNull(index) as? OneRegisterInstruction ?: continue
        method.replaceInstruction(
            index,
            BuilderInstruction31i(Opcode.CONST, existing.registerA, rawBits),
        )
        count++
    }
    return count
}

internal fun methodContainsSamsungLiftCheck(method: Method): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    var hasSamsung = false
    var hasEqualsIgnoreCase = false
    for (insn in instructions) {
        val ref = (insn as? ReferenceInstruction)?.reference ?: continue
        if (ref is StringReference && ref.string.equals("samsung", ignoreCase = true)) {
            hasSamsung = true
        } else if (ref is MethodReference && ref.definingClass == "Ljava/lang/String;" && ref.name == "equalsIgnoreCase") {
            hasEqualsIgnoreCase = true
        }
    }
    return hasSamsung && hasEqualsIgnoreCase
}

internal fun patchSamsungCheckToFalse(method: MutableMethod): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    val insertPoints = mutableListOf<Pair<Int, Int>>()
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST_STRING && insn.opcode != Opcode.CONST_STRING_JUMBO) continue
        val strRef = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (!strRef.string.equals("samsung", ignoreCase = true)) continue

        val windowEnd = minOf(instructions.size - 1, i + 4)
        for (j in (i + 1)..windowEnd) {
            val call = instructions[j]
            if (call.opcode != Opcode.INVOKE_VIRTUAL) continue
            val mRef = (call as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if (mRef.definingClass != "Ljava/lang/String;" || mRef.name != "equalsIgnoreCase") continue
            val moveResult = instructions.getOrNull(j + 1) ?: continue
            if (moveResult.opcode != Opcode.MOVE_RESULT) continue
            val reg = (moveResult as OneRegisterInstruction).registerA
            insertPoints.add((j + 2) to reg)
            break
        }
    }
    for ((idx, reg) in insertPoints.sortedByDescending { it.first }) {
        method.addInstruction(idx, constZeroInstruction(reg))
    }
    return insertPoints.isNotEmpty()
}

internal fun classToStringContains(classDef: ClassDef, marker: String): Boolean {
    val toStringMethod = classDef.methods.firstOrNull {
        it.name == "toString" && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
    } ?: return false
    return methodContainsString(toStringMethod, marker)
}

/**
 * Returns `true` iff [method] loads [flagName], invokes `getBoolean`/`peekBoolean(...)Z`, and
 * captures the boolean result via `move-result` (skipping void exposure-only `getBoolean` calls).
 */
internal fun methodReadsFeatureFlagBoolean(method: Method, flagName: String): Boolean {
    val instructions = method.implementation?.instructions?.toList() ?: return false
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST_STRING && insn.opcode != Opcode.CONST_STRING_JUMBO) continue
        val strRef = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (strRef.string != flagName) continue

        val windowEnd = minOf(instructions.size - 1, i + 8)
        for (j in (i + 1)..windowEnd) {
            val call = instructions[j]
            if (
                call.opcode != Opcode.INVOKE_INTERFACE &&
                call.opcode != Opcode.INVOKE_VIRTUAL &&
                call.opcode != Opcode.INVOKE_INTERFACE_RANGE &&
                call.opcode != Opcode.INVOKE_VIRTUAL_RANGE
            ) {
                continue
            }
            val mRef = (call as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if ((mRef.name != "getBoolean" && mRef.name != "peekBoolean") || mRef.returnType != "Z") continue
            if (instructions.getOrNull(j + 1)?.opcode == Opcode.MOVE_RESULT) return true
        }
    }
    return false
}

/**
 * Switches `GlassBottomBar` (`c->c`) from `GlassVariant.Normal` to `GlassVariant.Dock` when the user
 * specifies a custom `navBarTransparency`, so the 5-tab bar uses the Dock alpha independently of
 * non-navigation-bar `Normal` glass pills.
 */
internal fun patchBottomBarVariantToDock(method: MutableMethod): Int {
    val instructions = method.implementation?.instructions ?: return 0
    var patched = 0
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.SGET_OBJECT) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass.startsWith(GLASS_UI_SCOPE) &&
            fRef.type == fRef.definingClass &&
            fRef.name == "Normal"
        ) {
            val regA = (insn as OneRegisterInstruction).registerA
            method.replaceInstruction(
                i,
                BuilderInstruction21c(
                    Opcode.SGET_OBJECT,
                    regA,
                    ImmutableFieldReference(fRef.definingClass, "Dock", fRef.type),
                ),
            )
            patched++
        }
    }
    return patched
}

/**
 * Finds `GlassOptics.Clear` (`y0->j:Ldev/chrisbanes/haze/glass/y0;`), the second static `GlassOptics`
 * preset initialized in `GlassOptics.<clinit>` after `GlassOptics.Regular` (`y0->i`).
 */
internal fun findClearGlassOpticsField(opticsClass: ClassDef): FieldReference? {
    val clinit = opticsClass.methods.firstOrNull {
        it.name == "<clinit>" && it.parameterTypes.isEmpty() && it.returnType == "V"
    } ?: return null
    val instructions = clinit.implementation?.instructions ?: return null
    val presetFields = mutableListOf<FieldReference>()
    for (insn in instructions) {
        if (insn.opcode != Opcode.SPUT_OBJECT) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass == opticsClass.type && fRef.type == opticsClass.type) {
            presetFields.add(fRef)
        }
    }
    return presetFields.getOrNull(1) ?: presetFields.lastOrNull()
}

/**
 * Wires `GlassOptics.Clear`'s blur & refraction parameters in `<clinit>` (between `Regular`'s
 * `sput-object` and `Clear`'s `sput-object`) to read dynamically from `HandyGlassConfig`.
 */
internal fun boostClearGlassOpticsClinit(
    mutableOpticsClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
): Int {
    val clinit = mutableOpticsClass.methods.firstOrNull {
        it.name == "<clinit>" && it.parameterTypes.isEmpty() && it.returnType == "V"
    } ?: return 0
    val instructions = clinit.implementation?.instructions ?: return 0

    val sputIndices = mutableListOf<Int>()
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.SPUT_OBJECT) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass == mutableOpticsClass.type && fRef.type == mutableOpticsClass.type) {
            sputIndices.add(i)
        }
    }
    if (sputIndices.size < 2) return 0

    val startIdx = sputIndices[0] + 1
    val endIdx = sputIndices[1]
    val replacements = mutableListOf<Triple<Int, Int, MethodReference>>()
    for (i in startIdx until endIdx) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST && insn.opcode != Opcode.CONST_HIGH16) continue
        val bits = (insn as? NarrowLiteralInstruction)?.narrowLiteral ?: continue
        val getterName = when (bits) {
            STOCK_CLEAR_BLUR_BITS -> "getBlurRadiusDp"
            STOCK_CLEAR_REFRACTION_BITS -> "getRefractionStrength"
            STOCK_CLEAR_FOLD_BITS -> "getRefractionFoldStrength"
            STOCK_CLEAR_HEIGHT_FRACTION_BITS -> "getRefractionHeightFraction"
            STOCK_CLEAR_DISPLACEMENT_BITS -> "getEffectiveRefractionDisplacementDp"
            else -> null
        } ?: continue
        val regA = (insn as OneRegisterInstruction).registerA
        replacements.add(Triple(i, regA, handyGlassFloatGetter(getterName)))
    }
    var patched = 0
    // Record GlassOptics.Clear in HandyGlassLensBridge right after sput-object Clear
    val clearSputIdx = sputIndices[1]
    val clearReg = (instructions[clearSputIdx] as OneRegisterInstruction).registerA
    val setClearPresetRef = ImmutableMethodReference(
        HANDY_GLASS_LENS_BRIDGE_TYPE,
        "setClearOpticsPreset",
        listOf("Ljava/lang/Object;"),
        "V",
    )
    val setClearInsn = if (clearReg < 16) {
        BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, clearReg, 0, 0, 0, 0, setClearPresetRef)
    } else {
        com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc(
            Opcode.INVOKE_STATIC_RANGE,
            clearReg,
            1,
            setClearPresetRef,
        )
    }
    clinit.addInstruction(clearSputIdx + 1, setClearInsn)

    for ((idx, regA, getterRef) in replacements.sortedByDescending { it.first }) {
        clinit.replaceInstruction(
            idx,
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getterRef),
        )
        clinit.addInstruction(
            idx + 1,
            BuilderInstruction11x(Opcode.MOVE_RESULT, regA),
        )
        patched++
    }
    return patched
}

internal fun classReadsExternalOpticsField(classDef: ClassDef, opticsType: String): Boolean {
    for (method in classDef.methods) {
        if (isDataObjectBoilerplateMethod(method.name)) continue
        val instructions = method.implementation?.instructions ?: continue
        for (insn in instructions) {
            if (insn.opcode != Opcode.IGET_OBJECT) continue
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.type == opticsType && fRef.definingClass != classDef.type) return true
        }
    }
    return false
}

/**
 * Replaces `iget-object vA, vB, <GlassStyleValues>-><optics>:<GlassOptics>` reads in Haze Glass
 * style resolvers (`n1->x`, `y1->E`) with `sget-object vA, <GlassOptics>->Clear:<GlassOptics>`,
 * overriding X's zero-displacement `16.dp` frosted blur with Clear Liquid Glass optics.
 */
internal fun redirectGlassOpticsReadsToClear(
    mutableClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
    clearOpticsField: FieldReference,
): Int {
    val resolveRef = ImmutableMethodReference(
        HANDY_GLASS_LENS_BRIDGE_TYPE,
        "resolveOptics",
        listOf("Ljava/lang/Object;"),
        "Ljava/lang/Object;",
    )
    val opticsTypeRef = com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference(clearOpticsField.type)
    var patched = 0
    for (method in mutableClass.methods) {
        if (isDataObjectBoilerplateMethod(method.name)) continue
        val instructions = method.implementation?.instructions ?: continue
        val insertPoints = mutableListOf<Pair<Int, Int>>()
        for (i in instructions.indices) {
            val insn = instructions[i]
            if (insn.opcode != Opcode.IGET_OBJECT) continue
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.type == clearOpticsField.type && fRef.definingClass != mutableClass.type) {
                val regA = (insn as TwoRegisterInstruction).registerA
                insertPoints.add((i + 1) to regA)
            }
        }
        for ((idx, regA) in insertPoints.sortedByDescending { it.first }) {
            val callInsn = if (regA < 16) {
                BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, regA, 0, 0, 0, 0, resolveRef)
            } else {
                com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc(
                    Opcode.INVOKE_STATIC_RANGE,
                    regA,
                    1,
                    resolveRef,
                )
            }
            method.addInstructions(
                idx,
                listOf(
                    callInsn,
                    BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, regA),
                    BuilderInstruction21c(Opcode.CHECK_CAST, regA, opticsTypeRef),
                ),
            )
            patched++
        }
    }
    return patched
}

private fun isDataObjectBoilerplateMethod(name: String): Boolean =
    name == "<init>" || name == "<clinit>" || name == "equals" || name == "hashCode" || name == "toString"

/**
 * Returns the distinct `:F` fields written in `<init>` of `ResolvedGlassStyle` (`z2`) in strict
 * declaration order (immune to R8 string hoisting in `toString()`).
 */
internal fun findOrderedConstructorFloatFields(classDef: ClassDef): List<String> {
    var bestFields: List<String> = emptyList()
    for (method in classDef.methods) {
        if (method.name != "<init>") continue
        val instructions = method.implementation?.instructions ?: continue
        val ordered = mutableListOf<String>()
        for (insn in instructions) {
            if (insn.opcode != Opcode.IPUT) continue
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.definingClass == classDef.type && fRef.type == "F" && fRef.name !in ordered) {
                ordered.add(fRef.name)
            }
        }
        if (ordered.size > bestFields.size) {
            bestFields = ordered
        }
    }
    return bestFields
}

/**
 * Wires `ResolvedGlassStyle` (`z2`) optical, specular rim, Fresnel, and rainbow chromatic
 * aberration fields in `<init>` to read dynamically from `HandyGlassConfig`.
 */
internal fun patchEnhancedResolvedGlassStyle(
    mutableStyleClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
): Int {
    val floatFields = findOrderedConstructorFloatFields(mutableStyleClass)
    if (floatFields.size != RESOLVED_STYLE_FLOAT_FIELD_COUNT) return 0

    val gettersByField = mapOf(
        floatFields[0] to handyGlassFloatGetter("getSpecularIntensity"),
        floatFields[1] to handyGlassFloatGetter("getAmbientResponse"),
        floatFields[3] to handyGlassFloatGetter("getChromaStrength"),
        floatFields[5] to handyGlassFloatGetter("getChromaModeFloat"),
        floatFields[7] to handyGlassFloatGetter("getContrast"),
        floatFields[9] to handyGlassFloatGetter("getChromaMultiplier"),
        floatFields[10] to handyGlassFloatGetter("getContentNormalBlend"),
        floatFields[11] to handyGlassFloatGetter("getSpecularExponent"),
        floatFields[12] to handyGlassFloatGetter("getFresnelExponent"),
    )

    var patchedFields = 0
    for (method in mutableStyleClass.methods) {
        if (method.name != "<init>") continue
        val instructions = method.implementation?.instructions ?: continue
        val inserts = mutableListOf<Triple<Int, Int, MethodReference>>()
        for (i in instructions.indices) {
            val insn = instructions[i]
            if (insn.opcode != Opcode.IPUT) continue
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.definingClass != mutableStyleClass.type || fRef.type != "F") continue
            val getterRef = gettersByField[fRef.name] ?: continue
            val valueReg = (insn as TwoRegisterInstruction).registerA
            inserts.add(Triple(i, valueReg, getterRef))
        }
        for ((idx, reg, getterRef) in inserts.sortedByDescending { it.first }) {
            method.addInstructions(
                idx,
                listOf(
                    BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getterRef),
                    BuilderInstruction11x(Opcode.MOVE_RESULT, reg),
                ),
            )
            patchedFields++
        }
    }
    return patchedFields
}

/**
 * Hooks `ResolvedGlassOptics.<init>`:
 * - Forces field #6 (`refractionDetailIntensity`) to `0.0f` so high displacement never triggers the
 *   AGSL `sourceDistToEdge` cutout ring (`opticalColor *= 1.0 - detailAlpha`) that draws a black
 *   pinched outline inside the capsule when `displacement > ~40dp`.
 * - Routes field #7 (`edgeRefractionWidthPx`) through `HandyGlassConfig.resolveEdgeRefractionWidthPx(F)F`
 *   to unlock full-capsule dome refraction when refraction strength > 30%.
 */
internal fun patchResolvedOpticsEdgeWidthMode(
    mutableOpticsClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
): Int {
    val floatFields = findOrderedConstructorFloatFields(mutableOpticsClass)
    if (floatFields.size != RESOLVED_OPTICS_FLOAT_FIELD_COUNT) return 0
    val detailIntensityField = floatFields[6]
    val edgeWidthField = floatFields[7]
    val resolverRef = com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference(
        HANDY_GLASS_CONFIG_TYPE,
        "resolveEdgeRefractionWidthPx",
        listOf("F"),
        "F",
    )

    var patched = 0
    for (method in mutableOpticsClass.methods) {
        if (method.name != "<init>") continue
        val instructions = method.implementation?.instructions ?: continue
        val edits = mutableListOf<Pair<Int, List<com.android.tools.smali.dexlib2.builder.BuilderInstruction>>>()
        for (i in instructions.indices) {
            val insn = instructions[i]
            if (insn.opcode != Opcode.IPUT) continue
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.definingClass != mutableOpticsClass.type || fRef.type != "F") continue
            val regA = (insn as TwoRegisterInstruction).registerA
            when (fRef.name) {
                detailIntensityField -> edits.add(i to listOf(constZeroInstruction(regA)))
                edgeWidthField -> edits.add(
                    i to listOf(
                        BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, regA, 0, 0, 0, 0, resolverRef),
                        BuilderInstruction11x(Opcode.MOVE_RESULT, regA),
                    ),
                )
            }
        }
        for ((idx, added) in edits.sortedByDescending { it.first }) {
            method.addInstructions(idx, added)
            patched++
        }
    }
    return patched
}

internal fun findComposeColorCopyRef(paletteClass: ClassDef): MethodReference? {
    val clinit = paletteClass.methods.firstOrNull { it.name == "<clinit>" } ?: return null
    val instructions = clinit.implementation?.instructions ?: return null
    for (insn in instructions) {
        if (insn.opcode != Opcode.INVOKE_STATIC) continue
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef.definingClass.startsWith("Landroidx/compose/ui/graphics/") &&
            mRef.parameterTypes == listOf("F", "J") &&
            mRef.returnType == "J"
        ) {
            return mRef
        }
    }
    return null
}

internal fun findFabRendererCall(classDef: ClassDef): MethodReference? {
    for (method in classDef.methods) {
        if (method.name != "invoke" || method.parameterTypes.size != 2) continue
        val instructions = method.implementation?.instructions ?: continue
        for (insn in instructions) {
            if (insn.opcode != Opcode.INVOKE_STATIC && insn.opcode != Opcode.INVOKE_STATIC_RANGE) continue
            val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            val params = mRef.parameterTypes.map { it.toString() }
            if (mRef.returnType == "V" &&
                params.size >= 10 &&
                params[0].startsWith("Landroidx/compose/foundation/") &&
                params[1] == "J" &&
                params[2] == "J" &&
                params[3] == "Ljava/lang/String;" &&
                params.any { it.startsWith("Lcom/x/icons/") }
            ) {
                return mRef
            }
        }
    }
    return null
}

internal fun patchFabContainerAlpha(
    method: MutableMethod,
    colorCopyRef: MethodReference,
    alpha: Float,
): Boolean {
    val impl = method.implementation ?: return false
    val totalParamRegs = method.parameterTypes.sumOf {
        val t = it.toString()
        if (t == "J" || t == "D") 2 else 1
    }
    val localRegs = impl.registerCount - totalParamRegs
    if (localRegs < 3) return false

    // Parameter 0 is BorderStroke (1 reg), Parameter 1 is containerColor (2 regs: J).
    val containerColorReg = localRegs + 1
    val alphaBits = java.lang.Float.floatToRawIntBits(alpha)
    method.addInstructions(
        0,
        listOf(
            BuilderInstruction22x(Opcode.MOVE_WIDE_FROM16, 0, containerColorReg),
            BuilderInstruction31i(Opcode.CONST, 2, alphaBits),
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, 2, 0, 1, 0, 0, colorCopyRef),
            BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE, 0),
            BuilderInstruction22x(Opcode.MOVE_WIDE_FROM16, containerColorReg, 0),
        ),
    )
    return true
}
