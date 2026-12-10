package app.pikoja.patches.newx

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.util.logging.Logger

private const val POST_ITEMS_SCOPE = "Lcom/x/urt/items/post/"
private const val POST_OPTIONS_SCOPE = "Lcom/x/urt/items/post/options/"
private const val QUICK_PROMOTE_ENABLED_FLAG = "x_lite_quick_promote_enabled"

@Suppress("unused")
val hideBoostButtonPatch = patch(
    name = "Hide Boost button",
    description = "Hides the Boost button shown next to your name on your own post detail screen.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    execute {
        val logger = Logger.getLogger("HideBoostButtonPatch")
        val targets = mutableListOf<Pair<ClassDef, String>>()

        classDefForEach { classDef ->
            val type = classDef.type
            if (!type.startsWith(POST_ITEMS_SCOPE) || type.startsWith(POST_OPTIONS_SCOPE)) return@classDefForEach

            for (method in classDef.methods) {
                if (method.returnType == "Z" && methodContainsString(method, QUICK_PROMOTE_ENABLED_FLAG)) {
                    targets.add(classDef to methodKey(method))
                }
            }
        }

        if (targets.isEmpty()) {
            throw PatchException(
                "Could not find post Boost button eligibility check ($QUICK_PROMOTE_ENABLED_FLAG).",
            )
        }

        var patchedCount = 0
        for ((classDef, key) in targets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            patchMethodToReturnFalse(method)
            patchedCount++
        }

        logger.info("Hide Boost button applied: quickPromoteEligibility=$patchedCount.")
    }
}
