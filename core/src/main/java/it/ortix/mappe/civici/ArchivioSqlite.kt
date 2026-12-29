package it.ortix.mappe.civici

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File

/** I civici di una regione in un file SQLite, costruito sul telefono dal file ufficiale. */
class ArchivioSqlite private constructor(private val db: SQLiteDatabase, val file: File) : Archivio, AutoCloseable {
    private val comuni: Set<String> by lazy { coperture.keys }
    private val coperture: Map<String, Double> by lazy {
        leggi("SELECT istat,civici,con_posizione FROM comune", null) { it.getString(0) to it.getInt(2).toDouble() / it.getInt(1).coerceAtLeast(1) }.toMap()
    }
    override fun comuni() = comuni
    override fun copertura(istat: String) = coperture[istat] ?: 0.0

    private fun <T> leggi(sql: String, a: Array<String>?, f: (Cursor) -> T): List<T> =
        db.rawQuery(sql, a).use { c -> ArrayList<T>(c.count).apply { while (c.moveToNext()) add(f(c)) } }

    private fun via(c: Cursor) = Strada.di(c.getLong(0), c.getString(1), c.getString(2), c.getString(3))

    override fun stradeDelComune(istat: String) = leggi("SELECT id,istat,nome,localita FROM strada WHERE istat=?", arrayOf(istat), ::via)

    override fun stradeConParola(parola: String, inizio: Boolean, limite: Int): List<Strada> {
        // Il confine alto è il primo testo che non comincia così: usa l'indice, a differenza di LIKE.
        val dove = if (inizio) "p.p>=? AND p.p<?" else "p.p=?"
        val a = if (inizio) arrayOf(parola, parola + "\uFFFF") else arrayOf(parola)
        return leggi("SELECT DISTINCT s.id,s.istat,s.nome,s.localita FROM parola p JOIN strada s ON s.id=p.s WHERE $dove LIMIT $limite", a, ::via)
    }

    override fun civici(strada: Long): List<Civico> =
        leggi("SELECT civici FROM strada WHERE id=$strada", null) { Compatto.leggi(it.getBlob(0)) }.firstOrNull().orEmpty()

    override fun stradeNelRiquadro(sud: Double, ovest: Double, nord: Double, est: Double): List<Strada> {
        val k = Griglia.caselle(sud, ovest, nord, est)
        if (k.size > MAX_CASELLE) return emptyList()
        return leggi("SELECT id,istat,nome,localita FROM strada WHERE id IN (SELECT s FROM cella WHERE k IN (${k.joinToString(",")}))", null, ::via)
    }

    fun nota(chiave: String): String? = leggi("SELECT v FROM nota WHERE k=?", arrayOf(chiave)) { it.getString(0) }.firstOrNull()

    override fun close() = db.close()

    companion object {
        /** Cambia quando cambia la struttura: un file con un altro numero si ricostruisce dal file ufficiale. */
        const val FORMATO = 1
        private const val MAX_CASELLE = 60

        /**
         * La versione di chi legge il file ufficiale. Sale quando dallo stesso file si leggono più civici o meglio:
         * un archivio preparato da una versione precedente si apre ancora, e l'app propone di aggiornarlo.
         * 2: legge anche la numerazione metrica.
         */
        const val LETTORE = 2
        fun vecchio(lettore: String?): Boolean = (lettore?.toIntOrNull() ?: 1) < LETTORE

        fun apri(f: File): ArchivioSqlite? {
            if (!f.isFile) return null
            val db = runCatching { SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY) }.getOrNull() ?: return null
            val a = ArchivioSqlite(db, f)
            val buono = runCatching { a.nota("formato") == FORMATO.toString() && a.comuni().isNotEmpty() }.getOrDefault(false)
            return if (buono) a else { db.close(); null }
        }

        /** Crea [f] e lascia che [riempi] scriva le vie. Il file è valido solo se si arriva in fondo. */
        fun crea(f: File, note: Map<String, String>, riempi: (Scrittore) -> Costruttore.Riepilogo): Costruttore.Riepilogo {
            f.delete()
            val db = SQLiteDatabase.openOrCreateDatabase(f, null)
            try {
                db.rawQuery("PRAGMA journal_mode=OFF", null).use { it.moveToFirst() }
                db.execSQL("PRAGMA synchronous=OFF")
                db.execSQL("CREATE TABLE nota(k TEXT PRIMARY KEY, v TEXT) WITHOUT ROWID")
                db.execSQL("CREATE TABLE comune(istat TEXT PRIMARY KEY, civici INTEGER NOT NULL, con_posizione INTEGER NOT NULL) WITHOUT ROWID")
                db.execSQL("CREATE TABLE strada(id INTEGER PRIMARY KEY, istat TEXT NOT NULL, nome TEXT NOT NULL, localita TEXT NOT NULL, civici BLOB NOT NULL)")
                db.execSQL("CREATE TABLE parola(p TEXT, s INTEGER, PRIMARY KEY(p,s)) WITHOUT ROWID")
                db.execSQL("CREATE TABLE cella(k INTEGER, s INTEGER, PRIMARY KEY(k,s)) WITHOUT ROWID")
                db.beginTransaction()
                val strada = db.compileStatement("INSERT INTO strada VALUES(?,?,?,?,?)")
                val parola = db.compileStatement("INSERT OR IGNORE INTO parola VALUES(?,?)")
                val cella = db.compileStatement("INSERT OR IGNORE INTO cella VALUES(?,?)")
                val conti = HashMap<String, IntArray>()
                var id = 0L
                val r = riempi(object : Scrittore {
                    override fun strada(istat: String, nome: String, localita: String, civici: List<Civico>) {
                        id++
                        conti.getOrPut(istat) { IntArray(2) }.let { it[0] += civici.size; it[1] += civici.count { c -> c.haPosizione } }
                        strada.bindLong(1, id); strada.bindString(2, istat); strada.bindString(3, nome); strada.bindString(4, localita)
                        strada.bindBlob(5, Compatto.scrivi(civici)); strada.executeInsert()
                        for (p in Testo.nome(nome).parole.toSet()) { parola.bindString(1, p); parola.bindLong(2, id); parola.executeInsert() }
                        for (k in civici.filter { it.haPosizione }.mapTo(HashSet()) { Griglia.casella(it.lat, it.lng) }) { cella.bindLong(1, k); cella.bindLong(2, id); cella.executeInsert() }
                    }
                })
                for ((istat, n) in conti) db.execSQL("INSERT INTO comune VALUES(?,?,?)", arrayOf<Any>(istat, n[0], n[1]))
                db.execSQL("CREATE INDEX strada_comune ON strada(istat)")
                for ((k, v) in note + mapOf("formato" to "$FORMATO", "lettore" to "$LETTORE", "civici" to "${r.civici}", "con_posizione" to "${r.conPosizione}"))
                    db.insertOrThrow("nota", null, ContentValues().apply { put("k", k); put("v", v) })
                db.setTransactionSuccessful(); db.endTransaction(); db.close()
                return r
            } catch (t: Throwable) {
                runCatching { if (db.inTransaction()) db.endTransaction(); db.close() }; f.delete(); throw t
            }
        }
    }
}
