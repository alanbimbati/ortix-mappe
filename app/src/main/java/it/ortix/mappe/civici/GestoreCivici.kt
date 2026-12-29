package it.ortix.mappe.civici

import android.content.Context
import android.net.Uri
import app.vela.core.VelaConfig
import app.vela.download.DownloadService
import app.vela.download.DownloadWork
import app.vela.offline.StorageLocation
import it.ortix.mappe.rete.Confine
import it.ortix.mappe.ui.testo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Scarica i civici di una regione dal sito ufficiale, li prepara sul telefono e li tiene aperti. */
object GestoreCivici {
    data class Pronta(val regione: Regione, val civici: Int, val conPosizione: Int, val byte: Long, val scaricata: String, val vecchia: Boolean)
    enum class Fase { SCARICO, PREPARO }
    /** [parte] da 0 a 1, o negativa quando non si può sapere. */
    data class Lavoro(val regione: Regione?, val fase: Fase, val parte: Float)
    data class Stato(val pronte: Map<String, Pronta> = emptyMap(), val lavoro: Lavoro? = null, val coda: List<Regione> = emptyList(), val errore: String? = null, val versione: Int = 0)

    private val _stato = MutableStateFlow(Stato())
    val stato: StateFlow<Stato> = _stato
    private val aperti = HashMap<String, ArchivioSqlite>()
    private val fermo = AtomicBoolean(false)

    private fun cartella(c: Context) = File(StorageLocation.root(c), CARTELLA)
    const val CARTELLA = "civici"

    /** Apre i file presenti: all'avvio, e dopo uno spostamento sulla scheda SD. */
    fun avvia(c: Context) {
        val app = c.applicationContext
        DownloadWork.scope.launch { withContext(Dispatchers.IO) { riapri(app) } }
    }

    @Synchronized private fun riapri(c: Context) {
        val dir = cartella(c)
        // Resti di una preparazione interrotta: non sono mai validi.
        dir.listFiles { f -> f.name.endsWith(".parziale") || f.name.endsWith(".parziale-journal") }?.forEach { it.delete() }
        val vecchi = aperti.values.toList(); aperti.clear()
        val pronte = LinkedHashMap<String, Pronta>()
        for (r in Regioni.tutte) {
            val a = ArchivioSqlite.apri(File(dir, "${r.codice}.db")) ?: continue
            aperti[r.codice] = a
            pronte[r.codice] = Pronta(r, a.nota("civici")?.toIntOrNull() ?: 0, a.nota("con_posizione")?.toIntOrNull() ?: 0, a.file.length(), a.nota("scaricata").orEmpty(), ArchivioSqlite.vecchio(a.nota("lettore")))
        }
        Civici.usa(aperti.values.toList())
        vecchi.forEach { runCatching { it.close() } }
        _stato.update { it.copy(pronte = pronte, versione = it.versione + 1) }
    }

    /** Mette [r] in coda: se ne scarica una per volta, il server è pubblico. */
    fun scarica(c: Context, r: Regione) {
        val s = _stato.value
        if (s.lavoro?.regione == r || r in s.coda) return
        if (s.lavoro != null) { _stato.update { it.copy(coda = it.coda + r) }; return }
        lavora(c.applicationContext, r) { dir -> daServer(dir, r) }
    }

    /** Un file ufficiale scaricato a mano: la regione si riconosce dai Comuni che contiene. */
    fun importa(c: Context, uri: Uri) {
        if (_stato.value.lavoro != null) return
        val app = c.applicationContext
        lavora(app, null) { dir ->
            val f = File(dir, "importato.zip.parziale")
            (app.contentResolver.openInputStream(uri) ?: error(testo("Il file non si apre.", "The file does not open."))).use { i -> f.outputStream().use { o -> copia(i, o, -1) } }
            f
        }
    }

    fun annulla() { _stato.update { it.copy(coda = emptyList()) }; fermo.set(true) }

    fun togli(c: Context, r: Regione) {
        val app = c.applicationContext
        DownloadWork.scope.launch {
            withContext(Dispatchers.IO) { File(cartella(app), "${r.codice}.db").delete(); riapri(app) }
        }
    }

    fun scordaErrore() = _stato.update { it.copy(errore = null) }

    private fun lavora(app: Context, r: Regione?, prendi: (File) -> File) {
        fermo.set(false)
        _stato.update { it.copy(lavoro = Lavoro(r, Fase.SCARICO, -1f), errore = null) }
        val etichetta = testo("civici", "house numbers") + (r?.let { " · ${it.nome}" } ?: "")
        DownloadWork.scope.launch {
            DownloadService.begin(app, etichetta)
            val errore = try {
                withContext(Dispatchers.IO) { prepara(app, r, prendi) }
                null
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (fermo.get()) null else spiega(e)
            } finally {
                DownloadService.end(app, etichetta)
            }
            val dopo = _stato.value.coda.firstOrNull()
            _stato.update { it.copy(lavoro = null, errore = errore, coda = it.coda.drop(1)) }
            if (dopo != null) lavora(app, dopo) { dir -> daServer(dir, dopo) }
        }
    }

