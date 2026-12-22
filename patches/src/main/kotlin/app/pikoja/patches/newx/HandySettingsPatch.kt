package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefByOrNull
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction12x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
import java.util.logging.Logger

internal const val HANDY_GLASS_CONFIG_TYPE = "Lapp/pikoja/extension/newx/HandyGlassConfig;"
internal const val HANDY_SETTINGS_BRIDGE_TYPE = "Lapp/pikoja/extension/newx/HandySettingsBridge;"

private const val MAIN_ACTIVITY_TYPE = "Lcom/x/android/main/MainActivity;"
private const val DRAWER_SCOPE = "Lcom/x/main/drawer/"
private const val DRAWER_DIVIDER_MARKER = "drawer_header_divider"
private val SPACER_64_DP_BITS = java.lang.Float.floatToRawIntBits(64.0f)

internal val ON_MAIN_ACTIVITY_CREATED_REF = ImmutableMethodReference(
    HANDY_SETTINGS_BRIDGE_TYPE,
    "onMainActivityCreated",
    listOf("Landroid/app/Activity;"),
    "V",
)
internal val DRAWER_TITLE_REF = ImmutableMethodReference(
    HANDY_SETTINGS_BRIDGE_TYPE,
    "drawerTitle",
    emptyList(),
    "Ljava/lang/String;",
)
internal val DRAWER_CLICK_ACTION_REF = ImmutableMethodReference(
    HANDY_SETTINGS_BRIDGE_TYPE,
    "drawerClickAction",
    emptyList(),
    "Lkotlin/jvm/functions/Function0;",
)
internal val HANDY_ICON_RES_ID_REF = ImmutableMethodReference(
    HANDY_SETTINGS_BRIDGE_TYPE,
    "handyIconResId",
    listOf("I"),
    "I",
)

private const val HANDY_ICON_DRAWABLE_PATH = "res/drawable/ic_handy_settings.xml"

/**
 * Monochrome 24dp 8-tooth settings gear outline with a centered bold "H" (matching Piko's "P" gear icon).
 */
internal val HANDY_GEAR_H_VECTOR_XML = """
    <?xml version="1.0" encoding="utf-8"?>
    <vector xmlns:android="http://schemas.android.com/apk/res/android"
        android:width="24dp"
        android:height="24dp"
        android:viewportWidth="24"
        android:viewportHeight="24">
        <path
            android:fillColor="#00000000"
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="1.7"
            android:strokeLineJoin="round"
            android:strokeLineCap="round"
            android:pathData="M10.4,2.0 L13.6,2.0 L14.1,4.3 C14.8,4.5 15.5,4.8 16.1,5.2 L18.0,4.0 L20.2,6.2 L19.0,8.1 C19.4,8.7 19.7,9.4 19.9,10.1 L22.0,10.6 L22.0,13.4 L19.9,13.9 C19.7,14.6 19.4,15.3 19.0,15.9 L20.2,17.8 L18.0,20.0 L16.1,18.8 C15.5,19.2 14.8,19.5 14.1,19.7 L13.6,22.0 L10.4,22.0 L9.9,19.7 C9.2,19.5 8.5,19.2 7.9,18.8 L6.0,20.0 L3.8,17.8 L5.0,15.9 C4.6,15.3 4.3,14.6 4.1,13.9 L2.0,13.4 L2.0,10.6 L4.1,10.1 C4.3,9.4 4.6,8.7 5.0,8.1 L3.8,6.2 L6.0,4.0 L7.9,5.2 C8.5,4.8 9.2,4.5 9.9,4.3 Z" />
        <path
            android:fillColor="#FFFFFFFF"
            android:pathData="M9.1,8.3 L10.7,8.3 L10.7,11.2 L13.3,11.2 L13.3,8.3 L14.9,8.3 L14.9,15.7 L13.3,15.7 L13.3,12.8 L10.7,12.8 L10.7,15.7 L9.1,15.7 Z" />
    </vector>
""".trimIndent() + "\n"

internal fun handyGlassFloatGetter(name: String): MethodReference = ImmutableMethodReference(
    HANDY_GLASS_CONFIG_TYPE,
    name,
    emptyList(),
    "F",
)

/**
 * Shared dependency patch that bundles the Handy Settings extension (`extensions/newx.mpe`),
 * hooks `MainActivity.onCreate`, adds the "Handy設定" / "Handy Settings" item to the NewX
 * navigation drawer (below "Piko設定" and above the theme icon), and wires glass palette alphas
 * to read dynamically from `HandyGlassConfig`.
 */
