package it.ortix.mappe.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vela.ui.VelaDialog
import app.vela.ui.icons.SymOutlined
import app.vela.ui.settings.GroupDivider
import app.vela.ui.settings.Hint
import app.vela.ui.settings.PageIntro
import app.vela.ui.settings.SettingsGroup
import app.vela.ui.settings.SettingsScaffold
import it.ortix.mappe.sync.Conflitto
import it.ortix.mappe.sync.Decisione
import it.ortix.mappe.sync.OrtixSync
import it.ortix.mappe.sync.Perche
import it.ortix.mappe.sync.Raccolta
import it.ortix.mappe.sync.Segnale
import it.ortix.mappe.sync.Tipo
import it.ortix.mappe.sync.Variante
import it.ortix.mappe.sync.Voce
import java.text.DateFormat
import java.util.Date
import kotlinx.serialization.json.JsonPrimitive

/** Cartella condivisa: scelta, stato, conflitti, annulla. */
@Composable
internal fun PaginaSync(onBack: () -> Unit, riavvia: () -> Unit) {
    val s by OrtixSync.stato.collectAsStateWithLifecycle()
    val c = LocalContext.current
    var annulla by remember { mutableStateOf(false) }
    var scollega by remember { mutableStateOf(false) }
    val scegli = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u -> if (u != null) OrtixSync.scegli(c, u) }
    SettingsScaffold(testo("Cartella condivisa", "Shared folder"), onBack) { primo ->
        PageIntro(testo(
            "Preferiti, elenchi, percorsi salvati e impostazioni in file aperti (GeoJSON e JSON), in una cartella scelta da te. Con Syncthing arrivano sugli altri tuoi dispositivi. Ricerche, posizioni, viaggi e parcheggi restano solo su questo telefono.",
            "Favorites, lists, saved routes and settings in open files (GeoJSON and JSON), in a folder you choose. Syncthing brings them to your other devices. Searches, positions, trips and parking spots stay on this phone only.",
        ))
        SettingsGroup {
            if (s.cartella == null) {
                Riga(testo("Nessuna cartella", "No folder"), testo("Finché non la scegli, i dati restano solo sul telefono.", "Until you choose one, the data stays on the phone only."))
                Azione(testo("Scegli la cartella", "Choose the folder"), primo, forte = true) { scegli.launch(null) }
            } else {
                Riga(s.cartella!!, quando(s.ultima))
                when {
                    s.inCorso -> Stato(SymOutlined.Refresh, testo("Unisco i dati con i file della cartella…", "Merging with the folder's files…"))
                    s.errore != null -> Stato(SymOutlined.Warning, s.errore!!)
                    s.conflitti.isNotEmpty() -> Stato(SymOutlined.Warning, if (s.conflitti.size == 1) testo("1 conflitto da risolvere", "1 conflict to resolve") else testo("${s.conflitti.size} conflitti da risolvere", "${s.conflitti.size} conflicts to resolve"))
                    s.ultima > 0 -> Stato(SymOutlined.Check, testo("I file della cartella corrispondono al telefono", "The folder's files match the phone"))
                }
                if (s.ultima > 0 && !s.inCorso && s.errore == null) when (s.segnale) {
                    Segnale.QUI -> Hint(testo("È una cartella di Syncthing. Da qui non si vede se gli altri dispositivi hanno già ricevuto i file: lo dice l'app Syncthing.", "It is a Syncthing folder. Whether the other devices have the files cannot be seen from here: the Syncthing app tells you."))
                    Segnale.SOPRA -> Hint(testo("È dentro una cartella di Syncthing. Se gli altri dispositivi hanno già ricevuto i file lo dice l'app Syncthing.", "It is inside a Syncthing folder. Whether the other devices have the files, the Syncthing app tells you."))
                    Segnale.NON_TROVATO -> Hint(testo("Non vedo il segnale di Syncthing (.stfolder): i file sono pronti, ma forse nessuno li porta altrove.", "Syncthing's marker (.stfolder) is not visible: the files are ready, but perhaps nothing carries them elsewhere."))
                }
                s.esito?.problemi?.forEach { (f, nuovo) ->
                    Stato(SymOutlined.Warning, if (nuovo) testo("$f è di una versione più recente dell'app: non l'ho toccato. Aggiorna Ortix Mappe.", "$f is from a newer version of the app: left untouched. Update Ortix Mappe.")
                    else testo("$f era rovinato: l'ho rifatto dai dati del telefono e ho tenuto una copia.", "$f was damaged: it was rebuilt from the phone's data and a copy was kept."))
                }
                Row { Azione(testo("Unisci ora", "Merge now"), primo, forte = true) { OrtixSync.sincronizza(c) }; Azione(testo("Scollega", "Disconnect")) { scollega = true } }
            }
        }
        StatoOrtix()
        if (s.riavvia) SettingsGroup {
            Riga(testo("Impostazioni aggiornate", "Settings updated"), testo("Valgono dal prossimo avvio.", "They apply from the next launch."))
            Azione(testo("Riavvia l'app", "Restart the app"), onClick = riavvia)
        }
        if (s.conflitti.isNotEmpty()) {
            SettingsGroup(title = testo("Conflitti", "Conflicts")) {
                Hint(testo("Lo stesso dato è stato cambiato in due modi. Finché non scegli, ogni telefono tiene il suo.", "The same item was changed in two ways. Until you choose, each phone keeps its own."))
                if (s.conflitti.size > 1) Azione(testo("Usa tutte le proposte", "Use every suggestion")) { OrtixSync.sincronizza(c, s.conflitti.map { it.scelta(it.proposta) }) }
                s.conflitti.take(MOSTRATI).forEach { k -> GroupDivider(); Scelta(k) { i -> OrtixSync.sincronizza(c, listOf(k.scelta(i))) } }
                if (s.conflitti.size > MOSTRATI) Hint(testo("Altri ${s.conflitti.size - MOSTRATI} dopo questi.", "${s.conflitti.size - MOSTRATI} more after these."))
            }
        }
        if (s.annullabile != null) SettingsGroup {
            Riga(testo("Ultima unione", "Last merge"), testo("Prima di cambiare i dati del telefono ne ho tenuto una copia. Puoi tornare a com'erano.", "A copy of the phone's data was kept before changing it. You can go back to it."))
            Azione(testo("Annulla l'unione", "Undo the merge")) { annulla = true }
        }
        SettingsGroup(title = testo("Come condividerla", "How to share it")) {
            Hint(testo(
                "1. Crea una cartella, per esempio «Ortix Mappe», e sceglila qui.\n2. In Syncthing tocca «Aggiungi cartella» e indica la stessa.\n3. Condividila con gli altri tuoi dispositivi e accettala là.\n4. Sull'altro telefono installa Ortix Mappe e scegli la cartella ricevuta.",
                "1. Create a folder, for example “Ortix Mappe”, and choose it here.\n2. In Syncthing tap “Add folder” and pick the same one.\n3. Share it with your other devices and accept it there.\n4. On the other phone install Ortix Mappe and choose the received folder.",
            ))
            Hint(testo("L'unione parte da sola quando apri e quando lasci l'app.", "Merging runs by itself when you open and when you leave the app."))
        }
        Spacer(Modifier.height(24.dp))
    }
    if (annulla) VelaDialog(
        onDismissRequest = { annulla = false }, title = testo("Annullare l'ultima unione?", "Undo the last merge?"),
        confirmText = testo("Torna indietro", "Go back"), onConfirm = { annulla = false; OrtixSync.annulla(c) },
        dismissText = testo("Annulla", "Cancel"), onDismiss = { annulla = false },
    ) { Text(testo("Preferiti, elenchi, percorsi e impostazioni tornano a com'erano prima, qui e sugli altri dispositivi. Ciò che hai cambiato dopo si perde.", "Favorites, lists, routes and settings go back to how they were, here and on the other devices. What you changed since is lost."), style = MaterialTheme.typography.bodyMedium) }
    if (scollega) VelaDialog(
        onDismissRequest = { scollega = false }, title = testo("Scollegare la cartella?", "Disconnect the folder?"),
        confirmText = testo("Scollega", "Disconnect"), onConfirm = { scollega = false; OrtixSync.scollega(c) },
        dismissText = testo("Annulla", "Cancel"), onDismiss = { scollega = false },
    ) { Text(testo("I dati restano sul telefono e i file restano nella cartella. Smettono solo di aggiornarsi.", "The data stays on the phone and the files stay in the folder. They just stop being updated."), style = MaterialTheme.typography.bodyMedium) }
}

