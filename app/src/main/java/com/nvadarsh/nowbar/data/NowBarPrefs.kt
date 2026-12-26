package com.nvadarsh.nowbar.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class BgMode { ADAPTIVE, TRUE_BLACK, FROSTED_DARK, CUSTOM }
enum class SwipeMode { BOTH, VERTICAL, HORIZONTAL }

data class NowBarConfig(
    val pillX: Int = 175,
    val pillY: Int = 14,
    val pillMaxWidthDp: Int = 150,
    val pillHeightPadDp: Int = 4,
    val cornerRadiusDp: Int = 50,
    val expandedCornerDp: Int = 24,
    val lockBarBottomOffset: Int = 140,
    val enableWindowBlur: Boolean = true,
    val blurRadiusPx: Int = 45,
    val bgAlpha: Float = 0.88f,
    val borderAlpha: Float = 0.18f,
    val borderWidthDp: Float = 1f,
    val bgMode: BgMode = BgMode.ADAPTIVE,
    val customBgColor: Long = 0xFF0F172A,
    val accentColor: Long = 0xFF38BDF8,
    val lyricColor: Long = 0xFF7DD3FC,
    val textColor: Long = 0xFFFFFFFF,
    val showLyricsInPill: Boolean = true,
    val showLyricsInExpanded: Boolean = true,
    val showVisualizer: Boolean = true,
    val showProgressBar: Boolean = true,
    val showChargingWattage: Boolean = true,
    val showDownloads: Boolean = true,
    val showLockScreenBar: Boolean = true,
    val swipeMode: SwipeMode = SwipeMode.BOTH,
    val autoCollapseSec: Int = 8,
    val hideHeadsUp: Boolean = true,
    val hideInBgmi: Boolean = true,
    val hideInLandscape: Boolean = true,
    val iconBlacklist: String = "volume,alarm_clock"
)

object NowBarPrefs {
    private const val PREF_NAME = "nowbar_root_prefs"
    private val _config = MutableStateFlow(NowBarConfig())
    val config: StateFlow<NowBarConfig> = _config

    fun load(context: Context) {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _config.value = NowBarConfig(
            pillX = p.getInt("pillX", 175),
            pillY = p.getInt("pillY", 14),
            pillMaxWidthDp = p.getInt("pillMaxWidthDp", 150),
            pillHeightPadDp = p.getInt("pillHeightPadDp", 4),
            cornerRadiusDp = p.getInt("cornerRadiusDp", 50),
            expandedCornerDp = p.getInt("expandedCornerDp", 24),
            lockBarBottomOffset = p.getInt("lockBarBottomOffset", 140),
            enableWindowBlur = p.getBoolean("enableWindowBlur", true),
            blurRadiusPx = p.getInt("blurRadiusPx", 45),
            bgAlpha = p.getFloat("bgAlpha", 0.88f),
            borderAlpha = p.getFloat("borderAlpha", 0.18f),
            borderWidthDp = p.getFloat("borderWidthDp", 1f),
            bgMode = BgMode.entries.getOrNull(p.getInt("bgMode", 0)) ?: BgMode.ADAPTIVE,
            customBgColor = p.getLong("customBgColor", 0xFF0F172A),
            accentColor = p.getLong("accentColor", 0xFF38BDF8),
            lyricColor = p.getLong("lyricColor", 0xFF7DD3FC),
            textColor = p.getLong("textColor", 0xFFFFFFFF),
            showLyricsInPill = p.getBoolean("showLyricsInPill", true),
            showLyricsInExpanded = p.getBoolean("showLyricsInExpanded", true),
            showVisualizer = p.getBoolean("showVisualizer", true),
            showProgressBar = p.getBoolean("showProgressBar", true),
            showChargingWattage = p.getBoolean("showChargingWattage", true),
            showDownloads = p.getBoolean("showDownloads", true),
            showLockScreenBar = p.getBoolean("showLockScreenBar", true),
            swipeMode = SwipeMode.entries.getOrNull(p.getInt("swipeMode", 0)) ?: SwipeMode.BOTH,
            autoCollapseSec = p.getInt("autoCollapseSec", 8),
            hideHeadsUp = p.getBoolean("hideHeadsUp", true),
            hideInBgmi = p.getBoolean("hideInBgmi", true),
            hideInLandscape = p.getBoolean("hideInLandscape", true),
            iconBlacklist = p.getString("iconBlacklist", "volume,alarm_clock").orEmpty()
        )
    }

    fun update(context: Context, transform: (NowBarConfig) -> NowBarConfig) {
        val next = transform(_config.value)
        _config.value = next
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().apply {
            putInt("pillX", next.pillX)
            putInt("pillY", next.pillY)
            putInt("pillMaxWidthDp", next.pillMaxWidthDp)
            putInt("pillHeightPadDp", next.pillHeightPadDp)
            putInt("cornerRadiusDp", next.cornerRadiusDp)
            putInt("expandedCornerDp", next.expandedCornerDp)
            putInt("lockBarBottomOffset", next.lockBarBottomOffset)
            putBoolean("enableWindowBlur", next.enableWindowBlur)
            putInt("blurRadiusPx", next.blurRadiusPx)
            putFloat("bgAlpha", next.bgAlpha)
            putFloat("borderAlpha", next.borderAlpha)
            putFloat("borderWidthDp", next.borderWidthDp)
            putInt("bgMode", next.bgMode.ordinal)
            putLong("customBgColor", next.customBgColor)
            putLong("accentColor", next.accentColor)
            putLong("lyricColor", next.lyricColor)
            putLong("textColor", next.textColor)
            putBoolean("showLyricsInPill", next.showLyricsInPill)
            putBoolean("showLyricsInExpanded", next.showLyricsInExpanded)
            putBoolean("showVisualizer", next.showVisualizer)
            putBoolean("showProgressBar", next.showProgressBar)
            putBoolean("showChargingWattage", next.showChargingWattage)
            putBoolean("showDownloads", next.showDownloads)
            putBoolean("showLockScreenBar", next.showLockScreenBar)
            putInt("swipeMode", next.swipeMode.ordinal)
            putInt("autoCollapseSec", next.autoCollapseSec)
            putBoolean("hideHeadsUp", next.hideHeadsUp)
            putBoolean("hideInBgmi", next.hideInBgmi)
            putBoolean("hideInLandscape", next.hideInLandscape)
            putString("iconBlacklist", next.iconBlacklist)
            apply()
        }
    }
}
