package it.ortix.mappe.ponte

import android.database.sqlite.SQLiteDatabase
import app.vela.offline.PmtilesCompact
import app.vela.offline.PmtilesReader
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPOutputStream
import java.util.zip.Inflater
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

/**
 * Le mappe che stanno solo nel database di MapLibre (`mbgl-offline.db`): le aree salvate e le zone
 * già guardate, riscritte come archivi PMTiles. Il database si apre in sola lettura e solo dal
 * processo `:ponte`: nello stesso processo di MapLibre, che ha un SQLite suo, i blocchi sui file
 * non varrebbero.
 */
object Salvate {
    const val GUARDATA = "guardata"
    const val AREA = "area"

    /** Al massimo tante tessere per archivio, le più recenti. */
    private const val TESSERE = 80_000
    /** Sotto questo zoom una tessera copre mezzo continente: non dice dove si è guardato. */
    private const val ZOOM_ZONA = 10

    data class Posto(val z: Int, val x: Int, val y: Int)

    data class Riquadro(val sud: Double, val ovest: Double, val nord: Double, val est: Double)

    class Zona(
        val id: String, val nome: String, val copertura: String, val riquadro: Riquadro,
        val zoomMin: Int, val zoomMax: Int, val byte: Long, val modificata: Long,
    )

    private fun lon(x: Int, z: Int) = x.toDouble() / (1 shl z) * 360.0 - 180.0
    private fun lat(y: Int, z: Int) = atan(sinh(PI * (1 - 2.0 * y / (1 shl z)))) * 180.0 / PI

    /** Il rettangolo che contiene le tessere date. */
    fun riquadro(posti: Iterable<Posto>): Riquadro? {
        var s = 90.0; var w = 180.0; var n = -90.0; var e = -180.0
        for (p in posti) {
            s = minOf(s, lat(p.y + 1, p.z)); n = maxOf(n, lat(p.y, p.z))
            w = minOf(w, lon(p.x, p.z)); e = maxOf(e, lon(p.x + 1, p.z))
        }
        return if (n > s) Riquadro(s, w, n, e) else null
    }

    /**
     * Scrive in [file] un archivio PMTiles v3 con le tessere in [posti]; [leggi] dà la tessera MVT
     * non compressa, o null per saltarla. Falso, e nessun file, se non ce n'è nessuna.
     */
    fun scrivi(file: File, posti: Collection<Posto>, leggi: (Posto) -> ByteArray?): Boolean {
        val dati = File(file.path + ".dati")
        val nuovo = File(file.path + ".nuovo")
        try {
            val voci = ArrayList<PmtilesReader.Entry>(posti.size)
            val messi = ArrayList<Posto>(posti.size)
            var qui = 0L
            dati.outputStream().buffered().use { fuori ->
                for ((numero, p) in posti.map { PmtilesReader.tileId(it.z, it.x, it.y) to it }.sortedBy { it.first }) {
                    val tessera = leggi(p) ?: continue
                    val chiusa = comprimi(tessera)
                    fuori.write(chiusa)
                    voci.add(PmtilesReader.Entry(numero, qui, chiusa.size.toLong(), 1))
                    messi.add(p)
                    qui += chiusa.size
                }
            }
            val r = riquadro(messi) ?: return false
            val elenco = PmtilesCompact.writeDirectory(voci, 2) ?: return false
            val note = comprimi("{}".toByteArray())
            val testa = ByteBuffer.allocate(127).order(ByteOrder.LITTLE_ENDIAN)
            testa.put("PMTiles".toByteArray()).put(3.toByte())
            testa.putLong(127).putLong(elenco.size.toLong())
            testa.putLong(127L + elenco.size).putLong(note.size.toLong())
            testa.putLong(0).putLong(0)
            testa.putLong(127L + elenco.size + note.size).putLong(qui)
            testa.putLong(voci.size.toLong()).putLong(voci.size.toLong()).putLong(voci.size.toLong())
            val basso = messi.minOf { it.z }
            testa.put(1.toByte()).put(2.toByte()).put(2.toByte()).put(1.toByte())
            testa.put(basso.toByte()).put(messi.maxOf { it.z }.toByte())
            fun gradi(v: Double) = testa.putInt(Math.round(v * 1e7).toInt())
            gradi(r.ovest); gradi(r.sud); gradi(r.est); gradi(r.nord)
            testa.put(basso.toByte()); gradi((r.ovest + r.est) / 2); gradi((r.sud + r.nord) / 2)
            RandomAccessFile(nuovo, "rw").use { out ->
                out.setLength(0)
                out.write(testa.array()); out.write(elenco); out.write(note)
                dati.inputStream().use { dentro ->
                    val pezzo = ByteArray(64 * 1024)
                    while (true) { val n = dentro.read(pezzo); if (n < 0) break; out.write(pezzo, 0, n) }
                }
            }
            return nuovo.renameTo(file)
        } finally {
            dati.delete(); nuovo.delete()
        }
    }

    private fun comprimi(b: ByteArray): ByteArray =
        ByteArrayOutputStream().also { s -> GZIPOutputStream(s).use { it.write(b) } }.toByteArray()

    /** MapLibre tiene i dati compressi con zlib, quando conviene. */
    internal fun apri(dati: ByteArray, compresso: Boolean): ByteArray {
        if (!compresso) return dati
        val gonfia = Inflater()
        try {
            gonfia.setInput(dati)
            val fuori = ByteArrayOutputStream(dati.size * 3)
            val pezzo = ByteArray(16 * 1024)
            while (!gonfia.finished()) {
                val n = gonfia.inflate(pezzo)
                if (n == 0 && (gonfia.needsInput() || gonfia.needsDictionary())) error("dati troncati")
                fuori.write(pezzo, 0, n)
                if (fuori.size() > 16 * 1024 * 1024) error("tessera troppo grande")
            }
            return fuori.toByteArray()
        } finally {
            gonfia.end()
        }
    }

