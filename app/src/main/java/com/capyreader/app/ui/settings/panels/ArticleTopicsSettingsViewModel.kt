package com.capyreader.app.ui.settings.panels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capyreader.app.ui.articles.topics.ArticleTopicsRepository
import com.jocmp.capy.accounts.reader.topics.AdvisorSuggestion
import com.jocmp.capy.accounts.reader.topics.ArticleTopicsApiException
import com.jocmp.capy.accounts.reader.topics.LearningSummaryResponse
import kotlinx.coroutines.launch

class ArticleTopicsSettingsViewModel(
    private val repository: ArticleTopicsRepository,
) : ViewModel() {

    var isLoading by mutableStateOf(false)
        private set

    var isAnalyzing by mutableStateOf(false)
        private set

    var isApplying by mutableStateOf(false)
        private set

    var summary by mutableStateOf<LearningSummaryResponse?>(null)
        private set

    var suggestions by mutableStateOf<List<AdvisorSuggestion>>(emptyList())
        private set

    var selectedSuggestionIndices by mutableStateOf<Set<Int>>(emptySet())
        private set

    var apiNotInstalled by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var noticeMessage by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        apiNotInstalled = false

        viewModelScope.launch {
            repository.getLearningSummary().fold(
                onSuccess = { loaded ->
                    summary = loaded
                    apiNotInstalled = false
                },
                onFailure = { error ->
                    if (error is ArticleTopicsApiException && (error.statusCode == 404 || error.statusCode == 501)) {
                        apiNotInstalled = true
                    } else {
                        errorMessage = error.message ?: "Could not load Article Topics learning status."
                    }
                },
            )
            isLoading = false
        }
    }

    fun analyzeCorrections() {
        if (isAnalyzing) return
        isAnalyzing = true
        errorMessage = null
        noticeMessage = null

        viewModelScope.launch {
            repository.analyzeCorrections().fold(
                onSuccess = { response ->
                    suggestions = response.suggestions
                    selectedSuggestionIndices = response.suggestions.indices.toSet()
                    if (response.suggestions.isEmpty()) {
                        noticeMessage = "No taxonomy changes suggested from recent corrections."
                    }
                },
                onFailure = { error ->
                    errorMessage = error.message ?: "AI Advisor analysis failed."
                },
            )
            isAnalyzing = false
        }
    }

    fun toggleSuggestion(index: Int) {
        selectedSuggestionIndices = if (selectedSuggestionIndices.contains(index)) {
            selectedSuggestionIndices - index
        } else {
            selectedSuggestionIndices + index
        }
    }

    fun applySelectedSuggestions() {
        if (isApplying) return
        val chosen = suggestions.filterIndexed { index, _ -> selectedSuggestionIndices.contains(index) }
        if (chosen.isEmpty()) return

        applyRuleEdits(chosen, clearAdvisorList = true)
    }

    fun applySingleRuleEdit(suggestion: AdvisorSuggestion) {
        if (isApplying) return
        applyRuleEdits(listOf(suggestion), clearAdvisorList = false)
    }

    private fun applyRuleEdits(edits: List<AdvisorSuggestion>, clearAdvisorList: Boolean) {
        isApplying = true
        errorMessage = null
        noticeMessage = null

        viewModelScope.launch {
            repository.applySuggestions(edits).fold(
                onSuccess = { response ->
                    noticeMessage = "Applied ${response.applied} rule change(s) to FreshRSS taxonomy."
                    if (clearAdvisorList) {
                        suggestions = emptyList()
                        selectedSuggestionIndices = emptySet()
                    }
                    refresh()
                },
                onFailure = { error ->
                    errorMessage = error.message ?: "Failed to apply suggestions."
                },
            )
            isApplying = false
        }
    }
}
