package app.pikoja.patches.newx

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction12x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction51l
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference

internal const val HANDY_GLASS_LENS_BRIDGE_TYPE = "Lapp/pikoja/extension/newx/HandyGlassLensBridge;"
internal const val HANDY_LENS_LAYOUT_FN_TYPE = "Lapp/pikoja/extension/newx/HandyLensLayoutFn;"
internal const val HANDY_LENS_PLACE_FN_TYPE = "Lapp/pikoja/extension/newx/HandyLensPlaceFn;"
internal const val HANDY_LENS_GRAPHICS_FN_TYPE = "Lapp/pikoja/extension/newx/HandyLensGraphicsFn;"
internal const val HANDY_LENS_STYLE_FN_TYPE = "Lapp/pikoja/extension/newx/HandyLensStyleFn;"
internal const val HANDY_SURFACE_STYLE_FN_TYPE = "Lapp/pikoja/extension/newx/HandySurfaceStyleFn;"

private const val HANDY_RENDER_TOUCH_LENS_NAME = "handyRenderTouchLens"
private const val HANDY_BUILD_LENS_STYLES_NAME = "handyBuildLensStyles"
private const val HANDY_LENS_GROUP_KEY = 0x48414E44 // "HAND"
private const val HAZE_GLASS_DEFAULT_MASK = 1016

internal data class TouchLensRefs(
    // GlassBottomBar (c->c) & pill state
    val glassCType: String,
    val pillStateType: String,
    val liftAnimField: FieldReference,
    val tabAnimField: FieldReference,
    val animatableGetValueRef: MethodReference,
    val expansionAnimType: String,
    val expansionStateField: FieldReference,
    val stateGetValueRef: MethodReference,
    // Haze
    val hazeStateType: String,
    val hazeStateInitRef: MethodReference,
    val hazeSourceModifierRef: MethodReference,
    val hazeInputFactoryRef: MethodReference,
    val hazeSelectionAllField: FieldReference,
    val hazePerfConfigRef: MethodReference,
    val hazeGlassModifierRef: MethodReference,
    val glassStyleType: String,
    val glassStyleThenRef: MethodReference,
    val transparentStyleFactoryRef: MethodReference,
    // Independent lens blur (GlassOptics + GlassStyleScope)
    val glassOpticsType: String,
    val clearOpticsField: FieldReference,
    val opticsPrimaryCtorRef: MethodReference,
    val opticsFieldA: FieldReference,
    val opticsFieldB: FieldReference,
    val opticsFieldC: FieldReference,
    val opticsFieldD: FieldReference,
    val opticsFieldF: FieldReference,
    val opticsFieldG: FieldReference,
    val opticsFieldH: FieldReference,
    val blurWrapperType: String,
    val blurWrapperCtorRef: MethodReference,
    val dpBoxType: String,
    val dpBoxCtorRef: MethodReference,
    val glassStyleScopeType: String,
    val glassStyleScopeValuesField: FieldReference,
    val glassStyleValuesOpticsField: FieldReference,
    val glassStyleValuesChromaModeField: FieldReference,
    val glassStyleValuesContentNormalBlendField: FieldReference,
    val glassStyleValuesSpecularExponentField: FieldReference,
    val glassStyleValuesFresnelExponentField: FieldReference,
    val scopeSetTintRef: MethodReference,
    val scopeSetSpecularRef: MethodReference,
    val scopeSetAmbientRef: MethodReference,
    val scopeSetChromaRef: MethodReference,
    val scopeSetContrastRef: MethodReference,
    val scopeSetChromaMultRef: MethodReference,
    val chromaModeFullField: FieldReference,
    val chromaModeSimpleField: FieldReference,
    // Glass N0 & Rim & Draw
    val circleShapeField: FieldReference,
    val dropShadowField: FieldReference,
    val dropShadowModifierRef: MethodReference,
    val clipModifierRef: MethodReference,
    val glassRimModifierRef: MethodReference,
    // Compose runtime
    val composerImplType: String,
    val composerStartReplaceGroupRef: MethodReference,
    val composerRememberReadRef: MethodReference,
    val composerRememberWriteRef: MethodReference,
    val composerEmptyField: FieldReference,
    val composerHashField: FieldReference,
    val composerCurrentMapRef: MethodReference,
    val composerStartNodeRef: MethodReference,
    val composerInsertingField: FieldReference,
    val composerCreateNodeRef: MethodReference,
    val composerUseNodeRef: MethodReference,
    val composerEndRef: MethodReference,
    val composeNodeFactoryField: FieldReference,
    val setMeasurePolicyField: FieldReference,
    val setResolvedMapField: FieldReference,
    val setCompositeKeyHashField: FieldReference,
    val setModifierField: FieldReference,
    val updaterSetRef: MethodReference,
    val materializeModifierRef: MethodReference,
    // Compose layout & graphics
    val modifierCompanionField: FieldReference,
    val boxScopeInstanceField: FieldReference,
    val boxScopeMatchParentSizeRef: MethodReference,
    val boxMeasurePolicyRef: MethodReference,
    val alignmentTopStartField: FieldReference,
    val modifierLayoutRef: MethodReference,
    val graphicsLayerModifierRef: MethodReference,
    val graphicsLayerScopeType: String,
    val setScaleXRef: MethodReference,
    val setScaleYRef: MethodReference,
    val setAlphaRef: MethodReference,
    val measureScopeType: String,
    val measureScopeLayoutRef: MethodReference,
    val measurableType: String,
    val measurableMeasureRef: MethodReference,
    val placeableType: String,
    val placementScopeType: String,
    val placementScopePlaceRef: MethodReference,
    val constraintsBoxType: String,
    val constraintsValueField: FieldReference,
    val constraintsMaxWidthRef: MethodReference,
    val constraintsMaxHeightRef: MethodReference,
    val constraintsFactoryRef: MethodReference,
    val emptyMapField: FieldReference,
    val xdsThemeIsDarkField: FieldReference,
)

/**
 * Dynamically discovers every obfuscated Compose / Haze reference required to build the nested
 * Haze overflowing touch/slide Liquid Glass lens without hardcoding obfuscated names.
 */
