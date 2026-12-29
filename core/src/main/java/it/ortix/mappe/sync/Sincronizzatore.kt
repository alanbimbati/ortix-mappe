package it.ortix.mappe.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** La cartella non si può usare: tolta, permesso revocato, memoria smontata. */
class CartellaNonDisponibile(motivo: String, causa: Throwable? = null) : Exception(motivo, causa)

/** Il segnale di Syncthing: `.stfolder` nella cartella, in una superiore, o non visto. */
enum class Segnale { QUI, SOPRA, NON_TROVATO }

/**
 * La cartella e ciò che se ne sa. Oggi risponde il selettore di Android; un'altra app Ortix potrà dare
 * cartella e stato senza che il resto cambi. Ogni metodo può lanciare [CartellaNonDisponibile].
 */
interface Cartella {
    fun elenca(): List<String>
    /** Nullo se il file non c'è. Oltre [Formato.MASSIMO] arriva tagliato, e risulta rotto. */
    fun leggi(nome: String): String?
    /** Mai a metà: file provvisorio, rilettura, cambio di nome. */
    fun scrivi(nome: String, testo: String)
    fun cancella(nome: String)
    fun segnale(): Segnale
}

/** I dati veri del telefono. */
interface Telefono {
    fun leggi(): Map<Tipo, Valori>
    /** Scrive e rende ciò che il telefono ha davvero dopo la scrittura. */
    fun scrivi(nuovi: Map<Tipo, Valori>): Map<Tipo, Valori>
}

/** La memoria privata: lo stato dell'unione e le copie di sicurezza. Non entra nella cartella. */
interface Memoria {
    fun stato(): String?
    fun salvaStato(testo: String)
    fun salvaCopia(nome: String, testo: String)
}

data class Esito(
    val conflitti: List<Conflitto> = emptyList(),
    /** Voci cambiate sul telefono da questa unione. */
    val arrivate: Int = 0,
    val scritti: List<String> = emptyList(),
    val copieUnite: Int = 0,
    /** Nome del file e se è di un'app più recente (non toccato) o rovinato (rifatto, con copia). */
    val problemi: List<Pair<String, Boolean>> = emptyList(),
    val impostazioniCambiate: Boolean = false,
    val copia: String? = null,
)

class Sincronizzatore(private val telefono: Telefono, private val memoria: Memoria, private val io: Io, private val ora: () -> Long = System::currentTimeMillis) {
    private class Stato(val documenti: Map<Tipo, Documento>, val visto: Map<Tipo, Valori>)

    /** Un giro intero. [decisioni] sono le risposte ai conflitti, prese in considerazione per prime. */
    fun giro(cartella: Cartella, decisioni: List<Decisione> = emptyList()): Esito {
        val adesso = ora()
        val st = leggiStato()
        val qui = telefono.leggi()
        val nomi = cartella.elenca()
        val problemi = ArrayList<Pair<String, Boolean>>()
        val uniti = LinkedHashMap<Tipo, Documento>(); val letti = HashMap<Tipo, String?>(); val copie = ArrayList<Pair<String, String>>()
        val fermi = HashSet<Tipo>(); val rovinati = ArrayList<Pair<String, String>>()
        for (t in Tipo.entries) {
            val noto = st.documenti[t] ?: Documento(t)
            var d = Unione.modificheLocali(noto, st.visto[t].orEmpty(), qui[t].orEmpty(), io, adesso)
            val testo = if (t.file in nomi) cartella.leggi(t.file) else null
            letti[t] = testo
            if (testo != null) try {
                d = Unione.documenti(d, Unione.modificheAMano(noto, Formato.leggi(t, testo), io, adesso))
            } catch (e: FileRotto) {
                problemi += t.file to e.troppoNuovo
                // Un file di un'app più recente non si riscrive: si perderebbe ciò che qui non si capisce.
                if (e.troppoNuovo) { fermi += t; continue }
                rovinati += t.file to testo
            }
            for (n in nomi.filter { copiaDi(t, it) }) {
                val c = cartella.leggi(n) ?: continue
                try { d = Unione.documenti(d, Formato.leggi(t, c)); copie += n to c } catch (e: FileRotto) { problemi += n to e.troppoNuovo }
            }
            decisioni.filter { it.tipo == t }.forEach { d = Unione.decidi(d, it.voce, it.campo, it.valore, io, adesso) }
            uniti[t] = d
        }
        val nuovi = uniti.mapValues { (t, d) -> Unione.perIlTelefono(d, qui[t].orEmpty()) }
        val diversi = nuovi.filter { (t, v) -> v != qui[t].orEmpty() }
        val nome = java.time.Instant.ofEpochMilli(adesso).toString().replace(':', '-').substringBefore('.').removeSuffix("Z")
        var copia: String? = null
        if (diversi.isNotEmpty() || copie.isNotEmpty() || rovinati.isNotEmpty()) {
            copia = nome
            memoria.salvaCopia(nome, copia(qui, copie + rovinati))
        }
        // Prima il telefono: se la cartella sparisce a metà, le modifiche arrivate restano da unire di nuovo.
        val visto = if (diversi.isEmpty()) qui else qui + telefono.scrivi(diversi)
        // Ciò che il telefono ha scritto davvero è la base del prossimo confronto, per i soli file uniti.
        salvaStato(Stato(st.documenti + uniti, st.visto + visto.filterKeys { it in uniti }))
        val scritti = ArrayList<String>()
        for ((t, d) in uniti) {
            val testo = Formato.scrivi(d)
            if (testo == letti[t] || (letti[t] == null && d.voci.isEmpty())) continue
            cartella.scrivi(t.file, testo); scritti += t.file
        }
        // Una copia in conflitto si toglie solo quando ciò che conteneva è già nel file principale.
        copie.forEach { cartella.cancella(it.first) }
        return Esito(
            conflitti = uniti.values.flatMap { Unione.conflitti(it, io) },
            arrivate = diversi.entries.sumOf { (t, v) -> val q = qui[t].orEmpty(); (v.keys + q.keys).count { v[it] != q[it] } },
            scritti = scritti, copieUnite = copie.size, problemi = problemi,
            impostazioniCambiate = Tipo.IMPOSTAZIONI in diversi, copia = copia.takeIf { diversi.isNotEmpty() },
        )
    }

