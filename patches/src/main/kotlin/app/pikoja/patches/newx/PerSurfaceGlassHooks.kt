package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference

private const val HANDY_APPLY_SURFACE_STYLE_NAME = "handyApplySurfaceStyle"

private val PUSH_NAVBAR_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "pushNavBar", emptyList(), "V")
private val PUSH_REPLY_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "pushReply", emptyList(), "V")
private val PUSH_DM_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "pushDm", emptyList(), "V")
private val PUSH_HEADER_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "pushHeader", emptyList(), "V")
private val PUSH_HOME_HEADER_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "pushHomeHeader", emptyList(), "V")
private val POP_SURFACE_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "popSurface", emptyList(), "V")

private val GET_ACTIVE_SURFACE_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getActiveSurface", emptyList(), "Ljava/lang/String;")
private val GET_ACTIVE_SURFACE_BLUR_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getActiveSurfaceBlurDp", emptyList(), "F")
private val GET_ACTIVE_SURFACE_REFRACTION_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getActiveSurfaceRefractionStrength", emptyList(), "F")
private val GET_ACTIVE_SURFACE_HEIGHT_FRAC_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getActiveSurfaceRefractionHeightFraction", emptyList(), "F")
private val GET_ACTIVE_SURFACE_DISPLACEMENT_REF = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getActiveSurfaceEffectiveDisplacementDp", emptyList(), "F")
private val REGISTER_SURFACE_OPTICS_REF = ImmutableMethodReference(
    HANDY_GLASS_LENS_BRIDGE_TYPE,
    "registerSurfaceOptics",
    listOf("Ljava/lang/String;", "Ljava/lang/Object;"),
    "V",
)

internal fun surfaceKeyForCallerType(
    type: String,
    glassBottomBarType: String,
    n0Type: String,
): String? = when {
    type == glassBottomBarType -> "navbar"
    type == n0Type -> null
    type.startsWith("Lcom/x/composer/minimal/") -> "reply"
    type.startsWith("Lcom/x/dm/") -> "dm"
    type.startsWith(GLASS_UI_SCOPE) -> "header"
    else -> null
}

private fun pushMethodForSurface(surface: String): MethodReference? = when (surface) {
    "navbar" -> PUSH_NAVBAR_REF
    "reply" -> PUSH_REPLY_REF
    "dm" -> PUSH_DM_REF
    "header" -> PUSH_HEADER_REF
    else -> null
}

internal fun isN0GlassModifierCall(ref: MethodReference, n0ClassType: String): Boolean =
    ref.definingClass == n0ClassType &&
        (ref.name == "a" || ref.name == "b" || ref.name == "c") &&
        ref.returnType == "Landroidx/compose/ui/Modifier;"

/**
 * Wires `HandySurfaceStyleFn.invoke(GlassStyleScope)` to write EVERY per-surface optical & tint
 * property directly onto `GlassStyleScope` (`j2`) / `GlassStyleValues` (`k2`) using the captured
 * `(optics, surface, isDark)` fields — completely immune to deferred draw-time ThreadLocal loss.
 */