internal fun discoverTouchLensRefs(
    glassBottomBarClass: ClassDef,
    glassBottomBarMethod: Method,
    classByType: (String) -> ClassDef?,
    hazeClasses: List<ClassDef>,
): TouchLensRefs? {
    fun missing(what: String): TouchLensRefs? {
        java.util.logging.Logger.getLogger("LiquidGlassTouchLens").warning("Missing TouchLensRef: $what")
        return null
    }
    val insns = glassBottomBarMethod.implementation?.instructions?.toList() ?: return missing("glassBottomBarMethod.impl")
    val params = glassBottomBarMethod.parameterTypes.map { it.toString() }
    val expansionAnimType = params.firstOrNull { it.startsWith("Landroidx/compose/animation/core/") } ?: return missing("expansionAnimType")
    val hazeStateType = params.firstOrNull { it.startsWith("Ldev/chrisbanes/haze/") } ?: return missing("hazeStateType")

    // Find pillStateType (new-instance Lcom/x/ui/common/glass/... followed by <init>(I)V)
    var pillStateType: String? = null
    for (i in insns.indices) {
        if (insns[i].opcode != Opcode.INVOKE_DIRECT) continue
        val ref = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (ref.definingClass.startsWith(GLASS_UI_SCOPE) && ref.name == "<init>" && ref.parameterTypes == listOf("I")) {
            pillStateType = ref.definingClass
            break
        }
    }
    pillStateType ?: return null

    // Find n0->c(...) call inside GlassBottomBar
    var n0ClassType: String? = null
    var n0MethodKey: String? = null
    for (insn in insns) {
        if (insn.opcode != Opcode.INVOKE_STATIC_RANGE && insn.opcode != Opcode.INVOKE_STATIC) continue
        val ref = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (ref.definingClass.startsWith(GLASS_UI_SCOPE) &&
            ref.returnType == "Landroidx/compose/ui/Modifier;" &&
            ref.parameterTypes.any { it.toString() == hazeStateType } &&
            ref.parameterTypes.any { it.toString() == "Landroidx/compose/runtime/Composer;" }
        ) {
            n0ClassType = ref.definingClass
            n0MethodKey = "${ref.name}(${ref.parameterTypes.joinToString("")})${ref.returnType}"
            break
        }
    }
    val n0Class = n0ClassType?.let(classByType) ?: return null
    val n0Method = n0Class.methods.firstOrNull { methodKey(it) == n0MethodKey } ?: return null
    val n0Insns = n0Method.implementation?.instructions?.toList() ?: return null

    // From n0Class: circleShapeField, dropShadowField, transparentStyleFactoryRef (JJ)h2
    val circleShapeField = n0Class.staticFields.firstOrNull {
        it.type.startsWith("Landroidx/compose/foundation/shape/")
    }?.let { ImmutableFieldReference(n0Class.type, it.name, it.type) } ?: return null

    val dropShadowField = n0Class.staticFields.firstOrNull {
        it.type.startsWith("Landroidx/compose/ui/graphics/shadow/")
    }?.let { ImmutableFieldReference(n0Class.type, it.name, it.type) } ?: return null

    val transparentStyleFactoryRef = n0Class.methods.firstOrNull { m ->
        m.parameterTypes == listOf("J", "J") && m.returnType.startsWith(HAZE_GLASS_SCOPE)
    }?.let { ImmutableMethodReference(n0Class.type, it.name, listOf("J", "J"), it.returnType) } ?: return null
    val glassStyleType = transparentStyleFactoryRef.returnType
    val glassStyleThenRef = ImmutableMethodReference(
        glassStyleType,
        "then",
        listOf("Lkotlin/jvm/functions/Function1;"),
        glassStyleType,
    )

    // Discover GlassOptics (y0), Clear preset, primary ctor, blur wrapper (r2), Dp (f),
    // and GlassStyleScope (j2) -> GlassStyleValues (k2) -> optics field (b:y0)
    val glassOpticsClass = hazeClasses.firstOrNull {
        it.type.startsWith(HAZE_GLASS_SCOPE) && classToStringContains(it, GLASS_OPTICS_MARKER)
    } ?: return missing("glassOpticsClass")
    val clearOpticsField = findClearGlassOpticsField(glassOpticsClass) ?: return missing("clearOpticsField")
    val opticsPrimaryCtor = glassOpticsClass.methods.firstOrNull { m ->
        m.name == "<init>" && m.parameterTypes.size == 8 &&
            m.parameterTypes[0] == "F" && m.parameterTypes[1] == "F" && m.parameterTypes[2] == "F" &&
            m.parameterTypes[5] == "F" && m.parameterTypes[6] == "F"
    } ?: return missing("opticsPrimaryCtor")
    val opticsPrimaryCtorRef = ImmutableMethodReference(
        glassOpticsClass.type,
        "<init>",
        opticsPrimaryCtor.parameterTypes.map { it.toString() },
        "V",
    )
    // Extract the 8 ordered instance fields written in opticsPrimaryCtor (a,b,c,d,e,f,g,h)
    val orderedOpticsFields = mutableListOf<FieldReference>()
    opticsPrimaryCtor.implementation?.instructions?.forEach { insn ->
        if (insn.opcode == Opcode.IPUT || insn.opcode == Opcode.IPUT_OBJECT) {
            val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference
            if (fRef != null && fRef.definingClass == glassOpticsClass.type && orderedOpticsFields.none { it.name == fRef.name }) {
                orderedOpticsFields.add(fRef)
            }
        }
    }
    if (orderedOpticsFields.size < 8) return missing("orderedOpticsFields(${orderedOpticsFields.size})")

    // From GlassOptics.<clinit>, find r2 (Comparable wrapper) and Dp box (Landroidx/compose/ui/unit/... <init>(F)V)
    var blurWrapperType: String? = null
    var dpBoxType: String? = null
    glassOpticsClass.methods.firstOrNull { it.name == "<clinit>" }?.implementation?.instructions?.forEach { insn ->
        if (insn.opcode == Opcode.INVOKE_DIRECT) {
            val mRef = (insn as? ReferenceInstruction)?.reference as? MethodReference ?: return@forEach
            if (blurWrapperType == null && mRef.definingClass.startsWith(HAZE_GLASS_SCOPE) &&
                mRef.name == "<init>" && mRef.parameterTypes == listOf("Ljava/lang/Comparable;")
            ) {
                blurWrapperType = mRef.definingClass
            }
            if (dpBoxType == null && mRef.definingClass.startsWith("Landroidx/compose/ui/unit/") &&
                mRef.name == "<init>" && mRef.parameterTypes == listOf("F")
            ) {
                dpBoxType = mRef.definingClass
            }
        }
    }
    if (blurWrapperType == null || dpBoxType == null) return missing("blurWrapper=$blurWrapperType dpBox=$dpBoxType")

    // Find GlassStyleValues (k2: has field of type glassOpticsClass.type and toString containing "GlassStyleValues(shape=")
    // and GlassStyleScope (j2: has single instance field of type k2)
    val glassStyleValuesClass = hazeClasses.firstOrNull { cd ->
        cd.type.startsWith(HAZE_GLASS_SCOPE) &&
            classToStringContains(cd, "GlassStyleValues(shape=") &&
            cd.instanceFields.any { it.type == glassOpticsClass.type }
    } ?: return missing("glassStyleValuesClass")
    val glassStyleValuesOpticsField = glassStyleValuesClass.instanceFields
        .first { it.type == glassOpticsClass.type }
        .let { ImmutableFieldReference(glassStyleValuesClass.type, it.name, it.type) }
    val glassStyleScopeClass = hazeClasses.firstOrNull { cd ->
        cd.type.startsWith(HAZE_GLASS_SCOPE) &&
            cd.instanceFields.count() == 1 &&
            cd.instanceFields.first().type == glassStyleValuesClass.type
    } ?: return missing("glassStyleScopeClass")
    val glassStyleScopeValuesField = glassStyleScopeClass.instanceFields.first()
        .let { ImmutableFieldReference(glassStyleScopeClass.type, it.name, it.type) }

    // Discover GlassStyleScope (j2) setters by their validation string markers
    var scopeSetTintRef: MethodReference? = null
    var scopeSetSpecularRef: MethodReference? = null
    var scopeSetAmbientRef: MethodReference? = null
    var scopeSetChromaRef: MethodReference? = null
    var scopeSetContrastRef: MethodReference? = null
    var scopeSetChromaMultRef: MethodReference? = null
    for (m in glassStyleScopeClass.methods) {
        val mRef = ImmutableMethodReference(glassStyleScopeClass.type, m.name, m.parameterTypes.map { it.toString() }, m.returnType)
        if (m.parameterTypes == listOf("J") && m.returnType == "V" && methodContainsString(m, "tint must be specified")) {
            scopeSetTintRef = mRef
        }
        if (m.parameterTypes == listOf("F") && m.returnType == "V") {
            when {
                methodContainsString(m, "specularIntensity") -> scopeSetSpecularRef = mRef
                methodContainsString(m, "ambientResponse") -> scopeSetAmbientRef = mRef
                methodContainsString(m, "chromaticAberrationStrength") -> scopeSetChromaRef = mRef
                methodContainsString(m, "contrast") -> scopeSetContrastRef = mRef
                methodContainsString(m, "chromaMultiplier") -> scopeSetChromaMultRef = mRef
            }
        }
    }
    if (scopeSetTintRef == null || scopeSetSpecularRef == null || scopeSetAmbientRef == null ||
        scopeSetChromaRef == null || scopeSetContrastRef == null || scopeSetChromaMultRef == null
    ) {
        return missing("scopeSetters tint=$scopeSetTintRef spec=$scopeSetSpecularRef amb=$scopeSetAmbientRef chroma=$scopeSetChromaRef")
    }

    // Discover ChromaticAberrationMode enum (Full / Simple) and its field on GlassStyleValues (k2)
    val chromaModeClass = hazeClasses.firstOrNull { cd ->
        cd.type.startsWith(HAZE_GLASS_SCOPE) &&
            cd.staticFields.any { it.name == "Full" && it.type == cd.type } &&
            cd.staticFields.any { it.name == "Simple" && it.type == cd.type }
    } ?: return missing("chromaModeClass")
    val glassStyleValuesChromaModeField = glassStyleValuesClass.instanceFields
        .firstOrNull { it.type == chromaModeClass.type }
        ?.let { ImmutableFieldReference(glassStyleValuesClass.type, it.name, it.type) }
        ?: return missing("glassStyleValuesChromaModeField")
    val chromaModeFullField = ImmutableFieldReference(chromaModeClass.type, "Full", chromaModeClass.type)
    val chromaModeSimpleField = ImmutableFieldReference(chromaModeClass.type, "Simple", chromaModeClass.type)

    // Discover the last 3 float fields of GlassStyleValues (k2): contentNormalBlend (p), specularExponent (q), fresnelExponent (r)
    val k2FloatFields = glassStyleValuesClass.instanceFields.filter { it.type == "F" }.toList()
    if (k2FloatFields.size < 3) return missing("k2FloatFields(${k2FloatFields.size})")
    val glassStyleValuesContentNormalBlendField = k2FloatFields[k2FloatFields.size - 3]
        .let { ImmutableFieldReference(glassStyleValuesClass.type, it.name, "F") }
    val glassStyleValuesSpecularExponentField = k2FloatFields[k2FloatFields.size - 2]
        .let { ImmutableFieldReference(glassStyleValuesClass.type, it.name, "F") }
    val glassStyleValuesFresnelExponentField = k2FloatFields[k2FloatFields.size - 1]
        .let { ImmutableFieldReference(glassStyleValuesClass.type, it.name, "F") }

    // From n0->c: dropShadowModifier, clipModifier, hazeGlassModifier, glassRimModifier,
    // hazePerfConfigRef, hazeSourceSelectionAllField, hazeInputFactoryRef, composerStartReplaceGroupRef
    var dropShadowModifierRef: MethodReference? = null
    var clipModifierRef: MethodReference? = null
    var hazeGlassModifierRef: MethodReference? = null
    var glassRimModifierRef: MethodReference? = null
    var hazePerfConfigRef: MethodReference? = null
    var hazeSelectionAllField: FieldReference? = null
    var hazeInputFactoryRef: MethodReference? = null
    var composerStartReplaceGroupRef: MethodReference? = null

    for (insn in n0Insns) {
        val ref = (insn as? ReferenceInstruction)?.reference ?: continue
        when (ref) {
            is MethodReference -> {
                val p = ref.parameterTypes.map { it.toString() }
                if (dropShadowModifierRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/draw/") &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;" &&
                    p.size == 3 &&
                    p[0] == "Landroidx/compose/ui/Modifier;" &&
                    p[1].startsWith("Landroidx/compose/ui/graphics/") &&
                    p[2] == dropShadowField.type
                ) {
                    dropShadowModifierRef = ref
                }
                if (clipModifierRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/draw/") &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;" &&
                    p.size == 2 &&
                    p[0] == "Landroidx/compose/ui/Modifier;" &&
                    p[1].startsWith("Landroidx/compose/ui/graphics/")
                ) {
                    clipModifierRef = ref
                }
                if (hazeGlassModifierRef == null &&
                    ref.definingClass.startsWith(HAZE_GLASS_SCOPE) &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;" &&
                    p.size == 5 &&
                    p[0] == "Landroidx/compose/ui/Modifier;" &&
                    p[2] == glassStyleType &&
                    p[4] == "I"
                ) {
                    hazeGlassModifierRef = ref
                }
                if (glassRimModifierRef == null &&
                    ref.definingClass == glassBottomBarClass.type &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;" &&
                    p == listOf("Landroidx/compose/ui/Modifier;", "Z", circleShapeField.type)
                ) {
                    glassRimModifierRef = ref
                }
                if (hazePerfConfigRef == null &&
                    ref.definingClass.startsWith("Lcom/x/compose/core/") &&
                    (p == listOf("Landroidx/compose/runtime/Composer;", "I") || p == listOf("Landroidx/compose/runtime/Composer;")) &&
                    ref.returnType.startsWith("Ldev/chrisbanes/haze/")
                ) {
                    hazePerfConfigRef = ref
                }
                if (hazeInputFactoryRef == null &&
                    ref.definingClass.startsWith("Lcom/x/compose/core/") &&
                    p.size == 2 &&
                    p[0] == hazeStateType &&
                    p[1].startsWith("Ldev/chrisbanes/haze/") &&
                    ref.returnType.startsWith("Ldev/chrisbanes/haze/")
                ) {
                    hazeInputFactoryRef = ref
                }
                if (composerStartReplaceGroupRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/runtime/") &&
                    p == listOf("I") &&
                    ref.returnType == "V"
                ) {
                    composerStartReplaceGroupRef = ref
                }
            }
            is FieldReference -> {
                if (hazeSelectionAllField == null &&
                    ref.definingClass.startsWith("Ldev/chrisbanes/haze/") &&
                    ref.type == ref.definingClass &&
                    ref.name == "a"
                ) {
                    hazeSelectionAllField = ref
                }
            }
        }
    }
    if (dropShadowModifierRef == null || clipModifierRef == null || hazeGlassModifierRef == null ||
        glassRimModifierRef == null || hazePerfConfigRef == null || hazeSelectionAllField == null ||
        hazeInputFactoryRef == null || composerStartReplaceGroupRef == null
    ) {
        return missing(
            "n0 refs: dropShadow=$dropShadowModifierRef clip=$clipModifierRef hazeGlass=$hazeGlassModifierRef " +
                "rim=$glassRimModifierRef perf=$hazePerfConfigRef selAll=$hazeSelectionAllField " +
                "input=$hazeInputFactoryRef startGroup=$composerStartReplaceGroupRef",
        )
    }

    // Find hazeSource modifier: static (Modifier, hazeStateType, F, Object) -> Modifier
    var hazeSourceModifierRef: MethodReference? = null
    for (cd in hazeClasses) {
        for (m in cd.methods) {
            if (m.returnType == "Landroidx/compose/ui/Modifier;" &&
                m.parameterTypes.map { it.toString() } ==
                listOf("Landroidx/compose/ui/Modifier;", hazeStateType, "F", "Ljava/lang/Object;")
            ) {
                hazeSourceModifierRef = ImmutableMethodReference(
                    cd.type,
                    m.name,
                    listOf("Landroidx/compose/ui/Modifier;", hazeStateType, "F", "Ljava/lang/Object;"),
                    "Landroidx/compose/ui/Modifier;",
                )
                break
            }
        }
        if (hazeSourceModifierRef != null) break
    }
    hazeSourceModifierRef ?: return null

    // Find Compose runtime & layout refs directly from c->c
    var composerImplType: String? = null
    var composerRememberReadRef: MethodReference? = null
    var composerRememberWriteRef: MethodReference? = null
    var composerEmptyField: FieldReference? = null
    var composerHashField: FieldReference? = null
    var composerCurrentMapRef: MethodReference? = null
    var composerStartNodeRef: MethodReference? = null
    var composerInsertingField: FieldReference? = null
    var composerCreateNodeRef: MethodReference? = null
    var composerUseNodeRef: MethodReference? = null
    var composerEndRef: MethodReference? = null
    var composeNodeFactoryField: FieldReference? = null
    var updaterSetRef: MethodReference? = null
    var materializeModifierRef: MethodReference? = null
    var modifierCompanionField: FieldReference? = null
    var boxScopeInstanceField: FieldReference? = null
    var boxScopeMatchParentSizeRef: MethodReference? = null
    var boxMeasurePolicyRef: MethodReference? = null
    var alignmentTopStartField: FieldReference? = null
    var modifierLayoutRef: MethodReference? = null
    var xdsThemeIsDarkField: FieldReference? = null

    val updaterFieldOrder = mutableListOf<FieldReference>()
    for (insn in insns) {
        val ref = (insn as? ReferenceInstruction)?.reference ?: continue
        when (ref) {
            is TypeReference -> {
                if (composerImplType == null && insn.opcode == Opcode.CHECK_CAST &&
                    ref.type.startsWith("Landroidx/compose/runtime/")
                ) {
                    composerImplType = ref.type
                }
            }
            is MethodReference -> {
                val p = ref.parameterTypes.map { it.toString() }
                if (composerImplType != null && ref.definingClass == composerImplType) {
                    if (composerRememberReadRef == null && p.isEmpty() && ref.returnType == "Ljava/lang/Object;") {
                        composerRememberReadRef = ref
                    }
                    if (composerRememberWriteRef == null && p == listOf("Ljava/lang/Object;") && ref.returnType == "V") {
                        composerRememberWriteRef = ref
                    }
                    if (composerCurrentMapRef == null && p.isEmpty() && ref.returnType.startsWith("Landroidx/compose/runtime/internal/")) {
                        composerCurrentMapRef = ref
                    }
                    if (composerCreateNodeRef == null && p == listOf("Lkotlin/jvm/functions/Function0;") && ref.returnType == "V") {
                        composerCreateNodeRef = ref
                    }
                    if (composerEndRef == null && p == listOf("Z") && ref.returnType == "V") {
                        composerEndRef = ref
                    }
                }
                if (updaterSetRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/runtime/") &&
                    p == listOf("Landroidx/compose/runtime/Composer;", "Ljava/lang/Object;", "Lkotlin/jvm/functions/Function2;") &&
                    ref.returnType == "V"
                ) {
                    updaterSetRef = ref
                }
                if (materializeModifierRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/") &&
                    p == listOf("Landroidx/compose/runtime/Composer;", "Landroidx/compose/ui/Modifier;") &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;"
                ) {
                    materializeModifierRef = ref
                }
                if (boxScopeMatchParentSizeRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/foundation/layout/") &&
                    p == listOf("Landroidx/compose/ui/Modifier;") &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;" &&
                    insn.opcode == Opcode.INVOKE_VIRTUAL
                ) {
                    boxScopeMatchParentSizeRef = ref
                }
                if (boxMeasurePolicyRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/foundation/layout/") &&
                    p.size == 2 &&
                    p[0].startsWith("Landroidx/compose/ui/") &&
                    p[1] == "Z" &&
                    ref.returnType.startsWith("Landroidx/compose/ui/layout/")
                ) {
                    boxMeasurePolicyRef = ref
                }
                if (modifierLayoutRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/layout/") &&
                    p == listOf("Landroidx/compose/ui/Modifier;", "Lkotlin/jvm/functions/Function3;") &&
                    ref.returnType == "Landroidx/compose/ui/Modifier;"
                ) {
                    modifierLayoutRef = ref
                }
            }
            is FieldReference -> {
                if (composerImplType != null && ref.definingClass == composerImplType) {
                    if (composerHashField == null && ref.type == "J") {
                        composerHashField = ref
                    }
                    if (composerInsertingField == null && ref.type == "Z") {
                        composerInsertingField = ref
                    }
                }
                if (composeNodeFactoryField == null &&
                    insn.opcode == Opcode.SGET_OBJECT &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/node/") &&
                    ref.type.startsWith("Landroidx/compose/") &&
                    classByType(ref.type)?.interfaces?.contains("Lkotlin/jvm/functions/Function0;") == true
                ) {
                    composeNodeFactoryField = ref
                }
                if (insn.opcode == Opcode.SGET_OBJECT &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/node/") &&
                    classByType(ref.type)?.interfaces?.contains("Lkotlin/jvm/functions/Function2;") == true
                ) {
                    if (updaterFieldOrder.size < 4) updaterFieldOrder.add(ref)
                }
                if (modifierCompanionField == null &&
                    insn.opcode == Opcode.SGET_OBJECT &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/") &&
                    ref.type == ref.definingClass &&
                    classByType(ref.definingClass)?.interfaces?.contains("Landroidx/compose/ui/Modifier;") == true
                ) {
                    modifierCompanionField = ref
                }
                if (boxScopeInstanceField == null &&
                    ref.definingClass.startsWith("Landroidx/compose/foundation/layout/") &&
                    ref.type == ref.definingClass &&
                    boxScopeMatchParentSizeRef == null &&
                    ref.name == "a"
                ) {
                    // Verify this class has a (Modifier)->Modifier virtual method
                    val candidate = classByType(ref.definingClass)
                    if (candidate?.methods?.any {
                            it.parameterTypes == listOf("Landroidx/compose/ui/Modifier;") &&
                                it.returnType == "Landroidx/compose/ui/Modifier;"
                        } == true
                    ) {
                        boxScopeInstanceField = ref
                    }
                }
                if (alignmentTopStartField == null &&
                    insn.opcode == Opcode.SGET_OBJECT &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/") &&
                    ref.type.startsWith("Landroidx/compose/ui/") &&
                    ref.type != ref.definingClass &&
                    ref.name == "a" &&
                    (classByType(ref.definingClass)?.staticFields?.count { it.type == ref.type } ?: 0) >= 9
                ) {
                    alignmentTopStartField = ref
                }
            }
        }
    }

    // Find Composer.Companion.Empty (first sget-object in Landroidx/compose/runtime/ right after rememberedValue())
    if (composerRememberReadRef != null) {
        for (i in insns.indices) {
            val mRef = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference
            if (mRef == composerRememberReadRef) {
                for (j in (i + 1)..minOf(insns.lastIndex, i + 4)) {
                    if (insns[j].opcode != Opcode.SGET_OBJECT) continue
                    val fRef = (insns[j] as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                    if (fRef.definingClass.startsWith("Landroidx/compose/runtime/")) {
                        composerEmptyField = fRef
                        break
                    }
                }
                if (composerEmptyField != null) break
            }
        }
    }

    // Find startNode (0-arg void right before iget-boolean composerInsertingField) and useNode (0-arg void right after createNode)
    for (i in insns.indices) {
        val fRef = (insns[i] as? ReferenceInstruction)?.reference as? FieldReference
        if (fRef != null && fRef == composerInsertingField) {
            for (j in (i - 1) downTo maxOf(0, i - 4)) {
                val prev = (insns[j] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (prev.definingClass == composerImplType && prev.parameterTypes.isEmpty() && prev.returnType == "V") {
                    composerStartNodeRef = prev
                    break
                }
            }
            for (j in (i + 1)..minOf(insns.lastIndex, i + 8)) {
                val mRef = (insns[j] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (mRef.definingClass == composerImplType && mRef.parameterTypes.isEmpty() && mRef.returnType == "V" && mRef != composerStartNodeRef) {
                    composerUseNodeRef = mRef
                    break
                }
            }
            break
        }
    }

    // Updater fields from the first node block in c->c: [MeasurePolicy, ResolvedMap, CompositeKeyHash, Modifier]
    if (updaterFieldOrder.size < 4) return missing("updaterFieldOrder(${updaterFieldOrder.size}, factory=$composeNodeFactoryField)")
    val setMeasurePolicyField = updaterFieldOrder[0]
    val setResolvedMapField = updaterFieldOrder[1]
    val setCompositeKeyHashField = updaterFieldOrder[2]
    val setModifierField = updaterFieldOrder[3]

    // Find xdsThemeIsDarkField from n0->c (iget-boolean Lcom/x/xds/core/a;->a:Z)
    for (insn in n0Insns) {
        if (insn.opcode != Opcode.IGET_BOOLEAN) continue
        val fRef = (insn as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (fRef.definingClass.startsWith("Lcom/x/xds/core/") && fRef.type == "Z") {
            xdsThemeIsDarkField = fRef
            break
        }
    }

    // Find pillState (s0) fields: 1st & 2nd Animatable fields, and Animatable.getValue()
    val pillStateClass = classByType(pillStateType) ?: return null
    val animFields = pillStateClass.instanceFields.filter {
        it.type.startsWith("Landroidx/compose/animation/core/")
    }.toList()
    if (animFields.size < 2) return null
    val liftAnimField = ImmutableFieldReference(pillStateType, animFields[0].name, animFields[0].type)
    val tabAnimField = ImmutableFieldReference(pillStateType, animFields[1].name, animFields[1].type)
    val animatableClass = classByType(animFields[0].type) ?: return null
    val animatableGetValueMethod = animatableClass.methods.firstOrNull {
        it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/Object;" && it.name != "toString"
    } ?: return null
    val animatableGetValueRef = ImmutableMethodReference(
        animatableClass.type,
        animatableGetValueMethod.name,
        emptyList(),
        "Ljava/lang/Object;",
    )

    // Find expansionAnim (p) state field & getValue()
    val expansionAnimClass = classByType(expansionAnimType) ?: return null
    var expansionStateField: FieldReference? = null
    var stateGetValueRef: MethodReference? = null
    for (f in expansionAnimClass.instanceFields) {
        if (!f.type.startsWith("Landroidx/compose/runtime/")) continue
        val stateClass = classByType(f.type) ?: continue
        val gv = stateClass.methods.firstOrNull {
            it.name == "getValue" && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/Object;"
        }
        if (gv != null) {
            expansionStateField = ImmutableFieldReference(expansionAnimType, f.name, f.type)
            stateGetValueRef = ImmutableMethodReference(stateClass.type, "getValue", emptyList(), "Ljava/lang/Object;")
            break
        }
    }
    if (expansionStateField == null || stateGetValueRef == null) return null

    // Find graphicsLayerModifierRef from glassBottomBarClass (c->x calls Landroidx/compose/ui/graphics/n0;->u(Modifier, Function1)Modifier)
    var graphicsLayerModifierRef: MethodReference? = null
    var graphicsLayerLambdaClass: ClassDef? = null
    for (m in glassBottomBarClass.methods) {
        val mInsns = m.implementation?.instructions?.toList() ?: continue
        for (i in mInsns.indices) {
            val mRef = (mInsns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if (mRef.definingClass.startsWith("Landroidx/compose/ui/graphics/") &&
                mRef.parameterTypes == listOf("Landroidx/compose/ui/Modifier;", "Lkotlin/jvm/functions/Function1;") &&
                mRef.returnType == "Landroidx/compose/ui/Modifier;"
            ) {
                graphicsLayerModifierRef = mRef
                for (j in (i - 1) downTo maxOf(0, i - 6)) {
                    val tRef = (mInsns[j] as? ReferenceInstruction)?.reference as? TypeReference ?: continue
                    if (mInsns[j].opcode == Opcode.NEW_INSTANCE) {
                        graphicsLayerLambdaClass = classByType(tRef.type)
                        break
                    }
                }
                break
            }
        }
        if (graphicsLayerModifierRef != null) break
    }
    graphicsLayerModifierRef ?: return null

    // Find GraphicsLayerScope (e1) & its setScaleX (#1), setScaleY (#2), setAlpha (#4)
    var graphicsLayerScopeType: String? = null
    graphicsLayerLambdaClass?.methods?.firstOrNull { it.name == "invoke" }?.implementation?.instructions?.forEach { insn ->
        if (graphicsLayerScopeType == null && insn.opcode == Opcode.CHECK_CAST) {
            val tRef = (insn as? ReferenceInstruction)?.reference as? TypeReference
            if (tRef != null && tRef.type.startsWith("Landroidx/compose/ui/graphics/")) {
                val scopeCd = classByType(tRef.type)
                if (scopeCd != null && scopeCd.methods.count { it.parameterTypes == listOf("F") && it.returnType == "V" } >= 5) {
                    graphicsLayerScopeType = tRef.type
                }
            }
        }
    }
    val scopeClass = graphicsLayerScopeType?.let(classByType) ?: return null
    var setScaleXRef: MethodReference? = null
    var setScaleYRef: MethodReference? = null
    var setAlphaRef: MethodReference? = null
    for (m in scopeClass.methods) {
        if (m.parameterTypes != listOf("F") || m.returnType != "V") continue
        val mInsns = m.implementation?.instructions ?: continue
        for (insn in mInsns) {
            if (insn.opcode != Opcode.OR_INT_LIT8) continue
            when ((insn as? NarrowLiteralInstruction)?.narrowLiteral) {
                1 -> setScaleXRef = ImmutableMethodReference(scopeClass.type, m.name, listOf("F"), "V")
                2 -> setScaleYRef = ImmutableMethodReference(scopeClass.type, m.name, listOf("F"), "V")
                4 -> setAlphaRef = ImmutableMethodReference(scopeClass.type, m.name, listOf("F"), "V")
            }
        }
    }
    if (setScaleXRef == null || setScaleYRef == null || setAlphaRef == null) return null

    // Find MeasureScope, Measurable, Placeable, PlacementScope, Constraints from x0 (used by modifierLayoutRef in c->c)
    var layoutLambdaClass: ClassDef? = null
    for (i in insns.indices) {
        val mRef = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef == modifierLayoutRef) {
            for (j in (i - 1) downTo maxOf(0, i - 10)) {
                if (insns[j].opcode == Opcode.NEW_INSTANCE) {
                    val tRef = (insns[j] as? ReferenceInstruction)?.reference as? TypeReference
                    if (tRef != null) {
                        layoutLambdaClass = classByType(tRef.type)
                        break
                    }
                }
            }
            break
        }
    }
    val layoutInvokeInsns = layoutLambdaClass?.methods?.firstOrNull { it.name == "invoke" }
        ?.implementation?.instructions?.toList() ?: return null

    var measureScopeType: String? = null
    var measureScopeLayoutRef: MethodReference? = null
    var measurableType: String? = null
    var measurableMeasureRef: MethodReference? = null
    var placeableType: String? = null
    var constraintsBoxType: String? = null
    var constraintsValueField: FieldReference? = null
    var constraintsFactoryRef: MethodReference? = null
    var emptyMapField: FieldReference? = null
    var placementLambdaType: String? = null

    for (insn in layoutInvokeInsns) {
        val ref = (insn as? ReferenceInstruction)?.reference ?: continue
        when (ref) {
            is TypeReference -> {
                if (insn.opcode == Opcode.CHECK_CAST) {
                    if (measureScopeType == null && ref.type.startsWith("Landroidx/compose/ui/layout/")) {
                        measureScopeType = ref.type
                    } else if (measurableType == null && ref.type.startsWith("Landroidx/compose/ui/layout/") && ref.type != measureScopeType) {
                        measurableType = ref.type
                    } else if (constraintsBoxType == null && ref.type.startsWith("Landroidx/compose/ui/unit/")) {
                        constraintsBoxType = ref.type
                    }
                } else if (insn.opcode == Opcode.NEW_INSTANCE && placementLambdaType == null) {
                    val cand = classByType(ref.type)
                    if (cand?.interfaces?.contains("Lkotlin/jvm/functions/Function1;") == true) {
                        placementLambdaType = ref.type
                    }
                }
            }
            is MethodReference -> {
                val p = ref.parameterTypes.map { it.toString() }
                if (measurableMeasureRef == null && ref.definingClass == measurableType && p == listOf("J")) {
                    measurableMeasureRef = ref
                    placeableType = ref.returnType
                }
                if (measureScopeLayoutRef == null &&
                    ref.definingClass == measureScopeType &&
                    p == listOf("I", "I", "Ljava/util/Map;", "Lkotlin/jvm/functions/Function1;")
                ) {
                    measureScopeLayoutRef = ref
                }
                if (constraintsFactoryRef == null &&
                    ref.definingClass.startsWith("Landroidx/compose/ui/unit/") &&
                    p == listOf("I", "I", "I", "I") &&
                    ref.returnType == "J"
                ) {
                    constraintsFactoryRef = ref
                }
            }
            is FieldReference -> {
                if (constraintsValueField == null && ref.definingClass == constraintsBoxType && ref.type == "J") {
                    constraintsValueField = ref
                }
                if (emptyMapField == null && ref.definingClass.startsWith("Lkotlin/collections/") && ref.type == ref.definingClass) {
                    emptyMapField = ref
                }
            }
        }
    }

    // Find PlacementScope.place(Placeable, I, I, F)V from placementLambdaType
    var placementScopeType: String? = null
    var placementScopePlaceRef: MethodReference? = null
    placementLambdaType?.let(classByType)?.methods?.firstOrNull { it.name == "invoke" }
        ?.implementation?.instructions?.forEach { insn ->
            val ref = (insn as? ReferenceInstruction)?.reference
            if (placementScopePlaceRef == null && ref is MethodReference &&
                ref.definingClass.startsWith("Landroidx/compose/ui/layout/") &&
                ref.parameterTypes.map { it.toString() } == listOf(placeableType, "I", "I", "F") &&
                ref.returnType == "V"
            ) {
                placementScopeType = ref.definingClass
                placementScopePlaceRef = ref
            }
        }

    // Find Constraints.maxWidth(J)I (shifts right by 33 + MAX_VALUE) & maxHeight(J)I (adds 46 + MAX_VALUE)
    val constraintsBoxClass = constraintsBoxType?.let(classByType) ?: return null
    var constraintsMaxWidthRef: MethodReference? = null
    var constraintsMaxHeightRef: MethodReference? = null
    for (m in constraintsBoxClass.methods) {
        if (m.parameterTypes != listOf("J") || m.returnType != "I") continue
        val mInsns = m.implementation?.instructions ?: continue
        var hasMaxInt = false
        var has33 = false
        var has46 = false
        for (insn in mInsns) {
            val lit = (insn as? NarrowLiteralInstruction)?.narrowLiteral ?: continue
            if (lit == Int.MAX_VALUE) hasMaxInt = true
            if (lit == 33) has33 = true
            if (lit == 46) has46 = true
        }
        if (hasMaxInt && has33) {
            constraintsMaxWidthRef = ImmutableMethodReference(constraintsBoxType, m.name, listOf("J"), "I")
        }
        if (hasMaxInt && has46) {
            constraintsMaxHeightRef = ImmutableMethodReference(constraintsBoxType, m.name, listOf("J"), "I")
        }
    }

    if (composerImplType == null || composerRememberReadRef == null || composerRememberWriteRef == null ||
        composerEmptyField == null || composerHashField == null || composerCurrentMapRef == null ||
        composerStartNodeRef == null || composerInsertingField == null || composerCreateNodeRef == null ||
        composerUseNodeRef == null || composerEndRef == null || composeNodeFactoryField == null ||
        updaterSetRef == null || materializeModifierRef == null || modifierCompanionField == null ||
        boxScopeInstanceField == null || boxScopeMatchParentSizeRef == null || boxMeasurePolicyRef == null ||
        alignmentTopStartField == null || modifierLayoutRef == null || xdsThemeIsDarkField == null ||
        measureScopeType == null || measureScopeLayoutRef == null || measurableType == null ||
        measurableMeasureRef == null || placeableType == null || placementScopeType == null ||
        placementScopePlaceRef == null || constraintsValueField == null ||
        constraintsMaxWidthRef == null || constraintsMaxHeightRef == null ||
        constraintsFactoryRef == null || emptyMapField == null
    ) {
        return missing(
            "compose refs: composer=$composerImplType read=$composerRememberReadRef write=$composerRememberWriteRef " +
                "empty=$composerEmptyField hash=$composerHashField map=$composerCurrentMapRef " +
                "startNode=$composerStartNodeRef ins=$composerInsertingField create=$composerCreateNodeRef " +
                "use=$composerUseNodeRef end=$composerEndRef factory=$composeNodeFactoryField " +
                "updater=$updaterSetRef mat=$materializeModifierRef modComp=$modifierCompanionField " +
                "boxScope=$boxScopeInstanceField matchParent=$boxScopeMatchParentSizeRef boxPol=$boxMeasurePolicyRef " +
                "align=$alignmentTopStartField layout=$modifierLayoutRef isDark=$xdsThemeIsDarkField " +
                "mScope=$measureScopeType mLayout=$measureScopeLayoutRef meas=$measurableType " +
                "measCall=$measurableMeasureRef plac=$placeableType pScope=$placementScopeType " +
                "pPlace=$placementScopePlaceRef cVal=$constraintsValueField cMaxW=$constraintsMaxWidthRef " +
                "cMaxH=$constraintsMaxHeightRef cFac=$constraintsFactoryRef emptyMap=$emptyMapField",
        )
    }

    return TouchLensRefs(
        glassCType = glassBottomBarClass.type,
        pillStateType = pillStateType,
        liftAnimField = liftAnimField,
        tabAnimField = tabAnimField,
        animatableGetValueRef = animatableGetValueRef,
        expansionAnimType = expansionAnimType,
        expansionStateField = expansionStateField,
        stateGetValueRef = stateGetValueRef,
        hazeStateType = hazeStateType,
        hazeStateInitRef = ImmutableMethodReference(hazeStateType, "<init>", emptyList(), "V"),
        hazeSourceModifierRef = hazeSourceModifierRef,
        hazeInputFactoryRef = hazeInputFactoryRef,
        hazeSelectionAllField = hazeSelectionAllField,
        hazePerfConfigRef = hazePerfConfigRef,
        hazeGlassModifierRef = hazeGlassModifierRef,
        glassStyleType = glassStyleType,
        glassStyleThenRef = glassStyleThenRef,
        transparentStyleFactoryRef = transparentStyleFactoryRef,
        glassOpticsType = glassOpticsClass.type,
        clearOpticsField = clearOpticsField,
        opticsPrimaryCtorRef = opticsPrimaryCtorRef,
        opticsFieldA = orderedOpticsFields[0],
        opticsFieldB = orderedOpticsFields[1],
        opticsFieldC = orderedOpticsFields[2],
        opticsFieldD = orderedOpticsFields[3],
        opticsFieldF = orderedOpticsFields[5],
        opticsFieldG = orderedOpticsFields[6],
        opticsFieldH = orderedOpticsFields[7],
        blurWrapperType = blurWrapperType,
        blurWrapperCtorRef = ImmutableMethodReference(blurWrapperType, "<init>", listOf("Ljava/lang/Comparable;"), "V"),
        dpBoxType = dpBoxType,
        dpBoxCtorRef = ImmutableMethodReference(dpBoxType, "<init>", listOf("F"), "V"),
        glassStyleScopeType = glassStyleScopeClass.type,
        glassStyleScopeValuesField = glassStyleScopeValuesField,
        glassStyleValuesOpticsField = glassStyleValuesOpticsField,
        glassStyleValuesChromaModeField = glassStyleValuesChromaModeField,
        glassStyleValuesContentNormalBlendField = glassStyleValuesContentNormalBlendField,
        glassStyleValuesSpecularExponentField = glassStyleValuesSpecularExponentField,
        glassStyleValuesFresnelExponentField = glassStyleValuesFresnelExponentField,
        scopeSetTintRef = scopeSetTintRef,
        scopeSetSpecularRef = scopeSetSpecularRef,
        scopeSetAmbientRef = scopeSetAmbientRef,
        scopeSetChromaRef = scopeSetChromaRef,
        scopeSetContrastRef = scopeSetContrastRef,
        scopeSetChromaMultRef = scopeSetChromaMultRef,
        chromaModeFullField = chromaModeFullField,
        chromaModeSimpleField = chromaModeSimpleField,
        circleShapeField = circleShapeField,
        dropShadowField = dropShadowField,
        dropShadowModifierRef = dropShadowModifierRef,
        clipModifierRef = clipModifierRef,
        glassRimModifierRef = glassRimModifierRef,
        composerImplType = composerImplType,
        composerStartReplaceGroupRef = composerStartReplaceGroupRef,
        composerRememberReadRef = composerRememberReadRef,
        composerRememberWriteRef = composerRememberWriteRef,
        composerEmptyField = composerEmptyField,
        composerHashField = composerHashField,
        composerCurrentMapRef = composerCurrentMapRef,
        composerStartNodeRef = composerStartNodeRef,
        composerInsertingField = composerInsertingField,
        composerCreateNodeRef = composerCreateNodeRef,
        composerUseNodeRef = composerUseNodeRef,
        composerEndRef = composerEndRef,
        composeNodeFactoryField = composeNodeFactoryField,
        setMeasurePolicyField = setMeasurePolicyField,
        setResolvedMapField = setResolvedMapField,
        setCompositeKeyHashField = setCompositeKeyHashField,
        setModifierField = setModifierField,
        updaterSetRef = updaterSetRef,
        materializeModifierRef = materializeModifierRef,
        modifierCompanionField = modifierCompanionField,
        boxScopeInstanceField = boxScopeInstanceField,
        boxScopeMatchParentSizeRef = boxScopeMatchParentSizeRef,
        boxMeasurePolicyRef = boxMeasurePolicyRef,
        alignmentTopStartField = alignmentTopStartField,
        modifierLayoutRef = modifierLayoutRef,
        graphicsLayerModifierRef = graphicsLayerModifierRef,
        graphicsLayerScopeType = graphicsLayerScopeType,
        setScaleXRef = setScaleXRef,
        setScaleYRef = setScaleYRef,
        setAlphaRef = setAlphaRef,
        measureScopeType = measureScopeType,
        measureScopeLayoutRef = measureScopeLayoutRef,
        measurableType = measurableType,
        measurableMeasureRef = measurableMeasureRef,
        placeableType = placeableType,
        placementScopeType = placementScopeType,
        placementScopePlaceRef = placementScopePlaceRef,
        constraintsBoxType = constraintsBoxType,
        constraintsValueField = constraintsValueField,
        constraintsMaxWidthRef = constraintsMaxWidthRef,
        constraintsMaxHeightRef = constraintsMaxHeightRef,
        constraintsFactoryRef = constraintsFactoryRef,
        emptyMapField = emptyMapField,
        xdsThemeIsDarkField = xdsThemeIsDarkField,
    )
}

/**
 * Wires the 3 extension lambda stubs (`HandyLensGraphicsFn`, `HandyLensPlaceFn`, `HandyLensLayoutFn`),
 * adds `handyRenderTouchLens(...)` onto `Lcom/x/ui/common/glass/c;`, and hooks `c->c` with:
 * 1. `remember { HazeState() }` (`barHazeState`)
 * 2. `.hazeSource(barHazeState)` on the nav bar Row (inner, capturing tab icons on transparent canvas)
 * 3. `handyRenderTouchLens(...)` as an unclipped sibling right after the Row inside the Inner Box.
 */
internal fun installTouchLensOverlay(
    refs: TouchLensRefs,
    glassBottomBarClass: MutableClass,
    glassBottomBarMethod: MutableMethod,
    graphicsFnClass: MutableClass,
    placeFnClass: MutableClass,
    layoutFnClass: MutableClass,
    styleFnClass: MutableClass,
): Boolean {
    wireHandyLensGraphicsFn(refs, graphicsFnClass)
    wireHandyLensPlaceFn(refs, placeFnClass)
    wireHandyLensLayoutFn(refs, layoutFnClass)
    wireHandyLensStyleFn(refs, styleFnClass)

    val buildStylesRef = addHandyBuildLensStylesMethod(refs, glassBottomBarClass)
    val renderMethodRef = addHandyRenderTouchLensMethod(refs, glassBottomBarClass, buildStylesRef)
    return patchGlassBottomBarForTouchLens(refs, glassBottomBarMethod, renderMethodRef)
}

private fun wireHandyLensStyleFn(refs: TouchLensRefs, targetClass: MutableClass) {
    // 6 registers: locals v0..v3, p0=v4 (this), p1=v5 (GlassStyleScope j2)
    val b = MethodImplementationBuilder(6)
    val p0 = 4
    val p1 = 5
    val lensOpticsField = ImmutableFieldReference(HANDY_LENS_STYLE_FN_TYPE, "lensOptics", "Ljava/lang/Object;")
    val unitInstance = ImmutableFieldReference("Lkotlin/Unit;", "a", "Lkotlin/Unit;")
    val getSpecular = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSpecularIntensity", emptyList(), "F")
    val getAmbient = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getAmbientResponse", emptyList(), "F")
    val getChroma = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getChromaStrength", emptyList(), "F")
    val getContrast = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getContrast", emptyList(), "F")
    val getChromaMult = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getChromaMultiplier", emptyList(), "F")
    val getContentNormalBlend = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getContentNormalBlend", emptyList(), "F")
    val getSpecularExp = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getSpecularExponent", emptyList(), "F")
    val getFresnelExp = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getFresnelExponent", emptyList(), "F")
    val isChromaFull = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "isChromaFull", emptyList(), "Z")

    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p1, ImmutableTypeReference(refs.glassStyleScopeType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p1, refs.glassStyleScopeValuesField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 1, p0, lensOpticsField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, ImmutableTypeReference(refs.glassOpticsType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT_OBJECT, 1, 0, refs.glassStyleValuesOpticsField))

    // Also apply specular, Fresnel, contrast, and 7-band rainbow to the touch lens
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getSpecular))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetSpecularRef))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getAmbient))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetAmbientRef))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getChroma))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetChromaRef))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getContrast))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetContrastRef))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getChromaMult))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 1, 0, 0, 0, refs.scopeSetChromaMultRef))

    // Restore contentNormalBlend (k2.p), specularExponent (k2.q), fresnelExponent (k2.r)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getContentNormalBlend))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesContentNormalBlendField))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getSpecularExp))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesSpecularExponentField))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getFresnelExp))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT, 1, 0, refs.glassStyleValuesFresnelExponentField))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, isChromaFull))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, b.getLabel("simple_mode")))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.chromaModeFullField))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 2, b.getLabel("set_mode")))
    b.addLabel("simple_mode")
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.chromaModeSimpleField))
    b.addLabel("set_mode")
    b.addInstruction(BuilderInstruction22c(Opcode.IPUT_OBJECT, 2, 0, refs.glassStyleValuesChromaModeField))

    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, unitInstance))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    replaceInvokeMethod(targetClass, listOf("Ljava/lang/Object;"), b)
}

