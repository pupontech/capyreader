package com.jocmp.capy.articles

import com.jocmp.capy.Article
import com.jocmp.capy.Enclosure
import com.jocmp.mallet.LinearImage
import com.jocmp.mallet.LinearText
import com.jocmp.mallet.LinearVideo
import kotlinx.coroutines.test.runTest
import java.net.URL
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ArticleFlattenExtTest {
    private val videoURL = "https://media.mstdn.social/media_attachments/files/117/429/292/943/403/835/original/dcf435c7bacf9846.mp4"

    private val videoEnclosure = Enclosure(
        url = URL(videoURL),
        type = "video/mp4",
        itunesDurationSeconds = null,
        itunesImage = null,
    )

    @Test
    fun `video enclosure already in content is skipped`() {
        val article = article(
            contentHTML = """
                <p>A Russian 2S19 Msta-S self-propelled howitzer, destroyed.</p>
                <div class="enclosure"><p class="enclosure-content"><video preload="none" src="$videoURL" controls="controls"></video></p></div>
            """.trimIndent(),
            enclosures = listOf(videoEnclosure),
        )

        val videos = article.flatten().elements.filterIsInstance<LinearVideo>()

        assertEquals(listOf(videoURL), videos.map { it.firstSource.uri })
    }

    @Test
    fun `video enclosure missing from content is appended`() {
        val article = article(
            contentHTML = "<p>A Russian 2S19 Msta-S self-propelled howitzer, destroyed.</p>",
            enclosures = listOf(videoEnclosure),
        )

        val videos = article.flatten().elements.filterIsInstance<LinearVideo>()

        assertEquals(listOf(videoURL), videos.map { it.firstSource.uri })
    }

    @Test
    fun `missing previews match by destination and leave feed text and existing images intact`() = runTest {
        fun card(path: String, image: String = "") = """
            <figure data-sanitized-class="kg-card kg-bookmark-card"><a href="/$path">
                <div data-sanitized-class="kg-bookmark-title">$path</div>$image
            </a></figure>
        """
        val existing = """<div data-sanitized-class="kg-bookmark-thumbnail"><img src="/original.jpg"></div>"""
        val feed = article(card("one") + card("two") + card("three", existing), emptyList())
            .copy(url = URL("https://pupontech.com/roundup/"))
        val page = """
            <figure class="kg-bookmark-card"><a href="/three"><div class="kg-bookmark-thumbnail"><img src="/replacement.jpg"></div></a></figure>
            <figure class="kg-bookmark-card"><a href="/two"><div class="kg-bookmark-thumbnail"><img src="/second.jpg"></div></a></figure>
        """
        var requests = 0
        val result = assertNotNull(feed.withBookmarkThumbnails {
            requests++
            Result.success(page)
        })
        assertEquals(1, requests)
        assertEquals(feed.flatten().elements.filterIsInstance<LinearText>(), result.elements.filterIsInstance<LinearText>())
        assertEquals(
            listOf("https://pupontech.com/second.jpg", "https://pupontech.com/original.jpg"),
            result.elements.filterIsInstance<LinearImage>().map { it.sources.single().imgUri },
        )
        assertNull(feed.withBookmarkThumbnails { Result.failure(java.io.IOException()) })
        assertNull(feed.copy(fullContent = Article.FullContentState.LOADED).withBookmarkThumbnails { error("refetch") })
        assertNull(feed.copy(url = URL("https://example.org/")).withBookmarkThumbnails { error("unrelated site") })
        assertNull(feed.copy(content = card("three", existing)).withBookmarkThumbnails { error("already present") })
    }

    private fun article(contentHTML: String, enclosures: List<Enclosure>): Article {
        val now = ZonedDateTime.now()

        return Article(
            id = "1",
            feedID = "1",
            title = "",
            author = null,
            contentHTML = contentHTML,
            url = URL("https://mstdn.social/@noelreports/117429294664991238"),
            summary = "",
            imageURL = null,
            updatedAt = now,
            publishedAt = now,
            read = false,
            starred = false,
            enclosures = enclosures,
        )
    }
}
