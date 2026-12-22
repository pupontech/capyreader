package com.capyreader.app.ui.articles.topics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.capyreader.app.R
import com.capyreader.app.common.FeedGroup
import com.capyreader.app.ui.articles.CountBadge
import com.capyreader.app.ui.articles.ListTitle
import com.capyreader.app.ui.articles.SavedSearchRow
import com.capyreader.app.ui.articles.feeds.DrawerItem
import com.capyreader.app.ui.articles.feeds.FeedGroupList
import com.capyreader.app.ui.articles.list.SavedSearchActionMenu
import com.capyreader.app.ui.savedSearchNavTitle
import com.jocmp.capy.ArticleFilter
import com.jocmp.capy.SavedSearch
import com.jocmp.capy.accounts.Source
import org.koin.compose.koinInject

/**
 * Splits FreshRSS user labels into a dedicated Topics section (stripping the configured
 * `Topic: ` prefix) and regular Labels, while leaving non-FreshRSS sources unchanged.
 */
@Composable
fun TopicsAndLabelsSections(
    source: Source,
    filter: ArticleFilter,
    savedSearches: List<SavedSearch>,
    onSelectSavedSearch: (search: SavedSearch) -> Unit,
) {
    if (savedSearches.isEmpty()) {
        return
    }

    if (source != Source.FRESHRSS) {
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        FeedGroupList(
            type = FeedGroup.SAVED_SEARCHES,
            title = stringResource(source.savedSearchNavTitle),
        ) {
            savedSearches.forEach {
                SavedSearchRow(
                    onSelect = onSelectSavedSearch,
                    selected = filter.isSavedSearchSelected(it),
                    savedSearch = it,
                )
            }
        }
        return
    }

    val repository: ArticleTopicsRepository = koinInject()
    val prefix by repository.labelPrefix.collectAsState()

    LaunchedEffect(repository) {
        repository.ensureStatusLoaded()
    }

    val (topicSearches, regularLabels) = remember(savedSearches, prefix) {
        savedSearches.partition { ArticleTopicsRepository.isTopicLabel(it.name, prefix) }
    }

    if (topicSearches.isNotEmpty()) {
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        FeedGroupList(
            type = FeedGroup.TOPICS,
            title = stringResource(R.string.nav_headline_topics),
        ) {
            topicSearches.forEach { topicSearch ->
                val displayName = remember(topicSearch.name, prefix) {
                    ArticleTopicsRepository.stripTopicPrefix(topicSearch.name, prefix) ?: topicSearch.name
                }
                TopicRow(
                    displayName = displayName,
                    savedSearch = topicSearch,
                    selected = filter.isSavedSearchSelected(topicSearch),
                    onSelect = onSelectSavedSearch,
                )
            }
        }
    }

    if (regularLabels.isNotEmpty()) {
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        FeedGroupList(
            type = FeedGroup.SAVED_SEARCHES,
            title = stringResource(source.savedSearchNavTitle),
        ) {
            regularLabels.forEach {
                SavedSearchRow(
                    onSelect = onSelectSavedSearch,
                    selected = filter.isSavedSearchSelected(it),
                    savedSearch = it,
                )
            }
        }
    }
}

@Composable
private fun TopicRow(
    displayName: String,
    savedSearch: SavedSearch,
    selected: Boolean,
    onSelect: (savedSearch: SavedSearch) -> Unit,
) {
    val (showMenu, setShowMenu) = remember { mutableStateOf(false) }

    Box {
        DrawerItem(
            label = { ListTitle(displayName) },
            badge = {
                CountBadge(count = savedSearch.count, showBadge = savedSearch.showUnreadBadge)
            },
            selected = selected,
            onClick = { onSelect(savedSearch) },
            onLongClick = { setShowMenu(true) },
        )

        SavedSearchActionMenu(
            expanded = showMenu,
            savedSearch = savedSearch,
            onDismissMenuRequest = { setShowMenu(false) },
        )
    }
}
