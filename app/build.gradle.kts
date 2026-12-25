import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose"); id("io.github.takahirom.roborazzi") }
android {
    namespace = "io.github.benoit_prentout.nadremote"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { applicationId = "io.github.benoit_prentout.nadremote"; minSdk = 26; targetSdk = 35; versionCode = 5; versionName = "0.2.1" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    // Release signing: keystore lives outside the repository (~/.config/nad-wifi-app/keystore.properties).
    val ks = Properties().apply { File(System.getProperty("user.home"), ".config/nad-wifi-app/keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
    signingConfigs { if (ks.isNotEmpty()) create("release") { storeFile = file(ks["storeFile"] as String); storePassword = ks["storePassword"] as String; keyAlias = ks["keyAlias"] as String; keyPassword = ks["keyPassword"] as String } }
    // The debug build installs next to the signed release, so a test never touches the everyday app.
    buildTypes { debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }; release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")); if (ks.isNotEmpty()) signingConfig = signingConfigs.getByName("release") } }
    buildFeatures { compose = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}
dependencies {
    implementation(project(":protocol"))
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.1")
    // Tests only: Compose on the JVM, and screenshots (./gradlew :app:recordRoborazziDebug)
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
