package it.ortix.mappe.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vela.ui.VelaDialog
import app.vela.ui.dpadHighlight
import app.vela.ui.settings.Hint
import app.vela.ui.settings.SettingsGroup
import it.ortix.centro.CentroOrtix
import it.ortix.mappe.sync.OrtixSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private tailrec fun Context.attivita(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.attivita()
    else -> null
}

private class Visto(val stato: CentroOrtix.Stato, val dispositivi: List<CentroOrtix.Dispositivo>)

/** Lo stato di Syncthing della cartella di Ortix Mappe, come lo conosce Ortix. */
@Composable
internal fun StatoOrtix() {
    val c = LocalContext.current
    val attivita: Activity? = remember(c) { c.attivita() }
    val centro = remember { CentroOrtix(c) }
    var giro by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { giro++; OrtixSync.daOrtix(c) }
    val visto by produceState<Visto?>(null, giro) {
        value = withContext(Dispatchers.IO) { centro.stato().let { Visto(it, if (it.assegnata) centro.dispositivi() else emptyList()) } }
    }
    SettingsGroup(title = testo("Syncthing, secondo Ortix", "Syncthing, as Ortix sees it")) {
        val v = visto
        val s = v?.stato
        @Composable
        fun tasto(parole: String, azione: () -> Unit) =
            TextButton(onClick = azione, modifier = Modifier.padding(horizontal = 8.dp).dpadHighlight(CircleShape)) { Text(parole) }
        fun apriOrtix() {
            c.packageManager.getLaunchIntentForPackage(CentroOrtix.PACCHETTO)?.let { runCatching { c.startActivity(it) } }
        }
        when {
            v == null || s == null -> Unit
            !s.disponibile -> Hint(testo(
                "Con l'app Ortix (0.9.0 o successiva) qui si vede se la cartella è condivisa, con chi, se è allineata e gli eventuali conflitti. Senza, la cartella scelta sopra funziona lo stesso: la condivisione si fa da Syncthing.",
                "With the Ortix app (0.9.0 or later) this shows whether the folder is shared, with whom, whether it is up to date and any conflicts. Without it the folder chosen above works all the same: sharing is done in Syncthing.",
            ))
            !s.assegnata -> {
                Hint(s.spiegazione)
                tasto(testo("Chiedi a Ortix la cartella", "Ask Ortix for the folder")) { attivita?.let { centro.richiediCartella(it) } }
            }
            else -> {
                Hint(s.percorso.orEmpty())
                Hint(s.spiegazione)
                v.dispositivi.forEach {
                    val come = when {
                        it.aggiornato -> testo("allineato", "up to date")
                        it.collegato -> testo("collegato", "connected")
                        else -> testo("non collegato", "not connected")
                    }
                    Hint("${it.nome}: $come")
                }
                if (s.conflitti > 0) Hint(testo("Conflitti nella cartella: ${s.conflitti}", "Conflicts in the folder: ${s.conflitti}"))
                tasto(testo("Usa questa cartella in Ortix Mappe", "Use this folder in Ortix Mappe")) {
                    centro.accesso(s)?.uri?.let { OrtixSync.scegli(c, it) }
                }
                tasto(testo("Condividi con altri dispositivi", "Share with other devices")) { attivita?.let { centro.richiediCondivisione(it) } }
                tasto(testo("Apri Ortix", "Open Ortix")) { apriOrtix() }
            }
        }
    }
}

/** Una volta sola, se Ortix c'è e non ha ancora dato la cartella: la propone. */
@Composable
internal fun PropostaOrtix() {
    val c = LocalContext.current
    val s by OrtixSync.stato.collectAsStateWithLifecycle()
    if (!s.proponi) return
    VelaDialog(
        onDismissRequest = { OrtixSync.proposta(c) }, title = testo("Tenere i tuoi luoghi in Ortix?", "Keep your places in Ortix?"),
        confirmText = testo("Sì, chiedi a Ortix", "Yes, ask Ortix"),
        onConfirm = { OrtixSync.proposta(c); c.attivita()?.let { CentroOrtix(c).richiediCartella(it) } },
        dismissText = testo("Non ora", "Not now"), onDismiss = { OrtixSync.proposta(c) },
    ) {
        Text(
            testo(
                "Preferiti, elenchi, percorsi salvati e impostazioni vanno nella cartella Ortix/Mappe, che da Ortix puoi condividere con un altro dispositivo. Sul telefono non si perde niente. Puoi farlo anche dopo da Impostazioni, «Cartella condivisa».",
                "Favorites, lists, saved routes and settings go into the Ortix/Mappe folder, which Ortix can share with another device. Nothing on the phone is lost. You can also do it later in Settings, “Shared folder”.",
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
