package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.ShareBackground
import com.jhw.noorquran.domain.entities.ShareContent
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.utils.SerializingHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ShareCardUiState(
    val text: ShareText? = null,
    val background: ShareBackground = ShareBackground.FAJR,
    val format: ShareFormat = ShareFormat.SQUARE,
    val content: ShareContent = ShareContent.BOTH,
) {
    /** Arabic only or meaning only makes sense only when both are there. */
    val canChooseContent: Boolean get() = text != null && text.arabic.isNotBlank() && text.meaning.isNotBlank()
}

/** The choices of one picture. The drawing itself is the screen's, off the main thread. */
class ShareCardViewModel(private val savedState: SavedStateHandle) : ViewModel() {

    private val _state = MutableStateFlow(
        ShareCardUiState(
            text = savedState.get<String>(KEY_TEXT)?.let { SerializingHelper.fromJson<ShareText>(it) },
            background = savedState.get<String>(KEY_BACKGROUND)?.let(ShareBackground::valueOf) ?: ShareBackground.FAJR,
            format = savedState.get<String>(KEY_FORMAT)?.let(ShareFormat::valueOf) ?: ShareFormat.SQUARE,
            content = savedState.get<String>(KEY_CONTENT)?.let(ShareContent::valueOf) ?: ShareContent.BOTH,
        )
    )
    val state = _state.asStateFlow()

    fun choose(background: ShareBackground) {
        savedState[KEY_BACKGROUND] = background.name
        _state.update { it.copy(background = background) }
    }

    fun choose(format: ShareFormat) {
        savedState[KEY_FORMAT] = format.name
        _state.update { it.copy(format = format) }
    }

    fun choose(content: ShareContent) {
        savedState[KEY_CONTENT] = content.name
        _state.update { it.copy(content = content) }
    }

    companion object {
        const val KEY_TEXT = "text"
        private const val KEY_BACKGROUND = "background"
        private const val KEY_FORMAT = "format"
        private const val KEY_CONTENT = "content"
    }
}
