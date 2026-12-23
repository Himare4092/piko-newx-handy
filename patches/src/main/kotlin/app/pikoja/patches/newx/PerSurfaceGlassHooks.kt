package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference

private const val HANDY_APPLY_SURFACE_BLUR_NAME = "handyApplySurfaceBlur"

private val PUSH_SURFACE_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "pushSurface",
    listOf("Ljava/lang/String;"),
    "V",
)
private val POP_SURFACE_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "popSurface",
    emptyList(),
    "V",
)
private val RESOLVE_TINT_COLOR_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "resolveTintColor",
    listOf("J", "Z"),
    "J",
)
private val GET_ACTIVE_SURFACE_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurface",
    emptyList(),
    "Ljava/lang/String;",
)
private val HAS_SURFACE_BLUR_OVERRIDE_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "hasActiveSurfaceBlurOverride",
    emptyList(),
    "Z",
)
private val GET_ACTIVE_SURFACE_BLUR_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurfaceBlurDp",
    emptyList(),
    "F",
)
private val GET_ACTIVE_SURFACE_REFRACTION_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurfaceRefractionStrength",
    emptyList(),
    "F",
)
private val GET_ACTIVE_SURFACE_HEIGHT_FRAC_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurfaceRefractionHeightFraction",
    emptyList(),
    "F",
)
private val GET_ACTIVE_SURFACE_DISPLACEMENT_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurfaceEffectiveDisplacementDp",
    emptyList(),
    "F",
)
private val GET_ACTIVE_SURFACE_FOLD_REF = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    "getActiveSurfaceRefractionFoldStrength",
    emptyList(),
    "F",
)
private val REGISTER_SURFACE_OPTICS_REF = ImmutableMethodReference(
    HANDY_GLASS_LENS_BRIDGE_TYPE,
    "registerSurfaceOptics",
    listOf("Ljava/lang/String;", "Ljava/lang/Object;"),
    "V",
)

internal fun surfaceKeyForCallerType(type: String): String? = when {
    type.startsWith("Lcom/x/composer/minimal/") -> "reply"
    type.startsWith("Lcom/x/dm/") -> "dm"
    type == "Lcom/x/ui/common/glass/h0;" -> "header"
    else -> null
}

internal fun isN0GlassModifierCall(ref: MethodReference, n0ClassType: String): Boolean =
    ref.definingClass == n0ClassType &&
        (ref.name == "a" || ref.name == "b" || ref.name == "c") &&
        ref.returnType == "Landroidx/compose/ui/Modifier;"

/**
 * Adds `handyApplySurfaceBlur(baseStyle)` onto `glassBottomBarClass` (`Lcom/x/ui/common/glass/c;`).
 * When an active per-surface context ("reply", "dm", "header") has an explicit blur override stored
 * in SharedPreferences, returns `baseStyle.then(HandyLensStyleFn(surfaceOptics))`.
 */
internal fun addHandyApplySurfaceBlurMethod(
    refs: TouchLensRefs,
    glassBottomBarClass: MutableClass,
): MethodReference {
    // 14 registers: locals v0..v12, p0=v13 (baseStyle: GlassStyle)
    val b = MethodImplementationBuilder(14)
    val pBaseStyle = 13
    val styleFnInit = ImmutableMethodReference(HANDY_LENS_STYLE_FN_TYPE, "<init>", listOf("Ljava/lang/Object;"), "V")

    // If !HandyGlassConfig.hasActiveSurfaceBlurOverride(), return baseStyle unchanged.
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, HAS_SURFACE_BLUR_OVERRIDE_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("return_base")))

    // v12 = active surface key ("reply" | "dm" | "header")
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 12))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 12, b.getLabel("return_base")))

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

    // Build surfaceOptics in v0 using contiguous v0..v8 with per-surface refraction & blur overrides
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 0, ImmutableTypeReference(refs.glassOpticsType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_REFRACTION_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_HEIGHT_FRAC_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_DISPLACEMENT_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 3))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 4, 9, refs.opticsFieldD))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, GET_ACTIVE_SURFACE_FOLD_REF))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 6))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 7, 9, refs.opticsFieldG))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 8, 9, refs.opticsFieldH))
    b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, 0, 9, refs.opticsPrimaryCtorRef))

    // Register surfaceOptics so resolveOptics() preserves it!
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 12, 0, 0, 0, 0, REGISTER_SURFACE_OPTICS_REF))

    // v9 = new HandyLensStyleFn(surfaceOptics)
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 9, ImmutableTypeReference(HANDY_LENS_STYLE_FN_TYPE)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 9, 0, 0, 0, 0, styleFnInit))

    // return baseStyle.then(v9)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 2, pBaseStyle, 9, 0, 0, 0, refs.glassStyleThenRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    b.addLabel("return_base")
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, pBaseStyle))

    val params = listOf(ImmutableMethodParameter(refs.glassStyleType, null, null))
    glassBottomBarClass.methods.removeIf { it.name == HANDY_APPLY_SURFACE_BLUR_NAME }
    glassBottomBarClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                refs.glassCType,
                HANDY_APPLY_SURFACE_BLUR_NAME,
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
        HANDY_APPLY_SURFACE_BLUR_NAME,
        listOf(refs.glassStyleType),
        refs.glassStyleType,
    )
}

/**
 * Hooks `n0->c(...)` so that whenever a per-surface context ("reply", "dm", "header") is active:
 * 1. The tint Compose Color (`v10,v11`) passed to `backdrop/d.<init>(JLShape;)V` is overridden with
 *    that surface's dark/light transparency via `HandyGlassConfig.resolveTintColor(J, Z)J`.
 * 2. The resulting `GlassStyle` (`v9`) is passed through `handyApplySurfaceBlur(GlassStyle)` so
 *    per-surface blur radius overrides take effect immediately.
 */
