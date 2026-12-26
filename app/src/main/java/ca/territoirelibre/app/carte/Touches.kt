package ca.territoirelibre.app.carte

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import ca.territoirelibre.app.donnees.CoucheInstallee
import ca.territoirelibre.app.geo.Endroit
import ca.territoirelibre.app.points.Dessin
import ca.territoirelibre.app.points.PartieTouchee
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap

/** Rayon du doigt : la moitié d'une cible tactile de 48 dp. */
private const val RAYON_TOUCHER_DP = 24

/** Vide par défaut : une simple carte n'a rien à fournir. */
class GestesCarte(
    /** Reçoit ce qui est sous le doigt : un objet de la carte, sinon l'endroit. */
    val toucher: (Selection) -> Unit = {},
    /** Faux quand la carte sert à choisir une place : seul l'endroit compte alors. */
    val objetsTouchables: Boolean = false,
    /** Endroit où le doigt est resté appuyé. */
    val toucherLong: (Endroit) -> Unit = {},
    /** Remplace [toucher] pendant un dessin, dont la partie sous le doigt peut être nulle. */
    val dessiner: (Endroit, PartieTouchee?) -> Unit = { _, _ -> },
    /** Reçoit chaque état provisoire pendant qu'un coin glisse, puis nul à la fin du geste. */
    val glisser: (Dessin?) -> Unit = {},
    val finirGlissement: (Dessin) -> Unit = {},
    /** Un doigt déplace la carte. Deux doigts qui changent le zoom ne comptent pas. */
    val deplacer: () -> Unit = {},
    /** À l'ouverture, puis chaque fois que la carte s'arrête. */
    val reposer: (VueActuelle) -> Unit = {},
)

/** Cet ordre n'est pas celui du dessin : un petit objet passe avant la surface qui l'entoure. */
internal fun MapLibreMap.selectionSous(
    touche: LatLng,
    densite: Float,
    objetsTouchables: Boolean,
    facultatives: List<CoucheInstallee>,
): Selection {
    if (objetsTouchables) {
        repereTouche(touche, densite)?.let { return Selection.Point(it) }
        proprieteTouchee(touche, densite)?.let { return Selection.Propriete(it) }
        zoneTouchee(touche, densite)?.let { return Selection.Zone(it) }
    }
    val bord = projection.toScreenLocation(touche)
    bord.x += RAYON_TOUCHER_DP * densite
    val rayon = touche.distanceTo(projection.fromScreenLocation(bord))
    return Selection.Place(touche.versEndroit(), rayon, objetsTouches(touche, densite, facultatives))
}
