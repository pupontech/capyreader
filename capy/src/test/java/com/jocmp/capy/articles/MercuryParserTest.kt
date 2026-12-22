package com.jocmp.capy.articles

import com.jocmp.mallet.LinearImage
import com.jocmp.mallet.LinearText
import com.jocmp.mallet.LinearTextAnnotationLink
import com.jocmp.mallet.Mallet
import kotlinx.coroutines.test.runTest
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MercuryParserTest {
    private val url = URL("https://example.com/posts/hello-world")

    @Test
    fun `Ghost bookmark keeps both its thumbnail and linked text in full content`() = runTest {
        val html = """
            <article>
              <p>${"This is the opening paragraph of a link roundup. ".repeat(8)}</p>
              <h2 id="tools-and-links">Tools and links</h2>
              <figure class="kg-card kg-bookmark-card">
                <a class="kg-bookmark-container" href="/post">
                  <div class="kg-bookmark-content">
                    <div class="kg-bookmark-title">Post title</div>
                    <div class="kg-bookmark-description">Post description</div>
                    <div class="kg-bookmark-metadata"><img src="/icon.png"></div>
                  </div>
                  <div class="kg-bookmark-thumbnail"><img src="/preview.jpg"></div>
                </a>
              </figure>
              <p>${"This is the closing paragraph of the article. ".repeat(8)}</p>
            </article>
        """.trimIndent()
        val content = MercuryParser { Result.success(html) }.fetch(url).getOrThrow()
        val elements = Mallet.flatten(content, url.toString()).getOrThrow().elements
        val texts = elements.filterIsInstance<LinearText>()
        val image = elements.filterIsInstance<LinearImage>().single()
        assertEquals("https://example.com/preview.jpg", image.sources.single().imgUri)
        assertEquals("https://example.com/post", image.link)

        assertTrue(texts.any { it.text == "Tools and links" })
        val card = texts.single { it.text == "Post title\nPost description" }
        assertTrue(card.annotations.any { it.data == LinearTextAnnotationLink("https://example.com/post") })
    }

    @Test
    fun `extracts the article body from fetched html`() = runTest {
        val html = """
            <html>
              <head><title>Hello World</title></head>
              <body>
                <nav><a href="/">Home</a> <a href="/about">About</a></nav>
                <article>
                  <h1>Hello World</h1>
                  <p>${"This is the first paragraph of the article body. ".repeat(8)}</p>
                  <p>${"This is the second paragraph of the article body. ".repeat(8)}</p>
                  <p>${"This is the third paragraph of the article body. ".repeat(8)}</p>
                </article>
                <footer>Copyright</footer>
              </body>
            </html>
        """.trimIndent()
        val parser = MercuryParser { Result.success(html) }

        val content = parser.fetch(url).getOrThrow()

        assertTrue(content.contains("first paragraph of the article body"))
        assertTrue(content.contains("third paragraph of the article body"))
    }

    @Test
    fun `prepends the lead image when the body has none`() = runTest {
        val html = """
            <html>
              <head>
                <meta property="og:image" content="https://example.com/lead.jpg">
              </head>
              <body>
                <article>
                  <p>${"Body text without any pictures at all. ".repeat(12)}</p>
                  <p>${"More body text without any pictures at all. ".repeat(12)}</p>
                </article>
              </body>
            </html>
        """.trimIndent()
        val parser = MercuryParser { Result.success(html) }

        val content = parser.fetch(url).getOrThrow()

        assertTrue(content.startsWith("""<img src="https://example.com/lead.jpg">"""))
    }

    @Test
    fun `fails without a url`() = runTest {
        val parser = MercuryParser { Result.success("<html></html>") }

        val error = parser.fetch(null).exceptionOrNull()

        assertIs<ArticleContent.MissingURLError>(error)
    }

    @Test
    fun `passes through fetch failures`() = runTest {
        val failure = ArticleContent.HttpError(code = 403)
        val parser = MercuryParser { Result.failure(failure) }

        val error = parser.fetch(url).exceptionOrNull()

        assertEquals(failure, error)
    }

    @Test
    fun `does not throw when the extractor fails`() = runTest {
        val html = """
            <html>
              <body>
                <article>
                  <div class="duet--layout--entry-body">
                    <p>${"Lead paragraph of the article body. ".repeat(8)}</p>
                    <div>
                      <img srcset="https://example.com/a.jpg 1x">
                      <img srcset="https://example.com/b.jpg 1x">
                    </div>
                  </div>
                </article>
              </body>
            </html>
        """.trimIndent()
        val parser = MercuryParser { Result.success(html) }

        val result = parser.fetch(URL("https://www.theverge.com/2026/10/23/example"))

        assertTrue(result.isFailure || result.getOrThrow().contains("Lead paragraph"))
    }
}
