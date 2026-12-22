package com.capyreader.app.ui.articles.topics

import app.cash.turbine.test
import com.jocmp.capy.Account
import com.jocmp.capy.SavedSearch
import com.jocmp.capy.accounts.Source
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleTopicsRepositoryTest {
    private val games = SavedSearch(id = "user/-/label/Topic: Games", name = "Topic: Games", query = null)
    private val hardware = SavedSearch(id = "user/-/label/Topic: Hardware", name = "Topic: Hardware", query = null)
    private val readLater = SavedSearch(id = "user/-/label/Later", name = "Later", query = null)

    private val articleLabels = MutableStateFlow(listOf(games.id, readLater.id))
    private val allLabels = MutableStateFlow(listOf(games, readLater))

    private val account = mockk<Account>(relaxed = true) {
        every { source } returns Source.FRESHRSS
        every { preferences.url.get() } returns ""
        every { savedSearches } returns allLabels
        every { getArticleSavedSearches("1") } returns articleLabels
    }

    private val repository = ArticleTopicsRepository(account = account, clientCertManager = mockk())

    @Test
    fun `local topics follow label edits and ignore regular labels`() = runTest {
        repository.localTopics("1").test {
            assertEquals(listOf("Games"), awaitItem())

            articleLabels.value = listOf(games.id)
            expectNoEvents()

            articleLabels.value = emptyList()
            assertEquals(emptyList<String>(), awaitItem())
        }
    }

    @Test
    fun `local topics wait for the name of a new label`() = runTest {
        repository.localTopics("1").test {
            assertEquals(listOf("Games"), awaitItem())

            articleLabels.value = listOf(hardware.id)
            expectNoEvents()

            allLabels.value = listOf(games, hardware, readLater)
            assertEquals(listOf("Hardware"), awaitItem())
        }
    }
}
