package org.dte.app

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.*

class MainActivity : Activity() {
 private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
 private val engine = TranslationEngine()
 private lateinit var output: TextView
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,48,32,32); setBackgroundColor(Color.rgb(16,23,19)) }
  fun label(value: String, size: Float) = TextView(this).apply { text=value; textSize=size; setTextColor(Color.rgb(166,239,183)) }
  layout.addView(label("DTE",36f))
  layout.addView(label("Deutsch to English",18f))
  layout.addView(label("Development preview • photo translation only",14f))
  output=label("Download the offline model to begin.",20f)
  val button=Button(this).apply { text="Prepare offline model"; setOnClickListener {
   scope.launch { try { engine.prepare(); output.text="Ready. Select a German text image." } catch(e: Exception) { output.text=e.message ?: "Model download failed" } }
  } }
  layout.addView(button)
  layout.addView(Button(this).apply { text="Select test image"; setOnClickListener {
   startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="image/*"; addCategory(Intent.CATEGORY_OPENABLE) }, 1)
  } })
  layout.addView(output)
  setContentView(layout)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=1 || resultCode!=RESULT_OK) return
  val uri=data?.data ?: return
  scope.launch { try { output.text="Processing…"; engine.prepare(); output.text=engine.process(InputImage.fromFilePath(this@MainActivity,uri)) ?: "No German text detected." } catch(e:Exception) { output.text=e.message ?: "Translation failed" } }
 }
 override fun onDestroy() { scope.cancel(); engine.close(); super.onDestroy() }
}