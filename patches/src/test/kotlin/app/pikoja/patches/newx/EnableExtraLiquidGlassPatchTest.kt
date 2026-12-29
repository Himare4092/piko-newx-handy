package app.pikoja.patches.newx

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnableExtraLiquidGlassPatchTest {
    @Test
    fun `extra Liquid Glass UI and lean Haze flags match, patch, and serialize cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFiles = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }
            ?.sortedBy { it.name }
            ?: return
        if (apkmFiles.isEmpty()) return

        for (apkm in apkmFiles) {
            verifyExtraLiquidGlassOnApkm(apkm)
        }
    }

    private fun verifyExtraLiquidGlassOnApkm(apkm: File) {
        val baseApkBytes = ZipFile(apkm).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        val patchedClasses = mutableMapOf<String, MutableClass>()
        fun mutableOf(cd: com.android.tools.smali.dexlib2.iface.ClassDef): MutableClass =
            patchedClasses.getOrPut(cd.type) { MutableClass(cd) }

        val uiCounts = mutableMapOf<String, Int>()
        val leanCounts = mutableMapOf<String, Int>()

        ZipInputStream(ByteArrayInputStream(baseApkBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!Regex("classes\\d*\\.dex").matches(entry.name)) continue
                val dexBytes = zis.readAllBytes()
                val dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), ByteArrayInputStream(dexBytes))
                val allFlagsSet = (EXTRA_GLASS_UI_FLAGS + EXTRA_LEAN_HAZE_FLAGS).toSet()
                for (cd in dex.classes) {
                    val type = cd.type
                    for (m in cd.methods) {
                        val insns = m.implementation?.instructions ?: continue
                        val hasFlag = insns.any { insn ->
                            val op = insn.opcode
                            (op == com.android.tools.smali.dexlib2.Opcode.CONST_STRING ||
                                op == com.android.tools.smali.dexlib2.Opcode.CONST_STRING_JUMBO) &&
                                ((insn as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                                    ?.reference as? com.android.tools.smali.dexlib2.iface.reference.StringReference)
                                    ?.string in allFlagsSet
                        }
                        if (!hasFlag) continue
                        val matchedUi = EXTRA_GLASS_UI_FLAGS.filter { methodReadsFeatureFlagBoolean(m, it) }
                        val matchedLean = EXTRA_LEAN_HAZE_FLAGS.filter { methodReadsFeatureFlagBoolean(m, it) }
                        if (matchedUi.isEmpty() && matchedLean.isEmpty()) continue

                        val mc = mutableOf(cd)
                        val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                        for (flag in matchedUi) {
                            assertTrue(
                                patchFeatureFlagReadToBoolean(mutMethod, flag, true),
                                "Failed to patch $flag in $type->${methodKey(m)}",
                            )
                            uiCounts[flag] = (uiCounts[flag] ?: 0) + 1
                        }
                        for (flag in matchedLean) {
                            assertTrue(
                                patchFeatureFlagReadToBoolean(mutMethod, flag, false),
                                "Failed to patch $flag in $type->${methodKey(m)}",
                            )
                            leanCounts[flag] = (leanCounts[flag] ?: 0) + 1
                        }
                    }
                }
            }
        }

        for (flag in EXTRA_GLASS_UI_FLAGS) {
            assertTrue((uiCounts[flag] ?: 0) >= 1, "[${apkm.name}] Expected >= 1 read of UI flag $flag, got ${uiCounts[flag]}")
        }
        for (flag in EXTRA_LEAN_HAZE_FLAGS) {
            assertTrue((leanCounts[flag] ?: 0) >= 1, "[${apkm.name}] Expected >= 1 read of lean flag $flag, got ${leanCounts[flag]}")
        }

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
