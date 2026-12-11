package com.careear.analyzer.data.resume

import android.content.Context
import android.net.Uri
import com.careear.analyzer.data.model.ResumeProfile
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.model.StoredResume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Keeps one résumé in the app's private files: a copy of the PDF and what was read from it. */
class ResumeStore(private val context: Context) {
    private val dir = File(context.filesDir, "resume").apply { mkdirs() }
    private val pdf = File(dir, "resume.pdf")
    private val data = File(dir, "resume.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _resume = MutableStateFlow(load())
    val resume: StateFlow<StoredResume?> = _resume.asStateFlow()

    private fun load(): StoredResume? = runCatching {
        data.takeIf { it.exists() }?.readText()?.let { json.decodeFromString(StoredResume.serializer(), it) }
    }.getOrNull()

    /** Reads [uri], keeps a copy of the file, and replaces the saved résumé (and its profile). */
    suspend fun import(uri: Uri, fileName: String): StoredResume = withContext(Dispatchers.IO) {
        val tmp = File(dir, "incoming.pdf")
        context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            ?: error("فایل باز نشد")
        val read = PdfTextExtractor.extract(context, Uri.fromFile(tmp))
        if (read.text.isBlank()) {
            tmp.delete()
            error("متنی در این PDF پیدا نشد؛ احتمالاً اسکن‌شده (تصویری) است.")
        }
        tmp.renameTo(pdf)
        StoredResume(fileName, read.pages, read.text, System.currentTimeMillis()).also(::write)
    }

    suspend fun setProfile(profile: ResumeProfile) = withContext(Dispatchers.IO) {
        _resume.value?.copy(profile = profile)?.let(::write)
    }

    suspend fun setReview(review: ResumeReview) = withContext(Dispatchers.IO) {
        _resume.value?.copy(review = review)?.let(::write)
    }

    suspend fun delete() = withContext(Dispatchers.IO) {
        pdf.delete(); data.delete()
        _resume.value = null
    }

    private fun write(r: StoredResume) {
        data.writeText(json.encodeToString(StoredResume.serializer(), r))
        _resume.value = r
    }
}
