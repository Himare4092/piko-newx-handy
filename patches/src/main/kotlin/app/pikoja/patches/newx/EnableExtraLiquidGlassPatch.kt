package app.pikoja.patches.newx

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.util.logging.Logger

internal const val GLASS_FLOATING_APP_BAR_FLAG = "android_x_lite_glass_floating_app_bar_enabled"
internal const val GLASS_APP_BAR_BAND_FLAG = "android_x_lite_glass_app_bar_band_enabled"
internal const val XCHAT_LIQUID_GLASS_HEADER_FLAG = "xchat_liquid_glass_convo_header_enabled"
internal const val GLASS_BOTTOM_NAV_COLLAPSE_ALL_FLAG = "android_x_lite_glass_bottom_nav_collapse_all_screens_enabled"

internal val EXTRA_GLASS_UI_FLAGS = listOf(
    GLASS_FLOATING_APP_BAR_FLAG,
    GLASS_APP_BAR_BAND_FLAG,
    XCHAT_LIQUID_GLASS_HEADER_FLAG,
    GLASS_BOTTOM_NAV_COLLAPSE_ALL_FLAG,
)

internal val EXTRA_LEAN_HAZE_FLAGS = listOf(
    "x_android_performance_lean_status_bar_haze_enabled",
    "x_android_performance_lean_gallery_backdrop_and_reply_haze_enabled",
    "x_android_performance_lean_gallery_flight_and_scrim_haze_enabled",
    "x_android_performance_lean_gallery_flight_glass_enabled",
    "x_android_performance_lean_flying_picture_glass_enabled",
    "x_android_performance_feed_haze_consolidated_downscale_enabled",
)

private val EXTRA_GLASS_SCOPES = listOf(
    "Lcom/x/android/main/",
    "Lcom/x/main/",
    "Lcom/x/android/haze/",
    "Lcom/x/haze/",
    "Lcom/x/dm/featureswitches/",
    "Lcom/x/media/",
    "Lcom/x/promoted/",
    "Lcom/x/composer/minimal/",
    "Lcom/x/postdetail/",
)

@Suppress("unused")
val enableExtraLiquidGlassPatch = patch(
    name = "Enable extra Liquid Glass UI & quality",
    description = "Enables remaining NewX Liquid Glass UI flags (floating app bar, app bar band, X Chat conversation header, all-screen nav bar collapse) and disables remaining lean/downscale Haze performance downgrades.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    val floatingAppBar by booleanOption(
        key = "floatingAppBar",
        default = true,
        title = "Floating app bar Liquid Glass",
        description = "Forces android_x_lite_glass_floating_app_bar_enabled to true.",
        required = true,
    )

    val appBarBand by booleanOption(
        key = "appBarBand",
        default = true,
        title = "App bar band Liquid Glass",
        description = "Forces android_x_lite_glass_app_bar_band_enabled to true.",
        required = true,
    )

    val xChatHeader by booleanOption(
        key = "xChatHeader",
        default = true,
        title = "X Chat conversation header Liquid Glass",
        description = "Forces xchat_liquid_glass_convo_header_enabled to true.",
        required = true,
    )

    val collapseAllScreens by booleanOption(
        key = "collapseAllScreens",
        default = true,
        title = "Collapse bottom nav bar on all screens",
        description = "Forces android_x_lite_glass_bottom_nav_collapse_all_screens_enabled to true.",
        required = true,
    )

    val disableExtraLean by booleanOption(
        key = "disableExtraLeanDowngrades",
        default = true,
        title = "Disable remaining lean/downscale Haze downgrades",
        description = "Turns off status bar, gallery, flying picture, and feed consolidated downscale Haze performance flags for maximum glass quality.",
        required = true,
    )

    execute {
        val logger = Logger.getLogger("EnableExtraLiquidGlassPatch")

        val enabledUiFlags = buildList {
            if (floatingAppBar != false) add(GLASS_FLOATING_APP_BAR_FLAG)
            if (appBarBand != false) add(GLASS_APP_BAR_BAND_FLAG)
            if (xChatHeader != false) add(XCHAT_LIQUID_GLASS_HEADER_FLAG)
            if (collapseAllScreens != false) add(GLASS_BOTTOM_NAV_COLLAPSE_ALL_FLAG)
        }
        val disabledLeanFlags = if (disableExtraLean != false) EXTRA_LEAN_HAZE_FLAGS else emptyList()
        if (enabledUiFlags.isEmpty() && disabledLeanFlags.isEmpty()) {
            logger.info("All options disabled; nothing to patch.")
            return@execute
        }

        val allFlagsSet = (enabledUiFlags + disabledLeanFlags).toSet()
        val flagTargets = mutableListOf<Triple<ClassDef, String, Pair<String, Boolean>>>()

        classDefForEach { classDef ->
            for (method in classDef.methods) {
                val insns = method.implementation?.instructions ?: continue
                var matchedAny = false
                for (insn in insns) {
                    val op = insn.opcode
                    if (op != com.android.tools.smali.dexlib2.Opcode.CONST_STRING &&
                        op != com.android.tools.smali.dexlib2.Opcode.CONST_STRING_JUMBO
                    ) continue
                    val s = ((insn as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                        ?.reference as? com.android.tools.smali.dexlib2.iface.reference.StringReference)?.string
                    if (s != null && s in allFlagsSet) {
                        matchedAny = true
                        break
                    }
                }
                if (!matchedAny) continue

                val key = methodKey(method)
                for (flag in enabledUiFlags) {
                    if (methodReadsFeatureFlagBoolean(method, flag)) {
                        flagTargets.add(Triple(classDef, key, flag to true))
                    }
                }
                for (flag in disabledLeanFlags) {
                    if (methodReadsFeatureFlagBoolean(method, flag)) {
                        flagTargets.add(Triple(classDef, key, flag to false))
                    }
                }
            }
        }

        if (flagTargets.isEmpty()) {
            throw PatchException("Could not find any extra Liquid Glass or lean Haze feature flag reads.")
        }

        var uiPatched = 0
        var leanPatched = 0
        for ((classDef, key, flagAndValue) in flagTargets) {
            val (flag, value) = flagAndValue
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (patchFeatureFlagReadToBoolean(method, flag, value)) {
                if (value) uiPatched++ else leanPatched++
            }
        }

        logger.info(
            "Enable extra Liquid Glass UI & quality applied: uiFlagsEnabled=$uiPatched, leanFlagsDisabled=$leanPatched.",
        )
    }
}