/**
 * Builds `[layerAStyle, layerBStyle]` with independent touch-lens blur radius (`lensOptics`) and
 * Layer A transparency tint (`HandyGlassLensBridge.computeLensTintColor(isDark)`), while keeping
 * Layer B at `0L` (transparent) so tab icons are never double-tinted.
 */
private fun addHandyBuildLensStylesMethod(
    refs: TouchLensRefs,
    glassBottomBarClass: MutableClass,
): MethodReference {
    // 13 registers: locals v0..v11, p0=v12 (isDark: Z)
    val b = MethodImplementationBuilder(13)
    val pIsDark = 12

    val getLensBlurDp = ImmutableMethodReference(HANDY_GLASS_CONFIG_TYPE, "getTouchLensBlurDp", emptyList(), "F")
    val setCustomOptics = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "setCustomLensOptics", listOf("Ljava/lang/Object;"), "V")
    val computeTintColor = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensTintColor", listOf("Z"), "J")
    val styleFnInit = ImmutableMethodReference(HANDY_LENS_STYLE_FN_TYPE, "<init>", listOf("Ljava/lang/Object;"), "V")

    // v9 = GlassOptics.Clear
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 9, refs.clearOpticsField))
    // v10 = new Dp(HandyGlassConfig.getTouchLensBlurDp())
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, getLensBlurDp))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 11))
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 10, ImmutableTypeReference(refs.dpBoxType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 10, 11, 0, 0, 0, refs.dpBoxCtorRef))
    // v5 = new r2(dp) (blurWrapper)
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 5, ImmutableTypeReference(refs.blurWrapperType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 5, 10, 0, 0, 0, refs.blurWrapperCtorRef))
    // Build lensOptics in v0 using contiguous v0..v8:
    // v0=new y0, v1=a, v2=b, v3=c, v4=d, v5=blurWrapper, v6=f, v7=g, v8=h
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 0, ImmutableTypeReference(refs.glassOpticsType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 1, 9, refs.opticsFieldA))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 2, 9, refs.opticsFieldB))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 3, 9, refs.opticsFieldC))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 4, 9, refs.opticsFieldD))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 6, 9, refs.opticsFieldF))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 7, 9, refs.opticsFieldG))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 8, 9, refs.opticsFieldH))
    b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, 0, 9, refs.opticsPrimaryCtorRef))
    // Register lensOptics in HandyGlassLensBridge so resolveOptics() preserves it!
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0, setCustomOptics))
    // v9 = new HandyLensStyleFn(lensOptics)
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 9, ImmutableTypeReference(HANDY_LENS_STYLE_FN_TYPE)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 9, 0, 0, 0, 0, styleFnInit))

    // v10 = new Object[2]
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 1, 2))
    b.addInstruction(BuilderInstruction22c(Opcode.NEW_ARRAY, 10, 1, ImmutableTypeReference("[Ljava/lang/Object;")))

    // styles[0] = Layer A: n0.d(tintColor, tintColor).then(styleFn)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, pIsDark, 0, 0, 0, 0, computeTintColor))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE, 0))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, 0, 1, 0, 1, 0, refs.transparentStyleFactoryRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 2, 2, 9, 0, 0, 0, refs.glassStyleThenRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 0))
    b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x(Opcode.APUT_OBJECT, 2, 10, 3))

    // styles[1] = Layer B: n0.d(0L, 0L).then(styleFn) (transparent tint for icons!)
    b.addInstruction(BuilderInstruction51l(Opcode.CONST_WIDE, 0, 0L))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, 0, 1, 0, 1, 0, refs.transparentStyleFactoryRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 2, 2, 9, 0, 0, 0, refs.glassStyleThenRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 1))
    b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x(Opcode.APUT_OBJECT, 2, 10, 3))

    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 10))

    val params = listOf(ImmutableMethodParameter("Z", null, null))
    glassBottomBarClass.methods.removeIf { it.name == HANDY_BUILD_LENS_STYLES_NAME }
    glassBottomBarClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                refs.glassCType,
                HANDY_BUILD_LENS_STYLES_NAME,
                params,
                "[Ljava/lang/Object;",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null,
                null,
                b.methodImplementation,
            ),
        ),
    )
    return ImmutableMethodReference(refs.glassCType, HANDY_BUILD_LENS_STYLES_NAME, listOf("Z"), "[Ljava/lang/Object;")
}

