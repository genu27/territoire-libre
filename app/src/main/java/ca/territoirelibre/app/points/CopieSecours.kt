package ca.territoirelibre.app.points

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.CRC32

private const val SIGNATURE = 0x544C5053 // « TLPS »

/** À augmenter si la structure change. [decoder] doit continuer à lire les anciennes copies. */
private const val VERSION = 3

/** Copie faite avant l'ajout des zones. */
private const val VERSION_SANS_ZONES = 1

/** Dernière copie faite avant l'ajout des icônes. */
private const val VERSION_SANS_ICONES = 2

data class ContenuPoints(
    val groupes: List<Groupe>,
    val points: List<PointInteret>,
    val zones: List<Zone> = emptyList(),
)

/**
 * Copie des points d'intérêt et des zones dans l'espace privé de l'application. Android efface une base de données
 * endommagée : la copie permet alors de la rétablir. Elle ne quitte jamais l'appareil et disparaît avec
 * l'application. [dossier] n'est lu que hors du fil principal.
 */
class CopieSecours(dossier: () -> File) {
    private val fichier by lazy { File(dossier(), "points.copie") }
    private val fichierAvis by lazy { File(dossier(), "points.avis") }

    private val avisModifiable = MutableStateFlow<Int?>(null)

    /** Nombre de points et de zones rétablis dont l'utilisateur n'a pas encore été prévenu, ou [ILLISIBLE]. */
    val avis: StateFlow<Int?> = avisModifiable.asStateFlow()

    /** Ne remplace jamais la copie par une liste vide, qui peut venir d'une base perdue. */
    @Throws(IOException::class)
    fun enregistrer(contenu: ContenuPoints) {
        if (contenu.groupes.isEmpty() && contenu.points.isEmpty() && contenu.zones.isEmpty()) return
        val octets = encoder(contenu)
        if (fichier.exists() && fichier.readBytes().contentEquals(octets)) return
        // L'ancienne copie reste intacte tant que la nouvelle n'est pas entièrement écrite.
        val temporaire = File(fichier.path + ".tmp")
        FileOutputStream(temporaire).use {
            it.write(octets)
            it.fd.sync()
        }
        if (!temporaire.renameTo(fichier)) throw IOException("Copie non remplacée")
    }

    /** Nul si aucune copie n'existe. */
    @Throws(IOException::class)
    fun lire(): ContenuPoints? = if (fichier.exists()) decoder(fichier.readBytes()) else null

    /** Retient l'avis jusqu'à ce que l'utilisateur le ferme, même si l'application s'arrête avant. */
    fun signaler(nombre: Int) {
        try {
            fichierAvis.writeText("$nombre")
        } catch (_: IOException) {
            // L'avis paraîtra quand même pendant cette utilisation.
        }
        avisModifiable.value = nombre
    }

    fun chargerAvis() {
        val lu = try {
            fichierAvis.takeIf { it.exists() }?.readText()?.toIntOrNull()
        } catch (_: IOException) {
            null
        }
        if (lu != null) avisModifiable.compareAndSet(null, lu)
    }

    fun fermerAvis() {
        fichierAvis.delete()
        avisModifiable.value = null
    }

    companion object {
        /** La copie de secours était elle aussi endommagée. */
        const val ILLISIBLE = -1
    }
}

internal fun encoder(contenu: ContenuPoints): ByteArray {
    val octets = ByteArrayOutputStream()
    val sortie = DataOutputStream(octets)
    sortie.writeInt(SIGNATURE)
    sortie.writeInt(VERSION)
    sortie.writeInt(contenu.groupes.size)
    for (groupe in contenu.groupes) {
        sortie.writeLong(groupe.id)
        sortie.ecrireTexte(groupe.nom)
        sortie.writeInt(groupe.couleur)
        sortie.writeBoolean(groupe.visible)
    }
    sortie.writeInt(contenu.points.size)
    for (point in contenu.points) {
        sortie.writeLong(point.id)
        sortie.ecrireTexte(point.nom)
        sortie.ecrireTexte(point.note)
        sortie.writeDouble(point.latitude)
        sortie.writeDouble(point.longitude)
        sortie.writeBoolean(point.altitude != null)
        point.altitude?.let(sortie::writeDouble)
        sortie.writeLong(point.creeLe)
        sortie.writeBoolean(point.groupeId != null)
        point.groupeId?.let(sortie::writeLong)
        // Un texte vide ne désigne aucune icône.
        sortie.ecrireTexte(point.icone.orEmpty())
    }
    sortie.writeInt(contenu.zones.size)
    for (zone in contenu.zones) {
        sortie.writeLong(zone.id)
        sortie.ecrireTexte(zone.nom)
        sortie.ecrireTexte(zone.note)
        sortie.ecrireTexte(ConversionForme().ecrire(zone.forme))
        sortie.writeLong(zone.creeLe)
        sortie.writeBoolean(zone.groupeId != null)
        zone.groupeId?.let(sortie::writeLong)
        // 0 ne désigne aucune couleur.
        sortie.writeInt(zone.couleur ?: 0)
    }
    sortie.writeLong(somme(octets.toByteArray()))
    return octets.toByteArray()
}

/** Lève [IOException] si la copie est endommagée, même d'un seul octet. */
@Throws(IOException::class)
internal fun decoder(octets: ByteArray): ContenuPoints {
    val taille = octets.size - Long.SIZE_BYTES
    if (taille < 0) throw IOException("Copie tronquée")
    val attendue = DataInputStream(ByteArrayInputStream(octets, taille, Long.SIZE_BYTES)).readLong()
    if (somme(octets.copyOf(taille)) != attendue) throw IOException("Copie endommagée")
    val entree = DataInputStream(ByteArrayInputStream(octets, 0, taille))
    if (entree.readInt() != SIGNATURE) throw IOException("Copie inconnue")
    val version = entree.readInt()
    if (version !in VERSION_SANS_ZONES..VERSION) throw IOException("Copie inconnue")
    val groupes = List(entree.readInt()) {
        Groupe(
            id = entree.readLong(),
            nom = entree.lireTexte(),
            couleur = entree.readInt(),
            visible = entree.readBoolean(),
        )
    }
    val points = List(entree.readInt()) {
        PointInteret(
            id = entree.readLong(),
            nom = entree.lireTexte(),
            note = entree.lireTexte(),
            latitude = entree.readDouble(),
            longitude = entree.readDouble(),
            altitude = if (entree.readBoolean()) entree.readDouble() else null,
            creeLe = entree.readLong(),
            groupeId = if (entree.readBoolean()) entree.readLong() else null,
            icone = if (version <= VERSION_SANS_ICONES) null else entree.lireTexte().ifEmpty { null },
        )
    }
    val zones = List(if (version == VERSION_SANS_ZONES) 0 else entree.readInt()) {
        Zone(
            id = entree.readLong(),
            nom = entree.lireTexte(),
            note = entree.lireTexte(),
            forme = ConversionForme().lire(entree.lireTexte()),
            creeLe = entree.readLong(),
            groupeId = if (entree.readBoolean()) entree.readLong() else null,
            couleur = entree.readInt().takeIf { it != 0 },
        )
    }
    return ContenuPoints(groupes, points, zones)
}

private fun somme(octets: ByteArray) = CRC32().apply { update(octets) }.value

private fun DataOutputStream.ecrireTexte(texte: String) {
    val octets = texte.toByteArray()
    writeInt(octets.size)
    write(octets)
}

private fun DataInputStream.lireTexte() = String(ByteArray(readInt()).also(::readFully))
