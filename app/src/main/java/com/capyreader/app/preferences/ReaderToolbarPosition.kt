package com.capyreader.app.preferences

import com.capyreader.app.R

enum class ReaderToolbarPosition {
    BOTTOM,
    TOP;

    val translationKey: Int
        get() = when (this) {
            BOTTOM -> R.string.reader_toolbar_position_bottom
            TOP -> R.string.reader_toolbar_position_top
        }

    companion object {
        val default
            get() = BOTTOM
    }
}
