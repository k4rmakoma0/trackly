plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.chaquopy)
}

android {
  namespace = "com.trackly.app"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.trackly.app"
    minSdk = 26
    targetSdk = 36
    versionCode = 3
    versionName = "1.1.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      abiFilters += listOf("arm64-v8a", "x86_64")
    }
  }

  signingConfigs {
    create("release") {
      val ksPath = System.getenv("TRACKLY_KEYSTORE_PATH")
      val ksPass = System.getenv("TRACKLY_KEYSTORE_PASSWORD")
      val kAlias = System.getenv("TRACKLY_KEY_ALIAS")
      val kPass = System.getenv("TRACKLY_KEY_PASSWORD")
      if (!ksPath.isNullOrBlank() && !ksPass.isNullOrBlank() && !kAlias.isNullOrBlank() && !kPass.isNullOrBlank()) {
        storeFile = file(ksPath)
        storePassword = ksPass
        keyAlias = kAlias
        keyPassword = kPass
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      val releaseConfig = signingConfigs.getByName("release")
      signingConfig = if (releaseConfig.storeFile != null) releaseConfig else signingConfigs.getByName("debug")
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

chaquopy {
  defaultConfig {
    version = "3.14"

    extractPackages("pykakasi", "certifi")

    val homebrewPy314 = file("/opt/homebrew/bin/python3.14")
    val usrLocalPy314 = file("/usr/local/bin/python3.14")
    when {
      homebrewPy314.exists() -> buildPython(homebrewPy314.absolutePath)
      usrLocalPy314.exists() -> buildPython(usrLocalPy314.absolutePath)
      else -> buildPython("python3.14")
    }

    pip {
      // Install pure-Python core runtime dependencies of spotDL 4.6.0 without native Rust/C++ wheels
      install("certifi")
      install("charset-normalizer")
      install("idna")
      install("urllib3")
      install("requests>=2.32.3")
      install("beautifulsoup4>=4.12.3")
      install("soupsieve")
      install("typing-extensions")
      install("mutagen>=1.47.0")
      install("yt-dlp>=2026.10.21")
      install("yt-dlp-ejs")
      install("ytmusicapi>=1.12.1")
      install("spotipy>=2.26.0")
      install("redis")
      install("rich>=13.9.4,<14")
      install("markdown-it-py")
      install("mdurl")
      install("pygments")
      install("python-slugify>=8.0.4,<9")
      install("text-unidecode")
      install("Unidecode")
      install("platformdirs>=4.3.6")
      install("pykakasi>=2.3.0")
      install("jaconv")
      install("deprecated")
      install("wrapt")
      install("dacite>=1.8.1")
      install("python-dateutil")
      install("six")
      install("tzdata")
      install("colorama")
      install("readerwriterlock")
      install("validators")
      install("pyotp")
      install("websockets==14.2")

      // Packages that declare optional native transitive deps (pydantic-core / rapidfuzz / curl_cffi / pymongo)
      // satisfied cleanly by our pure-Python shims under app/src/main/python/
      options("--no-deps")
      install("spotapi==1.2.8")
      install("spotipyfree==1.9.15")
      install("syncedlyrics==1.0.1")
      install("soundcloud-v2==1.7.0")
      install("spotdl==4.6.0")
    }
  }
}

kotlin {
  jvmToolchain(17)
}

val releaseVersionName = android.defaultConfig.versionName ?: "1.0.0"

val exportNamedReleaseApk by tasks.registering(Copy::class) {
  from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
  into(layout.buildDirectory.dir("outputs/release"))
  rename("app-release\\.apk", "trackly_v$releaseVersionName.apk")
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
  finalizedBy(exportNamedReleaseApk)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.documentfile)

  // Lifecycle & Coroutines
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)

  // Persistence
  implementation(libs.androidx.datastore.preferences)

  // Compose & Material 3 Expressive
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.graphics.shapes)

  // Artwork loading
  implementation(libs.coil.compose)
  implementation(libs.coil.network.okhttp)

  // In-process native FFmpegKit compiled with 16KB page alignment (Android 15/16/17 compatible)
  implementation(libs.ffmpeg.kit)

  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)

  // Tests
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
