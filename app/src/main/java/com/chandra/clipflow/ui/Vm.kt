package com.chandra.clipflow.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chandra.clipflow.AppContainer
import com.chandra.clipflow.core.*
import com.chandra.clipflow.data.BillingResult
import com.chandra.clipflow.data.Recording
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * App-wide state: recorder state, the user's plan, settings (already clamped to the plan),
 * profiles, onboarding and billing actions. Screens never touch repositories directly.
 */
class AppViewModel(private val c: AppContainer) : ViewModel() {
    val state: StateFlow<RecorderState> = c.recorderState

    val plan: StateFlow<Plan> = c.entitlements.plan.stateIn(viewModelScope, SharingStarted.Eagerly, Plan.FREE)

    /** Settings as the UI should see them: never above what [plan] allows. */
    val config: StateFlow<RecordingConfig> = combine(c.settings.config, plan) { cfg, p -> cfg.clampTo(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RecordingConfig())

    val customProfiles: StateFlow<List<Profile>> =
        c.user.profiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** null while loading, so the root can avoid flashing onboarding at returning users. */
    val onboarded: StateFlow<Boolean?> =
        c.user.onboarded.map<Boolean, Boolean?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val products get() = c.entitlements.products
    val isDebugBuild get() = c.entitlements.isDebugBuild

    fun update(t: (RecordingConfig) -> RecordingConfig) { viewModelScope.launch { c.settings.update(t) } }

    fun applyProfile(p: Profile) = update { it.copy(resolution = p.resolution, fps = p.fps, bitrateMbps = p.bitrateMbps, audio = p.audio) }

    /** Premium only; callers gate with [Plan.canSaveProfiles]. */
    fun saveProfile(name: String) {
        val cfg = config.value
        viewModelScope.launch { c.user.saveProfile(Profile(name.trim().take(24), cfg.resolution, cfg.fps, cfg.bitrateMbps, cfg.audio)) }
    }
    fun deleteProfile(name: String) { viewModelScope.launch { c.user.deleteProfile(name) } }

    val tipsDismissed: StateFlow<Boolean> = c.user.tipsDismissed.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    /** The recording that was just saved (for the one-tap share card). */
    val lastSaved: StateFlow<android.net.Uri?> = c.lastSaved
    fun dismissSaved() = c.announceSaved(null)

    fun dismissTips() { viewModelScope.launch { c.user.dismissTips() } }

    fun finishOnboarding() { viewModelScope.launch { c.user.completeOnboarding() } }

    fun purchase(productId: String, onResult: (BillingResult) -> Unit) {
        viewModelScope.launch { onResult(c.entitlements.purchase(productId)) }
    }
    fun restore(onResult: (Boolean) -> Unit) { viewModelScope.launch { onResult(c.entitlements.restore()) } }
    fun debugSetPlan(p: Plan) { viewModelScope.launch { c.entitlements.debugSetPlan(p) } }
}

enum class Sort { NEWEST, OLDEST, LARGEST, LONGEST, NAME }

/** What the Library screen renders: already filtered, searched and sorted. */
data class LibraryUi(
    val loading: Boolean = true,
    val items: List<Recording> = emptyList(),
    val favorites: Set<Long> = emptySet(),
    val query: String = "",
    val sort: Sort = Sort.NEWEST,
    val favoritesOnly: Boolean = false,
    val totalCount: Int = 0,
    val totalBytes: Long = 0,
    /** Recording id -> "TRIMMED" / "MERGED". Missing = recorded. */
    val kinds: Map<Long, String> = emptyMap(),
    /** null = all; otherwise "RECORDED", "TRIMMED" or "MERGED". */
    val kindFilter: String? = null,
)

class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    private val raw = MutableStateFlow<List<Recording>?>(null)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(Sort.NEWEST)
    private val favOnly = MutableStateFlow(false)
    private val kindFilter = MutableStateFlow<String?>(null)

    val ui: StateFlow<LibraryUi> = combine(raw, query, sort, favOnly, combine(c.user.favorites, c.user.kinds, kindFilter) { f, k, kf -> Triple(f, k, kf) }) { all, q, s, fo, fk ->
        val (favs, kinds, kf) = fk
        if (all == null) return@combine LibraryUi()
        val filtered = all
            .filter { (!fo || it.id in favs) && it.name.contains(q.trim(), ignoreCase = true) && (kf == null || (kinds[it.id] ?: "RECORDED") == kf) }
            .let { list ->
                when (s) {
                    Sort.NEWEST -> list.sortedByDescending { it.dateAddedSec }
                    Sort.OLDEST -> list.sortedBy { it.dateAddedSec }
                    Sort.LARGEST -> list.sortedByDescending { it.sizeBytes }
                    Sort.LONGEST -> list.sortedByDescending { it.durationMs }
                    Sort.NAME -> list.sortedBy { it.name.lowercase() }
                }
            }
        LibraryUi(false, filtered, favs, q, s, fo, all.size, all.sumOf { it.sizeBytes }, kinds, kf)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUi())

    fun refresh() { viewModelScope.launch { raw.value = c.recordings.list() } }
    fun setQuery(q: String) { query.value = q }
    fun setKindFilter(k: String?) { kindFilter.value = k }
    fun setSort(s: Sort) { sort.value = s }
    fun toggleFavoritesOnly() { favOnly.value = !favOnly.value }
    fun toggleFavorite(r: Recording) { viewModelScope.launch { c.user.toggleFavorite(r.id) } }
    fun delete(r: Recording) { viewModelScope.launch { c.recordings.delete(r); refresh() } }
    suspend fun trim(r: Recording, startMs: Long, endMs: Long, name: String): Boolean = c.recordings.trim(r, startMs, endMs, name) { id -> c.user.setKind(id, "TRIMMED") }.also { refresh() }
    suspend fun merge(items: List<Recording>, name: String) = c.recordings.merge(items, name) { id -> c.user.setKind(id, "MERGED") }.also { refresh() }
    /** Smaller copy for sharing. Returns the new file, or null on failure. */
    suspend fun compress(r: Recording, level: com.chandra.clipflow.data.VideoCompressor.Level): android.net.Uri? =
        c.recordings.compress(r, level) { id -> c.user.setKind(id, "COMPRESSED") }.also { refresh() }
    suspend fun gif(r: Recording, startMs: Long, endMs: Long): android.net.Uri? =
        com.chandra.clipflow.data.GifExporter.export(c.appContext, r.uri, startMs, endMs)
    fun rename(r: Recording, name: String) { viewModelScope.launch { c.recordings.rename(r, name.trim()); refresh() } }
}

class VmFactory(private val c: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        AppViewModel::class.java -> AppViewModel(c)
        LibraryViewModel::class.java -> LibraryViewModel(c)
        else -> error("Unknown VM $modelClass")
    } as T
}
