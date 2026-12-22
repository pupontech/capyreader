package com.capyreader.app.ui.articles.topics

import com.jocmp.capy.Account
import com.jocmp.capy.ClientCertManager
import com.jocmp.capy.SavedSearch
import com.jocmp.capy.accounts.Source
import com.jocmp.capy.accounts.reader.topics.AdvisorSuggestion
import com.jocmp.capy.accounts.reader.topics.AnalyzeResponse
import com.jocmp.capy.accounts.reader.topics.ApplySuggestionsResponse
import com.jocmp.capy.accounts.reader.topics.ArticleTopicDetails
import com.jocmp.capy.accounts.reader.topics.ArticleTopicsApiException
import com.jocmp.capy.accounts.reader.topics.ArticleTopicsClient
import com.jocmp.capy.accounts.reader.topics.ArticleTopicsStatus
import com.jocmp.capy.accounts.reader.topics.KeywordHint
import com.jocmp.capy.accounts.reader.topics.LearningSummaryResponse
import com.jocmp.capy.accounts.reader.topics.TopicFeedbackRequest
import com.jocmp.capy.accounts.reader.topics.TopicFeedbackResponse
import com.jocmp.capy.accounts.reader.topics.TopicInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ArticleTopicsRepository(
    private val account: Account,
    clientCertManager: ClientCertManager,
) {
    private val client: ArticleTopicsClient? =
        ArticleTopicsClient.forAccount(account = account, clientCertManager = clientCertManager)

    val isFreshRSS: Boolean
        get() = account.source == Source.FRESHRSS

    private val _labelPrefix = MutableStateFlow(ArticleTopicsClient.DEFAULT_LABEL_PREFIX)
    val labelPrefix: StateFlow<String> = _labelPrefix.asStateFlow()

    private val _apiAvailable = MutableStateFlow<Boolean?>(null)
    val apiAvailable: StateFlow<Boolean?> = _apiAvailable.asStateFlow()

    private val _status = MutableStateFlow<ArticleTopicsStatus?>(null)
    val status: StateFlow<ArticleTopicsStatus?> = _status.asStateFlow()

    private val statusLock = Mutex()

    suspend fun ensureStatusLoaded(): ArticleTopicsStatus? = statusLock.withLock {
        if (_apiAvailable.value == false) return null
        _status.value ?: refreshStatus().getOrNull()
    }

    suspend fun refreshStatus(): Result<ArticleTopicsStatus> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        return api.getStatus().onSuccess { fetched ->
            _status.value = fetched
            _apiAvailable.value = true
            if (fetched.labelPrefix.isNotBlank()) {
                _labelPrefix.value = fetched.labelPrefix
            }
        }.onFailure { error ->
            if (error is ArticleTopicsApiException && (error.statusCode == 404 || error.statusCode == 501)) {
                _apiAvailable.value = false
            }
        }
    }

    suspend fun fetchArticleDetails(articleID: String): Result<ArticleTopicDetails> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        return api.getArticle(articleID)
    }

    /**
     * Topics from the local labels of [articleID]. Skips emissions where a label was assigned
     * before its name arrived, since those would briefly look like a removed topic.
     */
    fun localTopics(articleID: String): Flow<List<String>> {
        return combine(
            account.getArticleSavedSearches(articleID),
            account.savedSearches,
            labelPrefix,
        ) { labelIDs, savedSearches, prefix ->
            val names = savedSearches.associate { it.id to it.name }

            if (names.keys.containsAll(labelIDs)) {
                labelIDs.mapNotNull { stripTopicPrefix(names.getValue(it), prefix) }
            } else {
                null
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
    }

    suspend fun confirmTopic(
        articleID: String,
        currentTopics: List<String>,
        allSavedSearches: List<SavedSearch>,
        note: String = "",
        keywordHint: KeywordHint? = null,
    ): Result<TopicFeedbackResponse> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        return api.submitFeedback(
            TopicFeedbackRequest(
                id = articleID,
                action = "confirm",
                topics = currentTopics,
                note = note.trim(),
                keywordHint = keywordHint,
            )
        ).onSuccess { response ->
            ArticleTopicsClient.syncLocalArticleTopics(
                account = account,
                articleID = articleID,
                labelPrefix = _labelPrefix.value,
                newTopics = response.currentTopics,
                allSavedSearches = allSavedSearches,
            )
        }
    }

    suspend fun reclassifyTopic(
        articleID: String,
        targetTopics: List<String>,
        allSavedSearches: List<SavedSearch>,
        note: String = "",
        keywordHint: KeywordHint? = null,
    ): Result<TopicFeedbackResponse?> {
        val api = client
        if (_apiAvailable.value != false) {
            if (api == null) return Result.failure(IllegalStateException("FreshRSS is unavailable"))
            val result = api.submitFeedback(
                TopicFeedbackRequest(
                    id = articleID,
                    action = if (targetTopics.isEmpty()) "remove" else "reclassify",
                    topics = targetTopics,
                    note = note.trim(),
                    keywordHint = keywordHint,
                )
            )
            if (result.isSuccess) {
                val response = result.getOrThrow()
                _apiAvailable.value = true
                ArticleTopicsClient.syncLocalArticleTopics(
                    account = account,
                    articleID = articleID,
                    labelPrefix = _labelPrefix.value,
                    newTopics = response.currentTopics,
                    allSavedSearches = allSavedSearches,
                )
                return Result.success(response)
            }
            return result
        }

        if (note.isNotBlank() || keywordHint != null) {
            return Result.failure(IllegalStateException("Notes and keyword rules require the FreshRSS bridge."))
        }
        // Graceful Google Reader API fallback when ArticleTopicsApi bridge is not installed.
        return fallbackReclassifyViaReaderApi(
            articleID = articleID,
            targetTopics = targetTopics,
            allSavedSearches = allSavedSearches,
        ).map { null }
    }

    private suspend fun fallbackReclassifyViaReaderApi(
        articleID: String,
        targetTopics: List<String>,
        allSavedSearches: List<SavedSearch>,
    ): Result<Unit> {
        val prefix = _labelPrefix.value
        val currentIDs = account.getArticleSavedSearches(articleID).first().toSet()
        val topicSearches = allSavedSearches.filter { isTopicLabel(it.name, prefix) }
        val targets = targetTopics.map { topic ->
            topicSearches.firstOrNull { stripTopicPrefix(it.name, prefix).equals(topic, ignoreCase = true) }
                ?: return Result.failure(IllegalStateException("Topic no longer exists. Refresh and try again."))
        }.map { it.id }.toSet()

        // Add first so a failed request cannot leave the article without a topic.
        for (id in targets - currentIDs) {
            account.addSavedSearch(articleID, id).getOrElse { return Result.failure(it) }
        }
        for (search in topicSearches) {
            if (search.id in currentIDs && search.id !in targets) {
                account.removeSavedSearch(articleID, search.id).getOrElse { return Result.failure(it) }
            }
        }
        return Result.success(Unit)
    }

    suspend fun getLearningSummary(): Result<LearningSummaryResponse> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        refreshStatus().exceptionOrNull()?.let { return Result.failure(it) }
        return api.getLearningSummary().onSuccess {
            _apiAvailable.value = true
            if (it.labelPrefix.isNotBlank()) {
                _labelPrefix.value = it.labelPrefix
            }
        }.onFailure { error ->
            if (error is ArticleTopicsApiException && (error.statusCode == 404 || error.statusCode == 501)) {
                _apiAvailable.value = false
            }
        }
    }

    suspend fun analyzeCorrections(): Result<AnalyzeResponse> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        return api.analyzeCorrections()
    }

    suspend fun applySuggestions(suggestions: List<AdvisorSuggestion>): Result<ApplySuggestionsResponse> {
        val api = client ?: return Result.failure(IllegalStateException("Not a FreshRSS account"))
        return api.applySuggestions(suggestions)
    }

    fun extractTopicsFromSavedSearches(savedSearches: List<SavedSearch>): List<TopicInfo> {
        val prefix = _labelPrefix.value
        return savedSearches.mapNotNull { search ->
            stripTopicPrefix(search.name, prefix)?.let { name -> TopicInfo(name = name) }
        }
    }

    companion object {
        fun isTopicLabel(labelName: String, prefix: String = ArticleTopicsClient.DEFAULT_LABEL_PREFIX): Boolean {
            val trimmedPrefix = prefix.trimStart()
            if (trimmedPrefix.isEmpty()) return false
            val trimmedName = labelName.trim()
            return trimmedName.startsWith(trimmedPrefix, ignoreCase = true) &&
                trimmedName.length > trimmedPrefix.length
        }

        fun stripTopicPrefix(labelName: String, prefix: String = ArticleTopicsClient.DEFAULT_LABEL_PREFIX): String? {
            if (!isTopicLabel(labelName, prefix)) return null
            val trimmedPrefix = prefix.trimStart()
            return labelName.trim().substring(trimmedPrefix.length).trim().ifEmpty { null }
        }
    }
}
