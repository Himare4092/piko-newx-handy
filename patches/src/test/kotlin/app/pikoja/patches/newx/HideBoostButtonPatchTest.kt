package app.pikoja.patches.newx

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11n
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HideBoostButtonPatchTest {
    @Test
    fun `quick promote eligibility helper is matched and patched to return false`() {
        val method = ImmutableMethod(
            "Lcom/x/urt/items/post/k6;",
            "T",
            listOf(ImmutableMethodParameter("Lcom/x/models/s1;", null, null)),
            "Z",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                3,
                listOf(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        0,
                        ImmutableStringReference("x_lite_quick_promote_enabled"),
                    ),
                    ImmutableInstruction11n(Opcode.CONST_4, 0, 1),
                    ImmutableInstruction11x(Opcode.RETURN, 0),
                ),
                null,
                null,
            ),
        )
        val mutableClass = MutableClass(
            ImmutableClassDef(
                "Lcom/x/urt/items/post/k6;",
                AccessFlags.PUBLIC.value,
                "Ljava/lang/Object;",
                emptyList(),
                null,
                null,
                null,
                listOf(method),
            ),
        )

        val target = mutableClass.methods.first()
        assertTrue(methodContainsString(target, "x_lite_quick_promote_enabled"))

        patchMethodToReturnFalse(target)
        val insns = target.implementation!!.instructions
        assertEquals(Opcode.CONST_4, insns[0].opcode)
        assertEquals(0L, (insns[0] as WideLiteralInstruction).wideLiteral)
        assertEquals(Opcode.RETURN, insns[1].opcode)
    }

    @Test
    fun `Boost button eligibility target matches uniquely and patches cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFiles = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }
            ?.sortedBy { it.name }
            ?: return // Skip when no local APKM is available (e.g. CI).
        if (apkmFiles.isEmpty()) return

        for (apkmFile in apkmFiles) {
            verifyBoostButtonOnApkm(apkmFile)
        }
    }

    private fun verifyBoostButtonOnApkm(apkmFile: File) {
        val baseApkBytes = ZipFile(apkmFile).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        var matches = 0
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
                    if (!type.startsWith("Lcom/x/urt/items/post/") || type.startsWith("Lcom/x/urt/items/post/options/")) {
                        continue
                    }
                    for (m in cd.methods) {
                        if (m.returnType == "Z" && methodContainsString(m, "x_lite_quick_promote_enabled")) {
                            val mut = MutableClass(cd).methods.first { methodKey(it) == methodKey(m) }
                            patchMethodToReturnFalse(mut)
                            val insns = mut.implementation!!.instructions
                            assertEquals(Opcode.CONST_4, insns[0].opcode)
                            assertEquals(0L, (insns[0] as WideLiteralInstruction).wideLiteral)
                            assertEquals(Opcode.RETURN, insns[1].opcode)
                            matches++
                        }
                    }
                }
            }
        }

        assertEquals(1, matches, "Expected exactly 1 Boost button eligibility method in local NewX APKM")
    }
}