    // Da qui in giù serve Android.

    private fun <T> nel(db: File, se: T, blocco: (SQLiteDatabase) -> T): T {
        if (!db.isFile) return se
        return runCatching {
            // Il gestore vuoto è voluto: quello di Android cancella il database che gli pare rovinato.
            SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS) { }
                .use(blocco)
        }.getOrDefault(se)
    }

    private const val MAPPA = "t.url_template LIKE '%openfreemap%.pbf' AND t.data IS NOT NULL"

    /** Le aree salvate da chi usa l'app (non la mappa lungo il percorso), con il loro nome. */
    private fun aree(db: SQLiteDatabase): Map<Long, String> = db.rawQuery("SELECT id, description FROM regions", null).use { c ->
        val nomi = LinkedHashMap<Long, String>()
        while (c.moveToNext()) {
            val note = runCatching { JSONObject(String(c.getBlob(1))) }.getOrNull()
            if (note?.optBoolean("routeStrip") == true) continue
            nomi[c.getLong(0)] = note?.optString("name")?.takeIf { it.isNotBlank() } ?: "Area salvata"
        }
        nomi
    }

    private class Scelte(val righe: LinkedHashMap<Posto, Long>, val byte: Long, val modificata: Long)

    /** Le tessere di una zona (riga per posto), le più recenti per prime. */
    private fun scelte(db: SQLiteDatabase, area: Long?, aree: Set<Long>): Scelte {
        val da = if (area != null) "tiles t JOIN region_tiles r ON r.tile_id = t.id WHERE r.region_id = $area AND"
        else if (aree.isEmpty()) "tiles t WHERE" else "tiles t WHERE t.id NOT IN (SELECT tile_id FROM region_tiles WHERE region_id IN (${aree.joinToString()})) AND"
        val righe = LinkedHashMap<Posto, Long>()
        var byte = 0L
        var ultima = 0L
        db.rawQuery("SELECT t.id, t.z, t.x, t.y, length(t.data), t.modified FROM $da $MAPPA ORDER BY t.accessed DESC", null).use { c ->
            while (c.moveToNext() && righe.size < TESSERE) {
                val p = Posto(c.getInt(1), c.getInt(2), c.getInt(3))
                if (p in righe) continue
                righe[p] = c.getLong(0)
                byte += c.getLong(4)
                ultima = maxOf(ultima, c.getLong(5))
            }
        }
        return Scelte(righe, byte, ultima * 1000)
    }

    private fun zona(id: String, nome: String, copertura: String, s: Scelte): Zona? {
        val posti = s.righe.keys
        if (posti.isEmpty()) return null
        val alto = posti.maxOf { it.z }
        // Un'area: le tessere più fini. Le zone guardate: tutte quelle abbastanza fini da dire dove.
        val r = riquadro(posti.filter { if (copertura == AREA) it.z == alto else it.z >= ZOOM_ZONA }) ?: return null
        return Zona(id, nome, copertura, r, posti.minOf { it.z }, alto, s.byte, s.modificata)
    }

    fun zone(db: File): List<Zona> = nel(db, emptyList()) { d ->
        val nomi = aree(d)
        nomi.mapNotNull { (n, nome) -> zona("area-$n", nome, AREA, scelte(d, n, nomi.keys)) } +
            listOfNotNull(zona(GUARDATA, "Zone già guardate", GUARDATA, scelte(d, null, nomi.keys)))
    }

    /** L'archivio della zona [id], in [cartella]: si rifà solo quando le sue tessere cambiano. */
    @Synchronized
    fun archivio(db: File, id: String, cartella: File): File? = nel<File?>(db, null) { d ->
        val nomi = aree(d)
        val area = if (id == GUARDATA) null else id.removePrefix("area-").toLongOrNull()?.takeIf { it in nomi } ?: return@nel null
        val s = scelte(d, area, nomi.keys)
        if (s.righe.isEmpty()) return@nel null
        cartella.mkdirs()
        val file = File(cartella, "$id@${s.modificata}-${s.byte}-${s.righe.size}.pmtiles")
        val fatto = file.isFile || scrivi(file, s.righe.keys) { p ->
            d.rawQuery("SELECT data, compressed FROM tiles WHERE id = ${s.righe.getValue(p)}", null).use { c ->
                if (!c.moveToFirst() || c.isNull(0)) null else runCatching { apri(c.getBlob(0), c.getInt(1) == 1) }.getOrNull()
            }
        }
        // Chi sta leggendo una copia vecchia la tiene aperta.
        cartella.listFiles()?.filter { it.name.startsWith("$id@") && it != file }?.forEach { it.delete() }
        file.takeIf { fatto }
    }

    /** Un intervallo di caratteri che MapLibre ha già scaricato, o null. */
    fun carattere(db: File, pila: String, intervallo: String): ByteArray? = nel<ByteArray?>(db, null) { d ->
        val come = "%/" + pila.replace(" ", "%") + "/" + intervallo
        d.rawQuery("SELECT data, compressed FROM resources WHERE url LIKE ? AND data IS NOT NULL ORDER BY modified DESC LIMIT 1", arrayOf(come)).use { c ->
            if (c.moveToFirst()) apri(c.getBlob(0), c.getInt(1) == 1) else null
        }
    }
}
