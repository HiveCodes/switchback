package app.switchback

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val data = (application as SwitchbackApplication).data
        val prefs = MutableStateFlow<UserPreferences?>(null)
        lifecycleScope.launch { data.preferences.preferences.onEach { prefs.value = it }.collect() }

        installSplashScreen().setKeepOnScreenCondition { prefs.value == null }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val p by prefs.collectAsStateWithLifecycle()
            val current = p ?: return@setContent
            val dark = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SwitchbackTheme(darkTheme = dark) {
                SwitchbackApp(data = data, showOnboarding = !current.onboardingComplete)
            }
        }
    }
}
