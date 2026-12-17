package app.switchback.feature.discover

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.preview.PreviewTrails
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DiscoverUiTest {
    @get:Rule val compose = createComposeRule()

    private val saved = Fixtures.saved()
    private var opened: String? = null

    private fun launch() {
        compose.setContent {
            SwitchbackTheme {
                DiscoverRoute(
                    trails = Fixtures.repo(),
                    saved = saved,
                    preferences = Fixtures.prefs(),
                    onTrailClick = { opened = it },
                    onOpenSettings = {},
                )
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Filters").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun homeOffersToEnableLocationAndShowsCuratedSections() {
        launch()
        compose.onNodeWithTag("location-card").assertExists()
        compose.onNodeWithText("Short & sweet").assertExists()
    }

    @Test fun applyingAFilterNarrowsTheResults() {
        launch()
        compose.onNodeWithContentDescription("Filters").performClick()
        val hardChip = hasText("Hard") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
        compose.waitUntil(5_000) { compose.onAllNodes(hardChip).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hardChip).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Filters").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Show 2 trails").assertExists()
        compose.onNodeWithTag("show-results").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("result-count").assertTextEquals("2 trails")
        compose.onNodeWithText("Granite Notch Summit").assertExists()
        compose.onNodeWithText("Mirror Lake Shore").assertDoesNotExist()
    }

    @Test fun typingSearchesAfterAPause() {
        launch()
        compose.onNode(hasSetTextAction()).performTextInput("lake")
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Save trail").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("result-count").assertTextEquals("1 trail")
    }

    @Test fun noMatchesShowsTheEmptyState() {
        launch()
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("No trails match").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun savingATrailFromTheHomeCarouselUpdatesTheRepository() {
        launch()
        compose.onAllNodesWithContentDescription("Save trail")[0].performClick()
        compose.waitUntil(5_000) { saved.savedTrailIds.value.isNotEmpty() }
        compose.waitForIdle()
        // The same trail may appear in several carousels, so at least one now offers "Remove".
        assert(compose.onAllNodesWithContentDescription("Remove from saved").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun tappingACardOpensTheTrail() {
        launch()
        compose.onAllNodesWithText(PreviewTrails.lakeWalk.name)[0].performClick()
        assertEquals(PreviewTrails.lakeWalk.id, opened)
    }
}
