package cn.xzh.thermalassistant

import android.content.Context
import cn.xzh.thermalassistant.content.ContentModel
import cn.xzh.thermalassistant.content.UpdateFailure
import cn.xzh.thermalassistant.content.UpdatePackageVerifier
import cn.xzh.thermalassistant.content.UpdateVerification
import cn.xzh.thermalassistant.data.local.ContentRepository
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

object ContentUpdateConfiguration {
    // 正式服务部署前保持 null；地址只能由新 APK 修改，资料包不能改写它。
    val FIXED_BASE_URL: String? = null
    const val PINNED_EC_PUBLIC_KEY_DER_BASE64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE/iULUBCuCS5btvGX+CQwQXjAw92zeTc5MxGvf4ClTthDn1j4FLX8vau4CgxhWiqE1gOwrfokYzE6TYvXaOfqHw=="
}

interface ContentUpdateSource {
    suspend fun manifest(): ByteArray
    suspend fun payload(maximumBytes: Long): ByteArray
}

class HttpContentUpdateSource(private val context: Context, private val baseUrl: String) : ContentUpdateSource {
    override suspend fun manifest(): ByteArray = download("manifest.json", 64L * 1024L)
    override suspend fun payload(maximumBytes: Long): ByteArray = download("content.json", maximumBytes)

    private suspend fun download(name: String, maximumBytes: Long): ByteArray = withContext(Dispatchers.IO) {
        val temporary = File.createTempFile("content-update-", ".tmp", context.cacheDir)
        try {
            val connection = (URL("${baseUrl.trimEnd('/')}/$name").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                requestMethod = "GET"
                useCaches = false
            }
            try {
                if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                val declared = connection.contentLengthLong
                if (declared > maximumBytes) throw PackageSizeException()
                connection.inputStream.use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > maximumBytes) throw PackageSizeException()
                            output.write(buffer, 0, count)
                        }
                    }
                }
                temporary.readBytes()
            } finally {
                connection.disconnect()
            }
        } finally {
            temporary.delete()
        }
    }
}

private class PackageSizeException : IOException("package too large")

sealed interface ContentUpdateStatus {
    data object Idle : ContentUpdateStatus
    data object Checking : ContentUpdateStatus
    data class Success(val version: String) : ContentUpdateStatus
    data class Failure(val message: String) : ContentUpdateStatus
}

class ContentUpdateManager(
    private val repository: ContentRepository,
    private val source: ContentUpdateSource?,
    private val publicKey: String,
    private val appVersionCode: Int,
) {
    private val _status = MutableStateFlow<ContentUpdateStatus>(ContentUpdateStatus.Idle)
    val status = _status.asStateFlow()

    suspend fun checkNow() {
        if (source == null) {
            _status.value = ContentUpdateStatus.Failure("资料更新服务尚未配置；旧资料和用户记录保持不变。")
            return
        }
        _status.value = ContentUpdateStatus.Checking
        try {
            val manifestBytes = source.manifest()
            val manifest = runCatching { ContentModel.decodeManifest(manifestBytes.decodeToString()) }
                .getOrElse {
                    _status.value = ContentUpdateStatus.Failure("更新清单格式无效；继续使用旧资料。")
                    return
                }
            val payload = source.payload(UpdatePackageVerifier.MAX_PACKAGE_BYTES)
            when (val verification = UpdatePackageVerifier.verify(payload, manifest, publicKey, appVersionCode)) {
                is UpdateVerification.Valid -> {
                    repository.importAndActivate(verification.bundle, "SIGNED_UPDATE")
                    _status.value = ContentUpdateStatus.Success(verification.bundle.version)
                }
                is UpdateVerification.Invalid -> _status.value = ContentUpdateStatus.Failure(verification.message())
            }
        } catch (error: CancellationException) {
            _status.value = ContentUpdateStatus.Failure("更新已中断；继续使用旧资料。")
            throw error
        } catch (_: SocketTimeoutException) {
            _status.value = ContentUpdateStatus.Failure("更新超时；继续使用旧资料。")
        } catch (_: InterruptedIOException) {
            _status.value = ContentUpdateStatus.Failure("更新已中断；继续使用旧资料。")
        } catch (_: PackageSizeException) {
            _status.value = ContentUpdateStatus.Failure("资料包超过 5 MiB 限制；继续使用旧资料。")
        } catch (_: IOException) {
            _status.value = ContentUpdateStatus.Failure("当前离线或更新服务不可用；继续使用旧资料。")
        } catch (_: Exception) {
            _status.value = ContentUpdateStatus.Failure("资料切换失败；继续使用旧资料和用户记录。")
        }
    }

    private fun UpdateVerification.Invalid.message(): String = when (reason) {
        UpdateFailure.PACKAGE_TOO_LARGE -> "资料包过大；继续使用旧资料。"
        UpdateFailure.SIZE_MISMATCH -> "资料包大小不符；继续使用旧资料。"
        UpdateFailure.HASH_MISMATCH -> "资料包哈希校验失败；继续使用旧资料。"
        UpdateFailure.SIGNATURE_INVALID -> "资料包签名校验失败；继续使用旧资料。"
        UpdateFailure.SCHEMA_INCOMPATIBLE -> "资料格式与本应用不兼容；继续使用旧资料。"
        UpdateFailure.APP_INCOMPATIBLE -> "资料要求更高版本应用；继续使用旧资料。"
        UpdateFailure.CONTENT_INVALID -> "资料引用或内容校验失败；继续使用旧资料。"
    }
}
