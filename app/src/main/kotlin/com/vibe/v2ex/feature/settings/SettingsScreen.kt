package com.vibe.v2ex.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import com.vibe.v2ex.data.datastore.AppTheme
import com.vibe.v2ex.data.datastore.DarkModePreference
import com.vibe.v2ex.data.datastore.LineSpacingPreference
import com.vibe.v2ex.data.datastore.MonoFontPreference
import com.vibe.v2ex.data.repository.OfflineSyncProgress
import com.vibe.v2ex.designsystem.SectionHeader
import com.vibe.v2ex.designsystem.SecureCredentialField
import com.vibe.v2ex.designsystem.V2Card
import com.vibe.v2ex.designsystem.isLiquidGlassSupported
import com.vibe.v2ex.diagnostics.CrashLog
import com.vibe.v2ex.designsystem.V2Colors
import com.vibe.v2ex.designsystem.paletteFor
import com.vibe.v2ex.feature.tags.MemberTagSettingsViewModel
import kotlinx.coroutines.delay

private val LINE_SPACING_LABELS = mapOf(
    LineSpacingPreference.TIGHT to "紧凑",
    LineSpacingPreference.STANDARD to "标准",
    LineSpacingPreference.RELAXED to "宽松",
)
private val MONO_FONT_LABELS = mapOf(
    MonoFontPreference.SF_MONO to "系统等宽",
    MonoFontPreference.MENLO to "紧凑等宽",
    MonoFontPreference.COURIER to "经典宽体",
)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAccountClick: () -> Unit = {},
    onModerationClick: () -> Unit = {},
    onEncryptedDnsClick: () -> Unit = {},
    onMemberTagsClick: () -> Unit = {},
    onCrashLogClick: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var deepSeekKeyDraft by remember { mutableStateOf("") }

    // 从「账号」页返回后刷新登录状态展示。
    LaunchedEffect(Unit) { viewModel.refreshSessionState() }

    // 下载结果只是一句一次性反馈，几秒后退回常驻副标题。
    LaunchedEffect(uiState.offlineMessage) {
        if (uiState.offlineMessage != null) {
            delay(4_000)
            viewModel.consumeOfflineMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        // 返回行 + 大标题（设计稿 09 顶部）
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBackIos,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = "返回",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 14.dp),
        )

        // 账号排最前：它是这页唯一有「状态」的东西，也是出问题时用户来找的答案。
        SectionHeader("账号")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            ValueRow(
                label = "账号与登录",
                value = when {
                    uiState.isWebSessionActive ->
                        uiState.sessionUsername?.takeIf(String::isNotBlank)?.let { "$it · 已登录" } ?: "已登录"
                    uiState.isTokenSet -> "仅 Token"
                    else -> "未登录"
                },
                onClick = onAccountClick,
            )
            InsetDivider()
            SwitchRow(
                label = "自动导入网页关注节点",
                subtitle = if (uiState.isWebSessionActive) {
                    "自动导入网页收藏；手动关注与取消关注始终同步官网"
                } else {
                    "网页登录后自动导入；未登录时仅保存本地关注"
                },
                checked = uiState.autoSyncFollowedNodes,
                enabled = uiState.isWebSessionActive,
                onCheckedChange = viewModel::setAutoSyncFollowedNodes,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("通知提醒")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            var permissionHint by remember { mutableStateOf<String?>(null) }
            // Android 13+ 发通知要先拿运行时权限；拒绝就不打开开关，免得用户以为已经在推。
            val notificationPermission = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.setNotificationPushEnabled(granted)
                permissionHint = if (granted) null else "系统未允许本应用发送通知，请到系统设置里打开后再试"
            }
            SwitchRow(
                label = "新提醒推送",
                subtitle = when {
                    !uiState.isTokenSet -> "需要先在「账号与登录」配置 Personal Access Token"
                    uiState.notificationPushEnabled ->
                        "每 ${uiState.notificationPushIntervalMinutes} 分钟检查一次，有新提醒时发系统通知"
                    else -> "定时检查 V2EX 提醒，有回复、提到或感谢时发系统通知"
                },
                checked = uiState.notificationPushEnabled,
                enabled = uiState.isTokenSet,
                onCheckedChange = { on ->
                    val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionHint = null
                        viewModel.setNotificationPushEnabled(on)
                    }
                },
            )
            InsetDivider()
            ValueRow(
                label = "检查间隔",
                value = "${uiState.notificationPushIntervalMinutes} 分钟",
                onClick = viewModel::cycleNotificationPushInterval,
            )
            Text(
                text = (permissionHint?.let { "$it\n" } ?: "") +
                    "由系统定时任务轮询，最短 15 分钟，不是实时。部分手机系统会限制后台任务，" +
                    "收不到提醒时请在系统设置里允许本应用自启动并关闭电池优化。",
                style = MaterialTheme.typography.labelSmall,
                color = if (permissionHint != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("每日签到")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            // 通知只用来提醒失败：没给权限也照样签到，所以不管授权结果都打开开关。
            val checkinPermission = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { viewModel.setAutoCheckinEnabled(true) }
            SwitchRow(
                label = "自动签到",
                subtitle = when {
                    !uiState.isWebSessionActive -> "需要先在「账号与登录」网页登录 V2EX"
                    uiState.autoCheckinEnabled -> uiState.autoCheckinStatus ?: "已开启，正在签到…"
                    else -> "每天自动领取 V2EX 每日登录奖励"
                },
                checked = uiState.autoCheckinEnabled,
                enabled = uiState.isWebSessionActive,
                onCheckedChange = { on ->
                    val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        checkinPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setAutoCheckinEnabled(on)
                    }
                },
            )
            Text(
                text = "打开 App 时和后台定时任务都会尝试签到，签过的当天不再重复访问。" +
                    "部分手机系统会限制后台任务，这时以打开 App 时补签为准。失败（如网页登录失效）时发一条通知。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("主题")
        ThemeTiles(selected = uiState.darkMode, onSelect = viewModel::setDarkMode)

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("主题色")
        PaletteRow(selected = uiState.theme, onSelect = viewModel::setTheme)

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("应用图标")
        AppIconRow(selected = uiState.appIcon, onSelect = viewModel::setAppIcon)

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("底栏")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            SwitchRow(
                label = "液态玻璃",
                subtitle = if (isLiquidGlassSupported) {
                    "底栏悬浮成一枚毛玻璃胶囊，内容从下方滚过"
                } else {
                    "需要 Android 12 及以上"
                },
                checked = uiState.liquidGlassEnabled && isLiquidGlassSupported,
                onCheckedChange = viewModel::setLiquidGlassEnabled,
                enabled = isLiquidGlassSupported,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("正文")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            // 正文字号 + Slider
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "正文字号",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${uiState.fontSize.toInt()} pt",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "A", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = uiState.fontSize,
                        onValueChange = viewModel::setFontSize,
                        valueRange = 13f..21f,
                        steps = 7,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    )
                    Text(text = "A", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            InsetDivider()
            ValueRow(
                label = "行距",
                value = LINE_SPACING_LABELS.getValue(uiState.lineSpacing),
                onClick = { viewModel.setLineSpacing(uiState.lineSpacing.next()) },
            )
            InsetDivider()
            ValueRow(
                label = "代码块等宽样式",
                value = MONO_FONT_LABELS.getValue(uiState.monoFont),
                onClick = { viewModel.setMonoFont(uiState.monoFont.next()) },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("阅读")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            SwitchRow(
                label = "记住阅读进度",
                checked = uiState.rememberReadingPosition,
                onCheckedChange = viewModel::setRememberReadingPosition,
            )
            InsetDivider()
            SwitchRow(
                label = "标记已读的话题变灰",
                checked = uiState.dimReadTopics,
                onCheckedChange = viewModel::setDimReadTopics,
            )
        }

        MemberTagSettingsSection(onManageClick = onMemberTagsClick)

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("离线与缓存")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            OfflinePrefetchRow(
                progress = uiState.offlineProgress,
                message = uiState.offlineMessage,
                topicCount = uiState.offlineTopicCount,
                onClick = viewModel::prefetchOffline,
            )
            InsetDivider()
            SwitchRow(
                label = "自动离线关注节点",
                subtitle = if (uiState.offlineOnWifiOnly) "仅 Wi-Fi 下载" else "使用任意网络下载",
                checked = uiState.autoOfflineFollowedNodes,
                onCheckedChange = viewModel::setAutoOfflineFollowedNodes,
            )
            InsetDivider()
            SwitchRow(
                label = "仅在 Wi-Fi 下载",
                checked = uiState.offlineOnWifiOnly,
                onCheckedChange = viewModel::setOfflineOnWifiOnly,
            )
            InsetDivider()
            ValueRow(
                label = "清空缓存",
                value = formatCacheSize(uiState.cacheByteSize),
                showChevron = false,
                onClick = viewModel::clearCache,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("AI 摘要")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DeepSeek API Key", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (uiState.isDeepSeekConfigured) "已安全保存在本机" else "用于手动生成话题摘要",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.isDeepSeekConfigured) {
                        Text(
                            "已配置",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                SecureCredentialField(
                    value = deepSeekKeyDraft,
                    onValueChange = { deepSeekKeyDraft = it },
                    placeholder = if (uiState.isDeepSeekConfigured) "输入新 Key 可替换" else "sk-…",
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (uiState.isDeepSeekConfigured) {
                        TextButton(
                            onClick = {
                                    viewModel.clearDeepSeekApiKey()
                                    deepSeekKeyDraft = ""
                            },
                        ) { Text("移除", color = MaterialTheme.colorScheme.error) }
                    }
                    FilledTonalButton(
                        onClick = {
                            viewModel.saveDeepSeekApiKey(deepSeekKeyDraft)
                            deepSeekKeyDraft = ""
                        },
                        enabled = deepSeekKeyDraft.isNotBlank(),
                        modifier = Modifier.padding(start = 6.dp),
                    ) { Text(if (uiState.isDeepSeekConfigured) "更新" else "保存") }
                }
                Text(
                    "仅在点击“生成摘要”时，帖子正文和部分回复才会发送给 DeepSeek。Key 不参与备份。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("实验性功能")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            SwitchRow(
                label = "社区脉搏",
                subtitle = "在首页显示活跃节点与回复分布",
                checked = uiState.communityPulseEnabled,
                onCheckedChange = viewModel::setCommunityPulseEnabled,
            )
            InsetDivider()
            SwitchRow(
                label = "加密 DNS 解析",
                subtitle = "域名解析改走 DoH，绕开本地 DNS 劫持",
                checked = uiState.encryptedDnsEnabled,
                onCheckedChange = viewModel::setEncryptedDnsEnabled,
            )
            InsetDivider()
            ValueRow(label = "解析线路", value = uiState.encryptedDnsResolverLabel, onClick = onEncryptedDnsClick)
            Text(
                "开启后，你打开的网址所属域名（含帖子里的第三方图床）会发给所选线路的 DNS 服务商解析。" +
                    "这能绕开本地网络的 DNS 劫持与广告注入，但不解决 IP 层封锁；线路不通时自动回退系统 DNS。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader("关于")
        V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
            ValueRow(label = "隐私政策", value = "", onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, "https://xinghelee.github.io/v2ex/privacy.html".toUri()),
                )
            })
            InsetDivider()
            ValueRow(label = "内容与屏蔽", value = "", onClick = onModerationClick)
            InsetDivider()
            ValueRow(
                label = "崩溃日志",
                value = if (remember { CrashLog.hasReport(context) }) "有记录" else "无",
                onClick = onCrashLogClick,
            )
            InsetDivider()
            ValueRow(label = "联系开发者", value = "hi@xinghelee.com", onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, "mailto:hi@xinghelee.com".toUri()))
            })
            InsetDivider()
            ValueRow(label = "V2EX API 文档", value = "", onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, "https://www.v2ex.com/help/api".toUri()))
            })
            InsetDivider()
            ValueRow(label = "版本", value = appVersionName(context), showChevron = false, onClick = null)
        }

        Text(
            text = "数据来自 V2EX 开放 API（api/v1 公开，api/v2 需要 Token）。全文搜索由社区项目 sov2ex 提供。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 14.dp),
        )

        Spacer(modifier = Modifier.height(32.dp))
    }
}

