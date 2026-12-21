package app.pikoja.patches.newx

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.util.logging.Logger

private const val ANDROID_MAIN_SCOPE = "Lcom/x/android/main/"
private const val MAIN_SCOPE = "Lcom/x/main/"
private const val ANDROID_HAZE_SCOPE = "Lcom/x/android/haze/"
private const val HAZE_SCOPE = "Lcom/x/haze/"

internal const val GLASS_BOTTOM_NAV_FLAG = "android_x_lite_glass_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_FLAG = "android_x_lite_persistent_bottom_nav_enabled"
internal const val PERSISTENT_BOTTOM_NAV_DM_FLAG = "android_x_lite_persistent_bottom_nav_dm_enabled"
internal const val HAZE_BLUR_INFRA_FLAG = "x_lite_infra_haze_blur_enabled"

@Suppress("unused")
val liquidGlassNavBarPatch = patch(
    name = "Enable Liquid Glass navigation bar",
    description = "Enables NewX's rounded Liquid Glass bottom navigation bar and floating action button, while disabling persistent subscreen bottom nav to prevent keyboard overlap.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    execute {
        val logger = Logger.getLogger("LiquidGlassNavBarPatch")

        val glassBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavTargets = mutableListOf<Pair<ClassDef, String>>()
        val persistentBottomNavDmTargets = mutableListOf<Pair<ClassDef, String>>()
        val hazeBlurTargets = mutableListOf<Pair<ClassDef, String>>()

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
            }
        }

        if (glassBottomNavTargets.isEmpty()) {
            throw PatchException(
                "Could not find Liquid Glass bottom navigation bar flag ($GLASS_BOTTOM_NAV_FLAG).",
            )
        }
        if (persistentBottomNavTargets.isEmpty()) {
            throw PatchException(
                "Could not find persistent bottom navigation bar flag ($PERSISTENT_BOTTOM_NAV_FLAG).",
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

        var persistentNavPatched = 0
        for ((classDef, key) in persistentBottomNavTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (!patchFeatureFlagReadToBoolean(method, PERSISTENT_BOTTOM_NAV_FLAG, false)) {
                throw PatchException("Could not patch $PERSISTENT_BOTTOM_NAV_FLAG read in ${classDef.type}->$key")
            }
            persistentNavPatched++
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

        logger.info(
            "Enable Liquid Glass navigation bar applied: glassBottomNav=$glassNavPatched, " +
                "persistentNavOff=$persistentNavPatched, persistentDmNavOff=$persistentDmNavPatched, " +
                "hazeBlur=$hazeBlurPatched.",
        )
    }
}
