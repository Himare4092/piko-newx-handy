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
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11n
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction11x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction22c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HideGrokButtonsPatchTest {
    @Test
    fun `patchMethodToReturnFalse prepends const 0 and return`() {
        val method = ImmutableMethod(
            "Lcom/x/urt/items/post/grok/l0;",
            "c",
            emptyList(),
            "Z",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                2,
                listOf(
                    ImmutableInstruction11n(Opcode.CONST_4, 0, 1),
                    ImmutableInstruction11x(Opcode.RETURN, 0),
                ),
                null,
                null,
            ),
        )
        val mutableClass = MutableClass(
            ImmutableClassDef(
                "Lcom/x/urt/items/post/grok/l0;",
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
        patchMethodToReturnFalse(mutableMethod)

        val insns = mutableMethod.implementation!!.instructions
        assertEquals(Opcode.CONST_4, insns[0].opcode)
        assertEquals(0L, (insns[0] as WideLiteralInstruction).wideLiteral)
        assertEquals(Opcode.RETURN, insns[1].opcode)
    }

    @Test
    fun `patchFeatureFlagReadToFalse overrides move-result after getBoolean`() {
        val getBooleanRef = ImmutableMethodReference(
            "Lcom/x/featureswitches/FeatureSwitchesRepository;",
            "getBoolean",
            listOf("Ljava/lang/String;", "Z"),
            "Z",
        )
        val method = ImmutableMethod(
            "Lcom/x/postdetail/t;",
            "A0",
            emptyList(),
            "V",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                5,
                listOf(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        1,
                        ImmutableStringReference("grok_android_analyze_timelines_enabled"),
                    ),
                    ImmutableInstruction11n(Opcode.CONST_4, 2, 0),
                    ImmutableInstruction35c(Opcode.INVOKE_INTERFACE, 3, 0, 1, 2, 0, 0, getBooleanRef),
                    ImmutableInstruction11x(Opcode.MOVE_RESULT, 3),
                    ImmutableInstruction10x(Opcode.RETURN_VOID),
                ),
                null,
                null,
            ),
        )
        val mutableClass = MutableClass(
            ImmutableClassDef(
                "Lcom/x/postdetail/t;",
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
        assertTrue(patchFeatureFlagReadToFalse(mutableMethod, "grok_android_analyze_timelines_enabled"))

        val insns = mutableMethod.implementation!!.instructions
        assertEquals(Opcode.MOVE_RESULT, insns[3].opcode)
        assertEquals(Opcode.CONST_4, insns[4].opcode)
        assertEquals(3, (insns[4] as OneRegisterInstruction).registerA)
        assertEquals(0L, (insns[4] as WideLiteralInstruction).wideLiteral)
    }

    @Test
    fun `findToStringFieldName and patchConstructorFieldToNull null out grok field`() {
        val classType = "Lcom/x/profile/header/y;"
        val grokFieldRef = ImmutableFieldReference(classType, "a", "Lcom/x/profile/header/q1;")
        val searchFieldRef = ImmutableFieldReference(classType, "b", "Lcom/x/profile/header/q1;")

        val toStringMethod = ImmutableMethod(
            classType,
            "toString",
            emptyList(),
            "Ljava/lang/String;",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                3,
                listOf(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        1,
                        ImmutableStringReference("ProfileCoverTrailingActions(grok="),
                    ),
                    ImmutableInstruction22c(Opcode.IGET_OBJECT, 1, 2, grokFieldRef),
                    ImmutableInstruction11x(Opcode.RETURN_OBJECT, 1),
                ),
                null,
                null,
            ),
        )
        val ctorMethod = ImmutableMethod(
            classType,
            "<init>",
            listOf(
                ImmutableMethodParameter("Lcom/x/profile/header/q1;", null, null),
                ImmutableMethodParameter("Lcom/x/profile/header/q1;", null, null),
            ),
            "V",
            AccessFlags.PUBLIC.value or AccessFlags.CONSTRUCTOR.value,
            null,
            null,
            ImmutableMethodImplementation(
                3,
                listOf(
                    ImmutableInstruction22c(Opcode.IPUT_OBJECT, 1, 0, grokFieldRef),
                    ImmutableInstruction22c(Opcode.IPUT_OBJECT, 2, 0, searchFieldRef),
                    ImmutableInstruction10x(Opcode.RETURN_VOID),
                ),
                null,
                null,
            ),
        )
        val classDef = ImmutableClassDef(
            classType,
            AccessFlags.PUBLIC.value,
            "Ljava/lang/Object;",
            emptyList(),
            null,
            null,
            null,
            listOf(ctorMethod, toStringMethod),
        )

        val fieldName = findToStringFieldName(classDef, "ProfileCoverTrailingActions(grok=")
        assertEquals("a", fieldName)

        val mutableClass = MutableClass(classDef)
        assertEquals(1, patchConstructorFieldToNull(mutableClass, fieldName!!))

        val patchedCtor = mutableClass.methods.first { it.name == "<init>" }
        val insns = patchedCtor.implementation!!.instructions
        assertEquals(Opcode.CONST_4, insns[0].opcode)
        assertEquals(1, (insns[0] as OneRegisterInstruction).registerA)
        assertEquals(0L, (insns[0] as WideLiteralInstruction).wideLiteral)
        assertEquals(Opcode.IPUT_OBJECT, insns[1].opcode)
    }

    @Test
    fun `all four Grok button targets match and patch cleanly on local NewX APKM when present`() {
        val apkmDir = File("../../apkm")
        val apkmFiles = apkmDir.listFiles { f -> f.isFile && f.name.endsWith(".apkm") }
            ?.sortedBy { it.name }
            ?: return // Skip when no local APKM is available (e.g. CI).
        if (apkmFiles.isEmpty()) return

        for (apkmFile in apkmFiles) {
            verifyGrokButtonsOnApkm(apkmFile)
        }
    }

    private fun verifyGrokButtonsOnApkm(apkmFile: File) {
        val baseApkBytes = ZipFile(apkmFile).use { zip ->
            zip.getInputStream(zip.getEntry("base.apk")).readAllBytes()
        }

        var timelineMatches = 0
        var postDetailMatches = 0
        var downloadCtaMatches = 0
        var optionalCtaMatches = 0
        var profileCoverMatches = 0
        var profileMenuMatches = 0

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
                        type.startsWith("Lcom/x/urt/items/post/grok/") -> {
                            for (m in cd.methods) {
                                if (m.returnType != "Z") continue
                                if (methodContainsString(m, "grok_android_download_grok_cta_enabled")) {
                                    val mut = MutableClass(cd).methods.first { methodKey(it) == methodKey(m) }
                                    patchMethodToReturnFalse(mut)
                                    downloadCtaMatches++
                                } else if (
                                    methodContainsString(m, "grok_android_imagine_cta_enabled") ||
                                    methodContainsString(m, "grok_edit_with_grok_button_under_post_focal_enabled") ||
                                    methodContainsString(m, "grok_edit_with_grok_button_under_post_preview_enabled")
                                ) {
                                    val mut = MutableClass(cd).methods.first { methodKey(it) == methodKey(m) }
                                    patchMethodToReturnFalse(mut)
                                    optionalCtaMatches++
                                }
                            }
                        }

                        type.startsWith("Lcom/x/urt/items/post/") || type.startsWith("Lcom/x/ui/common/post/") -> {
                            for (m in cd.methods) {
                                if (m.returnType == "Z" && methodContainsString(m, "grok_android_analyze_timelines_enabled")) {
                                    val mut = MutableClass(cd).methods.first { methodKey(it) == methodKey(m) }
                                    patchMethodToReturnFalse(mut)
                                    timelineMatches++
                                }
                            }
                        }

                        type.startsWith("Lcom/x/postdetail/") -> {
                            for (m in cd.methods) {
                                if (m.returnType == "V" && methodContainsString(m, "grok_android_analyze_timelines_enabled")) {
                                    val mut = MutableClass(cd).methods.first { methodKey(it) == methodKey(m) }
                                    assertTrue(patchFeatureFlagReadToFalse(mut, "grok_android_analyze_timelines_enabled"))
                                    postDetailMatches++
                                }
                            }
                        }

                        type.startsWith("Lcom/x/profile/header/") -> {
                            val coverFields = findToStringFieldNames(cd, "ProfileCoverTrailingActions(", listOf("grok", "grokBotOffer"))
                            if (coverFields.isNotEmpty()) {
                                val mutClass = MutableClass(cd)
                                for (field in coverFields) {
                                    assertTrue(patchConstructorFieldToNull(mutClass, field) > 0)
                                }
                                profileCoverMatches++
                            }
                            val menuFields = findToStringFieldNames(cd, "ProfileMenuItems(", listOf("askGrokItem", "grokBotOfferItem"))
                            if (menuFields.isNotEmpty()) {
                                val mutClass = MutableClass(cd)
                                for (field in menuFields) {
                                    assertTrue(patchConstructorFieldToNull(mutClass, field) > 0)
                                }
                                profileMenuMatches++
                            }
                        }
                    }
                }
            }
        }

        assertEquals(1, timelineMatches, "Expected 1 timeline Grok button target")
        assertEquals(1, postDetailMatches, "Expected 1 post detail Grok button target")
        assertEquals(1, downloadCtaMatches, "Expected 1 Try Grok CTA target")
        assertTrue(optionalCtaMatches >= 1, "Expected optional post Grok CTA targets")
        assertEquals(1, profileCoverMatches, "Expected 1 ProfileCoverTrailingActions Grok target")
        assertEquals(1, profileMenuMatches, "Expected 1 ProfileMenuItems Ask Grok target")
    }
}
