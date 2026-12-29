package ca.territoirelibre.app.statut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R
import ca.territoirelibre.app.territoire.COULEUR_MUNICIPALE
import ca.territoirelibre.app.territoire.Lieu
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Sommet
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.couleurLieu
import ca.territoirelibre.app.ui.Annonce
import ca.territoirelibre.app.ui.BoutonSecondaire
import ca.territoirelibre.app.ui.Boutons
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.Ligne
import ca.territoirelibre.app.ui.Principal
import ca.territoirelibre.app.ui.Titre
import ca.territoirelibre.app.ui.nomEtLatin

/**
 * Tout ce que les données disent de l'endroit touché sur la carte ou d'un point d'intérêt, avec la même icône que le
 * bandeau. [entete] décrit l'endroit, [mesure] le situe par rapport à la position et [boutons] sont ceux qui lui sont
 * propres. [terrainApart] : vrai si l'en-tête est pris par le nom d'un point, le terrain étant alors décrit dessous.
 * [propriete] : propriété municipale touchée. Pour les données du statut, elle est privée comme tout ce qui n'est pas à
 * l'État; le dire ici serait trompeur. Un autre statut est donné, car il compte pour la personne qui s'y rend.
 * [sommet] : montagne touchée. Son nom passe en premier, mais le statut reste dessous : elle peut être privée.
 * [montagne] : vrai si la fiche parle d'une montagne, touchée ou cherchée.
 * [sections] : les autres renseignements, dont ceux des couches facultatives. Ils ne changent jamais le statut.
 * [lieu] : nul pendant la recherche. La fiche le dit, sans garder le statut de l'endroit précédent.
 */
@Composable
fun FicheEndroit(
    lieu: Lieu?,
    latitude: Double,
    longitude: Double,
    terrainApart: Boolean,
    /** Nom officiel choisi dans la recherche, déjà écrit dans l'entête. */
    nomCherche: String?,
    propriete: ProprieteMunicipale?,
    sommet: Sommet?,
    montagne: Boolean,
    sections: List<Section>,
    ouvrirInstallation: () -> Unit,
    fermer: () -> Unit,
    modifier: Modifier = Modifier,
    entete: @Composable () -> Unit,
    mesure: @Composable () -> Unit,
    boutons: @Composable () -> Unit,
) {
    CadreCarte(modifier) {
        Column {
            Entete(
                couleur = (if (propriete != null) COULEUR_MUNICIPALE else lieu?.let(::couleurLieu))?.let { Color(it) },
                icone = when {
                    montagne -> R.drawable.ic_montagne
                    propriete == null && lieu != null -> iconeLieu(lieu)
                    else -> R.drawable.ic_arbre
                },
                gps = {
                    IconButton(onClick = fermer) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                    }
                },
                deplie = null,
            ) {
                Annonce(Alignment.CenterHorizontally) {
                    entete()
                    if (sommet != null) Principal(sommet.nom ?: stringResource(R.string.sommet_sans_nom))
                    if (propriete != null) {
                        val type = stringResource(R.string.municipal_propriete)
                        Principal(propriete.nom ?: type)
                        if (propriete.nom != null) Ligne(type)
                    } else if (lieu == null) {
                        Ligne(stringResource(R.string.statut_recherche))
                    } else if (!terrainApart) {
                        Resume(lieu, deplie = true, sousUnNom = sommet != null)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Change à chaque position reçue : TalkBack l'annoncerait sans arrêt.
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { mesure() }
                if (lieu != null) {
                    val lacRepete = lieu.nomEau != null && lieu.nomEau == nomCherche
                    val rienDePlus = lacRepete && lieu.territoires.isEmpty() && lieu.statutAffiche == null
                    if (terrainApart && !rienDePlus ||
                        propriete != null && (lieu.statut != Statut.PRIVE || lieu.territoires.isNotEmpty())
                    ) {
                        Annonce {
                            Titre(stringResource(R.string.point_statut_terrain))
                            Resume(lieu, deplie = true, nomEau = lieu.nomEau.takeUnless { lacRepete })
                            // Une ville ou un canton n'a pas partout le même statut.
                            if (nomCherche != null && lieu.nomEau == null) Detail(stringResource(R.string.recherche_statut_repere))
                        }
                    }
                }
                val (complements, blocs) = sections.partition { it.titre == null }
                Champs {
                    for (section in complements) for (champ in section.champs) Champ(champ)
                    ChampCoordonnees(R.string.champ_coordonnees, latitude, longitude)
                    if (lieu != null) {
                        ChampMunicipalite(lieu)
                        Affectations(lieu)
                    }
                }
                for (section in complements) section.avertissement?.let { Ligne(it, important = true) }
                for (section in blocs) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Annonce {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            section.titre?.let { Titre(nomEtLatin(it, section.latin)) }
                            Champs { for (champ in section.champs) Champ(champ) }
                            section.avertissement?.let { Detail(it) }
                        }
                    }
                }
                if (lieu?.statut == Statut.NON_INSTALLE) {
                    Boutons { BoutonSecondaire(R.drawable.ic_telechargement, R.string.carte_choisir, ouvrirInstallation) }
                }
                Boutons(boutons)
                Avertissement()
            }
        }
    }
}