private fun appVersionName(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull() ?: ""

private fun formatCacheSize(bytes: Long): String = when {
    bytes >= 1L shl 20 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1L shl 10 -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

/** 主题色圆点行（mirrors iOS paletteSection）：46dp 渐变圆 + 选中外扩描边。 */
@Composable
private fun PaletteRow(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppTheme.entries.forEach { theme ->
            val palette = paletteFor(theme)
            val isSelected = theme == selected
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(palette.accentLight, palette.accentDeep)),
                        )
                        .border(
                            width = if (isSelected) 2.dp else 0.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            shape = CircleShape,
                        )
                        .clickable { onSelect(theme) },
                )
                Text(
                    text = palette.title,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/** 桌面图标行：和主题色同一套 46dp 圆 + 选中描边，圆里按 adaptive icon 的 72/108 可见区画前景。 */
@Composable
private fun AppIconRow(selected: AppIcon, onSelect: (AppIcon) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppIcon.entries.forEach { icon ->
                val isSelected = icon == selected
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(AppIcon.backgroundGradient))
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                shape = CircleShape,
                            )
                            .clickable { onSelect(icon) },
                        contentAlignment = Alignment.Center,
                    ) {
                        // 前景画布是 108dp、只露中间 72dp：按 108/72 放大，超出圆的部分被 clip 掉。
                        Image(
                            painter = painterResource(icon.foreground),
                            contentDescription = icon.label,
                            modifier = Modifier.requiredSize(46.dp * 108 / 72),
                        )
                    }
                    Text(
                        text = icon.label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        Text(
            text = "离开 App 后生效；桌面上原有的图标可能被启动器移除，需要重新添加",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

private fun LineSpacingPreference.next(): LineSpacingPreference =
    LineSpacingPreference.entries[(ordinal + 1) % LineSpacingPreference.entries.size]

private fun MonoFontPreference.next(): MonoFontPreference =
    MonoFontPreference.entries[(ordinal + 1) % MonoFontPreference.entries.size]

/** 主题预览瓦片（设计稿 09）：浅色 / 深色 / 跟随系统，选中加 2dp accent 边框。 */
@Composable
private fun ThemeTiles(selected: DarkModePreference, onSelect: (DarkModePreference) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeTile(
            label = "浅色",
            selected = selected == DarkModePreference.LIGHT,
            onClick = { onSelect(DarkModePreference.LIGHT) },
            modifier = Modifier.weight(1f),
        ) { LightPreview() }
        ThemeTile(
            label = "深色",
            selected = selected == DarkModePreference.DARK,
            onClick = { onSelect(DarkModePreference.DARK) },
            modifier = Modifier.weight(1f),
        ) { DarkPreview() }
        ThemeTile(
            label = "跟随系统",
            selected = selected == DarkModePreference.SYSTEM,
            onClick = { onSelect(DarkModePreference.SYSTEM) },
            modifier = Modifier.weight(1f),
        ) { SplitPreview() }
    }
}

@Composable
private fun ThemeTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(shape)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = shape,
                )
                .clickable(onClick = onClick),
        ) { preview() }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun LightPreview() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(V2Colors.CanvasLight)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFC7C7CC)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White),
        )
    }
}

