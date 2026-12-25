package ca.territoirelibre.app.position

import android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_HIGH
import android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_LOW
import android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
import android.hardware.SensorManager.SENSOR_STATUS_UNRELIABLE
import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class OrientationTest {
    private fun rad(degres: Int) = degres * PI / 180

    /** Téléphone dont le haut pointe vers [cap], redressé de [tangage] : 0 à plat, 90 debout. Colonnes x, y, z. */
    private fun matrice(cap: Int, tangage: Int): FloatArray {
        val (s, c) = sin(rad(cap)) to cos(rad(cap))
        val (st, ct) = sin(rad(tangage)) to cos(rad(tangage))
        return doubleArrayOf(
            c, s * ct, -s * st,
            -s, c * ct, -c * st,
            0.0, st, ct,
        ).map { it.toFloat() }.toFloatArray()
    }

    @Test
    fun `l'azimut est le même à plat, incliné ou debout`() {
        for (cap in 0..350 step 10) for (tangage in listOf(0, 40, 90, 110)) {
            assertEquals(0f, ecartAzimut(cap.toFloat(), azimut(matrice(cap, tangage), Surface.ROTATION_0)!!), 0.01f)
        }
    }

    @Test
    fun `l'azimut suit le haut de l'écran quand il tourne`() {
        // À plat, le haut du téléphone vers le nord. Écran tourné : son haut est le côté droit du téléphone.
        val nord = matrice(0, 0)
        assertEquals(90f, azimut(nord, Surface.ROTATION_90)!!, 0.01f)
        assertEquals(180f, azimut(nord, Surface.ROTATION_180)!!, 0.01f)
        assertEquals(270f, azimut(nord, Surface.ROTATION_270)!!, 0.01f)
    }

    @Test
    fun `aucune direction si le bord de l'écran est vertical`() {
        // Debout, mais l'écran est resté en mode paysage.
        assertNull(azimut(matrice(0, 90), Surface.ROTATION_90))
    }

    @Test
    fun `l'écart passe par le nord`() {
        assertEquals(2f, ecartAzimut(359f, 1f), 0.001f)
        assertEquals(180f, ecartAzimut(0f, 180f), 0.001f)
        assertEquals(350f, versAzimut(-10f), 0.001f)
    }

    @Test
    fun `la fiabilité suit le pire des deux indices`() {
        assertEquals(Fiabilite.BONNE, fiabilite(SENSOR_STATUS_ACCURACY_HIGH, null))
        assertEquals(Fiabilite.MOYENNE, fiabilite(SENSOR_STATUS_ACCURACY_MEDIUM, 10f))
        assertEquals(Fiabilite.FAIBLE, fiabilite(SENSOR_STATUS_ACCURACY_LOW, 10f))
        assertEquals(Fiabilite.MOYENNE, fiabilite(SENSOR_STATUS_ACCURACY_HIGH, 30f))
        assertEquals(Fiabilite.FAIBLE, fiabilite(SENSOR_STATUS_ACCURACY_HIGH, 55f))
        assertNull(fiabilite(SENSOR_STATUS_ACCURACY_HIGH, 90f))
        assertNull(fiabilite(SENSOR_STATUS_UNRELIABLE, null))
    }
}
