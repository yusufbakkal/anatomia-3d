package com.anatomi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anatomi.app.ui.MainViewModel
import com.anatomi.app.ui.atlas.AtlasScreen
import com.anatomi.app.ui.atlas.StudioViewMode
import com.anatomi.app.ui.detail.StructureDetailScreen
import com.anatomi.app.ui.theme.AnatomiTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()

            AnatomiTheme(darkTheme = prefs.darkTheme) {
                AnatomiRootApp()
            }
        }
    }
}

@Composable
private fun AnatomiRootApp() {
    val navController = rememberNavController()
    val pendingFocus = remember { mutableStateOf<Pair<String, String>?>(null) }
    val requestedViewMode = remember { mutableStateOf<StudioViewMode?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun openStudioMode(mode: StudioViewMode) {
        scope.launch { drawerState.close() }
        requestedViewMode.value = mode
        if (navController.currentDestination?.route != "atlas") {
            navController.popBackStack("atlas", inclusive = false)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF13171B),
                drawerContentColor = Color.White,
                modifier = Modifier.width(250.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(vertical = 18.dp, horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2DD4BF).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ViewInAr,
                                contentDescription = null,
                                tint = Color(0xFF2DD4BF),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "Anatomia 3D",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                "Atlas of Anatomy",
                                color = Color(0xFF8C9BA8),
                                fontSize = 11.sp
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = Color.White.copy(alpha = 0.08f)
                    )

                    DrawerMenuItem(Icons.Default.ViewInAr, "3B Model") {
                        openStudioMode(StudioViewMode.VIEWER_3D)
                    }
                    DrawerMenuItem(Icons.Default.GridView, "Anatomi Atlası") {
                        openStudioMode(StudioViewMode.BROWSER)
                    }
                    DrawerMenuItem(Icons.Default.Animation, "Animasyonlar") {
                        openStudioMode(StudioViewMode.ANIMATIONS)
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF14181C))
        ) {
            NavHost(
                navController = navController,
                startDestination = "atlas",
                modifier = Modifier.fillMaxSize()
            ) {
                composable("atlas") {
                    AtlasScreen(
                        onOpenDetail = { id -> navController.navigate("detail/$id") },
                        onOpenMenuDrawer = { scope.launch { drawerState.open() } },
                        requestedViewMode = requestedViewMode.value,
                        onConsumeViewMode = { requestedViewMode.value = null },
                        focusSystemId = pendingFocus.value?.first,
                        focusQuery = pendingFocus.value?.second,
                        onConsumeFocus = { pendingFocus.value = null }
                    )
                }
                composable(
                    route = "detail/{structureId}",
                    arguments = listOf(navArgument("structureId") { type = NavType.StringType })
                ) {
                    StructureDetailScreen(
                        onBack = { navController.popBackStack() },
                        onOpenRelated = { id -> navController.navigate("detail/$id") },
                        onViewIn3D = { sysId, latin ->
                            pendingFocus.value = sysId to latin
                            navController.popBackStack("atlas", inclusive = false)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = Color(0xFFB8C5D0),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            color = Color(0xFFE5EDF3),
            fontSize = 14.sp
        )
    }
}