val handySettingsPatch = patch(
    description = "Adds the in-app Handy Settings entry to the NewX navigation drawer.",
) {
    extendWith("extensions/newx.mpe")

    execute {
        val logger = Logger.getLogger("HandySettingsPatch")

        var mainActivityCd: ClassDef? = null
        var drawerContentTarget: Pair<ClassDef, String>? = null
        var settingsIconFieldRef: FieldReference? = null
        val glassPaletteTargets = mutableListOf<ClassDef>()

        classDefForEach { classDef ->
            val type = classDef.type
            when {
                type == MAIN_ACTIVITY_TYPE -> mainActivityCd = classDef
                type.startsWith(DRAWER_SCOPE) -> {
                    for (method in classDef.methods) {
                        if (drawerContentTarget == null && methodContainsString(method, DRAWER_DIVIDER_MARKER)) {
                            drawerContentTarget = classDef to methodKey(method)
                        }
                        if (settingsIconFieldRef == null) {
                            settingsIconFieldRef = findSettingsGearIconField(method)
                        }
                    }
                }
                isGlassPaletteClass(classDef) -> {
                    resolveGlassAlphaSlots(classDef)
                    glassPaletteTargets.add(classDef)
                }
            }
        }

        val activityCd = mainActivityCd
            ?: throw PatchException("Could not find $MAIN_ACTIVITY_TYPE for Handy Settings initialization.")
        val mutMainActivity = mutableClassDefBy(activityCd)
        val onCreate = mutMainActivity.methods.firstOrNull {
            it.name == "onCreate" && it.parameterTypes == listOf("Landroid/os/Bundle;") && it.returnType == "V"
        } ?: throw PatchException("Could not find MainActivity.onCreate(Bundle).")
        if (!patchMainActivityOnCreateHook(onCreate)) {
            throw PatchException("Could not hook MainActivity.onCreate for Handy Settings.")
        }

        val (drawerCd, drawerKey) = drawerContentTarget
            ?: throw PatchException("Could not find NewX navigation drawer content composable in $DRAWER_SCOPE.")
        val drawerMethod = mutableClassDefBy(drawerCd).methods.first { methodKey(it) == drawerKey }
        val iconResIdField = resolveIconResIdField(classDefByOrNull("Lcom/x/icons/b;"))
        if (!patchDrawerHandySettingsRow(drawerMethod, settingsIconFieldRef, iconResIdField)) {
            throw PatchException("Could not inject Handy Settings row into ${drawerCd.type}->$drawerKey.")
        }

        val iconFile = resourceFile(HANDY_ICON_DRAWABLE_PATH)
        iconFile.parentFile?.mkdirs()
        iconFile.writeText(HANDY_GEAR_H_VECTOR_XML)

        var paletteHooks = 0
        for (paletteCd in glassPaletteTargets) {
            val slots = resolveGlassAlphaSlots(paletteCd)
            val clinit = mutableClassDefBy(paletteCd).methods.first { it.name == "<clinit>" }
            paletteHooks += replaceGlassPaletteAlphasWithRuntimeCalls(clinit, slots)
        }

        logger.info(
            "Handy Settings applied: mainActivityHook=1, drawerRow=1, dynamicPaletteAlphas=$paletteHooks.",
        )
    }
}

internal fun patchMainActivityOnCreateHook(onCreate: MutableMethod): Boolean {
    val instructions = onCreate.implementation?.instructions ?: return false
    for (i in instructions.indices) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.INVOKE_SUPER) continue
        val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef.name != "onCreate" || mRef.parameterTypes != listOf("Landroid/os/Bundle;")) continue
        val activityReg = (insn as? FiveRegisterInstruction)?.registerC ?: continue
        onCreate.addInstruction(
            i + 1,
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, activityReg, 0, 0, 0, 0, ON_MAIN_ACTIVITY_CREATED_REF),
        )
        return true
    }
    return false
}

/**
 * Finds the Settings gear icon field (`Lcom/x/icons/a;->M4:Lcom/x/icons/b;`) from the drawer's
 * "Settings and privacy" row composable (`m->m(g0, Z, Function1, d0, Composer, I)V`).
 */
internal fun findSettingsGearIconField(method: Method): FieldReference? {
    val params = method.parameterTypes.map { it.toString() }
    if (params.size != 6 ||
        params[1] != "Z" ||
        params[2] != "Lkotlin/jvm/functions/Function1;" ||
        params[4] != "Landroidx/compose/runtime/Composer;" ||
        params[5] != "I" ||
        !params[0].startsWith(DRAWER_SCOPE) ||
        !params[3].startsWith(DRAWER_SCOPE)
    ) {
        return null
    }
    val instructions = method.implementation?.instructions ?: return null
    for (insn in instructions) {
        if (insn.opcode != Opcode.SGET_OBJECT) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass.startsWith("Lcom/x/icons/") && fRef.type.startsWith("Lcom/x/icons/")) {
            return fRef
        }
    }
    return null
}

