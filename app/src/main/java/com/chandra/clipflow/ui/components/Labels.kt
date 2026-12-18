package com.chandra.clipflow.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.core.AudioMode
import com.chandra.clipflow.core.ThemeMode
import com.chandra.clipflow.ui.Sort

/** Localized labels for enums. Kept out of `core` so the domain layer stays free of Android resources. */
@Composable fun AudioMode.label(): String = stringResource(
    when (this) {
        AudioMode.NONE -> R.string.audio_none
        AudioMode.MIC -> R.string.audio_mic
        AudioMode.INTERNAL -> R.string.audio_internal
        AudioMode.BOTH -> R.string.audio_both
    }
)

@Composable fun ThemeMode.label(): String = stringResource(
    when (this) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.DARK -> R.string.theme_dark; ThemeMode.LIGHT -> R.string.theme_light }
)

@Composable fun Sort.label(): String = stringResource(
    when (this) { Sort.NEWEST -> R.string.sort_newest; Sort.OLDEST -> R.string.sort_oldest; Sort.LARGEST -> R.string.sort_largest; Sort.LONGEST -> R.string.sort_longest; Sort.NAME -> R.string.sort_name }
)
