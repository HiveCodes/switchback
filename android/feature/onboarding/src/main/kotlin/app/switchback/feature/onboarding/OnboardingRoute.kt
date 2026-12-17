package app.switchback.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.switchback.core.data.PreferencesRepository
import kotlinx.coroutines.launch

/** First-run screens. Marks onboarding complete, then calls [onFinished]. */
@Composable
fun OnboardingRoute(
    preferences: PreferencesRepository,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Button(onClick = { scope.launch { preferences.setOnboardingComplete(true); onFinished() } }) {
            Text("Get started")
        }
    }
}
