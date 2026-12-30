package it.ortix.mappe.ponte

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import app.vela.BuildConfig
import app.vela.offline.StorageLocation
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

/**
 * Il ponte mappe: fa leggere a Ortix Moto le mappe già scaricate. Sola lettura, nessuna rete,
 * solo i chiamanti di [Ponte.AMMESSI]. Non dipende da `VelaApp`: può essere chiamato mentre
 * l'app si sta ancora avviando.
 */
class PonteProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun controllato(): Context {
        val c = context ?: throw SecurityException("ponte non pronto")
        val pm = c.packageManager
        // L'app stessa chiede per dire in «Mappe offline» che cosa vede Ortix Moto.
        if (Binder.getCallingUid() == Process.myUid()) return c
        val pacchetti = pm.getPackagesForUid(Binder.getCallingUid())?.toList().orEmpty()
        if (!Ponte.ammesso(pacchetti) { impronte(pm, it) }) throw SecurityException("chiamante non ammesso")
        return c
    }

    @Suppress("DEPRECATION")
    private fun impronte(pm: PackageManager, pacchetto: String): List<String> = runCatching {
        val firme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val s = pm.getPackageInfo(pacchetto, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!
            // Con la firma ruotata la storia finisce con il certificato attuale.
            if (s.hasMultipleSigners()) s.apkContentsSigners.toList() else listOf(s.signingCertificateHistory.last())
        } else {
            pm.getPackageInfo(pacchetto, PackageManager.GET_SIGNATURES).signatures!!.toList()
        }
        firme.map { f -> MessageDigest.getInstance("SHA-256").digest(f.toByteArray()).joinToString("") { "%02x".format(it) } }
    }.getOrDefault(emptyList())

    /** La cartella delle mappe scaricate, letta dalle impostazioni (memoria interna o scheda). */
    private fun radice(c: Context): File {
        // MULTI_PROCESS: la scelta la scrive l'altro processo, qui va riletta dal disco.
        @Suppress("DEPRECATION")
        val scelta = c.getSharedPreferences("vela_settings", Context.MODE_MULTI_PROCESS).getString("offline_storage", StorageLocation.INTERNAL)
        return (if (scelta == StorageLocation.SD) StorageLocation.sdDir(c) else null) ?: c.filesDir
    }

    /** Il database di MapLibre: aree salvate, zone guardate, caratteri. */
    private fun mapLibre(c: Context) = File(c.filesDir, "mbgl-offline.db")

    private fun salvati(c: Context) = File(c.cacheDir, "ponte/salvate")

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val c = controllato()
        return when (uri.pathSegments) {
            listOf("stato") -> MatrixCursor(arrayOf("versione", "app", "caratteri", "simboli", "attribuzione")).apply {
                addRow(arrayOf<Any>(Ponte.VERSIONE, BuildConfig.VERSION_NAME, if (Ponte.haCaratteri(radice(c)) || carattere(c, "Noto Sans Regular", "0-255.pbf") != null) 1 else 0, 1, Ponte.ATTRIBUZIONE))
            }
            listOf("regioni") -> MatrixCursor(arrayOf("id", "nome", "sud", "ovest", "nord", "est", "zoom_min", "zoom_max", "mondo", "byte", "modificata", "copertura")).apply {
                for (r in Ponte.regioni(File(radice(c), "basemap"))) {
                    addRow(arrayOf<Any>(r.id, r.nome, r.sud, r.ovest, r.nord, r.est, r.zoomMin, r.zoomMax, if (r.mondo) 1 else 0, r.file.length(), r.file.lastModified(), "regione"))
                }
                val zone = Salvate.zone(mapLibre(c))
                for (z in zone) {
                    val r = z.riquadro
                    addRow(arrayOf<Any>(z.id, z.nome, r.sud, r.ovest, r.nord, r.est, z.zoomMin, z.zoomMax, 0, z.byte, z.modificata, z.copertura))
                }
                // Le copie di zone che non ci sono più (area cancellata, cache svuotata) se ne vanno.
                val ci = zone.map { it.id }.toSet()
                salvati(c).listFiles()?.filter { it.name.substringBefore('@') !in ci }?.forEach { it.delete() }
            }
            listOf("strada") -> MatrixCursor(arrayOf("id", "sud", "ovest", "nord", "est", "byte", "modificata")).apply {
                for (s in Ponte.strade(File(c.filesDir, "roadfeatures"))) {
                    addRow(arrayOf<Any>(s.id, s.sud, s.ovest, s.nord, s.est, s.file.length(), s.file.lastModified()))
                }
            }
            else -> throw IllegalArgumentException("indirizzo sconosciuto")
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val c = controllato()
        if (mode != "r") throw FileNotFoundException("solo lettura")
        val p = uri.pathSegments
        val file = when {
            p.size == 2 && p[0] == "regioni" -> Ponte.archivio(radice(c), p[1]) ?: Salvate.archivio(mapLibre(c), p[1], salvati(c))
            p.size == 2 && p[0] == "strada" -> Ponte.strade(File(c.filesDir, "roadfeatures")).firstOrNull { it.id == p[1] }?.file
            p.size == 3 && p[0] == "caratteri" -> carattere(c, p[1], p[2])
            p.size == 2 && p[0] == "simboli" && p[1] in Ponte.SIMBOLI -> simbolo(c, p[1])
            p == listOf("stile") -> stile(c)
            else -> null
        } ?: throw FileNotFoundException("non c'è")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** Scrive [byte] in `cache/ponte/[nome]` e lo scambia in un colpo: chi sta leggendo il vecchio lo tiene. */
    @Synchronized
    private fun copia(c: Context, nome: String, byte: ByteArray): File {
        val cartella = File(c.cacheDir, "ponte").apply { mkdirs() }
        val file = File(cartella, nome)
        val nuovo = File(cartella, "$nome.nuovo")
        nuovo.writeBytes(byte)
        check(nuovo.renameTo(file)) { "scrittura non riuscita" }
        return file
    }

    private fun simbolo(c: Context, nome: String): File = copia(c, nome, c.assets.open("sprites/$nome").use { it.readBytes() })

    /** Il carattere di una regione scaricata, altrimenti quello che MapLibre ha in cache. */
    private fun carattere(c: Context, pila: String, intervallo: String): File? {
        Ponte.carattere(radice(c), pila, intervallo)?.let { return it }
        if (pila !in Ponte.PILE || !Ponte.INTERVALLO.matches(intervallo)) return null
        return Salvate.carattere(mapLibre(c), pila, intervallo)?.let { copia(c, "$pila-$intervallo", it) }
    }

    /** La copia salvata dello stile Liberty se si legge, altrimenti quella dell'APK. */
    private fun stile(c: Context): File? {
        val salvato = runCatching { File(c.filesDir, "style/liberty-roboto.json").readText() }.getOrNull()
        val json = salvato?.let(Ponte::stile)
            ?: Ponte.stile(c.assets.open("styles/liberty-roboto.json").bufferedReader().use { it.readText() })
        return json?.let { copia(c, "stile.json", it.toByteArray()) }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw SecurityException("sola lettura")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw SecurityException("sola lettura")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw SecurityException("sola lettura")
}
