package com.careear.analyzer.data.resume

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition

/** Reads the text layer of a PDF on the device; scanned PDFs have none. */
object PdfTextExtractor {
    data class Result(val text: String, val pages: Int)

    fun extract(context: Context, uri: Uri): Result {
        PDFBoxResourceLoader.init(context.applicationContext)
        val input = context.contentResolver.openInputStream(uri) ?: error("فایل باز نشد")
        return input.use {
            PDDocument.load(it).use { doc ->
                // Position order keeps columns and right-to-left lines in reading order.
                val stripper = RtlLigatureStripper().apply { sortByPosition = true }
                Result(ResumeText.normalize(stripper.getText(doc)), doc.numberOfPages)
            }
        }
    }

    /**
     * Keeps «لا» in order. Fonts draw it as one ligature glyph. PDFBox reverses right-to-left
     * lines letter by letter and only afterwards splits such a glyph into its letters, which
     * turns «لا» into «ال» («تحصیلات» → «تحصیالت»). So the ligature is split here, with its
     * letters already reversed, and the line reversal puts them back in order.
     */
    private class RtlLigatureStripper : PDFTextStripper() {
        override fun processTextPosition(text: TextPosition) {
            val letters = ResumeText.ligatureLetters(text.unicode)
            if (letters == null) return super.processTextPosition(text)
            super.processTextPosition(
                TextPosition(
                    text.rotation, text.pageWidth, text.pageHeight, text.textMatrix,
                    text.endX, text.endY, text.height, text.individualWidths.firstOrNull() ?: text.width,
                    text.widthOfSpace, letters.reversed(), text.characterCodes, text.font,
                    text.fontSize, text.fontSizeInPt.toInt(),
                ),
            )
        }
    }
}
