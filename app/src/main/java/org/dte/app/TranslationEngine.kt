package org.dte.app

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.nl.translate.*
import com.google.mlkit.nl.languageid.LanguageIdentification
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TranslationEngine : AutoCloseable {
 private val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
 private val language = LanguageIdentification.getClient()
 private val translator = Translation.getClient(TranslatorOptions.Builder()
  .setSourceLanguage(TranslateLanguage.GERMAN).setTargetLanguage(TranslateLanguage.ENGLISH).build())
 private val mutex = Mutex()
 private var previous = ""
 private var translated = ""
 suspend fun prepare() { translator.downloadModelIfNeeded().await() }
 suspend fun process(image: InputImage): String? = mutex.withLock {
  val source = ocr.process(image).await().text.trim()
  if (source.isBlank()) return@withLock null
  if (source == previous) return@withLock translated
  if (language.identifyLanguage(source).await() != "de") return@withLock null
  val result = translator.translate(source).await()
  previous = source
  translated = result
  result
 }
 override fun close() { ocr.close(); language.close(); translator.close() }
}