private fun replaceInvokeMethod(
    targetClass: MutableClass,
    paramTypes: List<String>,
    builder: MethodImplementationBuilder,
) {
    targetClass.methods.removeIf { it.name == "invoke" && it.parameterTypes.map { p -> p.toString() } == paramTypes }
    val params = paramTypes.map { ImmutableMethodParameter(it, null, null) }
    targetClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                targetClass.type,
                "invoke",
                params,
                "Ljava/lang/Object;",
                AccessFlags.PUBLIC.value,
                null,
                null,
                builder.methodImplementation,
            ),
        ),
    )
}

private fun wireHandyLensGraphicsFn(refs: TouchLensRefs, targetClass: MutableClass) {
    // 7 registers: locals v0..v4, p0=v5 (this), p1=v6 (GraphicsLayerScope)
    val b = MethodImplementationBuilder(7)
    val p0 = 5
    val p1 = 6

    val pillStateField = ImmutableFieldReference(HANDY_LENS_GRAPHICS_FN_TYPE, "pillState", "Ljava/lang/Object;")
    val expAnimField = ImmutableFieldReference(HANDY_LENS_GRAPHICS_FN_TYPE, "expansionAnim", "Ljava/lang/Object;")
    val numberFloatValue = ImmutableMethodReference("Ljava/lang/Number;", "floatValue", emptyList(), "F")
    val computeAlpha = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensAlpha", listOf("F", "F"), "F")
    val computeScale = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensScale", listOf("F"), "F")
    val unitInstance = ImmutableFieldReference("Lkotlin/Unit;", "a", "Lkotlin/Unit;")

    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p1, ImmutableTypeReference(refs.graphicsLayerScopeType)))
    // v0 = liftProgress
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p0, pillStateField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 0, ImmutableTypeReference(refs.pillStateType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, 0, refs.liftAnimField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 0, 0, 0, 0, 0, refs.animatableGetValueRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 0, ImmutableTypeReference("Ljava/lang/Number;")))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 0, 0, 0, 0, 0, numberFloatValue))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
    // v1 = expProgress
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 1, p0, expAnimField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, ImmutableTypeReference(refs.expansionAnimType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 1, 1, refs.expansionStateField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 1, 0, 0, 0, 0, refs.stateGetValueRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, ImmutableTypeReference("Ljava/lang/Number;")))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 1, 0, 0, 0, 0, numberFloatValue))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
    // v2 = computeLensAlpha(v0, v1)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, computeAlpha))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
    // v3 = computeLensScale(v0)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0, computeScale))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 3))
    // scope.setAlpha(v2); scope.setScaleX(v3); scope.setScaleY(v3)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 2, 0, 0, 0, refs.setAlphaRef))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 3, 0, 0, 0, refs.setScaleXRef))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, p1, 3, 0, 0, 0, refs.setScaleYRef))
    // return Unit.INSTANCE
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, unitInstance))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    replaceInvokeMethod(targetClass, listOf("Ljava/lang/Object;"), b)
}

