package ca.territoirelibre.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ca.territoirelibre.app.R

/** Orignal, épinettes et cerf. Purement décoratif : TalkBack l'ignore. */
@Composable
fun Faune(modifier: Modifier = Modifier) {
    Icon(
        painterResource(R.drawable.ic_faune),
        contentDescription = null,
        modifier = modifier.fillMaxWidth().height(81.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Le nom de l'application est écrit à côté : TalkBack ignore le logo. */
@Composable
fun Logo(modifier: Modifier = Modifier) {
    Box(
        modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // Une icône adaptative a une marge de 18 dp sur chaque côté, que le cadre masque ici.
        for (couche in listOf(R.drawable.ic_lanceur_fond, R.drawable.ic_lanceur_avant)) {
            Image(painterResource(couche), contentDescription = null, Modifier.requiredSize(108.dp))
        }
    }
}
