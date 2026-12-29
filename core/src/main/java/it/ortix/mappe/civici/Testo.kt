package it.ortix.mappe.civici

import java.text.Normalizer

/**
 * Rende confrontabili i nomi delle strade italiane: «P.zza G. Garibaldi», «PIAZZA GIUSEPPE GARIBALDI» e
 * «piazza garibaldi» devono incontrarsi. La stessa funzione passa sui nomi dell'archivio e su quello che si scrive.
 */
object Testo {
    /** Specie di strada (la «DUG» dell'archivio nazionale). */
    val SPECIE = setOf(
        "via", "viale", "piazza", "piazzale", "piazzetta", "largo", "corso", "vicolo", "vico", "strada", "frazione",
        "localita", "contrada", "borgo", "borgata", "traversa", "salita", "discesa", "regione", "calle", "campo", "campiello",
        "fondamenta", "sestiere", "ramo", "lungotevere", "lungarno", "lungomare", "lungolago", "lungo", "rione", "villaggio",
        "galleria", "rampa", "scalinata", "cavalcavia", "circonvallazione", "rotonda", "ronco", "stradone", "stradella",
        "passaggio", "masseria", "cascina", "sentiero", "parco", "quartiere", "zona", "nucleo", "molo", "banchina", "corte",
        "cortile", "passeggiata", "ss", "sp", "sr", "sc", "autostrada", "tangenziale", "raccordo", "bastioni", "alzaia",
        "ripa", "spianata", "belvedere", "piaggia", "costa", "chiasso", "sdrucciolo", "supportico", "cupa", "gradini",
        "strasse", "weg", "platz", "gasse",
    )

    /** Abbreviazioni di specie, senza punti («P.zza» diventa «pzza» prima di arrivare qui). */
    private val ABBREVIAZIONI = mapOf(
        "vle" to "viale", "vl" to "viale", "vial" to "viale",
        "pzza" to "piazza", "pza" to "piazza", "pz" to "piazza", "pzz" to "piazza", "piaz" to "piazza", "pazza" to "piazza",
        "ple" to "piazzale", "pzle" to "piazzale", "pzzle" to "piazzale", "pale" to "piazzale", "pzta" to "piazzetta", "ptta" to "piazzetta",
        "lgo" to "largo", "cso" to "corso", "crso" to "corso", "vlo" to "vicolo", "vic" to "vicolo", "vco" to "vicolo",
        "str" to "strada", "stra" to "strada", "sda" to "strada", "fne" to "frazione", "fraz" to "frazione", "frz" to "frazione",
        "loc" to "localita", "lta" to "localita", "cda" to "contrada", "ctr" to "contrada", "ctra" to "contrada", "contr" to "contrada", "cta" to "contrada",
        "bgo" to "borgo", "bgta" to "borgata", "trav" to "traversa", "trv" to "traversa", "sal" to "salita", "reg" to "regione",
        "circ" to "circonvallazione", "cne" to "circonvallazione", "lgt" to "lungotevere", "ltv" to "lungotevere", "lng" to "lungo",
        "vill" to "villaggio", "gall" to "galleria", "qre" to "quartiere", "strasse" to "strasse", "straße" to "strasse",
    )

    /** Abbreviazioni dentro il nome. */
    private val NOMI = mapOf(
        "flli" to "fratelli", "gen" to "generale", "cap" to "capitano", "col" to "colonnello", "mons" to "monsignor", "monsignore" to "monsignor",
        "card" to "cardinale", "prof" to "professor", "professore" to "professor", "ing" to "ingegner", "ingegnere" to "ingegner",
        "avv" to "avvocato", "dott" to "dottor", "dottore" to "dottor", "dr" to "dottor", "on" to "onorevole", "sen" to "senatore",
        "cav" to "cavaliere", "mllo" to "maresciallo", "mar" to "maresciallo", "ten" to "tenente", "serg" to "sergente", "magg" to "maggiore",
        "comm" to "commendatore", "mad" to "madonna", "mma" to "madonna", "vitt" to "vittorio", "em" to "emanuele", "nazle" to "nazionale",
        "prov" to "provinciale", "vicle" to "vicinale", "com" to "comunale", "stat" to "statale",
    )

    /** Titoli: mancano spesso da una parte sola, quindi contano poco nel confronto. */
    internal val TITOLI = setOf(
        "generale", "capitano", "colonnello", "monsignor", "cardinale", "professor", "ingegner", "avvocato", "dottor", "onorevole",
        "senatore", "cavaliere", "maresciallo", "tenente", "sergente", "maggiore", "commendatore", "don", "papa", "padre", "re", "conte",
        "fratelli", "martiri", "caduti", "beato", "beata",
    )

    private val VUOTE = setOf(
        "di", "del", "dello", "della", "dell", "dei", "degli", "delle", "de", "d", "e", "ed", "a", "al", "allo", "alla", "ai", "agli",
        "alle", "all", "la", "il", "lo", "le", "l", "gli", "in", "da", "dal", "dalla", "su", "sul", "sulla", "nel", "nella",
    )

    internal val MESI = setOf(
        "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre",
    )

