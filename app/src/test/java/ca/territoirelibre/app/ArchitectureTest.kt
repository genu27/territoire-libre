package ca.territoirelibre.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Deux paquets qui s'importent l'un l'autre ne peuvent plus être compris ni modifiés séparément. */
class ArchitectureTest {
    /** Cercles connus. En défaire un, puis le retirer d'ici; ne pas en ajouter. */
    private val acceptes = setOf(
        "conditions" to "parametres", "donnees" to "parametres", "points" to "statut",
    )

    private val dependances = run {
        val racine = File("src/main/java/ca/territoirelibre/app")
        val importation = Regex("^import ca\\.territoirelibre\\.app\\.([a-z]+)\\.", RegexOption.MULTILINE)
        racine.listFiles { fichier -> fichier.isDirectory }!!.associate { paquet ->
            val sources = paquet.walk().filter { it.extension == "kt" }
            paquet.name to sources.flatMap { importation.findAll(it.readText()) }.map { it.groupValues[1] }.toSet() - paquet.name
        }
    }

    @Test
    fun `les paquets de base ne dependent d'aucun autre`() {
        for (paquet in listOf("geo", "territoire")) assertEquals(paquet, emptySet<String>(), dependances.getValue(paquet))
    }

    @Test
    fun `aucun nouveau cercle entre deux paquets`() {
        val cercles = dependances.flatMap { (a, vus) ->
            vus.filter { b -> a < b && a in dependances[b].orEmpty() }.map { b -> a to b }
        }.toSet()
        assertEquals(acceptes, cercles)
    }
}
