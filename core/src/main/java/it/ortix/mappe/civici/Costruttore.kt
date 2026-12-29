package it.ortix.mappe.civici

import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Riceve le vie lette dal file dell'archivio nazionale. */
interface Scrittore {
    fun strada(istat: String, nome: String, localita: String, civici: List<Civico>)
}

/** Il file non è quello atteso: troncato, senza intestazione o senza righe. */
class FileNonValido(m: String) : IOException(m)

/**
 * Legge il file regionale di ANNCSU (uno ZIP con un CSV separato da «;») e ne ricava le vie con i loro civici.
 * Il file viene da fuori: ogni riga è controllata, quelle rotte si saltano e si contano.
 */
class Costruttore(private val dove: Scrittore, private val avanza: (letti: Long) -> Unit = {}, private val fermo: () -> Boolean = { false }) {
    data class Riepilogo(val righe: Long, val civici: Long, val conPosizione: Long, val vie: Int, val comuni: Int, val scartate: Long)

    private var righe = 0L; private var civici = 0L; private var posti = 0L; private var vie = 0; private var comuni = 0; private var scartate = 0L

    fun daZip(zip: InputStream): Riepilogo {
        ZipInputStream(zip.buffered(1 shl 16)).use { z ->
            while (true) {
                val v = z.nextEntry ?: break
                if (v.name.endsWith(".csv", true)) {
                    daCsv(z)
                    // Leggere fino in fondo fa controllare la somma del file: uno ZIP tagliato qui fallisce.
                    while (z.nextEntry != null) Unit
                    return fine()
                }
            }
        }
        throw FileNonValido("nessun CSV")
    }

    private fun fine(): Riepilogo {
        if (civici == 0L) throw FileNonValido("nessun civico")
        return Riepilogo(righe, civici, posti, vie, comuni, scartate)
    }

    private class Via(val nome: String, val localita: String) { val civici = ArrayList<Civico>() }

    private fun daCsv(s: InputStream) {
        val r = s.bufferedReader()
        val testa = r.readLine()?.removePrefix("\uFEFF")?.split(';')?.map { it.trim().trim('"') } ?: throw FileNonValido("vuoto")
        fun col(n: String) = testa.indexOf(n).also { if (it < 0) throw FileNonValido("manca la colonna $n") }
        val istat = col("CODICE_ISTAT"); val sid = col("PROGRESSIVO_NAZIONALE"); val via = col("ODONIMO"); val loc = col("LOCALITA'")
        val num = col("CIVICO"); val metri = testa.indexOf("METRICO"); val esp = col("ESPONENTE"); val spec = col("SPECIFICITA")
        val x = col("COORD_X_COMUNE"); val y = col("COORD_Y_COMUNE"); val met = col("METODO")
        var attuale = ""
        val mappa = LinkedHashMap<String, Via>()
        while (true) {
            val riga = r.readLine() ?: break
            if (++righe % 20_000 == 0L) { avanza(righe); if (fermo()) throw InterruptedException() }
            val c = riga.split(';')
            if (c.size != testa.size) { scartate++; continue }
            val comune = c[istat].trim().padStart(6, '0')
            if (comune != attuale) { scrivi(attuale, mappa); mappa.clear(); attuale = comune }
            val nome = c[via].trim()
            // Dove il Comune numera a metri il numero è in METRICO e CIVICO è vuoto. I file senza la colonna restano validi.
            val n = c[num].trim().ifEmpty { c.getOrNull(metri)?.trim().orEmpty() }.toIntOrNull()
            if (nome.isEmpty() || nome.length > 200) { scartate++; continue }
            val v = mappa.getOrPut(c[sid] + "|" + c[loc].trim()) { Via(nome, c[loc].trim().take(100)) }
            if (n == null || n !in 1..99_999) continue
            val lng = c[x].trim().replace(',', '.').toDoubleOrNull(); val lat = c[y].trim().replace(',', '.').toDoubleOrNull()
            val ok = lat != null && lng != null && lat in 35.0..47.5 && lng in 6.0..19.0
            val s1 = c[spec].trim().lowercase()
            val (e, colore) = esponente(c[esp], s1)
            v.civici += Civico(n, e, colore, if (ok) lat!! else Double.NaN, if (ok) lng!! else Double.NaN, Precisione.daMetodo(c[met]))
        }
        scrivi(attuale, mappa)
    }

