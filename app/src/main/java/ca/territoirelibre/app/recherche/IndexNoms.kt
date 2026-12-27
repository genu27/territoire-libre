package ca.territoirelibre.app.recherche

import android.content.Context
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.geo.Etendue
import ca.territoirelibre.app.geo.distance
import ca.territoirelibre.app.statut.LacNomme
import ca.territoirelibre.app.territoire.Categorie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tukaani.xz.XZInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.text.Normalizer
import java.util.PriorityQueue
import kotlin.coroutines.coroutineContext

private const val DEGRE = 10_000.0
internal const val RESULTATS_MAXIMUM = 30

/** Mots sans importance pour la recherche : « zec chapeau de paille » trouve la « Zec Chapeau-de-Paille ». */
private val MOTS_VIDES = setOf("a", "au", "aux", "d", "de", "des", "du", "en", "et", "l", "la", "le", "les")
private val ABREGES = mapOf("st" to "saint", "ste" to "sainte")

/** Un petit lac aménagé ne passe pas avant les autres lacs du même nom. */
private val PETIT_LAC = Categorie.PETIT_LAC.code.toByte()

/** Lacs et étangs dont le nom peut désigner un plan d'eau touché sur la carte. */
private val TYPES_LAC = setOf(
    "Lac", "Lacs", "Étang", "Étangs", "Réservoir", "Lac artificiel", "Lacs artificiels", "Mare",
)

/** Mêmes types que `outils/paquets/sommets.py`. */
private val TYPES_MONTAGNE = setOf(
    "Montagne", "Colline", "Butte", "Sommet", "Pic", "Montagnes", "Collines", "Buttes", "Sommets", "Crête", "Crêtes",
    "Massif", "Chaîne de montagnes",
)

/** Vrai pour un lieu que sa fiche annonce avec l'icône d'une montagne. */
val Resultat.Lieu.montagne get() = type in TYPES_MONTAGNE

/**
 * Noms officiels et territoires du TRQ, inclus dans l'application pour tout le Québec. Le fichier est écrit par
 * `outils/paquets/noms.py`. Les noms restent dans deux longs textes : 130 000 objets prendraient trop de mémoire.
 */
