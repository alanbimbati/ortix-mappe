package it.ortix.mappe.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.vela.core.model.Place
import app.vela.ui.icons.SymOutlined

/** Il riquadro che dice che il punto non è il civico chiesto: icona e parole, non solo colore. */
@Composable
internal fun AvvisoCivico(p: Place) {
    // Un solo risultato apre subito la scheda: l'invito ad aggiornare deve comparire anche qui.
    if (p.category == "Address") CiviciDaAggiornare()
    val a = p.avviso ?: return
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(SymOutlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(a, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
