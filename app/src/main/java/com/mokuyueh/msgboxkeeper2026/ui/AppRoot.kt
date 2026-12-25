package com.mokuyueh.msgboxkeeper2026.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.asPaddingValues
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.ui.theme.LineThemeData
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalTextSpec
import com.mokuyueh.msgboxkeeper2026.ui.theme.NavTextScope
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
import com.mokuyueh.msgboxkeeper2026.ui.theme.drawLayer
import com.mokuyueh.msgboxkeeper2026.ui.theme.themePxToDp

/**
 * themeIcon：套用 LINE 主題時用哪個分頁的圖示（首頁＝主頁、訊息＝聊天、收藏＝VOOM、通知＝通話、設定＝錢包）；
 * 主題裡沒有這個圖示時改用 themeFallback（通知：LINE TODAY）
 */
private data class Tab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val themeIcon: String,
    val themeFallback: String? = null,
    /** 自己畫的圖示（向量圖檔）；有的話優先用它 */
    val iconRes: Int? = null
)

/** 所有可能出現的分頁（收藏要在「實驗室」開啟；通知要在開發者選項開啟「通知記錄」） */
private val ALL_TABS = listOf(
    Tab("home", R.string.nav_home, Icons.Filled.Home, "home", iconRes = R.drawable.ic_tab_home),
    Tab("messages", R.string.nav_messages, Icons.AutoMirrored.Filled.Chat, "chat", iconRes = R.drawable.ic_tab_messages),
    Tab("keep", R.string.nav_keep, Icons.Filled.Bookmark, "voom"),
    Tab("notilog", R.string.nav_notilog, Icons.Filled.Notifications, "call", "today", iconRes = R.drawable.ic_notilog),
    Tab("settings", R.string.nav_settings, Icons.Filled.Settings, "wallet")
)

private fun visibleTabs(keepOn: Boolean, notiLogTab: Boolean) = ALL_TABS.filter {
    (it.route != "keep" || keepOn) && (it.route != "notilog" || notiLogTab)
}

/** 目前顯示在底部導覽列的分頁 */
private val LocalTabs = compositionLocalOf { visibleTabs(keepOn = true, notiLogTab = false) }

private fun chatRoute(conversationKey: String, focusMessageId: Long = -1L) =
    "chat/" + Uri.encode(conversationKey) + "?focus=" + focusMessageId

private fun NavHostController.openChat(conversationKey: String, focusMessageId: Long = -1L) {
    navigate(chatRoute(conversationKey, focusMessageId)) { launchSingleTop = true }
}

