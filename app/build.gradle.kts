plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "ca.territoirelibre.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "ca.territoirelibre.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 7
        versionName = "0.1.6"
    }

    buildTypes {
        debug {
            // Paquets servis par outils/servir-paquets.py, après « adb reverse tcp:8765 tcp:8765 ».
            buildConfigField("String", "ADRESSE_MANIFESTE", "\"http://localhost:8765/manifest.json\"")
        }
        release {
            buildConfigField(
                "String",
                "ADRESSE_MANIFESTE",
                "\"https://github.com/genu27/territoire-libre/releases/download/donnees/manifest.json\"",
            )
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // Écarte les traductions inutilisées des bibliothèques.
        localeFilters += listOf("fr", "fr-rCA")
    }

    lint {
        // Timber n'est présent que parce que MapLibre en dépend.
        disable += "LogNotTimber"
    }
}

ksp {
    // Structure de chaque version de la base des points, à garder dans git pour écrire et vérifier les migrations.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.maplibre)
    implementation(libs.work.runtime)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    implementation(libs.xz)

    ksp(libs.room.compiler)

    testImplementation(libs.junit)
}
