package com.chandra.clipflow.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chandra.clipflow.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val res = stringPreferencesKey("res")
        val fps = stringPreferencesKey("fps")
        val bitrate = intPreferencesKey("bitrate")
        val audio = stringPreferencesKey("audio")
        val countdown = intPreferencesKey("countdown")
        val floating = booleanPreferencesKey("floating")
        val theme = stringPreferencesKey("theme")
        val font = stringPreferencesKey("font")
        val autoStop = intPreferencesKey("autostop")
        val entireScreen = booleanPreferencesKey("entire_screen")
        val faceCam = booleanPreferencesKey("face_cam")
        val watermark = booleanPreferencesKey("watermark")
        val shake = booleanPreferencesKey("shake_stop")
    }

    val config: Flow<RecordingConfig> = context.store.data.map { it.toConfig() }

    suspend fun current(): RecordingConfig = config.first()

    suspend fun update(transform: (RecordingConfig) -> RecordingConfig) {
        context.store.edit { p ->
            val n = transform(p.toConfig())
            p[K.res] = n.resolution.name
            p[K.fps] = n.fps.name
            p[K.bitrate] = n.bitrateMbps
            p[K.audio] = n.audio.name
            p[K.countdown] = n.countdownSeconds
            p[K.floating] = n.floatingControls
            p[K.theme] = n.theme.name
            p[K.font] = n.font.name
            p[K.autoStop] = n.autoStopMinutes
            p[K.entireScreen] = n.entireScreenOnly
            p[K.faceCam] = n.faceCam
            p[K.watermark] = n.watermark
            p[K.shake] = n.shakeToStop
        }
    }

    private fun Preferences.toConfig(): RecordingConfig {
        val d = RecordingConfig()
        return RecordingConfig(
            resolution = enumOr(this[K.res], d.resolution),
            fps = enumOr(this[K.fps], d.fps),
            bitrateMbps = this[K.bitrate] ?: d.bitrateMbps,
            audio = enumOr(this[K.audio], d.audio),
            countdownSeconds = this[K.countdown] ?: d.countdownSeconds,
            floatingControls = this[K.floating] ?: d.floatingControls,
            theme = enumOr(this[K.theme], d.theme),
            font = enumOr(this[K.font], d.font),
            autoStopMinutes = this[K.autoStop] ?: d.autoStopMinutes,
            entireScreenOnly = this[K.entireScreen] ?: d.entireScreenOnly,
            faceCam = this[K.faceCam] ?: d.faceCam,
            watermark = this[K.watermark] ?: d.watermark,
            shakeToStop = this[K.shake] ?: d.shakeToStop,
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
