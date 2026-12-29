package it.ortix.mappe.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vela.ui.VelaDialog
import app.vela.ui.dpadHighlight
import app.vela.ui.settings.GroupDivider
import app.vela.ui.settings.Hint
import app.vela.ui.settings.PageIntro
import app.vela.ui.settings.SettingsGroup
import app.vela.ui.settings.SettingsScaffold
import it.ortix.mappe.civici.GestoreCivici
import it.ortix.mappe.civici.Regione
import it.ortix.mappe.civici.Regioni

/** Regioni dei civici: peso, scaricamento, aggiornamento, eliminazione. */
@Composable
internal fun PaginaCivici(suggerita: Regione?, onBack: () -> Unit) {
    val s by GestoreCivici.stato.collectAsStateWithLifecycle()
    val c = LocalContext.current
    var togli by remember { mutableStateOf<Regione?>(null) }
    val scegli = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) GestoreCivici.importa(c, u) }
    SettingsScaffold(testo("Numeri civici", "House numbers"), onBack) { primo ->
        PageIntro(testo(
            "I civici italiani dell'archivio nazionale ANNCSU (Agenzia delle Entrate e Istat). Scarica le regioni che ti servono: poi la ricerca funziona anche senza rete.",
            "Italian house numbers from the national archive ANNCSU (Agenzia delle Entrate and Istat). Download the regions you need: search then works offline too.",
        ))
        s.errore?.let { e ->
            SettingsGroup { Hint(e); Azione(testo("Chiudi", "Close")) { GestoreCivici.scordaErrore() } }
        }
        CiviciDaAggiornare()
        s.lavoro?.let { l ->
            SettingsGroup {
                val nome = l.regione?.nome ?: testo("File scelto", "Chosen file")
                Riga(nome, if (l.fase == GestoreCivici.Fase.SCARICO) testo("Scarico…", "Downloading…") else testo("Preparo i civici sul telefono…", "Preparing the house numbers on the phone…"))
                val m = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                if (l.parte < 0) LinearProgressIndicator(m) else LinearProgressIndicator({ l.parte }, m)
                if (s.coda.isNotEmpty()) Hint(testo("In coda: ", "Queued: ") + s.coda.joinToString { it.nome })
                Azione(testo("Annulla", "Cancel")) { GestoreCivici.annulla() }
            }
        }
        val ordine = listOfNotNull(suggerita?.takeIf { it.codice !in s.pronte }) + s.pronte.values.map { it.regione } +
            Regioni.tutte.filter { it != suggerita && it.codice !in s.pronte }
        SettingsGroup {
            ordine.distinct().forEachIndexed { i, r ->
                if (i > 0) GroupDivider()
                val p = s.pronte[r.codice]
                val conta = p?.civici ?: r.civici; val pos = p?.conPosizione ?: r.conPosizione
                val quota = if (conta > 0) testo("${migliaia(conta)} civici, ${pos * 100L / conta}% con posizione", "${migliaia(conta)} numbers, ${pos * 100L / conta}% with a position") else ""
                val peso = if (p != null) testo("Scaricata il ${giorno(p.scaricata)}, occupa ${p.byte / 1_000_000} MB", "Downloaded ${giorno(p.scaricata)}, takes ${p.byte / 1_000_000} MB")
                else testo("Scarica ${r.scaricaMb} MB, occupa circa ${r.occupaMb} MB", "Downloads ${r.scaricaMb} MB, takes about ${r.occupaMb} MB")
                val vecchia = if (p?.vecchia == true) testo("\nPreparata da una versione precedente dell'app: aggiornala.", "\nPrepared by an earlier version of the app: update it.") else ""
                Riga(r.nome + if (r == suggerita && p == null) testo(" (qui)", " (here)") else "", "$peso\n$quota$vecchia") {
                    val fermo = s.lavoro?.regione == r || r in s.coda
                    if (!fermo) Azione(if (p == null) testo("Scarica", "Download") else testo("Aggiorna", "Update"), if (i == 0) primo else Modifier) { GestoreCivici.scarica(c, r) }
                    if (p != null) Azione(testo("Elimina", "Delete")) { togli = r }
                }
            }
        }
        SettingsGroup {
            Riga(testo("Da un file", "From a file"), testo(
                "Se il sito non risponde, scarica lo ZIP di una regione dal sito dell'Agenzia delle Entrate e aprilo qui.",
                "If the site does not answer, download a region's ZIP from the Agenzia delle Entrate site and open it here.",
            ))
            Azione(testo("Scegli il file", "Choose the file")) { runCatching { scegli.launch(arrayOf("application/zip", "application/octet-stream")) } }
        }
        Hint(testo(
            "Dove l'archivio non ha la posizione di un civico, l'app lo dice e mostra il più vicino sulla stessa via. Conteggi e pesi: edizione del ${Regioni.EDIZIONE}. Dati © Agenzia delle Entrate e Istat, CC BY 4.0.",
            "Where the archive has no position for a number, the app says so and shows the nearest one on the same street. Counts and sizes: edition of ${Regioni.EDIZIONE}. Data © Agenzia delle Entrate and Istat, CC BY 4.0.",
        ))
        Spacer(Modifier.height(24.dp))
    }
    togli?.let { r ->
        VelaDialog(
            onDismissRequest = { togli = null }, title = testo("Eliminare i civici di ${r.nome}?", "Delete the house numbers of ${r.nome}?"),
            confirmText = testo("Elimina", "Delete"), onConfirm = { GestoreCivici.togli(c, r); togli = null },
            dismissText = testo("Annulla", "Cancel"), onDismiss = { togli = null },
        ) { Text(testo("Potrai scaricarli di nuovo.", "You can download them again."), style = MaterialTheme.typography.bodyMedium) }
    }
}

/** Titolo, spiegazione e, sotto, i pulsanti. */
@Composable
internal fun Riga(titolo: String, sotto: String?, pulsanti: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(titolo, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
        if (!sotto.isNullOrBlank()) Text(sotto.trim(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        if (pulsanti != null) Row(verticalAlignment = Alignment.CenterVertically) { pulsanti() }
    }
}

@Composable
internal fun Azione(scritta: String, modifier: Modifier = Modifier, forte: Boolean = false, onClick: () -> Unit) {
    val m = modifier.padding(horizontal = 8.dp).dpadHighlight(ButtonDefaults.textShape)
    if (forte) FilledTonalButton(onClick, m) { Text(scritta) } else TextButton(onClick, m) { Text(scritta) }
}
