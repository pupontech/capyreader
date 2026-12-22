package com.capyreader.app.ui.articles.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.capyreader.app.R
import com.capyreader.app.ui.articles.ArticleList
import com.capyreader.app.ui.articles.ScrollToSelectedArticleEffect
import com.capyreader.app.ui.articles.listPaneInsets
import com.capyreader.app.ui.components.ArticleSearch
import com.capyreader.app.ui.components.SearchTextField
import com.jocmp.capy.Article
import com.jocmp.capy.Feed
import com.jocmp.capy.MarkRead

/**
 * Full-surface search overlay. It owns its own results pager so the list (and therefore the
 * reader's neighbor query) underneath keeps the base filter untouched. Shown while
 * [ArticleSearch.isActive]; search stays active when a result is selected so two-pane
 * layouts keep the results visible next to the reader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchView(
    search: ArticleSearch,
    results: LazyPagingItems<Article>,
    feeds: List<Feed>,
    feedMode: Boolean,
    setFeedMode: (Boolean) -> Unit,
    onSelectFeed: (Feed) -> Unit,
    listState: LazyListState,
    selectedArticleID: String?,
    dimReadArticles: Boolean,
    enableMarkReadOnScroll: Boolean,
    onMarkAllRead: (range: MarkRead) -> Unit,
    onSelect: (article: Article) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val (feedQuery, setFeedQuery) = rememberSaveable { mutableStateOf("") }
    val query = if (feedMode) feedQuery else search.query.orEmpty()
    val updateQuery = if (feedMode) setFeedQuery else search.update

    if (!feedMode) {
        ScrollToSelectedArticleEffect(
            selectedArticleKey = selectedArticleID,
            articles = results,
            listState = listState,
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            // Eat taps that land on gaps so they can't fall through to the list beneath the overlay.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Scaffold(
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets.listPaneInsets(),
            topBar = {
                TopAppBar(
                    windowInsets = TopAppBarDefaults.windowInsets.listPaneInsets(),
                    navigationIcon = {
                        IconButton(onClick = search.clear) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.feed_list_top_bar_close_search)
                            )
                        }
                    },
                    title = {
                        SearchTextField(
                            placeholder = { Text(stringResource(R.string.search_bar_placeholder)) },
                            value = query,
                            onValueChange = updateQuery,
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { updateQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .fillMaxWidth()
                                .height(48.dp)
                                .focusRequester(focusRequester),
                        )
                    },
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                FilterChip(
                    selected = feedMode,
                    onClick = {
                        if (feedMode) search.update(query) else setFeedQuery(query)
                        setFeedMode(!feedMode)
                    },
                    label = { Text(stringResource(R.string.search_feed_names)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                if (feedMode) {
                    FeedResults(feeds, query, onSelectFeed)
                } else if (query.isNotBlank() && results.itemCount == 0) {
                    Text(
                        text = stringResource(R.string.search_no_results),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 32.dp)
                    )
                } else {
                    ArticleList(
                        articles = results,
                        selectedArticleKey = selectedArticleID,
                        listState = listState,
                        enableMarkReadOnScroll = enableMarkReadOnScroll,
                        dimReadArticles = dimReadArticles,
                        onMarkAllRead = onMarkAllRead,
                        onSelect = onSelect,
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (query.isBlank()) {
            focusRequester.requestFocus()
        }
    }
}

@Composable
private fun FeedResults(feeds: List<Feed>, query: String, onSelect: (Feed) -> Unit) {
    val matches = remember(feeds, query) {
        val term = query.trim()
        feeds.filter { it.title.contains(term, ignoreCase = true) }
            .distinctBy { it.id }
            .sortedBy { it.title.lowercase() }
    }
    val state = rememberLazyListState()
    LaunchedEffect(query) { state.scrollToItem(0) }

    LazyColumn(
        state = state,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (matches.isEmpty()) {
            item { Text(stringResource(R.string.search_no_results), Modifier.padding(top = 32.dp)) }
        }
        items(matches, key = { it.id }) { feed ->
            ListItem(
                supportingContent = { Text(feed.siteURL.ifBlank { feed.feedURL }) },
                modifier = Modifier.clickable { onSelect(feed) },
            ) { Text(feed.title) }
        }
    }
}
