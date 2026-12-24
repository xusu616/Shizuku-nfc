package org.shizuku.nfc.ui

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.shizuku.nfc.NfcEmulator
import org.shizuku.nfc.R
import org.shizuku.nfc.ui.data.ColorBag
import org.shizuku.nfc.ui.data.WallpaperColorEnum
import org.shizuku.nfc.ui.util.WallpaperPalette
import org.shizuku.nfc.ui.util.rememberWallpaperAccentColor
import org.shizuku.nfc.ui.viewmodel.WallpaperViewModel
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

enum class PayloadMode {
    DEFAULT_ALIPAY,
    ASSET_FILE,
    LOCAL_FILE,
    CUSTOM_HEX,
    CUSTOM_URI,
    NFC_TAG
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    isShizukuRunning: Boolean = true,
    isShizukuPermissionGranted: Boolean = true,
    shizukuVersion: Int = 13,
    onRequestPermission: () -> Unit = {},
    previewColorBag: ColorBag? = null,
    providedColorBag: ColorBag? = null,
    uiPreferencesViewModel: UiPreferencesViewModel? = if (LocalInspectionMode.current) null else viewModel(),
    wallpaperViewModel: WallpaperViewModel? = if (LocalInspectionMode.current) null else viewModel(),
    startupViewModel: StartupViewModel? = if (LocalInspectionMode.current) null else viewModel(),
    updateViewModel: UpdatePromptViewModel? = if (LocalInspectionMode.current) null else viewModel()
) {
    val context = LocalContext.current
    val motion = LocalSpringSettings.current
    val coroutineScope = rememberCoroutineScope()
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()) }

    var startupReady by remember { mutableStateOf(startupViewModel?.guideVisible == false) }

    // 抽屉与路由状态（完全对齐 shizuku-ftp 侧栏路由架构）
    val sideMenuState = rememberSideMenuState()

    var showShizukuDialog by remember { mutableStateOf(false) }
    var railVisible by remember { mutableStateOf(true) }
    var isDispatching by remember { mutableStateOf(false) }

    // 时间与电池状态
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val batteryState = rememberBatteryState()

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(30_000)
        }
    }

    // 自定义壁纸状态（完全对齐 shizuku-ftp WallpaperViewModel 管理）
    val wallpaperBitmap: ImageBitmap? = wallpaperViewModel?.wallpaper?.collectAsState()?.value
    val wallpaperPicker = rememberWallpaperPicker { wallpaperViewModel?.update(it) }

    // 负载模式与配置
    var selectedMode by remember { mutableStateOf(PayloadMode.DEFAULT_ALIPAY) }
    var customHexInput by remember { mutableStateOf("") }
    var customUriInput by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }

    var scannedPayload by remember { mutableStateOf<Result<android.nfc.NdefMessage>?>(null) }
    var scanRequested by remember { mutableStateOf(true) }
    val nfcReaderState = rememberNfcTagReader(
        enabled = scanRequested && selectedMode == PayloadMode.NFC_TAG && sideMenuState.detailRoute == "payload"
    ) { result -> scannedPayload = result }

    val logs = remember { mutableStateListOf<String>() }
    val logListState = rememberLazyListState()

    fun appendLog(msg: String) {
        coroutineScope.launch(Dispatchers.Main.immediate) {
            logs.add("[${timeFormat.format(Date())}] $msg")
        }
    }
    LaunchedEffect(logs.size, sideMenuState.detailRoute) {
        if (sideMenuState.detailRoute == "logs" && logs.isNotEmpty()) {
            logListState.animateScrollToItem(logs.lastIndex)
        }
    }

    // Memory-only payloads resolve atomically; file results belong to their source,
    // so switching modes never clears a previously resolved source.
    val defaultPayload = remember { Result.success(NfcEmulator.createDefaultAlipayNdefMessage()) }
    var assetPayload by remember { mutableStateOf<Result<android.nfc.NdefMessage>?>(null) }
    LaunchedEffect(context) {
        assetPayload = withContext(Dispatchers.IO) {
            runCatching { NfcEmulator.loadFromAssets(context) }
        }
    }
    var filePayload by remember(selectedFileUri) {
        mutableStateOf<Result<android.nfc.NdefMessage>?>(null)
    }
    LaunchedEffect(selectedFileUri) {
        val uri = selectedFileUri ?: return@LaunchedEffect
        filePayload = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw java.io.IOException("无法打开所选 NDEF 文件")
                NfcEmulator.parseNdefBytes(bytes)
            }
        }
    }
    val payloadResult = remember(selectedMode, customHexInput, customUriInput, selectedFileUri, assetPayload, filePayload, scannedPayload) {
        when (selectedMode) {
            PayloadMode.DEFAULT_ALIPAY -> defaultPayload
            PayloadMode.ASSET_FILE -> assetPayload
            PayloadMode.LOCAL_FILE -> if (selectedFileUri == null) {
                Result.failure(IllegalArgumentException("请选择 .ndef 文件"))
            } else filePayload
            PayloadMode.CUSTOM_HEX -> runCatching { NfcEmulator.parseNdefHex(customHexInput) }
            PayloadMode.CUSTOM_URI -> runCatching { NfcEmulator.createUriNdefMessage(customUriInput) }
            PayloadMode.NFC_TAG -> scannedPayload
        }
    }
    val currentNdefMessage = payloadResult?.getOrNull()
    val payloadError = payloadResult?.exceptionOrNull()?.let { "NDEF 解析失败: ${it.message}" }
    LaunchedEffect(payloadError) {
        if (payloadError != null) appendLog(payloadError)
    }
    val recordsInfo = remember(currentNdefMessage) {
        currentNdefMessage?.let { message ->
            NfcEmulator.inspectRecords(message).map { record ->
                "Record #${record.index} [${record.tnfName}, Type=${record.type}]: ${record.payloadPreview}"
            }
        } ?: emptyList()
    }

    val currentModeTitle = remember(selectedMode, selectedFileName) {
        when (selectedMode) {
            PayloadMode.DEFAULT_ALIPAY -> "支付宝碰一下 (axdk 官方)"
            PayloadMode.ASSET_FILE -> "约炮营提取包 (xiaoyuanpao)"
            PayloadMode.LOCAL_FILE -> "本地文件: ${selectedFileName ?: "未选择"}"
            PayloadMode.CUSTOM_HEX -> "自定义 HEX 16 进制字节流"
            PayloadMode.CUSTOM_URI -> "自定义 NFC URL / Scheme"
            PayloadMode.NFC_TAG -> "NFC 标签读取载荷"
        }
    }

    // 偏好设置状态（默认开启显式 Intent 穿透）
    val useDirectIntent by (uiPreferencesViewModel?.useDirectIntent ?: flowOf(true)).collectAsState(true)

    // 核心碰一下模拟派发
    fun doTriggerTouch() {
        if (isDispatching) return
        val message = currentNdefMessage ?: return
        val targetPackage = if (selectedMode == PayloadMode.CUSTOM_URI || selectedMode == PayloadMode.NFC_TAG) null else NfcEmulator.DEFAULT_ALIPAY_PKG
        isDispatching = true
        coroutineScope.launch {
            try {
                val mockTag = NfcEmulator.createMockTag(message)
                if (!useDirectIntent) {
                    if (!isShizukuRunning) {
                        appendLog("提示: Shizuku 服务未启动，已自动开启显式 Intent 穿透模式...")
                        uiPreferencesViewModel?.setUseDirectIntent(true)
                        val result = NfcEmulator.dispatchViaIntentDirect(context, mockTag, message, targetPackage) { logText ->
                            appendLog(logText)
                        }
                        if (result.isSuccess) {
                            Toast.makeText(context, "Shizuku 未启动，已自动开启显式 Intent 穿透！", Toast.LENGTH_SHORT).show()
                        } else {
                            val err = result.exceptionOrNull()
                            appendLog("显式 Intent 失败: ${err?.message}")
                            Toast.makeText(context, "显式 Intent 失败: ${err?.message}", Toast.LENGTH_LONG).show()
                        }
                        return@launch
                    }
                    if (!isShizukuPermissionGranted) {
                        appendLog("提示: Shizuku 权限未就绪，已自动开启显式 Intent 穿透模式...")
                        uiPreferencesViewModel?.setUseDirectIntent(true)
                        val result = NfcEmulator.dispatchViaIntentDirect(context, mockTag, message, targetPackage) { logText ->
                            appendLog(logText)
                        }
                        if (result.isSuccess) {
                            Toast.makeText(context, "Shizuku 未授权，已自动开启显式 Intent 穿透！", Toast.LENGTH_SHORT).show()
                        } else {
                            val err = result.exceptionOrNull()
                            appendLog("显式 Intent 失败: ${err?.message}")
                            Toast.makeText(context, "显式 Intent 失败: ${err?.message}", Toast.LENGTH_LONG).show()
                        }
                        return@launch
                    }

                    appendLog(">>> 开始执行免 Root 碰一下事件模拟注入 (Shizuku)...")
                    appendLog("Mock Tag 构造成功 (Tech: NFC_A 0x01, NDEF 0x06)")
                    val result = withContext(Dispatchers.IO) {
                        NfcEmulator.dispatchNfcTagViaShizuku(mockTag, ::appendLog)
                    }
                    if (result.isSuccess) {
                        Toast.makeText(context, "碰一下事件派发成功！已唤醒目标应用", Toast.LENGTH_SHORT).show()
                    } else {
                        val err = result.exceptionOrNull()
                        appendLog("Shizuku 派发失败: ${err?.message}，正在自动开启显式 Intent 穿透...")
                        uiPreferencesViewModel?.setUseDirectIntent(true)
                        val fallbackResult = NfcEmulator.dispatchViaIntentDirect(context, mockTag, message, targetPackage) { logText ->
                            appendLog(logText)
                        }
                        if (fallbackResult.isSuccess) {
                            Toast.makeText(context, "Shizuku 派发失败，已自动开启显式 Intent 穿透并唤起目标应用！", Toast.LENGTH_SHORT).show()
                        } else {
                            val fallbackErr = fallbackResult.exceptionOrNull()
                            appendLog("显式 Intent 失败: ${fallbackErr?.message}")
                            Toast.makeText(context, "派发失败: ${fallbackErr?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    appendLog(">>> 模式：显式 Intent 穿透（免 Shizuku / 免 Root）...")
                    val result = NfcEmulator.dispatchViaIntentDirect(context, mockTag, message, targetPackage) { logText ->
                        appendLog(logText)
                    }
                    if (result.isSuccess) {
                        Toast.makeText(context, "显式 Intent 穿透成功！已调起目标应用", Toast.LENGTH_SHORT).show()
                    } else {
                        val err = result.exceptionOrNull()
                        appendLog("显式 Intent 失败: ${err?.message}")
                        Toast.makeText(context, "显式 Intent 失败: ${err?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                appendLog("发生异常: ${e.message}，已自动开启显式 Intent 穿透...")
                uiPreferencesViewModel?.setUseDirectIntent(true)
                Toast.makeText(context, "异常: ${e.message}，已自动开启显式 Intent 穿透", Toast.LENGTH_LONG).show()
            } finally {
                isDispatching = false
            }
        }
    }

    // 毛玻璃与动画参数（完全对齐 shizuku-ftp 响应式偏好设置）
    val blurIntensity by (uiPreferencesViewModel?.blurIntensity ?: flowOf(25f)).collectAsState(25f)
    val topBarPressedDown by (uiPreferencesViewModel?.topComponentPressedDown ?: flowOf(true)).collectAsState(true)
    val glassSideMenuWallpaper = uiPreferencesViewModel?.glassSideMenuWallpaper?.value ?: true
    val sideMenuSpringAnimation by (uiPreferencesViewModel?.sideMenuSpringAnimation ?: flowOf(true)).collectAsState(true)
    val experimentalHaze by (uiPreferencesViewModel?.experimentalHaze ?: flowOf(false)).collectAsState(false)
    val usrM3ToPickColors by (uiPreferencesViewModel?.usrM3ToPickColors ?: flowOf(false)).collectAsState(false)

    val hazeState = rememberHazeState()
    val sidebarBackdrop = rememberGlassBackdrop()
    val colorBag = previewColorBag ?: providedColorBag ?: ColorBag(
        vibrant = rememberWallpaperAccentColor(WallpaperPalette(bitmap = wallpaperBitmap)),
        darkMuted = rememberWallpaperAccentColor(
            WallpaperPalette(bitmap = wallpaperBitmap),
            type = WallpaperColorEnum.DARK_MUTED
        ),
        lightMuted = rememberWallpaperAccentColor(
            WallpaperPalette(bitmap = wallpaperBitmap),
            type = WallpaperColorEnum.LIGHT_MUTED
        ),
        muted = rememberWallpaperAccentColor(
            WallpaperPalette(bitmap = wallpaperBitmap),
            type = WallpaperColorEnum.MUTED
        ),
        useM3Color = usrM3ToPickColors
    )

    // SideMenuLayout owns the inset animation; pass an unanimated target here.
    val railPadding = if (railVisible) 64.dp else 0.dp
    val barVisibleRotation by animateFloatAsState(
        targetValue = if (railVisible) 180f else 0f,
        animationSpec = motion.transitionSpec(),
        label = "BarVisibleRotation"
    )
    val gearRotation by animateFloatAsState(
        targetValue = if (sideMenuState.isOpen) 180f else 0f,
        animationSpec = motion.transitionSpec(),
        label = "GearRotation"
    )
    val cornerRadius = getRadius()

    // ── 外层全屏容器 ──
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 底层真实壁纸（参考 commit 7ae6ff86：动画挂载时 source layer 可能失效，必须打底保底，永不露黑底）
        WallpaperBase(wallpaperBitmap = wallpaperBitmap)

        // 2. 独立采样图层（参考 commit 17b9074c：独立 RenderNode 避免兄弟组件重绘时清空 Haze 采样）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .hazeSource(state = hazeState)
        ) {
            WallpaperBase(wallpaperBitmap = wallpaperBitmap)
        }

        // 3. 全局毛玻璃磨砂覆盖层（模糊半径与实验性开关由偏好设置动态驱动）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassHaze(
                    hazeState = hazeState,
                    blurIntensity = blurIntensity,
                    weatherEnableExperimentalHazeOnLowVer = experimentalHaze,
                    darkTint = Color.Black.copy(alpha = 0.18f),
                    lightTint = Color.White.copy(alpha = 0.22f),
                    darkFallback = Color.Black.copy(alpha = 0.50f),
                    lightFallback = Color.White.copy(alpha = 0.65f),
                )
        )

        // 4. 侧栏专用固定尺寸背景捕获（参考 commit 50a87c25：始终在主界面坐标生成，记录到 GraphicsLayer，抽屉展开时零着色器重建，杜绝闪烁）
        CaptureGlassBackdrop(
            backdrop = sidebarBackdrop,
            hazeState = hazeState,
            blurIntensity = blurIntensity,
            experimentalHaze = experimentalHaze,
        )

        // ── 左侧窄边栏 (NarrowWallpaperRail) 严格保持 3 大标准按钮 ──
        AnimatedVisibility(
            visible = railVisible,
            enter = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = motion.transitionSpec()
            ) + fadeIn(animationSpec = tween(300)),
            exit = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = motion.transitionSpec()
            ) + fadeOut(animationSpec = tween(300)),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            NarrowWallpaperRail(
                currentTime = currentTime,
                batteryState = batteryState,
                gearRotation = gearRotation,
                onGearClick = { sideMenuState.open(SideMenu.SETTINGS) },
                onLinkClick = { sideMenuState.open(SideMenu.TOOLS) },
                onShowCardClick = { showShizukuDialog = true },
                modifier = Modifier.fillMaxHeight(),
                colorBag = colorBag,
                useM3Color = colorBag.useM3Color
            )
        }

        // ── 侧栏及响应式多端布局框架 (完全对齐 shizuku-ftp/SideMenuLayout) ──
        SideMenuLayout(
            state = sideMenuState,
            railPadding = railPadding,
            backdrop = sidebarBackdrop,
            colorBag = colorBag,
            showWallpaper = glassSideMenuWallpaper,
            springAnimation = sideMenuSpringAnimation,
            onNavigate = { route ->
                when (route) {
                    "guide" -> {
                        sideMenuState.close()
                        startupViewModel?.replay()
                    }
                    "update" -> {
                        sideMenuState.close()
                        updateViewModel?.checkManually { latest, isNewAvailable ->
                            when {
                                latest == null -> {
                                    Toast.makeText(context, "检查更新失败，请检查网络或稍后重试", Toast.LENGTH_SHORT).show()
                                }
                                isNewAvailable -> {
                                    Toast.makeText(context, "发现新版本: $latest", Toast.LENGTH_SHORT).show()
                                }
                                else -> {
                                    Toast.makeText(context, "当前已是最新版 ($latest)", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    "wallpaper" -> {
                        sideMenuState.close()
                        wallpaperPicker.launch("image/*")
                    }
                }
            },
            mainContent = { mainStartInset ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .animatedStartInset(mainStartInset)
                        .clip(RoundedCornerShape(topStart = cornerRadius, bottomStart = cornerRadius))
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    MainHeroLayout(
                        wallpaperBitmap = wallpaperBitmap,
                        topBarPressedDown = topBarPressedDown,
                        onWallpaperLongPress = { wallpaperPicker.launch("image/*") }
                    ) {
                        // 顶部控制行：折叠侧栏 + 居中高光碰一下胶囊按钮
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            GlassBackgroundToggleButton(
                                enabled = railVisible,
                                onClick = { railVisible = !railVisible },
                                rotation = barVisibleRotation,
                                colorBag = colorBag,
                                useOriginColor = colorBag.useM3Color
                            )

                            Spacer(modifier = Modifier.weight(0.2f))

                            // 核心碰一下胶囊按钮 (ServerControlButton 风格)
                            ServerControlButton(
                                isExecuting = isDispatching,
                                onClick = { doTriggerTouch() },
                                enabled = currentNdefMessage != null
                            )

                            Spacer(modifier = Modifier.weight(0.8f))
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        // ── 简约分散卡片：当前活跃 NDEF 负载与 Shizuku 状态胶囊条（右侧主屏极致极简，去繁存精） ──
                        Card(
                            onClick = { sideMenuState.openDirectDetail(SideMenu.TOOLS, "payload") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(
                                                if (useDirectIntent) Color(0xFF2196F3)
                                                else if (isShizukuRunning && isShizukuPermissionGranted) Color(0xFF4CAF50)
                                                else MaterialTheme.colorScheme.error,
                                                CircleShape
                                            )
                                    )
                                    Column {
                                        Text(
                                            text = currentModeTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (payloadError != null) payloadError
                                            else if (selectedMode == PayloadMode.NFC_TAG && payloadResult == null) "请进入载荷配置，靠近 NFC 标签读取"
                                            else if (payloadResult == null) "正在解析 NDEF..."
                                            else if (useDirectIntent)
                                                "显式 Intent 穿透就绪 (免 Shizuku) · ${recordsInfo.size} 条 Record"
                                            else if (isShizukuRunning && isShizukuPermissionGranted)
                                                "UID 2000 就绪 · 包含 ${recordsInfo.size} 条 Record"
                                            else
                                                "Shizuku 特权未就绪 · 点击侧栏管理",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "进入独立负载配置页面",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(48.dp))
                    }
                }
            },
            detailContent = { route, expanded, onBack ->
                when (route) {
                    "logs" -> LogsDestinationScreen(
                        logs = logs,
                        logListState = logListState,
                        onClearLogs = { logs.clear() },
                        onBack = onBack
                    )
                    "payload" -> PayloadDestinationScreen(
                        selectedMode = selectedMode,
                        onModeChange = {
                            selectedMode = it
                            if (it == PayloadMode.NFC_TAG) scanRequested = true
                        },
                        customUri = customUriInput,
                        onUriChange = { customUriInput = it },
                        customHex = customHexInput,
                        onHexChange = { customHexInput = it },
                        selectedFileName = selectedFileName,
                        onSelectFileUri = { uri, name ->
                            selectedFileUri = uri
                            selectedFileName = name
                            appendLog("已选择本地 NDEF: $name")
                        },
                        recordsInfo = recordsInfo,
                        payloadError = payloadError,
                        isLoadingPayload = payloadResult == null && selectedMode != PayloadMode.NFC_TAG,
                        payloadHint = if (selectedMode == PayloadMode.NFC_TAG && scannedPayload == null) nfcReaderState.message else null,
                        nfcReaderStatus = nfcReaderState.message,
                        scanRequested = scanRequested,
                        onScanRequestedChange = { scanRequested = it },
                        useDirectIntent = useDirectIntent,
                        onUseDirectIntentChange = { uiPreferencesViewModel?.setUseDirectIntent(it) },
                        colorBag = colorBag,
                        onBack = onBack
                    )
                    "ui_settings" -> UiSettingsDestinationScreen(
                        uiPreferencesViewModel = uiPreferencesViewModel,
                        colorBag = colorBag,
                        onBack = onBack
                    )
                    "shizuku" -> ShizukuDestinationScreen(
                        isShizukuRunning = isShizukuRunning,
                        isShizukuPermissionGranted = isShizukuPermissionGranted,
                        shizukuVersion = shizukuVersion,
                        uiPreferencesViewModel = uiPreferencesViewModel,
                        colorBag = colorBag,
                        onRequestPermission = onRequestPermission,
                        onBack = onBack
                    )
                    "about" -> AboutDestinationScreen(
                        colorBag = colorBag,
                        onBack = onBack
                    )
                }
            }
        )

        // ── 权限与 Shizuku 详情弹窗 ──
        if (showShizukuDialog) {
            CompactSettingsDialog(
                onDismissRequest = { showShizukuDialog = false },
                animateRotation = true,
                title = { Text("Shizuku 免 Root 运行环境") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "本程序通过 Shizuku Binder 机制获取系统 android.nfc.INfcAdapter 特权服务，并模拟真实物理卡片（Tech: NFC_A 0x01, NDEF 0x06）的插入派发。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        HorizontalDivider()
                        Text("• 派发模式: " + if (useDirectIntent) "显式 Intent 穿透 (免 Shizuku)" else "Shizuku 系统级 NFC 注入")
                        Text("• 服务状态: " + if (isShizukuRunning) "正在运行 (v$shizukuVersion)" else "未运行")
                        Text("• 授权状态: " + if (isShizukuPermissionGranted) "已获得 UID 2000 授权" else "未授权")
                        Text("• 隐藏 API: 已通过 HiddenApiBypass 全局豁免限制")
                        if (!isShizukuPermissionGranted && isShizukuRunning) {
                            Button(
                                onClick = {
                                    onRequestPermission()
                                    showShizukuDialog = false
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text("立即授予 Shizuku 权限")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showShizukuDialog = false }) {
                        Text("关闭")
                    }
                }
            )
        }

        // ── 欢迎引导与更新弹窗（保持与 shizuku-ftp 一致的级联触发逻辑） ──
        if (!LocalInspectionMode.current && startupViewModel != null && updateViewModel != null) {
            StartupExperience(
                state = startupViewModel,
                onReady = { startupReady = true }
            )
            StartupUpdatePrompt(
                ready = startupReady,
                viewModel = updateViewModel,
                colorBag = colorBag
            )
        }
    }
}

// ─── 预览专用的 Mock Application 与 ViewModel 构造器 ───

/**
 * 预览专用的 Mock Application，包装 Preview 环境下的 BridgeContext，安全支持 SharedPreferences
 */
class PreviewApplication(base: Context) : Application() {
    init {
        attachBaseContext(base)
    }
}

/**
 * 为 Preview 构造专用的 StartupViewModel
 */
@Composable
fun rememberPreviewStartupViewModel(): StartupViewModel {
    val context = LocalContext.current
    return remember { StartupViewModel(PreviewApplication(context)) }
}

/**
 * 为 Preview 构造专用的 UpdatePromptViewModel
 */
@Composable
fun rememberPreviewUpdatePromptViewModel(): UpdatePromptViewModel {
    val context = LocalContext.current
    return remember { UpdatePromptViewModel(PreviewApplication(context)) }
}

// ─── 预览支持 ───

@Preview(name = "Main Screen Light", showBackground = true)
@Composable
fun MainScreenPreviewLight() {
    ShizukuNfcTheme(darkTheme = false) {
        MainScreen(
            isShizukuRunning = true,
            isShizukuPermissionGranted = true,
            shizukuVersion = 13,
            onRequestPermission = {}
        )
    }
}

@Preview(name = "Main Screen Dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun MainScreenPreviewDark() {
    ShizukuNfcTheme(darkTheme = true) {
        MainScreen(
            isShizukuRunning = true,
            isShizukuPermissionGranted = false,
            shizukuVersion = 13,
            onRequestPermission = {}
        )
    }
}

/**@Preview(name = "Main Screen with Mock ViewModel", showBackground = true)
@Composable
fun MainScreenPreviewWithViewModel() {
    ShizukuNfcTheme(darkTheme = false) {
        MainScreen(
            isShizukuRunning = true,
            isShizukuPermissionGranted = true,
            shizukuVersion = 13,
            onRequestPermission = {},
            startupViewModel = rememberPreviewStartupViewModel(),
            updateViewModel = rememberPreviewUpdatePromptViewModel()
        )
    }
}
**/