internal fun resolveIconResIdField(iconClass: ClassDef?): FieldReference? {
    val cd = iconClass ?: return null
    val intField = cd.instanceFields.firstOrNull { it.type == "I" } ?: return null
    return ImmutableFieldReference(cd.type, intField.name, "I")
}

/**
 * Injects a native X secondary drawer row ("Handy設定" / "Handy Settings") at the end of the
 * secondary drawer items loop right before the bottom 64.dp spacer and theme toggle button.
 * Uses the bundled `ic_handy_settings` ("H" gear) drawable with fallback to [preferredIconField].
 */
internal fun patchDrawerHandySettingsRow(
    drawerMethod: MutableMethod,
    preferredIconField: FieldReference?,
    iconResIdField: FieldReference? = null,
): Boolean {
    val instructions = drawerMethod.implementation?.instructions?.toList() ?: return false

    // 1. Locate the secondary drawer row composable:
    //    b0->c(Lcom/x/icons/b;, <DrawerMetrics>, Function0, String, Modifier, Composer, I)V
    var drawerRowRef: MethodReference? = null
    var metricsType: String? = null
    var fallbackIconField: FieldReference? = null

    for (insn in instructions) {
        if (insn.opcode == Opcode.INVOKE_STATIC_RANGE || insn.opcode == Opcode.INVOKE_STATIC) {
            val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            val p = mRef.parameterTypes.map { it.toString() }
            if (mRef.definingClass.startsWith(DRAWER_SCOPE) &&
                mRef.returnType == "V" &&
                p.size == 7 &&
                p[0].startsWith("Lcom/x/icons/") &&
                p[1].startsWith(DRAWER_SCOPE) &&
                p[2] == "Lkotlin/jvm/functions/Function0;" &&
                p[3] == "Ljava/lang/String;" &&
                p[4] == "Landroidx/compose/ui/Modifier;" &&
                p[5] == "Landroidx/compose/runtime/Composer;" &&
                p[6] == "I"
            ) {
                drawerRowRef = mRef
                metricsType = p[1]
            }
        } else if (insn.opcode == Opcode.SGET_OBJECT && fallbackIconField == null) {
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
            if (fRef.definingClass.startsWith("Lcom/x/icons/") && fRef.type.startsWith("Lcom/x/icons/")) {
                fallbackIconField = fRef
            }
        }
    }

    val rowRef = drawerRowRef ?: return false
    val resolvedMetricsType = metricsType ?: return false
    val iconField = preferredIconField ?: fallbackIconField ?: return false

    // 2. Locate the 64.0f Spacer + group-close helper right after the secondary items loop:
    //    const/4 v10, 0
    //    const/high16 v0, 64.0f
    //    invoke-static {vComposer, v10, vModifier, v0, vComposer}, e3->u(r0, Z, q, F, r0)V
    var spacerCallIdx = -1
    var composerReg = -1
    var spacerBoolReg = -1
    for (i in 1 until instructions.size) {
        val prev = instructions[i - 1]
        if (prev.opcode != Opcode.CONST_HIGH16 && prev.opcode != Opcode.CONST) continue
        if ((prev as? NarrowLiteralInstruction)?.narrowLiteral != SPACER_64_DP_BITS) continue

        val call = instructions[i]
        if (call.opcode != Opcode.INVOKE_STATIC) continue
        val mRef = (call as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        val p = mRef.parameterTypes.map { it.toString() }
        if (mRef.returnType == "V" &&
            p.size == 5 &&
            p[0] == "Landroidx/compose/runtime/r0;" &&
            p[1] == "Z" &&
            p[3] == "F" &&
            p[4] == "Landroidx/compose/runtime/r0;"
        ) {
            spacerCallIdx = i
            val five = call as FiveRegisterInstruction
            composerReg = five.registerC
            spacerBoolReg = five.registerD
            break
        }
    }
    if (spacerCallIdx < 2 || composerReg < 0) return false

    // Insert right BEFORE the `e3->u` call (AFTER the loop-exit label on `const/4 v10, 0` and
    // `const/high16 v0, 64.0f`), so dexlib2's `addInstructions` does not place our code before the
    // loop-exit branch target where it would be skipped by `if-ge`.
    val insertIndex = spacerCallIdx

    // 3. Locate the register holding <DrawerMetrics> (`v2`) from the nearest preceding IGET on metricsType.
    var metricsReg = -1
    for (i in (insertIndex - 1) downTo 0) {
        val insn = instructions[i]
        if (insn.opcode != Opcode.IGET) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass == resolvedMetricsType) {
            metricsReg = (insn as TwoRegisterInstruction).registerB
            break
        }
    }
    if (metricsReg < 0) return false

    // Use dead registers v7..v13 (7 contiguous regs; v0..v6 and v14 stay untouched).
    val startReg = 7
    if (metricsReg in startReg..(startReg + 6) || composerReg in startReg..(startReg + 6)) {
        return false
    }

    val moveMetrics = if (metricsReg <= 15) {
        BuilderInstruction12x(Opcode.MOVE_OBJECT, startReg + 1, metricsReg)
    } else {
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, startReg + 1, metricsReg)
    }
    val moveComposer = if (composerReg <= 15) {
        BuilderInstruction12x(Opcode.MOVE_OBJECT, startReg + 5, composerReg)
    } else {
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, startReg + 5, composerReg)
    }

    val iconType = rowRef.parameterTypes[0].toString()
    val resField = iconResIdField ?: ImmutableFieldReference(iconType, "a", "I")
    val iconCtorRef = ImmutableMethodReference(iconType, "<init>", listOf("I"), "V")

    val injected = mutableListOf(
        BuilderInstruction21c(Opcode.SGET_OBJECT, startReg, iconField),
        BuilderInstruction22c(Opcode.IGET, startReg + 1, startReg, resField),
        BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, startReg + 1, 0, 0, 0, 0, HANDY_ICON_RES_ID_REF),
        BuilderInstruction11x(Opcode.MOVE_RESULT, startReg + 1),
        BuilderInstruction21c(Opcode.NEW_INSTANCE, startReg, ImmutableTypeReference(iconType)),
        BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, startReg, startReg + 1, 0, 0, 0, iconCtorRef),
        moveMetrics,
        BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, DRAWER_CLICK_ACTION_REF),
        BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, startReg + 2),
        BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, DRAWER_TITLE_REF),
        BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, startReg + 3),
        BuilderInstruction11n(Opcode.CONST_4, startReg + 4, 0),
        moveComposer,
        BuilderInstruction11n(Opcode.CONST_4, startReg + 6, 0),
        BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, startReg, 7, rowRef),
    )
    if (spacerBoolReg in startReg..(startReg + 6)) {
        injected.add(constZeroInstruction(spacerBoolReg))
    }

    drawerMethod.addInstructions(insertIndex, injected)
    return true
}

