package it.ortix.mappe.civici

/** Un Comune italiano, dall'elenco e dai confini dell'Istat. [raggioM]: dal centro al confine più lontano. */
data class Comune(val istat: String, val nome: String, val sigla: String, val lat: Double, val lng: Double, val raggioM: Int) {
    /** Parole confrontabili del nome. */
    val chiave: List<String> by lazy { Testo.nome(listOf("") + Testo.parole(nome)).parole.filter { it.isNotEmpty() } }
}

/** L'archivio nazionale scrive solo i codici: i nomi vengono da questo elenco, incluso nell'app. */
object Comuni {
    val tutti: Map<String, Comune> by lazy {
        val f = checkNotNull(Comuni::class.java.getResourceAsStream("/it/ortix/mappe/comuni.csv")) { "comuni.csv manca" }
        f.bufferedReader().useLines { righe ->
            righe.filter { it.isNotBlank() && it[0] != '#' }.associate {
                val c = it.split(';')
                c[0] to Comune(c[0], c[1], c[2], c[3].toDouble(), c[4].toDouble(), c[5].toInt())
            }
        }
    }

    /**
     * I Comuni di [elenco] nominati da [luogo] (parole confrontabili): «foligno», «foligno pg», «foligno perugia»,
     * «foligno provincia di perugia» e «frazione x foligno» sono tutti Foligno. Vuoto se non se ne riconosce nessuno.
     */
    fun nel(luogo: List<String>, elenco: Collection<Comune>): List<Comune> {
        var p = luogo
        val provincia = p.indexOfFirst { it == "provincia" || it == "prov" }
        if (provincia > 0) p = p.take(provincia)
        val sigla = p.lastOrNull()?.takeIf { p.size > 1 && it.length == 2 && it in sigle }
        if (sigla != null) p = p.dropLast(1)
        if (p.isEmpty()) return emptyList()
        fun diSigla(c: List<Comune>) = c.filter { it.sigla.equals(sigla, ignoreCase = true) }.ifEmpty { c }
        elenco.filter { it.chiave == p }.let { if (it.isNotEmpty()) return diSigla(it) }
        // «Comune Capoluogo», il capoluogo detto al posto della provincia.
        for (n in p.size - 1 downTo 1) {
            val resto = p.drop(n)
            val province = tutti.values.filter { it.chiave == resto }.mapTo(HashSet()) { it.sigla }
            val davanti = elenco.filter { it.chiave == p.take(n) && it.sigla in province }
            if (davanti.isNotEmpty()) return davanti
        }
        val coda = elenco.filter { it.chiave.isNotEmpty() && it.chiave.size < p.size && p.takeLast(it.chiave.size) == it.chiave }
        val lunga = coda.maxOfOrNull { it.chiave.size }
        if (lunga != null) return diSigla(coda.filter { it.chiave.size == lunga })
        return if (p.any { it.length >= 4 }) diSigla(elenco.filter { it.chiave.containsAll(p) }) else emptyList()
    }

    private val sigle: Set<String> by lazy { tutti.values.mapTo(HashSet()) { it.sigla.lowercase() } }

    /** Distanza in metri, buona alla scala di una regione. */
    fun metri(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val x = Math.toRadians(lo2 - lo1) * Math.cos(Math.toRadians((la1 + la2) / 2))
        val y = Math.toRadians(la2 - la1)
        return Math.sqrt(x * x + y * y) * 6_371_000
    }
}
