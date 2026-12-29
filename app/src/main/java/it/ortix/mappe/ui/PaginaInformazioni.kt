package it.ortix.mappe.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.vela.BuildConfig
import app.vela.R
import app.vela.ui.VelaMark
import app.vela.ui.settings.GroupDivider
import app.vela.ui.settings.SettingsGroup
import app.vela.ui.settings.SettingsScaffold

private class Fonte(val nome: String, val cosa: String, val en: String, val licenza: String, val pagina: String)

private val DATI = listOf(
    Fonte("© OpenStreetMap contributors", "Mappa, strade, luoghi e parte dei civici", "Map, roads, places and part of the house numbers", "ODbL 1.0", "https://www.openstreetmap.org/copyright"),
    Fonte("ANNCSU, Agenzia delle Entrate e Istat", "Numeri civici italiani, riordinati per la ricerca", "Italian house numbers, rearranged for search", "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/deed.it"),
    Fonte("Istat", "Nomi e posizione dei Comuni", "Names and positions of the municipalities", "CC BY 4.0", "https://www.istat.it/note-legali/"),
    Fonte("Overture Maps Foundation", "Negozi e servizi nei pacchetti offline", "Shops and services in the offline packs", "CDLA-Permissive 2.0", "https://cdla.dev/permissive-2-0/"),
    Fonte("OpenMapTiles, OpenFreeMap", "Schema e stile della mappa", "Map schema and style", "BSD 3-Clause, CC BY 4.0", "https://openmaptiles.org/"),
)

private val CODICE = listOf(
    Fonte("Vela Maps, PimpinPumpkin e collaboratori", "L'app da cui nasce Ortix Mappe", "The app Ortix Mappe is built from", "GPL 3.0", "https://github.com/PimpinPumpkin/Vela"),
    Fonte("MapLibre Native", "Disegno della mappa", "Map drawing", "BSD 2-Clause", "https://maplibre.org/"),
    Fonte("OsmAnd", "Percorsi senza rete", "Offline routes", "GPL 3.0", "https://osmand.net/"),
    Fonte("sherpa-onnx", "Voce sul telefono", "On-device voice", "Apache 2.0", "https://github.com/k2-fsa/sherpa-onnx"),
    Fonte("Google Sans Flex, Vazirmatn, Noto Sans", "Caratteri", "Fonts", "SIL OFL 1.1", "https://openfontlicense.org/"),
    Fonte("Material Symbols, Maki", "Icone", "Icons", "Apache 2.0, CC0 1.0", "https://fonts.google.com/icons"),
)

@Composable
internal fun PaginaInformazioni(onBack: () -> Unit) {
    val c = LocalContext.current
    SettingsScaffold(testo("Informazioni", "About"), onBack) { primo ->
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            VelaMark(56.dp); Spacer(Modifier.width(16.dp))
            androidx.compose.foundation.layout.Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                Text(testo("Versione ", "Version ") + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SettingsGroup {
            Riga(testo("Software libero, GPL 3.0", "Free software, GPL 3.0"), testo(
                "È una versione modificata di Vela Maps, non fatta né approvata dai suoi autori. Puoi usarla, studiarla, cambiarla e ridistribuirla alle stesse condizioni. È fornita senza garanzia.",
                "It is a modified version of Vela Maps, not made or endorsed by its authors. You may use, study, change and share it under the same terms. It comes with no warranty.",
            ))
            Azione(testo("Leggi la licenza", "Read the license"), primo) { apri(c, "https://www.gnu.org/licenses/gpl-3.0.html") }
        }
        SettingsGroup(title = testo("Dati", "Data")) { Elenco(DATI) }
        SettingsGroup(title = testo("Codice, caratteri e icone", "Code, fonts and icons")) { Elenco(CODICE) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Elenco(f: List<Fonte>) {
    val c = LocalContext.current
    f.forEachIndexed { i, x ->
        if (i > 0) GroupDivider()
        Riga(x.nome, testo(x.cosa, x.en) + "\n" + testo("Licenza: ", "License: ") + x.licenza)
        Azione(testo("Apri il sito", "Open the site")) { apri(c, x.pagina) }
    }
}
