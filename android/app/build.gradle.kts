plugins {
  id("com.android.application") version "9.1.1"
  id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
  id("io.github.takahirom.roborazzi") version "1.85.0"
}

android {
  namespace = "com.syaifulamin.cerminbicara"
  compileSdk { version = release(37) { minorApiLevel = 0 } }
  defaultConfig {
    // Tidak bisa diganti lagi setelah terbit di Play Store
    applicationId = "com.syaifulamin.cerminbicara"
    minSdk = 29
    targetSdk = 36
    // Naikkan versionCode setiap kali mengunggah ke Play Store
    versionCode = 3
    versionName = "2.0.1"
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
  }
  val unggah = System.getenv("KEYSTORE_PATH")
  val coba = System.getenv("DEBUG_KEYSTORE_PATH")
  signingConfigs {
    if (unggah != null) create("unggah") {
      storeFile = file(unggah)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS")
      keyPassword = System.getenv("STORE_PASSWORD")
    }
    // Kunci tetap untuk APK percobaan, supaya versi baru bisa menimpa versi lama
    if (coba != null) getByName("debug") {
      storeFile = file(coba)
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (unggah != null) signingConfig = signingConfigs.getByName("unggah")
    }
  }
  buildFeatures { compose = true }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

// Model pelacak wajah dipakai bersama situs, jadi berkasnya hanya ada di satu tempat.
abstract class SalinModel : DefaultTask() {
  @get:InputFile abstract val model: RegularFileProperty
  @get:OutputDirectory abstract val hasil: DirectoryProperty
  @TaskAction fun salin() { model.get().asFile.copyTo(hasil.file("face_landmarker.task").get().asFile, true) }
}
val salinModel = tasks.register<SalinModel>("salinModel") { model.set(rootProject.layout.projectDirectory.file("../vendor/face_landmarker.task")) }
androidComponents { onVariants { it.sources.assets?.addGeneratedSourceDirectory(salinModel, SalinModel::hasil) } }

dependencies {
  implementation(platform("androidx.compose:compose-bom:2026.12.00"))
  implementation("androidx.compose.material3:material3")
  implementation("androidx.activity:activity-compose:1.13.1")
  implementation("androidx.core:core-ktx:1.18.0")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
  implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
  implementation("androidx.navigation:navigation-compose:2.10.2")
  implementation("androidx.camera:camera-camera2:1.7.0")
  implementation("androidx.camera:camera-lifecycle:1.7.0")
  implementation("androidx.camera:camera-video:1.7.0")
  implementation("androidx.camera:camera-view:1.7.0")
  // WorkManager dibawa pustaka ini, tidak dipakai aplikasi, dan membuat versi rilis tertutup saat dibuka.
  implementation("com.google.mediapipe:tasks-vision:1.5.0") { exclude(group = "androidx.work") }
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.robolectric:robolectric:4.18.1")
  testImplementation("androidx.compose.ui:ui-test-junit4")
  testImplementation("io.github.takahirom.roborazzi:roborazzi:1.85.0")
  testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.85.0")
  debugImplementation("androidx.compose.ui:ui-test-manifest")
}