internal fun wireHandySurfaceStyleFn(refs: TouchLensRefs, targetClass: MutableClass) {
    // 8 registers: locals v0..v5, p0=v6 (this), p1=v7 (GlassStyleScope j2)
    val b = MethodImplementationBuilder(8)
    val p0 = 6
    val p1 = 7

    val opticsField = ImmutableFieldReference(HANDY_SURFACE_STYLE_FN_TYPE, "optics", "Ljava/lang/Object;")
    val surfaceField = ImmutableFieldReference(HANDY_SURFACE_STYLE_FN_TYPE, "surface", "Ljava/lang/String;")
    val isDarkField = ImmutableFieldReference(HANDY_SURFACE_STYLE_FN_TYPE, "isDark", "Z")
    val unitInstance = ImmutableFieldReference("Lkotlin/Unit;", "a", "Lkotlin/Unit;")

    val getTintColor = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceTintColor", listOf("Ljava/lang/String;", "Z"), "J")
    val getSpecular = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceSpecularIntensity", listOf("Ljava/lang/String;"), "F")
    val getAmbient = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceAmbientResponse", listOf("Ljava/lang/String;"), "F")
    val getChroma = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceChromaStrength", listOf("Ljava/lang/String;"), "F")
    val getContrast = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceContrast", listOf("Ljava/lang/String;"), "F")
    val getChromaMult = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceChromaMultiplier", listOf("Ljava/lang/String;"), "F")
    val getContentNormalBlend = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSurfaceContentNormalBlend", listOf("Ljava/lang/String;"), "F")
    val getSpecularExp = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSpecularExponent", emptyList(), "F")
    val getFresnelExp = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getFresnelExponent", emptyList(), "F")
    val isChromaFull = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "isSurfaceChromaFull", listOf("Ljava/lang/String;"), "Z")

    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p1, ImmutableTypeReference(refs.glassStyleScopeType)))
    // v0 = k2 (GlassStyleValues), v4 = surface (String), v5 = isDark (Z)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p1, refs.glassStyleScopeValuesField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 4, p0, surfaceField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_BOOLEAN, 5, p0, isDarkField))

    // k2.b = this.optics (per-surface blur, refraction strength, displacement, fold)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 1, p0, opticsField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, ImmutableTypeReference(refs.glassOpticsType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT_OBJECT, 1, 0, refs.glassStyleValuesOpticsField))

    // j2.setTint(HandyGlassConfig.getSurfaceTintColor(surface, isDark)) -> per-surface transparency!
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 4, 5, 0, 0, 0, getTintColor))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 3, p1, 1, 2, 0, 0, refs.scopeSetTintRef))

    // j2.setSpecularIntensity(surface)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getSpecular))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetSpecularRef))

    // j2.setAmbientResponse(surface)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getAmbient))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetAmbientRef))

    // j2.setChromaticAberrationStrength(surface)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getChroma))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetChromaRef))

    // j2.setContrast(surface)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getContrast))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetContrastRef))

    // j2.setChromaMultiplier(surface)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getChromaMult))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetChromaMultRef))

    // Restore contentNormalBlend (k2.p), specularExponent (k2.q), fresnelExponent (k2.r)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, getContentNormalBlend))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesContentNormalBlendField))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getSpecularExp))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesSpecularExponentField))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getFresnelExp))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesFresnelExponentField))

    // k2.l = isSurfaceChromaFull(surface) ? Full : Simple
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, isChromaFull))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, b.getLabel("simple_mode")))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.chromaModeFullField))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 2, b.getLabel("set_mode")))
    b.addLabel("simple_mode")
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.chromaModeSimpleField))
    b.addLabel("set_mode")
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT_OBJECT, 2, 0, refs.glassStyleValuesChromaModeField))

    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, unitInstance))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    targetClass.methods.removeIf { it.name == "invoke" && it.parameterTypes.map { p -> p.toString() } == listOf("Ljava/lang/Object;") }
    targetClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                targetClass.type,
                "invoke",
                listOf(ImmutableMethodParameter("Ljava/lang/Object;", null, null)),
                "Ljava/lang/Object;",
                AccessFlags.PUBLIC.value,
                null,
                null,
                b.methodImplementation,
            ),
        ),
    )
}

/**
 * Adds `handyApplySurfaceStyle(baseStyle, isDark)` onto `Lcom/x/ui/common/glass/c;`.
 * Builds a dedicated `GlassOptics` for the active surface ("navbar" | "reply" | "dm" | "header" | "other")
 * and returns `baseStyle.then(HandySurfaceStyleFn(surfaceOptics, surface, isDark))`.
 */
