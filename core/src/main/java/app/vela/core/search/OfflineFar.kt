package app.vela.core.search

import app.vela.core.model.LatLng
import app.vela.core.model.Place
import app.vela.core.model.distanceTo
import app.vela.core.util.PlaceNames

/**
 * Offline search reads every downloaded region (SPEC 5.6, Offline search). With nothing near the
 * view matching, a loose match from another continent led the list ("hamburg" typed in Munich
 * listed a place in Delaware, 4,145 miles away). A row farther than [maxKm] from [near] stays only
 * when its name is the query as typed: a city or a park in a region downloaded for a trip is still
 * found by its name. Ortix: a house number from the national archive always stays, it matched by
 * street and number and the town asked for may be far from the view.
 */
object OfflineFar {
    const val MAX_KM = 300.0

    fun keep(query: String, rows: List<Place>, near: LatLng?, maxKm: Double = MAX_KM): List<Place> {
        if (near == null || maxKm <= 0.0) return rows
        val q = PlaceNames.normalized(query)
        return rows.filter { p ->
            p.location.distanceTo(near) <= maxKm * 1000.0 || it.ortix.mappe.civici.Civici.nostro(p) || (q.isNotEmpty() && PlaceNames.normalized(p.name) == q)
        }
    }

    /** Dial `offlineFarKm` (SPEC 11.5): the distance past which a loosely matching row is left out; 0 keeps every row. */
    fun maxKm(): Double =
        app.vela.core.config.CalibrationStore.latest.tune("offlineFarKm", MAX_KM).takeIf { it.isFinite() }?.coerceIn(0.0, 20000.0) ?: MAX_KM
}
