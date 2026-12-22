package com.capyreader.app.ui.articles.topics

import com.jocmp.capy.accounts.reader.topics.ArticleTopicDetails

/**
 * Applies a topic change made outside the topic sheet, such as from the labels sheet.
 *
 * The recorded feedback described the previous topics, so its kind is cleared. The note is kept
 * because confirming sends it back to the server.
 */
internal fun ArticleTopicDetails.withLocalTopics(topics: List<String>): ArticleTopicDetails {
    if (hasSameTopics(topics, currentTopics)) {
        return this
    }

    return copy(
        currentTopics = topics,
        feedback = feedback?.copy(kind = ""),
    )
}

internal fun hasSameTopics(first: List<String>, second: List<String>): Boolean {
    return first.map { it.lowercase() }.toSet() == second.map { it.lowercase() }.toSet()
}
