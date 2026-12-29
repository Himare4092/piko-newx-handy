package app.pikoja.patches.newx

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11n
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21ih
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21lh
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction31i
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction51l
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LiquidGlassNavBarPatchTest {
    @Test
    fun `patchFeatureFlagReadToBoolean enables glass nav and disables persistent nav flags in one method`() {
        val getBooleanRef = ImmutableMethodReference(
            "Lcom/x/featureswitches/FeatureSwitchesRepository;",
            "getBoolean",
            listOf("Ljava/lang/String;", "Z"),
            "Z",
        )
        val method = ImmutableMethod(
            "Lcom/x/android/main/va;",
            "invoke",
            emptyList(),
            "Ljava/lang/Object;",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                4,
                listOf(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        0,
                        ImmutableStringReference(GLASS_BOTTOM_NAV_FLAG),
                    ),
                    ImmutableInstruction11n(Opcode.CONST_4, 1, 0),
                    ImmutableInstruction35c(Opcode.INVOKE_INTERFACE, 3, 2, 0, 1, 0, 0, getBooleanRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 2),
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        0,
                        ImmutableStringReference(PERSISTENT_BOTTOM_NAV_DM_FLAG),
                    ),
                    ImmutableInstruction35c(Opcode.INVOKE_INTERFACE, 3, 2, 0, 1, 0, 0, getBooleanRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 2),
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        0,
                        ImmutableStringReference(PERSISTENT_BOTTOM_NAV_FLAG),
                    ),
                    ImmutableInstruction35c(Opcode.INVOKE_INTERFACE, 3, 2, 0, 1, 0, 0, getBooleanRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 2),
                    ImmutableInstruction11x(Opcode.RETURN_OBJECT, 2),
                ),
                null,
                null,
            ),
        )
        val mutableClass = MutableClass(
            ImmutableClassDef(
                "Lcom/x/android/main/va;",
                AccessFlags.PUBLIC.value,
                "Ljava/lang/Object;",
                emptyList(),
                null,
                null,
                null,
                listOf(method),
            ),
        )
        val mutableMethod = mutableClass.methods.first()

        assertTrue(patchFeatureFlagReadToBoolean(mutableMethod, GLASS_BOTTOM_NAV_FLAG, true))
        assertTrue(patchFeatureFlagReadToBoolean(mutableMethod, PERSISTENT_BOTTOM_NAV_DM_FLAG, false))
        assertTrue(patchFeatureFlagReadToBoolean(mutableMethod, PERSISTENT_BOTTOM_NAV_FLAG, false))

        val insns = mutableMethod.implementation!!.instructions
        fun assertOverrideAfter(flag: String, expectedLiteral: Long) {
            val idx = insns.indexOfFirst {
                (it as? ReferenceInstruction)?.reference?.let { ref ->
                    ref is StringReference && ref.string == flag
                } == true
            }
            assertTrue(idx >= 0, "Flag $flag not found")
            val moveIdx = (idx until insns.size).first { insns[it].opcode == Opcode.MOVE_RESULT }
            val moveReg = (insns[moveIdx] as OneRegisterInstruction).registerA
            val overrideInsn = insns[moveIdx + 1]
            assertEquals(Opcode.CONST_4, overrideInsn.opcode)
            assertEquals(moveReg, (overrideInsn as OneRegisterInstruction).registerA)
            assertEquals(expectedLiteral, (overrideInsn as WideLiteralInstruction).wideLiteral)
        }

        assertOverrideAfter(GLASS_BOTTOM_NAV_FLAG, 1L)
        assertOverrideAfter(PERSISTENT_BOTTOM_NAV_DM_FLAG, 0L)
        assertOverrideAfter(PERSISTENT_BOTTOM_NAV_FLAG, 0L)
    }

    @Test
    fun `glass palette slots patch dock and normal transparencies independently without cross-interference`() {
        resetGlassAlphaSlotCache()
        val colorCopyRef = ImmutableMethodReference(
            "Landroidx/compose/ui/graphics/z;",
            "c",
            listOf("F", "J"),
            "J",
        )
        val clinit = ImmutableMethod(
            "Lcom/x/ui/common/glass/a;",
            "<clinit>",
            emptyList(),
            "V",
            AccessFlags.STATIC.value or AccessFlags.CONSTRUCTOR.value,
            null,
            null,
            ImmutableMethodImplementation(
                6,
                listOf(
                    ImmutableInstruction21ih(Opcode.CONST_HIGH16, 0, java.lang.Float.floatToRawIntBits(0.50f)),
                    ImmutableInstruction21ih(Opcode.CONST_HIGH16, 1, java.lang.Float.floatToRawIntBits(0.75f)),
                    ImmutableInstruction31i(Opcode.CONST, 2, java.lang.Float.floatToRawIntBits(0.40f)),
                    ImmutableInstruction21lh(Opcode.CONST_WIDE_HIGH16, 3, -0x100000000000000L),
                    ImmutableInstruction35c(Opcode.INVOKE_STATIC, 3, 0, 3, 4, 0, 0, colorCopyRef),
                    ImmutableInstruction51l(Opcode.CONST_WIDE, 3, -0x100000000L),
                    ImmutableInstruction35c(Opcode.INVOKE_STATIC, 3, 2, 3, 4, 0, 0, colorCopyRef),
                    ImmutableInstruction10x(Opcode.RETURN_VOID),
                ),
                null,
                null,
            ),
        )
        val classDef = ImmutableClassDef(
            "Lcom/x/ui/common/glass/a;",
            AccessFlags.PUBLIC.value,
            "Ljava/lang/Object;",
            emptyList(),
            null,
            null,
            null,
            listOf(clinit),
        )

        assertTrue(isGlassPaletteClass(classDef))
        val slots = resolveGlassAlphaSlots(classDef)
        assertEquals(listOf(1), slots.dockIndices)
        assertEquals(listOf(0), slots.normalDarkIndices)
        assertEquals(listOf(2), slots.normalLightIndices)

        val mutClass = MutableClass(classDef)
        val mutClinit = mutClass.methods.first()

        // Simulate CustomizeLiquidGlassTransparencyPatch setting Dark to 25% transparent (0.75f alpha)
        // and Light to 80% transparent (0.20f alpha) BEFORE nav bar patch runs.
        assertEquals(1, replaceFloatConstantsAt(mutClinit, slots.normalDarkIndices, transparencyToAlpha(25)))
        assertEquals(1, replaceFloatConstantsAt(mutClinit, slots.normalLightIndices, transparencyToAlpha(80)))

        // Now simulate LiquidGlassNavBarPatch setting Dock to 70% transparent (0.30f alpha).
        assertTrue(isGlassPaletteClass(mutClass))
        assertEquals(1, replaceFloatConstantsAt(mutClinit, resolveGlassAlphaSlots(mutClass).dockIndices, transparencyToAlpha(70)))

        val insns = mutClinit.implementation!!.instructions
        assertEquals(java.lang.Float.floatToRawIntBits(0.75f), (insns[0] as NarrowLiteralInstruction).narrowLiteral)
        assertEquals(java.lang.Float.floatToRawIntBits(0.30f), (insns[1] as NarrowLiteralInstruction).narrowLiteral)
        assertEquals(java.lang.Float.floatToRawIntBits(0.20f), (insns[2] as NarrowLiteralInstruction).narrowLiteral)
    }

    @Test
    fun `Liquid Glass navigation bar and transparency targets match, patch, and serialize cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFiles = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }
            ?.sortedBy { it.name }
            ?: return // Skip when no local APKM is available (e.g. CI).
        if (apkmFiles.isEmpty()) return

        for (apkmFile in apkmFiles) {
            verifyLiquidGlassOnApkm(apkmFile)
        }
    }

    private fun verifyLiquidGlassOnApkm(apkmFile: File) {
        resetGlassAlphaSlotCache()
        val baseApkBytes = ZipFile(apkmFile).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        var glassNavMatches = 0
        var persistentNavMatches = 0
        var persistentDmNavMatches = 0
        var hazeBlurMatches = 0
        var paletteMatches = 0
        var dockPatched = 0
        var darkPatched = 0
        var lightPatched = 0
        var expansionMatches = 0
        var samsungMoveToTabMatches = 0
        var bottomBarDockVariantPatched = 0
        var mainActivityHooked = 0
        var drawerRowInjected = 0
        var dynamicPaletteAlphas = 0
        var leanFlagsPatched = 0
        var clearOpticsBoosted = 0
        var opticsRedirected = 0
        var resolvedOpticsEdgeHooked = 0
        var styleFieldsPatched = 0
        var settingsIconField: com.android.tools.smali.dexlib2.iface.reference.FieldReference? = null
        var drawerTarget: Pair<com.android.tools.smali.dexlib2.iface.ClassDef, String>? = null
        var glassOpticsCd: com.android.tools.smali.dexlib2.iface.ClassDef? = null
        var resolvedOpticsCd: com.android.tools.smali.dexlib2.iface.ClassDef? = null
        var resolvedStyleCd: com.android.tools.smali.dexlib2.iface.ClassDef? = null
        val hazeAllClasses = mutableListOf<com.android.tools.smali.dexlib2.iface.ClassDef>()
        val hazeGlassClasses = mutableListOf<com.android.tools.smali.dexlib2.iface.ClassDef>()
        val allClassesByType = mutableMapOf<String, com.android.tools.smali.dexlib2.iface.ClassDef>()
        var glassBottomBarTarget: Pair<com.android.tools.smali.dexlib2.iface.ClassDef, String>? = null
        var fabRendererRef: com.android.tools.smali.dexlib2.iface.reference.MethodReference? = null
        var colorCopyRef: com.android.tools.smali.dexlib2.iface.reference.MethodReference? = null
        val fabCandidates = mutableMapOf<String, com.android.tools.smali.dexlib2.iface.ClassDef>()
        val patchedClasses = mutableMapOf<String, MutableClass>()
        fun mutableOf(cd: com.android.tools.smali.dexlib2.iface.ClassDef): MutableClass =
            patchedClasses.getOrPut(cd.type) { MutableClass(cd) }

        ZipInputStream(ByteArrayInputStream(baseApkBytes)).use { apk ->
            while (true) {
                val entry = apk.nextEntry ?: break
                if (!entry.name.matches(Regex("""classes\d*\.dex"""))) continue
                val dex = DexBackedDexFile.fromInputStream(
                    Opcodes.getDefault(),
                    ByteArrayInputStream(apk.readAllBytes()),
                )
                for (cd in dex.classes) {
                    val type = cd.type
                    allClassesByType[type] = cd
                    if (type.startsWith("Ldev/chrisbanes/haze/")) {
                        hazeAllClasses.add(cd)
                    }
                    when {
                        type == "Lcom/x/android/main/MainActivity;" -> {
                            val mc = mutableOf(cd)
                            val onCreate = mc.methods.first {
                                it.name == "onCreate" && it.parameterTypes == listOf("Landroid/os/Bundle;")
                            }
                            assertTrue(patchMainActivityOnCreateHook(onCreate))
                            mainActivityHooked++
                            for (m in cd.methods) {
                                val matchedLean = MAIN_LEAN_GLASS_FLAGS.filter { methodReadsFeatureFlagBoolean(m, it) }
                                if (matchedLean.isEmpty()) continue
                                val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                for (flag in matchedLean) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, flag, false))
                                    leanFlagsPatched++
                                }
                            }
                        }

                        type.startsWith("Lcom/x/main/drawer/") -> {
                            for (m in cd.methods) {
                                if (drawerTarget == null && methodContainsString(m, "drawer_header_divider")) {
                                    drawerTarget = cd to methodKey(m)
                                }
                                if (settingsIconField == null) {
                                    settingsIconField = findSettingsGearIconField(m)
                                }
                            }
                        }

                        type.startsWith("Lcom/x/android/main/") || type.startsWith("Lcom/x/main/") -> {
                            for (m in cd.methods) {
                                val hasGlass = methodReadsFeatureFlagBoolean(m, GLASS_BOTTOM_NAV_FLAG)
                                val hasPersistent = methodReadsFeatureFlagBoolean(m, PERSISTENT_BOTTOM_NAV_FLAG)
                                val hasPersistentDm = methodReadsFeatureFlagBoolean(m, PERSISTENT_BOTTOM_NAV_DM_FLAG)
                                val matchedLean = MAIN_LEAN_GLASS_FLAGS.filter { methodReadsFeatureFlagBoolean(m, it) }
                                if (!hasGlass && !hasPersistent && !hasPersistentDm && matchedLean.isEmpty()) continue

                                val mc = mutableOf(cd)
                                val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                if (hasGlass) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, GLASS_BOTTOM_NAV_FLAG, true))
                                    glassNavMatches++
                                }
                                if (hasPersistent) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, PERSISTENT_BOTTOM_NAV_FLAG, false))
                                    persistentNavMatches++
                                }
                                if (hasPersistentDm) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, PERSISTENT_BOTTOM_NAV_DM_FLAG, false))
                                    persistentDmNavMatches++
                                }
                                for (flag in matchedLean) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, flag, false))
                                    leanFlagsPatched++
                                }
                            }
                        }

                        type.startsWith("Lcom/x/android/haze/") || type.startsWith("Lcom/x/haze/") -> {
                            for (m in cd.methods) {
                                val hasBlur = methodReadsFeatureFlagBoolean(m, HAZE_BLUR_INFRA_FLAG)
                                val matchedLean = HAZE_LEAN_GLASS_FLAGS.filter { methodReadsFeatureFlagBoolean(m, it) }
                                if (!hasBlur && matchedLean.isEmpty()) continue

                                val mc = mutableOf(cd)
                                val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                if (hasBlur) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, HAZE_BLUR_INFRA_FLAG, true))
                                    hazeBlurMatches++
                                }
                                for (flag in matchedLean) {
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, flag, false))
                                    leanFlagsPatched++
                                }
                            }
                        }

                        isGlassPaletteClass(cd) -> {
                            val slots = resolveGlassAlphaSlots(cd)
                            val mc = mutableOf(cd)
                            val clinit = mc.methods.first { it.name == "<clinit>" }
                            dynamicPaletteAlphas += replaceGlassPaletteAlphasWithRuntimeCalls(clinit, slots)
                            dockPatched += slots.dockIndices.size
                            darkPatched += slots.normalDarkIndices.size
                            lightPatched += slots.normalLightIndices.size
                            if (colorCopyRef == null) colorCopyRef = findComposeColorCopyRef(cd)
                            paletteMatches++
                        }

                        type.startsWith(GLASS_UI_SCOPE) -> {
                            findGlassBottomBarExpansionCheck(cd)?.let { key ->
                                val mc = mutableOf(cd)
                                val mutMethod = mc.methods.first { methodKey(it) == key }
                                patchMethodToReturnTrue(mutMethod)
                                val insns = mutMethod.implementation!!.instructions
                                assertEquals(Opcode.CONST_4, insns[0].opcode)
                                assertEquals(1L, (insns[0] as WideLiteralInstruction).wideLiteral)
                                assertEquals(Opcode.RETURN, insns[1].opcode)
                                expansionMatches++
                            }
                            for (m in cd.methods) {
                                if (methodContainsSamsungLiftCheck(m)) {
                                    val mc = mutableOf(cd)
                                    val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                    assertTrue(patchSamsungCheckToFalse(mutMethod))
                                    samsungMoveToTabMatches++
                                }
                                if (methodContainsString(m, "GlassBottomBarPress")) {
                                    val mc = mutableOf(cd)
                                    val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                    bottomBarDockVariantPatched += patchBottomBarVariantToDock(mutMethod)
                                    glassBottomBarTarget = cd to methodKey(m)
                                }
                            }
                        }

                        type.startsWith("Ldev/chrisbanes/haze/glass/") -> {
                            hazeGlassClasses.add(cd)
                            if (classToStringContains(cd, GLASS_OPTICS_MARKER)) {
                                glassOpticsCd = cd
                            }
                            if (classToStringContains(cd, RESOLVED_OPTICS_MARKER)) {
                                resolvedOpticsCd = cd
                            }
                            if (classToStringContains(cd, RESOLVED_STYLE_MARKER)) {
                                resolvedStyleCd = cd
                            }
                        }

                        type.startsWith("Lcom/x/composer/fab/ui/") -> {
                            if (fabRendererRef == null) fabRendererRef = findFabRendererCall(cd)
                        }

                        else -> {
                            fabCandidates[type] = cd
                        }
                    }
                }
            }
        }

        val (drawerCd, drawerKey) = assertNotNull(drawerTarget, "Expected NewX drawer composable in local NewX APKM")
        val drawerMethod = mutableOf(drawerCd).methods.first { methodKey(it) == drawerKey }
        assertTrue(patchDrawerHandySettingsRow(drawerMethod, settingsIconField))
        drawerRowInjected++

        val opticsCd = assertNotNull(glassOpticsCd, "Expected GlassOptics class in local NewX APKM")
        val clearFieldRef = assertNotNull(findClearGlassOpticsField(opticsCd), "Expected GlassOptics.Clear static field")
        clearOpticsBoosted += boostClearGlassOpticsClinit(mutableOf(opticsCd))
        for (hazeCd in hazeGlassClasses) {
            if (hazeCd.type == opticsCd.type) continue
            if (classReadsExternalOpticsField(hazeCd, clearFieldRef.type)) {
                opticsRedirected += redirectGlassOpticsReadsToClear(mutableOf(hazeCd), clearFieldRef)
            }
        }

        val resOpticsCd = assertNotNull(resolvedOpticsCd, "Expected ResolvedGlassOptics class in local NewX APKM")
        resolvedOpticsEdgeHooked += patchResolvedOpticsEdgeWidthMode(mutableOf(resOpticsCd))

        val styleCd = assertNotNull(resolvedStyleCd, "Expected ResolvedGlassStyle class in local NewX APKM")
        val orderedFloatFields = findOrderedConstructorFloatFields(styleCd)
        assertEquals(RESOLVED_STYLE_FLOAT_FIELD_COUNT, orderedFloatFields.size)
        assertEquals(RESOLVED_STYLE_FLOAT_FIELD_COUNT, orderedFloatFields.distinct().size)
        styleFieldsPatched += patchEnhancedResolvedGlassStyle(mutableOf(styleCd))

        assertEquals(1, mainActivityHooked, "Expected MainActivity.onCreate hooked for Handy Settings")
        assertEquals(1, drawerRowInjected, "Expected Handy Settings row injected into NewX drawer")
        assertNotNull(settingsIconField, "Expected Settings gear icon field from NewX drawer")
        assertEquals(paletteMatches * 3, dynamicPaletteAlphas, "Expected 3 dynamic palette alphas per glass palette class")
        assertEquals(1, glassNavMatches, "Expected 1 $GLASS_BOTTOM_NAV_FLAG target in local NewX APKM")
        // Optional on NewX 12.53.0+ (removed by X), present on 12.48.x.
        assertTrue(persistentNavMatches <= 1, "Unexpected multiple $PERSISTENT_BOTTOM_NAV_FLAG targets")
        assertEquals(1, persistentDmNavMatches, "Expected 1 $PERSISTENT_BOTTOM_NAV_DM_FLAG target in local NewX APKM")
        assertEquals(1, hazeBlurMatches, "Expected 1 $HAZE_BLUR_INFRA_FLAG target in local NewX APKM")
        assertTrue(paletteMatches >= 1, "Expected >= 1 Liquid Glass palette class in local NewX APKM")
        assertEquals(paletteMatches, dockPatched, "Expected 1 Dock alpha constant per glass palette class")
        assertEquals(paletteMatches, darkPatched, "Expected 1 Normal Dark alpha constant per glass palette class")
        assertEquals(paletteMatches, lightPatched, "Expected 1 Normal Light alpha constant per glass palette class")
        assertEquals(1, bottomBarDockVariantPatched, "Expected GlassBottomBar Normal->Dock variant switch")
        assertEquals(1, expansionMatches, "Expected 1 Liquid Glass bottom bar expansion state target in local NewX APKM")
        assertEquals(1, samsungMoveToTabMatches, "Expected 1 Samsung LiftInPlace check in local NewX APKM")
        assertTrue(leanFlagsPatched >= 8, "Expected >= 8 lean glass downgrade flag reads patched, got $leanFlagsPatched")
        assertEquals(5, clearOpticsBoosted, "Expected 5 Clear GlassOptics <clinit> float constants wired to HandyGlassConfig")
        assertEquals(4, opticsRedirected, "Expected 4 Haze Glass standalone/group resolvers redirected to GlassOptics.Clear")
        assertEquals(2, resolvedOpticsEdgeHooked, "Expected ResolvedGlassOptics detailIntensity=0 and edgeRefractionWidthPx hooked")
        assertEquals(9, styleFieldsPatched, "Expected 9 ResolvedGlassStyle optical/specular/rainbow fields wired to HandyGlassConfig")

        val resolvedFabRef = assertNotNull(fabRendererRef, "Expected FAB renderer reference")
        val resolvedColorCopyRef = assertNotNull(colorCopyRef, "Expected Color.copy reference")
        val fabCd = assertNotNull(fabCandidates[resolvedFabRef.definingClass], "Expected FAB renderer class ${resolvedFabRef.definingClass}")
        val mutFabClass = mutableOf(fabCd)
        val mutFabMethod = mutFabClass.methods.first { m ->
            m.name == resolvedFabRef.name &&
                m.returnType == resolvedFabRef.returnType &&
                m.parameterTypes == resolvedFabRef.parameterTypes
        }
        assertTrue(patchFabContainerAlpha(mutFabMethod, resolvedColorCopyRef, TRANSLUCENT_FAB_ALPHA))

        val (glassBarCd, glassBarKey) = assertNotNull(glassBottomBarTarget, "Expected GlassBottomBar in local NewX APKM")
        val glassBarMutClass = mutableOf(glassBarCd)
        val glassBarMutMethod = glassBarMutClass.methods.first { methodKey(it) == glassBarKey }
        val touchLensRefs = assertNotNull(
            discoverTouchLensRefs(
                glassBottomBarClass = glassBarCd,
                glassBottomBarMethod = glassBarMutMethod,
                classByType = { t -> allClassesByType[t] },
                hazeClasses = hazeAllClasses,
            ),
            "Expected all TouchLensRefs discovered dynamically from local NewX APKM",
        )
        fun stubFnClass(type: String, iface: String) = MutableClass(
            ImmutableClassDef(type, AccessFlags.PUBLIC.value, "Ljava/lang/Object;", listOf(iface), null, null, null, emptyList()),
        )
        val graphicsFnMut = stubFnClass(HANDY_LENS_GRAPHICS_FN_TYPE, "Lkotlin/jvm/functions/Function1;")
        val placeFnMut = stubFnClass(HANDY_LENS_PLACE_FN_TYPE, "Lkotlin/jvm/functions/Function1;")
        val layoutFnMut = stubFnClass(HANDY_LENS_LAYOUT_FN_TYPE, "Lkotlin/jvm/functions/Function3;")
        val styleFnMut = stubFnClass(HANDY_LENS_STYLE_FN_TYPE, "Lkotlin/jvm/functions/Function1;")
        assertTrue(
            installTouchLensOverlay(
                refs = touchLensRefs,
                glassBottomBarClass = glassBarMutClass,
                glassBottomBarMethod = glassBarMutMethod,
                graphicsFnClass = graphicsFnMut,
                placeFnClass = placeFnMut,
                layoutFnClass = layoutFnMut,
                styleFnClass = styleFnMut,
            ),
            "Expected installTouchLensOverlay to succeed on local NewX APKM",
        )
        patchedClasses[HANDY_LENS_GRAPHICS_FN_TYPE] = graphicsFnMut
        patchedClasses[HANDY_LENS_PLACE_FN_TYPE] = placeFnMut
        patchedClasses[HANDY_LENS_LAYOUT_FN_TYPE] = layoutFnMut
        patchedClasses[HANDY_LENS_STYLE_FN_TYPE] = styleFnMut

        val surfaceStyleFnMut = stubFnClass(HANDY_SURFACE_STYLE_FN_TYPE, "Lkotlin/jvm/functions/Function1;")
        wireHandySurfaceStyleFn(touchLensRefs, surfaceStyleFnMut)
        patchedClasses[HANDY_SURFACE_STYLE_FN_TYPE] = surfaceStyleFnMut

        val applySurfaceStyleRef = addHandyApplySurfaceStyleMethod(touchLensRefs, glassBarMutClass)
        val n0Type = touchLensRefs.transparentStyleFactoryRef.definingClass
        val n0Cd = assertNotNull(allClassesByType[n0Type], "Expected n0 glass class $n0Type")
        assertTrue(
            patchN0CSurfaceHooks(mutableOf(n0Cd), applySurfaceStyleRef, touchLensRefs.glassStyleType),
            "Expected patchN0CSurfaceHooks to succeed on $n0Type",
        )
        var surfaceHooksWrapped = 0
        for ((type, cd) in allClassesByType) {
            val surface = surfaceKeyForCallerType(type, glassBarCd.type, n0Type) ?: continue
            val hasCall = cd.methods.any { m ->
                m.implementation?.instructions?.any { insn ->
                    val r = (insn as? ReferenceInstruction)?.reference as? com.android.tools.smali.dexlib2.iface.reference.MethodReference
                    r != null && isN0GlassModifierCall(r, n0Type)
                } == true
            }
            if (!hasCall) continue
            val mc = mutableOf(cd)
            for (m in mc.methods) {
                surfaceHooksWrapped += wrapN0CallsWithSurface(m, n0Type, surface)
            }
        }
        assertTrue(surfaceHooksWrapped >= 8, "[${apkmFile.name}] Expected >= 8 per-surface n0 glass calls wrapped (all sites), got $surfaceHooksWrapped")
        var homeTopBarPatched = false
        for ((type, cd) in allClassesByType) {
            if (!type.startsWith("Lcom/x/ui/common/glass/") || type == n0Type) continue
            if (patchHomeTopBarSurfaceHook(mutableOf(cd), applySurfaceStyleRef, touchLensRefs.glassStyleType)) {
                homeTopBarPatched = true
                break
            }
        }
        assertTrue(
            homeTopBarPatched,
            "[${apkmFile.name}] Expected patchHomeTopBarSurfaceHook to succeed on Home top bar class",
        )

        // Serialize patched classes (including packed-switch and rewritten CONST floats) through DexPool.
        val pool = DexPool(Opcodes.getDefault())
        for (mc in patchedClasses.values) {
            pool.internClass(mc)
        }
        val store = MemoryDataStore()
        pool.writeTo(store)
        val roundTrip = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), store.readAt(0))
        assertEquals(patchedClasses.size, roundTrip.classes.size)
    }
}
