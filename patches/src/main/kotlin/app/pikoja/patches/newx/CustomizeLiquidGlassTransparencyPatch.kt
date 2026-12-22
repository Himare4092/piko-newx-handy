package app.pikoja.patches.newx

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import java.util.logging.Logger

@Suppress("unused")
val customizeLiquidGlassTransparencyPatch = patch(
    name = "Customize Liquid Glass transparency",
    description = "Customizes the default transparency of non-navigation-bar Liquid Glass elements in Dark and Light modes (also adjustable live in Handy Settings).",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)
    dependsOn(handySettingsPatch)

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

        val configCd = classDefByOrNull(HANDY_GLASS_CONFIG_TYPE)
            ?: throw PatchException("Could not find $HANDY_GLASS_CONFIG_TYPE from handySettingsPatch.")
        val mutConfig = mutableClassDefBy(configCd)
        if (!patchHandyConfigIntDefault(mutConfig, "defaultDarkGlassTransparency", targetDark)) {
            throw PatchException("Could not set Dark mode Liquid Glass default transparency.")
        }
        if (!patchHandyConfigIntDefault(mutConfig, "defaultLightGlassTransparency", targetLight)) {
            throw PatchException("Could not set Light mode Liquid Glass default transparency.")
        }

        logger.info(
            "Customize Liquid Glass transparency applied: darkDefault=$targetDark%, lightDefault=$targetLight%.",
        )
    }
}
