package app.switchback.feature.onboarding

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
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
    val pager = rememberPagerState { OnboardingPages.size }
    fun finish() {
        scope.launch {
            preferences.setOnboardingComplete(true)
            onFinished()
        }
    }
    // Whatever the user answers, they are done: the app works without location.
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { finish() }

    BackHandler(enabled = pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    OnboardingScreen(
        pagerState = pager,
        onSkip = ::finish,
        onNext = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
        onAllowLocation = {
            permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        },
        onNotNow = ::finish,
        modifier = modifier,
    )
}
