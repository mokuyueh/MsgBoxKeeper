package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 連點版本號幾下開啟開發者模式 */
private const val ABOUT_EGG_TAPS = 7

/**
 * 1.3.3：關於頁面（參考三星 One UI 的「關於」頁）。
 * L2 右上角「i」打開系統的應用程式資訊；中間是 App 圖示、名稱與版本號；
 * L4 下方按鈕打開更新紀錄；L5 連點版本號開啟開發者模式。
 * L3「更新」按鈕等上架 Google Play 之後再加。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val icon = remember { AppIconCache.round(context, context.packageName) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "-"
    }
    var showChangelog by remember { mutableStateOf(false) }

    // L5：連點版本號的彩蛋（停太久沒有繼續點就重新計算）
    var taps by remember { mutableIntStateOf(0) }
    var resetJob by remember { mutableStateOf<Job?>(null) }
    var lastToast by remember { mutableStateOf<Toast?>(null) }
    fun toast(text: String) {
        lastToast?.cancel()
        lastToast = Toast.makeText(context, text, Toast.LENGTH_SHORT).also { it.show() }
    }
    fun onVersionTap() {
        taps += 1
        resetJob?.cancel()
        resetJob = scope.launch {
            delay(1500)
            taps = 0
        }
        val left = ABOUT_EGG_TAPS - taps
        when {
            settings.devMode && taps >= 3 -> {
                taps = 0
                toast(context.getString(R.string.dev_already))
            }
            left <= 0 -> {
                taps = 0
                scope.launch { repo.setDevMode(true) }
                toast(context.getString(R.string.dev_enabled))
            }
            taps >= 3 -> toast(context.getString(R.string.egg_countdown, left))
        }
    }

    // 1.4.6：跟其他設定頁一樣，往下拉會出現大標題
    LargeTitleScaffold(
        title = stringResource(R.string.settings_about),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.settings_about), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    // L2：打開系統的「應用程式資訊」（清快取、改權限等）
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) {
                        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.about_app_info))
                    }
                }
            )
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val pageHeight = maxHeight
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = pageHeight)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.6f))
            if (icon != null) {
                Image(
                    icon, contentDescription = null,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(28.dp))
                )
                Spacer(Modifier.height(20.dp))
            }
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.about_version, version),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onVersionTap() }
                    .padding(8.dp)
            )
            Spacer(Modifier.weight(1f))
            // L4：更新紀錄
            BlockGroup(Modifier.widthIn(max = 420.dp), side = 0.dp) {
                BlockItem(
                    modifier = Modifier.clickable { showChangelog = true },
                    headlineContent = { Text(stringResource(R.string.changelog_title)) },
                    trailingContent = { BlockArrow() }
                )
            }
            Spacer(Modifier.height(32.dp))
        }
        }
    }

    SubPage(showChangelog, stringResource(R.string.changelog_title), { showChangelog = false }) { ChangelogContent() }
}
