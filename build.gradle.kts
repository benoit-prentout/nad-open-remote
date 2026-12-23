plugins {
    id("com.android.application") version "9.5.3" apply false // compiles Kotlin itself, with the version below
    id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("io.github.takahirom.roborazzi") version "1.82.0" apply false
}
