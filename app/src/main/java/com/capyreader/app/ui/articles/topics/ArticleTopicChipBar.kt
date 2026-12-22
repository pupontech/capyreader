package com.capyreader.app.ui.articles.topics

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.capyreader.app.R
import com.jocmp.capy.Article
import com.jocmp.capy.SavedSearch
import com.jocmp.capy.accounts.reader.topics.ArticleTopicDetails
import com.jocmp.capy.accounts.reader.topics.KeywordHint
import com.jocmp.capy.accounts.reader.topics.TopicInfo
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

val LocalArticleTopicsHost = compositionLocalOf<ArticleTopicsHostState?> { null }

@Stable
class ArticleTopicsHostState(
    val repository: ArticleTopicsRepository,
    val savedSearches: List<SavedSearch>,
    val currentLabelIDs: List<String>,
    val labelPrefix: String,
    val apiAvailable: Boolean?,
    val details: ArticleTopicDetails?,
    val isSubmitting: Boolean,
    val isSheetOpen: Boolean,
    val onOpenSheet: () -> Unit,
    val onCloseSheet: () -> Unit,
    val onQuickConfirm: () -> Unit,
    val onSubmitFeedback: (
        targetTopics: List<String>,
        note: String,
        keywordHint: KeywordHint?,
        onDone: (Result<Unit>) -> Unit,
    ) -> Unit,
) {
    val currentTopicNames: List<String>
        get() {
            val fromLocal = currentLabelIDs.mapNotNull { id ->
                savedSearches.firstOrNull { it.id == id }?.name
            }.mapNotNull { ArticleTopicsRepository.stripTopicPrefix(it, labelPrefix) }

            return details?.currentTopics ?: fromLocal
        }

    fun isPredicted(topic: String): Boolean {
        val predicted = details?.decision?.predicted.orEmpty()

        return predicted.isEmpty() || predicted.any { it.equals(topic, ignoreCase = true) }
    }

    val availableTopics: List<TopicInfo>
        get() {
            val fromDetails = details?.availableTopics.orEmpty()
            if (fromDetails.isNotEmpty()) return fromDetails
            val fromStatus = repository.status.value?.topics.orEmpty()
            if (fromStatus.isNotEmpty()) return fromStatus
            return repository.extractTopicsFromSavedSearches(savedSearches)
        }
}

