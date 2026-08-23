package cn.xzh.thermalassistant

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.xzh.thermalassistant.content.ContentBundle
import cn.xzh.thermalassistant.content.ContentModel
import cn.xzh.thermalassistant.content.KnowledgeCard
import cn.xzh.thermalassistant.content.KnowledgeSection
import cn.xzh.thermalassistant.content.SourceMetadata
import cn.xzh.thermalassistant.content.UpdateManifest
import cn.xzh.thermalassistant.content.UpdatePackageVerifier
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnostic
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContentUpdateIntegrationTest {
    @Test
    fun localSignedSourceSwitchesAtomicallyAndFailureKeepsContentAndUserRecords() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ThermalAssistantApplication>()
        app.contentInitialization.first { it != ContentInitialization.LOADING }
        val input = TransmitterDiagnosticInput(0.0, 100.0, 12.0, 50.0)
        app.diagnosticSessionRepository.save(input, TransmitterDiagnostic.evaluate(input), 12345L)
        val historyBefore = app.diagnosticSessionRepository.observeAll().first().size

        val keyPair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val bundle = bundle("local-signed-test")
        val payload = ContentModel.encodeBundle(bundle).encodeToByteArray()
        val unsigned = UpdateManifest(
            packageVersion = bundle.version,
            schemaVersion = 1,
            minAppVersionCode = 1,
            createdAt = "2026-08-24T00:00:00Z",
            payloadBytes = payload.size.toLong(),
            payloadSha256 = UpdatePackageVerifier.sha256(payload),
            signatureBase64 = "",
        )
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(keyPair.private)
            update(UpdatePackageVerifier.canonicalSigningBytes(unsigned))
            Base64.getEncoder().encodeToString(sign())
        }
        val validManifest = ContentModel.encodeManifest(unsigned.copy(signatureBase64 = signature)).encodeToByteArray()
        val publicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)

        val success = ContentUpdateManager(app.contentRepository, FakeSource(validManifest, payload), publicKey, 1)
        success.checkNow()
        assertEquals(ContentUpdateStatus.Success(bundle.version), success.status.value)
        assertEquals(bundle.version, app.contentRepository.state()?.activeVersion)

        val brokenManifest = ContentModel.encodeManifest(
            unsigned.copy(payloadSha256 = "0".repeat(64), signatureBase64 = signature),
        ).encodeToByteArray()
        val failed = ContentUpdateManager(app.contentRepository, FakeSource(brokenManifest, payload), publicKey, 1)
        failed.checkNow()
        assertTrue(failed.status.value is ContentUpdateStatus.Failure)
        assertEquals(bundle.version, app.contentRepository.state()?.activeVersion)
        assertEquals(historyBefore, app.diagnosticSessionRepository.observeAll().first().size)
        assertTrue(app.contentRepository.rollback())
        Unit
    }

    private fun bundle(version: String) = ContentBundle(
        schemaVersion = 1,
        version = version,
        releasedAt = "2026-08-24",
        cards = listOf(
            KnowledgeCard(
                id = "card.local-test",
                category = "测试",
                title = "本地签名更新",
                summary = "只用于集成测试",
                sections = listOf(KnowledgeSection("说明", "验证事务切换与回退")),
                keywords = listOf("local-update"),
                source = SourceMetadata("测试资料", "1", "热控助手测试", reviewedAt = "2026-08-24"),
            ),
        ),
    )

    private class FakeSource(private val manifest: ByteArray, private val payload: ByteArray) : ContentUpdateSource {
        override suspend fun manifest(): ByteArray = manifest
        override suspend fun payload(maximumBytes: Long): ByteArray = payload
    }
}