internal fun patchN0CSurfaceHooks(
    n0Class: MutableClass,
    applySurfaceBlurRef: MethodReference,
    glassStyleType: String,
): Boolean {
    val n0Method = n0Class.methods.firstOrNull { m ->
        m.name == "c" && m.returnType == "Landroidx/compose/ui/Modifier;"
    } ?: return false
    val insns = n0Method.implementation?.instructions?.toList() ?: return false

    var styleThenMoveIdx = -1
    var styleReg = -1
    var backdropInitIdx = -1
    var colorLoReg = -1
    var colorHiReg = -1
    var isDarkReg = -1

    for (i in insns.indices) {
        val insn = insns[i]
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef.name == "legacyStyle" && mRef.returnType == glassStyleType) {
            isDarkReg = (insn as FiveRegisterInstruction).registerD
        }
        if (mRef.name == "<init>" &&
            mRef.parameterTypes.size == 2 &&
            mRef.parameterTypes[0] == "J" &&
            mRef.parameterTypes[1].startsWith("Landroidx/compose/foundation/shape/")
        ) {
            val f5 = insn as FiveRegisterInstruction
            colorLoReg = f5.registerD
            colorHiReg = f5.registerE
            backdropInitIdx = i
        }
        if (backdropInitIdx >= 0 && styleThenMoveIdx < 0 &&
            mRef.definingClass == glassStyleType && mRef.name == "then"
        ) {
            val next = insns.getOrNull(i + 1)
            if (next != null && next.opcode == Opcode.MOVE_RESULT_OBJECT) {
                styleThenMoveIdx = i + 1
                styleReg = (next as OneRegisterInstruction).registerA
            }
        }
    }

    if (backdropInitIdx < 0 || styleThenMoveIdx < 0 || colorLoReg < 0 || colorHiReg < 0 ||
        isDarkReg < 0 || styleReg < 0
    ) {
        return false
    }

    // Apply bottom-to-top!
    // 1. After GlassStyle.then(d) move-result-object: v9 = handyApplySurfaceBlur(v9)
    n0Method.addInstructions(
        styleThenMoveIdx + 1,
        listOf<BuilderInstruction>(
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, styleReg, 0, 0, 0, 0, applySurfaceBlurRef),
            BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, styleReg),
        ),
    )

    // 2. Right before backdrop/d.<init>(color, shape): color = resolveTintColor(color, isDark)
    n0Method.addInstructions(
        backdropInitIdx,
        listOf<BuilderInstruction>(
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, colorLoReg, colorHiReg, isDarkReg, 0, 0, RESOLVE_TINT_COLOR_REF),
            BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE, colorLoReg),
        ),
    )

    return true
}

/**
 * Wraps each call to `n0->a / b / c` inside [method] with `HandyGlassConfig.pushSurface(surface)`
 * and `HandyGlassConfig.popSurface()`. Uses the returned `Modifier` register (overwritten by the
 * call's `move-result-object`) as a guaranteed-dead scratch register for `const-string`.
 */
internal fun wrapN0CallsWithSurface(
    method: MutableMethod,
    n0ClassType: String,
    surface: String,
): Int {
    val insns = method.implementation?.instructions?.toList() ?: return 0
    val sites = mutableListOf<Triple<Int, Int, Int>>() // (callIdx, moveIdx, resultReg)

    for (i in insns.indices) {
        val insn = insns[i]
        if (insn.opcode != Opcode.INVOKE_STATIC && insn.opcode != Opcode.INVOKE_STATIC_RANGE) continue
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (!isN0GlassModifierCall(mRef, n0ClassType)) continue
        val next = insns.getOrNull(i + 1) ?: continue
        if (next.opcode != Opcode.MOVE_RESULT_OBJECT) continue
        val resReg = (next as OneRegisterInstruction).registerA

        // Verify resReg is NOT one of the invoke's input registers (otherwise const-string clobbers an arg!).
        val inputRegs = mutableSetOf<Int>()
        when (insn) {
            is FiveRegisterInstruction -> {
                val c = insn.registerCount
                if (c >= 1) inputRegs.add(insn.registerC)
                if (c >= 2) inputRegs.add(insn.registerD)
                if (c >= 3) inputRegs.add(insn.registerE)
                if (c >= 4) inputRegs.add(insn.registerF)
                if (c >= 5) inputRegs.add(insn.registerG)
            }
            is RegisterRangeInstruction -> {
                for (r in insn.startRegister until (insn.startRegister + insn.registerCount)) {
                    inputRegs.add(r)
                }
            }
        }
        if (resReg in inputRegs) {
            // Find any low register < 16 NOT in inputRegs? Skip safely if none.
            continue
        }
        sites.add(Triple(i, i + 1, resReg))
    }

    if (sites.isEmpty()) return 0

    for ((callIdx, moveIdx, resReg) in sites.sortedByDescending { it.first }) {
        // After move-result-object: popSurface()
        method.addInstructions(
            moveIdx + 1,
            listOf(
                BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, POP_SURFACE_REF),
            ),
        )
        // Before invoke: resReg = surface; pushSurface(resReg)
        val pushInsns = if (resReg < 16) {
            listOf(
                BuilderInstruction21c(Opcode.CONST_STRING, resReg, ImmutableStringReference(surface)),
                BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, resReg, 0, 0, 0, 0, PUSH_SURFACE_REF),
            )
        } else {
            listOf(
                BuilderInstruction21c(Opcode.CONST_STRING, resReg, ImmutableStringReference(surface)),
                BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, resReg, 1, PUSH_SURFACE_REF),
            )
        }
        method.addInstructions(callIdx, pushInsns)
    }
    return sites.size
}
