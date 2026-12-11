package com.jingping.adshield.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.screens.AppsScreen
import com.jingping.adshield.ui.screens.HomeScreen
import com.jingping.adshield.ui.screens.LogsScreen
import com.jingping.adshield.ui.screens.RulesScreen
import com.jingping.adshield.ui.screens.SettingsScreen
import com.jingping.adshield.ui.theme.IosTheme
import kotlinx.coroutines.launch

private data class RootTab(val label: String, val icon: IosIconType)

private val rootTabs = listOf(
    RootTab(label = "首页", icon = IosIconType.HOME),
    RootTab(label = "规则", icon = IosIconType.LIST),
    RootTab(label = "应用", icon = IosIconType.APPS),
    RootTab(label = "实时", icon = IosIconType.SPEED),
    RootTab(label = "设置", icon = IosIconType.GEAR)
)

/**
 * 净屏主界面入口。使用本地 tab 状态切换五个页面，不依赖 navigation-compose。
 */
@Composable
fun AdShieldRoot(
    viewModel: AppViewModel,
    onToggleVpn: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    Scaffold(
        containerColor = IosTheme.colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            IosTabBar(selected = selectedTab, onSelect = { selectedTab = it })
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onToggleVpn = onToggleVpn,
                    onOpenAccessibility = onOpenAccessibility,
                    onOpenRules = { selectedTab = 1 },
                    onShowMessage = notify
                )

                1 -> RulesScreen(
                    state = state,
                    viewModel = viewModel,
                    onShowMessage = notify
                )

                2 -> AppsScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenAccessibility = onOpenAccessibility,
                    onShowMessage = notify
                )

                3 -> LogsScreen(
                    state = state,
                    viewModel = viewModel,
                    onShowMessage = notify
                )

                else -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenAccessibility = onOpenAccessibility,
                    onOpenVpnSettings = onOpenVpnSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onShowMessage = notify
                )
            }
        }
    }
}

@Composable
private fun IosTabBar(selected: Int, onSelect: (Int) -> Unit) {
    val colors = IosTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.tabBar)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.separator)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(56.dp)
        ) {
            rootTabs.forEachIndexed { index, tab ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    IosIcon(
                        type = tab.icon,
                        tint = if (active) colors.primary else colors.textSecondary,
                        iconSize = 22.dp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) colors.primary else colors.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
