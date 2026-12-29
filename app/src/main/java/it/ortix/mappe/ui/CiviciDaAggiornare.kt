package it.ortix.mappe.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ortix.mappe.civici.Civici
import it.ortix.mappe.civici.GestoreCivici
import it.ortix.mappe.civici.Regione

/**
 * I civici che mancano a ciò che si cerca: un archivio preparato da una versione precedente, o la regione del
 * Comune scritto non ancora scaricata. Un tocco scarica. Non disegna niente quando è tutto a posto.
 */
@Composable
internal fun CiviciDaAggiornare() {
    val s by GestoreCivici.stato.collectAsStateWithLifecycle()
    val manca by Civici.daScaricare.collectAsStateWithLifecycle()
    for (p in s.pronte.values) if (p.vecchia) {
        Invito(
            p.regione,
            testo("Civici ${p.regione.nome}: preparati da una versione precedente", "${p.regione.nome} house numbers: prepared by an earlier version"),
            testo(
                "Possono mancarne. Importati il ${giorno(p.scaricata)}, ${migliaia(p.civici)} civici. L'aggiornamento scarica ${p.regione.scaricaMb} MB.",
                "Some may be missing. Imported ${giorno(p.scaricata)}, ${migliaia(p.civici)} numbers. Updating downloads ${p.regione.scaricaMb} MB.",
            ),
            testo("Aggiorna", "Update"), s,
        )
    }
    manca?.takeIf { it.codice !in s.pronte }?.let { r ->
        Invito(
            r,
            testo("Civici ${r.nome} non scaricati", "${r.nome} house numbers are not downloaded"),
            testo("Scaricali per trovare il numero esatto: ${r.scaricaMb} MB.", "Download them to find the exact number: ${r.scaricaMb} MB."),
            testo("Scarica", "Download"), s,
        )
    }
}

@Composable
private fun Invito(r: Regione, titolo: String, sotto: String, azione: String, s: GestoreCivici.Stato) {
    val c = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(titolo, style = MaterialTheme.typography.titleSmall)
            Text(sotto, style = MaterialTheme.typography.bodyMedium)
            val l = s.lavoro?.takeIf { it.regione == r }
            when {
                l != null -> {
                    Text(if (l.fase == GestoreCivici.Fase.SCARICO) testo("Scarico…", "Downloading…") else testo("Preparo i civici sul telefono…", "Preparing the house numbers on the phone…"))
                    val m = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    if (l.parte < 0) LinearProgressIndicator(m) else LinearProgressIndicator({ l.parte }, m)
                    Azione(testo("Annulla", "Cancel")) { GestoreCivici.annulla() }
                }
                r in s.coda -> Text(testo("In coda.", "Queued."))
                else -> {
                    s.errore?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Azione(azione, forte = true) { GestoreCivici.scarica(c, r) }
                }
            }
        }
    }
}
