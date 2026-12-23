package com.temizetiket.app.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/** Cihaz içi OCR (ML Kit, Latin alfabesi; ğ, ş, ı, ö, ü, ç tanınır). İnternet gerekmez. */
object LabelOcr {
    suspend fun read(context: Context, uri: Uri): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val image = InputImage.fromFilePath(context, uri)
            recognizer.process(image).await().text
        } finally {
            recognizer.close()
        }
    }
}
