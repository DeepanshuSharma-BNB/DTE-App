plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "org.dte.app"
 compileSdk = 36
 defaultConfig { applicationId = "org.dte.app"; minSdk = 29; targetSdk = 36; versionCode = 2; versionName = "0.2.0" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies {
 implementation("androidx.activity:activity:1.10.1")
 implementation("com.google.mlkit:text-recognition:16.0.1")
 implementation("com.google.mlkit:translate:17.0.3")
 implementation("com.google.mlkit:language-id:17.0.6")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
 implementation("com.meta.wearable:mwdat-core:1.1.0")
 implementation("com.meta.wearable:mwdat-camera:1.1.0")
 implementation("com.meta.wearable:mwdat-display:1.1.0")
}