private fun wireHandyLensPlaceFn(refs: TouchLensRefs, targetClass: MutableClass) {
    // 9 registers: locals v0..v6, p0=v7 (this), p1=v8 (PlacementScope)
    val b = MethodImplementationBuilder(9)
    val p0 = 7
    val p1 = 8

    val placeableField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "placeable", "Ljava/lang/Object;")
    val pillStateField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "pillState", "Ljava/lang/Object;")
    val barWidthField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "barWidth", "I")
    val barHeightField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "barHeight", "I")
    val lensWidthField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "lensWidth", "I")
    val lensHeightField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "lensHeight", "I")
    val tabCountField = ImmutableFieldReference(HANDY_LENS_PLACE_FN_TYPE, "tabCount", "I")

    val numberFloatValue = ImmutableMethodReference("Ljava/lang/Number;", "floatValue", emptyList(), "F")
    val computeOffsetX = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensOffsetX", listOf("I", "I", "I", "F"), "I")
    val computeOffsetY = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensOffsetY", listOf("I", "I"), "I")
    val unitInstance = ImmutableFieldReference("Lkotlin/Unit;", "a", "Lkotlin/Unit;")

    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p1, ImmutableTypeReference(refs.placementScopeType)))
    // v3 = activeTabFloat = pillState.b.e().floatValue()
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 3, p0, pillStateField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 3, ImmutableTypeReference(refs.pillStateType)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 3, 3, refs.tabAnimField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 3, 0, 0, 0, 0, refs.animatableGetValueRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 3))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 3, ImmutableTypeReference("Ljava/lang/Number;")))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 3, 0, 0, 0, 0, numberFloatValue))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 3))
    // v4 = computeLensOffsetX(barWidth, lensWidth, tabCount, v3)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 0, p0, barWidthField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 1, p0, lensWidthField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 2, p0, tabCountField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, 0, 1, 2, 3, 0, computeOffsetX))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 4))
    // v5 = computeLensOffsetY(barHeight, lensHeight)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 0, p0, barHeightField))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 1, p0, lensHeightField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, computeOffsetY))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 5))
    // placementScope.place(placeable, v4, v5, 0.0f)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p0, placeableField))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 0, ImmutableTypeReference(refs.placeableType)))
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 6, 0))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 5, p1, 0, 4, 5, 6, refs.placementScopePlaceRef))
    // return Unit.INSTANCE
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, unitInstance))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    replaceInvokeMethod(targetClass, listOf("Ljava/lang/Object;"), b)
}

