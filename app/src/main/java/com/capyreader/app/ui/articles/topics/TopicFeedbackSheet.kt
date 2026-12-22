package com.capyreader.app.ui.articles.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.capyreader.app.R
import com.jocmp.capy.accounts.reader.topics.KeywordHint
import com.jocmp.capy.accounts.reader.topics.TopicDecision

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TopicFeedbackSheet(
    hostState: ArticleTopicsHostState,
    onDismissRequest: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialTopics = hostState.currentTopicNames
    val maxTopics = hostState.details?.maxTopics ?: maxOf(1, initialTopics.size)
    var selectedTopics by remember(initialTopics) { mutableStateOf(initialTopics) }
    val selectedTopic = selectedTopics.firstOrNull()
    var note by remember(hostState.details?.feedback?.userNote) {
        mutableStateOf(hostState.details?.feedback?.userNote.orEmpty())
    }
    var hintType by remember { mutableStateOf<String?>(null) } // null, "positive", "negative"
    var hintPhrase by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val availableTopics = hostState.availableTopics
    val decision = hostState.details?.decision
    val existingFeedback = hostState.details?.feedback
    val apiEnabled = hostState.apiAvailable == true
    val targetHintTopic = if (hintType == "negative") {
        decision?.predicted?.firstOrNull() ?: initialTopics.firstOrNull() ?: selectedTopic
    } else {
        selectedTopics.firstOrNull { it !in initialTopics } ?: selectedTopic
    }
    val unchanged = selectedTopics.toSet() == initialTopics.toSet()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.article_topics_sheet_title),
                style = MaterialTheme.typography.titleLarge,
            )

            if (decision != null) {
                DecisionSummaryCard(decision = decision, existingFeedbackKind = existingFeedback?.kind)
            }

            Text(
                text = stringResource(R.string.article_topics_choose_topic),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TopicRadioRow(
                    title = stringResource(R.string.article_topics_uncategorized),
                    description = stringResource(R.string.article_topics_uncategorized_desc),
                    selected = selectedTopics.isEmpty(),
                    onClick = { selectedTopics = emptyList() },
                )

                availableTopics.forEach { topic ->
                    val selected = topic.name in selectedTopics
                    TopicRadioRow(
                        title = topic.name,
                        description = topic.description,
                        selected = selected,
                        multiSelect = maxTopics > 1,
                        enabled = maxTopics == 1 || selected || selectedTopics.size < maxTopics,
                        onClick = {
                            selectedTopics = when {
                                maxTopics == 1 -> listOf(topic.name)
                                selected -> selectedTopics - topic.name
                                else -> selectedTopics + topic.name
                            }
                        },
                    )
                }
            }

            if (apiEnabled) {
                HorizontalDivider()

                Text(
                    text = stringResource(R.string.article_topics_improve_sorting_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    label = { Text(stringResource(R.string.article_topics_note_label)) },
                    placeholder = { Text(stringResource(R.string.article_topics_note_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.article_topics_keyword_rule_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = hintType == null,
                        onClick = { hintType = null },
                        label = { Text(stringResource(R.string.article_topics_hint_none)) },
                    )
                    FilterChip(
                        selected = hintType == "positive",
                        onClick = { hintType = "positive" },
                        label = { Text(stringResource(R.string.article_topics_hint_positive)) },
                    )
                    FilterChip(
                        selected = hintType == "negative",
                        onClick = { hintType = "negative" },
                        label = { Text(stringResource(R.string.article_topics_hint_negative)) },
                    )
                }

                if (hintType != null) {
                    OutlinedTextField(
                        value = hintPhrase,
                        onValueChange = { hintPhrase = it.take(200) },
                        singleLine = true,
                        label = {
                            Text(
                                if (hintType == "positive") {
                                    stringResource(
                                        R.string.article_topics_hint_positive_for,
                                        targetHintTopic ?: "?",
                                    )
                                } else {
                                    stringResource(
                                        R.string.article_topics_hint_negative_for,
                                        targetHintTopic ?: "?",
                                    )
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (hostState.apiAvailable == false) {
                Text(
                    text = stringResource(R.string.article_topics_passive_mode_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onDismissRequest,
                    enabled = !hostState.isSubmitting,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }

                Button(
                    onClick = {
                        errorMessage = null
                        val hint = if (apiEnabled && hintType != null && targetHintTopic != null) {
                            KeywordHint(type = hintType!!, topic = targetHintTopic, phrase = hintPhrase.trim())
                        } else {
                            null
                        }

                        hostState.onSubmitFeedback(selectedTopics, if (apiEnabled) note else "", hint) { result ->
                            result.fold(
                                onSuccess = { onDismissRequest() },
                                onFailure = { errorMessage = it.message ?: "Failed to save feedback" },
                            )
                        }
                    },
                    enabled = !hostState.isSubmitting &&
                        (!unchanged || (apiEnabled && selectedTopics.isNotEmpty())) &&
                        (hintType == null || (hintPhrase.isNotBlank() && targetHintTopic != null)),
                    modifier = Modifier.weight(1f),
                ) {
                    if (hostState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            stringResource(
                                if (unchanged && apiEnabled) {
                                    R.string.article_topics_confirm
                                } else {
                                    R.string.article_topics_save_feedback
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionSummaryCard(
    decision: TopicDecision,
    existingFeedbackKind: String?,
) {
    val methodText = formatSortMethod(decision.method) ?: decision.method
    val matchedPairs = decision.matched.entries
        .filter { it.value.isNotEmpty() }
        .joinToString(" · ") { (topic, phrases) -> "$topic: ${phrases.joinToString(", ")}" }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Text(
                text = stringResource(R.string.article_topics_why_sorted, methodText),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (decision.predicted.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.article_topics_predicted_label,
                        decision.predicted.joinToString(", "),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (matchedPairs.isNotBlank()) {
                Text(
                    text = stringResource(R.string.article_topics_matched_keywords, matchedPairs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!existingFeedbackKind.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.article_topics_previous_feedback, existingFeedbackKind),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun TopicRadioRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    multiSelect: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        if (multiSelect) {
            Checkbox(checked = selected, enabled = enabled, onCheckedChange = { onClick() })
        } else {
            RadioButton(selected = selected, onClick = onClick)
        }
        Column(modifier = Modifier.padding(start = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}
