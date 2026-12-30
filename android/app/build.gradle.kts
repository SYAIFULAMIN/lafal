import javax.inject.Inject

plugins { id("com.android.application") version "9.1.1" }

android {
  namespace = "com.syaifulamin.cerminbicara"
  compileSdk = 36
  defaultConfig {
    // Tidak bisa diganti lagi setelah terbit di Play Store
    applicationId = "com.syaifulamin.cerminbicara"
    minSdk = 29
    targetSdk = 36
    // Naikkan versionCode setiap kali mengunggah ke Play Store
    versionCode = 1
    versionName = "1.0.0"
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
    release { if (unggah != null) signingConfig = signingConfigs.getByName("unggah") }
  }
}

// Salin berkas web dari akar repo ke dalam aplikasi, jadi kodenya hanya ada di satu tempat.
abstract class SalinWeb : DefaultTask() {
  @get:InputFiles abstract val web: ConfigurableFileCollection
  @get:Internal abstract val akar: DirectoryProperty
  @get:OutputDirectory abstract val hasil: DirectoryProperty
  @get:Inject abstract val fs: FileSystemOperations
  @TaskAction fun salin() {
    fs.sync {
      from(akar) { include("index.html", "privasi.html", "*.js", "vendor/**") }
      into(hasil)
    }
  }
}
val salinWeb = tasks.register<SalinWeb>("salinWeb") {
  val repo = rootProject.layout.projectDirectory.dir("..")
  akar.set(repo)
  web.from(repo.asFileTree.matching { include("index.html", "privasi.html", "*.js", "vendor/**") })
}
androidComponents {
  onVariants { it.sources.assets?.addGeneratedSourceDirectory(salinWeb, SalinWeb::hasil) }
}
