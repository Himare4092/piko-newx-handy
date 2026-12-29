package app.pikoja.patches.newx

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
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

class ForceBottomNavBarPatchTest {
    @Test
    fun `patchLargeScreenLocalReadToFalse and patchSidebarsLayoutCallToFalse override move-result registers`() {
        val localField = ImmutableFieldReference(
            "Lcom/x/compose/core/o1;",
            "a",
            "Landroidx/compose/runtime/j0;",
        )
        val consumeRef = ImmutableMethodReference(
            "Landroidx/compose/runtime/r0;",
            "m",
            listOf("Landroidx/compose/runtime/k2;"),
            "Ljava/lang/Object;",
        )
        val boolValRef = ImmutableMethodReference(
            "Ljava/lang/Boolean;",
            "booleanValue",
            emptyList(),
            "Z",
        )
        val sidebarsRef = ImmutableMethodReference(
            "Lcom/x/android/firebase/r;",
            "w",
            listOf("Lcom/x/main/api/landing/x0;", "Landroidx/compose/runtime/Composer;"),
            "Z",
        )
        val method = ImmutableMethod(
            "Lcom/x/main/e0;",
            "g",
            emptyList(),
            "V",
            AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                28,
                listOf(
                    ImmutableInstruction21c(Opcode.SGET_OBJECT, 8, localField),
                    ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL, 2, 1, 8, 0, 0, 0, consumeRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT_OBJECT, 8),
                    ImmutableInstruction21c(Opcode.CHECK_CAST, 8, ImmutableTypeReference("Ljava/lang/Boolean;")),
                    ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL, 1, 8, 0, 0, 0, 0, boolValRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 8),
                    ImmutableInstruction35c(Opcode.INVOKE_STATIC, 2, 2, 1, 0, 0, 0, sidebarsRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 27),
                    ImmutableInstruction10x(Opcode.RETURN_VOID),
                ),
                null,
                null,
            ),
        )
        val mc = MutableClass(
            ImmutableClassDef(
                "Lcom/x/main/e0;",
                AccessFlags.PUBLIC.value,
                "Ljava/lang/Object;",
                emptyList(),
                null,
                null,
                null,
                listOf(method),
            ),
        )
        val mutMethod = mc.methods.first()
        assertEquals(1, patchLargeScreenLocalReadToFalse(mutMethod, localField))
        assertEquals(1, patchSidebarsLayoutCallToFalse(mutMethod))

        val insns = mutMethod.implementation!!.instructions
        // After move-result v8 -> const/4 v8, 0
        assertEquals(Opcode.CONST_4, insns[6].opcode)
        assertEquals(8, (insns[6] as OneRegisterInstruction).registerA)
        assertEquals(0L, (insns[6] as WideLiteralInstruction).wideLiteral)
        // After move-result v27 -> const/16 v27, 0 (register > 15)
        assertEquals(Opcode.CONST_16, insns[9].opcode)
        assertEquals(27, (insns[9] as OneRegisterInstruction).registerA)
        assertEquals(0L, (insns[9] as WideLiteralInstruction).wideLiteral)
    }

    @Test
    fun `tablet bottom nav bar targets match, patch, and serialize cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFiles = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }
            ?.sortedBy { it.name }
            ?: return // Skip when no local APKM is available (e.g. CI).
        if (apkmFiles.isEmpty()) return

        for (apkmFile in apkmFiles) {
            verifyTabletBottomNavOnApkm(apkmFile)
        }
    }

    private fun verifyTabletBottomNavOnApkm(apkmFile: File) {
        val baseApkBytes = ZipFile(apkmFile).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        val allClasses = mutableListOf<com.android.tools.smali.dexlib2.iface.ClassDef>()
        ZipInputStream(ByteArrayInputStream(baseApkBytes)).use { apk ->
            while (true) {
                val entry = apk.nextEntry ?: break
                if (!entry.name.matches(Regex("""classes\d*\.dex"""))) continue
                val dex = DexBackedDexFile.fromInputStream(
                    Opcodes.getDefault(),
                    ByteArrayInputStream(apk.readAllBytes()),
                )
                for (cd in dex.classes) {
                    if (cd.type.startsWith("Lcom/x/main/") || cd.type.startsWith("Lcom/x/ui/common/glass/")) {
                        allClasses.add(cd)
                    }
                }
            }
        }

        var shellClass: com.android.tools.smali.dexlib2.iface.ClassDef? = null
        var shellKey: String? = null
        var callerKey: String? = null
        var localField: com.android.tools.smali.dexlib2.iface.reference.FieldReference? = null

        for (cd in allClasses) {
            if (!cd.type.startsWith("Lcom/x/main/")) continue
            for (m in cd.methods) {
                if (!isMainBottomBarShellMethod(m)) continue
                val field = findLargeScreenLocalField(m) ?: continue
                val caller = cd.methods.firstOrNull { candidate ->
                    candidate != m && callsMethod(candidate, cd.type, m) && readsField(candidate, field)
                } ?: continue
                shellClass = cd
                shellKey = methodKey(m)
                callerKey = methodKey(caller)
                localField = field
                break
            }
            if (shellClass != null) break
        }

        assertNotNull(shellClass, "Expected to find MainLanding bottom bar shell class in local NewX APKM")
        assertNotNull(localField)

        val mutShellClass = MutableClass(shellClass)
        val mutShellMethod = mutShellClass.methods.first { methodKey(it) == shellKey }
        val mutCallerMethod = mutShellClass.methods.first { methodKey(it) == callerKey }

        assertEquals(1, patchLargeScreenLocalReadToFalse(mutShellMethod, localField))
        assertEquals(1, patchLargeScreenLocalReadToFalse(mutCallerMethod, localField))
        assertEquals(1, patchSidebarsLayoutCallToFalse(mutCallerMethod))

        val patchedClasses = mutableListOf(mutShellClass)
        var glassFloatingPatched = 0
        for (cd in allClasses) {
            if (!cd.type.startsWith("Lcom/x/ui/common/glass/")) continue
            for (m in cd.methods) {
                if (m.parameterTypes == listOf("Landroidx/compose/runtime/Composer;") &&
                    m.returnType == "Z" &&
                    readsField(m, localField)
                ) {
                    val mc = MutableClass(cd)
                    val mutMethod = mc.methods.first { methodKey(it) == methodKey(m) }
                    glassFloatingPatched += patchLargeScreenLocalReadToFalse(mutMethod, localField)
                    patchedClasses.add(mc)
                }
            }
        }
        assertTrue(glassFloatingPatched >= 1, "Expected >= 1 glass floating check patched on local NewX APKM")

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
