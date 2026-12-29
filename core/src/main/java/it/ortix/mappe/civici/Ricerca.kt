package it.ortix.mappe.civici

/** Quanto è buona la risposta. Solo [ESATTO] è la posizione del civico chiesto. */
enum class Esattezza {
    ESATTO,
    /** Il civico è quello, ma il Comune ha dato lo stesso punto a molti numeri della via. */
    PUNTO_GENERICO,
    /** Il civico è nell'archivio ma senza posizione: il punto è quello del più vicino sulla via. */
    SENZA_POSIZIONE,
    /** Il civico non è nell'archivio: il punto è quello del più vicino sulla via. */
    MANCA,
    /** Nessun numero chiesto: il punto è un civico della via. */
    VIA,
    /** Né il civico né la via hanno una posizione: il punto è il centro del Comune. */
    SOLO_COMUNE,
}

data class Esito(
    val strada: Strada,
    val comune: Comune?,
    val esattezza: Esattezza,
    /** Il civico chiesto, come è stato scritto; vuoto se non c'era un numero. */
    val chiesto: String,
    /** Il civico a cui appartiene il punto; null per [Esattezza.SOLO_COMUNE]. */
    val civico: Civico?,
    val lat: Double,
    val lng: Double,
    val punteggio: Double,
) {
    val approssimato: Boolean get() = esattezza != Esattezza.ESATTO && esattezza != Esattezza.VIA
    val via: String get() = Bello.nome(strada.nome)
    /** «Perugia (PG)», con la frazione davanti quando c'è. */
    val luogo: String get() = listOfNotNull(
        strada.localita.takeIf { it.isNotBlank() }?.let(Bello::nome),
        comune?.let { "${it.nome} (${it.sigla})" },
    ).joinToString(", ")
    /** L'indirizzo del punto mostrato, mai quello chiesto se non è lui. */
    val etichetta: String get() = if (civico == null || esattezza == Esattezza.VIA) via else "$via ${civico.testo}"
}

/** Maiuscole da leggere: l'archivio scrive tutto maiuscolo. */
object Bello {
    private val MINUSCOLE = setOf("di", "del", "dello", "della", "dei", "degli", "delle", "de", "e", "ed", "a", "al", "allo", "alla", "ai", "alle", "la", "il", "lo", "le", "in", "da", "dal", "su", "sul")
    private val ROMANO = Regex("^[IVX]{2,}$")
    fun nome(s: String): String = s.trim().split(Regex("\\s+")).mapIndexed { i, p ->
        val m = p.lowercase()
        when {
            i > 0 && m in MINUSCOLE -> m
            ROMANO.matches(p) || (p.length == 1) -> p.uppercase()
            else -> m.split("'").let { q ->
                q.mapIndexed { j, x -> if (j == 0 && q.size > 1 && x.length <= 4 && i > 0 && x in setOf("l", "d", "dell", "all", "nell", "sull")) x else grande(x) }.joinToString("'")
            }
        }
    }.joinToString(" ")
    private fun grande(x: String): String { val i = x.indexOfFirst { it.isLetter() }; return if (i < 0) x else x.substring(0, i) + x[i].uppercase() + x.substring(i + 1) }
}

/** Cerca un indirizzo italiano negli archivi scaricati. */
class Ricerca(private val archivi: () -> List<Archivio>) {

    fun cerca(testo: String, lat: Double?, lng: Double?, limite: Int = 10): List<Esito> {
        val archivi = archivi()
        if (archivi.isEmpty()) return emptyList()
        for (l in Indirizzo.leggi(testo)) {
            val esiti = archivi.flatMap { cercaIn(it, l, lat, lng) }
            if (esiti.isNotEmpty()) {
                val migliore = esiti.maxOf { it.punteggio }
                return esiti.filter { it.punteggio >= migliore - 0.35 }
                    .sortedWith(compareByDescending<Esito> { (it.punteggio * 20).toInt() }.thenBy { it.approssimato }.thenBy { lontano(it, lat, lng) })
                    .distinctBy { Triple(it.etichetta, it.luogo, it.esattezza) }.take(limite)
            }
        }
        return emptyList()
    }

    private fun lontano(e: Esito, lat: Double?, lng: Double?) = if (lat == null || lng == null) 0.0 else Comuni.metri(lat, lng, e.lat, e.lng)

    private data class Trovata(val a: Archivio, val s: Strada, val punti: Double)

