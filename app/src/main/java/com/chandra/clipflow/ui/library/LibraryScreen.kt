package com.chandra.clipflow.ui.library

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.components.label
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.data.Recording
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.ui.LibraryViewModel
import com.chandra.clipflow.ui.Sort
import com.chandra.clipflow.ui.theme.Amber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val thumbCache = LruCache<Long, Bitmap>(60)

/**
 * Recordings library (Free): search, sort, favorites filter, per-item actions.
 * Data is already filtered/sorted by [LibraryViewModel]; this file is pure presentation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: LibraryViewModel, onOpen: (Recording) -> Unit, onTrim: (Recording) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose {} }
    var searching by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Recording?>(null) }
    var renaming by remember { mutableStateOf<Recording?>(null) }
    var deleting by remember { mutableStateOf<Recording?>(null) }
    var compressFor by remember { mutableStateOf<Recording?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lib_title), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.lib_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (ui.totalCount > 0) IconButton({ searching = !searching; if (!searching) vm.setQuery("") }) {
                Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, stringResource(R.string.lib_search))
            }
        }

        if (ui.totalCount > 0) {
            Text(
                stringResource(R.string.lib_summary, ui.totalCount, formatSize(ui.totalBytes)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            if (searching || ui.query.isNotEmpty()) OutlinedTextField(
                ui.query, vm::setQuery, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                placeholder = { Text(stringResource(R.string.lib_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (ui.query.isNotEmpty()) IconButton({ vm.setQuery("") }) { Icon(Icons.Rounded.Close, "Clear") } },
                shape = RoundedCornerShape(50),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 10.dp)) {
                item {
                    FilterChip(ui.favoritesOnly, vm::toggleFavoritesOnly, { Text(stringResource(R.string.fav_filter)) },
                        leadingIcon = { Icon(Icons.Rounded.Star, null, Modifier.size(16.dp)) })
                }
                items(Sort.entries) { s -> FilterChip(ui.sort == s, { vm.setSort(s) }, { Text(s.label()) }) }
            }
        }

        when {
            ui.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            ui.totalCount == 0 -> EmptyState(Icons.Rounded.VideoLibrary, stringResource(R.string.lib_empty_title), stringResource(R.string.lib_empty_body))
            ui.items.isEmpty() -> EmptyState(Icons.Rounded.SearchOff, stringResource(R.string.lib_nomatch_title), stringResource(R.string.lib_nomatch_body))
            else -> LazyVerticalGrid(
                GridCells.Adaptive(160.dp), contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ui.items, key = { it.id }) { r ->
                    RecordingCard(r, kind = ui.kinds[r.id], favorite = r.id in ui.favorites, onClick = { onOpen(r) }, onLongClick = { menuFor = r }, onFavorite = { vm.toggleFavorite(r) })
                }
                item(span = { GridItemSpan(maxLineSpan) }) { EndCard() }
            }
        }
    }

    menuFor?.let { r ->
        ModalBottomSheet(
            onDismissRequest = { menuFor = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            val isFav = r.id in ui.favorites
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // ---- header: thumbnail + details ----
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(width = 104.dp, height = 66.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Thumb(r)
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.align(Alignment.Center).size(28.dp), tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(r.name.removeSuffix(".mp4"), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${RecorderService.formatTime(r.durationMs)} · ${formatSize(r.sizeBytes)} · ${minOf(r.width, r.height)}p",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(formatDate(r.dateAddedSec), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.act_play)) { onOpen(r); menuFor = null }
                ActionRow(if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(if (isFav) R.string.act_fav_remove else R.string.act_fav_add), tint = if (isFav) Amber else null) { vm.toggleFavorite(r); menuFor = null }
                ActionRow(Icons.Rounded.ContentCut, stringResource(R.string.act_trim)) { onTrim(r); menuFor = null }
                ActionRow(Icons.Rounded.Share, stringResource(R.string.act_share)) { share(ctx, r); menuFor = null }
                ActionRow(Icons.Rounded.Compress, stringResource(R.string.act_compress)) { compressFor = r; menuFor = null }
                ActionRow(Icons.Rounded.Edit, stringResource(R.string.act_rename)) { renaming = r; menuFor = null }
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ActionRow(Icons.Rounded.Delete, stringResource(R.string.act_delete), destructive = true) { deleting = r; menuFor = null }
            }
        }
    }
    compressFor?.let { r ->
        val done = stringResource(R.string.compress_done); val fail = stringResource(R.string.compress_fail)
        fun run(level: com.chandra.clipflow.data.VideoCompressor.Level) {
            compressFor = null; working = true
            scope.launch {
                val out = vm.compress(r, level)
                working = false
                if (out == null) android.widget.Toast.makeText(ctx, fail, android.widget.Toast.LENGTH_LONG).show()
                else {
                    android.widget.Toast.makeText(ctx, done, android.widget.Toast.LENGTH_SHORT).show()
                    val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, out).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, null))
                }
            }
        }
        AlertDialog(
            onDismissRequest = { compressFor = null }, title = { Text(stringResource(R.string.compress_title)) },
            text = { Text(stringResource(R.string.compress_body)) },
            confirmButton = {
                Row {
                    TextButton(onClick = { run(com.chandra.clipflow.data.VideoCompressor.Level.SMALL) }) { Text(stringResource(R.string.compress_small)) }
                    TextButton(onClick = { run(com.chandra.clipflow.data.VideoCompressor.Level.MEDIUM) }) { Text(stringResource(R.string.compress_medium)) }
                }
            },
            dismissButton = { TextButton(onClick = { compressFor = null }) { Text(stringResource(R.string.dlg_cancel)) } },
        )
    }
    if (working) AlertDialog(
        onDismissRequest = {}, confirmButton = {},
        title = { Text(stringResource(R.string.compress_working)) },
        text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
    )
    renaming?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.name.removeSuffix(".mp4")) }
        AlertDialog(
            onDismissRequest = { renaming = null }, title = { Text(stringResource(R.string.dlg_rename)) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (text.isNotBlank()) vm.rename(r, text); renaming = null }) { Text(stringResource(R.string.dlg_save)) } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.dlg_cancel)) } },
        )
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.dlg_delete_title)) },
            text = { Text(stringResource(R.string.dlg_delete_body, r.name)) },
            confirmButton = { TextButton(onClick = { vm.delete(r); deleting = null }) { Text(stringResource(R.string.dlg_delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.dlg_cancel)) } },
        )
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One tappable row in the bottom sheet: icon in a tinted circle + label. Destructive rows use the error colors. */
@Composable
private fun ActionRow(icon: ImageVector, label: String, destructive: Boolean = false, tint: Color? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val circle = if (destructive) scheme.errorContainer else scheme.secondaryContainer
    val iconColor = when { destructive -> scheme.onErrorContainer; tint != null -> tint; else -> scheme.primary }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(circle), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = iconColor)
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (destructive) scheme.error else scheme.onSurface, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingCard(r: Recording, kind: String?, favorite: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, onFavorite: () -> Unit) {
    Surface(
        Modifier.clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 2.dp,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Thumb(r)
                com.chandra.clipflow.ui.components.KindBadge(kind, Modifier.align(Alignment.TopStart).padding(8.dp))
                Box(
                    Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(Color(0x66000000)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(26.dp), tint = Color.White) }
                Text(
                    RecorderService.formatTime(r.durationMs), fontSize = 11.sp, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB0000000)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp).clip(CircleShape).background(Color(0x80000000)).clickable(onClick = onFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(R.string.fav_filter), Modifier.size(20.dp), tint = if (favorite) Amber else Color.White)
                }
            }
            Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.name.removeSuffix(".mp4"), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${minOf(r.width, r.height)}p · ${formatSize(r.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onLongClick, Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, null, Modifier.size(20.dp)) }
            }
        }
    }
}

/** Shown after the last recording, like the design's "No more recordings" footer. */
@Composable
private fun EndCard() {
    Surface(Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Rounded.Movie, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(stringResource(R.string.lib_end_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.lib_end_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Drops cached thumbnails (Settings > Storage Management). They are regenerated on demand. */
fun clearThumbnailCache() = thumbCache.evictAll()

/** Loads the system-generated thumbnail off the main thread; cached in memory to keep scrolling smooth. */
@Composable
private fun Thumb(r: Recording) {
    val ctx = LocalContext.current
    val bmp by produceState(thumbCache.get(r.id), r.id) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { ctx.contentResolver.loadThumbnail(r.uri, Size(480, 300), null) }.getOrNull()?.also { thumbCache.put(r.id, it) }
        }
    }
    bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
}

private fun formatDate(epochSec: Long): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(epochSec * 1000))

private fun formatSize(b: Long) = if (b >= 1_000_000_000) "%.1f GB".format(b / 1e9) else "%.1f MB".format(b / 1e6)

private fun share(ctx: Context, r: Recording) {
    val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, r.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, "Share recording"))
}
