package app.pikoja.patches.newx

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.util.logging.Logger

@Suppress("unused")
val customizeLiquidGlassTransparencyPatch = patch(
    name = "Customize Liquid Glass transparency",
    description = "Customizes the transparency of non-navigation-bar Liquid Glass elements in Dark and Light modes.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    val darkTransparency by intOption(
        key = "darkTransparency",
        default = DEFAULT_DARK_GLASS_TRANSPARENCY,
        values = mapOf(
            "X default (50%)" to 50,
            "Frosted (35%)" to 35,
            "Clear (65%)" to 65,
            "Very clear (80%)" to 80,
            "Crystal clear (90%)" to 90,
        ),
        title = "Dark mode glass transparency (%)",
        description = "Transparency of non-navigation-bar Liquid Glass elements in Dark mode (0 = opaque, 100 = fully clear; X default is 50%).",
        required = true,
    ) { it != null && it in 0..100 }

    val lightTransparency by intOption(
        key = "lightTransparency",
        default = DEFAULT_LIGHT_GLASS_TRANSPARENCY,
        values = mapOf(
            "X default (60%)" to 60,
            "Frosted (40%)" to 40,
            "Clear (75%)" to 75,
            "Very clear (85%)" to 85,
            "Crystal clear (90%)" to 90,
        ),
        title = "Light mode glass transparency (%)",
        description = "Transparency of non-navigation-bar Liquid Glass elements in Light mode (0 = opaque, 100 = fully clear; X default is 60%).",
        required = true,
    ) { it != null && it in 0..100 }

    execute {
        val logger = Logger.getLogger("CustomizeLiquidGlassTransparencyPatch")
        val targetDark = darkTransparency ?: DEFAULT_DARK_GLASS_TRANSPARENCY
        val targetLight = lightTransparency ?: DEFAULT_LIGHT_GLASS_TRANSPARENCY

        val glassPaletteTargets = mutableListOf<ClassDef>()
        classDefForEach { classDef ->
            if (isGlassPaletteClass(classDef)) {
                resolveGlassAlphaSlots(classDef)
                glassPaletteTargets.add(classDef)
            }
        }

        if (glassPaletteTargets.isEmpty()) {
            throw PatchException("Could not find Liquid Glass palette classes in $GLASS_UI_SCOPE.")
        }

        var darkPatched = 0
        var lightPatched = 0

        if (targetDark != DEFAULT_DARK_GLASS_TRANSPARENCY) {
            val newDarkAlpha = transparencyToAlpha(targetDark)
            for (classDef in glassPaletteTargets) {
                val slots = resolveGlassAlphaSlots(classDef)
                val clinit = mutableClassDefBy(classDef).methods.first { it.name == "<clinit>" }
                darkPatched += replaceFloatConstantsAt(clinit, slots.normalDarkIndices, newDarkAlpha)
            }
            if (darkPatched == 0) {
                throw PatchException("Could not patch Dark mode Liquid Glass transparency.")
            }
        }

        if (targetLight != DEFAULT_LIGHT_GLASS_TRANSPARENCY) {
            val newLightAlpha = transparencyToAlpha(targetLight)
            for (classDef in glassPaletteTargets) {
                val slots = resolveGlassAlphaSlots(classDef)
                val clinit = mutableClassDefBy(classDef).methods.first { it.name == "<clinit>" }
                lightPatched += replaceFloatConstantsAt(clinit, slots.normalLightIndices, newLightAlpha)
            }
            if (lightPatched == 0) {
                throw PatchException("Could not patch Light mode Liquid Glass transparency.")
            }
        }

        logger.info(
            "Customize Liquid Glass transparency applied: dark=$targetDark% (patched=$darkPatched), " +
                "light=$targetLight% (patched=$lightPatched).",
        )
    }
}