/** 整個 APP 的骨架：底部分頁按鈕＋各頁面切換 */
@Composable
fun AppRoot(
    startTab: String,
    onTabRemembered: (String) -> Unit,
    openConversation: String?,
    onConversationOpened: () -> Unit,
    openMessagesTab: Boolean = false,
    onMessagesTabOpened: () -> Unit = {},
    /** 從 LINE「傳送聊天記錄」分享進來的檔案 */
    sharedImport: SharedImport? = null,
    onSharedImportHandled: () -> Unit = {},
    /** 還沒看過歡迎畫面（初次使用導覽） */
    showOnboarding: Boolean = false,
    /** 歡迎畫面看完（true）或要求重新播放（false） */
    onOnboardingDone: (Boolean) -> Unit = {},
    /** 從分享選單「存到收藏」進來：打開收藏分頁 */
    openKeep: Boolean = false,
    onKeepOpened: () -> Unit = {},
    /** 「實驗室」的收藏開關 */
    keepOn: Boolean = true,
    /** 開發者模式的「通知記錄」是否開啟（開啟才有「通知」分頁） */
    notiLogTab: Boolean = false
) {
    val tabs = remember(keepOn, notiLogTab) { visibleTabs(keepOn, notiLogTab) }
    val nav = rememberNavController()
    // 1.3.0 大螢幕：目前的版面，以及兩欄模式下每個分頁右欄顯示的內容
    // （chat:<focus>:<key>＝聊天室、set:<route>＝設定子頁面、keepfolder＝收藏的照片與檔案、noti:<id>＝一則通知、notidebug:<id>＝偵錯資訊）
    val wide = rememberWideLayout()
    val details = androidx.compose.runtime.saveable.rememberSaveable(saver = DetailSaver) {
        androidx.compose.runtime.mutableStateMapOf<String, String>()
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 開啟時回到上次的分頁（只在第一次決定，之後不再改，避免畫面被重設）
    val startDestination = remember { if (tabs.any { it.route == startTab }) startTab else "home" }
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 記住目前的分頁；在聊天室或搜尋頁時記成「訊息」，下次打開回到訊息列表；
    // 在收藏的資料夾、搜尋，或從那裡打開的收藏，記成「收藏」
    LaunchedEffect(backStackEntry) {
        val route = currentRoute ?: return@LaunchedEffect
        val key = backStackEntry?.arguments?.getString("key")
        onTabRemembered(
            when {
                ALL_TABS.any { it.route == route } -> route
                route == "themes" || route == "colors" || route == "display" || route == "fonts" || route == "chat_notifications" || route == "notifications" || route == "backup" || route == "clear_data" || route == "notilog_settings" ||
                    route == "dev_options" || route == "delay_log" || route == "shizuku_test" || route == "line_album_settings" || route.startsWith("guide") -> "settings"
                route.startsWith("notilog_") -> "notilog"
                route.startsWith("keep_") -> "keep"
                route.startsWith("chat/") && KeepStore.isKeep(key) -> "keep"
                else -> "messages"
            }
        )
    }

    // 從通知點進來：直接打開該聊天室
    LaunchedEffect(openConversation) {
        if (openConversation != null) {
            nav.openChat(openConversation)
            onConversationOpened()
        }
    }

    // 分享進來的檔案：LINE 主題就匯入主題；聊天記錄就顯示匯入確認，完成後打開那個聊天室
    sharedImport?.let { shared ->
        SharedFileHandler(shared) { key ->
            onSharedImportHandled()
            if (key != null) nav.openChat(key)
        }
    }
    // T8：LINE 主題相關的錯誤（例如匯入失敗），套用主題時顯示主題的錯誤圖
    ThemeErrorHost()
    /** 打開聊天室：兩欄模式開在右欄，否則整頁打開 */
    fun openChatIn(tab: String, key: String, focus: Long = -1L) {
        if (wide.twoPane) details[tab] = "chat:$focus:$key" else nav.openChat(key, focus)
    }
    /** 打開設定的子頁面：兩欄模式開在右欄 */
    fun openSettingsPage(route: String) {
        if (wide.twoPane) details["settings"] = "set:$route" else nav.navigate(route) { launchSingleTop = true }
    }

    // X1：版面切換時，正在看的內容不跳掉
    // 變寬：整頁打開的聊天室／設定子頁面／收藏資料夾，搬進右欄；變窄：右欄的內容改成整頁打開
    LaunchedEffect(wide.twoPane, currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        if (wide.twoPane) {
            val prev = nav.previousBackStackEntry?.destination?.route ?: return@LaunchedEffect
            val args = backStackEntry?.arguments
            when {
                route.startsWith("chat/") && (prev == "home" || prev == "messages") -> {
                    val key = args?.getString("key").orEmpty()
                    if (key.isNotEmpty()) {
                        details[prev] = "chat:${args?.getLong("focus") ?: -1L}:$key"
                        nav.popBackStack()
                    }
                }
                route in SETTINGS_PANES && prev == "settings" -> {
                    details["settings"] = "set:$route"
                    nav.popBackStack()
                }
                route == "keep_folder" && prev == "keep" -> {
                    details["keep"] = "keepfolder"
                    nav.popBackStack()
                }
                (route.startsWith("notilog_full/") || route.startsWith("notilog_debug/")) && prev == "notilog" -> {
                    val kind = if (route.startsWith("notilog_full/")) "noti" else "notidebug"
                    details["notilog"] = "$kind:${args?.getLong("id") ?: -1L}"
                    nav.popBackStack()
                }
            }
        } else if (ALL_TABS.any { it.route == route }) {
            val d = details.remove(route) ?: return@LaunchedEffect
            when {
                d.startsWith("chat:") -> parseChatDetail(d)?.let { (focus, key) -> nav.openChat(key, focus) }
                d.startsWith("set:") -> nav.navigate(d.removePrefix("set:")) { launchSingleTop = true }
                d == "keepfolder" -> nav.navigate("keep_folder") { launchSingleTop = true }
                d.startsWith("noti:") -> nav.navigate("notilog_full/" + d.removePrefix("noti:")) { launchSingleTop = true }
                d.startsWith("notidebug:") -> nav.navigate("notilog_debug/" + d.removePrefix("notidebug:")) { launchSingleTop = true }
            }
        }
    }

    fun selectTab(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // 換頁動畫：跟 LINE 一樣左右滑動（新頁面從右邊滑進來，返回時往右滑出、下面的頁面微微跟著滑回來）；
    // 三個分頁之間切換不做動畫。用返回手勢時，頁面會跟著手指移動（預測返回 Predictive back）
    val slide = tween<IntOffset>(durationMillis = 300)
    fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
        ALL_TABS.any { it.route == initialState.destination.route } && ALL_TABS.any { it.route == targetState.destination.route }

    LaunchedEffect(openKeep) {
        if (openKeep) {
            if (keepOn) selectTab("keep")
            onKeepOpened()
        }
    }

    // 泡泡「返回箭頭」：切到「訊息」分頁
    LaunchedEffect(openMessagesTab) {
        if (openMessagesTab) {
            selectTab("messages")
            onMessagesTabOpened()
        }
    }

    // 「帶我去看」：打開那個設定頁，並醒目顯示指定的項目（target＝頁面#項目）
    fun go(target: String) {
        val route = target.substringBefore('#')
        SettingHighlight.pending.value = target.substringAfter('#', "").ifEmpty { null }
        if (route != "settings") nav.navigate(route) { launchSingleTop = true }
        // 從設定點進使用說明的：直接退回設定分頁；其他地方來的：切換過去（不還原上次停在哪一頁）
        else if (!nav.popBackStack("settings", false)) nav.navigate("settings") {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
    }
    fun openHelper() {
        scope.launch {
            HelperChat.ensure(context)
            nav.openChat(HelperChat.KEY)
        }
    }

    /** 聊天室內容（整頁或右欄共用）：收藏、小幫手、一般聊天室 */
    @Composable
    fun ChatContent(key: String, focus: Long, handle: androidx.lifecycle.SavedStateHandle, onBack: () -> Unit) {
        if (KeepStore.isKeep(key)) {
            KeepScreen(
                inTab = false,
                focusMessageId = focus,
                onBack = onBack,
                onOpenFolder = { nav.navigate("keep_folder") { launchSingleTop = true } },
                onOpenSearch = { nav.navigate("keep_search") { launchSingleTop = true } }
            )
        } else if (HelperChat.isHelper(key)) {
            HelperChatScreen(
                onBack = onBack,
                onOpenGuide = { nav.navigate("guide") { launchSingleTop = true } }
            )
        } else {
            val jump by handle.getStateFlow("jump", -1L).collectAsStateWithLifecycle()
            ChatScreen(
                conversationKey = key,
                focusMessageId = focus,
                onBack = onBack,
                onOpenFiles = { nav.navigate("chat_files/" + Uri.encode(key)) { launchSingleTop = true } },
                jumpTo = jump,
                onJumpHandled = { handle["jump"] = -1L }
            )
        }
    }

    /** 兩欄模式的右欄：依分頁顯示聊天室、設定子頁面、收藏資料夾或通知內容；沒選時顯示提示 */
    @Composable
    fun DetailPane(tab: String, handle: androidx.lifecycle.SavedStateHandle, d: String?) {
        val close = { details.remove(tab); Unit }
        when {
            d == null -> when (tab) {
                "settings" -> PanePlaceholder(Icons.Filled.Settings, stringResource(R.string.pane_pick_setting))
                "keep" -> PanePlaceholder(Icons.Filled.FolderOpen, stringResource(R.string.pane_pick_keep))
                "notilog" -> PanePlaceholder(Icons.Filled.Notifications, stringResource(R.string.pane_pick_noti))
                "home" -> PanePlaceholder(Icons.AutoMirrored.Filled.Chat, stringResource(R.string.pane_pick_message))
                else -> PanePlaceholder(Icons.AutoMirrored.Filled.Chat, stringResource(R.string.pane_pick_chat))
            }
            d.startsWith("chat:") -> parseChatDetail(d)?.let { (focus, key) ->
                // 換聊天室時整個重建，捲動位置與草稿不會混到別的聊天室
                androidx.compose.runtime.key(d) { ChatContent(key, focus, handle, close) }
            }
            d.startsWith("set:") -> androidx.compose.runtime.key(d) {
                when (d.removePrefix("set:")) {
                    // LINE 主題頁從「主題與配色」進去，返回時回到「主題與配色」
                    "themes" -> ThemeScreen(onBack = { details["settings"] = "set:colors" })
                    "colors" -> ColorsScreen(onBack = close, onOpenLineThemes = { details["settings"] = "set:themes" })
                    "display" -> DisplayScreen(onBack = close, onOpenFonts = { details["settings"] = "set:fonts" })
                    // 字型樣式從「字體大小與螢幕縮放」進去，返回時回到那一頁
                    "fonts" -> FontsScreen(onBack = { details["settings"] = "set:display" })
                    "notifications" -> NotificationSettingsScreen(onBack = close, onOpenChatNotifications = { details["settings"] = "set:chat_notifications" })
                    // 聊天室通知從「通知」進去，返回時回到那一頁
                    "chat_notifications" -> ChatNotificationsScreen(onBack = { details["settings"] = "set:notifications" })
                    "backup" -> BackupScreen(onBack = close)
                    "clear_data" -> ClearDataScreen(onBack = close)
                    "notilog_settings" -> NotiLogSettingsScreen(onBack = close)
                    "line_album_settings" -> LineAlbumSettingsScreen(onBack = close)
                    "dev_options" -> DevOptionsScreen(
                        onBack = close,
                        onOpenDelayLog = { nav.navigate("delay_log") { launchSingleTop = true } },
                        onOpenShizukuTest = { nav.navigate("shizuku_test") { launchSingleTop = true } }
                    )
                    "about" -> AboutScreen(onBack = close)
                    "guide" -> GuideScreen(
                        onBack = close,
                        onOpenTopic = { nav.navigate("guide/" + it.name) { launchSingleTop = true } },
                        onOpenHelper = { openHelper() },
                        onReplayOnboarding = { onOnboardingDone(false) }
                    )
                    else -> LaunchedEffect(Unit) { details.remove(tab) }
                }
            }
            d == "keepfolder" -> KeepFolderScreen(
                onBack = close,
                onShowInChat = { id -> nav.openChat(KeepStore.KEY, id) }
            )
            d.startsWith("noti:") -> {
                val id = d.removePrefix("noti:").toLongOrNull() ?: -1L
                androidx.compose.runtime.key(id) {
                    NotiLogDetailPane(
                        id = id,
                        onClose = close,
                        // N6：偵錯資訊也留在右欄，左邊清單不動
                        onOpenDebug = { details[tab] = "notidebug:$it" }
                    )
                }
            }
            d.startsWith("notidebug:") -> {
                val id = d.removePrefix("notidebug:").toLongOrNull() ?: -1L
                // 返回：回到同一則通知的完整顯示
                val back = { details[tab] = "noti:$id" }
                androidx.activity.compose.BackHandler { back() }
                androidx.compose.runtime.key(id) { NotiLogDebugScreen(id = id, onBack = back) }
            }
        }
    }

    /** 兩欄模式才傳入右欄內容（窄螢幕傳 null，維持原本一整頁） */
    fun paneFor(tab: String, handle: androidx.lifecycle.SavedStateHandle): (@Composable () -> Unit)? {
        if (!wide.twoPane) return null
        val pane: @Composable () -> Unit = {
            // F14：從這個分頁打開的設定頁顯示在右欄
            // 原本的右欄內容留著（設定頁可能是它打開的），設定頁蓋在上面
            Box(Modifier.fillMaxSize()) {
                if (tab == "settings") {
                    // C6：設定的子頁面和手機一樣有滑入、滑出動畫；直接換到同一層的另一頁時不滑動
                    AnimatedContent(
                        targetState = details[tab],
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val to = settingsDepth(targetState)
                            val now = settingsDepth(initialState)
                            when {
                                to > now -> slideInHorizontally(slide) { it } togetherWith slideOutHorizontally(slide) { -it / 4 }
                                to < now -> (slideInHorizontally(slide) { -it / 4 } togetherWith slideOutHorizontally(slide) { it })
                                    .apply { targetContentZIndex = -1f }
                                else -> EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "settingsPane"
                    ) { d ->
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { DetailPane(tab, handle, d) }
                    }
                } else {
                    DetailPane(tab, handle, details[tab])
                }
                SubPageHost()
            }
        }
        return pane
    }

    Box(Modifier.fillMaxSize()) {
    CompositionLocalProvider(
        LocalTipsAllowed provides !showOnboarding,
        LocalTabs provides tabs,
        LocalWideLayout provides wide
    ) {
    NavHost(
        navController = nav,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { if (isTabSwitch()) EnterTransition.None else slideInHorizontally(slide) { it } },
        exitTransition = { if (isTabSwitch()) ExitTransition.None else slideOutHorizontally(slide) { -it / 4 } },
        popEnterTransition = { if (isTabSwitch()) EnterTransition.None else slideInHorizontally(slide) { -it / 4 } },
        popExitTransition = { if (isTabSwitch()) ExitTransition.None else slideOutHorizontally(slide) { it } }
    ) {
        composable("home") { entry ->
            TabPage("home", ::selectTab, paneFor("home", entry.savedStateHandle), details["home"] != null, { details.remove("home") }) {
                HomeScreen(onOpenConversation = { openChatIn("home", it) })
            }
        }
        composable("messages") { entry ->
            TabPage("messages", ::selectTab, paneFor("messages", entry.savedStateHandle), details["messages"] != null, { details.remove("messages") }) {
                // 右欄開著的聊天室：在清單上標示選取
                val selectedKey = if (wide.twoPane) details["messages"]?.let { parseChatDetail(it)?.second } else null
                CompositionLocalProvider(LocalPaneSelection provides selectedKey) {
                ConversationsScreen(
                    onOpenConversation = { openChatIn("messages", it) },
                    onOpenSearch = { nav.navigate("search") { launchSingleTop = true } }
                )
                }
            }
        }
        composable("keep") { entry ->
            TabPage("keep", ::selectTab, paneFor("keep", entry.savedStateHandle), details["keep"] != null, { details.remove("keep") }) {
                KeepScreen(
                    inTab = true,
                    onOpenFolder = {
                        if (wide.twoPane) details["keep"] = "keepfolder"
                        else nav.navigate("keep_folder") { launchSingleTop = true }
                    },
                    onOpenSearch = { nav.navigate("keep_search") { launchSingleTop = true } }
                )
            }
        }
        composable("keep_folder") {
            KeepFolderScreen(
                onBack = { nav.popBackStack() },
                onShowInChat = { id -> nav.openChat(KeepStore.KEY, id) }
            )
        }
        // 一般聊天室的「檔案」：這個聊天室的照片、影片、檔案與連結
        composable(
            route = "chat_files/{key}",
            arguments = listOf(navArgument("key") { type = NavType.StringType })
        ) { entry ->
            KeepFolderScreen(
                onBack = { nav.popBackStack() },
                onShowInChat = { id ->
                    // 回到聊天室並捲到那則訊息
                    nav.previousBackStackEntry?.savedStateHandle?.set("jump", id)
                    nav.popBackStack()
                },
                conversationKey = entry.arguments?.getString("key").orEmpty(),
                onOpenAlbumSettings = { nav.navigate("line_album_settings") { launchSingleTop = true } }
            )
        }
        composable("line_album_settings") {
            LineAlbumSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable("keep_search") {
            SearchScreen(
                onBack = { nav.popBackStack() },
                onOpenMessage = { key, id -> nav.openChat(key, id) },
                keepOnly = true
            )
        }
        composable("settings") { entry ->
            TabPage("settings", ::selectTab, paneFor("settings", entry.savedStateHandle), details["settings"] != null, { details.remove("settings") }) {
                SettingsScreen(
                    onOpenColors = { openSettingsPage("colors") },
                    onOpenDisplay = { openSettingsPage("display") },
                    onOpenNotifications = { openSettingsPage("notifications") },
                    onOpenGuide = { openSettingsPage("guide") },
                    onOpenNotiLogSettings = { openSettingsPage("notilog_settings") },
                    onOpenBackup = { openSettingsPage("backup") },
                    onOpenClear = { openSettingsPage("clear_data") },
                    onOpenDevOptions = { openSettingsPage("dev_options") },
                    onOpenLineAlbum = { openSettingsPage("line_album_settings") },
                    onOpenAbout = { openSettingsPage("about") }
                )
            }
        }
        // 開發者模式：通知記錄
        composable("notilog") { entry ->
            TabPage("notilog", ::selectTab, paneFor("notilog", entry.savedStateHandle), details["notilog"] != null, { details.remove("notilog") }) {
                NotiLogScreen(
                    onOpenDebug = { id ->
                        if (wide.twoPane) details["notilog"] = "notidebug:$id"
                        else nav.navigate("notilog_debug/$id") { launchSingleTop = true }
                    },
                    onOpenApps = { nav.navigate("notilog_apps") { launchSingleTop = true } },
                    onOpenFull = { id -> nav.navigate("notilog_full/$id") { launchSingleTop = true } },
                    // X11：兩欄模式點一則通知＝在右欄顯示完整內容與功能
                    selectedId = if (wide.twoPane) details["notilog"]?.substringAfter(':')?.toLongOrNull() else null,
                    onSelect = if (wide.twoPane) ({ id -> details["notilog"] = "noti:$id" }) else null
                )
            }
        }
        composable(
            route = "notilog_debug/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            NotiLogDebugScreen(id = entry.arguments?.getLong("id") ?: -1L, onBack = { nav.popBackStack() })
        }
        // K4：手機上完整顯示一則通知（跟大螢幕右欄同一個畫面）
        composable(
            route = "notilog_full/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            NotiLogDetailPane(
                id = entry.arguments?.getLong("id") ?: -1L,
                onClose = { nav.popBackStack() },
                onOpenDebug = { id -> nav.navigate("notilog_debug/$id") { launchSingleTop = true } }
            )
        }
        composable("notilog_settings") {
            NotiLogSettingsScreen(onBack = { nav.popBackStack() })
        }
        composable("notilog_apps") {
            NotiLogAppsScreen(onBack = { nav.popBackStack() })
        }
        composable("dev_options") {
            DevOptionsScreen(
                onBack = { nav.popBackStack() },
                onOpenDelayLog = { nav.navigate("delay_log") { launchSingleTop = true } },
                onOpenShizukuTest = { nav.navigate("shizuku_test") { launchSingleTop = true } }
            )
        }
        composable("shizuku_test") {
            ShizukuTestScreen(onBack = { nav.popBackStack() })
        }
        composable("delay_log") {
            DelayLogScreen(onBack = { nav.popBackStack() })
        }
        composable("themes") {
            ThemeScreen(onBack = { nav.popBackStack() })
        }
        composable("colors") {
            ColorsScreen(
                onBack = { nav.popBackStack() },
                onOpenLineThemes = { nav.navigate("themes") { launchSingleTop = true } }
            )
        }
        composable("display") {
            DisplayScreen(
                onBack = { nav.popBackStack() },
                onOpenFonts = { nav.navigate("fonts") { launchSingleTop = true } }
            )
        }
        composable("fonts") {
            FontsScreen(onBack = { nav.popBackStack() })
        }
        composable("notifications") {
            NotificationSettingsScreen(
                onBack = { nav.popBackStack() },
                onOpenChatNotifications = { nav.navigate("chat_notifications") { launchSingleTop = true } }
            )
        }
        composable("backup") {
            BackupScreen(onBack = { nav.popBackStack() })
        }
        composable("clear_data") {
            ClearDataScreen(onBack = { nav.popBackStack() })
        }
        composable("chat_notifications") {
            ChatNotificationsScreen(onBack = { nav.popBackStack() })
        }
        composable("about") {
            AboutScreen(onBack = { nav.popBackStack() })
        }
        composable("guide") {
            GuideScreen(
                onBack = { nav.popBackStack() },
                onOpenTopic = { nav.navigate("guide/" + it.name) { launchSingleTop = true } },
                onOpenHelper = { openHelper() },
                onReplayOnboarding = { onOnboardingDone(false) }
            )
        }
        composable(
            route = "guide/{topic}",
            arguments = listOf(navArgument("topic") { type = NavType.StringType })
        ) { entry ->
            val topic = GuideTopic.entries.firstOrNull { it.name == entry.arguments?.getString("topic") }
            if (topic == null) {
                LaunchedEffect(Unit) { nav.popBackStack() }
            } else {
                GuideTopicScreen(topic, onBack = { nav.popBackStack() }, onGo = ::go)
            }
        }
        composable("search") {
            SearchScreen(
                onBack = { nav.popBackStack() },
                onOpenMessage = { key, id -> nav.openChat(key, id) }
            )
        }
        composable(
            route = "chat/{key}?focus={focus}",
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("focus") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { entry ->
            val key = entry.arguments?.getString("key").orEmpty()
            ChatContent(key, entry.arguments?.getLong("focus") ?: -1L, entry.savedStateHandle) { nav.popBackStack() }
        }
    }

    }

    // 右欄換成別的內容（例如點了另一個設定項目）時，先關掉目前的設定頁
    val detailSnapshot = details.toMap()
    LaunchedEffect(detailSnapshot) { SubPageBus.current?.onBack?.invoke() }

    // F14：設定頁（原本的對話方塊）：兩欄模式在分頁上時顯示在右欄，其他時候整頁蓋在最上面
    run {
        val onTab = ALL_TABS.any { it.route == backStackEntry?.destination?.route }
        CompositionLocalProvider(LocalWideLayout provides wide) {
            SubPageHost(show = !(wide.twoPane && onTab))
        }
    }

    // 歡迎畫面蓋在最上面；看完後建立小幫手並打開它
    if (showOnboarding) {
        OnboardingScreen(onFinish = {
            scope.launch {
                HelperChat.ensure(context)
                onOnboardingDone(true)
                nav.openChat(HelperChat.KEY)
            }
        })
    }
    }
}

/**
 * 分頁（首頁／訊息／收藏／通知記錄／設定）：底部導覽列屬於分頁本身，換頁滑動時跟著列表一起移動；
 * 聊天室等頁面整頁蓋在上面，返回時不會因為導覽列出現而被擠壓（背景不再跳一下）。
 * 1.3.0 大螢幕：畫面夠寬、而且是橫的時候，導覽改到左側窄邊欄（Navigation rail）；
 * 再寬一點（detail 不是 null）時，分成左邊清單、右邊詳細內容兩欄。
 */
@Composable
private fun TabPage(
    route: String,
    onSelect: (String) -> Unit,
    detail: (@Composable () -> Unit)? = null,
    hasDetail: Boolean = false,
    onCloseDetail: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val wide = LocalWideLayout.current
    // 上一個分頁（膠囊的選取底色從那裡滑過來）；要在 rememberTabEntered 更新紀錄之前先讀
    val from = remember(route) { TabMotionState.lastRoute }
    // 是不是剛從別的分頁切換進來：是的話圖示播一次小動作、選取底色從中間撐開
    val entered = rememberTabEntered(route)
    var selShown by remember(route) { mutableStateOf(!entered) }
    LaunchedEffect(route) { selShown = true }

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wide.rail) NavTextScope { SideRail(route, onSelect, selShown, entered) }
        if (detail != null) {
            // 右欄開著東西時，返回鍵先關掉右欄（右欄裡面的頁面自己的返回優先）
            androidx.activity.compose.BackHandler(enabled = hasDetail) { onCloseDetail() }
            // F15：左右比例用百分比；收藏與通知記錄左寬右窄，其他左窄右寬；左欄至少 320dp
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                val leftFraction = if (route == "keep" || route == "notilog") 0.6f else 0.4f
                // U3：螢幕縮放時，左欄最少的寬度仍照手機原本的大小算
                val paneMin = ListPaneMinWidth / LocalTextSpec.current.zoom
                val left = (maxWidth * leftFraction).coerceAtLeast(paneMin).coerceAtMost(maxWidth - paneMin / 2)
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(left).fillMaxHeight().clipToBounds()) {
                        ListPane(route, onSelect, from, entered, twoPane = true, content = content)
                    }
                    androidx.compose.material3.VerticalDivider()
                    // C6：右欄的滑入滑出動畫只在右欄範圍內，不會蓋到左欄
                    Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) { detail() }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                ListPane(route, onSelect, from, entered, twoPane = false, content = content)
            }
        }
    }
}

