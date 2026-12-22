package com.jocmp.capy.accounts.reader.topics

import com.jocmp.capy.Account
import com.jocmp.capy.ClientCertManager
import com.jocmp.capy.SavedSearch
import com.jocmp.capy.accounts.Source
import com.jocmp.capy.accounts.reader.ReaderOkHttpClient
import com.jocmp.capy.common.withIOContext
import com.jocmp.capy.persistence.SavedSearchRecords
import com.jocmp.readerclient.taggedItemID
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class ArticleTopicsClient(
    private val httpClient: OkHttpClient,
    private val endpointBaseUrl: String,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    suspend fun getStatus(): Result<ArticleTopicsStatus> = get("status")

    suspend fun getArticle(articleID: String): Result<ArticleTopicDetails> =
        get("article", mapOf("id" to articleID.taggedItemID))

    suspend fun submitFeedback(request: TopicFeedbackRequest): Result<TopicFeedbackResponse> {
        val normalized = if (request.id.startsWith("tag:google.com,2005:reader/item/")) {
            request
        } else {
            request.copy(id = request.id.taggedItemID)
        }
        return post("feedback", json.encodeToString(normalized))
    }

    suspend fun getLearningSummary(): Result<LearningSummaryResponse> = get("learning")

    suspend fun analyzeCorrections(): Result<AnalyzeResponse> = post("analyze", "{}")

    suspend fun applySuggestions(suggestions: List<AdvisorSuggestion>): Result<ApplySuggestionsResponse> =
        post("apply_suggestions", json.encodeToString(ApplySuggestionsRequest(suggestions)))

    private suspend inline fun <reified T> get(
        action: String,
        params: Map<String, String> = emptyMap(),
    ): Result<T> = withIOContext {
        runCatching {
            val url = buildActionUrl(action, params)
            val request = Request.Builder().url(url).get().build()
            executeAndDecode<T>(request)
        }
    }

    private suspend inline fun <reified T> post(
        action: String,
        bodyJson: String,
    ): Result<T> = withIOContext {
        runCatching {
            val url = buildActionUrl(action)
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            executeAndDecode<T>(request)
        }
    }

    private inline fun <reified T> executeAndDecode(request: Request): T {
        httpClient.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                val message = extractErrorMessage(body) ?: "HTTP ${response.code}"
                throw ArticleTopicsApiException(response.code, message)
            }
            return json.decodeFromString<T>(body)
        }
    }

    private fun extractErrorMessage(body: String): String? {
        return runCatching {
            json.decodeFromString<ErrorEnvelope>(body).error?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun buildActionUrl(action: String, params: Map<String, String> = emptyMap()): String {
        val base = endpointBaseUrl.toHttpUrlOrNull()
            ?: throw IOException("Invalid ArticleTopics API URL: $endpointBaseUrl")
        val builder = base.newBuilder()
            .setQueryParameter("ext", EXTENSION_NAME)
            .setQueryParameter("action", action)
        params.forEach { (k, v) -> builder.setQueryParameter(k, v) }
        return builder.build().toString()
    }

    companion object {
        private const val EXTENSION_NAME = "ArticleTopicsApi"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun forAccount(
            account: Account,
            clientCertManager: ClientCertManager = ClientCertManager { builder, _ -> builder },
        ): ArticleTopicsClient? {
            if (account.source != Source.FRESHRSS) {
                return null
            }
            val rawUrl = account.preferences.url.get()
            if (rawUrl.isBlank()) {
                return null
            }
            val endpointUrl = deriveMiscApiUrl(rawUrl) ?: return null
            val client = ReaderOkHttpClient.forAccount(
                path = account.cacheDirectory,
                preferences = account.preferences,
                clientCertManager = clientCertManager,
            )
            return ArticleTopicsClient(httpClient = client.newBuilder().cache(null).build(), endpointBaseUrl = endpointUrl)
        }

        fun deriveMiscApiUrl(readerBaseUrl: String): String? {
            val trimmed = readerBaseUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) {
                return null
            }
            val base = when {
                trimmed.endsWith("/greader.php", ignoreCase = true) ->
                    trimmed.dropLast("/greader.php".length) + "/misc.php"
                trimmed.endsWith("/api", ignoreCase = true) ->
                    "$trimmed/misc.php"
                else ->
                    "$trimmed/api/misc.php"
            }
            return base.toHttpUrlOrNull()?.toString()
        }

        /**
         * Updates Capy Reader's local saved-search membership immediately after the server
         * changes an article's topic labels, without requiring a full account refresh.
         */
        suspend fun syncLocalArticleTopics(
            account: Account,
            articleID: String,
            labelPrefix: String,
            newTopics: List<String>,
            allSavedSearches: List<SavedSearch>,
        ) = withIOContext {
            val records = SavedSearchRecords(account.database)
            val prefix = labelPrefix.ifBlank { DEFAULT_LABEL_PREFIX }
            val byLowerName = allSavedSearches.associateBy { it.name.trim().lowercase() }
            val existingTopicIDs = records.savedSearchIDsByArticle(articleID).first()
                .mapNotNull { id -> allSavedSearches.firstOrNull { it.id == id } }
                .filter { it.name.startsWith(prefix, ignoreCase = true) }
                .map { it.id }

            account.database.transaction {
                val targetIDs = newTopics.map { topicName ->
                    val fullLabel = "$prefix$topicName".trim()
                    val existing = byLowerName[fullLabel.lowercase()]
                    if (existing != null) {
                        existing.id
                    } else {
                        val createdID = "user/-/label/$fullLabel"
                        records.upsert(id = createdID, name = fullLabel)
                        createdID
                    }
                }.toSet()

                existingTopicIDs.forEach { id ->
                    if (!targetIDs.contains(id)) {
                        records.removeArticle(articleID = articleID, savedSearchID = id)
                    }
                }
                targetIDs.forEach { id ->
                    records.upsertArticle(articleID = articleID, savedSearchID = id)
                }
            }
        }

        const val DEFAULT_LABEL_PREFIX = "Topic: "
    }
}

class ArticleTopicsApiException(
    val statusCode: Int,
    override val message: String,
) : IOException(message)

@kotlinx.serialization.Serializable
private data class ErrorEnvelope(
    val error: String? = null,
)
