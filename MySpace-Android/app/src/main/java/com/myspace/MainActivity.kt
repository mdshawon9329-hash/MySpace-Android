package com.myspace

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MySpaceTheme { MySpaceApp() } }
    }
}

@Composable
fun MySpaceTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF8B85FF))
    else lightColorScheme(primary = Color(0xFF4F46E5), background = Color(0xFFFAFAFB), surface = Color(0xFFFAFAFB))
    MaterialTheme(colorScheme = scheme, content = content)
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun MySpaceApp(vm: AppVm = viewModel()) {
    val nav = rememberNavController()
    val tabs = listOf(
        Tab("notes", "Notes", Icons.Default.Edit),
        Tab("cash", "Cash Flow", Icons.Default.ShoppingCart),
        Tab("progress", "Progress", Icons.Default.CheckCircle),
        Tab("settings", "Settings", Icons.Default.Settings)
    )
    val current = nav.currentBackStackEntryAsState().value?.destination?.route
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEach { t ->
                NavigationBarItem(
                    selected = current == t.route,
                    onClick = {
                        nav.navigate(t.route) {
                            popUpTo("notes") { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    },
                    icon = { Icon(t.icon, t.label) }, label = { Text(t.label) }
                )
            }
        }
    }) { pad ->
        NavHost(nav, startDestination = "notes", modifier = Modifier.padding(pad)) {
            composable("notes") { NotesHome(vm) }
            composable("cash") { CashScreen(vm) }
            composable("progress") { ProgressScreen(vm) }
            composable("settings") { SettingsScreen() }
        }
    }
}