/**
 * 分頁的清單（兩欄時是左欄）加上底部的導覽列：
 * - 套用 LINE 主題：整條貼底的主題導覽列，清單在它上方
 * - 沒套主題（1.4.4 C1）：懸浮膠囊，清單延伸到膠囊後面，各分頁用 navSpace() 在底部留空間
 * - 左側直排（rail）時底部沒有導覽列
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ListPane(
    route: String,
    onSelect: (String) -> Unit,
    from: String?,
    entered: Boolean,
    twoPane: Boolean,
    content: @Composable () -> Unit
) {
    val lineTheme = LocalLineTheme.current
    val wide = LocalWideLayout.current
    val density = LocalDensity.current
    val context = LocalContext.current
    // 打開鍵盤時（例如在收藏打字）收起導覽列，打字框直接貼在鍵盤上方
    val imeVisible = WindowInsets.isImeVisible
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val state = remember { NavCapsuleState() }
    val height = if (wide.compactBar) CapsuleHeightCompact else CapsuleHeight
    state.inset = inset
    state.space = height + CapsuleGap * 2 + inset
    LaunchedEffect(Unit) { state.alwaysShow = isScreenReaderOn(context) }
    val connection = remember(density) {
        with(density) { state.connection(hidePx = 24.dp.toPx(), showPx = 12.dp.toPx()) }
    }
    val capsuleOn = lineTheme == null && !wide.rail
    // N9：手機橫放時，系統導覽列可能在左右側（三鍵導覽），清單不要被蓋住
    val sideInsets = if (wide.compactBar) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
    } else Modifier

    Box(Modifier.fillMaxSize().nestedScroll(connection)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).then(sideInsets)) {
                CompositionLocalProvider(LocalNavCapsule provides if (capsuleOn) state else null) { content() }
            }
            if (lineTheme != null && !wide.rail && !imeVisible) {
                // 套用 LINE 主題：分頁列用主題的花紋、圖示與文字顏色
                NavTextScope { ThemedBottomBar(lineTheme, route, onSelect, entered) }
            }
        }
        // C7：系統做捲動截圖時先不顯示，避免膠囊重複出現在長截圖上
        val capturing = LocalScrollCaptureInProgress.current
        if (capsuleOn && !capturing && (twoPane || !imeVisible)) {
            val hide by animateFloatAsState(if (state.hidden) 1f else 0f, tween(250), label = "capsule")
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(sideInsets),
                contentAlignment = Alignment.BottomCenter
            ) {
                val room = maxWidth - 16.dp
                val travel = height + CapsuleGap * 2 + inset
                NavTextScope {
                    NavCapsule(
                        items = LocalTabs.current.map { tab ->
                            CapsuleItem(tab.route, stringResource(tab.labelRes)) { tint ->
                                Box(Modifier.tabMotion(tab.route, tab.route == route && entered)) { TabIcon(tab, tint) }
                            }
                        },
                        selected = route,
                        from = from,
                        compact = wide.compactBar,
                        maxWidth = room,
                        onSelect = onSelect,
                        modifier = Modifier
                            .graphicsLayer { translationY = hide * travel.toPx() }
                            .padding(bottom = inset + CapsuleGap)
                    )
                }
            }
        }
    }
}

/**
 * X2：大螢幕的左側導覽（窄邊欄 Navigation rail）。
 * 套用 LINE 主題時用主題的分頁圖示與文字顏色、背景用主題的清單底色（不用橫向的分頁底圖）。
 */
