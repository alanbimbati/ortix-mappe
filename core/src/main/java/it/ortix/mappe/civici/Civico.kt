package it.ortix.mappe.civici

import java.io.ByteArrayOutputStream

/** Un numero civico. [lat] e [lng] sono NaN quando il Comune non ne ha comunicato la posizione. */
data class Civico(
    val numero: Int,
    /** «a», «bis», «a/1», o vuoto. */
    val esponente: String = "",
    val colore: Colore = Colore.NESSUNO,
    val lat: Double = Double.NaN,
    val lng: Double = Double.NaN,
    val precisione: Precisione = Precisione.IGNOTA,
    /** La stessa posizione è scritta per molti numeri della via: non è il portone, è un punto generico. */
    val generica: Boolean = false,
) {
    val haPosizione: Boolean get() = !lat.isNaN() && !lng.isNaN()

    /** «12», «12/A», «12 bis», «12 rosso». */
    val testo: String get() = buildString {
        append(numero)
        if (esponente.isNotEmpty()) {
            if (esponente.length >= 3 && esponente.all { it.isLetter() }) append(' ').append(esponente)
            else append('/').append(esponente.uppercase())
        }
        when (colore) { Colore.ROSSO -> append(" rosso"); Colore.NERO -> Unit; Colore.NESSUNO -> Unit }
    }
}

enum class Colore { NESSUNO, ROSSO, NERO }

/** Come il Comune ha misurato la posizione (campo METODO dell'archivio nazionale). */
enum class Precisione {
    IGNOTA,
    /** Metodi 1 e 3: errore dichiarato sotto i 5 metri. */
    SOTTO_5_M,
    /** Metodi 2 e 4: errore dichiarato di 5 metri o più. */
    DA_5_M,
    /** Metodo 5: indicata a mano sul portale dei Comuni. */
    PORTALE;

    companion object {
        fun daMetodo(m: String): Precisione = when (m.trim()) { "1", "3" -> SOTTO_5_M; "2", "4" -> DA_5_M; "5" -> PORTALE; else -> IGNOTA }
    }
}

/** I civici di una via in pochi byte: differenze tra numeri e tra posizioni, al centomillesimo di grado (circa un metro). */
object Compatto {
    fun scrivi(civici: List<Civico>): ByteArray {
        val o = ByteArrayOutputStream(civici.size * 6)
        fun v(x: Long) { var n = x; while (n >= 0x80) { o.write(((n and 0x7f) or 0x80).toInt()); n = n ushr 7 }; o.write(n.toInt()) }
        fun z(x: Long) = v((x shl 1) xor (x shr 63))
        var n = 0; var la = 0L; var lo = 0L
        v(civici.size.toLong())
        for (c in civici) {
            z((c.numero - n).toLong()); n = c.numero
            val e = c.esponente.toByteArray()
            o.write((if (c.haPosizione) 1 else 0) or (if (e.isNotEmpty()) 2 else 0) or (c.colore.ordinal shl 2) or (c.precisione.ordinal shl 4) or (if (c.generica) 64 else 0))
            if (e.isNotEmpty()) { o.write(e.size); o.write(e) }
            if (c.haPosizione) {
                val a = Math.round(c.lat * 1e5); val b = Math.round(c.lng * 1e5)
                z(a - la); z(b - lo); la = a; lo = b
            }
        }
        return o.toByteArray()
    }

    fun leggi(b: ByteArray): List<Civico> {
        var i = 0
        fun v(): Long { var r = 0L; var s = 0; while (true) { val x = b[i++].toInt(); r = r or ((x and 0x7f).toLong() shl s); if (x and 0x80 == 0) return r; s += 7 } }
        fun z(): Long { val x = v(); return (x ushr 1) xor -(x and 1) }
        val quanti = v().toInt()
        val out = ArrayList<Civico>(quanti)
        var n = 0; var la = 0L; var lo = 0L
        repeat(quanti) {
            n += z().toInt()
            val f = b[i++].toInt()
            val e = if (f and 2 != 0) { val l = b[i++].toInt() and 0xff; String(b, i, l).also { i += l } } else ""
            var lat = Double.NaN; var lng = Double.NaN
            if (f and 1 != 0) { la += z(); lo += z(); lat = la / 1e5; lng = lo / 1e5 }
            out += Civico(n, e, Colore.entries[(f shr 2) and 3], lat, lng, Precisione.entries[(f shr 4) and 3], f and 64 != 0)
        }
        return out
    }
}
