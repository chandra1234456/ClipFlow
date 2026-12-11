package com.chandra.clipflow.ui.trim

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chandra.clipflow.R
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.chandra.clipflow.data.MergeResult
import com.chandra.clipflow.data.Recording
import kotlinx.coroutines.launch
import com.chandra.clipflow.service.RecorderService
import com.chandra.clipflow.ui.LibraryViewModel
import com.chandra.clipflow.ui.components.label
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Check
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The "Edit" tab: trim a recording, or merge several into one.
 * Merge order = the order in which the user taps the clips (shown as 1, 2, 3 badges).
 */
@Composable
fun EditScreen(vm: LibraryViewModel, onTrim: (Recording) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose {} }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var merging by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val picked: SnapshotStateList<Long> = remember { mutableStateListOf() }
    var searching by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var mergeName by remember { mutableStateOf("ClipFlow_merged") }
    val done = stringResource(R.string.merge_done)
    val fail = stringResource(R.string.merge_fail)
    val mismatch = stringResource(R.string.merge_mismatch)

    if (naming) AlertDialog(
        onDismissRequest = { if (!busy) naming = false },
        title = { Text(stringResource(R.string.merge_name_title)) },
        text = { OutlinedTextField(mergeName, { mergeName = it }, singleLine = true, label = { Text(stringResource(R.string.name_label)) }) },
        confirmButton = {
            TextButton({
                naming = false
                // Keep the user's tap order, not the list order.
                val items = picked.mapNotNull { id -> ui.items.firstOrNull { it.id == id } }
                busy = true
                scope.launch {
                    val r = vm.merge(items, mergeName)
                    busy = false
                    Toast.makeText(ctx, when (r) { MergeResult.OK -> done; MergeResult.MISMATCH -> mismatch; else -> fail }, Toast.LENGTH_LONG).show()
                    if (r == MergeResult.OK) { merging = false; picked.clear() }
                }
            }) { Text(stringResource(R.string.dlg_save)) }
        },
        dismissButton = { TextButton({ naming = false }) { Text(stringResource(R.string.dlg_cancel)) } },
    )

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.ContentCut, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.edit_title), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(if (merging) R.string.merge_pick else R.string.edit_sub),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ui.totalCount > 0) {
                IconButton({ searching = !searching; if (!searching) vm.setQuery("") }) {
                    Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, stringResource(R.string.lib_search))
                }
                Box {
                    IconButton({ sortMenu = true }) { Icon(Icons.Rounded.MoreVert, null) }
                    DropdownMenu(sortMenu, { sortMenu = false }) {
                        com.chandra.clipflow.ui.Sort.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label()) },
                                onClick = { vm.setSort(s); sortMenu = false },
                                trailingIcon = { if (ui.sort == s) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) },
                            )
                        }
                    }
                }
            }
        }
        // Compatibility is decided by the first pick: later clips must match its frame size.
        val ref = picked.firstOrNull()?.let { id -> ui.items.firstOrNull { it.id == id } }
        if (merging) Surface(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(
                if (ref != null) stringResource(R.string.merge_same_hint, "${ref.width}×${ref.height}") else stringResource(R.string.merge_need_two),
                Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        if (ui.totalCount > 0) {
            if (searching || ui.query.isNotEmpty()) OutlinedTextField(
                ui.query, vm::setQuery, Modifier.fillMaxWidth().padding(bottom = 8.dp), singleLine = true,
                placeholder = { Text(stringResource(R.string.lib_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (ui.query.isNotEmpty()) IconButton({ vm.setQuery("") }) { Icon(Icons.Rounded.Close, null) } },
                shape = RoundedCornerShape(50),
            )
            // Origin filter: All / Recorded / Trimmed / Merged
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                item { FilterChip(ui.kindFilter == null, { vm.setKindFilter(null) }, { Text(stringResource(R.string.filter_all)) }) }
                items(listOf("RECORDED" to R.string.kind_recorded, "TRIMMED" to R.string.kind_trimmed, "MERGED" to R.string.kind_merged)) { (k, label) ->
                    FilterChip(ui.kindFilter == k, { vm.setKindFilter(if (ui.kindFilter == k) null else k) }, { Text(stringResource(label)) })
                }
            }
        }
        if (!merging && ui.totalCount >= 2) {
            FilledTonalButton({ merging = true; picked.clear() }, Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Icon(Icons.AutoMirrored.Rounded.MergeType, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.merge_btn))
            }
        }
        when {
            ui.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            ui.totalCount > 0 && ui.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(stringResource(R.string.lib_nomatch_title), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ui.totalCount == 0 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.VideoLibrary, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.lib_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.lib_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ui.items, key = { it.id }) { r ->
                    val order = picked.indexOf(r.id)
                    val incompatible = merging && ref != null && order < 0 && (r.width != ref.width || r.height != ref.height)
                    EditRow(
                        r, merging, order, incompatible, ui.kinds[r.id],
                        onClick = {
                            if (!merging) onTrim(r)
                            else if (order >= 0) picked.remove(r.id)
                            else if (!incompatible) picked.add(r.id)
                        },
                    )
                }
            }
        }
        if (merging) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ merging = false; picked.clear() }, Modifier.weight(1f).height(52.dp), enabled = !busy) { Text(stringResource(R.string.dlg_cancel)) }
            Button(
                onClick = { naming = true },
                Modifier.weight(2f).height(52.dp), enabled = picked.size >= 2 && !busy,
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(if (busy) 8.dp else 0.dp))
                Text(if (busy) stringResource(R.string.merge_saving) else stringResource(R.string.merge_do, picked.size), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EditRow(r: Recording, merging: Boolean, order: Int, incompatible: Boolean, kind: String?, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, r.id) {
        value = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.loadThumbnail(r.uri, Size(320, 200), null) }.getOrNull() }
    }
    Surface(Modifier.fillMaxWidth().alpha(if (incompatible) 0.45f else 1f).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 2.dp) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(width = 96.dp, height = 62.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                com.chandra.clipflow.ui.components.KindBadge(kind, Modifier.align(Alignment.TopStart).padding(4.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(r.name.removeSuffix(".mp4"), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text("${RecorderService.formatTime(r.durationMs)} · ${r.width}×${r.height} · ${"%.1f MB".format(r.sizeBytes / 1e6)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (incompatible) Text(stringResource(R.string.merge_diff_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            if (merging) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .background(if (order >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) { if (order >= 0) Text("${order + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
            } else FilledTonalIconButton(onClick) { Icon(Icons.Rounded.ContentCut, stringResource(R.string.act_trim)) }
        }
    }
}
