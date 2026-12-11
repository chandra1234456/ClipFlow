package com.chandra.clipflow.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chandra.clipflow.ui.theme.Amber

/** White rounded card with a soft shadow, an optional purple icon and a title. Building block of Record/Settings. */
@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 3.dp,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

/**
 * Segmented single-choice row. Options for which [locked] is true show a lock and call
 * [onLocked] (open the paywall) instead of [onSelect].
 */
@Composable
fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    locked: (T) -> Boolean = { false },
    onLocked: () -> Unit = {},
    onSelect: (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            val isLocked = locked(o)
            SegmentedButton(
                selected = o == selected,
                onClick = { if (isLocked) onLocked() else onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label(o))
                    if (isLocked) Icon(Icons.Rounded.Lock, "Premium", Modifier.size(12.dp), tint = Amber)
                }
            }
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

/** Small amber "PRO" pill. Pass [onClick] to make it open the paywall. */
@Composable
fun ProBadge(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val body = @Composable {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(14.dp), tint = Amber)
            Text("PRO", style = MaterialTheme.typography.labelSmall, color = Amber)
        }
    }
    if (onClick != null) Surface(onClick, modifier, shape = RoundedCornerShape(50), color = Amber.copy(alpha = 0.14f), content = body)
    else Surface(modifier, shape = RoundedCornerShape(50), color = Amber.copy(alpha = 0.14f), content = body)
}