internal fun replaceGlassPaletteAlphasWithRuntimeCalls(
    clinit: MutableMethod,
    slots: GlassAlphaSlots,
): Int {
    val instructions = clinit.implementation?.instructions ?: return 0
    val replacements = mutableListOf<Pair<Int, MethodReference>>()
    for (idx in slots.dockIndices) {
        replacements.add(idx to handyGlassFloatGetter("getNavBarAlpha"))
    }
    for (idx in slots.normalDarkIndices) {
        replacements.add(idx to handyGlassFloatGetter("getDarkGlassAlpha"))
    }
    for (idx in slots.normalLightIndices) {
        replacements.add(idx to handyGlassFloatGetter("getLightGlassAlpha"))
    }

    var patched = 0
    for ((index, getterRef) in replacements.sortedByDescending { it.first }) {
        val existing = instructions.getOrNull(index) as? OneRegisterInstruction ?: continue
        if (existing.opcode != Opcode.CONST && existing.opcode != Opcode.CONST_HIGH16) continue
        val regA = existing.registerA
        clinit.replaceInstruction(
            index,
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getterRef),
        )
        clinit.addInstruction(
            index + 1,
            BuilderInstruction11x(Opcode.MOVE_RESULT, regA),
        )
        patched++
    }
    return patched
}

internal fun patchHandyConfigIntDefault(
    configClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
    methodName: String,
    value: Int,
): Boolean {
    val method = configClass.methods.firstOrNull {
        it.name == methodName && it.parameterTypes.isEmpty() && it.returnType == "I"
    } ?: return false
    method.addInstructions(
        0,
        listOf(
            BuilderInstruction21s(Opcode.CONST_16, 0, value),
            BuilderInstruction11x(Opcode.RETURN, 0),
        ),
    )
    return true
}

internal fun patchHandyConfigBooleanDefault(
    configClass: app.morphe.patcher.util.proxy.mutableTypes.MutableClass,
    methodName: String,
    value: Boolean,
): Boolean {
    val method = configClass.methods.firstOrNull {
        it.name == methodName && it.parameterTypes.isEmpty() && it.returnType == "Z"
    } ?: return false
    method.addInstructions(
        0,
        listOf(
            BuilderInstruction11n(Opcode.CONST_4, 0, if (value) 1 else 0),
            BuilderInstruction11x(Opcode.RETURN, 0),
        ),
    )
    return true
}
