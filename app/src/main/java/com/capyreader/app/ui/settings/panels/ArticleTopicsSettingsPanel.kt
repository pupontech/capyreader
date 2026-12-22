package com.capyreader.app.ui.settings.panels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.capyreader.app.R
import com.jocmp.capy.accounts.reader.topics.AdvisorSuggestion
import com.jocmp.capy.accounts.reader.topics.LearningSummaryResponse
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArticleTopicsSettingsPanel(
    viewModel: ArticleTopicsSettingsViewModel = koinViewModel(),
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.article_topics_settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = viewModel::refresh,
                enabled = !viewModel.isLoading,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.article_topics_refresh))
            }
        }

        if (viewModel.noticeMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = viewModel.noticeMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (viewModel.errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = viewModel.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (viewModel.isLoading && viewModel.summary == null) {
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
            ) {
                CircularProgressIndicator()
            }
        } else if (viewModel.apiNotInstalled) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.article_topics_api_missing_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.article_topics_api_missing_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val data = viewModel.summary
            if (data != null) {
                LearningOverviewCard(data = data)

                AiAdvisorCard(
                    suggestions = viewModel.suggestions,
                    selectedIndices = viewModel.selectedSuggestionIndices,
                    isAnalyzing = viewModel.isAnalyzing,
                    isApplying = viewModel.isApplying,
                    onAnalyze = viewModel::analyzeCorrections,
                    onToggle = viewModel::toggleSuggestion,
                    onApplySelected = viewModel::applySelectedSuggestions,
                )

                RuleHealthCards(
                    data = data,
                    isApplying = viewModel.isApplying,
                    onQuickApply = viewModel::applySingleRuleEdit,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearningOverviewCard(data: LearningSummaryResponse) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.article_topics_overview_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Mode: ${data.mode.ifBlank { "hybrid" }} · Prefix: \"${data.labelPrefix}\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MetricChip("Decisions: ${data.counts.decisions}")
                MetricChip("Corrections: ${data.counts.reclassified + data.counts.removed + data.counts.added}")
                MetricChip("Confirmed: ${data.counts.confirmedExplicit + data.counts.confirmedImplicit}")
            }

            HorizontalDivider()

            val model = data.model
            val modelText = when {
                model.ready -> "Local model ready (${model.totalWeight.roundToInt()} weighted examples across ${model.readyTopics.size} topics)"
                model.exists -> "Local model training (${model.totalWeight.roundToInt()} weighted examples so far)"
                else -> "Local model not trained yet"
            }
            Text(
                text = modelText,
                style = MaterialTheme.typography.bodySmall,
            )
            val holdout = data.holdout
            if (holdout != null && holdout.evaluated > 0) {
                val accPct = (holdout.accuracy * 100.0).roundToInt()
                val covPct = (holdout.coverage * 100.0).roundToInt()
                Text(
                    text = "Holdout accuracy: $accPct% (${holdout.correct}/${holdout.covered} covered, $covPct% coverage)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricChip(label: String) {
    AssistChip(
        onClick = {},
        label = { Text(label) },
    )
}

@Composable
private fun AiAdvisorCard(
    suggestions: List<AdvisorSuggestion>,
    selectedIndices: Set<Int>,
    isAnalyzing: Boolean,
    isApplying: Boolean,
    onAnalyze: () -> Unit,
    onToggle: (Int) -> Unit,
    onApplySelected: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.article_topics_advisor_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.article_topics_advisor_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onAnalyze,
                enabled = !isAnalyzing && !isApplying,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.article_topics_analyze_button))
                }
            }

            if (suggestions.isNotEmpty()) {
                HorizontalDivider()
                suggestions.forEachIndexed { index, suggestion ->
                    val checked = selectedIndices.contains(index)
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(index) }
                            .padding(vertical = 4.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(index) },
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(start = 6.dp),
                        ) {
                            Text(
                                text = formatSuggestionHeadline(suggestion),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (suggestion.reason.isNotBlank()) {
                                Text(
                                    text = suggestion.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onApplySelected,
                    enabled = selectedIndices.isNotEmpty() && !isApplying,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.article_topics_apply_selected,
                            selectedIndices.size,
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleHealthCards(
    data: LearningSummaryResponse,
    isApplying: Boolean,
    onQuickApply: (AdvisorSuggestion) -> Unit,
) {
    val health = data.health

    if (health.noisyKeywords.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.article_topics_noisy_keywords_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                health.noisyKeywords.forEach { noisy ->
                    val pct = (noisy.precision * 100.0).roundToInt()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "\"${noisy.phrase}\" → ${noisy.topic}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "$pct% precision (${noisy.overridden}/${noisy.hits} overridden)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row {
                            TextButton(
                                enabled = !isApplying,
                                onClick = {
                                    onQuickApply(
                                        AdvisorSuggestion(
                                            action = "demote_positive",
                                            topic = noisy.topic,
                                            phrase = noisy.phrase,
                                        )
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.article_topics_action_demote))
                            }
                            TextButton(
                                enabled = !isApplying,
                                onClick = {
                                    onQuickApply(
                                        AdvisorSuggestion(
                                            action = "remove_positive",
                                            topic = noisy.topic,
                                            phrase = noisy.phrase,
                                        )
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.article_topics_action_remove))
                            }
                        }
                    }
                }
            }
        }
    }

    if (health.candidateKeywords.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.article_topics_candidate_keywords_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                health.candidateKeywords.forEach { (topic, candidates) ->
                    Text(
                        text = topic,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    candidates.forEach { candidate ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "\"${candidate.phrase}\" (${candidate.count} corrections)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                enabled = !isApplying,
                                onClick = {
                                    onQuickApply(
                                        AdvisorSuggestion(
                                            action = "add_positive",
                                            topic = topic,
                                            phrase = candidate.phrase,
                                            weight = 2.0,
                                        )
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.article_topics_action_add))
                            }
                        }
                    }
                }
            }
        }
    }

    if (health.feedPriors.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.article_topics_feed_priors_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                health.feedPriors.forEach { prior ->
                    val feedTitle = data.feedNames[prior.feedId.toString()] ?: "Feed #${prior.feedId}"
                    val pct = (prior.share * 100.0).roundToInt()
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "$feedTitle → ${prior.topic}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "$pct% (${prior.count}/${prior.total} articles)" +
                                if (prior.focused) " · Focused feed" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun formatSuggestionHeadline(suggestion: AdvisorSuggestion): String {
    return when (suggestion.action) {
        "add_positive" -> "+ Add \"${suggestion.phrase}\" (weight ${suggestion.weight.roundToInt()}) to ${suggestion.topic}"
        "add_negative" -> "− Block \"${suggestion.phrase}\" from ${suggestion.topic}"
        "demote_positive" -> "↓ Demote \"${suggestion.phrase}\" in ${suggestion.topic}"
        "remove_positive" -> "✕ Remove \"${suggestion.phrase}\" from ${suggestion.topic}"
        "update_description" -> "✎ Update ${suggestion.topic} description: ${suggestion.description}"
        else -> "${suggestion.action}: ${suggestion.topic}"
    }
}
