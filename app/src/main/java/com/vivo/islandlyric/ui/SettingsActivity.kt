package com.vivo.islandlyric.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowInsetsController
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow as BackdropShadow // fix13 补修：与 compose 的 ui.graphics.Shadow 同名，浮层阴影走别名
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.vivo.islandlyric.BuildConfig
import com.vivo.islandlyric.Const
import com.vivo.islandlyric.util.PrefsBackupCodec
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 原生 Compose 液态玻璃设置页（v1.3.6，基于 Kyant0/AndroidLiquidGlass io.github.kyant0:backdrop）：
 * - 严格作用域隔离：Compose 与 Backdrop 仅存在于本 Activity（模块独立进程），:island 宿主进程零加载；
 * - 严格耗电与流畅护栏：零无限循环动画、静止零重绘、onPause/onStop 立即收束全部弹簧动效；
 * - 完整承接全部 20 项热生效配置、实时横屏字号预览、SAF JSON 导入/导出、宿主镜像恢复与诊断日志导出。
 */
class SettingsActivity : ComponentActivity() {

    private var worldPrefs: SharedPreferences? = null
    private val uiState = SettingsUiState()
    private val pauseCallbacks = mutableListOf<() -> Unit>()

    private val uiHandler = Handler(Looper.getMainLooper())
    private var mirrorPushRunnable: Runnable? = null
    private var mirrorReplyReceiver: BroadcastReceiver? = null

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        super.onCreate(savedInstanceState)
        configureEdgeToEdgeWindow()

        syncStateFromPrefs()
        bindRemoteXposedService()

