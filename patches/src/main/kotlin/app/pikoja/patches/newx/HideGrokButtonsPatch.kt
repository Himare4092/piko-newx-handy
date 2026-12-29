package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import java.util.logging.Logger

private const val TIMELINE_POST_SCOPE = "Lcom/x/urt/items/post/"
private const val COMMON_POST_SCOPE = "Lcom/x/ui/common/post/"
private const val POST_GROK_SCOPE = "Lcom/x/urt/items/post/grok/"
private const val POST_DETAIL_SCOPE = "Lcom/x/postdetail/"
private const val PROFILE_HEADER_SCOPE = "Lcom/x/profile/header/"

private const val ANALYZE_TIMELINES_FLAG = "grok_android_analyze_timelines_enabled"
private const val DOWNLOAD_GROK_CTA_FLAG = "grok_android_download_grok_cta_enabled"
private val OPTIONAL_POST_GROK_CTA_FLAGS = setOf(
    "grok_android_imagine_cta_enabled",
    "grok_edit_with_grok_button_under_post_focal_enabled",
    "grok_edit_with_grok_button_under_post_preview_enabled",
)

private const val PROFILE_COVER_PREFIX = "ProfileCoverTrailingActions("
private val PROFILE_COVER_GROK_FIELDS = listOf("grok", "grokBotOffer")
private const val PROFILE_MENU_PREFIX = "ProfileMenuItems("
private val PROFILE_MENU_GROK_FIELDS = listOf("askGrokItem", "grokBotOfferItem")

@Suppress("unused")
val hideGrokButtonsPatch = patch(
    name = "Hide Grok buttons",
    description = "Hides Grok buttons on timeline posts, post details, profile headers, and Try Grok CTA buttons under posts.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    execute {
        val logger = Logger.getLogger("HideGrokButtonsPatch")

        val timelinePostTargets = mutableListOf<Pair<ClassDef, String>>()
        val postDetailTargets = mutableListOf<Pair<ClassDef, String>>()
        val requiredCtaTargets = mutableListOf<Pair<ClassDef, String>>()
        val optionalCtaTargets = mutableListOf<Pair<ClassDef, String>>()
        val profileCoverTargets = mutableListOf<Pair<ClassDef, String>>()
        val profileMenuTargets = mutableListOf<Pair<ClassDef, String>>()

        classDefForEach { classDef ->
            val type = classDef.type
            when {
                type.startsWith(POST_GROK_SCOPE) -> {
                    for (method in classDef.methods) {
                        if (method.returnType != "Z") continue
                        if (methodContainsString(method, DOWNLOAD_GROK_CTA_FLAG)) {
                            requiredCtaTargets.add(classDef to methodKey(method))
                        } else if (OPTIONAL_POST_GROK_CTA_FLAGS.any { methodContainsString(method, it) }) {
                            optionalCtaTargets.add(classDef to methodKey(method))
                        }
                    }
                }

                type.startsWith(TIMELINE_POST_SCOPE) || type.startsWith(COMMON_POST_SCOPE) -> {
                    for (method in classDef.methods) {
                        if (method.returnType == "Z" && methodContainsString(method, ANALYZE_TIMELINES_FLAG)) {
                            timelinePostTargets.add(classDef to methodKey(method))
                        }
                    }
                }

                type.startsWith(POST_DETAIL_SCOPE) -> {
                    for (method in classDef.methods) {
                        if (method.returnType == "V" && methodContainsString(method, ANALYZE_TIMELINES_FLAG)) {
                            postDetailTargets.add(classDef to methodKey(method))
                        }
                    }
                }

                type.startsWith(PROFILE_HEADER_SCOPE) -> {
                    for (fieldName in findToStringFieldNames(classDef, PROFILE_COVER_PREFIX, PROFILE_COVER_GROK_FIELDS)) {
                        profileCoverTargets.add(classDef to fieldName)
                    }
                    for (fieldName in findToStringFieldNames(classDef, PROFILE_MENU_PREFIX, PROFILE_MENU_GROK_FIELDS)) {
                        profileMenuTargets.add(classDef to fieldName)
                    }
                }
            }
        }

        if (timelinePostTargets.isEmpty()) {
            throw PatchException("Could not find timeline post Grok button check ($ANALYZE_TIMELINES_FLAG).")
        }
        if (postDetailTargets.isEmpty()) {
            throw PatchException("Could not find post detail Grok button updater ($ANALYZE_TIMELINES_FLAG).")
        }
        if (requiredCtaTargets.isEmpty()) {
            throw PatchException("Could not find Try Grok CTA check ($DOWNLOAD_GROK_CTA_FLAG).")
        }
        if (profileCoverTargets.isEmpty()) {
            throw PatchException("Could not find ProfileCoverTrailingActions Grok field.")
        }

        var timelinePatched = 0
        for ((classDef, key) in timelinePostTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            patchMethodToReturnFalse(method)
            timelinePatched++
        }

        var postDetailPatched = 0
        for ((classDef, key) in postDetailTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            if (!patchFeatureFlagReadToFalse(method, ANALYZE_TIMELINES_FLAG)) {
                throw PatchException("Could not patch $ANALYZE_TIMELINES_FLAG read in ${classDef.type}->$key")
            }
            postDetailPatched++
        }

        var ctaPatched = 0
        for ((classDef, key) in (requiredCtaTargets + optionalCtaTargets)) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            patchMethodToReturnFalse(method)
            ctaPatched++
        }

        var profileCoverPatched = 0
        for ((classDef, fieldName) in profileCoverTargets) {
            val mutableClass = mutableClassDefBy(classDef)
            val count = patchConstructorFieldToNull(mutableClass, fieldName)
            if (count == 0) {
                throw PatchException("Could not null out field '$fieldName' in ${classDef.type} constructor.")
            }
            profileCoverPatched += count
        }

        var profileMenuPatched = 0
        for ((classDef, fieldName) in profileMenuTargets) {
            val mutableClass = mutableClassDefBy(classDef)
            profileMenuPatched += patchConstructorFieldToNull(mutableClass, fieldName)
        }

        logger.info(
            "Hide Grok buttons applied: timeline=$timelinePatched, postDetail=$postDetailPatched, " +
                "postCta=$ctaPatched, profileCover=$profileCoverPatched, profileMenu=$profileMenuPatched.",
        )
    }
}

