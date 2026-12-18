package com.chandra.clipflow.data

import android.os.Environment
import android.os.StatFs
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.RecordingConfig

/** Free-space helpers so a recording never fails silently because the disk filled up. */
object StorageMonitor {
    /** Auto-stop threshold: below this the session is finalised cleanly instead of risking a corrupt file. */
    const val LOW_SPACE_BYTES = 150L * 1024 * 1024

    @Suppress("DEPRECATION") // Only used as a volume path for StatFs.
    private fun stat() = StatFs(Environment.getExternalStorageDirectory().path)

    fun freeBytes(): Long = stat().availableBytes
    fun totalBytes(): Long = stat().totalBytes

    /** Rough recording time left at [config]'s bitrate (video + ~128 kbps audio), in minutes. */
    fun minutesLeft(freeBytes: Long, config: RecordingConfig): Long {
        val bytesPerSec = config.bitrateMbps * 125_000L + if (config.audio != AudioMode.NONE) 16_000L else 0L
        return freeBytes / bytesPerSec / 60
    }
}
