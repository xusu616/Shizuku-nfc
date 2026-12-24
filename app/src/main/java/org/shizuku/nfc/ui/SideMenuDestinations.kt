package org.shizuku.nfc.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import org.shizuku.nfc.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 独立的系统注入控制台日志页面（拆为独立页面，完全解决右屏杂乱问题）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsDestinationScreen(
    logs: List<String>,
    logListState: LazyListState,
    onClearLogs: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("系统注入控制台", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = onClearLogs) {
                        Text("清空")
                    }
                    TextButton(onClick = {
                        val full = logs.joinToString("\n")
                        clipboardManager.setText(AnnotatedString(full))
                        Toast.makeText(context, "已复制全部日志", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("复制全部")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                LazyColumn(
                    state = logListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    if (logs.isEmpty()) {
                        item {
                            Text(
                                text = "等待触发 NFC 碰一下事件...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }
                    } else {
                        items(logs) { log ->
                            Text(
                                text = log,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 独立的 NDEF 目标负载配置页面（拆为独立页面）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayloadDestinationScreen(
    selectedMode: PayloadMode,
    onModeChange: (PayloadMode) -> Unit,
    customHex: String,
    onHexChange: (String) -> Unit,
    selectedFileName: String?,
    onSelectFileUri: (Uri, String) -> Unit,
    recordsInfo: List<String>,
    useDirectIntent: Boolean = false,
    onUseDirectIntentChange: (Boolean) -> Unit = {},
    colorBag: ColorBag = ColorBag(),
    payloadError: String? = null,
    isLoadingPayload: Boolean = false,
    customUri: String = "",
    onUriChange: (String) -> Unit = {},
    payloadHint: String? = null,
    nfcReaderStatus: String = "",
    scanRequested: Boolean = false,
    onScanRequestedChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val motion = LocalSpringSettings.current
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = uri.lastPathSegment ?: "custom.ndef"
            onSelectFileUri(uri, name)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NDEF 目标负载配置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 模式选择分段卡片
            Text(
                text = "目标载荷来源",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            val modes = listOf(
                PayloadMode.DEFAULT_ALIPAY to "支付宝碰一下 (axdk 官方)",
                PayloadMode.ASSET_FILE to "约炮营提取包 (xiaoyuanpao.ndef)",
                PayloadMode.LOCAL_FILE to "本地自定义 .ndef 文件",
                PayloadMode.CUSTOM_HEX to "自定义 HEX 16 进制字节串",
                PayloadMode.CUSTOM_URI to "NFC URL / Scheme",
                PayloadMode.NFC_TAG to "靠近 NFC 标签读取"
            )

            PayloadSourceSelector(modes, selectedMode, onModeChange)

            AnimatedContent(
                targetState = selectedMode,
                transitionSpec = {
                    (fadeIn(tween(180)) togetherWith fadeOut(tween(120))).using(
                        androidx.compose.animation.SizeTransform { _, _ -> motion.inputSpec() }
                    )
                },
                label = "payloadEditor"
            ) { editorMode ->
                Column {
                    if (editorMode == PayloadMode.NFC_TAG) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(nfcReaderStatus, style = MaterialTheme.typography.bodyMedium)
                                Text("读取成功后会在下方显示解析结果，并作为当前载荷。", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "手上没有实体的nfc卡，暂时没测试",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = { onScanRequestedChange(!scanRequested) }) {
                                    Text(if (scanRequested) "停止读取" else "开始读取")
                                }
                            }
                        }
                    }

                    // 文件选择输入
                    if (editorMode == PayloadMode.LOCAL_FILE) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedFileName ?: "未选择文件",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(onClick = { filePickerLauncher.launch("*/*") }) {
                                    Text("浏览选择")
                                }
                            }
                        }
                    }

                    // HEX 输入框
                    if (editorMode == PayloadMode.CUSTOM_HEX) {
                        OutlinedTextField(
                            value = customHex,
                            onValueChange = onHexChange,
                            label = { Text("输入 16 进制字符串") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            placeholder = { Text("如: D1012C5402656E...") },
                            maxLines = 4
                        )
                    }

                    if (editorMode == PayloadMode.CUSTOM_URI) {
                        OutlinedTextField(
                            value = customUri,
                            onValueChange = onUriChange,
                            label = { Text("NFC URL / Scheme") },
                            placeholder = { Text("https://example.com 或 alipay://nfc/app") },
                            supportingText = { Text("生成标准 NDEF URI Record；直接派发时由系统匹配应用") },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                }
            }

            // Records Breakdown
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(motion.inputSpec())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            isLoadingPayload -> "正在解析 NDEF..."
                            payloadError != null -> payloadError
                            payloadHint != null -> payloadHint
                            else -> "解析结果 (${recordsInfo.size} 条 Record):"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (payloadError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    recordsInfo.forEach { recordLine ->
                        Text(
                            text = recordLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 派发模式选择卡片（显式 Intent 穿透 / Shizuku 系统注入）
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "模拟派发模式",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    SwitchPrefRow(
                        title = "使用显式 Intent 穿透",
                        description = "无需 Shizuku 或 Root 特权，直接通过携带 NDEF 的 Intent 唤起目标应用（URL / Scheme 由系统匹配）；关闭则通过 Shizuku 注入系统底层 NFC 硬件事件",
                        checked = useDirectIntent,
                        colorBag = colorBag,
                        onCheckedChange = onUseDirectIntentChange
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * 独立的 Shizuku 权限与状态页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShizukuDestinationScreen(
    isShizukuRunning: Boolean,
    isShizukuPermissionGranted: Boolean,
    shizukuVersion: Int,
    uiPreferencesViewModel: UiPreferencesViewModel? = null,
    colorBag: ColorBag = ColorBag(),
    onRequestPermission: () -> Unit,
    onBack: () -> Unit
) {
    val prefs = LocalContext.current.getSharedPreferences("ui_state", android.content.Context.MODE_PRIVATE)
    var useDirectIntent by remember {
        mutableStateOf(uiPreferencesViewModel?.getUseDirectIntent() ?: UiPreferences.getUseDirectIntent(prefs))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NFC 派发类型设置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. NFC 派发模式卡片
            Text(
                text = "点击主界面右下角可设置 NFC 的获取类型，默认内置悦跑营\n想触发点一下主界面的touch就行",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Light,
                fontSize = 13.sp,
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "派发模式选择",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SwitchPrefRow(
                        title = "使用显式 Intent 穿透",
                        description = "开启后无需 Shizuku 或 Root 特权，直接通过携带 NDEF 的 Intent 唤起目标应用（URL / Scheme 由系统匹配）；关闭则通过 Shizuku 注入系统底层 NFC 硬件事件",
                        checked = useDirectIntent,
                        colorBag = colorBag,
                        onCheckedChange = { checked ->
                            useDirectIntent = checked
                            uiPreferencesViewModel?.setUseDirectIntent(checked)
                        }
                    )
                }
            }

            // 2. Shizuku 系统特权状态卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Shizuku 系统特权状态",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(
                                    when {
                                        isShizukuRunning && isShizukuPermissionGranted -> Color(0xFF4CAF50)
                                        isShizukuRunning -> Color(0xFFFFB74D)
                                        else -> Color(0xFFE57373)
                                    },
                                    CircleShape
                                )
                        )
                        Text(
                            text = if (isShizukuRunning) "服务正在运行 (v$shizukuVersion)" else "服务未启动",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = when {
                            !isShizukuRunning -> "请先启动 Shizuku 服务；显式 Intent 穿透模式无需 Shizuku 授权"
                            isShizukuPermissionGranted -> "已获得 UID 2000 (Shell) 权限，允许向系统 NFC 适配器派发虚拟 Tag"
                            else -> "服务已启动，但本应用尚未获 Shizuku 授权（显式 Intent 穿透可免授权）"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• 隐藏 API: 已通过 HiddenApiBypass 全局免反射限制",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isShizukuPermissionGranted && isShizukuRunning) {
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Text("请求 Shizuku 授权")
                        }
                    }
                }
            }
        }
    }
}
@Preview(name = "Shizuku · 运行中待授权")
@Composable
fun PreviewShizukuDestinationScreen() {
    ShizukuStatePreview(running = true, granted = false)
}

@Preview(name = "Shizuku · 已授权")
@Composable
fun PreviewShizukuAuthorized() {
    ShizukuStatePreview(running = true, granted = true)
}

@Preview(name = "Shizuku · 未启动")
@Composable
fun PreviewShizukuStopped() {
    ShizukuStatePreview(running = false, granted = false)
}

@Composable
private fun ShizukuStatePreview(running: Boolean, granted: Boolean) {
    ShizukuNfcTheme {
        ShizukuDestinationScreen(
            isShizukuRunning = running,
            isShizukuPermissionGranted = granted,
            shizukuVersion = if (running) 15 else -1,
            onRequestPermission = {},
            onBack = {}
        )
    }
}

//ai就看界面简单都不愿意拆开写

/**
 * 独立的关于页面（对齐 shizuku-ftp/AboutScreen）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutDestinationScreen(
    colorBag: ColorBag = ColorBag(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<String?>(null) }

    val versionName = remember {
        getAppVersionName(context)
    }

    availableUpdate?.let { version ->
        UpdateAvailableDialog(
            version = version,
            colorBag = colorBag,
            onDismiss = { availableUpdate = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关于 Shizuku NFC", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.my_background),
                contentDescription = null,
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(20.dp)),
                tint = Color.Unspecified
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Shizuku NFC",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "版本 $versionName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (checkingUpdate) "正在检查..." else "检查更新",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(enabled = !checkingUpdate) {
                        checkingUpdate = true
                        scope.launch {
                            val latest = withContext(Dispatchers.IO) { fetchLatestVersionFromGithub() }
                            checkingUpdate = false
                            when {
                                latest == null -> {
                                    Toast.makeText(context, "检查更新失败，请检查网络或稍后重试", Toast.LENGTH_SHORT).show()
                                }
                                compareVersions(versionName, latest) < 0 -> {
                                    availableUpdate = latest
                                }
                                else -> {
                                    Toast.makeText(context, "当前已是最新版 ($latest)", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "基于 Shizuku (UID 2000) 机制调用系统 INfcAdapter 派发硬件 Tag 事件，完美触发支付宝碰一下与小程序引擎",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            Text("📂", style = MaterialTheme.typography.titleLarge)
            listOf(
                "https://github.com/xusu616/Shizuku-nfc",
                "https://gitlab.com/xusu616/Shizuku-nfc"
            ).forEach { url ->
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.update_no_browser, Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * 独立的界面显示与动效个性化设置页面（完全对齐 shizuku-ftp/SettingScreenUi）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UiSettingsDestinationScreen(
    uiPreferencesViewModel: UiPreferencesViewModel?,
    colorBag: ColorBag = ColorBag(),
    onBack: () -> Unit
) {
    val prefs = LocalContext.current.getSharedPreferences("ui_state", android.content.Context.MODE_PRIVATE)

    var blurIntensity by remember {
        mutableFloatStateOf(uiPreferencesViewModel?.getBlurIntensity() ?: UiPreferences.getBlurIntensity(prefs))
    }
    var stateBarPressDown by remember {
        mutableStateOf(uiPreferencesViewModel?.getTopComponentPressedDown() ?: UiPreferences.getTopComponentPressedDown(prefs))
    }
    var usrM3ToPickColors by remember {
        mutableStateOf(uiPreferencesViewModel?.getUsrM3ToPickColors() ?: UiPreferences.getUsrM3ToPickColors(prefs))
    }
    var glassSideMenuWallpaper by remember {
        mutableStateOf(uiPreferencesViewModel?.getGlassSideMenuWallpaper() ?: UiPreferences.getGlassSideMenuWallpaper(prefs))
    }
    var sideMenuSpringAnimation by remember {
        mutableStateOf(uiPreferencesViewModel?.getSideMenuSpringAnimation() ?: UiPreferences.getSideMenuSpringAnimation(prefs))
    }
    var experimentalHaze by remember {
        mutableStateOf(uiPreferencesViewModel?.getExperimentalHaze() ?: UiPreferences.getExperimentalHaze(prefs))
    }

    val springSettings = LocalSpringSettings.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("UI 设置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = "毛玻璃与视觉效果",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            SliderRow(
                sliderStep = 7,
                minSlideValue = 5f,
                maxSlideValue = 40f,
                sliderTitle = "背景模糊强度",
                sliderDescription = "调整全局毛玻璃底衬及侧栏磨砂采样的高斯模糊半径",
                rememberedSliderPosition = blurIntensity,
                onSliderValueChange = { newValue ->
                    blurIntensity = newValue
                    uiPreferencesViewModel?.setBlurIntensity(newValue)
                },
                colorBag = colorBag
            )

            SwitchPrefRow(
                title = "侧栏毛玻璃背景投影",
                description = "在滑动的侧栏抽屉上渲染半透明毛玻璃背景；关闭则显示纯色面板",
                checked = glassSideMenuWallpaper,
                colorBag = colorBag,
                onCheckedChange = {
                    glassSideMenuWallpaper = it
                    uiPreferencesViewModel?.setGlassSideMenuWallpaper(it)
                }
            )

            SwitchPrefRow(
                title = "低版本实验性模糊兼容",
                description = "在非 Android 12+ 原生 RenderEffect 环境尝试强制开启模糊着色器",
                checked = experimentalHaze,
                colorBag = colorBag,
                onCheckedChange = {
                    experimentalHaze = it
                    uiPreferencesViewModel?.setExperimentalHaze(it)
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp))

            Text(
                text = "动效与布局适配",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            SwitchPrefRow(
                title = "停用侧边窄栏的spring动效",
                description = "窄栏展开、缩回及内容宽度变化改为线性动画；保留导航、抽屉和图标旋转的弹簧",
                checked = springSettings.disableNarrowRailSpring,
                onCheckedChange = { uiPreferencesViewModel?.setDisableNarrowRailSpring(it) },
                colorBag = colorBag
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = springSettings.disableNarrowRailSpring,
                enter = fadeIn(tween(180)) + androidx.compose.animation.expandVertically(tween(180)),
                exit = fadeOut(tween(180)) + androidx.compose.animation.shrinkVertically(tween(180))
            ) {
                Column {
                    SwitchPrefRow(
                        title = "输入框spring动效",
                        description = "开启使用共用弹簧参数，关闭改为线性过渡（包括 URL / Scheme 输入区）",
                        checked = springSettings.inputSpringEnabled,
                        onCheckedChange = { uiPreferencesViewModel?.setInputSpringEnabled(it) },
                        colorBag = colorBag
                    )
                    SwitchPrefRow(
                        title = "状态卡片的spring动画",
                        description = "控制 ShowCard 状态卡片的弹性缩放；关闭使用线性过渡，不影响旋转开关",
                        checked = springSettings.cardSpringEnabled,
                        onCheckedChange = { uiPreferencesViewModel?.setCardSpringEnabled(it) },
                        colorBag = colorBag
                    )
                    SwitchPrefRow(
                        title = "状态卡片的rotation动画",
                        description = "独立控制 ShowCard 状态卡片的轻微旋转；弹簧关闭时仍可线性旋转",
                        checked = springSettings.cardRotationEnabled,
                        onCheckedChange = { uiPreferencesViewModel?.setCardRotationEnabled(it) },
                        colorBag = colorBag
                    )
                }
            }

            SwitchPrefRow(
                title = "侧栏弹性弹簧阻尼动画",
                description = "抽屉展开与收起时启用物理弹性回弹阻尼动效（关闭可降低部分设备负载）",
                checked = sideMenuSpringAnimation,
                colorBag = colorBag,
                onCheckedChange = {
                    sideMenuSpringAnimation = it
                    uiPreferencesViewModel?.setSideMenuSpringAnimation(it)
                }
            )

            SliderRow(
                sliderStep = SpringSettings.DAMPING_STEPS,
                minSlideValue = SpringSettings.MIN_DAMPING,
                maxSlideValue = SpringSettings.MAX_DAMPING,
                sliderTitle = "全局弹簧阻尼",
                sliderDescription = "越小回弹越明显，越大越平稳；默认 0.75，全局共用",
                rememberedSliderPosition = springSettings.dampingRatio,
                onSliderValueChange = { uiPreferencesViewModel?.setSpringDampingRatio((it * 100).roundToInt() / 100f) },
                valueLabel = { String.format(java.util.Locale.ROOT, "%.2f", it) },
                colorBag = colorBag
            )

            SliderRow(
                sliderStep = SpringSettings.STIFFNESS_STEPS,
                minSlideValue = SpringSettings.MIN_STIFFNESS,
                maxSlideValue = SpringSettings.MAX_STIFFNESS,
                sliderTitle = "全局弹簧刚度",
                sliderDescription = "越大运动越快，越小越柔和；默认 200，全局共用",
                rememberedSliderPosition = springSettings.stiffness,
                onSliderValueChange = { uiPreferencesViewModel?.setSpringStiffness(it.roundToInt().toFloat()) },
                valueLabel = { it.roundToInt().toString() },
                colorBag = colorBag
            )

            SwitchPrefRow(
                title = "顶部组件下压适配",
                description = "留出手机前置挖孔与屏下视距，保持主屏幕视觉开阔与舒适下移",
                checked = stateBarPressDown,
                colorBag = colorBag,
                onCheckedChange = {
                    stateBarPressDown = it
                    uiPreferencesViewModel?.setTopComponentPressedDown(it)
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp))

            Text(
                text = "主题色彩提取",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            SwitchPrefRow(
                title = "使用 Material 3 动态取色",
                description = "开启优先使用系统 Material You 色盘；关闭时智能匹配当前自定义壁纸基色",
                checked = usrM3ToPickColors,
                colorBag = colorBag,
                onCheckedChange = {
                    usrM3ToPickColors = it
                    uiPreferencesViewModel?.setUsrM3ToPickColors(it)
                }
            )
        }
    }
}