internal fun methodKey(method: Method): String =
    "${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}"

internal fun methodContainsString(method: Method, target: String): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    for (insn in instructions) {
        val opcode = insn.opcode
        if (opcode != Opcode.CONST_STRING && opcode != Opcode.CONST_STRING_JUMBO) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (ref.string == target) return true
    }
    return false
}

internal fun constBooleanInstruction(register: Int, value: Boolean): BuilderInstruction {
    val literal = if (value) 1 else 0
    return if (register <= 0xF) {
        BuilderInstruction11n(Opcode.CONST_4, register, literal)
    } else {
        BuilderInstruction21s(Opcode.CONST_16, register, literal)
    }
}

internal fun constZeroInstruction(register: Int): BuilderInstruction =
    constBooleanInstruction(register, false)

internal fun patchMethodToReturnFalse(method: MutableMethod) {
    method.addInstructions(
        0,
        listOf(
            BuilderInstruction11n(Opcode.CONST_4, 0, 0),
            BuilderInstruction11x(Opcode.RETURN, 0),
        ),
    )
}

/**
 * Finds the `FeatureSwitchesRepository;->getBoolean/peekBoolean(flagName, ...)` call following
 * `const-string flagName` and overrides the subsequent `move-result vX` register to [value].
 */
internal fun patchFeatureFlagReadToBoolean(
    method: MutableMethod,
    flagName: String,
    value: Boolean,
): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    var patched = false
    // Patch from highest index to lowest so earlier indices stay valid.
    val insertPoints = mutableListOf<Pair<Int, Int>>()

    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST_STRING && insn.opcode != Opcode.CONST_STRING_JUMBO) continue
        val strRef = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (strRef.string != flagName) continue

        // Search a short window after const-string for the boolean flag read followed by move-result.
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

            val moveResult = instructions.getOrNull(j + 1) ?: continue
            if (moveResult.opcode != Opcode.MOVE_RESULT) continue
            val resultReg = (moveResult as OneRegisterInstruction).registerA
            insertPoints.add((j + 2) to resultReg)
            break
        }
    }

    for ((insertIndex, reg) in insertPoints.sortedByDescending { it.first }) {
        method.addInstruction(insertIndex, constBooleanInstruction(reg, value))
        patched = true
    }
    return patched
}