        setContent {
            CompositionLocalProvider(LocalPauseRegistry provides pauseCallbacks) {
                SettingsRootScreen(
                    state = uiState,
                    callbacks = SettingsCallbacks(
                        onMasterChanged = { checked ->
                            uiState.master = checked
                            savePrefs { putBoolean(Const.PREF_MASTER_SWITCH, checked) }
                        },
                        onHaloEnabledChanged = { checked ->
                            uiState.haloEnabled = checked
                            savePrefs { putBoolean(Const.PREF_HALO_ENABLED, checked) }
                        },
                        onHaloStyleChanged = { style ->
                            val v = style.coerceIn(Const.GLOW_STYLE_MIN, Const.GLOW_STYLE_MAX)
                            if (v != uiState.haloStyle) {
                                uiState.haloStyle = v
                                savePrefs { putInt(Const.PREF_GLOW_STYLE, v) }
                            }
                        },
                        onHaloIntensityChanged = { intensity ->
                            val v = intensity.coerceIn(Const.GLOW_INTENSITY_MIN, Const.GLOW_INTENSITY_MAX)
                            if (v != uiState.haloIntensity) {
                                uiState.haloIntensity = v
                                savePrefs { putInt(Const.PREF_GLOW_INTENSITY, v) }
                            }
                        },
                        onHaloPeriodMsChanged = { periodMs ->
                            val v = when (periodMs) {
                                Const.GLOW_PERIOD_MS_FAST, Const.GLOW_PERIOD_MS_SLOW -> periodMs
                                else -> Const.GLOW_PERIOD_MS_DEFAULT
                            }
                            if (v != uiState.haloPeriodMs) {
                                uiState.haloPeriodMs = v
                                savePrefs { putInt(Const.PREF_GLOW_PERIOD_MS, v) }
                            }
                        },
                        onHaloOuterEnabledChanged = { checked ->
                            uiState.haloOuterEnabled = checked
                            savePrefs { putBoolean(Const.PREF_GLOW_OUTER_ENABLED, checked) }
                        },
                        onHaloOrbitEnabledChanged = { checked ->
                            uiState.haloOrbitEnabled = checked
                            savePrefs { putBoolean(Const.PREF_HALO_ORBIT_ENABLED, checked) }
                        },
                        onHaloOuterLevelChanged = { level ->
                            val v = level.coerceIn(Const.HALO_OUTER_LEVEL_MIN, Const.HALO_OUTER_LEVEL_MAX)
                            if (v != uiState.haloOuterLevel) {
                                uiState.haloOuterLevel = v
                                savePrefs { putInt(Const.PREF_HALO_OUTER_LEVEL, v) }
                            }
                        },
                        onKaraokeChanged = { checked ->
                            uiState.karaoke = checked
                            savePrefs { putBoolean(Const.PREF_KARAOKE_ENABLED, checked) }
                        },
                        onLineDissolveChanged = { checked ->
                            uiState.lineDissolve = checked
                            savePrefs { putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, checked) }
                        },
                        onLyricStyleChanged = { style ->
                            val v = style.coerceIn(Const.LYRIC_STYLE_MIN, Const.LYRIC_STYLE_MAX)
                            if (v != uiState.lyricStyle) {
                                uiState.lyricStyle = v
                                savePrefs { putInt(Const.PREF_LYRIC_STYLE, v) }
                            }
                        },
                        onLineTransitionModeChanged = { mode ->
                            val v = mode.coerceIn(Const.LINE_TRANSITION_MODE_MIN, Const.LINE_TRANSITION_MODE_MAX)
                            if (v != uiState.lineTransitionMode) {
                                uiState.lineTransitionMode = v
                                savePrefs { putInt(Const.PREF_LINE_TRANSITION_MODE, v) }
                            }
                        },
                        onLandscapeModeChanged = { mode ->
                            val v = mode.coerceIn(Const.LANDSCAPE_MODE_MIN, Const.LANDSCAPE_MODE_MAX)
                            if (v != uiState.landscapeMode) {
                                uiState.landscapeMode = v
                                savePrefs { putInt(Const.PREF_LANDSCAPE_MODE, v) }
                            }
                        },
                        onInterludeDotsEnabledChanged = { checked ->
                            uiState.interludeDotsEnabled = checked
                            savePrefs { putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, checked) }
                        },
                        onDualLineLyricChanged = { checked ->
                            uiState.dualLineLyric = checked
                            savePrefs { putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, checked) }
                        },
                        onPersistentWaveChanged = { checked ->
                            uiState.persistentWave = checked
                            savePrefs { putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, checked) }
                        },
                        onShimmerLevelChanged = { level ->
                            val v = level.coerceIn(Const.SHIMMER_LEVEL_MIN, Const.SHIMMER_LEVEL_MAX)
                            // v1.4.5-fix12（Quick 审查 S3）：滑块拖动逐帧回调，值未变不重复写 prefs
                            if (v != uiState.shimmerLevel) {
                                uiState.shimmerLevel = v
                                savePrefs { putInt(Const.PREF_SHIMMER_LEVEL, v) }
                            }
                        },
                        onShimmerStyleChanged = { style ->
                            val v = style.coerceIn(Const.SHIMMER_STYLE_MIN, Const.SHIMMER_STYLE_MAX)
                            if (v != uiState.shimmerStyle) {
                                uiState.shimmerStyle = v
                                savePrefs { putInt(Const.PREF_SHIMMER_STYLE, v) }
                            }
                        },
                        onShimmerCountdownEnabledChanged = { checked ->
                            uiState.shimmerCountdownEnabled = checked
                            savePrefs { putBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, checked) }
                        },
                        onIslandShimmerEnabledChanged = { checked ->
                            uiState.islandShimmerEnabled = checked
                            savePrefs { putBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, checked) }
                        },
                        onDiagLogEnabledChanged = { checked ->
                            uiState.diagLogEnabled = checked
                            savePrefs { putBoolean(Const.PREF_DIAG_LOG_ENABLED, checked) }
                        },
                        onClearDiagLog = { clearDiagLog() },
                        onDiagDetailedChanged = { checked ->
                            uiState.diagDetailed = checked
                            savePrefs { putBoolean(Const.PREF_DIAG_DETAILED, checked) }
                        },
                        onDualLineSubSizeChanged = { spVal ->
                            val clamped = spVal.coerceIn(Const.DUAL_LINE_SUB_MIN_SP, Const.DUAL_LINE_SUB_MAX_SP)
                            uiState.dualLineSubSizeSp = clamped
                            savePrefs { putFloat(Const.PREF_DUAL_LINE_SUB_TEXT_SIZE_SP, clamped) }
                        },
                        onLyricCenterChanged = { checked ->
                            uiState.lyricCenter = checked
                            savePrefs { putBoolean(Const.PREF_LYRIC_CENTER_ALIGN, checked) }
                        },
                        onOnlineTimelineChanged = { checked ->
                            uiState.onlineTimeline = checked
                            savePrefs { putBoolean(Const.PREF_ONLINE_TIMELINE_ENABLED, checked) }
                        },
                        onLeftCenterChanged = { checked ->
                            uiState.leftCenter = checked
                            savePrefs { putBoolean(Const.PREF_LEFT_CENTER_ALIGN, checked) }
                        },
                        onScrollAutoChanged = { checked ->
                            uiState.scrollAuto = checked
                            savePrefs { putBoolean(Const.PREF_SCROLL_AUTO, checked) }
                        },
                        onScrollSpeedChanged = { factor ->
                            val v = snapFloat(factor, Const.SCROLL_SPEED_FACTOR_MIN, Const.SCROLL_SPEED_FACTOR_MAX, SPEED_STEP)
                            uiState.scrollSpeedFactor = v
                            savePrefs { putFloat(Const.PREF_SCROLL_SPEED_FACTOR, v) }
                        },
                        onTextSizeSpChanged = { sp ->
                            val v = snapFloat(sp, Const.RIGHT_LYRIC_TEXT_SIZE_MIN_SP, Const.RIGHT_LYRIC_TEXT_SIZE_MAX_SP, TEXT_SIZE_STEP)
                            uiState.textSizeSp = v
                            savePrefs { putFloat(Const.PREF_LYRIC_TEXT_SIZE_SP, v) }
                        },
                        onLyricWidthDpChanged = { dpVal ->
                            val v = dpVal.coerceIn(Const.WIDE_LYRIC_WIDTH_DP_MIN, Const.WIDE_LYRIC_WIDTH_DP_MAX)
                            uiState.lyricWidthDp = v
                            savePrefs { putInt(Const.PREF_WIDE_LYRIC_WIDTH_DP, v) }
                        },
                        onLyricLeftOffsetChanged = { dpVal ->
                            val v = snapFloat(dpVal, Const.LYRIC_LEFT_OFFSET_MIN_DP, Const.LYRIC_LEFT_OFFSET_MAX_DP, FINE_DP_STEP)
                            uiState.lyricLeftOffsetDp = v
                            savePrefs { putFloat(Const.PREF_LYRIC_LEFT_OFFSET_DP, v) }
                        },
                        onRightInsetChanged = { dpVal ->
                            val v = snapFloat(dpVal, Const.RIGHT_LYRIC_RIGHT_INSET_MIN_DP, Const.RIGHT_LYRIC_RIGHT_INSET_MAX_DP, FINE_DP_STEP)
                            uiState.rightLyricRightInsetDp = v
                            savePrefs { putFloat(Const.PREF_RIGHT_LYRIC_RIGHT_INSET_DP, v) }
                        },
                        onAlbumLeftPadChanged = { pxVal ->
                            val v = pxVal.coerceIn(Const.ALBUM_LEFT_PADDING_MIN_PX, Const.ALBUM_LEFT_PADDING_MAX_PX)
                            uiState.albumLeftPadPx = v
                            savePrefs { putInt(Const.PREF_ALBUM_LEFT_PADDING_PX, v) }
                        },
                        onLeftInfoOffsetChanged = { dpVal ->
                            val v = snapFloat(dpVal, Const.LEFT_INFO_OFFSET_MIN_DP, Const.LEFT_INFO_OFFSET_MAX_DP, FINE_DP_STEP)
                            uiState.leftInfoOffsetDp = v
                            savePrefs { putFloat(Const.PREF_LEFT_INFO_OFFSET_DP, v) }
                        },
                        onLeftInfoMarginStartChanged = { dpVal ->
                            val v = snapFloat(dpVal, Const.LEFT_INFO_MARGIN_START_MIN_DP, Const.LEFT_INFO_MARGIN_START_MAX_DP, FINE_DP_STEP)
                            uiState.leftInfoMarginStartDp = v
                            savePrefs { putFloat(Const.PREF_LEFT_INFO_MARGIN_START_DP, v) }
                        },
                        onLeftInfoRightInsetChanged = { dpVal ->
                            val v = snapFloat(dpVal, Const.LEFT_INFO_RIGHT_INSET_MIN_DP, Const.LEFT_INFO_RIGHT_INSET_MAX_DP, FINE_DP_STEP)
                            uiState.leftInfoRightInsetDp = v
                            savePrefs { putFloat(Const.PREF_LEFT_INFO_RIGHT_INSET_DP, v) }
                        },
                        onLandscapeLyricChanged = { checked ->
                            uiState.landscapeLyric = checked
                            savePrefs(pushDelayMs = 80L) { putBoolean(Const.PREF_LANDSCAPE_LYRIC_ENABLED, checked) }
                        },
                        onLandscapeTextSizeChanged = { sp ->
                            val v = snapFloat(sp, Const.LANDSCAPE_LYRIC_TEXT_SIZE_MIN_SP, Const.LANDSCAPE_LYRIC_TEXT_SIZE_MAX_SP, TEXT_SIZE_STEP)
                            uiState.landscapeTextSizeSp = v
                            savePrefs(pushDelayMs = 80L) { putFloat(Const.PREF_LANDSCAPE_LYRIC_TEXT_SIZE_SP, v) }
                        },
                        onLandscapeTopMarginChanged = { dpVal ->
                            val v = dpVal.roundToInt().toFloat()
                                .coerceIn(Const.LANDSCAPE_LYRIC_TOP_MARGIN_MIN_DP, Const.LANDSCAPE_LYRIC_TOP_MARGIN_MAX_DP)
                            uiState.landscapeTopMarginDp = v
                            savePrefs(pushDelayMs = 80L) { putFloat(Const.PREF_LANDSCAPE_LYRIC_TOP_MARGIN_DP, v) }
                        },
                        onLandscapeOffsetXChanged = { dpVal ->
                            val v = dpVal.roundToInt().toFloat()
                                .coerceIn(Const.LANDSCAPE_LYRIC_OFFSET_X_MIN_DP, Const.LANDSCAPE_LYRIC_OFFSET_X_MAX_DP)
                            uiState.landscapeOffsetXDp = v
                            savePrefs(pushDelayMs = 80L) { putFloat(Const.PREF_LANDSCAPE_LYRIC_OFFSET_X_DP, v) }
                        },
                        onApplyPreset = { presetId -> applyPreset(presetId) },
                        onThemeChanged = { themeIdx ->
                            val v = themeIdx.coerceIn(0, 2)
                            uiState.themeIndex = v
                            savePrefs { putInt(PREF_UI_THEME, v) }
                        },
                        onExportConfig = { exportConfigJson() },
                        onImportConfig = { importConfigJson() },
                        onExportDiag = { exportDiagLog() },
                        onResetDefaults = {
                            if (!uiState.moduleActive) {
                                showInactiveToast()
                            } else {
                                resetToDefaults()
                            }
                        },
                        onRestartIsland = { requestRestartIsland() }
                    )
                )
            }
        }
    }

    override fun onPause() {
        cancelAllUiAnimations()
        super.onPause()
    }

    override fun onStop() {
        cancelAllUiAnimations()
        super.onStop()
    }

    override fun onDestroy() {
        cancelAllUiAnimations()
        mirrorPushRunnable?.let { uiHandler.removeCallbacks(it) }
        mirrorPushRunnable = null
        unregisterMirrorReplyReceiver()
        super.onDestroy()
    }

    private fun bindRemoteXposedService() {
        runCatching {
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(service: XposedService) {
                    uiHandler.post {
                        if (isFinishing || isDestroyed) return@post
                        val sp = runCatching {
                            val props = service.frameworkProperties
                            if ((props and XposedService.PROP_CAP_REMOTE) == 0L) null
                            else service.getRemotePreferences(Const.PREF_FILE_NAME)
                        }.getOrNull()
                        worldPrefs = sp
                        uiState.moduleActive = sp != null
                        syncStateFromPrefs()
                        if (sp != null) {
                            if (PrefsBackupCodec.isUnconfiguredDefaultState(sp)) {
                                requestHostMirrorAutoRestore()
                            } else {
                                scheduleHostMirrorPush(immediate = true)
                            }
                        }
                    }
                }

                override fun onServiceDied(service: XposedService) {
                    uiHandler.post {
                        if (isFinishing || isDestroyed) return@post
                        worldPrefs = null
                        uiState.moduleActive = false
                    }
                }
            })
        }
    }

    private fun cancelAllUiAnimations() {
        for (cb in pauseCallbacks.toList()) {
            runCatching { cb() }
        }
    }

    @Suppress("DEPRECATION")
    private fun configureEdgeToEdgeWindow() {
        // v3 UI：设计稿为纯深色主题，不跟随系统浅色——固定深色状态栏/导航栏（白色图标）
        val isDark = true
        window.statusBarColor = AndroidColor.parseColor("#0A0C13")
        window.navigationBarColor = AndroidColor.parseColor("#0A0C13")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.decorView.post {
                val ctrl = window.insetsController ?: return@post
                val lightMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                ctrl.setSystemBarsAppearance(if (isDark) 0 else lightMask, lightMask)
            }
        }
    }

    private fun syncStateFromPrefs() {
        val sp = worldPrefs
        // v3 UI：主题配色回显
        uiState.themeIndex = (sp?.getInt(PREF_UI_THEME, 0) ?: 0).coerceIn(0, 2)
        uiState.master = sp?.getBoolean(Const.PREF_MASTER_SWITCH, true) ?: true
        uiState.haloEnabled = sp?.getBoolean(Const.PREF_HALO_ENABLED, Const.HALO_ENABLED_DEFAULT)
            ?: Const.HALO_ENABLED_DEFAULT
        uiState.haloStyle = (sp?.getInt(Const.PREF_GLOW_STYLE, Const.GLOW_STYLE_DEFAULT)
            ?: Const.GLOW_STYLE_DEFAULT)
            .coerceIn(Const.GLOW_STYLE_MIN, Const.GLOW_STYLE_MAX)
        uiState.haloIntensity = (sp?.getInt(Const.PREF_GLOW_INTENSITY, Const.GLOW_INTENSITY_DEFAULT)
            ?: Const.GLOW_INTENSITY_DEFAULT)
            .coerceIn(Const.GLOW_INTENSITY_MIN, Const.GLOW_INTENSITY_MAX)
        uiState.haloPeriodMs = when (sp?.getInt(Const.PREF_GLOW_PERIOD_MS, Const.GLOW_PERIOD_MS_DEFAULT)) {
            Const.GLOW_PERIOD_MS_FAST -> Const.GLOW_PERIOD_MS_FAST
            Const.GLOW_PERIOD_MS_SLOW -> Const.GLOW_PERIOD_MS_SLOW
            else -> Const.GLOW_PERIOD_MS_DEFAULT
        }
        uiState.haloOuterEnabled = sp?.getBoolean(Const.PREF_GLOW_OUTER_ENABLED, Const.GLOW_OUTER_ENABLED_DEFAULT)
            ?: Const.GLOW_OUTER_ENABLED_DEFAULT
        uiState.haloOrbitEnabled = sp?.getBoolean(Const.PREF_HALO_ORBIT_ENABLED, Const.HALO_ORBIT_ENABLED_DEFAULT)
            ?: Const.HALO_ORBIT_ENABLED_DEFAULT
        uiState.haloOuterLevel = (sp?.getInt(Const.PREF_HALO_OUTER_LEVEL, Const.HALO_OUTER_LEVEL_DEFAULT)
            ?: Const.HALO_OUTER_LEVEL_DEFAULT)
            .coerceIn(Const.HALO_OUTER_LEVEL_MIN, Const.HALO_OUTER_LEVEL_MAX)
        uiState.karaoke = sp?.getBoolean(Const.PREF_KARAOKE_ENABLED, Const.KARAOKE_ENABLED_DEFAULT)
            ?: Const.KARAOKE_ENABLED_DEFAULT
        uiState.lineDissolve = sp?.getBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, Const.LINE_DISSOLVE_ENABLED_DEFAULT)
            ?: Const.LINE_DISSOLVE_ENABLED_DEFAULT
        uiState.lyricStyle = (sp?.getInt(Const.PREF_LYRIC_STYLE, Const.LYRIC_STYLE_DEFAULT)
            ?: Const.LYRIC_STYLE_DEFAULT)
            .coerceIn(Const.LYRIC_STYLE_MIN, Const.LYRIC_STYLE_MAX)
        uiState.lineTransitionMode = (sp?.getInt(Const.PREF_LINE_TRANSITION_MODE, Const.LINE_TRANSITION_MODE_DEFAULT)
            ?: Const.LINE_TRANSITION_MODE_DEFAULT)
            .coerceIn(Const.LINE_TRANSITION_MODE_MIN, Const.LINE_TRANSITION_MODE_MAX)
        uiState.landscapeMode = (sp?.getInt(Const.PREF_LANDSCAPE_MODE, Const.LANDSCAPE_MODE_DEFAULT)
            ?: Const.LANDSCAPE_MODE_DEFAULT)
            .coerceIn(Const.LANDSCAPE_MODE_MIN, Const.LANDSCAPE_MODE_MAX)
        uiState.interludeDotsEnabled = sp?.getBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, Const.INTERLUDE_DOTS_ENABLED_DEFAULT)
            ?: Const.INTERLUDE_DOTS_ENABLED_DEFAULT
        uiState.dualLineLyric = sp?.getBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, Const.DUAL_LINE_LYRIC_ENABLED_DEFAULT)
            ?: Const.DUAL_LINE_LYRIC_ENABLED_DEFAULT
        uiState.persistentWave = sp?.getBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, Const.PERSISTENT_WAVE_ENABLED_DEFAULT)
            ?: Const.PERSISTENT_WAVE_ENABLED_DEFAULT
        uiState.shimmerLevel = (sp?.getInt(Const.PREF_SHIMMER_LEVEL, Const.SHIMMER_LEVEL_DEFAULT)
            ?: Const.SHIMMER_LEVEL_DEFAULT)
            .coerceIn(Const.SHIMMER_LEVEL_MIN, Const.SHIMMER_LEVEL_MAX)
        uiState.shimmerStyle = (sp?.getInt(Const.PREF_SHIMMER_STYLE, Const.SHIMMER_STYLE_DEFAULT)
            ?: Const.SHIMMER_STYLE_DEFAULT)
            .coerceIn(Const.SHIMMER_STYLE_MIN, Const.SHIMMER_STYLE_MAX)
        uiState.shimmerCountdownEnabled = sp?.getBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, Const.SHIMMER_COUNTDOWN_ENABLED_DEFAULT)
            ?: Const.SHIMMER_COUNTDOWN_ENABLED_DEFAULT
        uiState.islandShimmerEnabled = sp?.getBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, Const.ISLAND_SHIMMER_ENABLED_DEFAULT)
            ?: Const.ISLAND_SHIMMER_ENABLED_DEFAULT
        uiState.diagLogEnabled = sp?.getBoolean(Const.PREF_DIAG_LOG_ENABLED, Const.DIAG_LOG_ENABLED_DEFAULT)
            ?: Const.DIAG_LOG_ENABLED_DEFAULT
        uiState.diagDetailed = sp?.getBoolean(Const.PREF_DIAG_DETAILED, Const.DIAG_DETAILED_DEFAULT)
            ?: Const.DIAG_DETAILED_DEFAULT
        uiState.dualLineSubSizeSp = (sp?.getFloat(Const.PREF_DUAL_LINE_SUB_TEXT_SIZE_SP, Const.DUAL_LINE_SUB_TEXT_SIZE_DEFAULT_SP)
            ?: Const.DUAL_LINE_SUB_TEXT_SIZE_DEFAULT_SP)
            .coerceIn(Const.DUAL_LINE_SUB_MIN_SP, Const.DUAL_LINE_SUB_MAX_SP)
        uiState.lyricCenter = sp?.getBoolean(Const.PREF_LYRIC_CENTER_ALIGN, Const.LYRIC_CENTER_ALIGN_DEFAULT)
            ?: Const.LYRIC_CENTER_ALIGN_DEFAULT
        uiState.onlineTimeline = sp?.getBoolean(
            Const.PREF_ONLINE_TIMELINE_ENABLED,
            Const.ONLINE_TIMELINE_ENABLED_DEFAULT
        ) ?: Const.ONLINE_TIMELINE_ENABLED_DEFAULT
        uiState.leftCenter = sp?.getBoolean(Const.PREF_LEFT_CENTER_ALIGN, Const.LEFT_CENTER_ALIGN_DEFAULT)
            ?: Const.LEFT_CENTER_ALIGN_DEFAULT
        uiState.scrollAuto = sp?.getBoolean(Const.PREF_SCROLL_AUTO, Const.SCROLL_AUTO_DEFAULT)
            ?: Const.SCROLL_AUTO_DEFAULT
        uiState.scrollSpeedFactor = (sp?.getFloat(Const.PREF_SCROLL_SPEED_FACTOR, Const.SCROLL_SPEED_FACTOR_DEFAULT)
            ?: Const.SCROLL_SPEED_FACTOR_DEFAULT)
            .coerceIn(Const.SCROLL_SPEED_FACTOR_MIN, Const.SCROLL_SPEED_FACTOR_MAX)

        uiState.textSizeSp = (sp?.getFloat(Const.PREF_LYRIC_TEXT_SIZE_SP, Const.RIGHT_LYRIC_TEXT_SIZE_SP)
            ?: Const.RIGHT_LYRIC_TEXT_SIZE_SP)
            .coerceIn(Const.RIGHT_LYRIC_TEXT_SIZE_MIN_SP, Const.RIGHT_LYRIC_TEXT_SIZE_MAX_SP)
        uiState.lyricWidthDp = (sp?.getInt(Const.PREF_WIDE_LYRIC_WIDTH_DP, Const.WIDE_LYRIC_WIDTH_DP_DEFAULT)
            ?: Const.WIDE_LYRIC_WIDTH_DP_DEFAULT)
            .coerceIn(Const.WIDE_LYRIC_WIDTH_DP_MIN, Const.WIDE_LYRIC_WIDTH_DP_MAX)
        uiState.lyricLeftOffsetDp = (sp?.getFloat(Const.PREF_LYRIC_LEFT_OFFSET_DP, Const.LYRIC_LEFT_OFFSET_DEFAULT_DP)
            ?: Const.LYRIC_LEFT_OFFSET_DEFAULT_DP)
            .coerceIn(Const.LYRIC_LEFT_OFFSET_MIN_DP, Const.LYRIC_LEFT_OFFSET_MAX_DP)
        uiState.rightLyricRightInsetDp = (sp?.getFloat(Const.PREF_RIGHT_LYRIC_RIGHT_INSET_DP, Const.RIGHT_LYRIC_RIGHT_INSET_DEFAULT_DP)
            ?: Const.RIGHT_LYRIC_RIGHT_INSET_DEFAULT_DP)
            .coerceIn(Const.RIGHT_LYRIC_RIGHT_INSET_MIN_DP, Const.RIGHT_LYRIC_RIGHT_INSET_MAX_DP)
        uiState.albumLeftPadPx = (sp?.getInt(Const.PREF_ALBUM_LEFT_PADDING_PX, Const.ALBUM_LEFT_PADDING_DEFAULT_PX)
            ?: Const.ALBUM_LEFT_PADDING_DEFAULT_PX)
            .coerceIn(Const.ALBUM_LEFT_PADDING_MIN_PX, Const.ALBUM_LEFT_PADDING_MAX_PX)
        uiState.leftInfoOffsetDp = (sp?.getFloat(Const.PREF_LEFT_INFO_OFFSET_DP, Const.LEFT_INFO_OFFSET_DEFAULT_DP)
            ?: Const.LEFT_INFO_OFFSET_DEFAULT_DP)
            .coerceIn(Const.LEFT_INFO_OFFSET_MIN_DP, Const.LEFT_INFO_OFFSET_MAX_DP)
        uiState.leftInfoMarginStartDp = (sp?.getFloat(Const.PREF_LEFT_INFO_MARGIN_START_DP, Const.LEFT_INFO_MARGIN_START_DEFAULT_DP)
            ?: Const.LEFT_INFO_MARGIN_START_DEFAULT_DP)
            .coerceIn(Const.LEFT_INFO_MARGIN_START_MIN_DP, Const.LEFT_INFO_MARGIN_START_MAX_DP)
        uiState.leftInfoRightInsetDp = (sp?.getFloat(Const.PREF_LEFT_INFO_RIGHT_INSET_DP, Const.LEFT_INFO_RIGHT_INSET_DEFAULT_DP)
            ?: Const.LEFT_INFO_RIGHT_INSET_DEFAULT_DP)
            .coerceIn(Const.LEFT_INFO_RIGHT_INSET_MIN_DP, Const.LEFT_INFO_RIGHT_INSET_MAX_DP)

        uiState.landscapeLyric = sp?.getBoolean(
            Const.PREF_LANDSCAPE_LYRIC_ENABLED,
            Const.LANDSCAPE_LYRIC_ENABLED_DEFAULT
        ) ?: Const.LANDSCAPE_LYRIC_ENABLED_DEFAULT
        uiState.landscapeTextSizeSp = (sp?.getFloat(Const.PREF_LANDSCAPE_LYRIC_TEXT_SIZE_SP, Const.LANDSCAPE_LYRIC_TEXT_SIZE_DEFAULT_SP)
            ?: Const.LANDSCAPE_LYRIC_TEXT_SIZE_DEFAULT_SP)
            .coerceIn(Const.LANDSCAPE_LYRIC_TEXT_SIZE_MIN_SP, Const.LANDSCAPE_LYRIC_TEXT_SIZE_MAX_SP)
        uiState.landscapeTopMarginDp = (sp?.getFloat(Const.PREF_LANDSCAPE_LYRIC_TOP_MARGIN_DP, Const.LANDSCAPE_LYRIC_TOP_MARGIN_DEFAULT_DP)
            ?: Const.LANDSCAPE_LYRIC_TOP_MARGIN_DEFAULT_DP)
            .coerceIn(Const.LANDSCAPE_LYRIC_TOP_MARGIN_MIN_DP, Const.LANDSCAPE_LYRIC_TOP_MARGIN_MAX_DP)
        uiState.landscapeOffsetXDp = (sp?.getFloat(Const.PREF_LANDSCAPE_LYRIC_OFFSET_X_DP, Const.LANDSCAPE_LYRIC_OFFSET_X_DEFAULT_DP)
            ?: Const.LANDSCAPE_LYRIC_OFFSET_X_DEFAULT_DP)
            .coerceIn(Const.LANDSCAPE_LYRIC_OFFSET_X_MIN_DP, Const.LANDSCAPE_LYRIC_OFFSET_X_MAX_DP)
    }

    private fun resetToDefaults() {
        savePrefs(pushDelayMs = 80L) {
            putBoolean(Const.PREF_MASTER_SWITCH, true)
            putBoolean(Const.PREF_HALO_ENABLED, Const.HALO_ENABLED_DEFAULT)
            putInt(Const.PREF_GLOW_STYLE, Const.GLOW_STYLE_DEFAULT)
            putInt(Const.PREF_GLOW_INTENSITY, Const.GLOW_INTENSITY_DEFAULT)
            putInt(Const.PREF_GLOW_PERIOD_MS, Const.GLOW_PERIOD_MS_DEFAULT)
            putBoolean(Const.PREF_GLOW_OUTER_ENABLED, Const.GLOW_OUTER_ENABLED_DEFAULT)
            putBoolean(Const.PREF_HALO_ORBIT_ENABLED, Const.HALO_ORBIT_ENABLED_DEFAULT)
            putInt(Const.PREF_HALO_OUTER_LEVEL, Const.HALO_OUTER_LEVEL_DEFAULT)
            putBoolean(Const.PREF_KARAOKE_ENABLED, Const.KARAOKE_ENABLED_DEFAULT)
            putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, Const.LINE_DISSOLVE_ENABLED_DEFAULT)
            putInt(Const.PREF_LYRIC_STYLE, Const.LYRIC_STYLE_DEFAULT)
            putInt(Const.PREF_LINE_TRANSITION_MODE, Const.LINE_TRANSITION_MODE_DEFAULT)
            putInt(Const.PREF_LANDSCAPE_MODE, Const.LANDSCAPE_MODE_DEFAULT)
            putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, Const.INTERLUDE_DOTS_ENABLED_DEFAULT)
            putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, Const.DUAL_LINE_LYRIC_ENABLED_DEFAULT)
            putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, Const.PERSISTENT_WAVE_ENABLED_DEFAULT)
            putInt(Const.PREF_SHIMMER_LEVEL, Const.SHIMMER_LEVEL_DEFAULT)
            putInt(Const.PREF_SHIMMER_STYLE, Const.SHIMMER_STYLE_DEFAULT)
            putFloat(Const.PREF_DUAL_LINE_SUB_TEXT_SIZE_SP, Const.DUAL_LINE_SUB_TEXT_SIZE_DEFAULT_SP)
            putBoolean(Const.PREF_LYRIC_CENTER_ALIGN, Const.LYRIC_CENTER_ALIGN_DEFAULT)
            putBoolean(Const.PREF_LEFT_CENTER_ALIGN, Const.LEFT_CENTER_ALIGN_DEFAULT)
            putBoolean(Const.PREF_ONLINE_TIMELINE_ENABLED, Const.ONLINE_TIMELINE_ENABLED_DEFAULT)
            putBoolean(Const.PREF_LANDSCAPE_LYRIC_ENABLED, Const.LANDSCAPE_LYRIC_ENABLED_DEFAULT)
            putFloat(Const.PREF_LANDSCAPE_LYRIC_TEXT_SIZE_SP, Const.LANDSCAPE_LYRIC_TEXT_SIZE_DEFAULT_SP)
            putFloat(Const.PREF_LANDSCAPE_LYRIC_TOP_MARGIN_DP, Const.LANDSCAPE_LYRIC_TOP_MARGIN_DEFAULT_DP)
            putFloat(Const.PREF_LANDSCAPE_LYRIC_OFFSET_X_DP, Const.LANDSCAPE_LYRIC_OFFSET_X_DEFAULT_DP)
            putFloat(Const.PREF_LYRIC_TEXT_SIZE_SP, Const.RIGHT_LYRIC_TEXT_SIZE_SP)
            putInt(Const.PREF_WIDE_LYRIC_WIDTH_DP, Const.WIDE_LYRIC_WIDTH_DP_DEFAULT)
            putFloat(Const.PREF_LYRIC_LEFT_OFFSET_DP, Const.LYRIC_LEFT_OFFSET_DEFAULT_DP)
            putFloat(Const.PREF_RIGHT_LYRIC_RIGHT_INSET_DP, Const.RIGHT_LYRIC_RIGHT_INSET_DEFAULT_DP)
            putInt(Const.PREF_ALBUM_LEFT_PADDING_PX, Const.ALBUM_LEFT_PADDING_DEFAULT_PX)
            putFloat(Const.PREF_LEFT_INFO_OFFSET_DP, Const.LEFT_INFO_OFFSET_DEFAULT_DP)
            putFloat(Const.PREF_LEFT_INFO_MARGIN_START_DP, Const.LEFT_INFO_MARGIN_START_DEFAULT_DP)
            putFloat(Const.PREF_LEFT_INFO_RIGHT_INSET_DP, Const.LEFT_INFO_RIGHT_INSET_DEFAULT_DP)
            putBoolean(Const.PREF_SCROLL_AUTO, Const.SCROLL_AUTO_DEFAULT)
            putFloat(Const.PREF_SCROLL_SPEED_FACTOR, Const.SCROLL_SPEED_FACTOR_DEFAULT)
            putInt(PREF_UI_THEME, 0)
        }
        syncStateFromPrefs()
        uiState.activePreset = 3
        uiState.themeIndex = 0
        Toast.makeText(this, "已恢复默认配置", Toast.LENGTH_SHORT).show()
    }

    /**
     * v3 UI：外观预设——一次 savePrefs 批量写现有关键 pref 键，功能行为完全不变（纯 UI 层）。
     * 0 极简 / 1 轻量 / 2 克制 / 3 完整（完整 = 全部恢复 Const 默认值）。
     */
    private fun applyPreset(presetId: Int) {
        val p = presetId.coerceIn(0, 3)
        savePrefs {
            when (p) {
                0 -> {
                    putBoolean(Const.PREF_HALO_ENABLED, false)
                    putBoolean(Const.PREF_GLOW_OUTER_ENABLED, false)
                    putBoolean(Const.PREF_HALO_ORBIT_ENABLED, false)
                    putBoolean(Const.PREF_KARAOKE_ENABLED, false)
                    putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, false)
                    putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, false)
                    putBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, false)
                    putBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, false)
                    putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, false)
                    putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, false)
                }
                1 -> {
                    putBoolean(Const.PREF_HALO_ENABLED, false)
                    putBoolean(Const.PREF_GLOW_OUTER_ENABLED, false)
                    putBoolean(Const.PREF_HALO_ORBIT_ENABLED, false)
                    putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, false)
                    putBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, false)
                    putBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, false)
                    putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, false)
                    putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, false)
                    putBoolean(Const.PREF_KARAOKE_ENABLED, true)
                    putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, false)
                }
                2 -> {
                    putBoolean(Const.PREF_HALO_ENABLED, true)
                    putBoolean(Const.PREF_GLOW_OUTER_ENABLED, true)
                    putInt(Const.PREF_GLOW_PERIOD_MS, Const.GLOW_PERIOD_MS_SLOW)
                    putBoolean(Const.PREF_KARAOKE_ENABLED, true)
                    putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, true)
                    putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, true)
                    putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, true)
                    putBoolean(Const.PREF_HALO_ORBIT_ENABLED, false)
                    putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, false)
                    putBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, false)
                    putBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, false)
                }
                else -> {
                    putBoolean(Const.PREF_HALO_ENABLED, Const.HALO_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_GLOW_OUTER_ENABLED, Const.GLOW_OUTER_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_HALO_ORBIT_ENABLED, Const.HALO_ORBIT_ENABLED_DEFAULT)
                    putInt(Const.PREF_GLOW_PERIOD_MS, Const.GLOW_PERIOD_MS_DEFAULT)
                    putBoolean(Const.PREF_KARAOKE_ENABLED, Const.KARAOKE_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_DUAL_LINE_LYRIC_ENABLED, Const.DUAL_LINE_LYRIC_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_PERSISTENT_WAVE_ENABLED, Const.PERSISTENT_WAVE_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_ISLAND_SHIMMER_ENABLED, Const.ISLAND_SHIMMER_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_SHIMMER_COUNTDOWN_ENABLED, Const.SHIMMER_COUNTDOWN_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_INTERLUDE_DOTS_ENABLED, Const.INTERLUDE_DOTS_ENABLED_DEFAULT)
                    putBoolean(Const.PREF_LINE_DISSOLVE_ENABLED, Const.LINE_DISSOLVE_ENABLED_DEFAULT)
                }
            }
        }
        syncStateFromPrefs()
        uiState.activePreset = p
    }

    private fun savePrefs(pushDelayMs: Long = 350L, block: SharedPreferences.Editor.() -> Unit) {
        val sp = worldPrefs
        if (sp == null || !uiState.moduleActive) {
            showInactiveToast()
            return
        }
        runCatching {
            sp.edit().apply(block).putBoolean(Const.PREF_CONFIG_INITIALIZED, true).apply()
            scheduleHostMirrorPush(immediate = false, delayMs = pushDelayMs)
        }.onFailure {
            Toast.makeText(this, "保存失败，请先在 LSPosed 启用模块并重启", Toast.LENGTH_LONG).show()
        }
    }

    private fun showInactiveToast() {
        Toast.makeText(this, "请先在 LSPosed 启用模块并重启", Toast.LENGTH_LONG).show()
    }

    /** 应用并重启岛：先把当前配置镜像推过去，再发重启广播，岛进程自杀后由系统拉起并注入新代码 */
    private fun requestRestartIsland() {
        if (!uiState.moduleActive) {
            showInactiveToast()
            return
        }
        // 先把最新设置同步，避免重启后配置回退
        scheduleHostMirrorPush(immediate = true)
        Toast.makeText(this, "正在重启灵动岛进程…", Toast.LENGTH_SHORT).show()
        Thread {
            val result = runCatching {
                // 优先 root：force-stop 整个包，系统必然重新拉起（等效 LSPosed 强制停止）
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "am force-stop ${Const.PKG_SYSTEMUI_PLUGIN}"))
                val code = proc.waitFor()
                val err = proc.errorStream.bufferedReader().readText()
                code to err
            }.getOrElse { 999 to it.message.orEmpty() }

            val rootWorked = result.first == 0 && !result.second.contains("Permission denied", true)
            if (!rootWorked) {
                // 回退：给岛进程发广播让它自杀
                runCatching {
                    val intent = Intent(Const.ACTION_RESTART_ISLAND).apply {
                        setPackage(Const.PKG_SYSTEMUI_PLUGIN)
                        putExtra(Const.EXTRA_CALLER_PKG, Const.MODULE_PACKAGE_NAME)
                    }
                    sendBroadcast(intent)
                }
            }
            uiHandler.post {
                val msg = if (rootWorked) "已重启灵动岛，1~2 秒后恢复" else "已发送重启广播，若无反应请在 LSPosed 强制停止"
                Toast.makeText(this@SettingsActivity, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    /** v1.4.5-fix17（老大提议）：清空诊断日志——文件同进程直接截断，岛进程侧内存环/队列经 PREF_DIAG_CLEAR_AT 时间戳同步清理 */
    private fun clearDiagLog() {
        val file = File(filesDir, Const.DIAG_LOG_FILE_NAME)
        runCatching { if (file.exists()) file.writeText("") }
        savePrefs { putLong(Const.PREF_DIAG_CLEAR_AT, System.currentTimeMillis()) }
        Toast.makeText(this, "诊断日志已清空", Toast.LENGTH_SHORT).show()
    }

    private fun exportDiagLog() {
        val file = File(filesDir, Const.DIAG_LOG_FILE_NAME)
        if (!file.exists() || file.length() <= 0L) {
            Toast.makeText(this, "暂无诊断日志（播放音乐后自动记录）", Toast.LENGTH_SHORT).show()
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val createIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "island_diag_v${BuildConfig.VERSION_NAME}_$stamp.log")
        }
        val started = runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(createIntent, REQ_EXPORT_DIAG_DOC)
            true
        }.getOrDefault(false)
        if (!started) {
            shareDiagTextFallback(file)
        }
    }

    private fun exportConfigJson() {
        val sp = worldPrefs
        if (sp == null || !uiState.moduleActive) {
            showInactiveToast()
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val createIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "island_lyric_config_v${BuildConfig.VERSION_NAME}_$stamp.json")
        }
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(createIntent, REQ_EXPORT_CONFIG_DOC)
        }.onFailure { err ->
            Toast.makeText(this, "无法打开文件选择器: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun importConfigJson() {
        val sp = worldPrefs
        if (sp == null || !uiState.moduleActive) {
            showInactiveToast()
            return
        }
        val openIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
        runCatching {
            @Suppress("DEPRECATION")
            startActivityForResult(openIntent, REQ_IMPORT_CONFIG_DOC)
        }.onFailure { err ->
            Toast.makeText(this, "无法打开文件选择器: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun scheduleHostMirrorPush(immediate: Boolean, delayMs: Long = 350L) {
        val sp = worldPrefs ?: return
        if (!uiState.moduleActive) return
        mirrorPushRunnable?.let { uiHandler.removeCallbacks(it) }
        val task = Runnable {
            mirrorPushRunnable = null
            runCatching {
                val json = PrefsBackupCodec.serializeFromPrefs(sp)
                val pushIntent = Intent(Const.ACTION_PUSH_PREFS_MIRROR).apply {
                    setPackage(Const.PKG_SYSTEMUI_PLUGIN)
                    putExtra(Const.EXTRA_CALLER_PKG, Const.MODULE_PACKAGE_NAME)
                    putExtra(Const.EXTRA_MIRROR_JSON, json)
                }
                sendBroadcast(pushIntent)
            }
        }
        mirrorPushRunnable = task
        if (immediate) {
            uiHandler.post(task)
        } else {
            uiHandler.postDelayed(task, delayMs.coerceAtLeast(30L))
        }
    }

    private fun requestHostMirrorAutoRestore() {
        unregisterMirrorReplyReceiver()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Const.ACTION_REPLY_PREFS_MIRROR) return
                val json = intent.getStringExtra(Const.EXTRA_MIRROR_JSON).orEmpty()
                if (json.isBlank()) return
                val sp = worldPrefs ?: return
                if (!PrefsBackupCodec.isUnconfiguredDefaultState(sp)) {
                    unregisterMirrorReplyReceiver()
                    return
                }
                val applied = PrefsBackupCodec.parseAndApplyJson(json, sp)
                unregisterMirrorReplyReceiver()
                if (applied > 0) {
                    syncStateFromPrefs()
                    Toast.makeText(
                        this@SettingsActivity,
                        "已从宿主镜像自动恢复上次配置（$applied 项参数）",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        mirrorReplyReceiver = receiver
        val filter = IntentFilter(Const.ACTION_REPLY_PREFS_MIRROR)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(receiver, filter)
            }
            val req = Intent(Const.ACTION_REQUEST_PREFS_MIRROR).apply {
                setPackage(Const.PKG_SYSTEMUI_PLUGIN)
                putExtra(Const.EXTRA_CALLER_PKG, Const.MODULE_PACKAGE_NAME)
            }
            sendBroadcast(req)
        }.onFailure {
            unregisterMirrorReplyReceiver()
        }
    }

    private fun unregisterMirrorReplyReceiver() {
        val r = mirrorReplyReceiver ?: return
        mirrorReplyReceiver = null
        runCatching { unregisterReceiver(r) }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQ_EXPORT_DIAG_DOC -> {
                val file = File(filesDir, Const.DIAG_LOG_FILE_NAME)
                if (!file.exists()) return
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    Toast.makeText(this, "诊断日志已导出（${file.length() / 1024}KB）", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, "导出失败: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
            REQ_EXPORT_CONFIG_DOC -> {
                val sp = worldPrefs ?: return
                runCatching {
                    val json = PrefsBackupCodec.serializeFromPrefs(sp)
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(this, "设置已导出为 JSON", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, "导出设置失败: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
            REQ_IMPORT_CONFIG_DOC -> {
                val sp = worldPrefs ?: return
                runCatching {
                    val text = contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    }.orEmpty()
                    val applied = PrefsBackupCodec.parseAndApplyJson(text, sp)
                    if (applied > 0) {
                        syncStateFromPrefs()
                        scheduleHostMirrorPush(immediate = true)
                        Toast.makeText(this, "已导入设置（$applied 项参数已即时生效）", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "配置文件无效或不包含可识别参数", Toast.LENGTH_LONG).show()
                    }
                }.onFailure { err ->
                    Toast.makeText(this, "导入设置失败: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun shareDiagTextFallback(file: File) {
        runCatching {
            val text = file.readText(Charsets.UTF_8).takeLast(64 * 1024)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "VivoIslandKugouLyric 诊断日志 v${BuildConfig.VERSION_NAME}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(sendIntent, "分享诊断日志"))
        }.onFailure { err ->
            Toast.makeText(this, "分享失败: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val REQ_EXPORT_DIAG_DOC = 1409
        private const val REQ_EXPORT_CONFIG_DOC = 1410
        private const val REQ_IMPORT_CONFIG_DOC = 1411
        private const val TEXT_SIZE_STEP = 0.5f
        private const val SPEED_STEP = 0.1f
        private const val FINE_DP_STEP = 0.1f
        // v3 UI：主题配色键（§6.3 唯一允许新增的 pref，纯 UI 层）
        private const val PREF_UI_THEME = "ui_theme"
    }
}

internal class SettingsUiState {
    var moduleActive by mutableStateOf(false)
    var selectedTab by mutableIntStateOf(0)
    // v3 UI：主题配色（0=琥珀 1=极光 2=单色，纯 UI 层 pref：ui_theme）
    var themeIndex by mutableIntStateOf(0)
    // v3 UI：外观预设档位（纯 UI 回显，无独立 pref 键）
    var activePreset by mutableIntStateOf(0)

    var master by mutableStateOf(true)
    var haloEnabled by mutableStateOf(Const.HALO_ENABLED_DEFAULT)
    var haloStyle by mutableIntStateOf(Const.GLOW_STYLE_DEFAULT)
    var haloIntensity by mutableIntStateOf(Const.GLOW_INTENSITY_DEFAULT)
    var haloPeriodMs by mutableIntStateOf(Const.GLOW_PERIOD_MS_DEFAULT)
    var haloOuterEnabled by mutableStateOf(Const.GLOW_OUTER_ENABLED_DEFAULT)
    var haloOrbitEnabled by mutableStateOf(Const.HALO_ORBIT_ENABLED_DEFAULT)
    var haloOuterLevel by mutableIntStateOf(Const.HALO_OUTER_LEVEL_DEFAULT)
    var karaoke by mutableStateOf(Const.KARAOKE_ENABLED_DEFAULT)
    var lineDissolve by mutableStateOf(Const.LINE_DISSOLVE_ENABLED_DEFAULT)
    var lyricStyle by mutableIntStateOf(Const.LYRIC_STYLE_DEFAULT)
    var lineTransitionMode by mutableIntStateOf(Const.LINE_TRANSITION_MODE_DEFAULT)
    var landscapeMode by mutableIntStateOf(Const.LANDSCAPE_MODE_DEFAULT)
    var interludeDotsEnabled by mutableStateOf(Const.INTERLUDE_DOTS_ENABLED_DEFAULT)
    var dualLineLyric by mutableStateOf(Const.DUAL_LINE_LYRIC_ENABLED_DEFAULT)
    var persistentWave by mutableStateOf(Const.PERSISTENT_WAVE_ENABLED_DEFAULT)
    var shimmerLevel by mutableIntStateOf(Const.SHIMMER_LEVEL_DEFAULT)
    var shimmerStyle by mutableIntStateOf(Const.SHIMMER_STYLE_DEFAULT)
    var shimmerCountdownEnabled by mutableStateOf(Const.SHIMMER_COUNTDOWN_ENABLED_DEFAULT)
    var islandShimmerEnabled by mutableStateOf(Const.ISLAND_SHIMMER_ENABLED_DEFAULT)
    var diagLogEnabled by mutableStateOf(Const.DIAG_LOG_ENABLED_DEFAULT)
    var diagDetailed by mutableStateOf(Const.DIAG_DETAILED_DEFAULT)
    var dualLineSubSizeSp by mutableFloatStateOf(Const.DUAL_LINE_SUB_TEXT_SIZE_DEFAULT_SP)
    var lyricCenter by mutableStateOf(Const.LYRIC_CENTER_ALIGN_DEFAULT)
    var onlineTimeline by mutableStateOf(Const.ONLINE_TIMELINE_ENABLED_DEFAULT)
    var leftCenter by mutableStateOf(Const.LEFT_CENTER_ALIGN_DEFAULT)
    var scrollAuto by mutableStateOf(Const.SCROLL_AUTO_DEFAULT)
    var scrollSpeedFactor by mutableFloatStateOf(Const.SCROLL_SPEED_FACTOR_DEFAULT)

    var textSizeSp by mutableFloatStateOf(Const.RIGHT_LYRIC_TEXT_SIZE_SP)
    var lyricWidthDp by mutableIntStateOf(Const.WIDE_LYRIC_WIDTH_DP_DEFAULT)
    var lyricLeftOffsetDp by mutableFloatStateOf(Const.LYRIC_LEFT_OFFSET_DEFAULT_DP)
    var rightLyricRightInsetDp by mutableFloatStateOf(Const.RIGHT_LYRIC_RIGHT_INSET_DEFAULT_DP)
    var albumLeftPadPx by mutableIntStateOf(Const.ALBUM_LEFT_PADDING_DEFAULT_PX)
    var leftInfoOffsetDp by mutableFloatStateOf(Const.LEFT_INFO_OFFSET_DEFAULT_DP)
    var leftInfoMarginStartDp by mutableFloatStateOf(Const.LEFT_INFO_MARGIN_START_DEFAULT_DP)
    var leftInfoRightInsetDp by mutableFloatStateOf(Const.LEFT_INFO_RIGHT_INSET_DEFAULT_DP)

    var landscapeLyric by mutableStateOf(Const.LANDSCAPE_LYRIC_ENABLED_DEFAULT)
    var landscapeTextSizeSp by mutableFloatStateOf(Const.LANDSCAPE_LYRIC_TEXT_SIZE_DEFAULT_SP)
    var landscapeTopMarginDp by mutableFloatStateOf(Const.LANDSCAPE_LYRIC_TOP_MARGIN_DEFAULT_DP)
    var landscapeOffsetXDp by mutableFloatStateOf(Const.LANDSCAPE_LYRIC_OFFSET_X_DEFAULT_DP)
}

internal class SettingsCallbacks(
    val onMasterChanged: (Boolean) -> Unit,
    val onHaloEnabledChanged: (Boolean) -> Unit,
    val onHaloStyleChanged: (Int) -> Unit,
    val onHaloIntensityChanged: (Int) -> Unit,
    val onHaloPeriodMsChanged: (Int) -> Unit,
    val onHaloOuterEnabledChanged: (Boolean) -> Unit,
    val onHaloOrbitEnabledChanged: (Boolean) -> Unit,
    val onHaloOuterLevelChanged: (Int) -> Unit,
    val onKaraokeChanged: (Boolean) -> Unit,
    val onLineDissolveChanged: (Boolean) -> Unit,
    val onLyricStyleChanged: (Int) -> Unit,
    val onLineTransitionModeChanged: (Int) -> Unit,
    val onLandscapeModeChanged: (Int) -> Unit,
    val onInterludeDotsEnabledChanged: (Boolean) -> Unit,
    val onDualLineLyricChanged: (Boolean) -> Unit,
    val onPersistentWaveChanged: (Boolean) -> Unit,
    val onShimmerLevelChanged: (Int) -> Unit,
    val onShimmerStyleChanged: (Int) -> Unit,
    val onShimmerCountdownEnabledChanged: (Boolean) -> Unit,
    val onIslandShimmerEnabledChanged: (Boolean) -> Unit,
    val onDiagLogEnabledChanged: (Boolean) -> Unit,
    val onClearDiagLog: () -> Unit,
    val onDiagDetailedChanged: (Boolean) -> Unit,
    val onDualLineSubSizeChanged: (Float) -> Unit,
    val onLyricCenterChanged: (Boolean) -> Unit,
    val onOnlineTimelineChanged: (Boolean) -> Unit,
    val onLeftCenterChanged: (Boolean) -> Unit,
    val onScrollAutoChanged: (Boolean) -> Unit,
    val onScrollSpeedChanged: (Float) -> Unit,
    val onTextSizeSpChanged: (Float) -> Unit,
    val onLyricWidthDpChanged: (Int) -> Unit,
    val onLyricLeftOffsetChanged: (Float) -> Unit,
    val onRightInsetChanged: (Float) -> Unit,
    val onAlbumLeftPadChanged: (Int) -> Unit,
    val onLeftInfoOffsetChanged: (Float) -> Unit,
    val onLeftInfoMarginStartChanged: (Float) -> Unit,
    val onLeftInfoRightInsetChanged: (Float) -> Unit,
    val onLandscapeLyricChanged: (Boolean) -> Unit,
    val onLandscapeTextSizeChanged: (Float) -> Unit,
    val onLandscapeTopMarginChanged: (Float) -> Unit,
    val onLandscapeOffsetXChanged: (Float) -> Unit,
    // v3 UI：外观预设（批量写现有键）与主题配色（纯 UI pref ui_theme）
    val onApplyPreset: (Int) -> Unit,
    val onThemeChanged: (Int) -> Unit,
    val onExportConfig: () -> Unit,
    val onImportConfig: () -> Unit,
    val onExportDiag: () -> Unit,
    val onResetDefaults: () -> Unit,
    /** 应用并重启岛进程（发广播让 island 自杀，LSPosed 注入新代码） */
    val onRestartIsland: () -> Unit
)

// ═══════════════════════════════════════════════════════════════════════════
// v3 UI 重构：按设计稿 lyric-island-ui-v3.html 重建的设置页 UI 层。
// 硬约束：SettingsActivity 类主体 / SettingsUiState / SettingsCallbacks 原样保留，
// 仅重写 Composable 层；所有控件绑定现有 pref 键与回调，功能行为完全不变。
// 配色 tokens / 信息架构 / 组件样式见《浮屿UI重构交接文档》§3。
// ═══════════════════════════════════════════════════════════════════════════

/** 三套主题（琥珀 / 极光 / 单色），纯 UI 层切换，accent 立即全局生效 */
internal data class FxTheme(
    val name: String,
    val accent: Color,
    val accent2: Color,
    val accentSoft: Color
)

private val FxThemeAmber = FxTheme("琥珀", Color(0xFFFF8A3D), Color(0xFF5EEAD4), Color(0x21FF8A3D))
private val FxThemeAurora = FxTheme("极光", Color(0xFF9B8AFF), Color(0xFF57E3C4), Color(0x249B8AFF))
private val FxThemeMono = FxTheme("单色", Color(0xFFE8EAF0), Color(0xFF9BA2B0), Color(0x1CE8EAF0))
private val FxThemes = listOf(FxThemeAmber, FxThemeAurora, FxThemeMono)

// 设计稿配色 tokens（§3.1）
private val FxBg = Color(0xFF0A0C13)
private val FxBg2 = Color(0xFF0F121B)
private val FxSurface = Color(0xFF151925)
private val FxSurface2 = Color(0xFF1C2130)
private val FxLine = Color(0x16FFFFFF)
private val FxLineStrong = Color(0x29FFFFFF)
private val FxText = Color(0xFFF3F4F8)
private val FxText2 = Color(0xFFA8AEBC)
private val FxText3 = Color(0xFF727A8B)
private val FxCardBg = Color(0x06FFFFFF)
private val FxDanger = Color(0xFFFF6B6B)
private val FxGreen = Color(0xFF30D158)

private val LocalFxTheme = staticCompositionLocalOf { FxThemeAmber }

// v3 二级页编号（-1 = 无二级页）
private const val SUB_APPEARANCE = 0
private const val SUB_GLOW = 1
private const val SUB_VISUAL = 2
private const val SUB_ALIGN = 3
private const val SUB_PORTRAIT = 4
private const val SUB_LANDSCAPE = 5
private const val SUB_BACKUP = 6
private const val SUB_ABOUT = 7

private val PresetNames = listOf("极简", "轻量", "克制", "完整")
private val GlowStyleNames = listOf("双晕呼吸", "双峰流光", "液态柔融", "光波外扩", "水银折光", "双向星环")
private val LyricStyleNames = listOf("默认逐字", "极光织带", "逐字弹入", "扫光微浮", "聚光灯", "波浪弹簧", "水墨晕染")
private val LineTransitionNames = listOf("溶解", "柔焦", "散聚", "雾凝", "呼吸交融")
private val LandscapeModeNames = listOf("摘岛", "默认岛", "歌词悬浮窗")
private val ShimmerStyleNames = listOf("横扫", "呼吸", "极光", "封面色", "星点", "斜扫", "文字")

private fun subPageTitle(sub: Int): String = when (sub) {
    SUB_APPEARANCE -> "外观预设"
    SUB_GLOW -> "胶囊呼吸光圈"
    SUB_VISUAL -> "核心视觉与时间轴"
    SUB_ALIGN -> "滑动对齐"
    SUB_PORTRAIT -> "竖屏布局"
    SUB_LANDSCAPE -> "横屏模式"
    SUB_BACKUP -> "调试与重置"
    SUB_ABOUT -> "关于浮屿"
    else -> ""
}

// ─── 选择浮层请求（替代旧 PickerRequest，纯深色主题） ───

private data class FxPickerRequest(
    val title: String,
    val options: List<String>,
    val selectedIndex: Int,
    val onSelect: (Int) -> Unit,
    val optionDetails: List<String>? = null
)

private val LocalFxPickerOpener = staticCompositionLocalOf<((FxPickerRequest) -> Unit)?> { null }

// ─── 主界面：3 主导航 + 8 二级菜单 ───

@Composable
private fun SettingsRootScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks
) {
    val theme = FxThemes[state.themeIndex.coerceIn(0, 2)]
    val scrollState = rememberScrollState()
    var subPage by remember { mutableIntStateOf(-1) }
    var pickerReq by remember { mutableStateOf<FxPickerRequest?>(null) }
    val pickerTransition = remember { MutableTransitionState(false) }
    val openPicker = remember {
        { req: FxPickerRequest ->
            pickerReq = req
            pickerTransition.targetState = true
        }
    }
    val dismissPicker = remember { { pickerTransition.targetState = false } }
    // 退场动画走完才清请求，浮层有完整退场
    LaunchedEffect(pickerTransition.isIdle, pickerTransition.currentState) {
        if (pickerTransition.isIdle && !pickerTransition.currentState && pickerReq != null) {
            pickerReq = null
        }
    }
    // 返回键优先级：关浮层 > 关二级页 > 退出
    BackHandler(enabled = pickerReq != null) { dismissPicker() }
    BackHandler(enabled = pickerReq == null && subPage != -1) { subPage = -1 }

    CompositionLocalProvider(
        LocalFxTheme provides theme,
        LocalFxPickerOpener provides openPicker
    ) {
        Box(modifier = Modifier.fillMaxSize().background(FxBg)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(12.dp))
                if (subPage != -1) {
                    FxSubHeader(title = subPageTitle(subPage), onBack = { subPage = -1 })
                    Spacer(Modifier.height(10.dp))
                } else {
                    when (state.selectedTab.coerceIn(0, 2)) {
                        0 -> HomePage(state, callbacks)
                        1 -> FeaturesPage(state, callbacks) { subPage = it }
                        else -> SettingsPage(state, callbacks) { subPage = it }
                    }
                }
                when (subPage) {
                    SUB_APPEARANCE -> SubAppearancePage(state, callbacks)
                    SUB_GLOW -> SubGlowPage(state, callbacks)
                    SUB_VISUAL -> SubVisualPage(state, callbacks)
                    SUB_ALIGN -> SubAlignPage(state, callbacks)
                    SUB_PORTRAIT -> SubPortraitPage(state, callbacks)
                    SUB_LANDSCAPE -> SubLandscapePage(state, callbacks)
                    SUB_BACKUP -> SubBackupPage(state, callbacks)
                    SUB_ABOUT -> SubAboutPage()
                }
                Spacer(
                    Modifier
                        .navigationBarsPadding()
                        .height(if (subPage == -1) 96.dp else 36.dp)
                )
            }

            // 底部 tabbar（二级页隐藏，与设计稿一致）
            if (subPage == -1) {
                FxTabBar(
                    selectedTab = state.selectedTab.coerceIn(0, 2),
                    onTabSelected = { state.selectedTab = it.coerceIn(0, 2) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }

            // 选择浮层
            if (pickerReq != null || pickerTransition.currentState) {
                FxPickerOverlay(
                    request = pickerReq,
                    transitionState = pickerTransition,
                    onDismiss = dismissPicker
                )
            }
        }
    }
}

// ─── 基础组件（设计稿 §3.4 CSS → Compose） ───

@Composable
private fun FxCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(FxCardBg)
            .border(1.dp, FxLine, RoundedCornerShape(18.dp)),
        content = content
    )
}

@Composable
private fun FxDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.8.dp)
            .background(FxLine)
    )
}

@Composable
private fun FxGroupTitle(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                color = FxText3,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.14.em
            )
        )
        if (trailing != null) {
            Spacer(Modifier.width(5.dp))
            BasicText(
                text = trailing,
                style = TextStyle(color = LocalFxTheme.current.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
            )
        }
    }
}

@Composable
private fun FxMiniLabel(text: String) {
    BasicText(
        text = text,
        style = TextStyle(
            color = FxText3,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.12.em
        ),
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp)
    )
}

@Composable
private fun FxSubIntro(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = FxText2, fontSize = 11.5.sp, lineHeight = 17.sp),
        modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 4.dp)
    )
}

