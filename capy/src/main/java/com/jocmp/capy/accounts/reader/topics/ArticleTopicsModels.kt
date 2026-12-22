package com.jocmp.capy.accounts.reader.topics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TopicInfo(
    val name: String,
    val description: String = "",
)

@Serializable
data class ArticleTopicsStatus(
    val ok: Boolean = false,
    @SerialName("api_version") val apiVersion: String = "1",
    val enabled: Boolean = false,
    val mode: String = "",
    @SerialName("label_prefix") val labelPrefix: String = "Topic: ",
    @SerialName("max_topics") val maxTopics: Int = 1,
    @SerialName("learning_capture_enabled") val learningCaptureEnabled: Boolean = true,
    val topics: List<TopicInfo> = emptyList(),
    val error: String? = null,
)

@Serializable
data class TopicDecision(
    val method: String = "",
    val predicted: List<String> = emptyList(),
    val matched: Map<String, List<String>> = emptyMap(),
    val scores: Map<String, Double> = emptyMap(),
    @SerialName("decided_at") val decidedAt: Long = 0,
)

@Serializable
data class TopicFeedback(
    val kind: String = "",
    val predicted: List<String> = emptyList(),
    val actual: List<String> = emptyList(),
    @SerialName("user_note") val userNote: String = "",
    @SerialName("updated_at") val updatedAt: Long = 0,
)

@Serializable
data class ArticleTopicDetails(
    val ok: Boolean = false,
    @SerialName("entry_id") val entryId: String = "",
    @SerialName("label_prefix") val labelPrefix: String = "Topic: ",
    @SerialName("max_topics") val maxTopics: Int = 1,
    @SerialName("current_topics") val currentTopics: List<String> = emptyList(),
    val decision: TopicDecision? = null,
    val feedback: TopicFeedback? = null,
    @SerialName("available_topics") val availableTopics: List<TopicInfo> = emptyList(),
    val error: String? = null,
)

@Serializable
data class KeywordHint(
    val type: String,
    val topic: String,
    val phrase: String,
    val weight: Double = 2.0,
)

@Serializable
data class TopicFeedbackRequest(
    val id: String,
    val action: String,
    val topics: List<String> = emptyList(),
    val note: String = "",
    @SerialName("keyword_hint") val keywordHint: KeywordHint? = null,
)

@Serializable
data class TopicFeedbackResponse(
    val ok: Boolean = false,
    @SerialName("entry_id") val entryId: String = "",
    @SerialName("current_topics") val currentTopics: List<String> = emptyList(),
    val feedback: TopicFeedback? = null,
    @SerialName("hint_applied") val hintApplied: Boolean = false,
    val error: String? = null,
)

@Serializable
data class LearningCounts(
    val explicit: Int = 0,
    val reclassified: Int = 0,
    val removed: Int = 0,
    val added: Int = 0,
    @SerialName("confirmed_explicit") val confirmedExplicit: Int = 0,
    @SerialName("confirmed_implicit") val confirmedImplicit: Int = 0,
    val decisions: Int = 0,
)

@Serializable
data class NoisyKeyword(
    val topic: String = "",
    val phrase: String = "",
    val hits: Int = 0,
    val overridden: Int = 0,
    val precision: Double = 0.0,
    @SerialName("current_weight") val currentWeight: Double = 0.0,
)

@Serializable
data class FeedPrior(
    @SerialName("feed_id") val feedId: Int = 0,
    val topic: String = "",
    val count: Int = 0,
    val total: Int = 0,
    val share: Double = 0.0,
    val focused: Boolean = false,
)

@Serializable
data class CandidateKeyword(
    val phrase: String = "",
    val score: Double = 0.0,
    val count: Int = 0,
)

@Serializable
data class RuleHealth(
    @SerialName("noisy_keywords") val noisyKeywords: List<NoisyKeyword> = emptyList(),
    @SerialName("feed_priors") val feedPriors: List<FeedPrior> = emptyList(),
    @SerialName("candidate_keywords") val candidateKeywords: Map<String, List<CandidateKeyword>> = emptyMap(),
)

@Serializable
data class LocalModelStatus(
    val exists: Boolean = false,
    val ready: Boolean = false,
    @SerialName("total_weight") val totalWeight: Double = 0.0,
    @SerialName("ready_topics") val readyTopics: List<String> = emptyList(),
    @SerialName("trained_at") val trainedAt: Long = 0,
)

@Serializable
data class HoldoutMetrics(
    val evaluated: Int = 0,
    val covered: Int = 0,
    val correct: Int = 0,
    val coverage: Double = 0.0,
    val accuracy: Double = 0.0,
)

@Serializable
data class LearningSummaryResponse(
    val ok: Boolean = false,
    val enabled: Boolean = false,
    val mode: String = "",
    @SerialName("label_prefix") val labelPrefix: String = "Topic: ",
    val counts: LearningCounts = LearningCounts(),
    val health: RuleHealth = RuleHealth(),
    val model: LocalModelStatus = LocalModelStatus(),
    val holdout: HoldoutMetrics? = null,
    @SerialName("feed_names") val feedNames: Map<String, String> = emptyMap(),
    val error: String? = null,
)

@Serializable
data class AdvisorSuggestion(
    val action: String,
    val topic: String,
    val phrase: String = "",
    val weight: Double = 1.0,
    val description: String = "",
    val reason: String = "",
)

@Serializable
data class AnalyzeResponse(
    val ok: Boolean = false,
    val suggestions: List<AdvisorSuggestion> = emptyList(),
    val error: String? = null,
)

@Serializable
data class ApplySuggestionsRequest(
    val suggestions: List<AdvisorSuggestion>,
)

@Serializable
data class ApplySuggestionsResponse(
    val ok: Boolean = false,
    val applied: Int = 0,
    val error: String? = null,
)
