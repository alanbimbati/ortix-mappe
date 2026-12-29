package it.ortix.mappe.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.vela.R
import app.vela.ui.VelaMark
import app.vela.ui.WelcomeButton
import app.vela.ui.icons.SymOutlined

/** Il primo avvio: che cosa fa l'app e che cosa esce dal telefono. Una pagina, nessuna scelta da fare. */
@Composable
internal fun Benvenuto(onInizia: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            VelaMark(84.dp)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(32.dp))
            Punto(SymOutlined.Home, testo("Trova i numeri civici", "Finds house numbers"), testo(
                "Usa l'archivio nazionale italiano insieme a OpenStreetMap. Se un numero manca lo dice, e mostra il più vicino.",
                "It uses Italy's national archive together with OpenStreetMap. If a number is missing it says so, and shows the nearest."))
            Punto(SymOutlined.CloudDownload, testo("Funziona anche senza rete", "Works offline too"), testo(
                "Scarica la tua regione da Impostazioni: prima i civici, poi mappa e percorsi.",
                "Download your region from Settings: house numbers first, then the map and routes."))
            Punto(SymOutlined.Shield, testo("Niente Google, niente account", "No Google, no account"), testo(
                "Con la rete attiva, mappa e ricerca passano da servizi di OpenStreetMap, che vedono la zona e il testo cercato. L'elenco è in Servizi e privacy.",
                "Online, the map and search use OpenStreetMap services, which see the area and the text searched. The list is under Services and privacy."))
            Spacer(Modifier.height(32.dp))
            WelcomeButton(testo("Inizia", "Start"), onGetStarted = onInizia)
        }
    }
}

@Composable
private fun Punto(icona: ImageVector, titolo: String, sotto: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Icon(icona, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(18.dp))
        Column {
            Text(titolo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(sotto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
