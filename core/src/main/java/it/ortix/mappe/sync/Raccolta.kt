package it.ortix.mappe.sync

import app.vela.core.model.ListPlace
import app.vela.core.model.PlaceList
import app.vela.core.model.SavedPlace
import app.vela.core.model.SavedRoute
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Ciò che si sincronizza, come lo tiene Vela. Ricerche, posizioni e luoghi recenti non ne fanno parte. */
data class Salvati(
    val preferiti: List<SavedPlace> = emptyList(),
    val elenchi: List<PlaceList> = emptyList(),
    val percorsi: List<SavedRoute> = emptyList(),
    val casa: SavedPlace? = null,
    val lavoro: SavedPlace? = null,
)

/** Fra i dati di Vela e le voci dei file. */
object Raccolta {
    private val json = Json { ignoreUnknownKeys = true }

    fun luoghi(s: Salvati): Valori = buildMap {
        s.preferiti.forEach { put("preferito:${it.id}", punto(SavedPlace.serializer(), it)) }
        s.casa?.let { put("casa:casa", punto(SavedPlace.serializer(), it)) }
        s.lavoro?.let { put("lavoro:lavoro", punto(SavedPlace.serializer(), it)) }
        s.elenchi.forEach { l -> l.places.forEach { put("luogo:${l.id}|${it.id}", punto(ListPlace.serializer(), it)) } }
    }

    fun elenchi(s: Salvati): Valori = s.elenchi.associate { "elenco:${it.id}" to oggetto(PlaceList.serializer(), it.copy(places = emptyList())) }
    fun percorsi(s: Salvati): Valori = s.percorsi.associate { "percorso:${it.id}" to oggetto(SavedRoute.serializer(), it) }

    /**
     * Rimonta i dati di Vela, nell'ordine che il telefono aveva già; il nuovo va in fondo. Una voce a
     * cui manca il necessario non arriva al telefono, ma resta nel file.
     */
    fun salvati(luoghi: Valori, elenchi: Valori, percorsi: Valori, prima: Salvati, senzaNome: String): Salvati {
        val preferiti = luoghi.genere("preferito").mapNotNull { leggi(SavedPlace.serializer(), it.value) }.nellOrdine(prima.preferiti) { it.id }
        val dentro = luoghi.genere("luogo").entries.groupBy({ it.key.substringAfter(':').substringBefore('|') }, { leggi(ListPlace.serializer(), it.value) })
        // Un luogo aggiunto a un elenco che altrove è stato eliminato: l'elenco torna, il luogo non si perde.
        val orfani = dentro.filter { it.value.any { p -> p != null } }.keys.filter { "elenco:$it" !in elenchi }.map { PlaceList(id = it, name = senzaNome) }
        val fatti = elenchi.values.mapNotNull { leggi(PlaceList.serializer(), it) } + orfani
        val vecchi = prima.elenchi.associateBy { it.id }
        return Salvati(
            preferiti = preferiti,
            elenchi = fatti.map { l -> l.copy(places = dentro[l.id].orEmpty().filterNotNull().nellOrdine(vecchi[l.id]?.places.orEmpty()) { it.id }) }.nellOrdine(prima.elenchi) { it.id },
            percorsi = percorsi.values.mapNotNull { leggi(SavedRoute.serializer(), it) }.nellOrdine(prima.percorsi) { it.id },
            casa = luoghi["casa:casa"]?.let { leggi(SavedPlace.serializer(), it) },
            lavoro = luoghi["lavoro:lavoro"]?.let { leggi(SavedPlace.serializer(), it) },
        )
    }

    private fun Valori.genere(g: String) = filterKeys { it.substringBefore(':') == g }

    private fun <T> List<T>.nellOrdine(prima: List<T>, id: (T) -> String): List<T> {
        val posto = prima.withIndex().associate { id(it.value) to it.index }
        return sortedBy { posto[id(it)] ?: Int.MAX_VALUE }
    }

    private fun <T> oggetto(s: KSerializer<T>, x: T): Map<String, JsonElement> = json.encodeToJsonElement(s, x).jsonObject.toMap()

    private fun <T> punto(s: KSerializer<T>, x: T): Map<String, JsonElement> {
        val o = oggetto(s, x)
        return o - "lat" - "lng" + ("posizione" to JsonArray(listOf(o.getValue("lng"), o.getValue("lat"))))
    }

    private fun <T : Any> leggi(s: KSerializer<T>, campi: Map<String, JsonElement>): T? = runCatching {
        val p = campi["posizione"]?.jsonArray
        val o = if (p == null) campi else campi - "posizione" + mapOf("lng" to JsonPrimitive(p[0].jsonPrimitive.double), "lat" to JsonPrimitive(p[1].jsonPrimitive.double))
        json.decodeFromJsonElement(s, JsonObject(o))
    }.getOrNull()

    // Impostazioni: {"t": tipo, "v": valore}, come nel file di Vela; le preferenze distinguono Int da Long.
    fun impostazione(v: Any?): JsonElement? = when (v) {
        is Boolean -> coppia("b", JsonPrimitive(v)); is Int -> coppia("i", JsonPrimitive(v)); is Long -> coppia("l", JsonPrimitive(v))
        is Float -> coppia("f", JsonPrimitive(v)); is String -> coppia("s", JsonPrimitive(v))
        is Set<*> -> coppia("ss", JsonArray(v.filterIsInstance<String>().sorted().map(::JsonPrimitive)))
        else -> null
    }

    fun preferenza(e: JsonElement): Any? = runCatching {
        val o = e.jsonObject; val v = o.getValue("v")
        when (o["t"]?.jsonPrimitive?.contentOrNull) {
            "b" -> v.jsonPrimitive.booleanOrNull; "i" -> v.jsonPrimitive.intOrNull; "l" -> v.jsonPrimitive.longOrNull
            "f" -> v.jsonPrimitive.doubleOrNull?.toFloat(); "s" -> v.jsonPrimitive.takeIf { it.isString }?.content
            "ss" -> v.jsonArray.map { it.jsonPrimitive.content }.toSet(); else -> null
        }
    }.getOrNull()

    private fun coppia(t: String, v: JsonElement) = JsonObject(mapOf("t" to JsonPrimitive(t), "v" to v))
}