    private fun esponente(grezzo: String, specificita: String): Pair<String, Colore> {
        var e = grezzo.trim().lowercase().removePrefix("/").replace(Regex("\\s+"), " ")
        var colore = when (specificita) { "r", "rosso" -> Colore.ROSSO; "n", "nero" -> Colore.NERO; else -> Colore.NESSUNO }
        if (e == "rosso" || e == "nero") { colore = if (e == "rosso") Colore.ROSSO else Colore.NERO; e = "" }
        return e.take(20) to colore
    }

    private fun scrivi(istat: String, mappa: Map<String, Via>) {
        if (istat.length != 6 || mappa.isEmpty()) return
        comuni++
        val comune = Comuni.tutti[istat]
        for (v in mappa.values) {
            val puliti = pulisci(v.civici, comune)
            civici += puliti.size; posti += puliti.count { it.haPosizione }; vie++
            dove.strada(istat, v.nome, v.localita, puliti)
        }
    }

    companion object {
        /** Quanti numeri diversi nello stesso punto bastano a dire che quel punto non è un portone. */
        const val PUNTO_RIPETUTO = 5

        /** Toglie i doppioni e le posizioni fuori dal Comune, e segna i punti dati a molti numeri insieme. */
        internal fun pulisci(civici: List<Civico>, comune: Comune?): List<Civico> {
            val dentro = civici.map {
                if (it.haPosizione && comune != null && Comuni.metri(comune.lat, comune.lng, it.lat, it.lng) > comune.raggioM + 1_000)
                    it.copy(lat = Double.NaN, lng = Double.NaN) else it
            }
            val numeri = HashMap<Long, HashSet<Int>>()
            fun k(c: Civico) = Math.round(c.lat * 1e5) * 10_000_000L + Math.round(c.lng * 1e5)
            for (c in dentro) if (c.haPosizione) numeri.getOrPut(k(c)) { HashSet() } += c.numero
            return dentro.sortedWith(compareBy<Civico> { it.numero }.thenBy { it.esponente }.thenBy { it.colore }.thenBy { !it.haPosizione })
                .distinctBy { Triple(it.numero, it.esponente, it.colore) }
                .map { if (it.haPosizione && numeri.getValue(k(it)).size >= PUNTO_RIPETUTO) it.copy(generica = true) else it }
        }
    }
}

/** Archivio in memoria: per le prove e per file piccoli. */
class ArchivioInMemoria : Archivio, Scrittore {
    private val strade = ArrayList<Strada>(); private val civici = ArrayList<ByteArray>()
    override fun strada(istat: String, nome: String, localita: String, civici: List<Civico>) {
        strade += Strada.di(strade.size.toLong(), istat, nome, localita); this.civici += Compatto.scrivi(civici)
    }
    override fun comuni() = strade.mapTo(LinkedHashSet()) { it.istat }
    override fun stradeDelComune(istat: String) = strade.filter { it.istat == istat }
    override fun stradeConParola(parola: String, inizio: Boolean, limite: Int) =
        strade.filter { s -> s.norma.parole.any { if (inizio) it.startsWith(parola) else it == parola } }.take(limite)
    override fun civici(strada: Long) = Compatto.leggi(civici[strada.toInt()])
    override fun copertura(istat: String) = stradeDelComune(istat).flatMap { civici(it.id) }.let { c -> if (c.isEmpty()) 0.0 else c.count { it.haPosizione }.toDouble() / c.size }
    override fun stradeNelRiquadro(sud: Double, ovest: Double, nord: Double, est: Double) =
        strade.filter { s -> civici(s.id).any { it.haPosizione && it.lat in sud..nord && it.lng in ovest..est } }
}
