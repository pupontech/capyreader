package com.capyreader.app.ui.articles.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.capyreader.app.preferences.AppPreferences
import com.capyreader.app.ui.articles.reader.PageDirection
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageTurnGesturesTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val appPreferences = AppPreferences(
        InstrumentationRegistry.getInstrumentation().targetContext
    )

    private var previousEnablePagingTapGesture: Boolean = false
    private var previousShowTapZoneHint: Boolean = true
    private var enablePagingTapGestureWasSet: Boolean = false
    private var showTapZoneHintWasSet: Boolean = false

    @Before
    fun setUp() {
        val enablePagingTapGesture = appPreferences.readerOptions.enablePagingTapGesture
        val showTapZoneHint = appPreferences.readerOptions.showTapZoneHint
        enablePagingTapGestureWasSet = enablePagingTapGesture.isSet()
        showTapZoneHintWasSet = showTapZoneHint.isSet()
        previousEnablePagingTapGesture = enablePagingTapGesture.get()
        previousShowTapZoneHint = showTapZoneHint.get()
    }

    @After
    fun tearDown() {
        if (enablePagingTapGestureWasSet) {
            appPreferences.readerOptions.enablePagingTapGesture.set(previousEnablePagingTapGesture)
        } else {
            appPreferences.readerOptions.enablePagingTapGesture.delete()
        }
        if (showTapZoneHintWasSet) {
            appPreferences.readerOptions.showTapZoneHint.set(previousShowTapZoneHint)
        } else {
            appPreferences.readerOptions.showTapZoneHint.delete()
        }
    }

    @Test
    fun edgeButtonClickDoesNotTurnThePage() {
        enableTapPaging()
        var clicks = 0
        var centerTaps = 0
        val turns = CopyOnWriteArrayList<PageDirection>()

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = { centerTaps++ },
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .fillMaxWidth(0.25f)
                            .testTag("edge-button")
                            .clickable { clicks++ }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("edge-button").performTouchInput { click(center) }
        composeTestRule.waitForIdle()

        assertEquals(1, clicks)
        assertEquals(emptyList<PageDirection>(), turns)
        assertEquals(0, centerTaps)
    }

    @Test
    fun plainEdgeTapTurnsThePage() {
        enableTapPaging()
        val turns = CopyOnWriteArrayList<PageDirection>()

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = {},
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Box(Modifier.fillMaxSize())
            }
        }

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height / 2f))
        }
        composeTestRule.waitUntil(timeoutMillis = 2_000) { turns.isNotEmpty() }

        assertEquals(listOf(PageDirection.FORWARD), turns)
    }

    @Test
    fun edgeTapStillTurnsThePageAfterHandledCenterTap() {
        enableTapPaging()
        var clicks = 0
        var centerTaps = 0
        val turns = CopyOnWriteArrayList<PageDirection>()

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = { centerTaps++ },
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(96.dp)
                            .testTag("center-button")
                            .clickable { clicks++ }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("center-button").performTouchInput { click(center) }
        composeTestRule.waitForIdle()

        assertEquals(1, clicks)
        assertEquals(0, centerTaps)
        assertEquals(emptyList<PageDirection>(), turns)

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height * 0.25f))
        }
        composeTestRule.waitUntil(timeoutMillis = 2_000) { turns.isNotEmpty() }

        assertEquals(listOf(PageDirection.FORWARD), turns)
    }

    @Test
    fun dismissingTapZoneHintDoesNotTurnThePage() {
        enableTapPaging(showHint = true)
        var centerTaps = 0
        val turns = CopyOnWriteArrayList<PageDirection>()

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = { centerTaps++ },
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Box(Modifier.fillMaxSize())
            }
        }

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height / 2f))
        }
        composeTestRule.waitForIdle()

        assertFalse(appPreferences.readerOptions.showTapZoneHint.get())
        assertEquals(emptyList<PageDirection>(), turns)
        assertEquals(0, centerTaps)

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height / 2f))
        }
        composeTestRule.waitUntil(timeoutMillis = 2_000) { turns.isNotEmpty() }
        assertEquals(listOf(PageDirection.FORWARD), turns.toList())
    }

    @Test
    fun childConsumingDownDoesNotTurnPageAndNextPlainTapStillWorks() {
        enableTapPaging()
        val turns = CopyOnWriteArrayList<PageDirection>()
        var consumeNextDown = true

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = {},
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (consumeNextDown) {
                                    down.consume()
                                    consumeNextDown = false
                                }
                            }
                        }
                )
            }
        }

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height / 2f))
        }
        composeTestRule.waitForIdle()
        assertEquals(emptyList<PageDirection>(), turns.toList())

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height / 2f))
        }
        composeTestRule.waitUntil(timeoutMillis = 2_000) { turns.isNotEmpty() }
        assertEquals(listOf(PageDirection.FORWARD), turns.toList())
    }

    @Test
    fun linkInsideSelectionContainerWinsOverEdgePaging() {
        enableTapPaging()
        val turns = CopyOnWriteArrayList<PageDirection>()
        var linkClicks = 0
        val linkedText = buildAnnotatedString {
            pushLink(
                LinkAnnotation.Clickable(
                    tag = "reader-link",
                    linkInteractionListener = { linkClicks++ },
                )
            )
            append("Open link")
            pop()
        }

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = rememberScrollState(),
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = {},
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                SelectionContainer {
                    Box(Modifier.fillMaxSize()) {
                        Text(
                            text = linkedText,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .testTag("reader-link"),
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("reader-link").performTouchInput { click(center) }
        composeTestRule.waitForIdle()
        assertEquals(1, linkClicks)
        assertEquals(emptyList<PageDirection>(), turns.toList())

        composeTestRule.onRoot().performTouchInput {
            click(Offset(width * 0.9f, height * 0.25f))
        }
        composeTestRule.waitUntil(timeoutMillis = 2_000) { turns.isNotEmpty() }
        assertEquals(listOf(PageDirection.FORWARD), turns.toList())
    }

    @Test
    fun verticalScrollDragDoesNotTurnPage() {
        enableTapPaging()
        val turns = CopyOnWriteArrayList<PageDirection>()
        val scrollState = ScrollState(0)

        composeTestRule.setContent {
            PageTurnGestures(
                scrollState = scrollState,
                pinToolbars = false,
                toolbarAtTop = false,
                showToolbars = true,
                onHideToolbars = {},
                onToggleToolbars = {},
                onTurnPastArticle = { turns.add(it) },
                appPreferences = appPreferences,
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
                    repeat(8) {
                        Box(Modifier.fillMaxWidth().height(200.dp))
                    }
                }
            }
        }

        composeTestRule.onRoot().performTouchInput {
            swipe(
                start = Offset(width * 0.9f, height * 0.8f),
                end = Offset(width * 0.9f, height * 0.3f),
            )
        }
        composeTestRule.waitForIdle()

        assertEquals(emptyList<PageDirection>(), turns.toList())
        assertTrue(scrollState.value > 0)
    }

    private fun enableTapPaging(showHint: Boolean = false) {
        appPreferences.readerOptions.enablePagingTapGesture.set(true)
        appPreferences.readerOptions.showTapZoneHint.set(showHint)
    }
}
