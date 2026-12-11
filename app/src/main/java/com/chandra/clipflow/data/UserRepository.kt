package com.chandra.clipflow.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chandra.clipflow.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userStore by preferencesDataStore("user")

/**
 * Small pieces of per-user state that are not recording settings:
 * favorites (MediaStore ids), first-run flag, and custom profiles.
 * Kept apart from [SettingsRepository] so "settings" stays a clean, exportable unit.
 */
class UserRepository(private val context: Context) {
    private val favKey = stringSetPreferencesKey("favorites")
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val profilesKey = stringPreferencesKey("profiles")
    private val introKey = booleanPreferencesKey("consent_intro_seen")

    val favorites: Flow<Set<Long>> = context.userStore.data.map { p ->
        p[favKey].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    suspend fun toggleFavorite(id: Long) {
        context.userStore.edit { p ->
            val cur = p[favKey].orEmpty().toMutableSet()
            if (!cur.add(id.toString())) cur.remove(id.toString())
            p[favKey] = cur
        }
    }

    val onboarded: Flow<Boolean> = context.userStore.data.map { it[onboardedKey] ?: false }
    suspend fun completeOnboarding() { context.userStore.edit { it[onboardedKey] = true } }

    /** Whether the friendly "Ready to record?" sheet has been shown (it appears only until first use). */
    val consentIntroSeen: Flow<Boolean> = context.userStore.data.map { it[introKey] ?: false }
    suspend fun markConsentIntroSeen() { context.userStore.edit { it[introKey] = true } }

    /** Custom profiles, stored as one line per profile: `name|RES|FPS|bitrate|AUDIO`. */
    val profiles: Flow<List<Profile>> = context.userStore.data.map { p ->
        p[profilesKey].orEmpty().lines().mapNotNull(::decode)
    }

    suspend fun saveProfile(profile: Profile) {
        context.userStore.edit { p ->
            val kept = p[profilesKey].orEmpty().lines().filter { it.isNotBlank() && decode(it)?.name != profile.name }
            p[profilesKey] = (kept + encode(profile)).joinToString("\n")
        }
    }

    suspend fun deleteProfile(name: String) {
        context.userStore.edit { p ->
            p[profilesKey] = p[profilesKey].orEmpty().lines().filter { it.isNotBlank() && decode(it)?.name != name }.joinToString("\n")
        }
    }

    private fun encode(p: Profile) = listOf(
        p.name.replace("|", " ").replace("\n", " "), p.resolution.name, p.fps.name, p.bitrateMbps, p.audio.name,
    ).joinToString("|")

    private fun decode(line: String): Profile? {
        val f = line.split("|")
        if (f.size != 5 || f[0].isBlank()) return null
        val d = RecordingConfig()
        return Profile(f[0], enumOr(f[1], d.resolution), enumOr(f[2], d.fps), f[3].toIntOrNull() ?: d.bitrateMbps, enumOr(f[4], d.audio))
    }
}
