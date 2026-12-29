package it.ortix.mappe.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/** Il file non si può leggere: rotto, di altro genere, o scritto da un'app più recente. */
class FileRotto(val troppoNuovo: Boolean = false, causa: Throwable? = null) : Exception(if (troppoNuovo) "formato più recente" else "file non valido", causa)

/**
 * I file della cartella. I luoghi sono GeoJSON normale, che ogni programma di mappe apre: la posizione
 * è nella geometria, il resto in `properties`. Ciò che serve all'unione sta a parte, in `ortix`.
 */
object Formato {
    const val VERSIONE = 1
    const val MASSIMO = 16 * 1024 * 1024
    private const val MARCHIO = "ortix-mappe"
    private const val DOVE = "posizione"
    private val json = Json { prettyPrint = true }

    fun scrivi(d: Documento): String {
        val voci = d.voci.toSortedMap().map { (k, v) -> if (d.tipo == Tipo.LUOGHI) punto(k, v) else JsonObject(mapOf("id" to JsonPrimitive(k), "valori" to semplici(v), "ortix" to storia(v))) }
        val testa = mapOf("formato" to JsonPrimitive(MARCHIO), "versione" to JsonPrimitive(VERSIONE))
        val o = if (d.tipo == Tipo.LUOGHI) mapOf("type" to JsonPrimitive("FeatureCollection")) + testa + ("features" to JsonArray(voci))
        else testa + ("voci" to JsonArray(voci))
        return json.encodeToString(JsonObject.serializer(), JsonObject(o)) + "\n"
    }

    private fun punto(k: String, v: Voce) = JsonObject(mapOf(
        "type" to JsonPrimitive("Feature"), "id" to JsonPrimitive(k),
        "geometry" to (v.campi[DOVE]?.first()?.valore?.let { JsonObject(mapOf("type" to JsonPrimitive("Point"), "coordinates" to it)) } ?: JsonNull),
        "properties" to semplici(v), "ortix" to storia(v),
    ))

    private fun semplici(v: Voce) = JsonObject(v.campi.filterKeys { it != DOVE && it != Voce.CANCELLATO }.toSortedMap()
        .mapNotNull { (c, x) -> x.first().valore?.let { c to it } }.toMap())