    private fun prepara(app: Context, r: Regione?, prendi: (File) -> File) {
        val dir = cartella(app).apply { mkdirs() }
        val serve = ((r?.let { it.scaricaMb + it.occupaMb * 2 } ?: 200) + 50) * 1_000_000L
        if (dir.usableSpace < serve) error(testo("Servono circa ${serve / 1_000_000} MB liberi.", "About ${serve / 1_000_000} MB of free space are needed."))
        val zip = prendi(dir)
        val nuovo = File(dir, "${r?.codice ?: "importato"}.db.parziale")
        try {
            val righe = (r?.civici ?: 0).takeIf { it > 0 }
            _stato.update { it.copy(lavoro = Lavoro(r, Fase.PREPARO, if (righe == null) -1f else 0f)) }
            val oggi = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())
            ArchivioSqlite.crea(nuovo, mapOf("scaricata" to oggi, "fonte" to "ANNCSU, Agenzia delle Entrate e Istat, CC BY 4.0")) { dove ->
                zip.inputStream().buffered(1 shl 16).use { i ->
                    Costruttore(dove, avanza = { n -> if (righe != null) _stato.update { it.copy(lavoro = Lavoro(r, Fase.PREPARO, (n.toFloat() / righe).coerceIn(0f, 1f))) } }, fermo = fermo::get).daZip(i)
                }
            }
            val vera = ArchivioSqlite.apri(nuovo)?.use { Regioni.delFile(it.comuni()) }
                ?: throw FileNonValido("regione non riconosciuta")
            if (r != null && vera != r) throw FileNonValido("il file è di un'altra regione: ${vera.nome}")
            val finale = File(dir, "${vera.codice}.db")
            // Il vecchio resta finché il nuovo non è al suo posto.
            val vecchio = File(dir, "${vera.codice}.db.vecchio.parziale")
            if (finale.exists()) finale.renameTo(vecchio)
            if (!nuovo.renameTo(finale)) { vecchio.renameTo(finale); error("rename") }
            vecchio.delete()
            riapri(app)
        } finally {
            zip.delete(); nuovo.delete()
        }
    }

    private val http by lazy {
        OkHttpClient.Builder().dns(Confine).callTimeout(0, TimeUnit.MILLISECONDS).connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    }

    private fun daServer(dir: File, r: Regione): File {
        val f = File(dir, "${r.codice}.zip.parziale")
        http.newCall(Request.Builder().url(r.indirizzo).header("User-Agent", VelaConfig.VELA_UA).build()).execute().use { x ->
            if (!x.isSuccessful) error(testo("Il sito dell'archivio nazionale ha risposto ${x.code}. Riprova più tardi.", "The national archive's site answered ${x.code}. Try again later."))
            val b = checkNotNull(x.body); val lungo = b.contentLength()
            val letti = b.byteStream().use { i -> f.outputStream().use { o -> copia(i, o, lungo.takeIf { it > 0 } ?: (r.scaricaMb * 1_000_000L)) { p -> _stato.update { it.copy(lavoro = Lavoro(r, Fase.SCARICO, p)) } } } }
            // Il server a volte chiude prima della fine senza dirlo.
            if (lungo > 0 && letti != lungo) { f.delete(); error(testo("Il file è arrivato a metà. Riprova.", "The file arrived cut short. Try again.")) }
        }
        return f
    }

    private fun copia(i: InputStream, o: java.io.OutputStream, totale: Long, avanza: (Float) -> Unit = {}): Long {
        val buf = ByteArray(1 shl 16); var n = 0L; var detto = 0L
        while (true) {
            if (fermo.get()) error("fermato")
            val k = i.read(buf); if (k < 0) return n
            o.write(buf, 0, k); n += k
            if (n > MASSIMO) throw FileNonValido("file troppo grande")
            if (totale > 0 && n - detto > 300_000) { detto = n; avanza((n.toFloat() / totale).coerceIn(0f, 1f)) }
        }
    }

    /** Dieci volte la regione più pesante: oltre non è l'archivio. */
    private const val MASSIMO = 400_000_000L

    private fun spiega(e: Throwable): String = when (e) {
        is FileNonValido, is java.util.zip.ZipException, is java.io.EOFException -> testo("Quel file non è un archivio dei civici valido (${e.message}).", "That file is not a valid house number archive (${e.message}).")
        is java.net.UnknownHostException, is java.net.ConnectException -> testo("Non c'è connessione, o il sito dell'archivio nazionale non risponde.", "No connection, or the national archive's site does not answer.")
        is java.net.SocketTimeoutException, is java.net.SocketException -> testo("La connessione si è interrotta. Riprova.", "The connection dropped. Try again.")
        else -> e.message ?: e.javaClass.simpleName
    }
}
