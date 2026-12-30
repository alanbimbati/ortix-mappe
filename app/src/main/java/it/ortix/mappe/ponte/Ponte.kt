package it.ortix.mappe.ponte

import app.vela.offline.OfflineStyleJson
import app.vela.offline.PmtilesReader
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Le regole del ponte mappe verso Ortix Moto (contratto versione 1), senza Android: chi può
 * chiamare, quali regioni si mostrano, quali file si possono aprire, com'è fatto lo stile.
 */
object Ponte {
    const val AUTHORITY = "it.ortix.mappe.ponte"
    const val VERSIONE = 1
    const val ATTRIBUZIONE = "© OpenStreetMap · OpenMapTiles · OpenFreeMap"

    /** Pacchetto -> impronta SHA-256 (esadecimale minuscolo) del certificato di firma. */
    val AMMESSI = mapOf("com.velocitrack.app" to "1518d6a770bd4414783054aa29794559351c022815922c09e27cd012bb680bb7")

    /** [impronte] dà le impronte dei certificati attuali di un pacchetto: devono essere tutte quella attesa. */
    fun ammesso(pacchetti: List<String>, impronte: (String) -> List<String>): Boolean = pacchetti.any { p ->
        val attesa = AMMESSI[p] ?: return@any false
        val sue = impronte(p)
        sue.isNotEmpty() && sue.all { it == attesa }
    }

    class Regione(
        val id: String, val nome: String, val sud: Double, val ovest: Double, val nord: Double, val est: Double,
        val zoomMin: Int, val zoomMax: Int, val mondo: Boolean, val file: File,
    )

    private val ID = Regex("[a-z0-9_-]+")
    val PILE = setOf("Noto Sans Regular", "Noto Sans Italic", "Noto Sans Bold")
    val INTERVALLO = Regex("[0-9]{1,6}-[0-9]{1,6}\\.pbf")
    val SIMBOLI = setOf("ofm.json", "ofm.png", "ofm@2x.json", "ofm@2x.png")

    class Strada(val id: String, val sud: Double, val ovest: Double, val nord: Double, val est: Double, val file: File)

    /**
     * I file degli elementi della strada (semafori, stop, autovelox fissi) in [cartella]: `<id>.bin`,
     * testo gzip. Il rettangolo sta in `<id>.box` (`sud,ovest,nord,est`); senza, quattro zeri.
     */
    fun strade(cartella: File): List<Strada> =
        cartella.listFiles { f -> f.isFile && f.extension == "bin" && f.length() > 2 && ID.matches(f.nameWithoutExtension) }.orEmpty()
            .filter { f -> runCatching { f.inputStream().use { it.read() == 0x1f && it.read() == 0x8b } }.getOrDefault(false) }
            .map { f ->
                val b = runCatching { File(cartella, f.nameWithoutExtension + ".box").readText().trim().split(',').map(String::toDouble) }
                    .getOrNull()?.takeIf { it.size == 4 && it.all(Double::isFinite) } ?: listOf(0.0, 0.0, 0.0, 0.0)
                Strada(f.nameWithoutExtension, b[0], b[1], b[2], b[3], f)
            }
            .sortedBy { it.id }

    /** Gli archivi completi in [cartella]; di più copie di una regione (`id@n`) vale la più nuova che è completa. */
    fun regioni(cartella: File): List<Regione> =
        cartella.listFiles { f -> f.isFile && f.extension == "pmtiles" }.orEmpty()
            .groupBy { it.nameWithoutExtension.substringBefore('@') }
            .filterKeys { ID.matches(it) }
            .mapNotNull { (id, copie) ->
                copie.sortedByDescending { it.nameWithoutExtension.substringAfter('@', "0").toIntOrNull() ?: 0 }
                    .firstNotNullOfOrNull { regione(id, it) }
            }
            .sortedBy { it.id }

    private fun regione(id: String, file: File): Regione? {
        val testa = PmtilesReader.header(file) ?: return null
        val b = testa.bounds ?: return null
        if (!completo(file)) return null
        return Regione(id, nome(id), b[0], b[1], b[2], b[3], testa.minZoom, testa.maxZoom, id == "world", file)
    }

    /** Il file è lungo almeno quanto dichiara la sua testata (dati delle tessere: byte 56 e 64). */
    private fun completo(file: File): Boolean = runCatching {
        RandomAccessFile(file, "r").use { f ->
            val b = ByteArray(72)
            f.readFully(b)
            val n = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
            val inizio = n.getLong(56)
            val lungo = n.getLong(64)
            inizio >= 0 && lungo >= 0 && f.length() - inizio >= lungo
        }
    }.getOrDefault(false)

    private val NOMI = mapOf(
        "world" to "Mondo", "italy" to "Italia", "italy-centro" to "Italia, Centro", "italy-isole" to "Italia, Isole",
        "italy-nord-est" to "Italia, Nord-Est", "italy-nord-ovest" to "Italia, Nord-Ovest", "italy-sud" to "Italia, Sud",
    )

    fun nome(id: String): String = NOMI[id]
        ?: id.split('-', '_').filter { it.isNotEmpty() }.joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

    fun archivio(radice: File, id: String): File? = regioni(File(radice, "basemap")).firstOrNull { it.id == id }?.file

    /** Il file dei caratteri chiesto, solo con pila dell'elenco e nome di intervallo valido. */
    fun carattere(radice: File, pila: String, intervallo: String): File? {
        if (pila !in PILE || !INTERVALLO.matches(intervallo)) return null
        return File(radice, "glyphs/$pila/$intervallo").takeIf { it.isFile }
    }

    fun haCaratteri(radice: File): Boolean = carattere(radice, "Noto Sans Regular", "0-255.pbf") != null

    /**
     * Lo stile da consegnare: una sola sorgente vettoriale `openmaptiles`, un solo carattere per
     * livello fra quelli serviti, nessun indirizzo di rete. Sorgente, `glyphs` e `sprite` sono
     * segnaposto che Moto sostituisce. Null se [json] non è uno stile con quella sorgente.
     */
    fun stile(json: String): String? = runCatching {
        val base = "content://$AUTHORITY"
        val uno = OfflineStyleJson.fromFiles(json, "$base/tessere/{z}/{x}/{y}", 14, "$base/caratteri/{fontstack}/{range}.pbf", "$base/simboli/ofm")
            ?: return null
        val radice = JSONObject(uno)
        radice.getJSONObject("sources").getJSONObject("openmaptiles").put("attribution", ATTRIBUZIONE)
        val livelli = radice.getJSONArray("layers")
        for (i in 0 until livelli.length()) {
            val layout = livelli.getJSONObject(i).optJSONObject("layout") ?: continue
            if (!layout.has("text-field")) continue
            val primo = layout.optJSONArray("text-font")?.opt(0) as? String
            layout.put("text-font", JSONArray().put(primo?.takeIf { it in PILE } ?: "Noto Sans Regular"))
        }
        radice.toString()
    }.getOrNull()
}
