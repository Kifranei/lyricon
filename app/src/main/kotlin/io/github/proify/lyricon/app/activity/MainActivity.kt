/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package io.github.proify.lyricon.app.activity

import io.github.proify.lyricon.app.compose.LocalGlassBackdrop
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.Scaffold
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import io.github.libxposed.service.XposedService
import io.github.proify.android.extensions.defaultSharedPreferences
import io.github.proify.lyricon.app.BuildConfig
import io.github.proify.lyricon.app.LyriconApp
import io.github.proify.lyricon.app.LyriconApp.Companion.addXposedServiceStateListener
import io.github.proify.lyricon.app.LyriconApp.Companion.removeXposedServiceStateListener
import io.github.proify.lyricon.app.R
import io.github.proify.lyricon.app.bridge.AppBridgeConstants
import io.github.proify.lyricon.app.bridge.LyriconBridge
import io.github.proify.lyricon.app.compose.LocalBottomBarBackdrop
import io.github.proify.lyricon.app.compose.LocalFloatingBottomBarEnabled
import io.github.proify.lyricon.app.compose.preference.rememberIntPreference
import io.github.proify.lyricon.app.compose.BarStylePrefs
import io.github.proify.lyricon.app.compose.LocalFloatingBottomBarStyle
import io.github.proify.lyricon.app.compose.LocalSharedBackgroundEnabled
import io.github.proify.lyricon.app.compose.MainBottomBar
import io.github.proify.lyricon.app.compose.MainNavigationRail
import io.github.proify.lyricon.app.compose.shouldShowNavigationRail
import io.github.proify.lyricon.app.compose.MainBottomBarItem
import io.github.proify.lyricon.app.compose.theme.AppTheme
import io.github.proify.lyricon.app.compose.effect.BgEffectBackground
import io.github.proify.lyricon.app.compose.preference.rememberBooleanPreference
import io.github.proify.lyricon.app.ui.tabs.ConfigPage
import io.github.proify.lyricon.app.ui.tabs.HomeTab
import io.github.proify.lyricon.app.ui.tabs.rememberHomeShortcutCounts
import io.github.proify.lyricon.app.ui.tabs.SettingsPage
import top.yukonga.miuix.kmp.glass.GlassDialog
import io.github.proify.lyricon.app.event.SettingChangedEvent
import io.github.proify.lyricon.app.util.AppThemeUtils
import io.github.proify.lyricon.app.util.Utils
import io.github.proify.lyricon.app.util.collectEvent
import io.github.proify.lyricon.app.util.editCommit
import io.github.proify.lyricon.app.util.restartApp
import io.github.proify.lyricon.common.PackageNames
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.proify.lyricon.app.compose.liquid.rememberCombinedBackdrop
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.icon.symbol.HomeButton
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : BaseActivity(), LyriconApp.XposedServiceStateListener {

    private companion object {
        const val PREF_KEY_LAST_VERSION = "last_version"
        private const val TAG = "MainActivity"
        private const val RESTART_DEBOUNCE_MS = 666L
    }

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleVersionUpdate()

        setContent {
            // 根 Scaffold 在页面与悬浮导航栏之上统一承载弹窗。
            AppTheme {
                Scaffold(containerColor = Color.Transparent) {
                    MainContent(
                        model = viewModel,
                        onRestartSystemUI = ::restartSystemUI,
                        onRestartApp = ::restartApp
                    )
                }
            }
        }
        setupEventListeners()

        addXposedServiceStateListener(this)
        viewModel.startConnectTimeout()
    }

    override fun onDestroy() {
        super.onDestroy()
        removeXposedServiceStateListener(this)
    }

    private fun handleVersionUpdate() {
        val sharedPreferences = defaultSharedPreferences
        val savedVersionCode = sharedPreferences.getLong(PREF_KEY_LAST_VERSION, 0)
        if (savedVersionCode <= 0) {
            sharedPreferences.edit {
                putLong(PREF_KEY_LAST_VERSION, BuildConfig.VERSION_CODE.toLong())
            }
        } else if (savedVersionCode < BuildConfig.VERSION_CODE) {
            viewModel.setWaitingForReboot(true)
        }
    }

    override fun onResume() {
        super.onResume()
        requestSafeModeCheck()
    }

    private fun setupEventListeners() {
        collectEvent<SettingChangedEvent>(state = Lifecycle.State.CREATED) {
            recreate()
        }
    }

    private fun requestSafeModeCheck() {
        lifecycleScope.launch {
            try {
                val response = LyriconBridge.with(this@MainActivity)
                    .to(PackageNames.SYSTEM_UI)
                    .key(AppBridgeConstants.REQUEST_CHECK_SAFE_MODE)
                    .await()

                viewModel.updateSafeMode(response.getBoolean("result"))
            } catch (e: Exception) {
                Log.e(TAG, "IPC 调用失败: ${e.message}", e)
            }
        }
    }

    private fun restartSystemUI() {
        if (viewModel.isWaitingForReboot.value) {
            saveCurrentVersionCode()
            lifecycleScope.launch {
                delay(RESTART_DEBOUNCE_MS)
                viewModel.setWaitingForReboot(false)
            }
        }
        val result = Utils.killSystemUI()
        if (result.result == -1) {
            viewModel.showRestartFailedDialog.value = true
        }
    }

    private fun saveCurrentVersionCode() {
        defaultSharedPreferences.editCommit {
            putLong(PREF_KEY_LAST_VERSION, LyriconApp.versionCode)
        }
    }

    override fun onServiceStateChanged(service: XposedService?) {
        viewModel.isModuleActive.value = service != null
    }

    /**
     * 界面状态管理层
     */
    class MainViewModel : ViewModel() {
        private val _safeMode = mutableStateOf(false)
        val showRestartFailedDialog: MutableState<Boolean> = mutableStateOf(false)
        private val _isWaitingForReboot = mutableStateOf(false)

        val safeMode: State<Boolean> get() = _safeMode
        val isWaitingForReboot: State<Boolean> get() = _isWaitingForReboot

        val isModuleActive: MutableState<Boolean> = mutableStateOf(false)
        var isServiceConnecting = mutableStateOf(false)

        private val handler = Handler(Looper.getMainLooper())
        fun startConnectTimeout() {
            isServiceConnecting.value = true
            handler.postDelayed({
                isServiceConnecting.value = false
            }, 2000)
        }

        fun updateSafeMode(isSafe: Boolean) {
            _safeMode.value = isSafe
            LyriconApp.setSafeMode(isSafe)
        }

        fun setWaitingForReboot(waiting: Boolean) {
            _isWaitingForReboot.value = waiting
        }

        val isMonet: Boolean get() = AppThemeUtils.isEnableMonet(LyriconApp.get())
    }

    @Composable
    fun MainContent(
        model: MainViewModel? = null,
        onRestartSystemUI: () -> Unit = {},
        onRestartApp: () -> Unit = {}
    ) {
        val context = LocalContext.current
        val sharedPreferences = remember { context.defaultSharedPreferences }
        var selectedIndex by rememberSaveable("home_config_settings") { mutableIntStateOf(0) }
        var isFloating by remember {
            mutableStateOf(sharedPreferences.getBoolean("enable_floating_nav_bar", true))
        }
        DisposableEffect(sharedPreferences) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
                if (key == "enable_floating_nav_bar") {
                    isFloating = preferences.getBoolean(key, true)
                }
            }
            sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
            onDispose {
                sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }

        val viewModel = model ?: remember { MainViewModel() }
        val homeShortcutCounts = rememberHomeShortcutCounts()
        val useRail = shouldShowNavigationRail()
        val flowingBackground by rememberBooleanPreference(
            sharedPreferences,
            "enable_flowing_background",
            true,
        )
        val floatingBarStyle by rememberIntPreference(
            sharedPreferences,
            BarStylePrefs.KEY_FLOATING_BAR_STYLE,
            BarStylePrefs.STYLE_OS4,
        )
        val sharedBackgroundEnabled = useRail && flowingBackground
        val showFloatingBar = isFloating && !useRail
        val items = listOf(
            MainBottomBarItem(
                stringResource(R.string.tab_home),
                remember { MiuixIcons.Symbol.HomeButton.toImageVector() }
            ),
            MainBottomBarItem(
                stringResource(R.string.tab_config),
                ImageVector.vectorResource(id = R.drawable.ic_palette_swatch_variant)
            ),
            MainBottomBarItem(
                stringResource(R.string.tab_settings),
                ImageVector.vectorResource(id = R.drawable.ic_settings)
            ),
        )
        val bottomBarContent: @Composable () -> Unit = {
            MainBottomBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelected = { selectedIndex = it }
            )
        }

        val restartAnchor = rememberGlassPopupAnchor()
        var showRestartMenu by remember(selectedIndex) { mutableStateOf(false) }
        // 页面录制层供浮动底栏和图标菜单采样。
        val overlayBackdrop = rememberLayerBackdrop()
        val sharedBackgroundBackdrop = rememberLayerBackdrop()
        val pageBottomBar: @Composable () -> Unit = if (useRail || showFloatingBar) ({}) else bottomBarContent

        CompositionLocalProvider(
            LocalFloatingBottomBarEnabled provides showFloatingBar,
            LocalFloatingBottomBarStyle provides floatingBarStyle,
            LocalBottomBarBackdrop provides overlayBackdrop,
            LocalSharedBackgroundEnabled provides sharedBackgroundEnabled,
        ) {
            val mainContent: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            MainNavigationRail(
                                items = items,
                                selectedIndex = selectedIndex,
                                onSelected = { selectedIndex = it },
                                backdrop = if (sharedBackgroundEnabled) sharedBackgroundBackdrop else null,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .layerBackdrop(overlayBackdrop)
                        ) {
                            when (selectedIndex) {
                                0 -> HomeTab(
                                    model = viewModel,
                                    shortcutCounts = homeShortcutCounts,
                                    actions = {
                                        GlassIconButton(
                                            onClick = { showRestartMenu = true },
                                            modifier = Modifier.glassPopupAnchor(
                                                restartAnchor, GlassTopAppBarDefaults.ButtonSize / 2
                                            ),
                                        ) {
                                            RestartIcon(Modifier.glassPopupAnchorContent(restartAnchor))
                                        }
                                    },
                                    bottomBar = pageBottomBar
                                )

                                1 -> ConfigPage(bottomBar = pageBottomBar)
                                2 -> SettingsPage(bottomBar = pageBottomBar)
                            }
                        }
                    }

                    if (showFloatingBar) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            bottomBarContent()
                        }
                    }

                    RestartFailedDialog(showState = viewModel.showRestartFailedDialog)
                    // 与底栏同级，采样页面及流光背景，不把菜单本身录入 backdrop。
                    if (selectedIndex == 0) {
                        GlassIconDropdownMenu(
                            show = showRestartMenu,
                            onDismissRequest = { showRestartMenu = false },
                            anchor = restartAnchor,
                            anchorContent = { RestartIcon() },
                            backdrop = if (sharedBackgroundEnabled) {
                                rememberCombinedBackdrop(sharedBackgroundBackdrop, overlayBackdrop)
                            } else overlayBackdrop,
                            entries = listOf(
                                DropdownEntry(items = listOf(
                                    DropdownItem(text = stringResource(R.string.restart_system_ui), onClick = onRestartSystemUI),
                                    DropdownItem(text = stringResource(R.string.restart_app), onClick = onRestartApp),
                                )),
                            ),
                        )
                    }
                }
            }
            if (sharedBackgroundEnabled) {
                BgEffectBackground(
                    dynamicBackground = true,
                    modifier = Modifier.fillMaxSize(),
                    bgModifier = Modifier.layerBackdrop(sharedBackgroundBackdrop),
                ) { mainContent() }
            } else {
                mainContent()
            }
        }
    }

    @Composable
    private fun RestartFailedDialog(showState: MutableState<Boolean>) {
        GlassDialog(
            backdrop = LocalGlassBackdrop.current,
            title = stringResource(R.string.restart_fail),
            summary = stringResource(R.string.message_app_restart_fail),
            show = showState.value,
            onDismissRequest = { showState.value = false }
        ) {
            GlassDialogButton(
                onClick = { showState.value = false },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.ok)) }
        }
    }

    @Composable
    private fun RestartIcon(modifier: Modifier = Modifier) {
        Icon(
            modifier = modifier.size(24.dp),
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
            contentDescription = stringResource(R.string.action_restart),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }

    @Preview(showBackground = true)
    @Composable
    fun MainContentPreview() {
        MainContent()
    }

}