    /** La storia più comune vale per tutta la voce; per i campi che ne hanno un'altra, la loro. */
    private fun storia(v: Voce): JsonObject {
        val r = LinkedHashMap<String, JsonElement>()
        val prime = v.campi.mapValues { firma(it.value.first()) }
        val comune = prime.values.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).firstOrNull()?.key
        comune?.let { r["storia"] = JsonPrimitive(it) }
        val altre = prime.filterValues { it != comune }.toSortedMap()
        if (altre.isNotEmpty()) r["storie"] = JsonObject(altre.mapValues { JsonPrimitive(it.value) })
        if (v.cancellata) r[Voce.CANCELLATO] = Voce.VERO else if (Voce.CANCELLATO in v.campi) r[Voce.CANCELLATO] = Voce.FALSO
        val tolti = v.campi.filter { (c, x) -> c != Voce.CANCELLATO && x.first().valore == null }.keys.sorted()
        if (tolti.isNotEmpty()) r["tolti"] = JsonArray(tolti.map(::JsonPrimitive))
        val doppi = v.campi.filterValues { it.size > 1 }.toSortedMap()
        if (doppi.isNotEmpty()) r["conflitti"] = JsonObject(doppi.mapValues { (_, x) ->
            JsonArray(x.drop(1).map { a -> JsonObject(buildMap { a.valore?.let { put("valore", it) }; put("storia", JsonPrimitive(firma(a))) }) })
        })
        return JsonObject(r)
    }

    /** «a1b2c3:2 d4e5f6:1|2026-12-27T10:00:00Z|Nome del telefono». */
    private fun firma(v: Variante) = v.versione.conta.toSortedMap().entries.joinToString(" ") { "${it.key}:${it.value}" } + "|" + Instant.ofEpochMilli(v.quando) + "|" + v.da

    private class Storia(val versione: Versione, val quando: Long, val da: String)
    private fun storia(s: String): Storia {
        val p = s.split('|', limit = 3); require(p.size == 3)
        val conta = p[0].split(' ').filter { it.isNotEmpty() }.associate { x ->
            val (d, n) = x.split(':'); require(ID.matches(d)); d to n.toLong().also { require(it in 1..MAX_CONTA) }
        }
        return Storia(Versione(conta), Instant.parse(p[1]).toEpochMilli(), p[2].take(60))
    }
    private val ID = Regex("[a-z0-9]{1,16}")
    private const val MAX_CONTA = 1_000_000_000L

    /** Legge un file, senza fidarsi: può averlo scritto chiunque. Una voce senza storia è aggiunta a mano. */
    fun leggi(tipo: Tipo, testo: String): Documento {
        if (testo.length > MASSIMO) throw FileRotto()
        return try {
            val o = json.parseToJsonElement(testo).jsonObject
            if (o["formato"]?.jsonPrimitive?.contentOrNull?.let { it != MARCHIO } == true) throw FileRotto()
            if ((o["versione"]?.jsonPrimitive?.longOrNull ?: 1) > VERSIONE) throw FileRotto(troppoNuovo = true)
            val voci = (o[if (tipo == Tipo.LUOGHI) "features" else "voci"] ?: throw FileRotto()).jsonArray
            Documento(tipo, voci.mapIndexedNotNull { i, e -> voce(tipo, i, e.jsonObject) }.toMap().toSortedMap())
        } catch (e: FileRotto) { throw e } catch (e: Exception) { throw FileRotto(causa = e) } catch (e: StackOverflowError) { throw FileRotto(causa = e) }
    }

    private fun voce(tipo: Tipo, i: Int, o: JsonObject): Pair<String, Voce>? {
        val valori = (o[if (tipo == Tipo.LUOGHI) "properties" else "valori"] as? JsonObject).orEmpty().toMutableMap()
        valori.remove(Voce.CANCELLATO)
        if (tipo == Tipo.LUOGHI) {
            (o["geometry"] as? JsonObject)?.let { g ->
                if (g["type"]?.jsonPrimitive?.contentOrNull != "Point") return null
                val c = g["coordinates"]!!.jsonArray.take(2).map { it.jsonPrimitive.doubleOrNull ?: return null }
                if (c.size != 2 || c[0] !in -180.0..180.0 || c[1] !in -90.0..90.0) return null
                valori[DOVE] = JsonArray(c.map { JsonPrimitive(it) })
            }
        }
        val meta = (o["ortix"] as? JsonObject).orEmpty()
        val k = o["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.substringBefore(':') in tipo.generi }
            // Un punto messo a mano da un altro programma diventa un preferito, sempre con la stessa chiave.
            ?: if (tipo == Tipo.LUOGHI && valori[DOVE] != null) "preferito:mano:" + (valori[DOVE].toString() + valori["name"]).hashCode().toUInt().toString(16) else return null
        if (k.length > 300) return null
        if (tipo == Tipo.LUOGHI && meta.isEmpty()) {
            if (valori["id"] == null) valori["id"] = JsonPrimitive(k.substringAfter(':'))
            if (valori["name"] == null) valori["name"] = JsonPrimitive("Luogo ${i + 1}")
        }
        val comune = meta["storia"]?.jsonPrimitive?.contentOrNull?.let(::storia) ?: Storia(Versione.ZERO, 0, Unione.A_MANO)
        val altre = (meta["storie"] as? JsonObject).orEmpty()
        val conflitti = (meta["conflitti"] as? JsonObject).orEmpty()
        val nomi = LinkedHashMap<String, JsonElement?>(valori)
        meta[Voce.CANCELLATO]?.let { nomi[Voce.CANCELLATO] = it }
        (meta["tolti"] as? JsonArray)?.forEach { t -> t.jsonPrimitive.content.let { if (it !in nomi) nomi[it] = null } }
        return k to Voce(nomi.mapValues { (c, x) ->
            val s = altre[c]?.jsonPrimitive?.contentOrNull?.let(::storia) ?: comune
            Unione.normale(listOf(Variante(x, s.versione, s.quando, s.da)) + (conflitti[c] as? JsonArray).orEmpty().map { a ->
                val z = storia(a.jsonObject["storia"]!!.jsonPrimitive.content); Variante(a.jsonObject["valore"], z.versione, z.quando, z.da)
            })
        })
    }
}