@Composable
private fun FxSubHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(1.dp, FxLineStrong, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            BasicText("‹", style = TextStyle(color = FxText, fontSize = 19.sp, fontWeight = FontWeight.Medium))
        }
        Spacer(Modifier.width(12.dp))
        BasicText(
            text = title,
            style = TextStyle(color = FxText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        )
    }
}

/** 药丸开关：37×21 设计比例，关 #333845 / 开 accent，白色圆点 */
@Composable
private fun FxToggle(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalFxTheme.current
    Box(
        modifier = modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(RoundedCornerShape(100))
            .background(if (checked) theme.accent else Color(0xFF333845))
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(start = 3.dp)
                .offset(x = if (checked) 17.dp else 0.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/** 分段控件：底 rgba(0,0,0,.35)，选中 surface-2 */
@Composable
private fun FxSegment(
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) FxSurface2 else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(idx) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    text = label,
                    style = TextStyle(
                        color = if (active) FxText else FxText3,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                )
            }
        }
    }
}

/** 自绘滑杆：轨道 4dp + accent 已填充段 + 白色圆点拇指（拖动 + 点按） */
@Composable
private fun FxSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalFxTheme.current
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val accent = if (enabled) theme.accent else theme.accent.copy(alpha = 0.4f)

    fun updateFromX(x: Float) {
        if (!enabled) return
        val f = (x / trackWidthPx).coerceIn(0f, 1f)
        onValueChange(valueRange.start + f * span)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .onGloballyPositioned { coords -> trackWidthPx = coords.size.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled, valueRange) {
                detectTapGestures { pos -> updateFromX(pos.x) }
            }
            .pointerInput(enabled, valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateFromX(change.position.x)
                }
            }
    ) {
        // 轨道
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.10f))
        )
        // 已填充段
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(((maxWidth.value - 16f) * fraction).dp.coerceAtLeast(0.dp))
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        // 拇指
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (((maxWidth.value - 16f) * fraction) + (8f - 9f)).dp.coerceAtLeast((-1).dp))
                .size(18.dp)
                .clip(CircleShape)
                .background(FxBg2)
                .border(2.dp, accent, CircleShape)
        )
    }
}

