package ca.territoirelibre.app.parametres

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Entrée de CHANGELOG.md. [date] : telle qu'elle est écrite. */
data class VersionPubliee(val numero: String, val date: String, val rubriques: List<Rubrique>) {
    /** Ce qui a changé, dans l'ordre du journal, sans les mises en garde. */
    fun principales(nombre: Int = 3): List<String> =
        rubriques.filter { it.titre != MISES_EN_GARDE }.flatMap { it.elements }.take(nombre)
}

data class Rubrique(val titre: String, val elements: List<String>)

private const val MISES_EN_GARDE = "À savoir"

private val TITRE_VERSION = Regex("""## (\S+) \((.+)\)""")

/** Lit le journal, de la version la plus récente à la plus ancienne. La tâche Gradle `copierNouveautes` en garantit le format. */
internal fun lireJournal(texte: String): List<VersionPubliee> {
    val versions = mutableListOf<VersionPubliee>()
    for (ligne in texte.lineSequence()) {
        val titre = TITRE_VERSION.matchEntire(ligne)
        val derniere = versions.lastOrNull()
        when {
            titre != null -> versions += VersionPubliee(titre.groupValues[1], titre.groupValues[2], emptyList())
            derniere == null -> Unit
            ligne.startsWith("### ") ->
                versions[versions.lastIndex] =
                    derniere.copy(rubriques = derniere.rubriques + Rubrique(ligne.removePrefix("### "), emptyList()))
            ligne.startsWith("- ") -> derniere.rubriques.lastOrNull()?.let { rubrique ->
                val complete = rubrique.copy(elements = rubrique.elements + ligne.removePrefix("- "))
                versions[versions.lastIndex] = derniere.copy(rubriques = derniere.rubriques.dropLast(1) + complete)
            }
        }
    }
    return versions
}

/** Journal inclus dans l'application, donc lisible hors ligne. */
suspend fun Context.lireNouveautes(): List<VersionPubliee> = withContext(Dispatchers.IO) {
    lireJournal(assets.open("nouveautes.md").bufferedReader().use { it.readText() })
}
