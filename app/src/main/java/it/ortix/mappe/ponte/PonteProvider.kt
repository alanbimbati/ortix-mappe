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
        val scelta = c.getSharedPreferences("vela_settings", Context.MODE_PRIVATE).getString("offline_storage", StorageLocation.INTERNAL)
        return (if (scelta == StorageLocation.SD) StorageLocation.sdDir(c) else null) ?: c.filesDir
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val c = controllato()
        return when (uri.pathSegments) {
            listOf("stato") -> MatrixCursor(arrayOf("versione", "app", "caratteri", "simboli", "attribuzione")).apply {
                addRow(arrayOf<Any>(Ponte.VERSIONE, BuildConfig.VERSION_NAME, if (Ponte.haCaratteri(radice(c))) 1 else 0, 1, Ponte.ATTRIBUZIONE))
            }
            listOf("regioni") -> MatrixCursor(arrayOf("id", "nome", "sud", "ovest", "nord", "est", "zoom_min", "zoom_max", "mondo", "byte", "modificata")).apply {
                for (r in Ponte.regioni(File(radice(c), "basemap"))) {
                    addRow(arrayOf<Any>(r.id, r.nome, r.sud, r.ovest, r.nord, r.est, r.zoomMin, r.zoomMax, if (r.mondo) 1 else 0, r.file.length(), r.file.lastModified()))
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
            p.size == 2 && p[0] == "regioni" -> Ponte.archivio(radice(c), p[1])
            p.size == 3 && p[0] == "caratteri" -> Ponte.carattere(radice(c), p[1], p[2])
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