class IndexNoms private constructor(
    private val types: List<String>,
    private val municipalites: List<String>,
    private val noms: String,
    private val debuts: IntArray,
    private val categories: ByteArray,
    private val cadres: List<IntArray>,
    private val typeDe: ShortArray,
    private val municipaliteDe: ShortArray,
    private val important: ByteArray,
    private val latitudes: IntArray,
    private val longitudes: IntArray,
    private val libelles: (Categorie) -> String,
) {
    /** Chaque nom plié, précédé d'une espace. */
    private val plies: String
    private val debutsPlies = IntArray(latitudes.size + 1)
    private val estLac = BooleanArray(types.size) { types[it] in TYPES_LAC }

    init {
        val texte = StringBuilder(noms.length + latitudes.size)
        for (i in latitudes.indices) {
            debutsPlies[i] = texte.length
            texte.append(' ')
            plierDans(texte, noms, debuts[i], debuts[i + 1] - 1)
        }
        debutsPlies[latitudes.size] = texte.length
        plies = texte.append(' ').toString()
    }

    private val territoires get() = categories.size

    private fun nom(i: Int) = noms.substring(debuts[i], debuts[i + 1] - 1)

    /**
     * Les meilleurs lieux d'abord : nom exact, puis tous les mots, puis débuts de mots, puis mots trouvés dans le type
     * ou la municipalité. À égalité, les villes, les territoires et les grands lacs, puis les plus proches de [origine].
     */
    suspend fun chercher(texte: String, origine: Endroit?): List<Resultat.Lieu> = withContext(Dispatchers.Default) {
        val mots = motsCherches(texte)
        if (mots.isEmpty()) return@withContext emptyList()
        val typesTrouves = mots.map { mot -> BooleanArray(types.size) { contientMot(types[it], mot) } }
        val municipalitesTrouvees = mots.map { mot -> BooleanArray(municipalites.size) { contientMot(municipalites[it], mot) } }
        val categoriesTrouvees = mots.map { mot -> Categorie.entries.map { contientMot(libelles(it), mot) } }
        val meilleurs = PriorityQueue<Candidat>(RESULTATS_MAXIMUM + 1, reverseOrder())
        for (i in latitudes.indices) {
            if (i and 0x3FFF == 0) coroutineContext.ensureActive()
            val niveau = niveau(plies, debutsPlies[i], debutsPlies[i + 1], mots) { m ->
                if (i < territoires) {
                    categoriesTrouvees[m].getOrElse(categories[i] - 1) { false }
                } else {
                    val lieu = i - territoires
                    typesTrouves[m][typeDe[lieu].toInt()] || municipalitesTrouvees[m][municipaliteDe[lieu].toInt()]
                }
            } ?: continue
            val connu = if (i < territoires) categories[i] != PETIT_LAC else important[i - territoires] != 0.toByte()
            val metres = origine?.let { (y, x) -> distance(y, x, latitudes[i] / DEGRE, longitudes[i] / DEGRE) } ?: 0.0
            meilleurs += Candidat(i, niveau * 2 + if (connu) 0 else 1, metres)
            if (meilleurs.size > RESULTATS_MAXIMUM) meilleurs.poll()
        }
        meilleurs.sorted().map { lieu(it.rang) }
    }

    private class Candidat(val rang: Int, val ordre: Int, val metres: Double) : Comparable<Candidat> {
        override fun compareTo(other: Candidat) =
            compareValuesBy(this, other, { it.ordre }, { it.metres }, { it.rang })
    }

    private fun lieu(i: Int): Resultat.Lieu {
        val latitude = latitudes[i] / DEGRE
        val longitude = longitudes[i] / DEGRE
        if (i >= territoires) {
            val lieu = i - territoires
            return Resultat.Lieu(
                nom(i), types[typeDe[lieu].toInt()], municipalites[municipaliteDe[lieu].toInt()], latitude, longitude,
                grand = important[lieu] != 0.toByte(),
            )
        }
        val (nord, sud, est, ouest) = cadres.map { it[i] / DEGRE }
        val categorie = Categorie.selonCode(categories[i].toInt())
        return Resultat.Lieu(
            nom(i), categorie?.let(libelles).orEmpty(), null, latitude, longitude, grand = true,
            categorie = categorie, etendue = Etendue(nord, sud, est, ouest),
        )
    }

    /** Lacs dont le point officiel est dans ce cadre. */
    fun lacs(cadre: Etendue): List<LacNomme> = (territoires until latitudes.size).mapNotNull { i ->
        val latitude = latitudes[i] / DEGRE
        val longitude = longitudes[i] / DEGRE
        if (latitude !in cadre.sud..cadre.nord || longitude !in cadre.ouest..cadre.est ||
            !estLac[typeDe[i - territoires].toInt()]
        ) {
            return@mapNotNull null
        }
        LacNomme(nom(i), latitude, longitude, grand = important[i - territoires] != 0.toByte())
    }

    companion object {
        private val verrou = Mutex()
        private var instance: IndexNoms? = null

        /** Lu une seule fois : moins d'une seconde, hors du fil principal. */
        suspend fun instance(contexte: Context): IndexNoms = verrou.withLock {
            instance ?: withContext(Dispatchers.IO) {
                val application = contexte.applicationContext
                application.assets.open("noms.xz").use { lire(it) { c -> application.getString(c.libelle) } }
            }.also { instance = it }
        }

        fun lire(compresse: InputStream, libelles: (Categorie) -> String): IndexNoms =
            lireContenu(XZInputStream(compresse.buffered()), libelles)

        internal fun lireContenu(contenu: InputStream, libelles: (Categorie) -> String): IndexNoms {
            val flux = DataInputStream(contenu.buffered(1 shl 16))
            fun texte(): Pair<Int, String> {
                val nombre = flux.readInt()
                return nombre to String(ByteArray(flux.readInt()).also(flux::readFully), Charsets.UTF_8)
            }
            val types = texte().second.split('\n')
            val municipalites = texte().second.split('\n')
            val (nombre, noms) = texte()
            val debuts = IntArray(nombre + 1)
            for (i in 1 until nombre) debuts[i] = noms.indexOf('\n', debuts[i - 1]) + 1
            debuts[nombre] = noms.length + 1
            val territoires = flux.readInt()
            val lieux = nombre - territoires
            fun octets(n: Int) = ByteArray(n).also(flux::readFully)
            fun courts(n: Int) = octets(n * 2).let { o ->
                ShortArray(n) { ((o[it * 2].toInt() and 0xFF shl 8) or (o[it * 2 + 1].toInt() and 0xFF)).toShort() }
            }
            fun entiers(n: Int) = IntArray(n).also { java.nio.ByteBuffer.wrap(octets(n * 4)).asIntBuffer().get(it) }
            return IndexNoms(
                types, municipalites, noms, debuts,
                categories = octets(territoires),
                cadres = List(4) { entiers(territoires) },
                typeDe = courts(lieux),
                municipaliteDe = courts(lieux),
                important = octets(lieux),
                latitudes = entiers(nombre),
                longitudes = entiers(nombre),
                libelles = libelles,
            )
        }
    }
}

