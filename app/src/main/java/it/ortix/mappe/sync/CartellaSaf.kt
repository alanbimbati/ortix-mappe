package it.ortix.mappe.sync

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

// Da Ortix Tastiera.
/**
 * La cartella scelta dall'utente, attraverso il selettore di Android: nessun permesso sui file.
 * Vale per un giro: ricorda i codici dei documenti che ha già visto.
 */
class CartellaSaf(private val resolver: ContentResolver, private val albero: Uri) : Cartella {
    private val radice: String = DocumentsContract.getTreeDocumentId(albero)

    private class Figlio(val id: String, val nome: String, val sottocartella: Boolean)

    private fun uri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(albero, id)

    private fun figli(id: String): List<Figlio> = protetto {
        val r = ArrayList<Figlio>()
        val colonne = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(albero, id), colonne, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                r += Figlio(c.getString(0), c.getString(1) ?: continue, c.getString(2) == Document.MIME_TYPE_DIR)
            }
        } ?: throw CartellaNonDisponibile("la cartella non risponde")
        r
    }

    /** Una cartella tolta può rispondere «vuota»: prima di crederci si guarda se c'è. */
    private fun controllaRadice() = protetto {
        val c = resolver.query(uri(radice), arrayOf(Document.COLUMN_MIME_TYPE), null, null, null)
        if (c == null || !c.use { it.moveToFirst() && it.getString(0) == Document.MIME_TYPE_DIR }) {
            throw CartellaNonDisponibile("la cartella non c'è più")
        }
    }

    private fun <T> protetto(f: () -> T): T = try {
        f()
    } catch (e: CartellaNonDisponibile) {
        throw e
    } catch (e: Exception) { // SecurityException, IllegalArgumentException, IOException, errori del fornitore
        throw CartellaNonDisponibile(e.javaClass.simpleName, e)
    }

    private fun trova(nome: String): Figlio? = figli(radice).firstOrNull { it.nome == nome && !it.sottocartella }

    override fun elenca(): List<String> {
        controllaRadice()
        return figli(radice).filter { !it.sottocartella }.map { it.nome }
    }

    override fun segnale(): Segnale = SegnaleSyncthing.cerca(resolver, albero)

    override fun leggi(nome: String): String? = trova(nome)?.let { leggi(uri(it.id)) }

    private fun leggi(u: Uri): String? = protetto {
        val byte = try {
            resolver.openInputStream(u)?.use { flusso ->
                val o = java.io.ByteArrayOutputStream()
                val b = ByteArray(16 * 1024)
                while (o.size() <= Formato.MASSIMO) {
                    val n = flusso.read(b)
                    if (n < 0) break
                    o.write(b, 0, n)
                }
                o.toByteArray()
            }
        } catch (e: FileNotFoundException) {
            // Syncthing l'ha appena sostituito o tolto: al prossimo giro.
            throw CartellaNonDisponibile("file in movimento", e)
        } ?: throw CartellaNonDisponibile("file non leggibile")
        try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(byte)).toString()
        } catch (e: CharacterCodingException) {
            "" // non è testo: il formato lo dirà rotto
        }
    }

    /**
     * File provvisorio, rilettura, poi il cambio di nome. Il nome provvisorio è di quelli che Syncthing
     * ignora: un file a metà non parte verso gli altri dispositivi. Android non sostituisce in un passo
     * solo: fra togliere il vecchio e rinominare c'è un istante senza file, da cui si rinasce al giro dopo.
     */
    override fun scrivi(nome: String, testo: String) {
        val dove = radice
        val provvisorio = PRIMA + nome + DOPO
        val gia = figli(dove)
        gia.filter { it.nome.startsWith(PRIMA + nome) }.forEach { cancella(it) }

        val nuovo = crea(dove, "application/octet-stream", provvisorio)
        try {
            riempi(nuovo, testo)
            gia.filter { it.nome == nome && !it.sottocartella }.forEach { cancella(it) }
        } catch (e: CartellaNonDisponibile) {
            runCatching { DocumentsContract.deleteDocument(resolver, nuovo) }
            throw e
        }
        val rinominato = runCatching { DocumentsContract.renameDocument(resolver, nuovo, nome) }
        if (rinominato.isSuccess && figli(dove).any { it.nome == nome }) return
        // Un fornitore che non sa rinominare: si scrive col nome vero e si rilegge.
        riempi(crea(dove, if (nome.endsWith(".json")) "application/json" else "application/octet-stream", nome), testo)
        runCatching { DocumentsContract.deleteDocument(resolver, nuovo) }
    }

    private fun crea(dove: String, genere: String, nome: String): Uri = protetto {
        DocumentsContract.createDocument(resolver, uri(dove), genere, nome) ?: throw IOException("non creato")
    }

    private fun riempi(u: Uri, testo: String) = protetto {
        (resolver.openFileDescriptor(u, "wt") ?: throw IOException("non scrivibile")).use { d ->
            java.io.FileOutputStream(d.fileDescriptor).use { o ->
                o.write(testo.toByteArray(Charsets.UTF_8))
                o.flush()
                runCatching { d.fileDescriptor.sync() }
            }
        }
        if (leggi(u) != testo) throw IOException("riletto diverso")
    }

    override fun cancella(nome: String) { trova(nome)?.let(::cancella) }

    private fun cancella(f: Figlio) = protetto {
        if (!DocumentsContract.deleteDocument(resolver, uri(f.id))) throw IOException("non cancellato")
    }

    private companion object {
        const val PRIMA = ".syncthing.ortix-"
        const val DOPO = ".tmp"
    }
}
