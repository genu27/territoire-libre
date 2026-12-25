package ca.territoirelibre.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ca.territoirelibre.app.R
import java.text.NumberFormat
import java.util.Locale

/** Taille en Mo ou en Go, en multiples de 1000 comme dans les réglages d'Android. */
@Composable
fun taille(octets: Long): String =
    if (enGo(octets)) {
        stringResource(R.string.taille_go, nombre(octets / 1e9))
    } else {
        stringResource(R.string.taille_mo, nombre(octets / 1e6))
    }

/** 999,95 Mo s'arrondirait à « 1 000 Mo ». */
internal fun enGo(octets: Long) = octets >= 999_950_000

internal fun nombre(valeur: Double): String =
    NumberFormat.getNumberInstance(Locale.CANADA_FRENCH).apply { maximumFractionDigits = 1 }.format(valeur)

/** En hectares à partir de 1 000 m², comme on parle d'un terrain. */
@Composable
fun superficie(metresCarres: Int): String =
    if (enHectares(metresCarres)) {
        stringResource(R.string.superficie_ha, nombre(metresCarres / 10_000.0))
    } else {
        stringResource(R.string.superficie_m2, nombre(metresCarres.toDouble()))
    }

internal fun enHectares(metresCarres: Int) = metresCarres >= 1_000