/** Mots à trouver. Vide si le texte est trop court pour une recherche utile. */
internal fun motsCherches(texte: String): List<String> {
    val plie = plier(texte)
    if (plie.length < 2) return emptyList()
    val mots = plie.split(' ')
    return mots.filter { it !in MOTS_VIDES }.ifEmpty { mots }.map { ABREGES[it] ?: it }.distinct()
}

/**
 * Même classement que pour les noms officiels, ou nul si [nom] ne contient pas tous les [mots]. Une partie des mots peut
 * être dans les [details], comme le type ou la municipalité.
 */
internal fun niveauNom(nom: String, mots: List<String>, details: List<String> = emptyList()): Int? {
    val plie = " ${plier(nom)} "
    return niveau(plie, 0, plie.length - 1, mots) { m -> details.any { contientMot(it, mots[m]) } }
}

/**
 * 0 : exactement ces mots. 1 : tous ces mots, et d'autres. 2 : des débuts de mots. 3 et 4 : une partie seulement dans
 * le nom, entier ou non, le reste étant trouvé par [ailleurs]. Le nom est entre [debut] et [fin], une espace avant chaque mot.
 */
private inline fun niveau(plies: String, debut: Int, fin: Int, mots: List<String>, ailleurs: (Int) -> Boolean): Int? {
    var entiers = 0
    var debutsDeMots = 0
    for (m in mots.indices) {
        val mot = mots[m]
        var trouve = 0
        var i = debut
        while (i < fin && trouve < 2) {
            if (plies[i] == ' ' && plies.startsWith(mot, i + 1)) trouve = if (plies[i + 1 + mot.length] == ' ') 2 else 1
            i++
        }
        when {
            trouve == 2 -> entiers++
            trouve == 1 -> debutsDeMots++
            !ailleurs(m) -> return null
        }
    }
    if (entiers + debutsDeMots == 0) return null
    if (debutsDeMots > 0 && entiers + debutsDeMots == mots.size) return 2
    val nomEntier = plies.substring(debut + 1, fin).split(' ').all { it in mots || it in MOTS_VIDES }
    return (if (nomEntier) 0 else 1) + if (entiers + debutsDeMots < mots.size) 3 else 0
}

private fun contientMot(texte: String, mot: String) = " ${plier(texte)}".contains(" $mot")

/** Minuscules sans accents, mots séparés par une espace. Même règle que `plier` dans `outils/paquets/noms.py`. */
internal fun plier(texte: String): String = buildString { plierDans(this, texte, 0, texte.length) }

private fun plierDans(sortie: StringBuilder, texte: String, debut: Int, fin: Int) {
    val depart = sortie.length
    var espace = false
    fun ajouter(c: Char) {
        if (espace && sortie.length > depart) sortie.append(' ')
        espace = false
        sortie.append(c)
    }
    for (i in debut until fin) {
        when (val c = texte[i]) {
            in 'a'..'z', in '0'..'9' -> ajouter(c)
            in 'A'..'Z' -> ajouter(c + 32)
            in '\u0000'..'\u007F' -> espace = true
            'œ', 'Œ' -> { ajouter('o'); ajouter('e') }
            'æ', 'Æ' -> { ajouter('a'); ajouter('e') }
            else -> for (d in Normalizer.normalize(c.toString(), Normalizer.Form.NFD)) {
                if (d.isLetterOrDigit()) ajouter(d.lowercaseChar()) else if (d.category != CharCategory.NON_SPACING_MARK) espace = true
            }
        }
    }
}
