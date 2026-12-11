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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.data.Recording
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.ui.LibraryViewModel
import com.chandra.clipflow.ui.Sort
import com.chandra.clipflow.ui.theme.Amber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val thumbCache = LruCache<Long, Bitmap>(60)

/**
 * Recordings library (Free): search, sort, favorites filter, per-item actions.
 * Data is already filtered/sorted by [LibraryViewModel]; this file is pure presentation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: LibraryViewModel, onOpen: (Recording) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose {} }
    var searching by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Recording?>(null) }
    var renaming by remember { mutableStateOf<Recording?>(null) }
    var deleting by remember { mutableStateOf<Recording?>(null) }
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Library", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Your recordings", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (ui.totalCount > 0) IconButton({ searching = !searching; if (!searching) vm.setQuery("") }) {
                Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, "Search")
            }
        }

        if (ui.totalCount > 0) {
            Text(
                "${ui.totalCount} recording${if (ui.totalCount == 1) "" else "s"} · ${formatSize(ui.totalBytes)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            if (searching || ui.query.isNotEmpty()) OutlinedTextField(
                ui.query, vm::setQuery, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                placeholder = { Text("Search recordings") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (ui.query.isNotEmpty()) IconButton({ vm.setQuery("") }) { Icon(Icons.Rounded.Close, "Clear") } },
                shape = RoundedCornerShape(50),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 10.dp)) {
                item {
                    FilterChip(ui.favoritesOnly, vm::toggleFavoritesOnly, { Text("Favorites") },
                        leadingIcon = { Icon(Icons.Rounded.Star, null, Modifier.size(16.dp)) })
                }
                items(Sort.entries) { s -> FilterChip(ui.sort == s, { vm.setSort(s) }, { Text(s.label) }) }
            }
        }

        when {
            ui.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            ui.totalCount == 0 -> EmptyState(Icons.Rounded.VideoLibrary, "No recordings yet", "Your captures will show up here.")
            ui.items.isEmpty() -> EmptyState(Icons.Rounded.SearchOff, "Nothing matches", "Try a different search or clear the filters.")
            else -> LazyVerticalGrid(
                GridCells.Adaptive(160.dp), contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ui.items, key = { it.id }) { r ->
                    RecordingCard(r, favorite = r.id in ui.favorites, onClick = { onOpen(r) }, onLongClick = { menuFor = r }, onFavorite = { vm.toggleFavorite(r) })
                }
                item(span = { GridItemSpan(maxLineSpan) }) { EndCard() }
            }
        }
    }

    menuFor?.let { r ->
        ModalBottomSheet(onDismissRequest = { menuFor = null }) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(r.name, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SheetItem(Icons.Rounded.Share, "Share") { share(ctx, r); menuFor = null }
                SheetItem(Icons.Rounded.Edit, "Rename") { renaming = r; menuFor = null }
                SheetItem(Icons.Rounded.Delete, "Delete") { deleting = r; menuFor = null }
            }
        }
    }
    renaming?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.name.removeSuffix(".mp4")) }
        AlertDialog(
            onDismissRequest = { renaming = null }, title = { Text("Rename") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (text.isNotBlank()) vm.rename(r, text); renaming = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null }, title = { Text("Delete recording?") },
            text = { Text("${r.name} will be permanently removed.") },
            confirmButton = { TextButton(onClick = { vm.delete(r); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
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

@Composable
private fun SheetItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) }, leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingCard(r: Recording, favorite: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, onFavorite: () -> Unit) {
    Surface(
        Modifier.clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 2.dp,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Thumb(r)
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
                    Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (favorite) "Unfavorite" else "Favorite", Modifier.size(20.dp), tint = if (favorite) Amber else Color.White)
                }
            }
            Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.name.removeSuffix(".mp4"), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${r.height}p · ${formatSize(r.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onLongClick, Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "More options", Modifier.size(20.dp)) }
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
                Text("No more recordings", fontWeight = FontWeight.SemiBold)
                Text("Start recording to see your videos here!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

private fun formatSize(b: Long) = if (b >= 1_000_000_000) "%.1f GB".format(b / 1e9) else "%.1f MB".format(b / 1e6)

private fun share(ctx: Context, r: Recording) {
    val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, r.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, "Share recording"))
}