internal fun patchFeatureFlagReadToFalse(method: MutableMethod, flagName: String): Boolean =
    patchFeatureFlagReadToBoolean(method, flagName, false)

/**
 * Inspects `toString()` for a Kotlin data class whose `toString()` starts with [classPrefix]
 * (e.g. `"ProfileCoverTrailingActions("`) and returns all instance field names read immediately
 * after any of [targetFieldNames] (whether first field `"$classPrefix$name="` or subsequent
 * field `", $name="`).
 */
internal fun findToStringFieldNames(
    classDef: ClassDef,
    classPrefix: String,
    targetFieldNames: List<String>,
): List<String> {
    val toStringMethod = classDef.methods.firstOrNull {
        it.name == "toString" && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
    } ?: return emptyList()

    val instructions = toStringMethod.implementation?.instructions?.toList() ?: return emptyList()
    val hasPrefix = instructions.any { insn ->
        (insn.opcode == Opcode.CONST_STRING || insn.opcode == Opcode.CONST_STRING_JUMBO) &&
            ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string?.startsWith(classPrefix) == true
    }
    if (!hasPrefix) return emptyList()

    val markers = targetFieldNames.flatMap { name -> listOf("$classPrefix$name=", ", $name=") }.toSet()
    val found = mutableListOf<String>()
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST_STRING && insn.opcode != Opcode.CONST_STRING_JUMBO) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (ref.string !in markers) continue

        val windowEnd = minOf(instructions.size - 1, i + 6)
        for (j in (i + 1)..windowEnd) {
            val next = instructions[j]
            if (next.opcode == Opcode.IGET_OBJECT) {
                val fieldRef = (next as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (fieldRef.definingClass == classDef.type && fieldRef.name !in found) {
                    found.add(fieldRef.name)
                    break
                }
            }
        }
    }
    return found
}

/**
 * Inspects `toString()` for a data-class field marker (e.g. `"ProfileCoverTrailingActions(grok="`)
 * and returns the name of the instance field read immediately after that marker.
 */
internal fun findToStringFieldName(classDef: ClassDef, marker: String): String? {
    val toStringMethod = classDef.methods.firstOrNull {
        it.name == "toString" && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
    } ?: return null

    val instructions = toStringMethod.implementation?.instructions?.toList() ?: return null
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.CONST_STRING && insn.opcode != Opcode.CONST_STRING_JUMBO) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? StringReference ?: continue
        if (ref.string != marker) continue

        val windowEnd = minOf(instructions.size - 1, i + 6)
        for (j in (i + 1)..windowEnd) {
            val next = instructions[j]
            if (next.opcode == Opcode.IGET_OBJECT) {
                val fieldRef = (next as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (fieldRef.definingClass == classDef.type) {
                    return fieldRef.name
                }
            }
        }
    }
    return null
}

/**
 * Finds `iput-object vA, vB -> fieldName` in constructors of [mutableClass] and forces `vA = null`
 * immediately before storing into the field.
 */
internal fun patchConstructorFieldToNull(mutableClass: MutableClass, fieldName: String): Int {
    var patchedConstructors = 0
    for (method in mutableClass.methods) {
        if (method.name != "<init>") continue
        val instructions = method.implementation?.instructions ?: continue
        val insertPoints = mutableListOf<Pair<Int, Int>>()

        for (i in instructions.indices) {
            val insn = instructions[i]
            if (insn.opcode != Opcode.IPUT_OBJECT) continue
            val fieldRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fieldRef.definingClass == mutableClass.type && fieldRef.name == fieldName) {
                val valueReg = (insn as TwoRegisterInstruction).registerA
                insertPoints.add(i to valueReg)
            }
        }

        if (insertPoints.isNotEmpty()) {
            for ((index, reg) in insertPoints.sortedByDescending { it.first }) {
                method.addInstruction(index, constZeroInstruction(reg))
            }
            patchedConstructors++
        }
    }
    return patchedConstructors
}