@Composable
private fun DarkPreview() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF48484A)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1C1C1E)),
        )
    }
}

@Composable
private fun SplitPreview() {
    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(V2Colors.CanvasLight))
        Box(modifier = Modifier.weight(1f).fillMaxHeight().background(Color.Black))
    }
}

/** 值行：17sp 标题 + 右侧值（+ 可选 chevron），点按触发动作。 */
@Composable
internal fun ValueRow(
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    showChevron: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (showChevron) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 「立即缓存最新话题」：登机前一键把正文和回复拉到本地。 */
@Composable
private fun OfflinePrefetchRow(
    progress: OfflineSyncProgress?,
    message: String?,
    topicCount: Int,
    onClick: () -> Unit,
) {
    val subtitle = when {
        progress != null -> "正在下载 ${progress.completed}/${progress.total}"
        message != null -> message
        topicCount > 0 -> "已离线 $topicCount 篇，飞行模式下可直接阅读"
        else -> "把最新话题连回复存到本机，断网也能看"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = progress == null, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "立即缓存最新话题", style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        if (progress != null) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
internal fun InsetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * 用户标记：显示开关、管理入口、与浏览器插件 V2EX Polish 的双向同步。
 * 同步走用户自己的 V2EX 记事本（插件的备份机制），所以需要网页登录；状态源独立于 SettingsViewModel。
 */
@Composable
private fun MemberTagSettingsSection(
    onManageClick: () -> Unit,
    viewModel: MemberTagSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    // 同步结果是一句一次性反馈，几秒后退回常驻说明。
    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(8_000)
            viewModel.consumeMessage()
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    SectionHeader("用户标记")
    V2Card(modifier = Modifier.padding(horizontal = 16.dp)) {
        SwitchRow(
            label = "显示用户标记",
            subtitle = "在帖子、回复和用户页显示你给用户加的标记",
            checked = state.showMemberTags,
            onCheckedChange = viewModel::setShowMemberTags,
        )
        InsetDivider()
        ValueRow(
            label = "管理用户标记",
            value = if (state.taggedCount > 0) "${state.taggedCount} 位用户" else "",
            onClick = onManageClick,
        )
        InsetDivider()
        ValueRow(
            label = "从 V2EX Polish 同步",
            value = if (state.isSyncing) "同步中…" else "",
            showChevron = false,
            onClick = if (state.isSyncing) null else viewModel::pullFromPolish,
        )
        InsetDivider()
        ValueRow(
            label = "上传到 V2EX Polish",
            value = if (state.isSyncing) "同步中…" else "",
            showChevron = false,
            onClick = if (state.isSyncing) null else viewModel::pushToPolish,
        )
        Text(
            text = state.message
                ?: "同步走你的 V2EX 记事本：浏览器插件 V2EX Polish 会把设置备份到一篇标题为 V2EX_Polish_settings 的记事本，" +
                "App 读写同一篇，只动其中的用户标签，其余插件设置原样保留。需要先完成网页登录。",
            style = MaterialTheme.typography.labelSmall,
            color = if (state.message != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        )
    }
}