private fun wireHandyLensLayoutFn(refs: TouchLensRefs, targetClass: MutableClass) {
    // 14 registers: locals v0..v9, p0=v10 (this), p1=v11 (MeasureScope), p2=v12 (Measurable), p3=v13 (Constraints)
    val b = MethodImplementationBuilder(14)
    val p0 = 10
    val p1 = 11
    val p2 = 12
    val p3 = 13

    val pillStateField = ImmutableFieldReference(HANDY_LENS_LAYOUT_FN_TYPE, "pillState", "Ljava/lang/Object;")
    val tabCountField = ImmutableFieldReference(HANDY_LENS_LAYOUT_FN_TYPE, "tabCount", "I")
    val computeWidth = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensWidthPx", listOf("I", "I"), "I")
    val computeHeight = ImmutableMethodReference(HANDY_GLASS_LENS_BRIDGE_TYPE, "computeLensHeightPx", listOf("I"), "I")
    val placeFnInit = ImmutableMethodReference(
        HANDY_LENS_PLACE_FN_TYPE,
        "<init>",
        listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "I", "I", "I", "I", "I"),
        "V",
    )

    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p1, ImmutableTypeReference(refs.measureScopeType)))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p2, ImmutableTypeReference(refs.measurableType)))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, p3, ImmutableTypeReference(refs.constraintsBoxType)))

    // v0,v1 = constraints.value (J)
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_WIDE, 0, p3, refs.constraintsValueField))
    // v3 = barWidth = Constraints.maxWidth(v0,v1)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, refs.constraintsMaxWidthRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 3))
    // v4 = barHeight = Constraints.maxHeight(v0,v1)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0, refs.constraintsMaxHeightRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 4))
    // v7 = tabCount
    b.addInstruction(BuilderInstruction22c(Opcode.IGET, 7, p0, tabCountField))
    // v5 = lensWidth = computeLensWidthPx(v3, v7)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 3, 7, 0, 0, 0, computeWidth))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 5))
    // v6 = lensHeight = computeLensHeightPx(v4)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 4, 0, 0, 0, 0, computeHeight))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 6))
    // v0,v1 = Constraints.fixed(v5, v5, v6, v6)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, 5, 5, 6, 6, 0, refs.constraintsFactoryRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_WIDE, 0))
    // v1 = placeable = measurable.measure(v0,v1)
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 3, p2, 0, 1, 0, 0, refs.measurableMeasureRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    // Build HandyLensPlaceFn in v0 using contiguous v0..v7:
    // v0=this, v1=placeable, v2=pillState, v3=barWidth, v4=barHeight, v5=lensWidth, v6=lensHeight, v7=tabCount
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 0, ImmutableTypeReference(HANDY_LENS_PLACE_FN_TYPE)))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 2, p0, pillStateField))
    b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, 0, 8, placeFnInit))
    // return measureScope.layout(barWidth=v3, barHeight=v4, emptyMap=v8, placementBlock=v0)
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 8, refs.emptyMapField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 5, p1, 3, 4, 8, 0, refs.measureScopeLayoutRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
    b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))

    replaceInvokeMethod(
        targetClass,
        listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;"),
        b,
    )
}

