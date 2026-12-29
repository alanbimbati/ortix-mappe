package it.ortix.mappe.civici

/** Una regione dell'archivio nazionale, con il peso del file ufficiale e di quello costruito sul telefono. */
data class Regione(val codice: String, val nome: String, val province: Set<Int>, val scaricaMb: Int, val occupaMb: Int, val civici: Int, val conPosizione: Int) {
    val indirizzo: String get() = "${Regioni.BASE}$codice"
}

object Regioni {
    const val BASE = "https://anncsu.open.agenziaentrate.gov.it/age-inspire/opendata/anncsu/getds.php?INDIR_"
    /** L'edizione su cui sono misurati pesi e conteggi. */
    const val EDIZIONE = "1 dicembre 2026"

    // Pesi e conteggi: tools/ortix/pesi.md dice come si rifanno.
    val tutte: List<Regione> = listOf(
        r("ABRU", "Abruzzo", 66..69), r("BASI", "Basilicata", 76..77), r("CALA", "Calabria", 78..80, 101, 102),
        r("CAMP", "Campania", 61..65), r("EMIL", "Emilia-Romagna", 33..40, 99), r("FRIU", "Friuli-Venezia Giulia", 30..32, 93),
        r("LAZI", "Lazio", 56..60), r("LIGU", "Liguria", 8..11), r("LOMB", "Lombardia", 12..20, 97, 98, 108),
        r("MARC", "Marche", 41..44, 109), r("MOLI", "Molise", 70..70, 94), r("PIEM", "Piemonte", 1..6, 96, 103),
        r("PUGL", "Puglia", 71..75, 110), r("SARD", "Sardegna", 90..92, 95, 104, 105, 106, 107, 111, 112, 113, 114, 115, 116, 117, 118, 119),
        r("SICI", "Sicilia", 81..89), r("TOSC", "Toscana", 45..53, 100), r("TREN", "Trentino-Alto Adige", 21..22),
        r("UMBR", "Umbria", 54..55), r("VALL", "Valle d'Aosta", 7..7), r("VENE", "Veneto", 23..29),
    )

    fun di(codice: String): Regione? = tutte.firstOrNull { it.codice == codice }

    /** La regione di un Comune, dal codice Istat (le prime tre cifre sono la provincia). */
    fun delComune(istat: String): Regione? = istat.take(3).toIntOrNull()?.let { p -> tutte.firstOrNull { p in it.province } }

    /** La regione di un punto: quella del Comune con il centro più vicino, se il punto gli sta dentro. */
    fun delPunto(lat: Double, lng: Double): Regione? = Comuni.tutti.values
        .minByOrNull { Comuni.metri(lat, lng, it.lat, it.lng) }
        ?.takeIf { Comuni.metri(lat, lng, it.lat, it.lng) <= it.raggioM }?.let { delComune(it.istat) }

    /** Di quale regione è un file appena letto; null se i Comuni sono di più regioni o di nessuna. */
    fun delFile(comuni: Set<String>): Regione? = comuni.groupingBy { delComune(it) }.eachCount().maxByOrNull { it.value }
        ?.takeIf { it.value >= comuni.size * 0.9 }?.key

    private fun r(c: String, n: String, p: IntRange, vararg altre: Int): Regione {
        val m = MISURE[c] ?: intArrayOf(0, 0, 0, 0)
        return Regione(c, n, p.toSet() + altre.toSet(), m[0], m[1], m[2], m[3])
    }
}
