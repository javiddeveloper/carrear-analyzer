package com.careear.analyzer.ui.resume

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.careear.analyzer.data.resume.PdfTextExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ResumeState {
    data object Empty : ResumeState
    data class Reading(val fileName: String) : ResumeState
    data class Read(val fileName: String, val pages: Int, val text: String) : ResumeState
    data class Failed(val fileName: String, val message: String) : ResumeState
}

/** Prototype: turns a résumé PDF into text on the device. */
class ResumeViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<ResumeState>(ResumeState.Empty)
    val state: StateFlow<ResumeState> = _state.asStateFlow()

    fun open(uri: Uri) {
        val name = displayName(uri)
        _state.value = ResumeState.Reading(name)
        viewModelScope.launch {
            _state.value = withContext(Dispatchers.IO) {
                val started = System.currentTimeMillis()
                runCatching { PdfTextExtractor.extract(app, uri) }.fold(
                    onSuccess = { r ->
                        Log.i(TAG, "$name: ${r.pages} pages, ${r.text.length} chars in ${System.currentTimeMillis() - started} ms")
                        if (r.text.isBlank()) ResumeState.Failed(name, "متنی در این PDF پیدا نشد؛ احتمالاً اسکن‌شده (تصویری) است.")
                        else ResumeState.Read(name, r.pages, r.text)
                    },
                    onFailure = { e ->
                        Log.w(TAG, "reading $name failed", e)
                        ResumeState.Failed(name, "خواندن فایل ممکن نشد: ${e.message ?: e.javaClass.simpleName}")
                    },
                )
            }
        }
    }

    private fun displayName(uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment.orEmpty()

    private companion object {
        const val TAG = "ResumePdf"
    }
}
