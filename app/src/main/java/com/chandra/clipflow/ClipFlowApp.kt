package com.chandra.clipflow

import android.app.Application
import com.chandra.clipflow.core.RecorderState
import com.chandra.clipflow.data.DebugBilling
import com.chandra.clipflow.data.EntitlementRepository
import com.chandra.clipflow.data.RecordingsRepository
import com.chandra.clipflow.data.UserRepository
import com.chandra.clipflow.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Hand-rolled DI: a handful of singletons don't justify a framework (and keeps the build KSP-free). */
class AppContainer(app: Application) {
    val settings = SettingsRepository(app)
    val recordings = RecordingsRepository(app)
    val user = UserRepository(app)
    /** Swap [DebugBilling] for a Play Billing implementation before release. */
    val entitlements = EntitlementRepository(app, DebugBilling(app))

    private val _state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    /** Written only by RecorderService; read by everything else. */
    val recorderState: StateFlow<RecorderState> = _state.asStateFlow()
    fun publish(state: RecorderState) { _state.value = state }
}

class ClipFlowApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
