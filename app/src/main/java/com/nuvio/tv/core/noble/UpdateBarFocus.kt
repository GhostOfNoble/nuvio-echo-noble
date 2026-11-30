package com.nuvio.tv.core.noble

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

/**
 * Noble fork: lets Home send focus up to the "update available" bar. The bar sits above Home, outside its layout, so
 * Up on the hero had no way to reach it. The bar says when it shows and attaches [requester] to its main button.
 */
object UpdateBarFocus {
    var visible by mutableStateOf(false)
    val requester = FocusRequester()

    /** Moves focus to the bar's button; false when the bar isn't showing. */
    fun focus(): Boolean = visible && runCatching { requester.requestFocus() }.isSuccess
}
