package com.jocmp.capy.accounts.reader.topics

import com.jocmp.capy.InMemoryDatabaseProvider
import com.jocmp.capy.fixtures.ArticleFixture
import com.jocmp.capy.persistence.SavedSearchRecords
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArticleTopicsClientTest {

    @Test
    fun `deriveMiscApiUrl maps FreshRSS greader endpoints to misc php`() {
        assertEquals(
            "https://rss.example.com/api/misc.php",
            ArticleTopicsClient.deriveMiscApiUrl("https://rss.example.com/api/greader.php/"),
        )
        assertEquals(
            "https://rss.example.com/freshrss/api/misc.php",
            ArticleTopicsClient.deriveMiscApiUrl("https://rss.example.com/freshrss/api/greader.php"),
        )
        assertEquals(
            "https://rss.example.com/api/misc.php",
            ArticleTopicsClient.deriveMiscApiUrl("https://rss.example.com/"),
        )
    }

    @Test
    fun `getArticle and submitFeedback communicate with ArticleTopicsApi`() = runTest {
        val capturedRequests = mutableListOf<Pair<Request, String>>()
        val responses = ArrayDeque(
            listOf(
                200 to """
                    {
                      "ok": true,
                      "entry_id": "5001",
                      "label_prefix": "Topic: ",
                      "max_topics": 1,
                      "current_topics": ["Video Games"],
                      "decision": {
                        "method": "keywords",
                        "predicted": ["Video Games"],
                        "matched": {"Video Games": ["switch"]},
                        "scores": {"Video Games": 0.88},
                        "decided_at": 1700000100
                      },
                      "feedback": null,
                      "available_topics": [
                        {"name": "Video Games", "description": "Games"},
                        {"name": "Hardware", "description": "Hardware"}
                      ]
                    }
                """.trimIndent(),
                200 to """
                    {
                      "ok": true,
                      "entry_id": "5001",
                      "current_topics": ["Hardware"],
                      "feedback": {
                        "kind": "reclassified",
                        "predicted": ["Video Games"],
                        "actual": ["Hardware"],
                        "user_note": "Network switch",
                        "updated_at": 1700000200
                      },
                      "hint_applied": true
                    }
                """.trimIndent(),
            )
        )

        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val bodyText = req.body?.let { body ->
                    val buffer = Buffer()
                    body.writeTo(buffer)
                    buffer.readUtf8()
                }.orEmpty()
                capturedRequests.add(req to bodyText)
                val (code, json) = responses.removeFirst()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("OK")
                    .body(json.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = ArticleTopicsClient(
            httpClient = httpClient,
            endpointBaseUrl = "https://rss.example.com/api/misc.php",
        )

        val articleResult = client.getArticle("0000000000001389").getOrThrow()
        assertEquals(listOf("Video Games"), articleResult.currentTopics)
        assertEquals("keywords", articleResult.decision?.method)
        assertEquals(listOf("switch"), articleResult.decision?.matched?.get("Video Games"))

        val (firstReq, _) = capturedRequests[0]
        assertEquals("GET", firstReq.method)
        assertEquals("ArticleTopicsApi", firstReq.url.queryParameter("ext"))
        assertEquals("article", firstReq.url.queryParameter("action"))
        assertEquals(
            "tag:google.com,2005:reader/item/0000000000001389",
            firstReq.url.queryParameter("id"),
        )

        val feedbackResult = client.submitFeedback(
            TopicFeedbackRequest(
                id = "0000000000001389",
                action = "reclassify",
                topics = listOf("Hardware"),
                note = "Network switch",
                keywordHint = KeywordHint(type = "negative", topic = "Video Games", phrase = "network switch"),
            )
        ).getOrThrow()
        assertEquals(listOf("Hardware"), feedbackResult.currentTopics)
        assertEquals("reclassified", feedbackResult.feedback?.kind)
        assertTrue(feedbackResult.hintApplied)

        val (secondReq, secondBody) = capturedRequests[1]
        assertEquals("POST", secondReq.method)
        assertEquals("feedback", secondReq.url.queryParameter("action"))
        assertTrue(secondBody.contains("network switch"))
        assertTrue(secondBody.contains("tag:google.com,2005:reader/item/0000000000001389"))
    }

    @Test
    fun `syncArticles adds late-arriving labels and skips unknown articles safely`() = runTest {
        val db = InMemoryDatabaseProvider.build("sync_articles_test")
        val articles = ArticleFixture(db)
        val records = SavedSearchRecords(db)

        val a1 = articles.create(id = "art1")
        val a2 = articles.create(id = "art2")
        val labelID = "user/-/label/Topic: AI"
        records.upsert(id = labelID, name = "Topic: AI")
        records.upsertArticle(articleID = a1.id, savedSearchID = labelID)

        val remoteIDs = List(1200) { "missing_$it" } + listOf(a2.id, a2.id)
        records.syncArticles(labelID, remoteIDs)
        records.syncArticles(labelID, remoteIDs)
        assertEquals(listOf(a2.id), db.saved_searchesQueries.articlesBySavedSearchID(labelID).executeAsList())

        assertEquals(emptyList(), records.savedSearchIDsByArticle(a1.id).first())
        assertEquals(listOf(labelID), records.savedSearchIDsByArticle(a2.id).first())
    }
}
