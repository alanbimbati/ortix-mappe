package it.ortix.mappe.mappa

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vela.ui.HouseNumbers
import app.vela.ui.map.MapLayerOrder
import app.vela.ui.map.StyleStack
import app.vela.ui.map.place
import it.ortix.mappe.civici.Civici
import it.ortix.mappe.civici.GestoreCivici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val STRATO = "vela-addr-civici"
private const val FONTE = "vela-addr-src-civici"

/**
 * I civici scaricati, scritti sulla mappa da vicino. Si ricaricano solo quando la vista esce dal riquadro già letto.
 * Dove l'archivio nazionale basta si nasconde lo strato di OpenStreetMap, o lo stesso numero si vedrebbe due volte.
 * [altri]: cambia quando [app.vela.ui.map.VelaMapView] rifà gli strati dei numeri e toglie anche questo.
 */
@Composable
internal fun CiviciSullaMappa(mappa: MapLibreMap?, stile: Style?, scuro: Boolean, satellite: Boolean, altri: Any?) {
    val stato by GestoreCivici.stato.collectAsStateWithLifecycle()
    val ferma = remember { Channel<Unit>(Channel.CONFLATED) }
    DisposableEffect(mappa) {
        val l = MapLibreMap.OnCameraIdleListener { ferma.trySend(Unit) }
        mappa?.addOnCameraIdleListener(l)
        onDispose { mappa?.removeOnCameraIdleListener(l) }
    }
    LaunchedEffect(mappa, stile, scuro, satellite, altri, stato.versione) {
        val m = mappa ?: return@LaunchedEffect
        val s = stile ?: return@LaunchedEffect
        if (!Civici.attivi) {
            if (s.isFullyLoaded) runCatching { s.removeLayer(STRATO); s.removeSource(FONTE); basemap(s, true) }
            return@LaunchedEffect
        }
        var letto: LatLngBounds? = null
        ferma.trySend(Unit)
        for (x in ferma) {
            if (!s.isFullyLoaded) continue
            if (m.cameraPosition.zoom < HouseNumbers.minZoom() - 0.2) continue
            val v = m.projection.visibleRegion.latLngBounds
            if (letto?.contains(v) == true && s.getLayer(STRATO) != null) continue
            // Mezza vista in più per lato: uno spostamento corto non rilegge.
            val dLat = v.latitudeSpan / 2; val dLng = v.longitudeSpan / 2
            // Con la mappa molto inclinata il riquadro arriva all'orizzonte: si legge solo la parte vicina.
            if (v.latitudeSpan > 0.03 || v.longitudeSpan > 0.04) continue
            val sud = v.latitudeSouth - dLat; val nord = v.latitudeNorth + dLat
            val ovest = v.longitudeWest - dLng; val est = v.longitudeEast + dLng
            val (dati, bastano) = withContext(Dispatchers.IO) {
                FeatureCollection.fromFeatures(
                    Civici.nelRiquadro(sud, ovest, nord, est).map { c ->
                        Feature.fromGeometry(Point.fromLngLat(c.lng, c.lat)).apply { addStringProperty("number", c.testo) }
                    },
                ) to Civici.bastano(v.center.latitude, v.center.longitude)
            }
            if (!s.isFullyLoaded) continue
            runCatching {
                val fonte = s.getSourceAs<GeoJsonSource>(FONTE)
                if (fonte == null) s.addSource(GeoJsonSource(FONTE, dati, GeoJsonOptions().withMaxZoom(17))) else fonte.setGeoJson(dati)
                if (s.getLayer(STRATO) == null) s.place(strato(scuro, satellite), MapLayerOrder.addressNumbers(StyleStack(s)))
                basemap(s, !bastano)
                letto = LatLngBounds.from(nord, est, sud, ovest)
            }.onFailure { android.util.Log.w("OrtixCivici", "strato: ${it.javaClass.simpleName}") }
        }
    }
}

private fun basemap(s: Style, visibile: Boolean) {
    s.getLayer("vela-housenumber")?.let { l ->
        val v = if (visibile) Property.VISIBLE else Property.NONE
        if (l.visibility.value != v) l.setProperties(PropertyFactory.visibility(v))
    }
}

/** Lo stesso aspetto dei numeri di Vela: cedono il posto a ogni altra scritta. */
private fun strato(scuro: Boolean, satellite: Boolean) = SymbolLayer(STRATO, FONTE).apply {
    val z = HouseNumbers.minZoom()
    setMinZoom(z)
    setProperties(
        PropertyFactory.textField(Expression.get("number")),
        PropertyFactory.textOpacity(Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(z, 0f), Expression.stop(z + 0.6f, 1f))),
        PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
        PropertyFactory.textSize(10.5f),
        PropertyFactory.textColor(if (satellite) "#ffffff" else if (scuro) "#c3c9bd" else "#5c6158"),
        PropertyFactory.textHaloColor(if (satellite) "#000000" else if (scuro) "#1b2432" else "#ffffff"),
        PropertyFactory.textHaloWidth(if (satellite) 1.8f else 1f),
        PropertyFactory.textIgnorePlacement(true),
    )
}
