package it.ortix.mappe.sync

import kotlinx.serialization.json.JsonElement

/** Quante modifiche ha fatto ogni dispositivo: dice se un valore viene dopo un altro o è nato in parallelo. */
data class Versione(val conta: Map<String, Long>) {
    fun copre(v: Versione): Boolean = v.conta.all { (d, n) -> (conta[d] ?: 0) >= n }
    fun con(v: Versione) = Versione((conta.keys + v.conta.keys).associateWith { maxOf(conta[it] ?: 0, v.conta[it] ?: 0) })
    fun dopo(io: String) = Versione(conta + (io to (conta[io] ?: 0) + 1))

    companion object { val ZERO = Versione(emptyMap()) }
}

/** Un valore di un campo, chi l'ha scritto e quando. Nullo: il campo è stato tolto. */
data class Variante(val valore: JsonElement?, val versione: Versione, val quando: Long, val da: String)

/** Un campo ha di solito una variante; due o più quando le modifiche si contraddicono. La prima è la più recente. */
typealias Campo = List<Variante>

data class Voce(val campi: Map<String, Campo>) {
    val cancellata: Boolean get() = campi[CANCELLATO]?.firstOrNull()?.valore == VERO
    val versione: Versione get() = campi.values.flatten().fold(Versione.ZERO) { a, v -> a.con(v.versione) }

    companion object {
        /** Il campo che ricorda un'eliminazione: senza, il luogo tornerebbe da un altro dispositivo. */
        const val CANCELLATO = "cancellato"
        val VERO = kotlinx.serialization.json.JsonPrimitive(true)
        val FALSO = kotlinx.serialization.json.JsonPrimitive(false)
    }
}

/** I file nella cartella. Ogni voce ha una chiave che comincia con il suo genere, per esempio «preferito:…». */
enum class Tipo(val file: String, val generi: Set<String>) {
    LUOGHI("luoghi.geojson", setOf("preferito", "casa", "lavoro", "luogo")),
    ELENCHI("elenchi.json", setOf("elenco")),
    PERCORSI("percorsi.json", setOf("percorso")),
    IMPOSTAZIONI("impostazioni.json", setOf("impostazioni")),
}

data class Documento(val tipo: Tipo, val voci: Map<String, Voce> = emptyMap())

/** Lo stato semplice di un file sul telefono: voce, campo, valore. */
typealias Valori = Map<String, Map<String, JsonElement>>

data class Io(val id: String, val nome: String)

/** Due valori per lo stesso campo, con quello proposto e il perché. */
data class Conflitto(val tipo: Tipo, val voce: String, val campo: String, val varianti: List<Variante>, val proposta: Int, val perche: Perche, val nome: String? = null)

enum class Perche { PIU_RECENTE, NON_PERDERE, CONTIENE_ALTRA, GIA_IN_CARTELLA }