@Composable
fun rememberArticleTopicsHostState(
    articleID: String?,
    savedSearches: List<SavedSearch>,
    currentArticleLabelIDs: List<String>,
    repository: ArticleTopicsRepository = koinInject(),
): ArticleTopicsHostState? {
    if (!repository.isFreshRSS || articleID == null) {
        return null
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val labelPrefix by repository.labelPrefix.collectAsState()
    val apiAvailable by repository.apiAvailable.collectAsState()
    val status by repository.status.collectAsState()
    var details by remember(articleID) { mutableStateOf<ArticleTopicDetails?>(null) }
    var isSheetOpen by remember(articleID) { mutableStateOf(false) }
    var isSubmitting by remember(articleID) { mutableStateOf(false) }

    LaunchedEffect(articleID, repository) { repository.ensureStatusLoaded() }
    LaunchedEffect(articleID, status) {
        if (status?.enabled == true) {
            val topicsBeforeFetch = repository.localTopics(articleID).first()

            repository.fetchArticleDetails(articleID).onSuccess { details = it }
            repository.localTopics(articleID)
                .dropWhile { hasSameTopics(it, topicsBeforeFetch) }
                .collect { details = details?.withLocalTopics(it) }
        }
    }

    val localTopics = currentArticleLabelIDs.mapNotNull { id ->
        savedSearches.firstOrNull { it.id == id }?.name
    }.mapNotNull { ArticleTopicsRepository.stripTopicPrefix(it, labelPrefix) }
    if (status?.enabled == false || (status == null && savedSearches.none { ArticleTopicsRepository.isTopicLabel(it.name, labelPrefix) })) {
        return null
    }
    val current = details?.currentTopics ?: localTopics
    val canCapture = details != null && status?.learningCaptureEnabled == true

    val hostState = remember(
        articleID,
        savedSearches,
        currentArticleLabelIDs,
        labelPrefix,
        apiAvailable,
        canCapture,
        details,
        isSubmitting,
        isSheetOpen,
    ) {
        ArticleTopicsHostState(
            repository = repository,
            savedSearches = savedSearches,
            currentLabelIDs = currentArticleLabelIDs,
            labelPrefix = labelPrefix,
            apiAvailable = if (canCapture) true else if (apiAvailable == false) false else null,
            details = details,
            isSubmitting = isSubmitting,
            isSheetOpen = isSheetOpen,
            onOpenSheet = { isSheetOpen = true },
            onCloseSheet = { isSheetOpen = false },
            onQuickConfirm = {
                if (isSubmitting) return@ArticleTopicsHostState
                val topics = current
                if (topics.isEmpty()) {
                    isSheetOpen = true
                    return@ArticleTopicsHostState
                }
                isSubmitting = true
                scope.launch {
                    repository.confirmTopic(
                        articleID = articleID,
                        currentTopics = topics,
                        allSavedSearches = savedSearches,
                        note = details?.feedback?.userNote.orEmpty(),
                    ).onSuccess { response ->
                        details = details?.copy(
                            currentTopics = response.currentTopics,
                            feedback = response.feedback,
                        )
                    }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                    isSubmitting = false
                }
            },
            onSubmitFeedback = { targetTopics, note, keywordHint, onDone ->
                if (isSubmitting) return@ArticleTopicsHostState
                isSubmitting = true
                scope.launch {
                    val result = if (canCapture && targetTopics.toSet() == current.toSet() && targetTopics.isNotEmpty()) {
                        repository.confirmTopic(
                            articleID = articleID,
                            currentTopics = targetTopics,
                            allSavedSearches = savedSearches,
                            note = note,
                            keywordHint = keywordHint,
                        ).onSuccess { response ->
                            details = details?.copy(
                                currentTopics = response.currentTopics,
                                feedback = response.feedback,
                            )
                        }.map { Unit }
                    } else {
                        repository.reclassifyTopic(
                            articleID = articleID,
                            targetTopics = targetTopics,
                            allSavedSearches = savedSearches,
                            note = note,
                            keywordHint = keywordHint,
                        ).onSuccess { response ->
                            if (response != null) {
                                details = details?.copy(
                                    currentTopics = response.currentTopics,
                                    feedback = response.feedback,
                                )
                            }
                        }.map { Unit }
                    }
                    isSubmitting = false
                    onDone(result)
                }
            },
        )
    }

    if (hostState.isSheetOpen) {
        TopicFeedbackSheet(
            hostState = hostState,
            onDismissRequest = hostState.onCloseSheet,
        )
    }

    return hostState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleTopicChipBar(
    @Suppress("UNUSED_PARAMETER") article: Article,
    modifier: Modifier = Modifier,
) {
    val hostState = LocalArticleTopicsHost.current ?: return
    val currentTopics = hostState.currentTopicNames
    val methodLabel = formatSortMethod(hostState.details?.decision?.method)
    val isConfirmed = hostState.details?.feedback?.kind == "confirmed_explicit"
    val isCorrected = hostState.details?.feedback?.kind in listOf("reclassified", "added", "removed")

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.padding(top = 8.dp),
    ) {
        if (currentTopics.isEmpty()) {
            AssistChip(
                onClick = hostState.onOpenSheet,
                label = { Text(stringResource(R.string.article_topics_assign_topic)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        } else {
            currentTopics.forEach { topic ->
                val chipLabel = if (methodLabel != null && !isCorrected && hostState.isPredicted(topic)) {
                    "$topic · $methodLabel"
                } else {
                    topic
                }
                AssistChip(
                    onClick = hostState.onOpenSheet,
                    label = { Text(chipLabel) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isConfirmed || isCorrected) {
                                Icons.Rounded.Check
                            } else {
                                Icons.Rounded.AutoAwesome
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }

            if (hostState.apiAvailable == true && !isCorrected) {
                val enabled = !hostState.isSubmitting && !isConfirmed
                SuggestionChip(
                    onClick = hostState.onQuickConfirm,
                    enabled = enabled,
                    modifier = Modifier.consumeTapsIf(!enabled),
                    label = {
                        Text(
                            stringResource(
                                if (isConfirmed) R.string.article_topics_confirmed else R.string.article_topics_confirm
                            )
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = if (isConfirmed) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = if (isConfirmed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }

            AssistChip(
                onClick = hostState.onOpenSheet,
                label = { Text(stringResource(R.string.article_topics_fix_or_improve)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(),
            )
        }
    }
}

private fun Modifier.consumeTapsIf(condition: Boolean): Modifier {
    if (!condition) {
        return this
    }

    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                if (change.isConsumed) {
                    break
                }

                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    break
                }

                if (change.changedToUp()) {
                    change.consume()
                    break
                }
            }
        }
    }
}

internal fun formatSortMethod(method: String?): String? {
    return when (method?.lowercase()) {
        "keywords" -> "Keywords"
        "local_model" -> "Local"
        "hybrid" -> "Hybrid AI"
        "llm" -> "AI"
        else -> null
    }
}
