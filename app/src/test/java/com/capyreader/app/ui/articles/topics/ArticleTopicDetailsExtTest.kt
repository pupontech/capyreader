package com.capyreader.app.ui.articles.topics

import com.jocmp.capy.accounts.reader.topics.ArticleTopicDetails
import com.jocmp.capy.accounts.reader.topics.TopicFeedback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ArticleTopicDetailsExtTest {
    private val details = ArticleTopicDetails(
        currentTopics = listOf("Games", "Hardware"),
        feedback = TopicFeedback(
            kind = "confirmed_explicit",
            actual = listOf("Games", "Hardware"),
            userNote = "network switch",
        ),
    )

    @Test
    fun `an edited label replaces the topics and clears the old confirmation`() {
        val updated = details.withLocalTopics(listOf("Science"))

        assertEquals(listOf("Science"), updated.currentTopics)
        assertEquals("", updated.feedback?.kind)
        assertEquals("network switch", updated.feedback?.userNote)
    }

    @Test
    fun `the same topics keep the confirmation`() {
        assertSame(details, details.withLocalTopics(listOf("hardware", "Games")))
    }
}
