package com.chandra.clipflow.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.chandra.clipflow.R
import com.chandra.clipflow.ui.theme.Rec
import com.chandra.clipflow.ui.theme.RecDeep
import com.chandra.clipflow.ui.theme.Violet
import kotlinx.coroutines.launch

private data class Page(val icon: ImageVector, val title: Int, val body: Int, val bullets: List<Int>)

private val pages = listOf(
    Page(Icons.Rounded.FiberManualRecord, R.string.ob1_title, R.string.ob1_body, listOf(R.string.ob1_b1, R.string.ob1_b2, R.string.ob1_b3)),
    Page(Icons.Rounded.PictureInPictureAlt, R.string.ob2_title, R.string.ob2_body, listOf(R.string.ob2_b1, R.string.ob2_b2, R.string.ob2_b3)),
    Page(Icons.Rounded.ContentCut, R.string.obe_title, R.string.obe_body, listOf(R.string.obe_b1, R.string.obe_b2, R.string.obe_b3)),
    Page(Icons.Rounded.Shield, R.string.ob3_title, R.string.ob3_body, listOf(R.string.ob3_b1, R.string.ob3_b2, R.string.ob3_b3)),
)

/** First-run walkthrough. Calls [onDone] once (also on Skip) so it is never shown again. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onDone) { Text(stringResource(R.string.skip)) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                // Hero: gradient disc with a soft halo ring.
                Box(Modifier.size(176.dp).clip(CircleShape).background(Rec.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(132.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Rec, RecDeep, Violet))), contentAlignment = Alignment.Center) {
                        Icon(p.icon, null, Modifier.size(60.dp), tint = Color.White)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(stringResource(p.title), fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(p.body), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Surface(Modifier.fillMaxWidth().widthIn(max = 480.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 2.dp) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        p.bullets.forEach { b ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(b), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages.size) { i ->
                Box(Modifier.padding(4.dp).size(if (i == pager.currentPage) 22.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (i == pager.currentPage) Rec else MaterialTheme.colorScheme.outline))
            }
        }
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            Modifier.fillMaxWidth().height(54.dp),
        ) { Text(stringResource(if (last) R.string.get_started else R.string.next), fontWeight = FontWeight.Bold) }
    }
}