    private val NUMERI = mapOf(
        "primo" to "1", "prima" to "1", "due" to "2", "secondo" to "2", "seconda" to "2", "tre" to "3", "terzo" to "3", "terza" to "3", "quattro" to "4",
        "quarto" to "4", "quinto" to "5", "sesto" to "6", "sette" to "7", "settimo" to "7", "otto" to "8", "ottavo" to "8", "nove" to "9", "dieci" to "10",
        "dodici" to "12", "sedici" to "16", "venti" to "20", "ventuno" to "21", "ventidue" to "22", "ventitre" to "23", "ventiquattro" to "24",
        "venticinque" to "25", "ventisei" to "26", "ventisette" to "27", "ventotto" to "28", "ventinove" to "29", "trenta" to "30", "trentuno" to "31",
    )

    private val SANTI = setOf("san", "santo", "santa", "sant", "ss", "santi", "sante", "santissima", "santissimo", "s", "sta", "sto")
    private const val SANTO = "s"

    private val ROMANO = Regex("^(x{0,3})(ix|iv|v?i{0,3})$")

    /** Minuscolo e senza accenti. */
    fun piega(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
            .replace("ß", "ss")

    private val PUNTATA = Regex("(?<![\\p{L}\\d])([a-z]{1,2})\\.\\s?([a-z]{2,4})(?![\\p{L}])")
    private val STATALE = Regex("(?<![\\p{L}\\d])s\\s?\\.?\\s?([spr])\\s?\\.?\\s?(?:n\\.?\\s*)?(?=\\d)")
    private val DIVISORE = Regex("[^\\p{L}\\p{N}]+")

    /** Le parole di [s], piegate, con le abbreviazioni puntate ricomposte («P.zza», «C.so», «F.lli»). */
    fun parole(s: String): List<String> {
        var t = piega(s).replace(STATALE) { " s${it.groupValues[1]} " }
        t = t.replace(PUNTATA) { m ->
            val unita = m.groupValues[1] + m.groupValues[2]
            if (unita in ABBREVIAZIONI || unita in NOMI) unita else "${m.groupValues[1]} ${m.groupValues[2]}"
        }
        return t.split(DIVISORE).filter { it.isNotEmpty() }
    }

    private fun romano(p: String): Int? {
        val m = ROMANO.find(p) ?: return null
        val decine = m.groupValues[1].length * 10
        val unita = when (val u = m.groupValues[2]) {
            "" -> 0; "ix" -> 9; "iv" -> 4
            else -> (if (u.startsWith("v")) 5 else 0) + u.count { it == 'i' }
        }
        return (decine + unita).takeIf { it > 0 }
    }

    /** La specie della parola [p] in testa a un indirizzo, anche abbreviata; null se non lo è. */
    fun specie(p: String): String? = when {
        p in SPECIE -> p
        p == "v" -> "via"
        else -> ABBREVIAZIONI[p]
    }

    /** Nome di strada confrontabile: la specie e le parole che distinguono. */
    data class Nome(val specie: String?, val parole: List<String>)

    fun nome(s: String): Nome = nome(parole(s))

    fun nome(grezze: List<String>): Nome {
        if (grezze.isEmpty()) return Nome(null, emptyList())
        var p = grezze
        // «strada statale 73», «strada provinciale 12»: come SS 73, SP 12.
        if (p.size >= 3 && specie(p[0]) == "strada") {
            val sigla = when (p[1]) { "statale", "stat" -> "ss"; "provinciale", "prov" -> "sp"; "regionale" -> "sr"; else -> null }
            if (sigla != null && p[2].first().isDigit()) p = listOf(sigla) + p.drop(2)
        }
        val specie = specie(p[0])?.takeIf { p.size > 1 }
        val resto = if (specie != null) p.drop(1) else p
        val out = ArrayList<String>(resto.size)
        for ((i, w) in resto.withIndex()) {
            val dopo = resto.getOrNull(i + 1)
            when {
                w in SANTI && dopo != null -> out += SANTO
                dopo in MESI && (w == "i" || w == "1o" || w == "1") -> out += "1"
                w == "o" && out.lastOrNull() == "1" -> Unit // «1° maggio»
                (w.length >= 2 || dopo in MESI) && romano(w) != null -> out += romano(w).toString()
                w in NUMERI && (dopo in MESI || (dopo == null && resto.size > 1)) -> out += NUMERI.getValue(w)
                w in VUOTE && resto.size > 1 -> Unit
                else -> out += NOMI[w] ?: w
            }
        }
        return Nome(specie, out.ifEmpty { resto })
    }

    /** Quanto [cercata] assomiglia a [vera], da 0 a 1. [finale]: è l'ultima parola scritta e può essere a metà. */
    internal fun somiglia(cercata: String, vera: String, finale: Boolean): Double = when {
        cercata == vera -> 1.0
        cercata.length == 1 && cercata != SANTO && vera.startsWith(cercata) -> 0.75
        vera.length == 1 && vera != SANTO && cercata.startsWith(vera) -> 0.75
        cercata.first().isDigit() || vera.first().isDigit() -> 0.0
        finale && cercata.length >= 3 && vera.startsWith(cercata) -> 0.85
        minOf(cercata.length, vera.length) >= 5 && unErrore(cercata, vera) -> 0.7
        else -> 0.0
    }

    /** Vero se le due parole differiscono per una sola lettera, in più, in meno, cambiata o scambiata con la vicina. */
    internal fun unErrore(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        val ra = a.substring(i); val rb = b.substring(i)
        return when {
            a.length == b.length -> ra.drop(1) == rb.drop(1) ||
                (ra.length >= 2 && ra[0] == rb[1] && ra[1] == rb[0] && ra.drop(2) == rb.drop(2))
            a.length > b.length -> ra.drop(1) == rb
            else -> ra == rb.drop(1)
        }
    }
}
