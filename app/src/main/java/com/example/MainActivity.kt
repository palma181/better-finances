package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FinanceRepository
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.FinanceAppShell
import com.example.ui.FinanceViewModel
import com.example.ui.theme.MisGastosTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by ThemePreferences.themeModeFlow(this).collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM,
            )
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT,
                    ) { isDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF),
                        AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B),
                    ) { isDarkTheme },
                )
                onDispose {}
            }

            val selectThemeMode: (ThemeMode) -> Unit = { mode ->
                scope.launch { ThemePreferences.setThemeMode(this@MainActivity, mode) }
            }
            val toggleTheme: () -> Unit = {
                val next = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                selectThemeMode(next)
            }

            MisGastosTheme(darkTheme = isDarkTheme) {
                AppContent(
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onSelectThemeMode = selectThemeMode,
                    onToggleTheme = toggleTheme,
                )
            }
        }
    }
}

@Composable
fun AppContent(
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
) {
    val viewModel: FinanceViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                FinanceViewModel(repository = FinanceRepository(app))
            }
        },
    )

    FinanceAppShell(
        viewModel = viewModel,
        themeMode = themeMode,
        isDarkTheme = isDarkTheme,
        onSelectThemeMode = onSelectThemeMode,
        onToggleTheme = onToggleTheme,
    )
}
