package com.nvadarsh.nowbar.service

import android.app.*
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.*
import androidx.savedstate.*
import com.nvadarsh.nowbar.data.*
import com.nvadarsh.nowbar.root.RootHelper
import kotlinx.coroutines.*

class NowBarOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayParams: WindowManager.LayoutParams
    private var composeView: ComposeView? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val isGameActive = mutableStateOf(false)
    private val isLandscape = mutableStateOf(false)
    private val isLocked = mutableStateOf(false)
    private val currentWattage = mutableStateOf("")

    override fun onCreate() {
        super.onCreate()
        NowBarPrefs.load(this)
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        startForegroundNotif()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        isLandscape.value = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        attachOverlay()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        serviceScope.launch {
            NowBarPrefs.config.collect { cfg ->
                applyWindowLayout(cfg, isLocked.value)
            }
        }

        serviceScope.launch {
            val km = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            while (isActive) {
                val cfg = NowBarPrefs.config.value
                val lockedNow = km.isKeyguardLocked
                if (lockedNow != isLocked.value) {
                    isLocked.value = lockedNow
                    applyWindowLayout(cfg, lockedNow)
                }
                if (cfg.hideInBgmi) {
                    val fg = RootHelper.getForegroundPackage()
                    isGameActive.value = (fg == "com.pubg.imobile" || fg == "com.tencent.ig")
                } else {
                    isGameActive.value = false
                }
                if (cfg.showChargingWattage) {
                    currentWattage.value = RootHelper.readChargingWattage()
                }
                delay(2000)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscape.value = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun attachOverlay() {
        val cfg = NowBarPrefs.config.value
        overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cfg.enableWindowBlur)
                    WindowManager.LayoutParams.FLAG_BLUR_BEHIND else 0),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cfg.pillX
            y = cfg.pillY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = if (cfg.enableWindowBlur) cfg.blurRadiusPx else 0
            }
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@NowBarOverlayService)
            setViewTreeViewModelStoreOwner(this@NowBarOverlayService)
            setViewTreeSavedStateRegistryOwner(this@NowBarOverlayService)
            setContent {
                val cfgState by NowBarPrefs.config.collectAsState()
                val activities by NowBarState.activities.collectAsState()
                val controller by NowBarState.activeController.collectAsState()
                val gameMode by isGameActive
                val land by isLandscape
                val locked by isLocked
                val watts by currentWattage

                val shouldHide = (cfgState.hideInBgmi && gameMode) ||
                    (cfgState.hideInLandscape && land) ||
                    (locked && !cfgState.showLockScreenBar)

                if (!shouldHide) {
                    val filtered = activities.filter {
                        when (it.type) {
                            "DOWNLOAD" -> cfgState.showDownloads
                            else -> true
                        }
                    }
                    NowBarPill(
                        cfg = cfgState,
                        activities = filtered,
                        wattage = if (cfgState.showChargingWattage) watts else "",
                        isLockScreen = locked,
                        onPlayPause = {
                            controller?.let {
                                if (it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING)
                                    it.transportControls.pause()
                                else
                                    it.transportControls.play()
                            }
                        },
                        onNext = { controller?.transportControls?.skipToNext() },
                        onPrev = { controller?.transportControls?.skipToPrevious() }
                    )
                }
            }
        }
        composeView = view
        windowManager.addView(view, overlayParams)
    }

    private fun applyWindowLayout(cfg: NowBarConfig, locked: Boolean) {
        val view = composeView ?: return
        if (locked && cfg.showLockScreenBar) {
            overlayParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            overlayParams.x = 0
            overlayParams.y = cfg.lockBarBottomOffset
        } else {
            overlayParams.gravity = Gravity.TOP or Gravity.START
            overlayParams.x = cfg.pillX
            overlayParams.y = cfg.pillY
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (cfg.enableWindowBlur) {
                overlayParams.flags = overlayParams.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                overlayParams.blurBehindRadius = cfg.blurRadiusPx
            } else {
                overlayParams.flags = overlayParams.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                overlayParams.blurBehindRadius = 0
            }
        }
        try {
            windowManager.updateViewLayout(view, overlayParams)
        } catch (_: Exception) { }
    }

    @Composable
    private fun NowBarPill(
        cfg: NowBarConfig,
        activities: List<LiveActivity>,
        wattage: String,
        isLockScreen: Boolean,
        onPlayPause: () -> Unit,
        onNext: () -> Unit,
        onPrev: () -> Unit
    ) {
        var expanded by remember { mutableStateOf(false) }
        var activeIndex by remember { mutableIntStateOf(0) }
        var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
        var currentLyric by remember { mutableStateOf("") }
        var livePos by remember { mutableLongStateOf(0L) }

        val active = activities.getOrNull(activeIndex.coerceIn(0, (activities.size - 1).coerceAtLeast(0)))

        LaunchedEffect(expanded, cfg.autoCollapseSec) {
            if (expanded && cfg.autoCollapseSec > 0) {
                delay(cfg.autoCollapseSec * 1000L)
                expanded = false
            }
        }

        LaunchedEffect(active?.title, active?.subtitle) {
            if (active?.type == "MEDIA" && active.title.isNotBlank()) {
                lyrics = LyricsFetcher.fetchSyncedLyrics(active.subtitle, active.title)
            } else {
                lyrics = emptyList()
                currentLyric = ""
            }
        }

        LaunchedEffect(lyrics, active?.isPlaying, active?.positionMs) {
            livePos = active?.positionMs ?: 0L
            if (active?.isPlaying == true) {
                while (isActive) {
                    if (lyrics.isNotEmpty()) {
                        currentLyric = LyricsFetcher.getCurrentLine(lyrics, livePos)
                    }
                    delay(400)
                    livePos += 400
                }
            }
        }

        val baseBg = when (cfg.bgMode) {
            BgMode.TRUE_BLACK -> Color(0xFF000000)
            BgMode.FROSTED_DARK -> Color(0xFF1E293B)
            BgMode.CUSTOM -> Color(cfg.customBgColor)
            BgMode.ADAPTIVE -> when (active?.type) {
                "MEDIA" -> Color(0xFF1A1F2C)
                "DOWNLOAD" -> Color(0xFF132A20)
                else -> Color(0xFF121216)
            }
        }.copy(alpha = cfg.bgAlpha)

        val shape = RoundedCornerShape(if (expanded) cfg.expandedCornerDp.dp else cfg.cornerRadiusDp.dp)
        val borderColor = Color.White.copy(alpha = cfg.borderAlpha)
        val accent = Color(cfg.accentColor)
        val lyricTint = Color(cfg.lyricColor)
        val textTint = Color(cfg.textColor)

        if (active == null && wattage.isBlank()) return

        Box(
            modifier = Modifier
                .clip(shape)
                .background(baseBg)
                .then(
                    if (cfg.borderWidthDp > 0f && cfg.borderAlpha > 0f)
                        Modifier.border(cfg.borderWidthDp.dp, borderColor, shape)
                    else Modifier
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .pointerInput(activities.size, cfg.swipeMode) {
                    if (cfg.swipeMode == SwipeMode.BOTH || cfg.swipeMode == SwipeMode.VERTICAL) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (activities.size > 1 && kotlin.math.abs(dragAmount) > 25) {
                                activeIndex = if (dragAmount < 0)
                                    (activeIndex + 1) % activities.size
                                else
                                    (activeIndex - 1 + activities.size) % activities.size
                            }
                        }
                    }
                }
                .pointerInput(activities.size, cfg.swipeMode) {
                    if (cfg.swipeMode == SwipeMode.BOTH || cfg.swipeMode == SwipeMode.HORIZONTAL) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            if (activities.size > 1 && kotlin.math.abs(dragAmount) > 25) {
                                activeIndex = (activeIndex + 1) % activities.size
                            }
                        }
                    }
                }
                .clickable { expanded = !expanded }
                .padding(
                    horizontal = if (expanded || isLockScreen) 16.dp else 10.dp,
                    vertical = if (expanded || isLockScreen) 12.dp else cfg.pillHeightPadDp.dp
                )
        ) {
            if (!expanded && !isLockScreen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when (active?.type) {
                            "MEDIA" -> Icons.Rounded.MusicNote
                            "DOWNLOAD" -> Icons.Rounded.Download
                            else -> Icons.Rounded.Bolt
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            active?.type == "MEDIA" && cfg.showLyricsInPill && currentLyric.isNotBlank() -> currentLyric
                            active != null -> active.title
                            else -> wattage
                        },
                        color = textTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = cfg.pillMaxWidthDp.dp)
                    )
                    if (active?.type == "MEDIA" && active.isPlaying && cfg.showVisualizer) {
                        MiniVisualizer(color = accent)
                    }
                }
            } else {
                Column(modifier = Modifier.width(if (isLockScreen) 300.dp else 260.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = active?.title ?: "Charging",
                                color = textTint,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!active?.subtitle.isNullOrBlank()) {
                                Text(
                                    text = active?.subtitle.orEmpty(),
                                    color = textTint.copy(alpha = 0.65f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (active?.type == "MEDIA" && active.isPlaying && cfg.showVisualizer) {
                            MiniVisualizer(color = accent)
                        }
                    }

                    if (cfg.showLyricsInExpanded && currentLyric.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        AnimatedContent(targetState = currentLyric, label = "lyric") { line ->
                            Text(
                                text = line,
                                color = lyricTint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (cfg.showProgressBar && active?.type == "MEDIA" && active.durationMs > 0) {
                        Spacer(Modifier.height(8.dp))
                        val frac = (livePos.toFloat() / active.durationMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                            color = accent,
                            trackColor = textTint.copy(alpha = 0.15f)
                        )
                    }

                    if (active?.type == "DOWNLOAD" && active.progress in 0..100) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { active.progress / 100f },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = accent,
                            trackColor = textTint.copy(alpha = 0.15f)
                        )
                    }

                    if (active?.type == "MEDIA") {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, null, tint = textTint)
                            }
                            IconButton(onClick = onPlayPause, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    if (active.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    null, tint = textTint
                                )
                            }
                            IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.SkipNext, null, tint = textTint)
                            }
                        }
                    }

                    if (wattage.isNotBlank() && cfg.showChargingWattage) {
                        Text(
                            text = "⚡ $wattage",
                            color = accent,
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun MiniVisualizer(color: Color) {
        val inf = rememberInfiniteTransition(label = "viz")
        val h1 by inf.animateFloat(4f, 12f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "h1")
        val h2 by inf.animateFloat(10f, 3f, infiniteRepeatable(tween(310), RepeatMode.Reverse), label = "h2")
        val h3 by inf.animateFloat(5f, 13f, infiniteRepeatable(tween(490), RepeatMode.Reverse), label = "h3")
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(14.dp)
        ) {
            listOf(h1, h2, h3).forEach { h ->
                Box(
                    Modifier
                        .width(2.5.dp)
                        .height(h.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color)
                )
            }
        }
    }

    private fun startForegroundNotif() {
        val chId = "nowbar_root_channel"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(chId, "NowBar Root", NotificationManager.IMPORTANCE_MIN)
        )
        startForeground(
            101,
            Notification.Builder(this, chId)
                .setContentTitle("NowBar Root Active")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build()
        )
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        serviceScope.cancel()
        composeView?.let { windowManager.removeView(it) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
