package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.pikoja.patches.newx.Constants.COMPATIBILITY_NEW_X
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

private const val MAIN_PACKAGE_SCOPE = "Lcom/x/main/"
private const val COMPOSE_CORE_SCOPE = "Lcom/x/compose/core/"
private const val LANDING_API_SCOPE = "Lcom/x/main/api/landing/"
private const val HAZE_TYPE_PREFIX = "Ldev/chrisbanes/haze/"
private const val COMPOSER_TYPE = "Landroidx/compose/runtime/Composer;"
private const val BOOLEAN_BOX_TYPE = "Ljava/lang/Boolean;"

@Suppress("unused")
val forceBottomNavBarPatch = patch(
    name = "Force bottom navigation bar on tablets",
    description = "Forces the bottom navigation bar instead of the left vertical navigation rail on Android tablets (including landscape and portrait modes), while keeping centered large-screen feed width.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_NEW_X)

    execute {
        val logger = Logger.getLogger("ForceBottomNavBarPatch")

        var shellClass: ClassDef? = null
        var shellMethodKey: String? = null
        var callerMethodKey: String? = null
        var largeScreenLocalField: FieldReference? = null

        val glassFloatingCheckTargets = mutableListOf<Pair<ClassDef, String>>()

        classDefForEach { classDef ->
            val type = classDef.type
            if (type.startsWith(MAIN_PACKAGE_SCOPE) && shellClass == null) {
                for (method in classDef.methods) {
                    if (!isMainBottomBarShellMethod(method)) continue
                    val localField = findLargeScreenLocalField(method) ?: continue
                    val caller = classDef.methods.firstOrNull { candidate ->
                        candidate != method &&
                            callsMethod(candidate, classDef.type, method) &&
                            readsField(candidate, localField)
                    } ?: continue

                    shellClass = classDef
                    shellMethodKey = methodKey(method)
                    callerMethodKey = methodKey(caller)
                    largeScreenLocalField = localField
                    break
                }
            }
        }

        val resolvedShellClass = shellClass
            ?: throw PatchException("Could not find MainLanding navigation shell class in $MAIN_PACKAGE_SCOPE.")
        val resolvedShellKey = shellMethodKey!!
        val resolvedCallerKey = callerMethodKey!!
        val resolvedLocalField = largeScreenLocalField!!

        // Optional: allow floating glass buttons to stay enabled when bottom nav is forced on tablets.
        classDefForEach { classDef ->
            if (!classDef.type.startsWith(GLASS_UI_SCOPE)) return@classDefForEach
            for (method in classDef.methods) {
                if (method.parameterTypes == listOf(COMPOSER_TYPE) &&
                    method.returnType == "Z" &&
                    readsField(method, resolvedLocalField)
                ) {
                    glassFloatingCheckTargets.add(classDef to methodKey(method))
                }
            }
        }

        val mutableShellClass = mutableClassDefBy(resolvedShellClass)
        val shellMethod = mutableShellClass.methods.first { methodKey(it) == resolvedShellKey }
        val callerMethod = mutableShellClass.methods.first { methodKey(it) == resolvedCallerKey }

        val shellPatched = patchLargeScreenLocalReadToFalse(shellMethod, resolvedLocalField)
        if (shellPatched == 0) {
            throw PatchException(
                "Could not patch large-screen rail check in ${resolvedShellClass.type}->$resolvedShellKey.",
            )
        }

        val callerLocalPatched = patchLargeScreenLocalReadToFalse(callerMethod, resolvedLocalField)
        val callerSidebarsPatched = patchSidebarsLayoutCallToFalse(callerMethod)
        if (callerLocalPatched == 0 || callerSidebarsPatched == 0) {
            throw PatchException(
                "Could not patch tablet rail checks in ${resolvedShellClass.type}->$resolvedCallerKey " +
                    "(local=$callerLocalPatched, sidebars=$callerSidebarsPatched).",
            )
        }

        var glassFloatingPatched = 0
        for ((classDef, key) in glassFloatingCheckTargets) {
            val method = mutableClassDefBy(classDef).methods.first { methodKey(it) == key }
            glassFloatingPatched += patchLargeScreenLocalReadToFalse(method, resolvedLocalField)
        }

        logger.info(
            "Force bottom navigation bar on tablets applied: shell=$shellPatched, " +
                "callerLocal=$callerLocalPatched, callerSidebars=$callerSidebarsPatched, " +
                "glassFloating=$glassFloatingPatched.",
        )
    }
}

/**
 * Identifies the MainLanding layout shell method (`e0->h` in 12.53.0, `l0->j` in 12.48.1)
 * that chooses between Navigation Rail and Bottom Navigation Bar (calling GlassBottomBar).
 */
