package cn.xzh.thermalassistant

import android.app.Application
import cn.xzh.thermalassistant.content.ContentBundle
import cn.xzh.thermalassistant.content.ContentModel
import cn.xzh.thermalassistant.data.local.ContentRepository
import cn.xzh.thermalassistant.data.local.DiagnosticSessionRepository
import cn.xzh.thermalassistant.data.local.ThermalAssistantDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ContentInitialization { LOADING, READY, FALLBACK_FAILED }

class ThermalAssistantApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val database by lazy { ThermalAssistantDatabase.create(this) }

    val diagnosticSessionRepository by lazy {
        DiagnosticSessionRepository(database.diagnosticSessionDao())
    }

    val contentRepository by lazy { ContentRepository(database.contentDao()) }
    val userShortcutDao by lazy { database.userShortcutDao() }
    val appSettingsRepository by lazy { AppSettingsRepository(this) }
    val diagnosticDraftRepository by lazy { DiagnosticDraftRepository(this) }
    val contentUpdateManager by lazy {
        ContentUpdateManager(
            repository = contentRepository,
            source = ContentUpdateConfiguration.FIXED_BASE_URL?.let { HttpContentUpdateSource(this, it) },
            publicKey = ContentUpdateConfiguration.PINNED_EC_PUBLIC_KEY_DER_BASE64,
            appVersionCode = 1,
        )
    }

    private val _contentInitialization = MutableStateFlow(ContentInitialization.LOADING)
    val contentInitialization = _contentInitialization.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            _contentInitialization.value = runCatching {
                val payload = assets.open("content/builtin-v1.json").bufferedReader().use { it.readText() }
                val bundle: ContentBundle = ContentModel.decodeBundle(payload)
                val current = contentRepository.state()
                val activeLooksUsable = current != null && contentRepository.activeCardCount() > 0
                if (!activeLooksUsable) contentRepository.importAndActivate(bundle, source = "BUILTIN")
                ContentInitialization.READY
            }.getOrElse { ContentInitialization.FALLBACK_FAILED }
        }
    }
}
