package it.ortix.mappe.civici

import app.vela.core.model.LatLng
import app.vela.core.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Modi di scrivere lo stesso indirizzo, con i risultati in rete di altri Comuni accanto. Dati inventati. */
class ScrittureTest {
    private val zip = ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z ->
            z.putNextEntry(ZipEntry("INDIR_PROVA.csv"))
            z.write(
                listOf(
                    "CODICE_COMUNE;CODICE_ISTAT;PROGRESSIVO_NAZIONALE;CODICE_COMUNALE;ODONIMO;LOCALITA';DIZIONE_LINGUA1;DIZIONE_LINGUA2;PROGRESSIVO_ACCESSO;CODICE_COMUNALE_ACCESSO;CIVICO;ESPONENTE;SPECIFICITA;METRICO;PROGRESSIVO_SNC;COORD_X_COMUNE;COORD_Y_COMUNE;QUOTA;METODO",
                    "X;054039;1;;VIA ANTONIO ESEMPIO;;;;1;;;B;;53;;12.3900;43.1100;;1",
                    "X;054039;1;;VIA ANTONIO ESEMPIO;;;;2;;;;;70;;12.3901;43.1101;;1",
                ).joinToString("\n").toByteArray(),
            )
            z.closeEntry()
        }
    }.toByteArray()
    private val archivio = ArchivioInMemoria().also { Costruttore(it).daZip(ByteArrayInputStream(zip)) }

    private val lontano = LatLng(45.44, 12.33)
    private fun rete(comune: String, p: LatLng) = Place(id = "addr:$comune", name = "Via Antonio Esempio 53", location = p, category = "Address", address = "Via Antonio Esempio 53, $comune")
    private val online = listOf(rete("Bologna", LatLng(44.49, 11.34)), rete("Genova", LatLng(44.41, 8.94)))

    private fun cerca(q: String): List<Place> {
        Civici.usa(listOf(archivio))
        return Civici.rifinisci(q, online + Civici.cerca(q, lontano, 3).map { Civici.luogo(it, lontano) })
    }

    private fun primoQui(q: String, preciso: Boolean) {
        val primo = cerca(q).first()
        assertTrue("$q: ${primo.address}; letture ${Indirizzo.leggi(q)}", primo.id.startsWith("civico:054039:") && primo.name.endsWith("53/B"))
        if (preciso) assertNull("$q: ${primo.avviso}", primo.avviso) else assertNotNull(q, primo.avviso)
    }

    @Test fun conEsponente() {
        for (q in listOf(
            "Perugia via Antonio Esempio 53b", "via Esempio 53 B Perugia", "via Esempio 53 B, Perugia", "via Esempio 53/b Perugia", "via Esempio, 53b - Perugia",
            "via Esempio 53B, 06121 Perugia (PG)", "Perugia, via Esempio 53/B", "via Esempio 53 b Perugia PG", "via Esempio perugia 53b",
        )) primoQui(q, preciso = true)
    }

    @Test fun senzaEsponenteNelComuneChiesto() {
        for (q in listOf(
            "via Esempio 53 Perugia", "Perugia via Esempio 53", "Perugia, via Esempio 53", "via Esempio 53, Perugia", "via Antonio Esempio, 53, Perugia (PG)",
            "via Esempio 53, 06121 Perugia PG", "via Esempio 53 Perugia provincia di Perugia", "via Esempio 53, Perugia, Italia",
        )) primoQui(q, preciso = false)
    }

    @Test fun gliAltriComuniLoDicono() {
        val dopo = cerca("via Esempio 53 Perugia").filterNot { Civici.nostro(it) }
        assertEquals(2, dopo.size)
        for (p in dopo) assertEquals("È in un altro Comune, non a Perugia.", p.avviso)
    }

    @Test fun senzaComuneRestanoEsattiGliAltri() {
        val primo = cerca("via Esempio 53").first()
        assertNull(primo.avviso)
        assertEquals("addr:Bologna", primo.id)
    }

    @Test fun regioneNonScaricata() {
        Civici.usa(emptyList())
        val r = Civici.rifinisci("via Esempio 53 Perugia", online)
        assertEquals("Umbria", Civici.daScaricare.value?.nome)
        assertNotNull(r.first().avviso)
        cerca("via Esempio 53 Perugia")
        assertNull(Civici.daScaricare.value)
    }

    @Test fun archivioDiUnaVersionePrecedente() {
        assertTrue(ArchivioSqlite.vecchio(null))
        assertTrue(ArchivioSqlite.vecchio("1"))
        assertTrue(!ArchivioSqlite.vecchio(ArchivioSqlite.LETTORE.toString()))
    }
}
