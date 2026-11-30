package org.dte.app

import androidx.activity.ComponentActivity
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.core.types.Permission
import com.meta.wearable.dat.core.types.PermissionStatus
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
 private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
 private val engine = TranslationEngine()
 private val cameraPermission = registerForActivityResult(Wearables.RequestPermissionContract()) { result ->
  result.onSuccess { if(it == PermissionStatus.Granted) launchGlasses() else output.text="Camera permission denied" }
   .onFailure { error,_->output.text=error.description }
 }
 private fun launchGlasses() {
  startForegroundService(Intent(this,GlassesService::class.java))
  output.text="Connecting to glasses…"
 }
 companion object { private var initialized=false }
 private fun initialize() {
  if(initialized) return
  Wearables.initialize(applicationContext).onSuccess { initialized=true }.onFailure { error,_->output.text=error.description }
 }
 private lateinit var output: TextView
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,48,32,32); setBackgroundColor(Color.rgb(16,23,19)) }
  fun label(value: String, size: Float) = TextView(this).apply { text=value; textSize=size; setTextColor(Color.rgb(166,239,183)) }
  layout.addView(label("DTE",36f))
  layout.addView(label("Deutsch to English",18f))
  layout.addView(label("Glasses translation • developer preview",14f))
  output=label("Download the offline model to begin.",20f)
  val button=Button(this).apply { text="Prepare offline model"; setOnClickListener {
   scope.launch { try { engine.prepare(); output.text="Ready. Select a German text image." } catch(e: Exception) { output.text=e.message ?: "Model download failed" } }
  } }
  layout.addView(button)
  layout.addView(Button(this).apply { text="Select test image"; setOnClickListener {
   startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="image/*"; addCategory(Intent.CATEGORY_OPENABLE) }, 1)
  } })
  layout.addView(Button(this).apply { text="Connect Meta glasses"; setOnClickListener {
   if(Build.VERSION.SDK_INT>=31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) {
    requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT),20)
   } else { initialize(); Wearables.startRegistration(this@MainActivity) }
  } })
  layout.addView(Button(this).apply { text="Start glasses translation"; setOnClickListener {
   initialize()
   scope.launch {
    Wearables.checkPermissionStatus(Permission.CAMERA).onSuccess {
     if(it==PermissionStatus.Granted) launchGlasses() else cameraPermission.launch(Permission.CAMERA)
    }.onFailure { error,_->output.text=error.description }
   }
  } })
  layout.addView(Button(this).apply { text="Stop glasses"; setOnClickListener { stopService(Intent(this@MainActivity,GlassesService::class.java)) } })
  layout.addView(output)
  val connection=label("Glasses: stopped",16f)
  layout.addView(connection)
  setContentView(layout)
  scope.launch { GlassesService.connectionStatus.collect { connection.text="Glasses: $it" } }
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),21)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=1 || resultCode!=RESULT_OK) return
  val uri=data?.data ?: return
  scope.launch { try { output.text="Processing…"; engine.prepare(); output.text=engine.process(InputImage.fromFilePath(this@MainActivity,uri)) ?: "No German text detected." } catch(e:Exception) { output.text=e.message ?: "Translation failed" } }
 }
 override fun onDestroy() { scope.cancel(); engine.close(); super.onDestroy() }
}