internal fun addHandyApplySurfaceStyleMethod(
    refs: TouchLensRefs,
    glassBottomBarClass: MutableClass,
): MethodReference {
    // 15 registers: locals v0..v12, p0=v13 (baseStyle: GlassStyle), p1=v14 (isDark: Z)
    val b = MethodImplementationBuilder(15)
    val pBaseStyle = 13
    val pIsDark = 14
    val surfaceFnInit = ImmutableMethodReference(
        HANDY_SURFACE_STYLE_FN_TYPE,
        "<init>",
        listOf("Ljava/lang/Object;", "Ljava/lang/String;", "Z"),
        "V",
    )

    // v12 = active surface key ("navbar" | "reply" | "dm" | "header" | "other")
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 12))

    // v9 = GlassOptics.Clear
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 9, refs.clearOpticsField))
    // v10 = new Dp(HandyGlassConfig.getActiveSurfaceBlurDp())
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_BLUR_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 11))
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 10, ImmutableTypeReference(refs.dpBoxType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 10, 11, 0, 0, 0, refs.dpBoxCtorRef))
    // v5 = new r2(dp)
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 5, ImmutableTypeReference(refs.blurWrapperType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 5, 10, 0, 0, 0, refs.blurWrapperCtorRef))

    // Build surfaceOptics in v0 using contiguous v0..v8
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 0, ImmutableTypeReference(refs.glassOpticsType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_REFRACTION_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_HEIGHT_FRAC_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_DISPLACEMENT_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 3))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 4, 9, refs.opticsFieldD))
    // Keep y0.f (refractionFoldStrength) = clear.f (0.0f), matching GlassOptics.Clear's secondary ctor
    // (const/4 v6, #0). Passing 0.76f into y0.f dampens/flattens the wavy liquid edge distortion!
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 6, 9, refs.opticsFieldF))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 7, 9, refs.opticsFieldG))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 8, 9, refs.opticsFieldH))
    b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, 0, 9, refs.opticsPrimaryCtorRef))

    // Register surfaceOptics so resolveOptics() preserves it!
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 12, 0, 0, 0, 0, REGISTER_SURFACE_OPTICS_REF))

    // v9 = new HandySurfaceStyleFn(surfaceOptics, surface, isDark)
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 9, ImmutableTypeReference(HANDY_SURFACE_STYLE_FN_TYPE)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 4, 9, 0, 12, pIsDark, 0, surfaceFnInit))

    // return baseStyle.then(v9)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 2, pBaseStyle, 9, 0, 0, 0, refs.glassStyleThenRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    val params = listOf(
        ImmutableMethodParameter(refs.glassStyleType, null, null),
        ImmutableMethodParameter("Z", null, null),
    )
    glassBottomBarClass.methods.removeIf { it.name == HANDY_APPLY_SURFACE_STYLE_NAME }
    glassBottomBarClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                refs.glassCType,
                HANDY_APPLY_SURFACE_STYLE_NAME,
                params,
                refs.glassStyleType,
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null,
                null,
                b.methodImplementation,
            ),
        ),
    )
    return ImmutableMethodReference(
        refs.glassCType,
        HANDY_APPLY_SURFACE_STYLE_NAME,
        listOf(refs.glassStyleType, "Z"),
        refs.glassStyleType,
    )
}

/**
 * Hooks `n0->c(...)` right after `GlassStyle.then(backdrop/d)` so every surface ("navbar",
 * "reply", "dm", "header", "other") gets its own `HandySurfaceStyleFn` applying independent
 * transparency (`tint`), blur, refraction, specular, Fresnel, and rainbow chromatic aberration.
 */
internal fun patchN0CSurfaceHooks(
    n0Class: MutableClass,
    applySurfaceStyleRef: MethodReference,
    glassStyleType: String,
): Boolean {
    val n0Method = n0Class.methods.firstOrNull { m ->
        m.name == "c" && m.returnType == "Landroidx/compose/ui/Modifier;"
    } ?: return false
    val insns = n0Method.implementation?.instructions?.toList() ?: return false

    var styleThenMoveIdx = -1
    var styleReg = -1
    var isDarkReg = -1

    for (i in insns.indices) {
        val insn = insns[i]
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef.name == "legacyStyle" && mRef.returnType == glassStyleType) {
            isDarkReg = (insn as FiveRegisterInstruction).registerD
        }
        if (isDarkReg >= 0 && styleThenMoveIdx < 0 &&
            mRef.definingClass == glassStyleType && mRef.name == "then"
        ) {
            val next = insns.getOrNull(i + 1)
            if (next != null && next.opcode == Opcode.MOVE_RESULT_OBJECT) {
                styleThenMoveIdx = i + 1
                styleReg = (next as OneRegisterInstruction).registerA
            }
        }
    }

    if (styleThenMoveIdx < 0 || isDarkReg < 0 || styleReg < 0) return false

    n0Method.addInstructions(
        styleThenMoveIdx + 1,
        listOf<BuilderInstruction>(
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, styleReg, isDarkReg, 0, 0, 0, applySurfaceStyleRef),
            BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, styleReg),
        ),
    )
    return true
}