private const val MOSTRATI = 30

private fun Conflitto.scelta(i: Int) = Decisione(tipo, voce, campo, varianti[i].valore)

private fun quando(t: Long): String = if (t == 0L) testo("Mai unita", "Never merged")
else testo("Ultima unione: ", "Last merge: ") + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, app.vela.ui.AppLocale.effective()).format(Date(t))

@Composable
private fun Stato(icona: ImageVector, parole: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icona, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text(parole, style = MaterialTheme.typography.bodyMedium)
    }
}

/** I valori uno sotto l'altro, con chi li ha scritti; quello proposto lo dice a parole e spiega perché. */
@Composable
private fun Scelta(k: Conflitto, scegli: (Int) -> Unit) {
    Riga("${k.nome ?: genere(k)} · ${campo(k)}", when (k.perche) {
        Perche.PIU_RECENTE -> testo("Propongo il più recente.", "The most recent one is suggested.")
        Perche.NON_PERDERE -> testo("Propongo quello che non fa perdere nulla.", "The one that loses nothing is suggested.")
        Perche.CONTIENE_ALTRA -> testo("Propongo il testo che contiene già l'altro.", "The text that already contains the other is suggested.")
        Perche.GIA_IN_CARTELLA -> testo("Propongo quello già in uso negli altri dispositivi.", "The one the other devices already use is suggested.")
    })
    k.varianti.forEachIndexed { i, v ->
        Riga(valore(k, v), testo("Da ", "From ") + v.da + ", " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, app.vela.ui.AppLocale.effective()).format(Date(v.quando))) {
            Azione(if (i == k.proposta) testo("Usa questo (proposto)", "Use this (suggested)") else testo("Usa questo", "Use this"), forte = i == k.proposta) { scegli(i) }
        }
    }
}