@Composable
private fun FxStepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, FxLineStrong, RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        BasicText(symbol, style = TextStyle(color = FxText2, fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}

// ─── 行组件 ───

@Composable
private fun FxSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = subtitle,
                    style = TextStyle(color = FxText3, fontSize = 10.5.sp, lineHeight = 14.5.sp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        FxToggle(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FxNavRow(
    icon: String,
    title: String,
    subtitle: String,
    value: String?,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalFxTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(theme.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            BasicText(icon, style = TextStyle(color = theme.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                BasicText(subtitle, style = TextStyle(color = FxText3, fontSize = 10.sp, lineHeight = 14.sp))
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            BasicText(value, style = TextStyle(color = FxText3, fontSize = 11.sp))
        }
        Spacer(Modifier.width(6.dp))
        BasicText("›", style = TextStyle(color = FxText3, fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun FxPickerRow(
    title: String,
    subtitle: String?,
    value: String,
    enabled: Boolean,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                BasicText(subtitle, style = TextStyle(color = FxText3, fontSize = 10.5.sp, lineHeight = 14.5.sp))
            }
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = value,
            style = TextStyle(
                color = LocalFxTheme.current.accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
        )
        Spacer(Modifier.width(4.dp))
        BasicText("›", style = TextStyle(color = FxText3, fontSize = 14.sp))
    }
}

@Composable
private fun FxSegmentBlock(
    title: String,
    desc: String,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        BasicText(
            text = title,
            style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        )
        Spacer(Modifier.height(2.dp))
        BasicText(desc, style = TextStyle(color = FxText3, fontSize = 10.5.sp, lineHeight = 14.5.sp))
        Spacer(Modifier.height(9.dp))
        FxSegment(options = options, selectedIndex = selectedIndex, enabled = enabled, onSelect = onSelect)
    }
}

@Composable
private fun FxSliderBlock(
    title: String,
    desc: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    val theme = LocalFxTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = title,
                style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f)
            )
            BasicText(
                text = valueText,
                style = TextStyle(color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            )
        }
        Spacer(Modifier.height(2.dp))
        BasicText(desc, style = TextStyle(color = FxText3, fontSize = 10.5.sp, lineHeight = 14.5.sp))
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FxStepButton("−", enabled) {
                onValueChange((value - step).coerceIn(valueRange.start, valueRange.endInclusive))
            }
            FxSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            FxStepButton("+", enabled) {
                onValueChange((value + step).coerceIn(valueRange.start, valueRange.endInclusive))
            }
        }
    }
}

@Composable
private fun FxActionButton(
    label: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (danger) FxDanger else FxText
    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (danger) FxDanger.copy(alpha = 0.30f) else FxLineStrong,
                RoundedCornerShape(10.dp)
            )
            .background(if (danger) FxDanger.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.04f))
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(label, style = TextStyle(color = color, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun FxAboutFoot() {
    val theme = LocalFxTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(theme.accent)
            )
            Spacer(Modifier.width(6.dp))
            BasicText("浮屿", style = TextStyle(color = FxText, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.width(3.dp))
            BasicText(
                "ISLET",
                style = TextStyle(
                    color = theme.accent.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.18.em
                )
            )
        }
        Spacer(Modifier.height(7.dp))
        BasicText(
            "让歌词，有自己的屿。",
            style = TextStyle(color = FxText3, fontSize = 9.5.sp, letterSpacing = 0.05.em)
        )
    }
}

