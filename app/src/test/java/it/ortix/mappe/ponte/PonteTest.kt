package it.ortix.mappe.ponte

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class PonteTest {
    @get:Rule val cartella = TemporaryFolder()

    private val moto = "1518d6a770bd4414783054aa29794559351c022815922c09e27cd012bb680bb7"
    private val altra = "0".repeat(64)

    @Test fun passaSoloOrtixMotoConLaSuaFirma() {
        fun prova(pacchetti: List<String>, vararg firme: String) = Ponte.ammesso(pacchetti) { firme.toList() }
        assertTrue(prova(listOf("com.velocitrack.app"), moto))
        assertFalse(prova(listOf("com.velocitrack.app"), altra))
        assertFalse(prova(listOf("com.velocitrack.app"), moto, altra))
        assertFalse(prova(listOf("com.velocitrack.app")))
        assertFalse(prova(listOf("com.example.altra"), moto))
        assertFalse(prova(emptyList(), moto))
    }

    /** Un archivio inventato: testata PMTiles v3 sopra la Delaware e [dati] byte di tessere. */
    private fun archivio(nome: String, dati: Int = 1000, dichiarati: Int = dati): File {
        val b = ByteArray(127 + dati) { (it * 31).toByte() }
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("PMTiles".toByteArray()); put(3)
            position(56); putLong(127); putLong(dichiarati.toLong())
            position(97); put(2); put(2); put(1); put(0); put(14)
            putInt(-757900000); putInt(384500000); putInt(-750400000); putInt(398400000)
        }
        return File(cartella.root, "basemap").apply { mkdirs() }.let { File(it, nome).apply { writeBytes(b) } }
    }

    @Test fun elencaSoloGliArchiviCompleti() {
        archivio("delaware.pmtiles")
        archivio("delaware@1.pmtiles", dati = 2000)
        archivio("kentucky.pmtiles", dati = 100, dichiarati = 5000)
        archivio("world.pmtiles")
        archivio("davis.pmtiles.tmp")
        archivio("Nome Strano.pmtiles")
        File(cartella.root, "basemap/rotto.pmtiles").writeText("niente")
        val r = Ponte.regioni(File(cartella.root, "basemap"))
        assertEquals(listOf("delaware", "world"), r.map { it.id })
        assertEquals("delaware@1.pmtiles", r[0].file.name)
        assertEquals(38.45, r[0].sud, 1e-6); assertEquals(-75.79, r[0].ovest, 1e-6)
        assertEquals(39.84, r[0].nord, 1e-6); assertEquals(-75.04, r[0].est, 1e-6)
        assertEquals(0, r[0].zoomMin); assertEquals(14, r[0].zoomMax)
        assertTrue(r[1].mondo); assertEquals("Mondo", r[1].nome)
        assertEquals("Italia, Nord-Est", Ponte.nome("italy-nord-est"))
        assertTrue(Ponte.regioni(File(cartella.root, "non-esiste")).isEmpty())
    }

    @Test fun regioneMancanteONomiFuoriElenco() {
        archivio("delaware.pmtiles")
        assertNotNull(Ponte.archivio(cartella.root, "delaware"))
        for (id in listOf("kentucky", "..", "../delaware", "delaware.pmtiles", "")) assertNull(id, Ponte.archivio(cartella.root, id))
        val g = File(cartella.root, "glyphs/Noto Sans Regular").apply { mkdirs() }
        File(g, "0-255.pbf").writeText("g")
        assertTrue(Ponte.haCaratteri(cartella.root))
        assertNotNull(Ponte.carattere(cartella.root, "Noto Sans Regular", "0-255.pbf"))
        assertNull(Ponte.carattere(cartella.root, "Noto Sans Regular", "256-511.pbf"))
        assertNull(Ponte.carattere(cartella.root, "..", "0-255.pbf"))
        assertNull(Ponte.carattere(cartella.root, "Noto Sans Regular", "../0-255.pbf"))
    }

    @Test fun lettureConcorrentiDannoGliStessiByte() {
        val atteso = archivio("delaware.pmtiles", dati = 200_000).readBytes()
        val pool = Executors.newFixedThreadPool(8)
        try {
            val letture = pool.invokeAll(List(64) { Callable { Ponte.archivio(cartella.root, "delaware")!!.readBytes() } })
            for (l in letture) assertArrayEquals(atteso, l.get())
        } finally {
            pool.shutdown()
        }
    }

    @Test fun stileDellApk() {
        val asset = File("src/main/assets/styles/liberty-roboto.json").readText()
        val s = Ponte.stile(asset)!!
        val radice = JSONObject(s)
        assertEquals(listOf("openmaptiles"), radice.getJSONObject("sources").keys().asSequence().toList())
        assertFalse(s, Regex("https?://(?!www\\.openstreetmap|openmaptiles|openfreemap)").containsMatchIn(s))
        val livelli = radice.getJSONArray("layers")
        var scritte = 0
        for (i in 0 until livelli.length()) {
            val layout = livelli.getJSONObject(i).optJSONObject("layout") ?: continue
            if (!layout.has("text-field")) continue
            scritte++
            val f = layout.getJSONArray("text-font")
            assertEquals(1, f.length())
            assertTrue(f.getString(0) in listOf("Noto Sans Regular", "Noto Sans Italic", "Noto Sans Bold"))
        }
        assertTrue(scritte > 0)
        assertNull(Ponte.stile("non è json"))
    }

    @Test fun elencaIFileDellaStradaConIlLoroRettangolo() {
        val d = cartella.newFolder("roadfeatures")
        val gzip = byteArrayOf(0x1f, 0x8b.toByte(), 8, 0)
        java.io.File(d, "us-california-norcal.bin").writeBytes(gzip)
        java.io.File(d, "us-california-norcal.box").writeText("38.3,-122.0,38.9,-121.2")
        java.io.File(d, "delaware.bin").writeBytes(gzip)
        java.io.File(d, "non-gzip.bin").writeText("testo")
        java.io.File(d, "Nome Strano.bin").writeBytes(gzip)
        java.io.File(d, "delaware.updated").writeText("x")
        val s = Ponte.strade(d)
        org.junit.Assert.assertEquals(listOf("delaware", "us-california-norcal"), s.map { it.id })
        org.junit.Assert.assertEquals(0.0, s[0].sud, 0.0)
        org.junit.Assert.assertEquals(-122.0, s[1].ovest, 0.0)
        org.junit.Assert.assertEquals(38.9, s[1].nord, 0.0)
        org.junit.Assert.assertTrue(Ponte.strade(java.io.File(d, "manca")).isEmpty())
    }
}
