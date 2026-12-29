package it.ortix.mappe.civici

/** Una via di un Comune, come la scrive l'archivio nazionale. */
data class Strada(val id: Long, val istat: String, val nome: String, val localita: String, val norma: Testo.Nome) {
    companion object {
        fun di(id: Long, istat: String, nome: String, localita: String) = Strada(id, istat, nome, localita, Testo.nome(nome))
    }
}

/** Dove stanno i civici scaricati. Separato da Android per provare la ricerca senza telefono. */
interface Archivio {
    /** Codici Istat dei Comuni presenti. */
    fun comuni(): Set<String>
    fun stradeDelComune(istat: String): List<Strada>
    /** Vie che contengono la parola [parola], o che ne contengono una che comincia così. */
    fun stradeConParola(parola: String, inizio: Boolean, limite: Int): List<Strada>
    fun civici(strada: Long): List<Civico>
    /** Quanta parte dei civici del Comune ha una posizione, da 0 a 1. */
    fun copertura(istat: String): Double
    /** Vie con almeno un civico nel riquadro. */
    fun stradeNelRiquadro(sud: Double, ovest: Double, nord: Double, est: Double): List<Strada>
}

/** Le caselle di circa 500 metri con cui si trovano i civici da disegnare. */
object Griglia {
    const val PASSO = 0.005
    fun casella(lat: Double, lng: Double): Long = riga(lat) * 100_000L + riga(lng)
    fun riga(x: Double): Long = Math.floor(x / PASSO).toLong()
    fun caselle(sud: Double, ovest: Double, nord: Double, est: Double): List<Long> =
        (riga(sud)..riga(nord)).flatMap { r -> (riga(ovest)..riga(est)).map { c -> r * 100_000L + c } }
}
