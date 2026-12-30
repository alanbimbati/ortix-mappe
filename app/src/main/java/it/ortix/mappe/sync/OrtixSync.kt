package it.ortix.mappe.sync

import it.ortix.centro.CentroOrtix
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import app.vela.core.data.PlaceListStore
import app.vela.core.data.PlaceShortcutStore
import app.vela.core.data.SavedPlaceStore
import app.vela.core.data.SavedRouteStore
import app.vela.core.model.ShortcutKind
import app.vela.core.util.AtomicFiles
import it.ortix.mappe.ui.testo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Unisce preferiti, elenchi, percorsi e impostazioni con i file della cartella scelta. Senza cartella non fa nulla. */
object OrtixSync {
    data class Stato(
        /** Il nome della cartella, o nullo se non è scelta. */
        val cartella: String? = null,
        val segnale: Segnale = Segnale.NON_TROVATO,
        val inCorso: Boolean = false,
        /** Ultima unione riuscita con i file della cartella. Non dice nulla degli altri dispositivi. */
        val ultima: Long = 0,
        val errore: String? = null,
        val esito: Esito? = null,
        val conflitti: List<Conflitto> = emptyList(),
        val annullabile: String? = null,
        val riavvia: Boolean = false,
        /** Cresce quando i dati del telefono sono cambiati da qui: chi li mostra li rilegge. */
        val versione: Int = 0,
        /** Ortix c'è e non ha ancora dato la cartella: va proposta, una volta sola. */
        val proponi: Boolean = false,
    )

    private val _stato = MutableStateFlow(Stato())
    val stato: StateFlow<Stato> = _stato
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val uno = Mutex()

    private fun pref(c: Context) = c.getSharedPreferences("ortix_sync", Context.MODE_PRIVATE)
    private fun privata(c: Context) = File(c.filesDir, "ortix-sync")

    fun avvia(c: Context) {
        val p = pref(c)
        val u = p.getString("cartella", null)?.takeIf { it.isNotEmpty() }?.let(Uri::parse)
        _stato.update { it.copy(cartella = u?.let(::nome), ultima = p.getLong("ultima", 0), annullabile = p.getString("annulla", null)) }
        if (u != null) scope.launch { runCatching { _stato.update { it.copy(conflitti = motore(c).conflitti()) } } }
    }

    /**
     * La cartella predefinita: se non ne è stata scelta una, si usa quella che Ortix ha dato a
     * quest'app (`Ortix/Mappe`). I dati del telefono restano dove sono e si uniscono ai suoi file.
     * Se Ortix c'è ma non l'ha ancora data, chiede di proporla ([Stato.proponi]).
     */
    fun daOrtix(c: Context) {
        val app = c.applicationContext
        if (pref(app).contains("cartella")) return
        scope.launch {
            val centro = CentroOrtix(app)
            val s = centro.stato()
            val passo = Predefinita.passo(
                scelta = pref(app).contains("cartella"), ortix = s.disponibile, assegnata = s.assegnata,
                proposta = pref(app).getBoolean("ortix_proposta", false),
            )
            when (passo) {
                Predefinita.Passo.NIENTE -> Unit
                Predefinita.Passo.PROPONI -> _stato.update { it.copy(proponi = true) }
                Predefinita.Passo.ADOTTA -> centro.accesso(s)?.uri?.let { scegli(app, it) }
            }
        }
    }

    /** La proposta è stata vista: non si ripete. */
    fun proposta(c: Context) {
        pref(c.applicationContext).edit().putBoolean("ortix_proposta", true).apply()
        _stato.update { it.copy(proponi = false) }
    }