/**
 * Hooks the Home Top App Bar / Tab Header glass modifier (`Lcom/x/ui/common/glass/s;->m`) right
 * after `GlassStyle.then(...)` so the top tab header ("おすすめ / フォロー中") receives its own
 * independent `"home_header"` transparency, blur, refraction, specular, Fresnel, and rainbow rim.
 */
internal fun patchHomeTopBarSurfaceHook(
    glassSClass: MutableClass,
    applySurfaceStyleRef: MethodReference,
    glassStyleType: String,
): Boolean {
    val targetMethod = glassSClass.methods.firstOrNull { m ->
        m.returnType == "Landroidx/compose/ui/Modifier;" &&
            m.parameterTypes.size >= 4 &&
            m.parameterTypes[0] == "Landroidx/compose/ui/Modifier;" &&
            m.parameterTypes[1].startsWith("Ldev/chrisbanes/haze/") &&
            m.implementation?.instructions?.any { insn ->
                val r = (insn as? ReferenceInstruction)?.reference as? MethodReference
                r != null && r.definingClass == glassStyleType && r.name == "then"
            } == true
    } ?: return false

    val insns = targetMethod.implementation?.instructions?.toList() ?: return false
    var styleThenMoveIdx = -1
    var styleReg = -1
    var isDarkReg = -1

    for (i in insns.indices) {
        val insn = insns[i]
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (styleThenMoveIdx < 0 && mRef.definingClass == glassStyleType && mRef.name == "then") {
            val next = insns.getOrNull(i + 1)
            if (next != null && next.opcode == Opcode.MOVE_RESULT_OBJECT) {
                styleThenMoveIdx = i + 1
                styleReg = (next as OneRegisterInstruction).registerA
            }
        }
        // After styleThenMoveIdx, find `z.<init>(Z, GraphicsLayer, B)` where registerD is `isDark`!
        if (styleThenMoveIdx >= 0 && isDarkReg < 0 &&
            mRef.definingClass.startsWith(GLASS_UI_SCOPE) &&
            mRef.name == "<init>" &&
            mRef.parameterTypes.size == 3 &&
            mRef.parameterTypes[0] == "Z" &&
            mRef.parameterTypes[1].startsWith("Landroidx/compose/ui/graphics/layer/") &&
            mRef.parameterTypes[2] == "B"
        ) {
            isDarkReg = (insn as FiveRegisterInstruction).registerD
            break
        }
    }

    if (styleThenMoveIdx < 0 || styleReg < 0 || isDarkReg < 0) return false

    targetMethod.addInstructions(
        styleThenMoveIdx + 1,
        listOf<BuilderInstruction>(
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, PUSH_HOME_HEADER_REF),
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, styleReg, isDarkReg, 0, 0, 0, applySurfaceStyleRef),
            BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, styleReg),
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, POP_SURFACE_REF),
        ),
    )
    return true
}

/**
 * Wraps EVERY call to `n0->a / b / c` inside [method] with 0-arg `HandyGlassConfig.push*()` and
 * `HandyGlassConfig.popSurface()`. Uses ZERO registers so it never clashes with caller registers!
 */
internal fun wrapN0CallsWithSurface(
    method: MutableMethod,
    n0ClassType: String,
    surface: String,
): Int {
    val pushRef = pushMethodForSurface(surface) ?: return 0
    val insns = method.implementation?.instructions?.toList() ?: return 0
    val sites = mutableListOf<Pair<Int, Int>>() // (callIdx, moveIdx)

    for (i in insns.indices) {
        val insn = insns[i]
        if (insn.opcode != Opcode.INVOKE_STATIC && insn.opcode != Opcode.INVOKE_STATIC_RANGE) continue
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (!isN0GlassModifierCall(mRef, n0ClassType)) continue
        val next = insns.getOrNull(i + 1) ?: continue
        if (next.opcode != Opcode.MOVE_RESULT_OBJECT) continue
        sites.add(i to (i + 1))
    }

    if (sites.isEmpty()) return 0

    for ((callIdx, moveIdx) in sites.sortedByDescending { it.first }) {
        method.addInstructions(
            moveIdx + 1,
            listOf(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, POP_SURFACE_REF)),
        )
        method.addInstructions(
            callIdx,
            listOf(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, pushRef)),
        )
    }
    return sites.size
}