@Composable
private fun SideRail(route: String, onSelect: (String) -> Unit, selShown: Boolean, entered: Boolean) {
    val theme = LocalLineTheme.current
    if (theme == null) {
        androidx.compose.material3.NavigationRail {
            // N10：視窗太矮放不下時可以上下捲動，不會壓縮最後一個按鈕
            Column(
                // 1.4.5 B6：按鈕上下置中（像 Play 商店、X）
                Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                LocalTabs.current.forEach { tab ->
                    val isSel = route == tab.route
                    androidx.compose.material3.NavigationRailItem(
                        selected = isSel && selShown,
                        onClick = { if (tab.route != route) onSelect(tab.route) },
                        icon = { Box(Modifier.tabMotion(tab.route, isSel && entered)) { TabIcon(tab, null) } },
                        label = { Text(stringResource(tab.labelRes), maxLines = 1) }
                    )
                }
            }
        }
        return
    }
    // N10：高度不夠放全部按鈕時，圖示與間距一起縮小；還是放不下就可以上下捲動
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier
            .fillMaxHeight()
            .width(88.dp)
            .background(theme.listBackground ?: MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
    ) {
    val tight = maxHeight < 80.dp * LocalTabs.current.size
    val iconSize = if (tight) 34.dp else 44.dp
    val itemPad = if (tight) 4.dp else 8.dp
    Column(
        // 1.4.5 B6：上下置中
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LocalTabs.current.forEach { tab ->
            val selected = route == tab.route
            val (normal, sel) = theme.tabIcons[tab.themeIcon]?.takeIf { it.first != null }
                ?: tab.themeFallback?.let { theme.tabIcons[it] }
                ?: (null to null)
            val file = if (selected) sel ?: normal else normal
            val bmp = remember(file?.path) { file?.let { ThemeImages.bitmap(it) } }
            val textColor = (if (selected) theme.tabTextSelected else theme.tabTextNormal) ?: MaterialTheme.colorScheme.onSurface
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { if (!selected) onSelect(tab.route) }
                    .padding(vertical = itemPad),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(iconSize).tabMotion(tab.route, selected && entered, themed = true), contentAlignment = Alignment.Center) {
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else {
                        TabIcon(tab, textColor)
                    }
                }
                Text(
                    stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
    }
}

/** 設定裡可以開在右欄的子頁面 */
private val SETTINGS_PANES = setOf("themes", "colors", "display", "fonts", "notifications", "chat_notifications", "backup", "clear_data", "notilog_settings", "line_album_settings", "dev_options", "guide", "about")

/** 右欄內容的保存方式（旋轉、折疊機開合後還在） */
private val DetailSaver = androidx.compose.runtime.saveable.Saver<
    androidx.compose.runtime.snapshots.SnapshotStateMap<String, String>, HashMap<String, String>>(
    save = { HashMap(it) },
    restore = { androidx.compose.runtime.mutableStateMapOf<String, String>().apply { putAll(it) } }
)

/** 設定右欄的層數：0＝還沒選、1＝設定的子頁面、2＝從子頁面再進去的頁面（決定動畫方向） */
private fun settingsDepth(d: String?): Int = when (d) {
    null -> 0
    "set:themes", "set:fonts", "set:chat_notifications" -> 2
    else -> 1
}

/** "chat:<focus>:<key>" → (focus, key) */
private fun parseChatDetail(d: String): Pair<Long, String>? {
    val rest = d.removePrefix("chat:")
    val i = rest.indexOf(':')
    if (i < 0) return null
    val key = rest.substring(i + 1)
    return (rest.substring(0, i).toLongOrNull() ?: -1L) to key
}

/**
 * 套用 LINE 主題時的底部導覽列（Navigation bar）：照 LINE 的畫法——
 * 列的高度＝背景圖原本的高度，背景只左右重複；分頁圖示照原本大小（上方透明處可以「凸出」），
 * 文字疊在圖示下方；最底下的系統導覽列（手勢條）用主題的圖，沒有就用背景圖最下緣的顏色。
 */
@Composable
private fun ThemedBottomBar(theme: LineThemeData, currentRoute: String?, onSelect: (String) -> Unit, entered: Boolean = false) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // 分頁列的高度會跟著螢幕縮放，花紋也要一起縮放才不會露出空白
    val zoom = LocalTextSpec.current.zoom
    val pattern = remember(theme, zoom) { theme.tabPattern?.let { ThemeImages.scaled(context, it, zoom) } }
    val patternSrc = remember(theme) { theme.tabPattern?.let { ThemeImages.bitmap(it) } }
    val navLayers = remember(theme) {
        theme.systemNavLayers.mapNotNull { l -> ThemeImages.scaled(context, l.file)?.let { l to it.asImageBitmap() } }
    }
    // 背景圖最下緣的顏色：給系統導覽列用
    val edgeColor = remember(theme) {
        patternSrc?.let { b -> runCatching { Color(b.getPixel(b.width / 2, b.height - 1)) }.getOrNull() }
            ?.takeIf { it.alpha > 0.5f }
    }
    val barHeight = patternSrc?.let { themePxToDp(it.height) } ?: 64.dp
    val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
    val patternBmp = remember(pattern) { pattern?.asImageBitmap() }

    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val barPx = size.height - navBottom
                if (patternBmp == null) theme.listBackground?.let { drawRect(it, size = Size(size.width, barPx)) }
                else drawRect(
                    ShaderBrush(ImageShader(patternBmp, TileMode.Repeated, TileMode.Clamp)),
                    size = Size(size.width, minOf(barPx, patternBmp.height.toFloat()))
                )
                if (navBottom > 0f) {
                    val navFill = edgeColor ?: theme.listBackground
                    navFill?.let { drawRect(it, topLeft = Offset(0f, barPx), size = Size(size.width, navBottom)) }
                    navLayers.forEach { (layer, bmp) -> drawLayer(bmp, layer, 0f, barPx, size.width, size.height) }
                }
            }
            .navigationBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().height(barHeight)) {
            LocalTabs.current.forEach { tab ->
                val selected = currentRoute == tab.route
                val (normal, sel) = theme.tabIcons[tab.themeIcon]?.takeIf { it.first != null }
                    ?: tab.themeFallback?.let { theme.tabIcons[it] }
                    ?: (null to null)
                val file = if (selected) sel ?: normal else normal
                val bmp = remember(file?.path) { file?.let { ThemeImages.bitmap(it) } }
                val textColor = (if (selected) theme.tabTextSelected else theme.tabTextNormal) ?: Color.Black
                val shadow = if (selected) theme.tabShadowSelected else theme.tabShadowNormal
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { if (!selected) onSelect(tab.route) }
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .tabMotion(tab.route, selected && entered, themed = true)
                                .size(themePxToDp(bmp.width), themePxToDp(bmp.height))
                        )
                    } else {
                        Box(Modifier.align(Alignment.Center).padding(bottom = 14.dp).tabMotion(tab.route, selected && entered, themed = true)) { TabIcon(tab, textColor) }
                    }
                    Text(
                        stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            shadow = shadow?.let { Shadow(it, Offset(0f, 1f), 3f) }
                        ),
                        color = textColor,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                    )
                }
            }
        }
    }
}