private fun genere(k: Conflitto) = when (k.voce.substringBefore(':')) {
    "casa" -> testo("Casa", "Home"); "lavoro" -> testo("Lavoro", "Work"); "elenco" -> testo("Elenco", "List"); "percorso" -> testo("Percorso", "Route")
    "impostazioni" -> testo("Impostazioni", "Settings"); else -> testo("Luogo", "Place")
}

private fun campo(k: Conflitto): String = when (k.campo) {
    Voce.CANCELLATO -> testo("eliminato o no", "deleted or not"); "name" -> testo("nome", "name"); "address" -> testo("indirizzo", "address")
    "note" -> testo("nota", "note"); "icon" -> testo("icona", "icon"); "color" -> testo("colore", "color"); "posizione" -> testo("posizione", "position")
    "pinned" -> testo("in evidenza", "pinned"); "description" -> testo("descrizione", "description"); "shapes" -> testo("disegni", "drawings")
    "theme_mode" -> testo("tema", "theme"); "app_language" -> testo("lingua", "language"); "imperial" -> testo("miglia al posto dei chilometri", "miles instead of kilometers")
    "ui_scale" -> testo("grandezza dell'interfaccia", "interface size"); "map_look" -> testo("aspetto della mappa", "map look"); "avoid_tolls" -> testo("evita i pedaggi", "avoid tolls")
    "avoid_highways" -> testo("evita le autostrade", "avoid highways"); "avoid_ferries" -> testo("evita i traghetti", "avoid ferries"); "voice_volume" -> testo("volume della voce", "voice volume")
    "voice_speed" -> testo("velocità della voce", "voice speed"); "spoken_directions" -> testo("indicazioni a voce", "spoken directions")
    else -> k.campo.replace('_', ' ')
}

private fun valore(k: Conflitto, v: Variante): String {
    if (k.campo == Voce.CANCELLATO) return if (v.valore == Voce.VERO) testo("Eliminato", "Deleted") else testo("Tenuto e modificato", "Kept and changed")
    val x = v.valore ?: return testo("(vuoto)", "(empty)")
    if (k.tipo == Tipo.IMPOSTAZIONI) return when (val p = Raccolta.preferenza(x)) { true -> testo("Sì", "Yes"); false -> "No"; null -> "?"; else -> p.toString() }
    return ((x as? JsonPrimitive)?.content ?: x.toString()).let { if (it.length > 200) it.take(200) + "…" else it }
}
