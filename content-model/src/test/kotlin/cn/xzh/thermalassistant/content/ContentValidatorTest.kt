package cn.xzh.thermalassistant.content

import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ContentValidatorTest {
    private val source = SourceMetadata("标准", "2026", "发布机构", reviewedAt = "2026-08-23")

    @Test
    fun validBundlePasses() {
        assertTrue(ContentValidator.validate(bundle()).isValid)
    }

    @Test
    fun bundledContentParsesAndHasSevenValidCards() {
        val bytes = requireNotNull(javaClass.getResourceAsStream("/content/builtin-v1.json")).readAllBytes()
        val bundled = ContentModel.json.decodeFromString<ContentBundle>(bytes.decodeToString())
        assertEquals(ContentModel.BUILTIN_VERSION, bundled.version)
        assertEquals(7, bundled.cards.size)
        assertTrue(ContentValidator.validate(bundled).isValid)
    }

    @Test
    fun duplicateOrphanMissingSourceAndDangerousActionFail() {
        val invalid = bundle().copy(
            cards = listOf(
                card().copy(relatedIds = listOf("missing")),
                card().copy(source = source.copy(title = "")),
            ),
            ruleTexts = listOf(RuleText("rule.one", "TEXT", "现场强制信号", "注意", source)),
        )
        val codes = ContentValidator.validate(invalid).issues.map { it.code }
        assertTrue("id.duplicate" in codes)
        assertTrue("reference.orphan" in codes)
        assertTrue("field.missing" in codes)
        assertTrue("action.dangerous" in codes)
    }

    @Test
    fun signedPackageAcceptsOnlyUntamperedCompatiblePayload() {
        val keyPair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val payload = ContentModel.json.encodeToString(ContentBundle.serializer(), bundle()).encodeToByteArray()
        val unsigned = UpdateManifest(
            packageVersion = "test-1",
            schemaVersion = 1,
            minAppVersionCode = 1,
            createdAt = "2026-08-23T00:00:00Z",
            payloadBytes = payload.size.toLong(),
            payloadSha256 = UpdatePackageVerifier.sha256(payload),
            signatureBase64 = "",
        )
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(keyPair.private)
            update(UpdatePackageVerifier.canonicalSigningBytes(unsigned))
            Base64.getEncoder().encodeToString(sign())
        }
        val manifest = unsigned.copy(signatureBase64 = signature)
        val publicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)

        assertIs<UpdateVerification.Valid>(UpdatePackageVerifier.verify(payload, manifest, publicKey, 1))
        val tampered = payload.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() }
        val failure = assertIs<UpdateVerification.Invalid>(UpdatePackageVerifier.verify(tampered, manifest, publicKey, 1))
        assertEquals(UpdateFailure.HASH_MISMATCH, failure.reason)
        assertFalse(UpdatePackageVerifier.verify(payload, manifest.copy(minAppVersionCode = 2), publicKey, 1) is UpdateVerification.Valid)
    }

    @Test
    fun updateFailureInjectionsReturnTypedReasons() {
        val keyPair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val publicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        val payload = ContentModel.encodeBundle(bundle()).encodeToByteArray()
        val unsigned = UpdateManifest(
            packageVersion = "test-1",
            schemaVersion = 1,
            minAppVersionCode = 1,
            createdAt = "2026-08-23T00:00:00Z",
            payloadBytes = payload.size.toLong(),
            payloadSha256 = UpdatePackageVerifier.sha256(payload),
            signatureBase64 = "",
        )
        val valid = sign(unsigned, keyPair.private)
        fun reason(manifest: UpdateManifest = valid, bytes: ByteArray = payload, app: Int = 1, max: Long = UpdatePackageVerifier.MAX_PACKAGE_BYTES) =
            assertIs<UpdateVerification.Invalid>(UpdatePackageVerifier.verify(bytes, manifest, publicKey, app, max)).reason

        assertEquals(UpdateFailure.PACKAGE_TOO_LARGE, reason(max = 1))
        assertEquals(UpdateFailure.SIZE_MISMATCH, reason(manifest = valid.copy(payloadBytes = valid.payloadBytes + 1)))
        assertEquals(UpdateFailure.SIGNATURE_INVALID, reason(manifest = valid.copy(signatureBase64 = "AA==")))
        assertEquals(UpdateFailure.SCHEMA_INCOMPATIBLE, reason(manifest = valid.copy(schemaVersion = 2)))
        assertEquals(UpdateFailure.APP_INCOMPATIBLE, reason(manifest = valid.copy(minAppVersionCode = 2), app = 1))

        val invalidPayload = ContentModel.encodeBundle(bundle().copy(cards = listOf(card().copy(relatedIds = listOf("missing"))))).encodeToByteArray()
        val invalidUnsigned = unsigned.copy(
            payloadBytes = invalidPayload.size.toLong(),
            payloadSha256 = UpdatePackageVerifier.sha256(invalidPayload),
        )
        assertEquals(UpdateFailure.CONTENT_INVALID, reason(sign(invalidUnsigned, keyPair.private), invalidPayload))
    }

    @Test
    fun canonicalSigningBytesAreStableAndExcludeSignature() {
        val manifest = UpdateManifest(1, "v2", 1, 3, "2026-08-23T00:00:00Z", 12, "ABCDEF", "signature")
        assertEquals(
            "manifestVersion=1\npackageVersion=v2\nschemaVersion=1\nminAppVersionCode=3\ncreatedAt=2026-08-23T00:00:00Z\npayloadBytes=12\npayloadSha256=abcdef\n",
            UpdatePackageVerifier.canonicalSigningBytes(manifest).decodeToString(),
        )
    }

    private fun sign(unsigned: UpdateManifest, privateKey: java.security.PrivateKey): UpdateManifest {
        val value = Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(UpdatePackageVerifier.canonicalSigningBytes(unsigned))
            Base64.getEncoder().encodeToString(sign())
        }
        return unsigned.copy(signatureBase64 = value)
    }

    private fun bundle() = ContentBundle(1, "test-1", "2026-08-23", listOf(card()))
    private fun card() = KnowledgeCard(
        id = "card.rtd",
        category = "温度",
        title = "热电阻",
        summary = "基础知识",
        sections = listOf(KnowledgeSection("原理", "电阻随温度变化")),
        keywords = listOf("Pt100"),
        source = source,
    )
}
