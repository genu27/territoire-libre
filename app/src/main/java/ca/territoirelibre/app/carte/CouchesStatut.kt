package ca.territoirelibre.app.carte

import androidx.annotation.StringRes
import ca.territoirelibre.app.R
import ca.territoirelibre.app.parametres.Affichage
import ca.territoirelibre.app.statut.COULEUR_PRIVE
import ca.territoirelibre.app.statut.Statut
import ca.territoirelibre.app.statut.statutTenure
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.coalesce
import org.maplibre.android.style.expressions.Expression.color
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility

/**
 * Statuts réunis pour l'affichage. Aucun ne s'appelle « libre » : la carte ne sait pas si l'endroit est dans une zec ou
 * un parc, où des règles d'accès s'appliquent. Les noms sont enregistrés sur l'appareil : ne pas les renommer.
 */
enum class GroupeStatuts(val statuts: Set<Statut>, val couleur: Int, @param:StringRes val libelle: Int) {
    PUBLIC(setOf(Statut.LIBRE), 0xFF35B58A.toInt(), R.string.terres_public),
    PUBLIC_PARTICULIER(setOf(Statut.PROTEGE, Statut.ATTRIBUE), 0xFFF0B429.toInt(), R.string.terres_public_particulier),
    PRIVE(setOf(Statut.PRIVE), COULEUR_PRIVE, R.string.terres_prive),
    AUTRE_REGIME(
        setOf(Statut.FEDERAL, Statut.CATEGORIE_I, Statut.RESERVE_INDIENNE), 0xFF8A63C9.toInt(),
        R.string.terres_autre_regime,
    ),
    INDETERMINE(setOf(Statut.MIXTE, Statut.INCONNU), 0xFF80868C.toInt(), R.string.terres_indetermine),
}

/** Nul pour un plan d'eau, qui n'est pas coloré. */
internal fun groupeStatut(statut: Statut) = GroupeStatuts.entries.find { statut in it.statuts }

/** Premiers paquets de territoire dont la couche `statut` montre les terres aux zooms 4 à 12. */
private const val VERSION_APERCU = "20261225"

/** Vrai si une région installée ne montre le statut des terres que de près. */
fun apercuManquant(versions: Collection<String>) = versions.any { it < VERSION_APERCU }

private const val PREFIXE_STATUT = "statut-"

/** Couche des tuiles qui sert au statut du lieu, au zoom 13, et sa version simplifiée pour les zooms inférieurs. */
private const val ZOOM_TENURE = 13f

/** Plus loin, les contours des petits terrains se touchent et assombrissent la carte. */
private const val ZOOM_CONTOURS = 9f

private const val MODE_ABSENT = -1
private val MODES = 0..99

/** Modes d'une domanialité dont le statut diffère du statut par défaut, donné par un mode absent ou nouveau. */
internal fun statutsParMode(domanialite: Int): Pair<Statut, Map<Int, Statut>> {
    val defaut = statutTenure(domanialite, MODE_ABSENT)
    return defaut to MODES.associateWith { statutTenure(domanialite, it) }.filterValues { it != defaut }
}

/** Traduit [statutTenure] pour MapLibre : la carte et le bandeau suivent ainsi les mêmes règles. */
private fun parStatut(valeur: (Statut) -> Expression): Expression {
    val domanialites = (1..3).map { domanialite ->
        val (defaut, modes) = statutsParMode(domanialite)
        val resultat = if (modes.isEmpty()) {
            valeur(defaut)
        } else {
            match(
                coalesce(get("m"), literal(MODE_ABSENT)),
                valeur(defaut),
                *modes.map { (mode, statut) -> stop(mode, valeur(statut)) }.toTypedArray(),
            )
        }
        stop(domanialite, resultat)
    }
    return match(coalesce(get("d"), literal(0)), valeur(Statut.INCONNU), *domanialites.toTypedArray())
}

/** Ajoute les terres publiques et privées, sous les autres couches du territoire. */
fun Style.Builder.avecStatut(source: String, satellite: Boolean, opacite: Int): Style.Builder {
    // Un plan d'eau ne passe pas le filtre : sa couleur ne sert jamais.
    val couleur = parStatut { color((groupeStatut(it) ?: GroupeStatuts.INDETERMINE).couleur) }
    for (couche in listOf("statut", "tenure")) {
        val fond = FillLayer("$PREFIXE_STATUT$couche-fond", source).withSourceLayer(couche)
            .withProperties(fillColor(couleur), fillOpacity(opaciteAffectation(opacite, satellite)))
        val contour = LineLayer("$PREFIXE_STATUT$couche-contour", source).withSourceLayer(couche)
            .withProperties(lineColor(couleur), lineWidth(0.8f))
        for (element in listOf(fond, contour)) {
            if (couche == "tenure") element.minZoom = ZOOM_TENURE else element.maxZoom = ZOOM_TENURE
            if (element is LineLayer) element.minZoom = maxOf(element.minZoom, ZOOM_CONTOURS)
            withLayerBelow(element, COUCHE_AU_DESSUS)
        }
    }
    return this
}

/** Montre ou cache le statut des terres et ses types, et change son opacité, sans recharger la carte. */
fun Style.appliquerStatut(affichage: Affichage, satellite: Boolean) {
    val filtre = parStatut { statut -> literal(groupeStatut(statut).let { it != null && it !in affichage.statutsMasques }) }
    for (couche in layers) {
        if (!couche.id.startsWith(PREFIXE_STATUT)) continue
        couche.setProperties(visibility(if (affichage.statut) Property.VISIBLE else Property.NONE))
        when (couche) {
            is FillLayer -> {
                couche.setFilter(filtre)
                couche.setProperties(fillOpacity(opaciteAffectation(affichage.opacite, satellite)))
            }
            is LineLayer -> couche.setFilter(filtre)
        }
    }
}