private fun addHandyRenderTouchLensMethod(
    refs: TouchLensRefs,
    glassBottomBarClass: MutableClass,
    buildStylesRef: MethodReference,
): MethodReference {
    val paramTypes = listOf(
        refs.hazeStateType, // p0 (v8): timelineHazeState
        refs.hazeStateType, // p1 (v9): barHazeState
        refs.pillStateType, // p2 (v10): pillState (s0)
        refs.expansionAnimType, // p3 (v11): expansionAnim (p)
        "I", // p4 (v12): tabCount
        "Z", // p5 (v13): blurEnabled
        "Z", // p6 (v14): isDark
        refs.composerImplType, // p7 (v15): composer (r0)
    )
    // 16 registers: locals v0..v7, params p0..p7 = v8..v15 (ALL < 16!)
    val b = MethodImplementationBuilder(16)
    val pTimelineHaze = 8
    val pBarHaze = 9
    val pPillState = 10
    val pExpAnim = 11
    val pTabCount = 12
    val pBlurEnabled = 13
    val pIsDark = 14
    val pComposer = 15

    val layoutFnInit = ImmutableMethodReference(HANDY_LENS_LAYOUT_FN_TYPE, "<init>", listOf("Ljava/lang/Object;", "I"), "V")
    val graphicsFnInit = ImmutableMethodReference(HANDY_LENS_GRAPHICS_FN_TYPE, "<init>", listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), "V")
    val longHashCode = ImmutableMethodReference("Ljava/lang/Long;", "hashCode", listOf("J"), "I")
    val intValueOf = ImmutableMethodReference("Ljava/lang/Integer;", "valueOf", listOf("I"), "Ljava/lang/Integer;")

    // Open Compose replaceable group unconditionally
    b.addInstruction(BuilderInstruction31i(Opcode.CONST, 0, HANDY_LENS_GROUP_KEY))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, pComposer, 0, 0, 0, 0, refs.composerStartReplaceGroupRef))

    // Early skip if !blurEnabled || tabCount <= 0
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, pBlurEnabled, b.getLabel("end_group")))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_LEZ, pTabCount, b.getLabel("end_group")))

    // v1 = remember { handyBuildLensStyles(isDark) } -> Object[2] ([layerAStyle, layerBStyle])
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, pComposer, 0, 0, 0, 0, refs.composerRememberReadRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.composerEmptyField))
    b.addInstruction(BuilderInstruction22t(Opcode.IF_NE, 1, 2, b.getLabel("reuse_style")))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, pIsDark, 0, 0, 0, 0, buildStylesRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, pComposer, 1, 0, 0, 0, refs.composerRememberWriteRef))
    b.addLabel("reuse_style")
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, ImmutableTypeReference("[Ljava/lang/Object;")))

    // v0 = Modifier.matchParentSize()
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.boxScopeInstanceField))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, refs.modifierCompanionField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, 2, 0, 0, 0, 0, refs.boxScopeMatchParentSizeRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // v0 = v0.layout(HandyLensLayoutFn(pillState, tabCount))
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 2, ImmutableTypeReference(HANDY_LENS_LAYOUT_FN_TYPE)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 3, 2, pPillState, pTabCount, 0, 0, layoutFnInit))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 2, 0, 0, 0, refs.modifierLayoutRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // v0 = v0.graphicsLayer(HandyLensGraphicsFn(pillState, expansionAnim))
    b.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 2, ImmutableTypeReference(HANDY_LENS_GRAPHICS_FN_TYPE)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 3, 2, pPillState, pExpAnim, 0, 0, graphicsFnInit))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 2, 0, 0, 0, refs.graphicsLayerModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // v3 = CircleShape; dropShadow + clip(CircleShape)
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 3, refs.circleShapeField))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 2, refs.dropShadowField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, 0, 3, 2, 0, 0, refs.dropShadowModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 3, 0, 0, 0, refs.clipModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // v4 = t0.d(composer[, 0]) (HazePerfConfig), v5 = g1.a (All), v7 = 1016
    if (refs.hazePerfConfigRef.parameterTypes.size == 2) {
        b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
        b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, pComposer, 2, 0, 0, 0, refs.hazePerfConfigRef))
    } else {
        b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, pComposer, 0, 0, 0, 0, refs.hazePerfConfigRef))
    }
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 4))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 5, refs.hazeSelectionAllField))
    b.addInstruction(BuilderInstruction21s(Opcode.CONST_16, 7, HAZE_GLASS_DEFAULT_MASK))

    // Layer A: refract live timeline (uses styles[0] with independent lens blur + transparency tint)
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
    b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x(Opcode.AGET_OBJECT, 2, 1, 2))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 2, ImmutableTypeReference(refs.glassStyleType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, pTimelineHaze, 5, 0, 0, 0, refs.hazeInputFactoryRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 6))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 5, 0, 6, 2, 4, 7, refs.hazeGlassModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // Layer B: refract nav bar's tab icons + badges (uses styles[1] with independent lens blur + transparent tint)
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 1))
    b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x(Opcode.AGET_OBJECT, 2, 1, 2))
    b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 2, ImmutableTypeReference(refs.glassStyleType)))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, pBarHaze, 5, 0, 0, 0, refs.hazeInputFactoryRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 6))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 5, 0, 6, 2, 4, 7, refs.hazeGlassModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // Specular rim border around oversized capsule
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, 0, pIsDark, 3, 0, 0, refs.glassRimModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))

    // Emit leaf Box ComposeUiNode (same pattern as c->d)
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 1, refs.alignmentTopStartField))
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 1, 2, 0, 0, 0, refs.boxMeasurePolicyRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1)) // v1 = measurePolicy

    b.addInstruction(BuilderInstruction22c(Opcode.IGET_WIDE, 2, pComposer, refs.composerHashField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 2, 3, 0, 0, 0, longHashCode))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2)) // v2 = hash

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, pComposer, 0, 0, 0, 0, refs.materializeModifierRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0)) // v0 = materialized modifier

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, pComposer, 0, 0, 0, 0, refs.composerCurrentMapRef))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 3)) // v3 = localMap

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, pComposer, 0, 0, 0, 0, refs.composerStartNodeRef))
    b.addInstruction(BuilderInstruction22c(Opcode.IGET_BOOLEAN, 4, pComposer, refs.composerInsertingField))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 4, b.getLabel("use_node")))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 4, refs.composeNodeFactoryField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, pComposer, 4, 0, 0, 0, refs.composerCreateNodeRef))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, pComposer, b.getLabel("after_node_create"))) // unconditional jump (pComposer != null)
    b.addLabel("use_node")
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, pComposer, 0, 0, 0, 0, refs.composerUseNodeRef))
    b.addLabel("after_node_create")

    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 4, refs.setMeasurePolicyField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, pComposer, 1, 4, 0, 0, refs.updaterSetRef))

    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 4, refs.setResolvedMapField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, pComposer, 3, 4, 0, 0, refs.updaterSetRef))

    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 2, 0, 0, 0, 0, intValueOf))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 4, refs.setCompositeKeyHashField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, pComposer, 2, 4, 0, 0, refs.updaterSetRef))

    b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 4, refs.setModifierField))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, pComposer, 0, 4, 0, 0, refs.updaterSetRef))

    // End leaf Box node: composer.u(true)
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 1))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, pComposer, 0, 0, 0, 0, refs.composerEndRef))

    b.addLabel("end_group")
    // End Compose replaceable group: composer.u(false)
    b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
    b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, pComposer, 0, 0, 0, 0, refs.composerEndRef))
    b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))

    val params = paramTypes.map { ImmutableMethodParameter(it, null, null) }
    glassBottomBarClass.methods.removeIf { it.name == HANDY_RENDER_TOUCH_LENS_NAME }
    glassBottomBarClass.methods.add(
        MutableMethod(
            ImmutableMethod(
                refs.glassCType,
                HANDY_RENDER_TOUCH_LENS_NAME,
                params,
                "V",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null,
                null,
                b.methodImplementation,
            ),
        ),
    )

    return ImmutableMethodReference(refs.glassCType, HANDY_RENDER_TOUCH_LENS_NAME, paramTypes, "V")
}