/** 記住上一次顯示的分頁，用來判斷「是不是剛切換進來」 */
private object TabMotionState { var lastRoute: String? = null }

/**
 * 這個分頁是不是剛從別的分頁切換過來：
 * 第一次打開 App、從聊天室等頁面返回同一個分頁時都不算（不播動作）。
 */
@Composable
private fun rememberTabEntered(route: String): Boolean = remember(route) {
    val last = TabMotionState.lastRoute
    TabMotionState.lastRoute = route
    last != null && last != route
}

/**
 * 分頁圖示的小動作（整顆圖示動，套用 LINE 主題的圖片也適用）：
 * 首頁＝彈一下、訊息＝放大跳出、收藏＝往下掉、通知＝鈴鐺搖晃、設定＝齒輪轉半圈。
 */
@Composable
private fun Modifier.tabMotion(route: String, play: Boolean, themed: Boolean = false): Modifier {
    val dy = remember { Animatable(0f) }      // 上下位移（dp）
    val sc = remember { Animatable(1f) }      // 縮放
    val rot = remember { Animatable(0f) }     // 旋轉（度）
    LaunchedEffect(play) {
        if (!play) return@LaunchedEffect
        when (route) {
            "home" -> {
                launch { dy.animateTo(0f, keyframes { durationMillis = 500; -6f at 175; 1f at 325 }) }
                sc.animateTo(1f, keyframes { durationMillis = 500; 1.1f at 175; 0.95f at 325 })
            }
            "messages" -> sc.animateTo(1f, keyframes { durationMillis = 450; 1.3f at 180; 0.9f at 315 })
            "keep" -> {
                dy.snapTo(-8f)
                dy.animateTo(0f, keyframes { durationMillis = 450; 2f at 270 })
            }
            "notilog" -> rot.animateTo(0f, keyframes {
                durationMillis = 600; 18f at 120; -15f at 240; 10f at 360; -5f at 480
            })
            // 設定：沒套主題是齒輪轉半圈；套主題的圖是角色，轉起來怪，改成跳一下左右晃
            "settings" -> if (themed) {
                launch { dy.animateTo(0f, keyframes { durationMillis = 500; -6f at 150; 1f at 300 }) }
                rot.animateTo(0f, keyframes { durationMillis = 500; -10f at 120; 8f at 250; -4f at 380 })
            } else {
                rot.animateTo(180f, tween(500, easing = FastOutSlowInEasing))
                rot.snapTo(0f)
            }
        }
    }
    val pivot = when {
        route == "notilog" -> TransformOrigin(0.5f, 0.15f)
        route == "settings" && themed -> TransformOrigin(0.5f, 1f) // 以腳底為軸左右晃
        else -> TransformOrigin.Center
    }
    return this.graphicsLayer {
        translationY = dy.value.dp.toPx()
        scaleX = sc.value; scaleY = sc.value
        rotationZ = rot.value
        transformOrigin = pivot
    }
}

/** 分頁圖示：自己畫的圖示優先，沒有就用 Material 圖示 */
@Composable
private fun TabIcon(tab: Tab, tint: Color?) {
    if (tab.iconRes != null) {
        if (tint != null) Icon(painterResource(tab.iconRes), contentDescription = null, tint = tint)
        else Icon(painterResource(tab.iconRes), contentDescription = null)
    } else {
        if (tint != null) Icon(tab.icon, contentDescription = null, tint = tint)
        else Icon(tab.icon, contentDescription = null)
    }
}