internal fun isMainBottomBarShellMethod(method: Method): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    var callsGlassBottomBar = false
    for (insn in instructions) {
        if (insn.opcode != Opcode.INVOKE_STATIC && insn.opcode != Opcode.INVOKE_STATIC_RANGE) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (ref.definingClass.startsWith(GLASS_UI_SCOPE) &&
            ref.parameterTypes.any { it.toString().startsWith(HAZE_TYPE_PREFIX) }
        ) {
            callsGlassBottomBar = true
            break
        }
    }
    return callsGlassBottomBar
}

internal fun findLargeScreenLocalField(method: Method): FieldReference? {
    val instructions = method.implementation?.instructions?.toList() ?: return null
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.SGET_OBJECT) continue
        val fieldRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (!fieldRef.definingClass.startsWith(COMPOSE_CORE_SCOPE)) continue
        if (!fieldRef.type.startsWith("Landroidx/compose/runtime/")) continue

        val windowEnd = minOf(instructions.size - 1, i + 8)
        for (j in (i + 1)..windowEnd) {
            val next = instructions[j]
            if (next.opcode != Opcode.INVOKE_VIRTUAL) continue
            val mRef = (next as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if (mRef.definingClass == BOOLEAN_BOX_TYPE && mRef.name == "booleanValue" && mRef.returnType == "Z") {
                return fieldRef
            }
        }
    }
    return null
}

internal fun callsMethod(caller: Method, targetClass: String, target: Method): Boolean {
    val instructions = caller.implementation?.instructions ?: return false
    for (insn in instructions) {
        val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (ref.definingClass == targetClass &&
            ref.name == target.name &&
            ref.returnType == target.returnType &&
            ref.parameterTypes == target.parameterTypes
        ) {
            return true
        }
    }
    return false
}

internal fun readsField(method: Method, field: FieldReference): Boolean {
    val instructions = method.implementation?.instructions ?: return false
    for (insn in instructions) {
        if (insn.opcode != Opcode.SGET_OBJECT) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (ref.definingClass == field.definingClass && ref.name == field.name && ref.type == field.type) {
            return true
        }
    }
    return false
}

/**
 * Overrides `Boolean.booleanValue()Z` + `move-result vX` immediately following a read of [localField]
 * to `0` (`false`).
 */
internal fun patchLargeScreenLocalReadToFalse(
    method: MutableMethod,
    localField: FieldReference,
): Int {
    val instructions = method.implementation?.instructions ?: return 0
    val insertPoints = mutableListOf<Pair<Int, Int>>()

    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.SGET_OBJECT) continue
        val fieldRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fieldRef.definingClass != localField.definingClass ||
            fieldRef.name != localField.name ||
            fieldRef.type != localField.type
        ) {
            continue
        }

        val windowEnd = minOf(instructions.size - 1, i + 8)
        for (j in (i + 1)..windowEnd) {
            val call = instructions[j]
            if (call.opcode != Opcode.INVOKE_VIRTUAL) continue
            val mRef = (call as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if (mRef.definingClass != BOOLEAN_BOX_TYPE || mRef.name != "booleanValue" || mRef.returnType != "Z") {
                continue
            }
            val moveResult = instructions.getOrNull(j + 1) ?: continue
            if (moveResult.opcode != Opcode.MOVE_RESULT) continue
            val reg = (moveResult as OneRegisterInstruction).registerA
            insertPoints.add((j + 2) to reg)
            break
        }
    }

    for ((insertIndex, reg) in insertPoints.sortedByDescending { it.first }) {
        method.addInstruction(insertIndex, constZeroInstruction(reg))
    }
    return insertPoints.size
}

/**
 * Overrides the static helper call `(LandingComponent, Composer) -> Boolean`
 * (`isSidebarsLayout`) result register to `0` (`false`).
 */
internal fun patchSidebarsLayoutCallToFalse(method: MutableMethod): Int {
    val instructions = method.implementation?.instructions ?: return 0
    val insertPoints = mutableListOf<Pair<Int, Int>>()

    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.INVOKE_STATIC && insn.opcode != Opcode.INVOKE_STATIC_RANGE) continue
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef.returnType != "Z" || mRef.parameterTypes.size != 2) continue
        if (!mRef.parameterTypes[0].toString().startsWith(LANDING_API_SCOPE)) continue
        if (mRef.parameterTypes[1].toString() != COMPOSER_TYPE) continue

        val moveResult = instructions.getOrNull(i + 1) ?: continue
        if (moveResult.opcode != Opcode.MOVE_RESULT) continue
        val reg = (moveResult as OneRegisterInstruction).registerA
        insertPoints.add((i + 2) to reg)
    }

    for ((insertIndex, reg) in insertPoints.sortedByDescending { it.first }) {
        method.addInstruction(insertIndex, constZeroInstruction(reg))
    }
    return insertPoints.size
}
