package com.chandra.clipflow.core

/** Target capture height. Width is derived from the device aspect ratio. */
enum class Resolution(val label: String, val height: Int) {
    HD("720p", 720), FHD("1080p", 1080), QHD("2K", 1440), UHD("4K", 2160)
}

enum class Fps(val value: Int) { F30(30), F60(60) }

enum class AudioMode(val label: String) { NONE("No audio"), MIC("Microphone"), INTERNAL("Phone audio"), BOTH("Phone audio + mic");
    /** True when the microphone is part of the mix. */
    val usesMic get() = this == MIC || this == BOTH
    /** True when sound played by the phone is captured (needs the AudioRecord pipeline, Android 10+). */
    val usesInternal get() = this == INTERNAL || this == BOTH
}

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/**
 * UI typeface. All four named fonts are open-source (SIL Open Font License 1.1, from Google Fonts) and bundled
 * in res/font, so they work offline and need no internet permission. SYSTEM = the device's default font.
 */
enum class AppFont(val displayName: String) {
    SYSTEM("System"), INTER("Inter"), NUNITO("Nunito"), MONTSERRAT("Montserrat"), OPEN_SANS("Open Sans")
}

/** Immutable snapshot of user settings, handed to the engine when a session starts. */
data class RecordingConfig(
    val resolution: Resolution = Resolution.FHD,
    val fps: Fps = Fps.F30,
    val bitrateMbps: Int = 8,
    val audio: AudioMode = AudioMode.MIC,
    val countdownSeconds: Int = 3,
    val floatingControls: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val font: AppFont = AppFont.SYSTEM,
    /** 0 = off. Recording stops itself after this many minutes. */
    val autoStopMinutes: Int = 0,
    /** Android 14+: skip the system's "Share one app" picker and capture the whole screen. */
    val entireScreenOnly: Boolean = true,
    /** Small front-camera bubble over the recording (needs CAMERA + overlay permission). */
    val faceCam: Boolean = false,
    /** Optional "Made with ClipFlow" mark burned into the recording. Off by default. */
    val watermark: Boolean = false,
    /** Shake the phone to stop recording. */
    val shakeToStop: Boolean = false,
)

/** Single source of truth for what the recorder is doing. Observed by UI, notification, tile and overlay. */
sealed interface RecorderState {
    data object Idle : RecorderState
    data class Countdown(val remaining: Int) : RecorderState
    data class Recording(val elapsedMs: Long) : RecorderState
    data class Paused(val elapsedMs: Long) : RecorderState
    data object Saving : RecorderState
    /** Session ended by the app itself (auto-stop timer, low storage). The file was saved. */
    data class Stopped(val reason: String) : RecorderState
    data class Failed(val message: String) : RecorderState

    val isActive get() = this is Countdown || this is Recording || this is Paused
}

/** Parses an enum by name, falling back to [default] for unknown/legacy values (safe for persisted data). */
internal inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
