package it.ortix.mappe.ponte

import app.vela.offline.PmtilesReader
import java.io.File
import java.util.zip.Deflater
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SalvateTest {
    @get:Rule val cartella = TemporaryFolder()

    /** La tessera di [z] che contiene un punto inventato. */
    private fun posto(z: Int, lat: Double = 38.55, lon: Double = -121.74) =
        PmtilesReader.tileOf(lat, lon, z).let { Salvate.Posto(z, it.first, it.second) }

    private fun contenuto(p: Salvate.Posto) = "tessera ${p.z}/${p.x}/${p.y}".toByteArray()

    @Test fun archivioLettoDalLettoreDellApp() {
        val posti = listOf(posto(14), posto(12), posto(10), posto(14, 38.56, -121.70))
        val file = File(cartella.root, "a.pmtiles")
        assertTrue(Salvate.scrivi(file, posti, ::contenuto))
        val testa = PmtilesReader.header(file)!!
        assertEquals(10, testa.minZoom)
        assertEquals(14, testa.maxZoom)
        val (sud, ovest, nord, est) = testa.bounds!!.toList()
        assertTrue(sud < 38.55 && nord > 38.56 && ovest < -121.74 && est > -121.70)
        for (p in posti) assertArrayEquals(contenuto(p), PmtilesReader.tileBytes(file, p.z, p.x, p.y))
        assertNull(PmtilesReader.tileBytes(file, 14, 0, 0))
        assertEquals(listOf("a.pmtiles"), cartella.root.list()!!.toList())
        // Il ponte lo tratta come una regione completa.
        val basemap = cartella.newFolder("basemap")
        file.copyTo(File(basemap, "area-1.pmtiles"))
        assertEquals(listOf("area-1"), Ponte.regioni(basemap).map { it.id })
    }

    @Test fun nienteTessereNienteFile() {
        val file = File(cartella.root, "b.pmtiles")
        assertFalse(Salvate.scrivi(file, listOf(posto(14))) { null })
        assertEquals(emptyList<String>(), cartella.root.list()!!.toList())
    }

    @Test fun datiCompressiDiMapLibre() {
        val vero = "strade inventate ".repeat(50).toByteArray()
        val zlib = Deflater().run {
            setInput(vero); finish()
            val b = ByteArray(1024); val n = deflate(b); end(); b.copyOf(n)
        }
        assertArrayEquals(vero, Salvate.apri(zlib, true))
        assertArrayEquals(vero, Salvate.apri(vero, false))
    }

    @Test fun riquadroDiUnaTessera() {
        val r = Salvate.riquadro(listOf(posto(14)))!!
        assertTrue(38.55 in r.sud..r.nord && -121.74 in r.ovest..r.est)
        assertNull(Salvate.riquadro(emptyList()))
    }
}
