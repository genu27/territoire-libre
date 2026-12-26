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
import ca.territoirelibre.app.territoire.ObjetTouche
import ca.territoirelibre.app.territoire.ProprieteMunicipale
import ca.territoirelibre.app.territoire.Statut
import ca.territoirelibre.app.territoire.couleurLieu
import ca.territoirelibre.app.territoire.surEau
import ca.territoirelibre.app.ui.Annonce
import ca.territoirelibre.app.ui.BoutonSecondaire
import ca.territoirelibre.app.ui.Boutons
import ca.territoirelibre.app.ui.CadreCarte
import ca.territoirelibre.app.ui.Detail
import ca.territoirelibre.app.ui.Ligne
import ca.territoirelibre.app.ui.Principal
import ca.territoirelibre.app.ui.Titre
import ca.territoirelibre.app.ui.superficie

/**
 * Tout ce que les données disent de l'endroit touché sur la carte ou d'un point d'intérêt, avec la même icône que le
 * bandeau. [entete] décrit l'endroit, [mesure] le situe par rapport à la position et [boutons] sont ceux qui lui sont
 * propres. [terrainApart] : vrai si l'en-tête est pris par le nom d'un point, le terrain étant alors décrit dessous.
 * [propriete] : propriété municipale touchée. Pour les données du statut, elle est privée comme tout ce qui n'est pas à
 * l'État; le dire ici serait trompeur. Un autre statut est donné, car il compte pour la personne qui s'y rend.
 * [objets] : objets des couches facultatives touchés, montrés à part : ils ne changent jamais le statut.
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
    objets: List<ObjetTouche>,
    fondFonce: Boolean,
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
                eau = propriete == null && lieu != null && surEau(lieu),
                gps = {
                    IconButton(onClick = fermer) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                    }
                },
                deplie = null,
            ) {
                Annonce(Alignment.CenterHorizontally) {
                    entete()
                    if (propriete != null) {
                        val type = stringResource(R.string.municipal_propriete)
                        Principal(propriete.nom ?: type)
                        if (propriete.nom != null) Ligne(type)
                    } else if (lieu == null) {
                        Ligne(stringResource(R.string.statut_recherche))
                    } else if (!terrainApart) {
                        Resume(lieu, deplie = true)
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
                Champs {
                    if (propriete != null) {
                        Champ(R.string.champ_utilisation, stringResource(propriete.utilisation.libelle))
                        propriete.superficie?.let { Champ(R.string.champ_superficie, superficie(it.toDouble())) }
                        if (propriete.lots.isNotEmpty()) ChampLots(propriete)
                        Champ(
                            R.string.champ_limites,
                            stringResource(
                                if (propriete.lots.isEmpty()) R.string.municipal_limites else R.string.municipal_limites_lot,
                            ),
                        )
                    }
                    ChampCoordonnees(R.string.champ_coordonnees, latitude, longitude)
                    if (lieu != null) {
                        ChampMunicipalite(lieu)
                        Affectations(lieu)
                    }
                }
                if (propriete != null) Ligne(stringResource(R.string.municipal_acces), important = true)
                for (objet in objets) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Annonce {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Titre(objet.couche)
                            Champs {
                                Champ(
                                    stringResource(R.string.champ_type), objet.classe,
                                    couleur = if (fondFonce) objet.couleurSombre else objet.couleur,
                                )
                                for ((nom, valeur) in objet.champs) Champ(nom, valeur)
                            }
                            Detail(objet.avertissement)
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
