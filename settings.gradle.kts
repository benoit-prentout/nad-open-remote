pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" } // fetches JDK 17 when missing
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "nad-wifi-app"
include(":protocol", ":app")
