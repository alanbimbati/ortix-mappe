package it.ortix.mappe.civici

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Non è una prova: prepara la misura dei pesi (tools/ortix/pesi.md). Legge gli ZIP ufficiali nella cartella
 * `velaAnncsu` e scrive in `velaAnncsuUscita` le righe che il telefono metterebbe nel suo archivio.
 */
class PesiTest {
    @Test fun `righe per la misura dei pesi`() {
        val da = System.getProperty("velaAnncsu"); val a = System.getProperty("velaAnncsuUscita")
        assumeTrue(da != null && a != null)
        for (r in Regioni.tutte) {
            val zip = File(da, "${r.codice}.zip").takeIf { it.isFile } ?: continue
            File(a!!, "${r.codice}.tsv").bufferedWriter().use { w ->
                var id = 0L
                val esito = Costruttore(object : Scrittore {
                    override fun strada(istat: String, nome: String, localita: String, civici: List<Civico>) {
                        id++
                        fun p(s: String) = s.replace('\t', ' ')
                        w.write("S\t$id\t$istat\t${p(nome)}\t${p(localita)}\t${Compatto.scrivi(civici).joinToString("") { "%02x".format(it) }}\n")
                        for (x in Testo.nome(nome).parole.toSet()) w.write("P\t${p(x)}\t$id\n")
                        for (k in civici.filter { it.haPosizione }.mapTo(HashSet()) { Griglia.casella(it.lat, it.lng) }) w.write("C\t$k\t$id\n")
                    }
                }).daZip(zip.inputStream())
                w.write("N\t${esito.civici}\t${esito.conPosizione}\t${zip.length()}\t${esito.scartate}\n")
            }
        }
    }
}
