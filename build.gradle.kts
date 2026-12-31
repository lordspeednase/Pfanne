plugins {
    id("com.android.application") version "9.4.1" apply false
    // AGP 9 compiles Kotlin itself; this plugin sets the Kotlin and Compose compiler version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
