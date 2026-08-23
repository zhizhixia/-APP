package cn.xzh.thermalassistant.content

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import kotlinx.serialization.Serializable

@Serializable
data class UpdateManifest(
    val manifestVersion: Int = 1,
    val packageVersion: String,
    val schemaVersion: Int,
    val minAppVersionCode: Int,
    val createdAt: String,
    val payloadBytes: Long,
    val payloadSha256: String,
    val signatureBase64: String,
)

enum class UpdateFailure {
    PACKAGE_TOO_LARGE,
    SIZE_MISMATCH,
    HASH_MISMATCH,
    SIGNATURE_INVALID,
    SCHEMA_INCOMPATIBLE,
    APP_INCOMPATIBLE,
    CONTENT_INVALID,
}

sealed interface UpdateVerification {
    data class Valid(val bundle: ContentBundle) : UpdateVerification
    data class Invalid(val reason: UpdateFailure, val detail: String) : UpdateVerification
}

object UpdatePackageVerifier {
    const val MAX_PACKAGE_BYTES = 5L * 1024L * 1024L

    fun canonicalSigningBytes(manifest: UpdateManifest): ByteArray = buildString {
        append("manifestVersion=").append(manifest.manifestVersion).append('\n')
        append("packageVersion=").append(manifest.packageVersion).append('\n')
        append("schemaVersion=").append(manifest.schemaVersion).append('\n')
        append("minAppVersionCode=").append(manifest.minAppVersionCode).append('\n')
        append("createdAt=").append(manifest.createdAt).append('\n')
        append("payloadBytes=").append(manifest.payloadBytes).append('\n')
        append("payloadSha256=").append(manifest.payloadSha256.lowercase()).append('\n')
    }.toByteArray(Charsets.UTF_8)

    fun verify(
        payload: ByteArray,
        manifest: UpdateManifest,
        publicKeyDerBase64: String,
        appVersionCode: Int,
        maximumBytes: Long = MAX_PACKAGE_BYTES,
    ): UpdateVerification {
        if (payload.size.toLong() > maximumBytes) return invalid(UpdateFailure.PACKAGE_TOO_LARGE, "资料包超过大小限制")
        if (payload.size.toLong() != manifest.payloadBytes) return invalid(UpdateFailure.SIZE_MISMATCH, "资料包大小与清单不一致")
        val actualHash = MessageDigest.getInstance("SHA-256").digest(payload).toHex()
        if (!actualHash.equals(manifest.payloadSha256, ignoreCase = true)) return invalid(UpdateFailure.HASH_MISMATCH, "资料包哈希不匹配")
        if (manifest.schemaVersion != ContentModel.SCHEMA_VERSION) return invalid(UpdateFailure.SCHEMA_INCOMPATIBLE, "资料 Schema 不兼容")
        if (appVersionCode < manifest.minAppVersionCode) return invalid(UpdateFailure.APP_INCOMPATIBLE, "应用版本过低")
        if (!signatureValid(manifest, publicKeyDerBase64)) return invalid(UpdateFailure.SIGNATURE_INVALID, "资料包签名无效")
        val bundle = runCatching { ContentModel.json.decodeFromString<ContentBundle>(payload.decodeToString()) }
            .getOrElse { return invalid(UpdateFailure.CONTENT_INVALID, "资料 JSON 无法解析：${it.message}") }
        if (bundle.version != manifest.packageVersion || bundle.schemaVersion != manifest.schemaVersion) {
            return invalid(UpdateFailure.CONTENT_INVALID, "资料正文与清单版本不一致")
        }
        val validation = ContentValidator.validate(bundle)
        if (!validation.isValid) return invalid(UpdateFailure.CONTENT_INVALID, validation.issues.joinToString { it.code })
        return UpdateVerification.Valid(bundle)
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun signatureValid(manifest: UpdateManifest, publicKeyDerBase64: String): Boolean = runCatching {
        val publicKey = KeyFactory.getInstance("EC").generatePublic(
            X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyDerBase64)),
        )
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey)
            update(canonicalSigningBytes(manifest))
            verify(Base64.getDecoder().decode(manifest.signatureBase64))
        }
    }.getOrDefault(false)

    private fun invalid(reason: UpdateFailure, detail: String) = UpdateVerification.Invalid(reason, detail)
    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
