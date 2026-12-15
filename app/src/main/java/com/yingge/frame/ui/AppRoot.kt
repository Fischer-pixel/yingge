package com.yingge.frame.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yingge.frame.FrameApp
import com.yingge.frame.ui.agent.AgentScreen
import com.yingge.frame.ui.assets.AssetLibraryScreen
import com.yingge.frame.ui.canvas.CanvasScreen
import com.yingge.frame.ui.components.AppBackground
import com.yingge.frame.ui.home.HomeScreen
import com.yingge.frame.ui.settings.SettingsScreen
import com.yingge.frame.ui.skills.SkillsScreen
import com.yingge.frame.ui.theme.Cyan
import com.yingge.frame.ui.theme.InkElevated
import com.yingge.frame.ui.theme.Stroke
import com.yingge.frame.ui.theme.Surface1
import com.yingge.frame.ui.theme.TextSecondary
import com.yingge.frame.ui.theme.TextTertiary
import com.yingge.frame.ui.theme.Violet
import com.yingge.frame.ui.tools.ToolsScreen
import kotlinx.coroutines.launch

data class NavItem(val route: String, val label: String, val icon: ImageVector)

val navItems = listOf(
    NavItem("home", "首页", Icons.Filled.Home),
    NavItem("canvas", "画布", Icons.Outlined.GridView),
    NavItem("assets", "资产", Icons.Outlined.PermMedia),
    NavItem("agent", "Agent", Icons.Outlined.ChatBubbleOutline),
    NavItem("tools", "工具", Icons.Outlined.AutoAwesome)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as FrameApp
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"
    val showBar = route in setOf("home", "assets", "agent", "tools")
    val imeVisible = WindowInsets.isImeVisible
    // 键盘弹出时底部栏被键盘盖住，不再给内容区预留底部栏高度，否则输入框和键盘之间会空一截
    val showBottomBar = showBar && !imeVisible

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    BottomBar(route = route) { item ->
                        if (item.route == "canvas") {
                            scope.launch {
                                if (app.repo.current.value == null) {
                                    val latest = app.store.listProjects().firstOrNull()
                                    if (latest != null) app.repo.openProject(latest.id)
                                }
                                nav.navigate("canvas")
                            }
                        } else {
                            nav.navigate(item.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = "home",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = padding.calculateBottomPadding())
            ) {
                composable("home") {
                    HomeScreen(
                        onOpenCanvas = { nav.navigate("canvas") },
                        onOpenAgent = { nav.navigate("agent") },
                        onOpenSkills = { nav.navigate("skills") },
                        onOpenSettings = { nav.navigate("settings") }
                    )
                }
                composable("canvas") {
                    CanvasScreen(onBack = { nav.popBackStack() })
                }
                composable("assets") {
                    AssetLibraryScreen(
                        onOpenCanvas = { nav.navigate("canvas") }
                    )
                }
                composable("agent") {
                    AgentScreen(
                        onOpenCanvas = { nav.navigate("canvas") },
                        onOpenSkills = { nav.navigate("skills") }
                    )
                }
                composable("tools") {
                    ToolsScreen(onOpenCanvas = { nav.navigate("canvas") })
                }
                composable("skills") {
                    SkillsScreen(onBack = { nav.popBackStack() })
                }
                composable("settings") {
                    SettingsScreen(onBack = { nav.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun BottomBar(route: String, onSelect: (NavItem) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(InkElevated.copy(alpha = 0.96f))
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Stroke.copy(alpha = 0.6f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            navItems.forEach { item ->
                val selected = item.route == route
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .clickable { onSelect(item) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        item.icon,
                        item.label,
                        modifier = Modifier.size(22.dp),
                        tint = if (selected) Violet else TextTertiary
                    )
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) TextSecondary else TextTertiary
                    )
                    Box(
                        Modifier
                            .padding(top = 3.dp)
                            .size(width = if (selected) 14.dp else 0.dp, height = 2.dp)
                            .background(if (selected) Cyan else Color.Transparent, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
