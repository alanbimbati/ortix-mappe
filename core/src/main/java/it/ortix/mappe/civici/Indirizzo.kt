package it.ortix.mappe.civici

/** Un modo di leggere quello che è stato scritto: via, numero e luogo (Comune, frazione o provincia). */
data class Indirizzo(
    val via: String,
    val numero: Int?,
    val esponente: String = "",
    val colore: Colore = Colore.NESSUNO,
    val luogo: String = "",
) {
    /** «12», «12/A», «12 bis», come lo si è chiesto. */
    val civico: String get() = numero?.let { Civico(it, esponente, colore).testo } ?: ""

    companion object {
        private val NUMERO = Regex(
            "(?<![\\p{L}\\d])(?:n(?:\\.|°|um\\.?|r\\.?)?\\s*)?(\\d{1,5})" +
                "(?:\\s*[/\\\\-]\\s*(bis|ter|quater|[a-z]\\d{0,2}|\\d{1,3}[a-z]?)|\\s*(bis|ter|quater)|([a-z])|\\s+((?:[a-z](?=\\s*(?:,|$|- )))|(?:[a-df-mpqs-z](?=\\s+[a-z]{3,}))))?" +
                "(?:\\s*[/ ]?\\s*(rosso|nero|r|n)(?=\\s*(?:,|$)))?(?![\\p{L}\\d])",
        )
        private val CAP = Regex("(?<![\\p{L}\\d/])\\d{5}(?![\\p{L}\\d])")
        private val PROVINCIA = Regex("\\(\\s*[a-z]{2}\\s*\\)")
        private val ITALIA = Regex(",?\\s*\\bitalia\\s*$")

        /**
         * Le letture possibili di [testo], dalla più probabile. Più di una perché «via 4 novembre 12» ha due
         * numeri e «via roma perugia» non dice dove finisce la via: decide poi l'archivio, che sa quali vie esistono.
         */
        fun leggi(testo: String): List<Indirizzo> {
            var t = Testo.piega(testo).trim().replace(PROVINCIA, " ").replace(ITALIA, "")
            // Il CAP si toglie solo se resta qualcosa: «00100» da solo non è un indirizzo.
            val senza = t.replace(CAP) { m -> if (m.range.first == 0 && m.range.last == t.length - 1) m.value else " " }
            t = senza.replace(Regex("\\s+"), " ").trim(' ', ',')
            if (t.none { it.isLetter() }) return emptyList()
            val out = LinkedHashSet<Indirizzo>()
            for (m in NUMERO.findAll(t).toList().asReversed()) {
                val prima = t.substring(0, m.range.first).trim(' ', ',')
                val dopo = t.substring(m.range.last + 1).trim(' ', ',')
                val seguente = Testo.parole(dopo).firstOrNull()
                val numero = m.groupValues[1].toInt()
                if (numero == 0) continue
                val esp = m.groupValues.subList(2, 6).firstOrNull { it.isNotEmpty() }.orEmpty()
                val colore = when (m.groupValues[6]) { "rosso", "r" -> Colore.ROSSO; "nero", "n" -> Colore.NERO; else -> Colore.NESSUNO }
                fun metti(via: String, luogo: String) {
                    if (!via.any { it.isLetter() }) return
                    luogoDavanti(via)?.let { (davanti, resto) ->
                        out += Indirizzo(resto, numero, esp, colore, listOf(davanti, luogo).filter { it.isNotEmpty() }.joinToString(" "))
                    }
                    out += Indirizzo(via, numero, esp, colore, luogo)
                }
                if (prima.isEmpty()) {
                    // «12 via Roma, Perugia»: il numero davanti.
                    if (seguente in Testo.MESI) continue
                    val (via, luogo) = dividi(dopo); metti(via, luogo)
                } else {
                    // «via 4 novembre»: quel numero è nel nome.
                    if (seguente in Testo.MESI) continue
                    val ultima = Testo.parole(prima).lastOrNull()
                    if (ultima in STRADE_NUMERATE || ultima == "km") continue
                    val (via, luogo) = dividi(prima)
                    metti(via, listOf(luogo, dopo).filter { it.isNotEmpty() }.joinToString(" "))
                }
            }
            val (via, luogo) = dividi(t)
            if (via.any { it.isLetter() }) out += Indirizzo(via, null, luogo = luogo)
            return out.toList()
        }

        private val STRADE_NUMERATE = setOf("ss", "sp", "sr", "sc", "statale", "provinciale", "regionale")

        /** «Perugia via Roma»: il luogo scritto davanti alla via, senza virgola. */
        private fun luogoDavanti(via: String): Pair<String, String>? {
            val p = via.split(' ').filter { it.isNotEmpty() }
            fun specie(s: String) = Testo.parole(s).singleOrNull()?.let(Testo::specie)
            if (p.size < 3 || specie(p[0]) != null) return null
            val i = (1 until p.size - 1).firstOrNull { specie(p[it]) in VIE_CERTE } ?: return null
            return p.take(i).joinToString(" ") to p.drop(i).joinToString(" ")
        }

        /** Separa via e luogo alle virgole: la via è il pezzo che comincia con una specie, o il primo. */
        private fun dividi(s: String): Pair<String, String> {
            val pezzi = s.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
            if (pezzi.size <= 1) return s.trim() to ""
            val i = pezzi.indexOfFirst { p -> Testo.parole(p).let { it.size > 1 && Testo.specie(it[0]) in VIE_CERTE } }.coerceAtLeast(0)
            return pezzi[i] to pezzi.filterIndexed { j, _ -> j != i }.joinToString(" ")
        }

        /** Specie che non sono anche un modo di dire il luogo («frazione Colle», «località Ponte»). */
        private val VIE_CERTE = Testo.SPECIE - setOf("frazione", "localita", "zona", "quartiere", "villaggio", "borgo", "rione", "regione")
    }
}
