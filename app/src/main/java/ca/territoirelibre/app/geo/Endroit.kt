package ca.territoirelibre.app.geo

import java.io.Serializable

/** Coordonnées en degrés, seules à circuler hors de la carte : `LatLng` appartient à MapLibre. */
data class Endroit(val latitude: Double, val longitude: Double) : Serializable
