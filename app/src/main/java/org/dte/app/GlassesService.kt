package org.dte.app

import android.app.*
import android.content.Intent
import android.os.IBinder
import android.graphics.ImageDecoder
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.core.selectors.SpecificDeviceSelector
import com.meta.wearable.dat.core.types.DeviceIdentifier
import com.meta.wearable.dat.core.types.DeviceCompatibility
import com.meta.wearable.dat.core.types.LinkState
import com.meta.wearable.dat.core.types.RegistrationState
import com.meta.wearable.dat.core.session.DeviceSession
import com.meta.wearable.dat.core.session.DeviceSessionState
import com.meta.wearable.dat.camera.Camera
import com.meta.wearable.dat.camera.addCamera
import com.meta.wearable.dat.camera.removeCamera
import com.meta.wearable.dat.camera.types.*
import com.meta.wearable.dat.display.Display
import com.meta.wearable.dat.display.addDisplay
import com.meta.wearable.dat.display.types.DisplayState
import com.meta.wearable.dat.display.views.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class GlassesService : Service() {
 companion object { val connectionStatus = kotlinx.coroutines.flow.MutableStateFlow("Stopped") }
 private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
 private val engine = TranslationEngine()
 private var session: DeviceSession? = null
 private var camera: Camera? = null
 private var display: Display? = null
 private var busy = false
 private var started = false
 override fun onBind(intent: Intent?): IBinder? = null
 private fun status(message: String) {
  connectionStatus.value = message
  Log.i("DTE", message)
  getSystemService(NotificationManager::class.java).notify(1, notification(message))
 }
 private fun notification(message: String): Notification {
  val stop = PendingIntent.getService(this, 1, Intent(this, GlassesService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
  return Notification.Builder(this,"dte").setSmallIcon(R.drawable.ic_dte).setContentTitle("DTE glasses").setContentText(message).setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
 }
 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  if(intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
  getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("dte","Glasses translation",NotificationManager.IMPORTANCE_LOW))
  startForeground(1,notification("Connecting"))
  if(!started) { started=true; scope.launch { try { connect() } catch(e: CancellationException) { throw e } catch(e: Exception) { status(e.message ?: "Connection failed") } } }
  return START_NOT_STICKY
 }
 private suspend fun connect() {
  status("Preparing offline model")
  engine.prepare()
  status("Creating device session")
  status("Waiting for Meta registration")
  if(withTimeoutOrNull(30000) { Wearables.registrationState.first { it == RegistrationState.REGISTERED } } == null) { status("Meta registration incomplete. Connect Meta glasses first."); return }
  status("Looking for connected display glasses")
  val id = withTimeoutOrNull(30000) {
   var candidate: DeviceIdentifier? = null
   while(candidate == null) {
    for(deviceId in Wearables.devices.value) {
     val device = Wearables.devicesMetadata[deviceId]?.value ?: continue
     if(device.linkState == LinkState.CONNECTED && device.isDisplayCapable() && device.compatibility != DeviceCompatibility.DEVICE_UPDATE_REQUIRED) {
      candidate=deviceId
      status("Selected "+device.name.orEmpty())
      break
     }
    }
    if(candidate==null) delay(500)
   }
   candidate
  } ?: run { status("No compatible connected display glasses found"); return }
  val s = Wearables.createSession(SpecificDeviceSelector(id)).fold(onSuccess={it},onFailure={error,_->status(error.description);null}) ?: return
  session=s
  scope.launch { s.errors.collect { status(it.description) } }
  scope.launch { s.state.collect { status("Device session: $it") } }
  s.start()
  withTimeoutOrNull(30000) { s.state.first { it == DeviceSessionState.STARTED } } ?: run { status("Device session timed out. Check glasses connection and developer mode."); return }
  status("Attaching native display")
  val d=s.addDisplay().fold(onSuccess={it},onFailure={error,_->status(error.description);null}) ?: return
  display=d
  scope.launch { d.state.collect { status("Display: $it") } }
  withTimeoutOrNull(30000) { d.state.first { it == DisplayState.STARTED } } ?: run { status("Display did not start within 30 seconds."); return }
  render("Look at German text and select Translate.")
  status("Ready")
 }
 private suspend fun render(message:String) {
  display?.sendContent {
   flexBox(gap=12,padding=16) {
    text(message,style=TextStyle.HEADING)
    button(label="Translate",style=ButtonStyle.PRIMARY,onClick={ scope.launch { capture() } })
   }
  }?.onFailure { error,_->status("Display content: "+error.description) }
 }
 private suspend fun capture() {
  if(busy) return
  busy=true
  try {
   render("Reading…")
   val s=session ?: return
   var failure = "Camera unavailable"
   val c=s.addCamera(StreamConfiguration(videoQuality=VideoQuality.MEDIUM,frameRate=24)).fold(onSuccess={it},onFailure={error,_->failure=error.description;null})
   if(c==null) { render(failure); return }
   camera=c
   var ready=true
   c.stream.start().onFailure { error,_-> ready=false; failure=error.description }
   if(!ready) { render(failure); return }
   withTimeout(15000) { c.stream.videoStream.first() }
   val photo=c.stream.capturePhoto().fold(onSuccess={it},onFailure={error,_->failure=error.description;null})
   if(photo==null) { render(failure); return }
   run {
    val bitmap=when(photo) {
     is PhotoData.Bitmap -> photo.bitmap
     is PhotoData.HEIC -> ImageDecoder.decodeBitmap(ImageDecoder.createSource(photo.data.duplicate())) { decoder,_,_-> decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE }
    }
    val result=engine.process(InputImage.fromBitmap(bitmap,0))
    render(result ?: "No German text detected.")
   }
  } catch(e: CancellationException) { throw e } catch(e:Exception) { render(e.message ?: "Translation failed") }
  finally { if(camera!=null) { session?.removeCamera(); camera=null }; busy=false }
 }
 override fun onDestroy() { connectionStatus.value="Stopped"; scope.cancel(); session?.stop(); engine.close(); super.onDestroy() }
}