private fun patchGlassBottomBarForTouchLens(
    refs: TouchLensRefs,
    method: MutableMethod,
    renderMethodRef: MethodReference,
): Boolean {
    val impl = method.implementation ?: return false
    val insns = impl.instructions.toList()

    // Parameter registers of c->c
    val totalParamRegs = method.parameterTypes.sumOf {
        val t = it.toString()
        if (t == "J" || t == "D") 2 else 1
    }
    val localCount = impl.registerCount - totalParamRegs
    val paramStartRegs = mutableListOf<Int>()
    var cur = localCount
    for (pt in method.parameterTypes) {
        paramStartRegs.add(cur)
        val t = pt.toString()
        cur += if (t == "J" || t == "D") 2 else 1
    }
    val expansionParamIdx = method.parameterTypes.indexOfFirst { it.toString() == refs.expansionAnimType }
    val blurParamIdx = method.parameterTypes.indexOfFirst { it.toString() == "Z" }
    val hazeParamIdx = method.parameterTypes.indexOfFirst { it.toString() == refs.hazeStateType }
    val tabsParamIdx = method.parameterTypes.indexOfFirst { it.toString() == "Ljava/util/List;" }
    if (expansionParamIdx < 0 || blurParamIdx < 0 || hazeParamIdx < 0 || tabsParamIdx < 0) return false

    val expansionParamReg = paramStartRegs[expansionParamIdx]
    val blurParamReg = paramStartRegs[blurParamIdx]
    val hazeParamReg = paramStartRegs[hazeParamIdx]
    val tabsParamReg = paramStartRegs[tabsParamIdx]

    // 1. Locate `check-cast v7, pillStateType` right after s0 remember
    var s0CastIdx = -1
    var composerReg = -1
    var emptyReg = -1
    for (i in insns.indices) {
        if (insns[i].opcode != Opcode.CHECK_CAST) continue
        val tRef = (insns[i] as? ReferenceInstruction)?.reference as? TypeReference ?: continue
        if (tRef.type != refs.pillStateType) continue
        s0CastIdx = i
        // Look backward within 10 insns for composer.Y() and sget-object m->a
        for (j in (i - 1) downTo maxOf(0, i - 10)) {
            val r = (insns[j] as? ReferenceInstruction)?.reference
            if (r is MethodReference && r == refs.composerRememberReadRef) {
                composerReg = (insns[j] as FiveRegisterInstruction).registerC
            }
            if (r is FieldReference && r == refs.composerEmptyField) {
                emptyReg = (insns[j] as OneRegisterInstruction).registerA
            }
        }
        break
    }
    if (s0CastIdx < 0 || composerReg < 0 || emptyReg < 0) return false

    // Locate the register holding s0 (moved to v33 later) and xdsTheme (moved to v32 later)
    val s0InitReg = (insns[s0CastIdx] as OneRegisterInstruction).registerA
    var s0SavedReg = s0InitReg
    var xdsThemeSavedReg = -1
    for (i in (s0CastIdx + 1) until insns.size) {
        val insn = insns[i]
        if (insn.opcode == Opcode.MOVE_OBJECT_FROM16 || insn.opcode == Opcode.MOVE_OBJECT) {
            val two = insn as TwoRegisterInstruction
            if (two.registerB == s0InitReg && two.registerA >= 16) {
                s0SavedReg = two.registerA
            }
        }
        if (insn.opcode == Opcode.CHECK_CAST) {
            val tRef = (insn as? ReferenceInstruction)?.reference as? TypeReference
            if (tRef != null && tRef.type == refs.xdsThemeIsDarkField.definingClass) {
                val themeReg = (insn as OneRegisterInstruction).registerA
                xdsThemeSavedReg = themeReg
                for (j in (i + 1)..minOf(insns.lastIndex, i + 20)) {
                    val mInsn = insns[j]
                    if (mInsn.opcode == Opcode.MOVE_OBJECT_FROM16 || mInsn.opcode == Opcode.MOVE_OBJECT) {
                        val two = mInsn as TwoRegisterInstruction
                        if (two.registerB == themeReg && two.registerA >= 16) {
                            xdsThemeSavedReg = two.registerA
                            break
                        }
                    }
                }
            }
        }
    }
    if (xdsThemeSavedReg < 0) return false

    // 2. Locate Inner Box's modifier right after `selectableGroup` (immediately following `Modifier.layout(x0)`),
    //    so `.hazeSource(barHazeState)` captures BOTH the nav bar background Row AND the sibling `c->g` tab icons!
    //    Because `handyRenderTouchLens` runs inside Outer Box AFTER Inner Box closes, there is no ancestor cycle.
    var innerBoxModMoveIdx = -1
    var innerBoxModReg = -1
    for (i in insns.indices) {
        val mRef = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (mRef == refs.modifierLayoutRef) {
            // Expect: layout -> move-result-object v0 -> selectableGroup(v0) -> move-result-object v0
            for (j in (i + 1)..minOf(insns.lastIndex - 1, i + 4)) {
                val selRef = (insns[j] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (selRef.definingClass.startsWith("Landroidx/compose/foundation/selection/") &&
                    selRef.parameterTypes == listOf("Landroidx/compose/ui/Modifier;") &&
                    selRef.returnType == "Landroidx/compose/ui/Modifier;"
                ) {
                    val next = insns.getOrNull(j + 1)
                    if (next != null && next.opcode == Opcode.MOVE_RESULT_OBJECT) {
                        innerBoxModMoveIdx = j + 1
                        innerBoxModReg = (next as OneRegisterInstruction).registerA
                        break
                    }
                }
            }
            if (innerBoxModMoveIdx >= 0) break
        }
    }
    if (innerBoxModMoveIdx < 0 || innerBoxModReg < 0) return false

    // 3. Locate Inner Box close `composer.u(true)` immediately followed by Outer Box close `composer.u(true)`
    var rowCloseIdx = -1
    for (i in (innerBoxModMoveIdx + 1) until insns.lastIndex) {
        val curRef = (insns[i] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        val nextRef = (insns[i + 1] as? ReferenceInstruction)?.reference as? MethodReference ?: continue
        if (curRef == refs.composerEndRef && nextRef == refs.composerEndRef) {
            rowCloseIdx = i
            break
        }
    }
    if (rowCloseIdx < 0) return false

    // 4. Find a free local register in [s0CastIdx..rowCloseIdx] to hold barHazeState (e.g. v35)
    val usedRegs = mutableSetOf<Int>()
    for (i in s0CastIdx..rowCloseIdx) {
        val insn = insns[i]
        when (insn) {
            is FiveRegisterInstruction -> {
                val c = insn.registerCount
                if (c >= 1) usedRegs.add(insn.registerC)
                if (c >= 2) usedRegs.add(insn.registerD)
                if (c >= 3) usedRegs.add(insn.registerE)
                if (c >= 4) usedRegs.add(insn.registerF)
                if (c >= 5) usedRegs.add(insn.registerG)
            }
            is RegisterRangeInstruction -> {
                for (r in insn.startRegister until (insn.startRegister + insn.registerCount)) {
                    usedRegs.add(r)
                }
            }
            is TwoRegisterInstruction -> {
                usedRegs.add(insn.registerA)
                usedRegs.add(insn.registerB)
            }
            is OneRegisterInstruction -> {
                usedRegs.add(insn.registerA)
            }
        }
    }
    val barHazeStateReg = ((localCount - 1) downTo 0).firstOrNull { it !in usedRegs } ?: return false

    // Find 3 scratch regs < 16 overwritten right after innerBoxModMoveIdx (e.g. v4, v3, v14)
    val boxScratchRegs = mutableListOf<Int>()
    for (j in (innerBoxModMoveIdx + 1)..minOf(insns.lastIndex, innerBoxModMoveIdx + 16)) {
        val insn = insns[j]
        val destReg = when (insn.opcode) {
            Opcode.CONST_4, Opcode.IGET_WIDE, Opcode.IGET_BOOLEAN -> (insn as OneRegisterInstruction).registerA
            else -> -1
        }
        if (destReg in 0..15 && destReg != innerBoxModReg && destReg !in boxScratchRegs) {
            // Skip registers that are read before being written (e.g., composerReg=9, alignmentReg=6)
            val isReadBeforeWrite = ((innerBoxModMoveIdx + 1) until j).any { k ->
                val prev = insns[k]
                when (prev) {
                    is FiveRegisterInstruction -> {
                        val c = prev.registerCount
                        (c >= 1 && prev.registerC == destReg) ||
                            (c >= 2 && prev.registerD == destReg) ||
                            (c >= 3 && prev.registerE == destReg) ||
                            (c >= 4 && prev.registerF == destReg) ||
                            (c >= 5 && prev.registerG == destReg)
                    }
                    is TwoRegisterInstruction -> prev.registerB == destReg
                    else -> false
                }
            }
            if (!isReadBeforeWrite) {
                boxScratchRegs.add(destReg)
            }
        }
    }
    if (boxScratchRegs.size < 2) return false
    val scratchHaze = boxScratchRegs[0]
    val scratchZero = boxScratchRegs[1]
    val scratchNull = boxScratchRegs.getOrElse(2) { scratchZero }

    // Find 1 scratch reg < 16 overwritten right after s0CastIdx (e.g. v3)
    var s0ScratchReg = -1
    for (j in (s0CastIdx + 1)..minOf(insns.lastIndex, s0CastIdx + 5)) {
        val insn = insns[j]
        if (insn.opcode == Opcode.MOVE_RESULT_OBJECT) {
            val r = (insn as OneRegisterInstruction).registerA
            if (r < 16 && r != composerReg && r != emptyReg && r != s0InitReg) {
                s0ScratchReg = r
                break
            }
        }
    }
    if (s0ScratchReg < 0) return false

    // Verify composerReg at rowCloseIdx and that we have a contiguous 8-register range ending on composerReg
    val rowCloseComposerReg = (insns[rowCloseIdx] as FiveRegisterInstruction).registerC
    val rowCloseTrueReg = (insns[rowCloseIdx] as FiveRegisterInstruction).registerD
    val callStartReg = rowCloseComposerReg - 7
    if (callStartReg < 0 || rowCloseTrueReg in callStartReg..rowCloseComposerReg) return false

    val listSizeRef = ImmutableMethodReference("Ljava/util/List;", "size", emptyList(), "I")

    // Apply edits from BOTTOM to TOP so indices remain valid!
    // Edit 3 (after rowCloseIdx, right before Inner Box close): call handyRenderTouchLens(v2..v9)
    val lensCallInsns = listOf<BuilderInstruction>(
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg, hazeParamReg),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg + 1, barHazeStateReg),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg + 2, s0SavedReg),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg + 3, expansionParamReg),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg + 4, tabsParamReg),
        BuilderInstruction35c(Opcode.INVOKE_INTERFACE, 1, callStartReg + 4, 0, 0, 0, 0, listSizeRef),
        BuilderInstruction11x(Opcode.MOVE_RESULT, callStartReg + 4),
        BuilderInstruction22x(Opcode.MOVE_FROM16, callStartReg + 5, blurParamReg),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, callStartReg + 6, xdsThemeSavedReg),
        BuilderInstruction22c(Opcode.IGET_BOOLEAN, callStartReg + 6, callStartReg + 6, refs.xdsThemeIsDarkField),
        BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, callStartReg, 8, renderMethodRef),
    )
    method.addInstructions(rowCloseIdx + 1, lensCallInsns)

    // Edit 2 (after innerBoxModMoveIdx): chain .hazeSource(barHazeState, 0.0f, null) onto Inner Box modifier
    // so barHazeState captures BOTH the nav bar glass Row AND the sibling c->g tab icons!
    val hazeSourceInsns = listOf<BuilderInstruction>(
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, scratchHaze, barHazeStateReg),
        BuilderInstruction11n(Opcode.CONST_4, scratchZero, 0),
        BuilderInstruction11n(Opcode.CONST_4, scratchNull, 0),
        BuilderInstruction35c(
            Opcode.INVOKE_STATIC,
            4,
            innerBoxModReg,
            scratchHaze,
            scratchZero,
            scratchNull,
            0,
            refs.hazeSourceModifierRef,
        ),
        BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, innerBoxModReg),
    )
    method.addInstructions(innerBoxModMoveIdx + 1, hazeSourceInsns)

    // Edit 1 (after s0CastIdx): remember { HazeState() } into barHazeStateReg
    // Split into two insertions so the jump target label lands exactly on `check-cast s0ScratchReg, hazeStateType`!
    val tailInsns = listOf<BuilderInstruction>(
        BuilderInstruction21c(Opcode.CHECK_CAST, s0ScratchReg, ImmutableTypeReference(refs.hazeStateType)),
        BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, barHazeStateReg, s0ScratchReg),
    )
    method.addInstructions(s0CastIdx + 1, tailInsns)
    val reuseLabel = impl.newLabelForIndex(s0CastIdx + 1)
    val rememberInsns = listOf<BuilderInstruction>(
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, composerReg, 0, 0, 0, 0, refs.composerRememberReadRef),
        BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, s0ScratchReg),
        BuilderInstruction22t(Opcode.IF_NE, s0ScratchReg, emptyReg, reuseLabel),
        BuilderInstruction21c(Opcode.NEW_INSTANCE, s0ScratchReg, ImmutableTypeReference(refs.hazeStateType)),
        BuilderInstruction35c(Opcode.INVOKE_DIRECT, 1, s0ScratchReg, 0, 0, 0, 0, refs.hazeStateInitRef),
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, composerReg, s0ScratchReg, 0, 0, 0, refs.composerRememberWriteRef),
    )
    method.addInstructions(s0CastIdx + 1, rememberInsns)

    return true
}
