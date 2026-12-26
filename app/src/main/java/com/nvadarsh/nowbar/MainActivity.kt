package com.nvadarsh.nowbar

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.nvadarsh.nowbar.data.*
import com.nvadarsh.nowbar.root.RootHelper
import com.nvadarsh.nowbar.service.NowBarOverlayService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NowBarPrefs.load(this)

        setContent {
            val cfg by NowBarPrefs.config.collectAsState()
            var rootStatus by remember { mutableStateOf("Checking Magisk root...") }

            LaunchedEffect(Unit) {
                rootStatus = if (RootHelper.isRootGranted()) "Root Granted (Magisk)" else "Root Not Granted"
            }

            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B0E14)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("NowBar Root v2.0", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(rootStatus, color = Color(0xFF38BDF8), fontSize = 13.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                lifecycleScope.launch {
                                    RootHelper.grantInitialPermissions(packageName)
                                    RootHelper.setHeadsUpEnabled(!cfg.hideHeadsUp)
                                    RootHelper.setIconBlacklist(cfg.iconBlacklist)
                                    startForegroundService(Intent(this@MainActivity, NowBarOverlayService::class.java))
                                }
                            }
                        ) { Text("Start Pill") }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                lifecycleScope.launch {
                                    RootHelper.setHeadsUpEnabled(true)
                                    RootHelper.setIconBlacklist("")
                                    stopService(Intent(this@MainActivity, NowBarOverlayService::class.java))
                                }
                            }
                        ) { Text("Stop & Reset", color = Color.White) }
                    }

                    SectionCard("Blur & Transparency") {
                        SwitchRow("Window Blur Behind (Android 12+)", cfg.enableWindowBlur) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(enableWindowBlur = it) }
                        }
                        SliderRow("Blur Radius (${cfg.blurRadiusPx}px)", cfg.blurRadiusPx.toFloat(), 0f..120f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(blurRadiusPx = it.toInt()) }
                        }
                        SliderRow("Background Opacity (${(cfg.bgAlpha * 100).toInt()}%)", cfg.bgAlpha, 0.15f..1f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(bgAlpha = it) }
                        }
                        SliderRow("Border Opacity (${(cfg.borderAlpha * 100).toInt()}%)", cfg.borderAlpha, 0f..0.8f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(borderAlpha = it) }
                        }
                        SliderRow("Border Width (${"%.1f".format(cfg.borderWidthDp)}dp)", cfg.borderWidthDp, 0f..3f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(borderWidthDp = it) }
                        }
                    }

                    SectionCard("Background & Colors") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BgMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = cfg.bgMode == mode,
                                    onClick = { NowBarPrefs.update(this@MainActivity) { it.copy(bgMode = mode) } },
                                    label = { Text(mode.name.replace("_", " "), fontSize = 10.sp) }
                                )
                            }
                        }
                        Text("Custom Background Swatches", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        ColorRow(
                            colors = listOf(0xFF000000, 0xFF0F172A, 0xFF1E293B, 0xFF132A20, 0xFF2D1622, 0xFF1E1B4B),
                            selected = cfg.customBgColor
                        ) { col ->
                            NowBarPrefs.update(this@MainActivity) { it.copy(customBgColor = col, bgMode = BgMode.CUSTOM) }
                        }
                        Text("Accent & Icon Color", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        ColorRow(
                            colors = listOf(0xFF38BDF8, 0xFF4ADE80, 0xFFF472B6, 0xFFFACC15, 0xFFA78BFA, 0xFFFFFFFF),
                            selected = cfg.accentColor
                        ) { col -> NowBarPrefs.update(this@MainActivity) { it.copy(accentColor = col) } }
                        Text("Synced Lyrics Color", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        ColorRow(
                            colors = listOf(0xFF7DD3FC, 0xFF86EFAC, 0xFFFBCFE8, 0xFFFDE047, 0xFFE2E8F0, 0xFFFFFFFF),
                            selected = cfg.lyricColor
                        ) { col -> NowBarPrefs.update(this@MainActivity) { it.copy(lyricColor = col) } }
                    }

                    SectionCard("Position & Size (1080×2400)") {
                        SliderRow("Top-Left X (${cfg.pillX}px)", cfg.pillX.toFloat(), 0f..500f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(pillX = it.toInt()) }
                        }
                        SliderRow("Top-Left Y (${cfg.pillY}px)", cfg.pillY.toFloat(), 0f..120f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(pillY = it.toInt()) }
                        }
                        SliderRow("Pill Max Width (${cfg.pillMaxWidthDp}dp)", cfg.pillMaxWidthDp.toFloat(), 80f..260f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(pillMaxWidthDp = it.toInt()) }
                        }
                        SliderRow("Pill Corner Roundness (${cfg.cornerRadiusDp}dp)", cfg.cornerRadiusDp.toFloat(), 8f..50f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(cornerRadiusDp = it.toInt()) }
                        }
                        SliderRow("Lock-Screen Bar Bottom (${cfg.lockBarBottomOffset}px)", cfg.lockBarBottomOffset.toFloat(), 40f..400f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(lockBarBottomOffset = it.toInt()) }
                        }
                    }

                    SectionCard("Lyrics, Media & Activities") {
                        SwitchRow("Scroll Lyrics Inside Pill", cfg.showLyricsInPill) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showLyricsInPill = it) }
                        }
                        SwitchRow("Show Lyrics Below Song (Expanded)", cfg.showLyricsInExpanded) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showLyricsInExpanded = it) }
                        }
                        SwitchRow("Mini Audio Visualizer", cfg.showVisualizer) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showVisualizer = it) }
                        }
                        SwitchRow("Song Progress Bar", cfg.showProgressBar) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showProgressBar = it) }
                        }
                        SwitchRow("Charging Wattage (Root)", cfg.showChargingWattage) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showChargingWattage = it) }
                        }
                        SwitchRow("Active Downloads Pill", cfg.showDownloads) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showDownloads = it) }
                        }
                        SwitchRow("Bottom Lock-Screen Now Bar", cfg.showLockScreenBar) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(showLockScreenBar = it) }
                        }
                    }

                    SectionCard("Gestures & Timing") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SwipeMode.entries.forEach { m ->
                                FilterChip(
                                    selected = cfg.swipeMode == m,
                                    onClick = { NowBarPrefs.update(this@MainActivity) { it.copy(swipeMode = m) } },
                                    label = { Text(m.name, fontSize = 11.sp) }
                                )
                            }
                        }
                        SliderRow("Auto-Collapse (${if (cfg.autoCollapseSec == 0) "Off" else "${cfg.autoCollapseSec}s"})", cfg.autoCollapseSec.toFloat(), 0f..30f) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(autoCollapseSec = it.toInt()) }
                        }
                    }

                    SectionCard("Root & Game Guard") {
                        SwitchRow("Suppress LineageOS Heads-Up", cfg.hideHeadsUp) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(hideHeadsUp = it) }
                            lifecycleScope.launch { RootHelper.setHeadsUpEnabled(!it) }
                        }
                        SwitchRow("Auto-Hide in BGMI", cfg.hideInBgmi) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(hideInBgmi = it) }
                        }
                        SwitchRow("Auto-Hide in Landscape", cfg.hideInLandscape) {
                            NowBarPrefs.update(this@MainActivity) { c -> c.copy(hideInLandscape = it) }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    @Composable
    private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF131924))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            content()
        }
    }

    @Composable
    private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }

    @Composable
    private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
        Column {
            Text(label, color = Color(0xFFE2E8F0), fontSize = 12.sp)
            Slider(value = value, onValueChange = onChange, valueRange = range)
        }
    }

    @Composable
    private fun ColorRow(colors: List<Long>, selected: Long, onSelect: (Long) -> Unit) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .then(
                            if (hex == selected) Modifier.border(2.dp, Color.White, CircleShape)
                            else Modifier
                        )
                        .clickable { onSelect(hex) }
                )
            }
        }
    }
}
