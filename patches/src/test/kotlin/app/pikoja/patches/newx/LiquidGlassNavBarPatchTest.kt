package app.pikoja.patches.newx

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11n
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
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
    fun `Liquid Glass navigation bar targets match, patch, and serialize cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFile = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }?.firstOrNull()
            ?: return // Skip when no local APKM is available (e.g. CI).

        val baseApkBytes = ZipFile(apkmFile).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        var glassNavMatches = 0
        var persistentNavMatches = 0
        var persistentDmNavMatches = 0
        var hazeBlurMatches = 0
        val patchedClasses = mutableListOf<MutableClass>()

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
                    when {
                        type.startsWith("Lcom/x/android/main/") || type.startsWith("Lcom/x/main/") -> {
                            var mutClass: MutableClass? = null
                            for (m in cd.methods) {
                                val hasGlass = methodContainsString(m, GLASS_BOTTOM_NAV_FLAG)
                                val hasPersistent = methodContainsString(m, PERSISTENT_BOTTOM_NAV_FLAG)
                                val hasPersistentDm = methodContainsString(m, PERSISTENT_BOTTOM_NAV_DM_FLAG)
                                if (!hasGlass && !hasPersistent && !hasPersistentDm) continue

                                val mc = mutClass ?: MutableClass(cd).also {
                                    mutClass = it
                                    patchedClasses.add(it)
                                }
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
                            }
                        }

                        type.startsWith("Lcom/x/android/haze/") || type.startsWith("Lcom/x/haze/") -> {
                            for (m in cd.methods) {
                                if (methodContainsString(m, HAZE_BLUR_INFRA_FLAG)) {
                                    val mc = MutableClass(cd)
                                    val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                                    assertTrue(patchFeatureFlagReadToBoolean(mutMethod, HAZE_BLUR_INFRA_FLAG, true))
                                    patchedClasses.add(mc)
                                    hazeBlurMatches++
                                }
                            }
                        }
                    }
                }
            }
        }

        assertEquals(1, glassNavMatches, "Expected 1 $GLASS_BOTTOM_NAV_FLAG target in local NewX APKM")
        // Optional on NewX 12.53.0+ (removed by X), present on 12.48.x.
        assertTrue(persistentNavMatches <= 1, "Unexpected multiple $PERSISTENT_BOTTOM_NAV_FLAG targets")
        assertEquals(1, persistentDmNavMatches, "Expected 1 $PERSISTENT_BOTTOM_NAV_DM_FLAG target in local NewX APKM")
        assertEquals(1, hazeBlurMatches, "Expected 1 $HAZE_BLUR_INFRA_FLAG target in local NewX APKM")

        // Serialize patched classes (including packed-switch in va->invoke) through DexPool to verify valid DEX output.
        val pool = DexPool(Opcodes.getDefault())
        for (mc in patchedClasses) {
            pool.internClass(mc)
        }
        val store = MemoryDataStore()
        pool.writeTo(store)
        val roundTrip = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), store.readAt(0))
        assertEquals(patchedClasses.size, roundTrip.classes.size)
    }
}
