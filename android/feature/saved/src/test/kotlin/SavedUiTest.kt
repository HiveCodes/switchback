import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.switchback.core.data.testing.InMemoryHikeRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemorySavedTrailsRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.saved.SavedRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SavedUiTest {
    @get:Rule val rule = createComposeRule()

    private val saved = InMemorySavedTrailsRepository(setOf(PreviewTrails.lakeWalk.id))
    private val hikes = InMemoryHikeRepository(listOf(hike("h1", millis(2026, 12, 14), "Ridge day")))
    private var openedHike: String? = null
    private var exploreClicks = 0

    private fun show() = rule.setContent {
        SwitchbackTheme(darkTheme = false) {
            SavedRoute(
                trails = InMemoryTrailRepository(),
                saved = saved,
                hikes = hikes,
                preferences = InMemoryPreferencesRepository(),
                onTrailClick = {},
                onHikeClick = { openedHike = it },
                onExploreClick = { exploreClicks++ },
            )
        }
    }

    @Test
    fun unsavingShowsUndoAndUndoRestoresTheTrail() {
        show()
        rule.onNodeWithText(PreviewTrails.lakeWalk.name).assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Remove from saved").onFirst().performClick()
        rule.waitUntil(5_000) { saved.savedTrailIds.value.isEmpty() }
        rule.onNodeWithText("No saved trails yet").assertIsDisplayed()
        rule.onNodeWithText("Undo").assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { saved.savedTrailIds.value.isNotEmpty() }
        rule.onNodeWithText(PreviewTrails.lakeWalk.name).assertIsDisplayed()
    }

    @Test
    fun historyTabListsHikesAndOpensOne() {
        show()
        rule.onNodeWithTag("tab_History").performClick()
        rule.onNodeWithText("Ridge day").assertIsDisplayed().performClick()
        assertEquals("h1", openedHike)
    }

    @Test
    fun emptySavedTabOffersExplore() {
        val empty = InMemorySavedTrailsRepository()
        rule.setContent {
            SwitchbackTheme(darkTheme = false) {
                SavedRoute(
                    trails = InMemoryTrailRepository(),
                    saved = empty,
                    hikes = hikes,
                    preferences = InMemoryPreferencesRepository(),
                    onTrailClick = {},
                    onHikeClick = {},
                    onExploreClick = { exploreClicks++ },
                )
            }
        }
        rule.onNodeWithText("Explore trails").assertIsDisplayed().performClick()
        assertEquals(1, exploreClicks)
    }
}
