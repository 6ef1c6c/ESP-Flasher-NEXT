package com.espflashernext.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EspFlasherScreen(viewModel: FlashViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    BackHandler(enabled = state.selectedTab != AppTab.FLASH) {
        viewModel.selectTab(AppTab.FLASH)
    }

    EspFlasherTheme(themeMode = state.themeMode) {
        CompositionLocalProvider(LocalGlassEffects provides state.glassEffects) {
            val view = LocalView.current
            val darkTheme = LocalIsDarkTheme.current
            SideEffect {
                val window = findActivity(view.context)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            val keepScreenOn = state.isFlashing && state.keepScreenOn
            DisposableEffect(keepScreenOn) {
                val window = findActivity(view.context)?.window
                if (keepScreenOn) {
                    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    if (keepScreenOn) {
                        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

            val firmwarePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments(),
            ) { uris ->
                viewModel.addFirmware(uris)
            }

            Box(modifier = Modifier.fillMaxSize()) {
                LiquidBackground(modifier = Modifier.fillMaxSize())

                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        AppHeader(
                            tab = state.selectedTab,
                            monitorHasData = state.monitor.text.isNotEmpty() || state.monitor.receivedBytes > 0,
                            onRefresh = viewModel::refreshDevices,
                            onClearMonitor = viewModel::clearMonitorText,
                        )
                    },
                ) { innerPadding ->
                    when (state.selectedTab) {
                        AppTab.FLASH -> FlashTabContent(
                            state = state,
                            viewModel = viewModel,
                            innerPadding = innerPadding,
                            onAddFirmware = { firmwarePicker.launch(arrayOf("*/*")) },
                        )

                        AppTab.MONITOR -> SerialTabContent(state, viewModel, innerPadding)
                        AppTab.SETTINGS -> SettingsTabContent(state, viewModel, innerPadding)
                        AppTab.ABOUT -> AboutTabContent(innerPadding)
                    }
                }

                if (!imeVisible) {
                    GlassBottomBar(
                        selectedTab = state.selectedTab,
                        onSelect = viewModel::selectTab,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    if (state.selectedTab == AppTab.FLASH && state.error != null) {
                        ErrorNotice(
                            error = state.error.orEmpty(),
                            onDismiss = viewModel::clearError,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppHeader(
    tab: AppTab,
    monitorHasData: Boolean,
    onRefresh: () -> Unit,
    onClearMonitor: () -> Unit,
) {
    val title = when (tab) {
        AppTab.FLASH -> "ESP Flasher NEXT"
        AppTab.MONITOR -> "串口助手"
        AppTab.SETTINGS -> "设置"
        AppTab.ABOUT -> "关于"
    }
    val subtitle = when (tab) {
        AppTab.FLASH -> "USB OTG · 免 root · ESP32 / ESP8266"
        AppTab.MONITOR -> "实时收发 · 调试日志"
        AppTab.SETTINGS -> "刷写、串口与界面偏好"
        AppTab.ABOUT -> "版本、开源许可与反馈"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = if (tab == AppTab.FLASH) 25.sp else 28.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
        when (tab) {
            AppTab.FLASH -> GlassIconButton(
                icon = AppIcon.REFRESH,
                onClick = onRefresh,
            )

            AppTab.MONITOR -> GlassIconButton(
                icon = AppIcon.TRASH,
                onClick = onClearMonitor,
                enabled = monitorHasData,
            )

            else -> Unit
        }
    }
}

private fun findActivity(context: Context): Activity? {
    var current: Context? = context
    while (current != null) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}