    private fun cercaIn(a: Archivio, l: Indirizzo, lat: Double?, lng: Double?): List<Esito> {
        val scritte = Testo.parole(l.via)
        val finale = l.numero == null && l.luogo.isEmpty()
        val presenti = a.comuni()
        val trovate = ArrayList<Trovata>()
        if (l.luogo.isNotEmpty()) {
            val luogo = chiaveLuogo(l.luogo)
            for (c in comuniCon(luogo, presenti)) trovate += vie(a, a.stradeDelComune(c.istat), scritte, false, 0.3)
            // Una frazione: «Via Nuova 21, Torre Faro».
            if (luogo.isNotEmpty()) trovate += candidate(a, scritte, false)
                .filter { contiene(chiaveLuogo(it.localita), luogo) }.let { vie(a, it, scritte, false, 0.3) }
        }
        if (trovate.isEmpty()) {
            // «via roma perugia», senza virgola: le ultime parole possono essere il luogo.
            for (n in minOf(4, scritte.size - 2) downTo 1) {
                val luogo = Testo.nome(listOf("") + scritte.takeLast(n)).parole.filter { it.isNotEmpty() }
                val via = scritte.dropLast(n)
                for (c in comuniCon(luogo, presenti)) trovate += vie(a, a.stradeDelComune(c.istat), via, false, 0.2)
                trovate += candidate(a, via, false).filter { it.localita.isNotEmpty() && chiaveLuogo(it.localita) == luogo }.let { vie(a, it, via, false, 0.2) }
            }
            trovate += vie(a, candidate(a, scritte, finale), scritte, finale, if (l.luogo.isEmpty()) 0.0 else -0.2)
        }
        if (trovate.isEmpty() && lat != null && lng != null) {
            // Un errore di battitura: si rilegge tutto, ma solo nei Comuni vicini.
            presenti.mapNotNull { Comuni.tutti[it] }.sortedBy { Comuni.metri(lat, lng, it.lat, it.lng) }.take(6)
                .forEach { trovate += vie(a, a.stradeDelComune(it.istat), scritte, finale, -0.1) }
        }
        val meglio = trovate.maxOfOrNull { it.punti } ?: return emptyList()
        return trovate.filter { it.punti >= meglio - 0.35 }.sortedByDescending { it.punti }.distinctBy { it.s.id }
            .sortedWith(compareByDescending<Trovata> { (it.punti * 20).toInt() }.thenBy { t ->
                Comuni.tutti[t.s.istat]?.let { c -> if (lat == null || lng == null) 0.0 else Comuni.metri(lat, lng, c.lat, c.lng) } ?: 1e9
            }).take(60).mapNotNull { esito(it, l, lat, lng) }
    }

    /** Le parole di un luogo, senza «frazione», «località» e simili davanti. */
    private fun chiaveLuogo(s: String): List<String> {
        val p = Testo.parole(s)
        val q = if (p.size > 1 && Testo.specie(p[0]) in LUOGHI) p.drop(1) else p
        return Testo.nome(listOf("") + q).parole.filter { it.isNotEmpty() }
    }

    private fun contiene(tutte: List<String>, cercate: List<String>) = cercate.isNotEmpty() && tutte.isNotEmpty() && (tutte.containsAll(cercate) || cercate.containsAll(tutte))

    private fun comuniCon(luogo: List<String>, presenti: Set<String>): List<Comune> {
        if (luogo.isEmpty()) return emptyList()
        return Comuni.nel(luogo, presenti.mapNotNull { Comuni.tutti[it] }).take(8)
    }

    /** Vie che contengono la parola meno comune tra quelle scritte. */
    private fun candidate(a: Archivio, scritte: List<String>, finale: Boolean): List<Strada> {
        val parole = Testo.nome(scritte).parole.filter { it.length > 1 && it !in Testo.TITOLI }
            .ifEmpty { Testo.nome(scritte).parole }
        var migliori: List<Strada>? = null
        for ((i, p) in parole.withIndex().sortedByDescending { it.value.length }) {
            val s = a.stradeConParola(p, finale && i == parole.lastIndex && p.length >= 3, 4000)
            if (s.isNotEmpty() && (migliori == null || s.size < migliori.size)) migliori = s
        }
        return migliori.orEmpty()
    }

    private fun vie(a: Archivio, strade: List<Strada>, scritte: List<String>, finale: Boolean, base: Double): List<Trovata> {
        val cercata = Testo.nome(scritte)
        return strade.mapNotNull { s -> punti(cercata, s.norma, finale)?.let { Trovata(a, s, it + base) } }
    }

