package cn.xzh.thermalassistant

import android.app.Application
import cn.xzh.thermalassistant.data.local.DiagnosticSessionRepository
import cn.xzh.thermalassistant.data.local.ThermalAssistantDatabase

class ThermalAssistantApplication : Application() {
    private val database by lazy { ThermalAssistantDatabase.create(this) }

    val diagnosticSessionRepository by lazy {
        DiagnosticSessionRepository(database.diagnosticSessionDao())
    }
}
