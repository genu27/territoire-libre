buildscript {
    dependencies {
        // AGP compile le Kotlin lui-même : cette ligne fixe la version du compilateur.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
