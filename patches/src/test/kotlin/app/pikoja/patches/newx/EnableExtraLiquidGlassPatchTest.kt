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
        val apkm = File("../apkm/com.twitter.android-12.53.0-prod.01-apkmirror.apkm")
        if (!apkm.isFile) return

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
                for (cd in dex.classes) {
                    val type = cd.type
                    val inScope = listOf(
                        "Lcom/x/android/main/",
                        "Lcom/x/main/",
                        "Lcom/x/android/haze/",
                        "Lcom/x/haze/",
                        "Lcom/x/dm/featureswitches/",
                        "Lcom/x/media/",
                        "Lcom/x/promoted/",
                        "Lcom/x/composer/minimal/",
                        "Lcom/x/postdetail/",
                    ).any { type.startsWith(it) }
                    if (!inScope) continue

                    for (m in cd.methods) {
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
            assertTrue((uiCounts[flag] ?: 0) >= 1, "Expected >= 1 read of UI flag $flag, got ${uiCounts[flag]}")
        }
        for (flag in EXTRA_LEAN_HAZE_FLAGS) {
            assertTrue((leanCounts[flag] ?: 0) >= 1, "Expected >= 1 read of lean flag $flag, got ${leanCounts[flag]}")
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