    fun scegli(c: Context, u: Uri) {
        val app = c.applicationContext
        try {
            app.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (e: SecurityException) {
            _stato.update { it.copy(errore = testo("Quella cartella non dà il permesso di scrivere. Scegline un'altra.", "That folder does not allow writing. Pick another one.")) }
            return
        }
        pref(app).edit().putString("cartella", u.toString()).apply()
        _stato.update { it.copy(cartella = nome(u), errore = null, esito = null) }
        sincronizza(app)
    }

    /** Smette di usare la cartella. I file là dentro e i dati del telefono restano. */
    fun scollega(c: Context) {
        val app = c.applicationContext
        scope.launch {
            uno.withLock {
                pref(app).getString("cartella", null)?.takeIf { it.isNotEmpty() }?.let { u ->
                    runCatching { app.contentResolver.releasePersistableUriPermission(Uri.parse(u), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                }
                // Chi scollega non riceve di nuovo la cartella di Ortix da sola: resta la scelta a mano.
                pref(app).edit().remove("ultima").remove("annulla").putString("cartella", "").putBoolean("ortix_proposta", true).apply()
                File(privata(app), "stato.json").delete()
                _stato.update { Stato(versione = it.versione, riavvia = it.riavvia) }
            }
        }
    }

    fun sincronizza(c: Context, decisioni: List<Decisione> = emptyList()) {
        val app = c.applicationContext
        scope.launch {
            uno.withLock {
                val u = pref(app).getString("cartella", null)?.takeIf { it.isNotEmpty() }?.let(Uri::parse) ?: return@withLock
                _stato.update { it.copy(inCorso = true, errore = null) }
                try {
                    val dove = CartellaSaf(app.contentResolver, u)
                    val e = motore(app).giro(dove, decisioni)
                    val ora = System.currentTimeMillis()
                    pref(app).edit().putLong("ultima", ora).apply { e.copia?.let { putString("annulla", it) } }.apply()
                    _stato.update {
                        it.copy(segnale = dove.segnale(), ultima = ora, esito = e, conflitti = e.conflitti, annullabile = e.copia ?: it.annullabile,
                            riavvia = it.riavvia || e.impostazioniCambiate, versione = if (e.arrivate > 0) it.versione + 1 else it.versione)
                    }
                } catch (e: CartellaNonDisponibile) {
                    _stato.update { it.copy(errore = testo("La cartella non è raggiungibile (${e.message}). I dati sul telefono sono intatti.", "The folder cannot be reached (${e.message}). The data on the phone is untouched.")) }
                } catch (e: Exception) {
                    _stato.update { it.copy(errore = testo("L'unione si è fermata: ${e.message ?: e.javaClass.simpleName}. I dati sul telefono sono salvati in una copia.", "The merge stopped: ${e.message ?: e.javaClass.simpleName}. The phone's data is kept in a copy.")) }
                } finally {
                    _stato.update { it.copy(inCorso = false) }
                }
            }
        }
    }

    /** Riporta il telefono a com'era prima dell'ultima unione che l'ha cambiato, poi lo dice alla cartella. */
    fun annulla(c: Context) {
        val app = c.applicationContext
        scope.launch {
            val fatto = uno.withLock {
                val n = _stato.value.annullabile ?: return@withLock false
                runCatching {
                    motore(app).ripristina(File(privata(app), "copie/$n.json").readText())
                    pref(app).edit().remove("annulla").apply()
                    _stato.update { it.copy(annullabile = null, versione = it.versione + 1, riavvia = true) }
                }.onFailure { e -> _stato.update { it.copy(errore = testo("La copia non si legge: ${e.message}", "The copy cannot be read: ${e.message}")) } }.isSuccess
            }
            if (fatto) sincronizza(app)
        }
    }

    private fun motore(c: Context): Sincronizzatore {
        val p = pref(c)
        val id = p.getString("id", null) ?: List(6) { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("").also { p.edit().putString("id", it).apply() }
        return Sincronizzatore(DatiVela(c), MemoriaFile(privata(c)), Io(id, Build.MODEL.orEmpty().replace('|', ' ').ifBlank { "Android" }))
    }

    /** «primary:Syncthing/Mappe» come «Syncthing/Mappe». */
    private fun nome(u: Uri): String = runCatching {
        // La cartella data da Ortix ha per documento il nome dell'app e nessun percorso.
        if (u.authority?.startsWith(CentroOrtix.PACCHETTO) == true) return@runCatching "Ortix/Mappe"
        DocumentsContract.getTreeDocumentId(u).substringAfter(':').ifEmpty { "/" }
    }.getOrDefault("?")
}

private class MemoriaFile(private val dir: File) : Memoria {
    private val copie = File(dir, "copie")
    override fun stato(): String? = File(dir, "stato.json").takeIf { it.isFile }?.readText()
    override fun salvaStato(testo: String) = scrivi(File(dir, "stato.json"), testo)
    override fun salvaCopia(nome: String, testo: String) {
        scrivi(File(copie, "$nome.json"), testo)
        copie.listFiles { f -> f.name.endsWith(".json") }?.sortedByDescending { it.name }?.drop(TENUTE)?.forEach { it.delete() }
    }
    private fun scrivi(f: File, testo: String) {
        f.parentFile!!.mkdirs()
        val t = File(f.path + ".parziale"); t.writeText(testo)
        check(AtomicFiles.replace(t, f)) { "memoria piena" }
    }
    private companion object { const val TENUTE = 10 }
}

/** I dati di Vela, letti e scritti dove li tiene Vela. */
private class DatiVela(private val c: Context) : Telefono {
    private fun pref(n: String) = c.getSharedPreferences(n, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private fun salvati(): Salvati {
        val corti = PlaceShortcutStore(c)
        return Salvati(SavedPlaceStore(c).saved(), PlaceListStore(c).lists(), SavedRouteStore(c).all(), corti.get(ShortcutKind.HOME), corti.get(ShortcutKind.WORK))
    }

    override fun leggi(): Map<Tipo, Valori> {
        val s = salvati()
        return mapOf(Tipo.LUOGHI to Raccolta.luoghi(s), Tipo.ELENCHI to Raccolta.elenchi(s), Tipo.PERCORSI to Raccolta.percorsi(s), Tipo.IMPOSTAZIONI to impostazioni())
    }

    private fun impostazioni(): Valori = FILE.mapNotNull { f ->
        val v = pref(f).all.filterKeys { it in ScelteUnite.CHIAVI }.mapNotNull { (k, x) -> Raccolta.impostazione(x)?.let { k to it } }.toMap()
        if (v.isEmpty()) null else "impostazioni:$f" to v
    }.toMap()

    override fun scrivi(nuovi: Map<Tipo, Valori>): Map<Tipo, Valori> {
        val v = leggi() + nuovi
        if (nuovi.keys.any { it != Tipo.IMPOSTAZIONI }) {
            val s = Raccolta.salvati(v.getValue(Tipo.LUOGHI), v.getValue(Tipo.ELENCHI), v.getValue(Tipo.PERCORSI), salvati(), testo("Elenco", "List"))
            pref("vela_saved").edit().putString("places", json.encodeToString(ListSerializer(app.vela.core.model.SavedPlace.serializer()), s.preferiti)).commit()
            pref("vela_lists").edit().putString("lists", json.encodeToString(ListSerializer(app.vela.core.model.PlaceList.serializer()), s.elenchi)).commit()
            pref("vela_saved_routes").edit().putString("routes", json.encodeToString(ListSerializer(app.vela.core.model.SavedRoute.serializer()), s.percorsi)).commit()
            val corti = PlaceShortcutStore(c); corti.set(ShortcutKind.HOME, s.casa); corti.set(ShortcutKind.WORK, s.lavoro)
        }
        nuovi[Tipo.IMPOSTAZIONI]?.let { n ->
            for (f in FILE) {
                val vuole = n["impostazioni:$f"].orEmpty().filterKeys { it in ScelteUnite.CHIAVI }
                val e = pref(f).edit()
                pref(f).all.keys.filter { it in ScelteUnite.CHIAVI && it !in vuole }.forEach { e.remove(it) }
                for ((k, x) in vuole) when (val y = Raccolta.preferenza(x)) {
                    is Boolean -> e.putBoolean(k, y); is Int -> e.putInt(k, y); is Long -> e.putLong(k, y); is Float -> e.putFloat(k, y); is String -> e.putString(k, y)
                    is Set<*> -> e.putStringSet(k, y.filterIsInstance<String>().toSet())
                    else -> Unit
                }
                e.commit()
            }
        }
        return leggi()
    }

    private companion object { val FILE = listOf("vela_settings", "vela_units") }
}

/**
 * Le impostazioni che valgono su ogni telefono. È un elenco di ciò che entra, non di ciò che resta fuori:
 * una chiave nuova di Vela, che potrebbe contenere un luogo, non finisce nella cartella per caso.
 */
object ScelteUnite {
    val CHIAVI = setOf(
        // aspetto
        "theme_mode", "theme_amoled_dark", "theme_map_mode", "theme_nav_day_night", "dynamic_color", "app_language", "directions_language",
        "imperial", "clock_mode", "ui_scale", "page_transitions", "map_look", "map_palette", "map_button_shape",
        // mappa e luoghi
        "topography_on", "layers_button_on", "parking_button_on", "smooth_zoom", "keep_north_up", "free_heading_up", "housenumber_zoom", "map_names",
        "buildings_3d", "building_overlay_on", "map_show_pois", "map_show_civic_pois", "map_show_transit_stops", "map_poi_icon_scale", "map_poi_names_sooner",
        "transit_stops_bus", "transit_stops_metro", "transit_stops_train", "hide_adult", "category_chips", "quick_chips_hidden", "quick_chips_order",
        "open_now_default", "open_now_soon", "result_tap_zoom", "other_locations_auto",
        // navigazione e voce
        "avoid_tolls", "avoid_highways", "avoid_ferries", "toll_option", "toll_warning", "toll_transponder", "bike_safe", "keep_screen_on_nav",
        "nav_on_lock_screen", "nav_wake_for_turns", "nav_north_up", "nav_pause_in_bar", "nav_traffic_lights", "confirm_end_nav", "speed_display", "speeding_alert",
        "limit_drop_alert", "limit_drop_level", "speed_cameras_on", "speed_cam_warn", "road_label", "road_numbers", "route_bar", "route_bar_hide_empty",
        "route_line_width", "route_trail", "prefer_buttons", "pip_turn_card", "puck_shape", "puck_size", "puck_style", "puck_car_color",
        "faster_route_auto", "faster_route_min_save", "faster_route_offer_smaller", "spoken_directions", "spoken_alerts_only", "spoken_detail", "spoken_road_names",
        "voice_speed", "voice_volume", "car_route_bar_on", "car_lanes_on", "car_speed_on", "car_phone_map",
    )
}
