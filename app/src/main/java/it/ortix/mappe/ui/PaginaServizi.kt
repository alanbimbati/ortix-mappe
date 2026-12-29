package it.ortix.mappe.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vela.ui.VelaDialog
import app.vela.ui.map.MapViewModel
import app.vela.ui.settings.PageIntro
import app.vela.ui.settings.SettingsGroup
import app.vela.ui.settings.SettingsScaffold
import it.ortix.mappe.rete.Servizi

/** Tutti i siti che l'app può contattare. L'elenco è lo stesso che filtra la rete: non può mentire. */
@Composable
internal fun PaginaServizi(vm: MapViewModel, onBack: () -> Unit) {
    val c = LocalContext.current
    var chiedi by remember { mutableStateOf(false) }
    SettingsScaffold(testo("Servizi e privacy", "Services and privacy"), onBack) { primo ->
        PageIntro(testo(
            "Nessun account, nessuna pubblicità, nessuna statistica, niente Google. L'app può contattare solo i siti qui sotto: ogni altro indirizzo è bloccato. Come per qualunque sito, chi riceve una richiesta vede anche l'indirizzo IP.",
            "No account, no ads, no statistics, no Google. The app can only contact the sites below: every other address is blocked. As with any site, whoever gets a request also sees the IP address.",
        ))
        Servizi.tutti.forEachIndexed { i, s ->
            SettingsGroup {
                Riga(s.nome, if (inglese()) "${s.gestoreEn}\n\nWhen: ${s.quandoEn}\nReceives: ${s.riceveEn}\nLimits: ${s.limitiEn}\nAddresses: ${s.indirizzi.joinToString()}"
                else "${s.gestore}\n\nQuando: ${s.quando}\nRiceve: ${s.riceve}\nLimiti: ${s.limiti}\nIndirizzi: ${s.indirizzi.joinToString()}")
                Azione(testo("Condizioni", "Terms"), if (i == 0) primo else Modifier) { apri(c, s.pagina) }
            }
        }
        SettingsGroup {
            Riga(testo("Senza rete", "Offline"), testo(
                "Con una regione scaricata, mappa, ricerca, civici e percorsi funzionano in modalità aereo e nessun sito riceve nulla.",
                "With a downloaded region, the map, search, house numbers and routes work in airplane mode and no site receives anything.",
            ))
        }
        SettingsGroup {
            Riga(testo("Cronologia", "History"), testo(
                "Ricerche, luoghi recenti, viaggi e parcheggi restano su questo telefono e non entrano mai nella cartella di sincronizzazione.",
                "Searches, recent places, trips and parking spots stay on this phone and never enter the sync folder.",
            ))
            Azione(testo("Cancella la cronologia", "Clear the history")) { chiedi = true }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (chiedi) VelaDialog(
        onDismissRequest = { chiedi = false }, title = testo("Cancellare la cronologia?", "Clear the history?"),
        confirmText = testo("Cancella", "Clear"), onConfirm = { vm.clearAllHistory(); chiedi = false },
        dismissText = testo("Annulla", "Cancel"), onDismiss = { chiedi = false },
    ) { Text(testo("Ricerche, luoghi recenti, viaggi salvati e parcheggi. I preferiti restano. Non si può annullare.", "Searches, recent places, saved trips and parking spots. Favorites stay. This cannot be undone."), style = MaterialTheme.typography.bodyMedium) }
}

/** Apre un sito nel browser scelto dal telefono. */
internal fun apri(c: Context, indirizzo: String) {
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(indirizzo)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { android.widget.Toast.makeText(c, indirizzo, android.widget.Toast.LENGTH_LONG).show() }
}
