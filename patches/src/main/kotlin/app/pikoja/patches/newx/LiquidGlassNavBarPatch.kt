package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Logger

private const val ANDROID_MAIN_SCOPE = "Lcom/x/android/main/"
private const val MAIN_SCOPE = "Lcom/x/main/"
private const val ANDROID_HAZE_SCOPE = "Lcom/x/android/haze/"
private const val HAZE_SCOPE = "Lcom/x/haze/"
internal const val GLASS_UI_SCOPE = "Lcom/x/ui/common/glass/"

internal const val GLASS_BOTTOM_NAV_FLAG = "android_x_lite_glass_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_FLAG = "android_x_lite_persistent_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_DM_FLAG = "android_x_lite_persistent_bottom_nav_dm_enabled"
internal const val HAZE_BLUR_INFRA_FLAG = "x_lite_infra_haze_blur_enabled"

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
    description = "Enables NewX's rounded Liquid Glass bottom navigation bar, disables persistent subscreen bottom nav to prevent keyboard overlap, and lets you customize the navigation bar glass transparency.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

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

    execute {
        val logger = Logger.getLogger("LiquidGlassNavBarPatch")
        val targetTransparency = navBarTransparency ?: DEFAULT_NAV_BAR_GLASS_TRANSPARENCY

        val glassBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavDmTargets = mutableListOf<Pair<ClassDef, String>>()
        val hazeBlurTargets = mutableListOf<Pair<ClassDef, String>>()
        val glassPaletteTargets = mutableListOf<ClassDef>()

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
                    }
                }

                type.startsWith(ANDROID_HAZE_SCOPE) || type.startsWith(HAZE_SCOPE) -> {
                    for (method in classDef.methods) {
                        if (methodContainsString(method, HAZE_BLUR_INFRA_FLAG)) {
                            hazeBlurTargets.add(classDef to methodKey(method))
                        }
                    }
                }

                isGlassPaletteClass(classDef) -> {
                    resolveGlassAlphaSlots(classDef)
                    glassPaletteTargets.add(classDef)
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

        var dockAlphaPatched = 0
        if (targetTransparency != DEFAULT_NAV_BAR_GLASS_TRANSPARENCY) {
            if (glassPaletteTargets.isEmpty()) {
                throw PatchException("Could not find Liquid Glass palette classes in $GLASS_UI_SCOPE.")
            }
            val newAlpha = transparencyToAlpha(targetTransparency)
            for (classDef in glassPaletteTargets) {
                val slots = resolveGlassAlphaSlots(classDef)
                val clinit = mutableClassDefBy(classDef).methods.first { it.name == "<clinit>" }
                dockAlphaPatched += replaceFloatConstantsAt(clinit, slots.dockIndices, newAlpha)
            }
            if (dockAlphaPatched == 0) {
                throw PatchException("Could not patch navigation bar Liquid Glass transparency.")
            }
        }

        logger.info(
            "Enable Liquid Glass navigation bar applied: glassBottomNav=$glassNavPatched, " +
                "persistentNavOff=$persistentNavPatched, persistentDmNavOff=$persistentDmNavPatched, " +
                "hazeBlur=$hazeBlurPatched, navBarTransparency=$targetTransparency% (patched=$dockAlphaPatched).",
        )
    }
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
