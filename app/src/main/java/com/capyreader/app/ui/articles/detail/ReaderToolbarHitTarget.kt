package com.capyreader.app.ui.articles.detail

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Keeps taps on toolbar surfaces from hit-testing through to the reader underneath. */
internal fun Modifier.readerToolbarHitTarget(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
        }
    }
}