    /** I conflitti rimasti aperti dall'ultimo giro. */
    fun conflitti(): List<Conflitto> = leggiStato().documenti.values.flatMap { Unione.conflitti(it, io) }

    /** Rimette sul telefono i dati di una copia. Al giro dopo sono modifiche normali, e valgono per tutti. */
    fun ripristina(copia: String) {
        val o = json.parseToJsonElement(copia).jsonObject.getValue("telefono").jsonObject
        telefono.scrivi(Tipo.entries.associateWith { t -> valori(o[t.name] as? JsonObject) })
    }

    private fun copia(qui: Map<Tipo, Valori>, file: List<Pair<String, String>>) = json.encodeToString(JsonObject.serializer(), JsonObject(mapOf(
        "telefono" to JsonObject(qui.entries.associate { it.key.name to oggetto(it.value) }),
        "file" to JsonObject(file.associate { it.first to JsonPrimitive(it.second) }),
    )))

    private fun leggiStato(): Stato = runCatching {
        val o = json.parseToJsonElement(memoria.stato()!!).jsonObject
        Stato(
            Tipo.entries.mapNotNull { t -> o.getValue("documenti").jsonObject[t.name]?.jsonPrimitive?.contentOrNull?.let { t to Formato.leggi(t, it) } }.toMap(),
            Tipo.entries.associateWith { valori(o.getValue("visto").jsonObject[it.name] as? JsonObject) },
        )
    }.getOrElse { Stato(emptyMap(), emptyMap()) }

    private fun salvaStato(s: Stato) = memoria.salvaStato(json.encodeToString(JsonObject.serializer(), JsonObject(mapOf(
        "documenti" to JsonObject(s.documenti.entries.associate { it.key.name to JsonPrimitive(Formato.scrivi(it.value)) }),
        "visto" to JsonObject(s.visto.entries.associate { it.key.name to oggetto(it.value) }),
    ))))

    private fun oggetto(v: Valori) = JsonObject(v.mapValues { JsonObject(it.value) })
    private fun valori(o: JsonObject?): Valori = o?.mapValues { (_, c): Map.Entry<String, JsonElement> -> c.jsonObject.toMap() }.orEmpty()

    companion object {
        private val json = Json

        /** `luoghi.sync-conflict-20261227-101500-ABCDEFG.geojson` */
        fun copiaDi(t: Tipo, nome: String): Boolean =
            nome.startsWith(t.file.substringBeforeLast('.') + ".sync-conflict-") && nome.endsWith("." + t.file.substringAfterLast('.'))
    }
}

data class Decisione(val tipo: Tipo, val voce: String, val campo: String, val valore: JsonElement?)