    private fun esito(t: Trovata, l: Indirizzo, lat: Double?, lng: Double?): Esito? {
        val comune = Comuni.tutti[t.s.istat]
        val civici = t.a.civici(t.s.id)
        val posti = civici.filter { it.haPosizione }
        fun e(x: Esattezza, c: Civico?, meno: Double = 0.0): Esito? {
            val la = c?.lat ?: comune?.lat ?: return null
            val lo = c?.lng ?: comune?.lng ?: return null
            return Esito(t.s, comune, x, l.civico, c, la, lo, t.punti - meno)
        }
        if (l.numero == null) {
            val c = if (lat != null && lng != null) posti.minByOrNull { Comuni.metri(lat, lng, it.lat, it.lng) } else posti.getOrNull(posti.size / 2)
            return if (c != null) e(Esattezza.VIA, c) else e(Esattezza.SOLO_COMUNE, null, 0.1)
        }
        val uguali = civici.filter { it.numero == l.numero && stesso(it, l) }
        uguali.firstOrNull { it.haPosizione }?.let { return e(if (it.generica) Esattezza.PUNTO_GENERICO else Esattezza.ESATTO, it) }
        val perche = if (uguali.isNotEmpty()) Esattezza.SENZA_POSIZIONE else Esattezza.MANCA
        val vicino = vicino(posti, l)
        return if (vicino != null) e(perche, vicino, 0.1) else e(Esattezza.SOLO_COMUNE, null, 0.15)
    }

    companion object {
        private val LUOGHI = setOf("frazione", "localita", "zona", "quartiere", "villaggio", "borgata", "rione")

        /** Stesso esponente e stesso colore. «12/r» vale sia come rosso sia come esponente R. */
        internal fun stesso(c: Civico, l: Indirizzo): Boolean {
            val esp = l.esponente.lowercase()
            if (esp == "r" && l.colore == Colore.NESSUNO) return c.esponente == "r" || (c.esponente.isEmpty() && c.colore == Colore.ROSSO)
            if (c.esponente != esp) return false
            return when (l.colore) {
                Colore.ROSSO -> c.colore == Colore.ROSSO
                // Senza dirlo si intende il nero: un numero rosso è un'altra porta, anche lontana.
                else -> c.colore != Colore.ROSSO
            }
        }

        /** Il civico con posizione più vicino per numero, meglio se dallo stesso lato (pari o dispari) e dello stesso colore. */
        internal fun vicino(posti: List<Civico>, l: Indirizzo): Civico? {
            val n = l.numero ?: return null
            val rosso = l.colore == Colore.ROSSO || (l.esponente == "r")
            return posti.filterNot { it.generica }.ifEmpty { posti }.minWithOrNull(
                compareBy<Civico> { Math.abs(it.numero - n) + (if ((it.numero - n) % 2 != 0) 3 else 0) + (if ((it.colore == Colore.ROSSO) != rosso) 6 else 0) }
                    .thenBy { it.esponente.length }.thenBy { it.esponente },
            )
        }

        /** Da 0 a 1 quanto la via [vera] risponde a quella [cercata]; null se non è lei. */
        internal fun punti(cercata: Testo.Nome, vera: Testo.Nome, finale: Boolean): Double? {
            val c = cercata.parole; val v = vera.parole
            if (c.isEmpty() || v.isEmpty()) return null
            val usate = BooleanArray(v.size)
            var somma = 0.0
            for ((i, w) in c.withIndex()) {
                var meglio = 0.0; var dove = -1
                for (j in v.indices) if (!usate[j]) Testo.somiglia(w, v[j], finale && i == c.lastIndex).let { if (it > meglio) { meglio = it; dove = j } }
                if (dove < 0) { if (w in Testo.TITOLI || (w.length == 1 && w != "s" && c.size > 1 && !w[0].isDigit())) { somma += 0.6; continue } else return null }
                usate[dove] = true; somma += meglio
            }
            var p = somma / c.size
            // Le parole in più della via vera tolgono poco: «via Garibaldi» per «via Giuseppe Garibaldi».
            v.indices.filter { !usate[it] }.forEach { p -= if (v[it] in Testo.TITOLI) 0.03 else 0.08 }
            if (cercata.specie != null && vera.specie != null && cercata.specie != vera.specie) p -= 0.25
            if (cercata.specie != null && vera.specie == null) p -= 0.1
            return p.takeIf { it >= 0.4 }
        }
    }
}