@Composable
private fun FxTabIcon(type: Int, color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
        when (type) {
            0 -> { // 首页
                val roof = Path().apply {
                    moveTo(3f * s, 10.5f * s)
                    lineTo(12f * s, 3f * s)
                    lineTo(21f * s, 10.5f * s)
                }
                drawPath(roof, color, style = stroke)
                val body = Path().apply {
                    moveTo(5f * s, 9.5f * s)
                    lineTo(5f * s, 21f * s)
                    lineTo(19f * s, 21f * s)
                    lineTo(19f * s, 9.5f * s)
                }
                drawPath(body, color, style = stroke)
            }
            1 -> { // 功能（四宫格）
                val r = CornerRadius(1.5f * s, 1.5f * s)
                drawRoundRect(color, topLeft = Offset(3f * s, 3f * s), size = Size(7f * s, 7f * s), cornerRadius = r, style = stroke)
                drawRoundRect(color, topLeft = Offset(14f * s, 3f * s), size = Size(7f * s, 7f * s), cornerRadius = r, style = stroke)
                drawRoundRect(color, topLeft = Offset(3f * s, 14f * s), size = Size(7f * s, 7f * s), cornerRadius = r, style = stroke)
                drawRoundRect(color, topLeft = Offset(14f * s, 14f * s), size = Size(7f * s, 7f * s), cornerRadius = r, style = stroke)
            }
            else -> { // 设置（齿轮：中心圆 + 8 根辐条）
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color, radius = 3.2f * s, center = c, style = stroke)
                for (i in 0..7) {
                    val angle = Math.PI / 4.0 * i
                    val dx = kotlin.math.cos(angle).toFloat()
                    val dy = kotlin.math.sin(angle).toFloat()
                    drawLine(
                        color,
                        start = Offset(c.x + dx * 6.2f * s, c.y + dy * 6.2f * s),
                        end = Offset(c.x + dx * 9.2f * s, c.y + dy * 9.2f * s),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun FxTabBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalFxTheme.current
    val tabs = listOf("首页", "功能", "设置")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .background(Color(0xFF0A0C13).copy(alpha = 0.94f))
            .border(width = 0.8.dp, color = FxLine)
    ) {
        tabs.forEachIndexed { idx, label ->
            val active = idx == selectedTab
            val color = if (active) theme.accent else FxText3
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onTabSelected(idx) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                FxTabIcon(type = idx, color = color)
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = label,
                    style = TextStyle(
                        color = color,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                )
            }
        }
    }
}

// ─── 首页 ───

@Composable
private fun HomePage(state: SettingsUiState, cb: SettingsCallbacks) {
    val theme = LocalFxTheme.current
    // app head
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(id = com.vivo.islandlyric.R.mipmap.ic_launcher),
            contentDescription = null,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText("浮屿", style = TextStyle(color = FxText, fontSize = 19.sp, fontWeight = FontWeight.Bold))
            BasicText(
                "ISLET",
                style = TextStyle(color = theme.accent, fontSize = 9.sp, letterSpacing = 0.18.em, fontWeight = FontWeight.SemiBold)
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(100))
                .background(if (state.moduleActive) FxGreen.copy(alpha = 0.12f) else FxDanger.copy(alpha = 0.12f))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (state.moduleActive) FxGreen else FxDanger)
            )
            Spacer(Modifier.width(5.dp))
            BasicText(
                text = if (state.moduleActive) "运行中" else "未激活",
                style = TextStyle(
                    color = if (state.moduleActive) FxGreen else FxDanger,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }

    Spacer(Modifier.height(16.dp))

    // info-card
    FxCard {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = "V${BuildConfig.VERSION_NAME}",
                    style = TextStyle(color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Row {
                        BasicText("浮屿", style = TextStyle(color = FxText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold))
                        Spacer(Modifier.width(3.dp))
                        BasicText(
                            "ISLET",
                            style = TextStyle(color = theme.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            BasicText(
                "我好像丢失了什么，但是又好像从未拥有过",
                style = TextStyle(color = FxText2, fontSize = 12.sp, lineHeight = 18.sp)
            )
            BasicText(
                "It's like I've lost something, but it's like I never had it.",
                style = TextStyle(color = FxText3, fontSize = 9.5.sp, lineHeight = 14.sp)
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        "模块总开关",
                        style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(Modifier.height(2.dp))
                    Row {
                        BasicText(
                            "注入系统界面进程 · ",
                            style = TextStyle(color = FxText3, fontSize = 10.sp)
                        )
                        BasicText(
                            if (state.moduleActive) "当前运行中" else "未在 LSPosed 激活",
                            style = TextStyle(
                                color = if (state.moduleActive) theme.accent2 else FxDanger,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                FxToggle(
                    checked = state.master,
                    enabled = state.moduleActive,
                    onCheckedChange = cb.onMasterChanged
                )
            }
        }
    }

    FxGroupTitle("已适配播放器", trailing = "6 个")
    FxCard {
        FxPlayerRow(
            name = "酷狗音乐",
            glyph = "狗",
            c1 = Color(0xFF2CA8F0),
            c2 = Color(0xFF5EC8FF)
        )
        FxDivider()
        FxPlayerRow(
            name = "汽水音乐",
            glyph = "汽",
            c1 = Color(0xFFFF5E7E),
            c2 = Color(0xFFFF9EB5)
        )
        FxDivider()
        FxPlayerRow(
            name = "网易云音乐",
            glyph = "云",
            c1 = Color(0xFFC20C0C),
            c2 = Color(0xFFE85A4F)
        )
        FxDivider()
        FxPlayerRow(
            name = "QQ音乐",
            glyph = "Q",
            c1 = Color(0xFF1ECD8C),
            c2 = Color(0xFF31C27C)
        )
        FxDivider()
        FxPlayerRow(
            name = "vivo i音乐",
            glyph = "i",
            c1 = Color(0xFF3D5AFE),
            c2 = Color(0xFF7B8CFF)
        )
        FxDivider()
        FxPlayerRow(
            name = "酷我音乐",
            glyph = "酷",
            c1 = Color(0xFFFF7E29),
            c2 = Color(0xFFFFA45E)
        )
        BasicText(
            "新播放器为通用媒体会话歌词源，歌词来自在线曲库匹配",
            style = TextStyle(color = FxText3, fontSize = 10.sp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
        )
    }

    FxAboutFoot()
}

@Composable
private fun FxPlayerRow(name: String, glyph: String, c1: Color, c2: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Brush.verticalGradient(listOf(c1, c2))),
            contentAlignment = Alignment.Center
        ) {
            BasicText(glyph, style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(name, style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(1.dp))
            BasicText("歌词源正常 · 已连接", style = TextStyle(color = FxText3, fontSize = 10.sp))
        }
        BasicText(
            "已启用",
            style = TextStyle(
                color = LocalFxTheme.current.accent2,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

// ─── 功能页 ───

@Composable
private fun FeaturesPage(state: SettingsUiState, cb: SettingsCallbacks, openSub: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText("功能", style = TextStyle(color = FxText, fontSize = 20.sp, fontWeight = FontWeight.Bold))
            BasicText(
                "FEATURES",
                style = TextStyle(color = FxText3, fontSize = 9.sp, letterSpacing = 0.2.em, fontWeight = FontWeight.SemiBold)
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(100))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(LocalFxTheme.current.accent))
            Spacer(Modifier.width(5.dp))
            BasicText("6 组设置", style = TextStyle(color = FxText2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold))
        }
    }
    Spacer(Modifier.height(6.dp))
    FxSubIntro("所有设置均为即时生效。")

    FxGroupTitle("外观与视觉")
    FxCard {
        FxNavRow(
            icon = "◐",
            title = "外观预设",
            subtitle = "显示风格 · 极简/轻量/克制/完整",
            value = PresetNames.getOrElse(state.activePreset.coerceIn(0, 3)) { "极简" },
            enabled = state.moduleActive
        ) { openSub(SUB_APPEARANCE) }
        FxDivider()
        FxNavRow(
            icon = "✺",
            title = "胶囊呼吸光圈",
            subtitle = "风格 · 强度 · 周期 · 外圈",
            value = "7 项",
            enabled = state.moduleActive
        ) { openSub(SUB_GLOW) }
        FxDivider()
        FxNavRow(
            icon = "◉",
            title = "核心视觉与时间轴",
            subtitle = "染色 · 溶解 · 流光 · 诊断",
            value = "15 项",
            enabled = state.moduleActive
        ) { openSub(SUB_VISUAL) }
    }

    FxGroupTitle("布局与对齐")
    FxCard {
        FxNavRow(
            icon = "≣",
            title = "滑动对齐",
            subtitle = "对齐方式 · 滚动速度倍率",
            value = "4 项",
            enabled = state.moduleActive
        ) { openSub(SUB_ALIGN) }
        FxDivider()
        FxNavRow(
            icon = "▯",
            title = "竖屏布局",
            subtitle = "字号 · 宽度 · 左右偏移 · 边距",
            value = "8 项",
            enabled = state.moduleActive
        ) { openSub(SUB_PORTRAIT) }
        FxDivider()
        FxNavRow(
            icon = "▭",
            title = "横屏模式",
            subtitle = "悬浮歌词 · 字号预览 · 位置微调",
            value = "4 项",
            enabled = state.moduleActive
        ) { openSub(SUB_LANDSCAPE) }
    }

    FxAboutFoot()
}

// ─── 设置页 ───

@Composable
private fun SettingsPage(state: SettingsUiState, cb: SettingsCallbacks, openSub: (Int) -> Unit) {
    val theme = LocalFxTheme.current
    val open = LocalFxPickerOpener.current
    Column {
        BasicText("设置", style = TextStyle(color = FxText, fontSize = 20.sp, fontWeight = FontWeight.Bold))
        BasicText(
            "PREFERENCES",
            style = TextStyle(color = FxText3, fontSize = 9.sp, letterSpacing = 0.2.em, fontWeight = FontWeight.SemiBold)
        )
    }

    FxGroupTitle("通用")
    FxCard {
        FxNavRow(
            icon = "◐",
            title = "主题配色",
            subtitle = "琥珀 / 极光 / 单色",
            value = FxThemes.getOrElse(state.themeIndex.coerceIn(0, 2)) { FxThemeAmber }.name,
            enabled = true
        ) {
            open?.invoke(
                FxPickerRequest(
                    title = "主题配色",
                    options = listOf("琥珀", "极光", "单色"),
                    selectedIndex = state.themeIndex.coerceIn(0, 2),
                    onSelect = { cb.onThemeChanged(it) }
                )
            )
        }
    }

    FxGroupTitle("其他")
    FxCard {
        FxNavRow(
            icon = "⤓",
            title = "调试与重置",
            subtitle = "导入导出 · 诊断日志 · 恢复默认",
            value = null,
            enabled = true
        ) { openSub(SUB_BACKUP) }
        FxDivider()
        FxNavRow(
            icon = "ⓘ",
            title = "关于浮屿",
            subtitle = "版本 · 授权 · 开源许可",
            value = "V${BuildConfig.VERSION_NAME}",
            enabled = true
        ) { openSub(SUB_ABOUT) }
    }

    FxAboutFoot()
}

// ─── 二级 1：外观预设 ───

@Composable
private fun SubAppearancePage(state: SettingsUiState, cb: SettingsCallbacks) {
    FxSubIntro("一键切换视觉风格，功能不受影响。")
    FxMiniLabel("显示风格")
    FxCard {
        FxSegmentBlock(
            title = "显示风格",
            desc = "极简/轻量最省电；完整动效为原样。仅切换视觉，不动歌词与汽水适配。",
            options = PresetNames,
            selectedIndex = state.activePreset.coerceIn(0, 3),
            enabled = state.moduleActive,
            onSelect = { cb.onApplyPreset(it) }
        )
    }
}

// ─── 二级 2：胶囊呼吸光圈 ───

@Composable
private fun SubGlowPage(state: SettingsUiState, cb: SettingsCallbacks) {
    val open = LocalFxPickerOpener.current
    FxSubIntro("独立于流光；仅宽态播放 + 亮屏运行，30fps 节流，暂停与息屏零帧回调。")
    val gate = state.moduleActive && state.haloEnabled

    FxMiniLabel("开关")
    FxCard {
        FxSwitchRow("呼吸光圈", null, state.haloEnabled, state.moduleActive, cb.onHaloEnabledChanged)
    }

    FxMiniLabel("光圈风格")
    FxCard {
        FxPickerRow(
            title = "光圈风格",
            subtitle = "6 套内外双星光效，按封面主色动态配色（切歌 400ms 平滑过渡）",
            value = GlowStyleNames.getOrElse(state.haloStyle) { "" },
            enabled = gate
        ) {
            open?.invoke(
                FxPickerRequest("光圈风格", GlowStyleNames, state.haloStyle, cb.onHaloStyleChanged)
            )
        }
    }

    FxMiniLabel("光圈强度")
    FxCard {
        FxSegmentBlock(
            title = "光圈强度",
            desc = "三档分段（默认淡），内漫射严格克制以保障歌词可读性。",
            options = listOf("淡", "中", "亮"),
            selectedIndex = state.haloIntensity.coerceIn(0, 2),
            enabled = gate,
            onSelect = cb.onHaloIntensityChanged
        )
    }

    FxMiniLabel("光圈周期")
    FxCard {
        FxSegmentBlock(
            title = "光圈周期",
            desc = "光环单圈流动或呼吸周期，默认 4s。",
            options = listOf("2.5s", "4s", "6s"),
            selectedIndex = when (state.haloPeriodMs) {
                Const.GLOW_PERIOD_MS_FAST -> 0
                Const.GLOW_PERIOD_MS_SLOW -> 2
                else -> 1
            },
            enabled = gate,
            onSelect = { idx ->
                val period = when (idx) {
                    0 -> Const.GLOW_PERIOD_MS_FAST
                    2 -> Const.GLOW_PERIOD_MS_SLOW
                    else -> Const.GLOW_PERIOD_MS_DEFAULT
                }
                cb.onHaloPeriodMsChanged(period)
            }
        )
    }

    FxMiniLabel("外圈光晕")
    FxCard {
        FxSwitchRow(
            "外圈光晕",
            "单独控制胶囊外缘柔光（外扩 5~14px）；关闭后仅保留内组光边与上下内漫射。",
            state.haloOuterEnabled, gate, cb.onHaloOuterEnabledChanged
        )
        FxDivider()
        FxSegmentBlock(
            title = "外圈亮度",
            desc = "五档渐进同步调节内外光晕亮度（0.85x~1.35x），默认标准。",
            options = listOf("弱", "标准", "增强", "较强", "最强"),
            selectedIndex = state.haloOuterLevel.coerceIn(0, 4),
            enabled = gate,
            onSelect = cb.onHaloOuterLevelChanged
        )
    }

    FxMiniLabel("环绕光效")
    FxCard {
        FxSwitchRow(
            "环绕光效",
            "关闭后只保留静态光晕（对「双晕呼吸」「光波外扩」无影响）。",
            state.haloOrbitEnabled, gate, cb.onHaloOrbitEnabledChanged
        )
    }
}

// ─── 二级 3：核心视觉与时间轴 ───

@Composable
private fun SubVisualPage(state: SettingsUiState, cb: SettingsCallbacks) {
    val open = LocalFxPickerOpener.current

    FxGroupTitle("逐字与时间轴")
    FxCard {
        FxSwitchRow(
            "主行染色（卡拉 OK 逐字变色）",
            "开启为封面色逐字变色；关闭恢复纯白高亮（单行/双行适用）。",
            state.karaoke, state.moduleActive, cb.onKaraokeChanged
        )
        FxDivider()
        FxSwitchRow(
            "换行溶解过渡",
            "切句时 300ms 柔体溶解与上推过渡，单行/双行适用。",
            state.lineDissolve, state.moduleActive, cb.onLineDissolveChanged
        )
        FxDivider()
        FxPickerRow(
            "歌词动态样式",
            "7 套落波主动效，非默认改 30fps。",
            LyricStyleNames.getOrElse(state.lyricStyle) { "" },
            state.moduleActive
        ) {
            open?.invoke(FxPickerRequest("歌词动态样式", LyricStyleNames, state.lyricStyle, cb.onLyricStyleChanged))
        }
        FxDivider()
        FxPickerRow(
            "换行过渡效果",
            "切句时新旧两行的交接方式（需开启换行溶解）。",
            LineTransitionNames.getOrElse(state.lineTransitionMode) { "" },
            state.moduleActive && state.lineDissolve
        ) {
            open?.invoke(
                FxPickerRequest(
                    "换行过渡效果", LineTransitionNames, state.lineTransitionMode, cb.onLineTransitionModeChanged,
                    optionDetails = listOf(
                        "旧行散焦上浮淡出",
                        "旧行糊化淡出，新行由糊变清",
                        "旧句逐字散开、新句逐字聚拢；双行时两行交替轮换",
                        "新旧两行在雾中交接",
                        "两行同位，一呼一吸交叠"
                    )
                )
            )
        }
        FxDivider()
        FxPickerRow(
            "锁屏时",
            "锁屏时岛的去向。",
            LandscapeModeNames.getOrElse(state.landscapeMode) { "" },
            state.moduleActive
        ) {
            open?.invoke(
                FxPickerRequest(
                    "锁屏时", LandscapeModeNames, state.landscapeMode, cb.onLandscapeModeChanged,
                    optionDetails = listOf(
                        "藏起原厂岛；开了悬浮歌词时以悬浮歌词显示",
                        "交还原厂岛显示，不显示悬浮歌词",
                        "岛在时照常显示岛内歌词，岛不在时显示悬浮歌词"
                    )
                )
            )
        }
        FxDivider()
        FxSwitchRow(
            "在线歌词时间轴（KRC / LRC）",
            "按需直连酷狗主源 + LRCLIB 查询（本地缓存）；关闭后零联网仅本地学习。",
            state.onlineTimeline, state.moduleActive, cb.onOnlineTimelineChanged
        )
    }

    FxGroupTitle("双行与声浪")
    FxCard {
        FxSwitchRow(
            "双行歌词预览",
            "命中在线时间轴时主行下方预览下一句；长间奏与末句自动退回单行居中。",
            state.dualLineLyric, state.moduleActive, cb.onDualLineLyricChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "次行预览字号",
            desc = "范围 6.5sp ~ 11.5sp，默认 7.8sp（仅双行模式生效，支持实时热调节）。",
            valueText = String.format(Locale.US, "%.1f sp", state.dualLineSubSizeSp),
            value = state.dualLineSubSizeSp,
            valueRange = Const.DUAL_LINE_SUB_MIN_SP..Const.DUAL_LINE_SUB_MAX_SP,
            step = 0.1f,
            enabled = state.moduleActive && state.dualLineLyric,
            onValueChange = cb.onDualLineSubSizeChanged
        )
        FxDivider()
        FxSwitchRow(
            "歌词常驻声浪",
            "单行/双行均可独立开启，最右侧常驻声浪并自动递进歌词宽度。",
            state.persistentWave, state.moduleActive, cb.onPersistentWaveChanged
        )
    }

    FxGroupTitle("流光")
    FxCard {
        FxSliderBlock(
            title = "前奏流光强度",
            desc = "长前奏（≥28 秒）倒计时区域的流光亮度，三档自选，间歇不启用流光。",
            valueText = when (state.shimmerLevel) {
                1 -> "中"
                2 -> "亮"
                else -> "淡"
            },
            value = state.shimmerLevel.toFloat(),
            valueRange = Const.SHIMMER_LEVEL_MIN.toFloat()..Const.SHIMMER_LEVEL_MAX.toFloat(),
            step = 1f,
            enabled = state.moduleActive,
            onValueChange = { cb.onShimmerLevelChanged(it.roundToInt()) }
        )
        FxDivider()
        FxPickerRow(
            "前奏流光样式",
            "点选切换，强度档位对每种样式都生效；仅长前奏倒计时段显示。",
            ShimmerStyleNames.getOrElse(state.shimmerStyle) { "" },
            state.moduleActive
        ) {
            open?.invoke(FxPickerRequest("前奏流光样式", ShimmerStyleNames, state.shimmerStyle, cb.onShimmerStyleChanged))
        }
        FxDivider()
        FxSwitchRow(
            "倒计时流光",
            "长前奏（≥28 秒）倒计时区域的流光，样式与强度用上方设置。",
            state.shimmerCountdownEnabled, state.moduleActive, cb.onShimmerCountdownEnabledChanged
        )
        FxDivider()
        FxSwitchRow(
            "整岛流光",
            "流光铺满整个宽形态，在歌词间流动，与倒计时流光可同时开；倒计时亮时右半边自动让位。",
            state.islandShimmerEnabled, state.moduleActive, cb.onIslandShimmerEnabledChanged
        )
    }
}

// ─── 二级 4：滑动对齐 ───

@Composable
private fun SubAlignPage(state: SettingsUiState, cb: SettingsCallbacks) {
    FxSubIntro("歌词滚动节奏与文本对齐方式。")

    FxGroupTitle("对齐方式")
    FxCard {
        FxSwitchRow(
            "短歌名/歌手居中",
            "开启时左翼短文本水平居中，关闭则左对齐；超宽滚动时自动左起。",
            state.leftCenter, state.moduleActive, cb.onLeftCenterChanged
        )
        FxDivider()
        FxSwitchRow(
            "右侧歌词居中对齐",
            "关闭靠左对齐，开启后单行与双行主/次歌词短文本均水平居中。",
            state.lyricCenter, state.moduleActive, cb.onLyricCenterChanged
        )
    }

    FxGroupTitle("滚动节奏")
    FxCard {
        FxSwitchRow(
            "按歌自适应滚动时长",
            "优先使用时间轴真实行时长；无时间轴按附近 6 句中位长度计算。",
            state.scrollAuto, state.moduleActive, cb.onScrollAutoChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "滚动速度倍率",
            desc = "范围 0.5x ~ 2.0x，默认 1.0x（仅影响滚动位移，不改变歌词进度）。",
            valueText = String.format(Locale.US, "%.1f x", state.scrollSpeedFactor),
            value = state.scrollSpeedFactor,
            valueRange = Const.SCROLL_SPEED_FACTOR_MIN..Const.SCROLL_SPEED_FACTOR_MAX,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onScrollSpeedChanged
        )
    }
}

// ─── 二级 5：竖屏布局 ───

@Composable
private fun SubPortraitPage(state: SettingsUiState, cb: SettingsCallbacks) {
    FxSubIntro("宽形态下的字号、边距与位置微调，数值实时生效。")

    FxGroupTitle("右侧歌词区（字号与边距）")
    FxCard {
        FxSliderBlock(
            title = "宽形态歌词字号",
            desc = "范围 10.0 ~ 16.0 sp，默认 12.0 sp。",
            valueText = String.format(Locale.US, "%.1f sp", state.textSizeSp),
            value = state.textSizeSp,
            valueRange = Const.RIGHT_LYRIC_TEXT_SIZE_MIN_SP..Const.RIGHT_LYRIC_TEXT_SIZE_MAX_SP,
            step = 0.5f,
            enabled = state.moduleActive,
            onValueChange = cb.onTextSizeSpChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "歌词区基准宽度",
            desc = "范围 52 ~ 95 dp（约 91dp 时满撑整屏幕宽度）。",
            valueText = "${state.lyricWidthDp} dp",
            value = state.lyricWidthDp.toFloat(),
            valueRange = Const.WIDE_LYRIC_WIDTH_DP_MIN.toFloat()..Const.WIDE_LYRIC_WIDTH_DP_MAX.toFloat(),
            step = 1f,
            enabled = state.moduleActive,
            onValueChange = { cb.onLyricWidthDpChanged(it.roundToInt()) }
        )
        FxDivider()
        FxSliderBlock(
            title = "右侧歌词左端偏移",
            desc = "范围 -35 ~ +30 dp，默认 +1.2dp（正值远离挖孔、负值向左挖孔）。",
            valueText = formatSignedDp(state.lyricLeftOffsetDp),
            value = state.lyricLeftOffsetDp,
            valueRange = Const.LYRIC_LEFT_OFFSET_MIN_DP..Const.LYRIC_LEFT_OFFSET_MAX_DP,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLyricLeftOffsetChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "右侧歌词右端内缩",
            desc = "范围 0.0 ~ 20.0 dp，默认 2.3dp（歌词右端距屏幕右缘的留白）。",
            valueText = String.format(Locale.US, "%.1f dp", state.rightLyricRightInsetDp),
            value = state.rightLyricRightInsetDp,
            valueRange = Const.RIGHT_LYRIC_RIGHT_INSET_MIN_DP..Const.RIGHT_LYRIC_RIGHT_INSET_MAX_DP,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onRightInsetChanged
        )
    }

    FxGroupTitle("左侧专辑图与歌名区")
    FxCard {
        FxSliderBlock(
            title = "专辑图左边距",
            desc = "范围 0 ~ 40 px，步进 1，默认 14px。",
            valueText = "${state.albumLeftPadPx} px",
            value = state.albumLeftPadPx.toFloat(),
            valueRange = Const.ALBUM_LEFT_PADDING_MIN_PX.toFloat()..Const.ALBUM_LEFT_PADDING_MAX_PX.toFloat(),
            step = 1f,
            enabled = state.moduleActive,
            onValueChange = { cb.onAlbumLeftPadChanged(it.roundToInt()) }
        )
        FxDivider()
        FxSliderBlock(
            title = "歌名块横向偏移",
            desc = "范围 -20 ~ +20 dp，默认 0.0dp（歌名横向偏移）。",
            valueText = formatSignedDp(state.leftInfoOffsetDp),
            value = state.leftInfoOffsetDp,
            valueRange = Const.LEFT_INFO_OFFSET_MIN_DP..Const.LEFT_INFO_OFFSET_MAX_DP,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLeftInfoOffsetChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "歌名左右间距",
            desc = "范围 -6 ~ +20 dp，默认 4.0dp。",
            valueText = formatSignedDp(state.leftInfoMarginStartDp),
            value = state.leftInfoMarginStartDp,
            valueRange = Const.LEFT_INFO_MARGIN_START_MIN_DP..Const.LEFT_INFO_MARGIN_START_MAX_DP,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLeftInfoMarginStartChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "歌名右端内缩",
            desc = "范围 -20 ~ +24 dp，默认 4.0dp（正值收窄右边、负值右扩）。",
            valueText = formatSignedDp(state.leftInfoRightInsetDp),
            value = state.leftInfoRightInsetDp,
            valueRange = Const.LEFT_INFO_RIGHT_INSET_MIN_DP..Const.LEFT_INFO_RIGHT_INSET_MAX_DP,
            step = 0.1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLeftInfoRightInsetChanged
        )
    }
}

// ─── 二级 6：横屏模式 ───

@Composable
private fun SubLandscapePage(state: SettingsUiState, cb: SettingsCallbacks) {
    FxSubIntro("横屏 / 游戏场景下的悬浮歌词与位置微调，热生效。")

    FxGroupTitle("悬浮开关与字号")
    FxCard {
        FxSwitchRow(
            "横屏/游戏顶部悬浮歌词",
            "横屏全屏且原岛隐藏时出现，纯文字 + 柔阴影、完全触摸穿透，切竖屏无缝交回。",
            state.landscapeLyric, state.moduleActive, cb.onLandscapeLyricChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "横屏歌词字号（实时预览）",
            desc = "范围 9.0 ~ 24.0 sp，默认 13.0 sp。",
            valueText = String.format(Locale.US, "%.1f sp", state.landscapeTextSizeSp),
            value = state.landscapeTextSizeSp,
            valueRange = Const.LANDSCAPE_LYRIC_TEXT_SIZE_MIN_SP..Const.LANDSCAPE_LYRIC_TEXT_SIZE_MAX_SP,
            step = 0.5f,
            enabled = state.moduleActive,
            onValueChange = cb.onLandscapeTextSizeChanged
        )
        // 实时预览（设计稿 live-preview）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(FxBg)
                .border(0.8.dp, FxLine, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(
                text = "你摘下这世界上走得最慢的表",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = Color(0xD7FFFFFF),
                    fontSize = state.landscapeTextSizeSp.sp,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = Color(0x99000000),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f
                    )
                )
            )
        }
    }

    FxGroupTitle("横屏位置微调（热生效）")
    FxCard {
        FxSliderBlock(
            title = "距顶部距离",
            desc = "范围 0 ~ 120 dp，默认 6dp（向下微调避开游戏顶栏或挖孔）。",
            valueText = "${state.landscapeTopMarginDp.roundToInt()} dp",
            value = state.landscapeTopMarginDp,
            valueRange = Const.LANDSCAPE_LYRIC_TOP_MARGIN_MIN_DP..Const.LANDSCAPE_LYRIC_TOP_MARGIN_MAX_DP,
            step = 1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLandscapeTopMarginChanged
        )
        FxDivider()
        FxSliderBlock(
            title = "水平偏移",
            desc = "范围 -160 ~ +160 dp，默认 0dp（居中；负值左移、正值右移）。",
            valueText = "${state.landscapeOffsetXDp.roundToInt()} dp",
            value = state.landscapeOffsetXDp,
            valueRange = Const.LANDSCAPE_LYRIC_OFFSET_X_MIN_DP..Const.LANDSCAPE_LYRIC_OFFSET_X_MAX_DP,
            step = 1f,
            enabled = state.moduleActive,
            onValueChange = cb.onLandscapeOffsetXChanged
        )
    }
}

// ─── 二级 7：调试与重置 ───

@Composable
private fun SubBackupPage(state: SettingsUiState, cb: SettingsCallbacks) {
    var showRestartConfirm by remember { mutableStateOf(false) }

    FxGroupTitle("应用新版本")
    FxCard {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            BasicText(
                "安装新版后点这里让改动立即生效，无需重启手机。仅重启灵动岛进程，1~2 秒恢复。",
                style = TextStyle(color = FxText2, fontSize = 11.sp, lineHeight = 16.sp)
            )
            Spacer(Modifier.height(12.dp))
            FxActionButton(
                label = "应用并重启岛",
                enabled = state.moduleActive,
                onClick = { showRestartConfirm = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showRestartConfirm) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(enabled = false, onClick = {}),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FxSurface)
                    .border(1.dp, FxLineStrong, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                BasicText("重启灵动岛？", style = TextStyle(color = FxText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(10.dp))
                BasicText(
                    "会让灵动岛消失约 1~2 秒后自动恢复，用来加载刚装的新版本。正在播放的音乐不会中断。",
                    style = TextStyle(color = FxText2, fontSize = 12.sp, lineHeight = 18.sp)
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FxActionButton(
                        label = "取消",
                        onClick = { showRestartConfirm = false },
                        modifier = Modifier.weight(1f)
                    )
                    FxActionButton(
                        label = "确认重启",
                        onClick = { showRestartConfirm = false; cb.onRestartIsland() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    FxGroupTitle("配置备份与自动镜像")
    FxCard {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            BasicText(
                "支持导出/导入 JSON 配置文件；每次修改也会自动镜像到宿主进程，覆盖安装或卸载重装后首次打开将自动恢复。",
                style = TextStyle(color = FxText2, fontSize = 11.sp, lineHeight = 16.sp)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FxActionButton(
                    label = "导出设置",
                    enabled = state.moduleActive,
                    onClick = cb.onExportConfig,
                    modifier = Modifier.weight(1f)
                )
                FxActionButton(
                    label = "导入设置",
                    enabled = state.moduleActive,
                    onClick = cb.onImportConfig,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    FxGroupTitle("诊断")
    FxCard {
        FxSwitchRow(
            "诊断日志",
            "记录岛的运行诊断（供排查问题导出）；关闭后不再记录、更省电。",
            state.diagLogEnabled, state.moduleActive, cb.onDiagLogEnabledChanged
        )
        FxDivider()
        FxSwitchRow(
            "详细诊断日志",
            "默认精简（省电台存储）；排查问题时打开，几何与滚动明细全量记录。",
            state.diagDetailed, state.moduleActive, cb.onDiagDetailedChanged
        )
    }

    FxGroupTitle("诊断与重置")
    FxCard {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            FxActionButton("导出诊断日志（island_diag.log）", onClick = cb.onExportDiag, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            FxActionButton("清空诊断日志", onClick = cb.onClearDiagLog, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            FxActionButton(
                "恢复全部默认配置",
                danger = true,
                enabled = state.moduleActive,
                onClick = cb.onResetDefaults,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    BasicText(
        "提示：请确认酷狗音乐设置内已开启「车载蓝牙歌词」；窄形态系统跑马灯仅支持单次滚动，速度由系统决定。",
        style = TextStyle(color = FxText2, fontSize = 11.sp, lineHeight = 16.sp),
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp)
    )
}

// ─── 二级 8：关于浮屿 ───

@Composable
private fun SubAboutPage() {
    val theme = LocalFxTheme.current
    val context = LocalContext.current

    FxCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = com.vivo.islandlyric.R.mipmap.ic_launcher),
                contentDescription = null,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(12.dp))
            BasicText("浮屿", style = TextStyle(color = FxText, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            BasicText(
                "ISLET · LSP MODULE",
                style = TextStyle(color = FxText3, fontSize = 9.5.sp, letterSpacing = 0.14.em)
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    // 免责声明卡片（accent 边框）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, theme.accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .background(theme.accentSoft.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                BasicText("!", style = TextStyle(color = theme.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.width(8.dp))
            BasicText(
                "免责声明",
                style = TextStyle(color = theme.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.03.em)
            )
        }
        Spacer(Modifier.height(9.dp))
        BasicText(
            "本模块为个人学习作品，本项目仅供学习与研究用途。使用本工具可能违反官方用户条款，由此产生的一切后果由使用者自行承担。",
            style = TextStyle(color = FxText2, fontSize = 11.sp, lineHeight = 18.sp)
        )
    }

    FxGroupTitle("信息")
    FxCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.coolapk.com/u/2857837?from=qr"))
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFFFC078), Color(0xFFFF8A3D)))),
                contentAlignment = Alignment.Center
            ) {
                BasicText("鹿", style = TextStyle(color = FxBg, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    "作者 · 鹿林舟岸",
                    style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(2.dp))
                BasicText(
                    "www.coolapk.com/u/2857837 ↗",
                    style = TextStyle(color = theme.accent, fontSize = 10.sp)
                )
            }
        }
        FxDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                "开源许可",
                style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f)
            )
            BasicText("GPL-3.0", style = TextStyle(color = FxText3, fontSize = 11.sp))
            Spacer(Modifier.width(6.dp))
            BasicText("›", style = TextStyle(color = FxText3, fontSize = 14.sp))
        }
        FxDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/yongyuanshiba/KuCiDao"))
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BasicText(
                    "基于原项目二次重构",
                    style = TextStyle(color = FxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(2.dp))
                BasicText(
                    "github.com/yongyuanshiba/KuCiDao ↗",
                    style = TextStyle(color = theme.accent, fontSize = 10.sp)
                )
            }
            BasicText("›", style = TextStyle(color = FxText3, fontSize = 14.sp))
        }
    }
}

// ─── 选择浮层（纯深色、surface 卡片、居中弹出） ───

@Composable
private fun FxPickerOverlay(
    request: FxPickerRequest?,
    transitionState: MutableTransitionState<Boolean>,
    onDismiss: () -> Unit
) {
    if (request == null) return
    val theme = LocalFxTheme.current
    AnimatedVisibility(
        visibleState = transitionState,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(150)),
        exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(130)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(FxSurface)
                    .border(1.dp, FxLineStrong, RoundedCornerShape(22.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* 消费点击：点面板不关闭 */ }
                    .padding(8.dp)
            ) {
                BasicText(
                    text = request.title,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    style = TextStyle(color = FxText3, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                )
                Column(
                    modifier = Modifier
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    request.options.forEachIndexed { idx, label ->
                        val selected = idx == request.selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) theme.accentSoft else Color.Transparent)
                                .clickable {
                                    request.onSelect(idx)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = label,
                                    style = TextStyle(
                                        color = if (selected) theme.accent else FxText,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                )
                                val detail = request.optionDetails?.getOrNull(idx)
                                if (detail != null) {
                                    Spacer(Modifier.height(1.dp))
                                    BasicText(
                                        text = detail,
                                        style = TextStyle(color = FxText3, fontSize = 10.5.sp, lineHeight = 14.sp)
                                    )
                                }
                            }
                            if (selected) {
                                BasicText(
                                    text = "✓",
                                    style = TextStyle(color = theme.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun snapFloat(value: Float, minVal: Float, maxVal: Float, step: Float): Float {
    val steps = ((value - minVal) / step).roundToInt()
    val raw = minVal + steps * step
    return ((raw * 10f).roundToInt() / 10f).coerceIn(minVal, maxVal)
}

private fun formatSignedDp(offsetDp: Float): String {
    val clean = if (abs(offsetDp) < 0.05f) 0f else offsetDp
    return if (clean > 0f) {
        String.format(Locale.US, "+%.1f dp", clean)
    } else {
        String.format(Locale.US, "%.1f dp", clean)
    }
}
