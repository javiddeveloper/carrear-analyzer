package com.careear.analyzer.data.resume

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.careear.analyzer.data.model.StoredResume
import com.careear.analyzer.data.profiles.ProfileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Reads a PDF the user picked and hands its text and a copy of the file to [ResumeStore]. */
class ResumeImporter(private val context: Context, private val store: ResumeStore) {

    suspend fun add(uri: Uri, category: ProfileCategory, title: String = ""): StoredResume {
        val (tmp, read, name) = read(uri)
        return store.addPdf(name, read.pages, read.text, tmp, category, title)
    }

    /** A new PDF for an existing résumé; its old profile is dropped. */
    suspend fun replace(id: String, uri: Uri): StoredResume? {
        val (tmp, read, name) = read(uri)
        return store.replaceText(id, read.text, name, read.pages, tmp)
    }

    private suspend fun read(uri: Uri): Triple<File, PdfTextExtractor.Result, String> = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "incoming-resume.pdf")
        context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            ?: error("فایل باز نشد")
        val read = PdfTextExtractor.extract(context, Uri.fromFile(tmp))
        if (read.text.isBlank()) {
            tmp.delete()
            error("متنی در این PDF پیدا نشد؛ احتمالاً اسکن‌شده (تصویری) است. متن رزومه را کپی کنید و «رزومهٔ متنی» بسازید.")
        }
        Triple(tmp, read, displayName(uri))
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "resume.pdf"
}
