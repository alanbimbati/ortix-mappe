package it.ortix.mappe.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vela.offline.PmtilesRegionStore
import app.vela.ui.map.MapUiState
import app.vela.ui.map.MapViewModel
import app.vela.ui.VelaDialog
import app.vela.ui.dpadFieldEscape
import app.vela.ui.dpadHighlight
import app.vela.ui.settings.GroupDivider
import app.vela.ui.settings.Hint
import app.vela.ui.settings.SettingsGroup
import it.ortix.mappe.ponte.Ponte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Quello che il ponte consegna adesso a Ortix Moto: lo si chiede al ponte stesso. */
private fun perMoto(c: Context): List<String> = runCatching {
    c.contentResolver.query(Uri.parse("content://${Ponte.AUTHORITY}/regioni"), null, null, null, null)!!.use { r ->
        buildList { while (r.moveToNext()) if (r.getInt(r.getColumnIndexOrThrow("mondo")) == 0) add(r.getString(r.getColumnIndexOrThrow("nome"))) }
    }
}.getOrDefault(emptyList())

/** Wi-Fi (o cavo) non a consumo: l'hotspot di un telefono su SIM risulta a consumo. */
private fun senzaConsumo(c: Context): Boolean {
    val cm = c.getSystemService(ConnectivityManager::class.java) ?: return false
    val rete = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return !cm.isActiveNetworkMetered &&
        (rete.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || rete.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
}

private fun nome(r: PmtilesRegionStore.Region) = if (r.id.startsWith("italy")) Ponte.nome(r.id) else r.name

private fun mb(v: Double) = "${Math.ceil(v).toInt()} MB"

/** «Mappe offline»: che cosa vede Ortix Moto, e la sola mappa di una regione. */
@Composable
internal fun MappeRegioni(vm: MapViewModel, state: MapUiState, aree: Int) {
    val c = LocalContext.current
    var giro by remember { mutableIntStateOf(0) }
    val viste by produceState<List<String>?>(null, giro, aree, state.routingDownloadingId, state.areaDownloadPct) {
        value = withContext(Dispatchers.IO) { perMoto(c) }
    }
    SettingsGroup {
        viste?.let { v ->
            Text(
                testo("Mappe disponibili per Ortix Moto: ${v.size}", "Maps available to Ortix Moto: ${v.size}") +
                    if (v.isEmpty()) "" else " (${v.distinct().joinToString(", ")})",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }

    var catalogo by remember { mutableStateOf<List<PmtilesRegionStore.Region>?>(null) }
    var letto by remember { mutableStateOf(false) }
    var prova by remember { mutableIntStateOf(0) }
    LaunchedEffect(prova) { letto = false; catalogo = vm.regionMapCatalog(); letto = true }
    val qui = remember(giro, state.routingDownloadingId, state.routingInstalledIds) { vm.regionMapInstalled() }
    var cerca by remember { mutableStateOf("") }
    var chiedi by remember { mutableStateOf<PmtilesRegionStore.Region?>(null) }
    fun scarica(r: PmtilesRegionStore.Region) { if (senzaConsumo(c)) vm.downloadRegionMap(r) else chiedi = r }

    SettingsGroup(title = testo("Mappe delle regioni (solo mappa)", "Region maps (map only)")) {
        Hint(testo(
            "La sola mappa, senza percorsi, ricerca, edifici né civici. Ortix Moto la usa per disegnare i giri.",
            "The map alone, without routing, search, buildings or house numbers. Ortix Moto draws rides on it.",
        ))
        val tutte = catalogo
        if (tutte == null) {
            if (letto) {
                Hint(testo("Non riesco a leggere l'elenco: serve la rete.", "The list cannot be read: a network is needed."))
                TextButton(onClick = { prova++ }, modifier = Modifier.padding(horizontal = 8.dp).dpadHighlight(CircleShape)) { Text(testo("Riprova", "Try again")) }
            } else Hint(testo("Leggo l'elenco…", "Reading the list…"))
        } else {
            val q = cerca.trim()
            val mostrate = tutte.filter { r ->
                if (q.length >= 2) nome(r).contains(q, true) || r.name.contains(q, true) else r.id in qui || r.id.startsWith("italy")
            }.sortedWith(compareBy<PmtilesRegionStore.Region> { it.id !in qui }.thenBy { nome(it) }).take(30)
            mostrate.forEach { r ->
                GroupDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(nome(r), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (r.id in qui) testo("Sul telefono, ${mb(r.sizeMb)}", "On this phone, ${mb(r.sizeMb)}") else mb(r.sizeMb),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val libero = state.routingDownloadingId == null && state.poiPackDownloadingId == null && state.regionUpdatingId == null
                    if (r.id !in qui) {
                        FilledTonalButton(onClick = { scarica(r) }, enabled = libero, modifier = Modifier.dpadHighlight(CircleShape)) { Text(testo("Scarica", "Download")) }
                    } else {
                        if (r.rev > vm.regionMapRev(r.id)) {
                            FilledTonalButton(onClick = { scarica(r) }, enabled = libero, modifier = Modifier.dpadHighlight(CircleShape)) { Text(testo("Aggiorna", "Update")) }
                        }
                        TextButton(onClick = { vm.deleteRegionMap(r.id); giro++ }, enabled = libero, modifier = Modifier.dpadHighlight(CircleShape)) { Text(testo("Elimina", "Delete")) }
                    }
                }
            }
            GroupDivider()
            OutlinedTextField(
                value = cerca, onValueChange = { cerca = it }, singleLine = true, shape = CircleShape,
                colors = app.vela.ui.settings.settingsFieldColors(),
                placeholder = { Text(testo("Cerca un'altra regione", "Search for another region")) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).dpadFieldEscape(),
            )
        }
    }
    chiedi?.let { r ->
        VelaDialog(
            onDismissRequest = { chiedi = null }, title = testo("Scaricare senza Wi-Fi?", "Download without Wi-Fi?"),
            confirmText = testo("Scarica ${mb(r.sizeMb)}", "Download ${mb(r.sizeMb)}"), onConfirm = { chiedi = null; vm.downloadRegionMap(r) },
            dismissText = testo("Annulla", "Cancel"), onDismiss = { chiedi = null },
        ) {
            Text(
                testo(
                    "Questa connessione è a consumo o non è Wi-Fi: la mappa di ${nome(r)} pesa ${mb(r.sizeMb)}.",
                    "This connection is metered or is not Wi-Fi: the ${nome(r)} map weighs ${mb(r.sizeMb)}.",
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
