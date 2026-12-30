import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Créé par outils/creer-cle.sh et jamais versionné. Sans lui, l'APK de publication n'est pas signé.
val signature = providers.fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
    .asText.map { texte -> Properties().apply { load(texte.reader()) } }

android {
    namespace = "ca.territoirelibre.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "ca.territoirelibre.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 43
        versionName = "0.1.42"
    }

    signingConfigs {
        if (signature.isPresent) {
            create("publication") {
                storeFile = file(signature.get().getProperty("fichier"))
                storePassword = signature.get().getProperty("motDePasse")
                keyAlias = signature.get().getProperty("alias")
                keyPassword = signature.get().getProperty("motDePasse")
            }
        }
    }

    // Un APK par type de processeur : la bibliothèque de carte est ainsi incluse une seule fois.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
        }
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
            signingConfig = signingConfigs.findByName("publication")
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

    packaging {
        // L'APK vient de GitHub, qui ne compresse rien : la bibliothèque de carte y passe de 11 à 4 Mo.
        jniLibs.useLegacyPackaging = true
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

/**
 * Copie dans l'application les entrées récentes de CHANGELOG.md, que « Nouveautés » lit avec `lireJournal`.
 * Arrête la construction si une ligne n'est ni un titre ni un élément de liste, ou si une version à publier n'a pas d'entrée.
 */
abstract class CopierNouveautes : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val journal: RegularFileProperty

    @get:Input
    abstract val version: Property<String>

    @get:Input
    abstract val publication: Property<Boolean>

    @get:OutputDirectory
    abstract val dossier: DirectoryProperty

    @TaskAction
    fun copier() {
        val entrees = journal.get().asFile.readText().split(Regex("(?m)^(?=## )")).drop(1).take(ENTREES)
        for (ligne in entrees.flatMap { it.lines() }) {
            if (ligne.isNotBlank() && FORMAT.none { it.matches(ligne) } || INTERDITS.any { it in ligne }) {
                throw GradleException("CHANGELOG.md : seuls les titres et les listes sans mise en forme sont lus : $ligne")
            }
        }
        if (publication.get() && entrees.firstOrNull()?.startsWith("## ${version.get()} (") != true) {
            throw GradleException("CHANGELOG.md : la première entrée doit être celle de la version ${version.get()}.")
        }
        dossier.get().file("nouveautes.md").asFile.writeText(entrees.joinToString(""))
    }

    private companion object {
        const val ENTREES = 10
        val FORMAT = listOf(Regex("""## \d+\.\d+\.\d+ \(.+\)"""), Regex("### .+"), Regex("- .+"))
        val INTERDITS = listOf("**", "`", "](")
    }
}

androidComponents {
    onVariants { variante ->
        val nom = variante.name.replaceFirstChar { it.uppercase() }
        val tache = tasks.register<CopierNouveautes>("copierNouveautes$nom") {
            journal = rootProject.layout.projectDirectory.file("CHANGELOG.md")
            version = android.defaultConfig.versionName
            publication = variante.buildType == "release"
        }
        variante.sources.assets?.addGeneratedSourceDirectory(tache, CopierNouveautes::dossier)
    }
}

// Fichiers lus par CodesPartagesTest, NouveautesTest et ArchitectureTest : sans eux, Gradle reprendrait un ancien résultat.
tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("outils/paquets/codes.json")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("CHANGELOG.md")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("src/main/java").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("src/main/res/values/strings.xml").withPathSensitivity(PathSensitivity.RELATIVE)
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
