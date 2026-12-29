package it.ortix.mappe.civici

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Dati inventati, nel formato del file nazionale. Perugia 054039, Bologna 037006, Genova 010025. */
class CiviciTest {
    private val testa = "CODICE_COMUNE;CODICE_ISTAT;PROGRESSIVO_NAZIONALE;CODICE_COMUNALE;ODONIMO;LOCALITA';DIZIONE_LINGUA1;DIZIONE_LINGUA2;PROGRESSIVO_ACCESSO;CODICE_COMUNALE_ACCESSO;CIVICO;ESPONENTE;SPECIFICITA;METRICO;PROGRESSIVO_SNC;COORD_X_COMUNE;COORD_Y_COMUNE;QUOTA;METODO"
    private fun riga(istat: String, sid: Int, via: String, n: String, esp: String = "", x: String = "", y: String = "", loc: String = "", spec: String = "", met: String = "1") =
        "X;$istat;$sid;;$via;$loc;;;1;;$n;$esp;$spec;;;$x;$y;;$met"

    private val pg = listOf(
        riga("054039", 1, "VIA ROMA", "10", x = "12.3900", y = "43.1100"),
        riga("054039", 1, "VIA ROMA", "12", x = "12.3901", y = "43.1101"),
        riga("054039", 1, "VIA ROMA", "12", "A", "12.3902", "43.1102"),
        riga("054039", 1, "VIA ROMA", "12", "BIS", "12.3903", "43.1103"),
        riga("054039", 1, "VIA ROMA", "14"),
        riga("054039", 1, "VIA ROMA", "15", x = "12.3905", y = "43.1105"),
        riga("054039", 2, "VIA ROMA", "12", x = "12.4500", y = "43.1500", loc = "PONTE FELCINO"),
        riga("054039", 3, "VIA GIUSEPPE GARIBALDI", "3", x = "12.3910", y = "43.1110"),
        riga("054039", 4, "PIAZZA QUATTRO NOVEMBRE", "1", x = "12.3890", y = "43.1120"),
        riga("054039", 5, "VIA SAN FRANCESCO D'ASSISI", "7", x = "12.3880", y = "43.1130"),
        riga("054039", 6, "VIALE GIOVANNI XXIII", "5", x = "12.3870", y = "43.1140"),
        riga("054039", 7, "STRADA STATALE 75", "9", x = "12.3860", y = "43.1150"),
        riga("054039", 8, "VIA DEL SENZA PUNTI", "1"),
        riga("054039", 9, "VIA FUORI", "1", x = "9.0000", y = "45.0000"),
    ) + (1..6).map { riga("054039", 10, "VIA GENERICA", "$it", x = "12.3999", y = "43.1199") }
    private val altri = listOf(
        riga("037006", 1, "VIA ROMA", "12", x = "11.3400", y = "44.4900"),
        riga("010025", 1, "VIA XX SETTEMBRE", "8", x = "8.9400", y = "44.4070", spec = "NERO"),
        riga("010025", 1, "VIA XX SETTEMBRE", "8", x = "8.9450", y = "44.4075", spec = "ROSSO"),
    )

    private fun zip(righe: List<String>, testa: String = this.testa): ByteArray = ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> z.putNextEntry(ZipEntry("INDIR_PROVA.csv")); z.write((listOf(testa) + righe).joinToString("\n").toByteArray()); z.closeEntry() }
    }.toByteArray()

    private val archivio = ArchivioInMemoria().also { Costruttore(it).daZip(ByteArrayInputStream(zip(pg + altri))) }
    private val ricerca = Ricerca { listOf(archivio) }
    private fun cerca(q: String) = ricerca.cerca(q, 43.11, 12.39)
    private fun primo(q: String) = cerca(q).firstOrNull() ?: error("«$q»: niente. Letture: ${Indirizzo.leggi(q)}")
    private fun esatto(q: String, etichetta: String) { val e = primo(q); assertEquals(q, etichetta, e.etichetta); assertEquals(q, Esattezza.ESATTO, e.esattezza); assertFalse(e.approssimato) }

    @Test fun numeroEsatto() {
        for (q in listOf("via Roma 12", "Via Roma, 12", "via roma n. 12", "via roma n° 12", "V. Roma 12", "12 via Roma", "via Roma 12, Perugia", "via Roma 12 Perugia",
            "Perugia, via Roma 12", "via Roma 12, 06121 Perugia (PG), Italia", "via roma perugia 12")) esatto(q, "Via Roma 12")
    }

    @Test fun esponenti() {
        for (q in listOf("via Roma 12/A", "via Roma 12a", "via roma 12 A", "via roma 12-a", "via Roma 12 / a, Perugia")) esatto(q, "Via Roma 12/A")
        for (q in listOf("via Roma 12 bis", "via Roma 12bis", "via Roma 12/bis")) esatto(q, "Via Roma 12 bis")
    }

    @Test fun nomiAbbreviatiEVarianti() {
        for (q in listOf("via Garibaldi 3", "via G. Garibaldi 3", "V. Giuseppe Garibaldi 3", "via garibaldi giuseppe 3")) esatto(q, "Via Giuseppe Garibaldi 3")
        for (q in listOf("p.zza IV Novembre 1", "piazza 4 novembre 1", "P.za Quattro Novembre, 1", "pzza iv novembre 1")) esatto(q, "Piazza Quattro Novembre 1")
        for (q in listOf("via S. Francesco 7", "via San Francesco d'Assisi 7", "via s.francesco d’assisi 7")) esatto(q, "Via San Francesco d'Assisi 7")
        for (q in listOf("v.le Giovanni XXIII 5", "viale Giovanni 23 5", "viale papa giovanni XXIII, 5")) esatto(q, "Viale Giovanni XXIII 5")
        for (q in listOf("SS 75 9", "s.s. 75, 9", "strada statale 75 9")) assertEquals(q, 9, primo(q).civico?.numero)
    }

    @Test fun frazioniEComuni() {
        assertEquals("Ponte Felcino, Perugia (PG)", primo("via Roma 12, Ponte Felcino").luogo)
        assertEquals("Ponte Felcino, Perugia (PG)", primo("via Roma 12 fraz. Ponte Felcino").luogo)
        assertEquals("Bologna (BO)", primo("via Roma 12, Bologna").luogo)
        assertEquals("Bologna (BO)", primo("via Roma bologna").luogo)
        // Senza luogo: tutte, la più vicina davanti.
        assertEquals(listOf("Perugia (PG)", "Ponte Felcino, Perugia (PG)", "Bologna (BO)"), cerca("via Roma 12").map { it.luogo })
    }

    @Test fun numeroAssenteDiceIlPiuVicino() {
        val e = primo("via Roma 13, Perugia")
        assertEquals(Esattezza.MANCA, e.esattezza); assertTrue(e.approssimato)
        assertEquals("13", e.chiesto); assertEquals("dispari con dispari", 15, e.civico?.numero)
        // L'etichetta è del punto mostrato, mai del numero chiesto.
        assertEquals("Via Roma 15", e.etichetta)
        assertEquals(Esattezza.MANCA, primo("via Roma 12/Z, Perugia").esattezza)
        assertEquals("Via Roma 12", primo("via Roma 12/Z, Perugia").etichetta)
    }

    @Test fun civicoSenzaPosizione() {
        val e = primo("via Roma 14, Perugia")
        assertEquals(Esattezza.SENZA_POSIZIONE, e.esattezza); assertTrue(e.approssimato); assertEquals(12, e.civico?.numero)
        val c = primo("via del Senza Punti 1")
        assertEquals(Esattezza.SOLO_COMUNE, c.esattezza); assertTrue(c.approssimato); assertNull(c.civico)
        assertEquals("fuori dal Comune", Esattezza.SOLO_COMUNE, primo("via Fuori 1").esattezza)
        assertEquals(Esattezza.PUNTO_GENERICO, primo("via Generica 3").esattezza); assertTrue(primo("via Generica 3").approssimato)
    }

    @Test fun numeriRossi() {
        assertEquals(8.94, ricerca.cerca("via XX Settembre 8, Genova", null, null).first().lng, 1e-4)
        for (q in listOf("via XX Settembre 8 rosso, Genova", "via XX settembre 8/r Genova", "via 20 settembre 8r, genova")) {
            val e = ricerca.cerca(q, null, null).first(); assertEquals(q, 8.945, e.lng, 1e-4); assertEquals("Via XX Settembre 8 rosso", e.etichetta)
        }
    }

    @Test fun erroriDiBattituraEParoleAMeta() {
        esatto("via Garibladi 3", "Via Giuseppe Garibaldi 3")
        assertEquals("Via Giuseppe Garibaldi", primo("via garib").etichetta)
        assertTrue(cerca("via Inesistente 3").isEmpty()); assertTrue(cerca("pizzeria").isEmpty()); assertTrue(cerca("12").isEmpty()); assertTrue(cerca("").isEmpty())
    }

    @Test fun civiciCompattiTornanoUguali() {
        val c = listOf(Civico(1, "", Colore.NERO, 43.11, 12.39, Precisione.SOTTO_5_M), Civico(1, "bis"), Civico(300, "a1", Colore.ROSSO, 37.5, 15.1, Precisione.PORTALE, true), Civico(12, "è", lat = -1.0, lng = -2.0))
        assertEquals(c, Compatto.leggi(Compatto.scrivi(c)))
        assertEquals(emptyList<Civico>(), Compatto.leggi(Compatto.scrivi(emptyList())))
    }

    @Test fun fileRotti() {
        val buono = zip(pg)
        assertThrows(Exception::class.java) { Costruttore(ArchivioInMemoria()).daZip(ByteArrayInputStream(buono.copyOf(buono.size / 2))) }
        assertThrows(FileNonValido::class.java) { Costruttore(ArchivioInMemoria()).daZip(ByteArrayInputStream("<html>".toByteArray())) }
        assertThrows(FileNonValido::class.java) { Costruttore(ArchivioInMemoria()).daZip(ByteArrayInputStream(zip(pg, "A;B"))) }
        val r = Costruttore(ArchivioInMemoria()).daZip(ByteArrayInputStream(zip(pg + "riga;rotta")))
        assertEquals(1, r.scartate); assertEquals(1, r.comuni); assertEquals(10, r.vie)
    }

    private fun osm(nome: String, lat: Double, lng: Double, indirizzo: String? = null) =
        app.vela.core.model.Place(id = "addr:$nome:$lat", name = nome, location = app.vela.core.model.LatLng(lat, lng), category = "Address", address = indirizzo)
    private val quiPg = app.vela.core.model.LatLng(43.11, 12.39)
    private fun <T> conArchivio(f: () -> T): T { Civici.usa(listOf(archivio)); Civici.inglese = false; try { return f() } finally { Civici.usa(emptyList()) } }

    @Test fun unisceLeDueFontiSenzaDoppioni() = conArchivio {
        val r = Civici.unisci("via Roma 12, Perugia", quiPg, 10, listOf(osm("Via Roma 12", 43.11011, 12.39011, "Via Roma 12, Perugia")))
        assertEquals(1, r.count { it.location.lat < 43.12 && it.name == "Via Roma 12" })
        assertNull(r.first().avviso)
    }

    @Test fun ilNumeroDiOsmSostituisceLApprossimato() = conArchivio {
        val r = Civici.unisci("via Roma 14, Perugia", quiPg, 10, listOf(osm("Via Roma 14", 43.1104, 12.3904, "Via Roma 14, Perugia")))
        assertEquals("Via Roma 14", r.first().name); assertTrue(r.all { it.avviso == null })
    }

    @Test fun unNumeroNelComuneAccantoNonNascondeQuelloGiusto() = conArchivio {
        // Assisi, a meno di 20 km: ha il 14, ma e' stata chiesta Perugia.
        val r = Civici.unisci("via Roma 14, Perugia", quiPg, 10, listOf(osm("Via Roma 14", 43.0846, 12.6237, "Via Roma 14, Assisi")))
        assertTrue(r.any { it.avviso != null && "Perugia" in it.address.orEmpty() })
    }

    @Test fun unAltraViaConLoStessoNumeroNonPassaPerQuellaChiesta() = conArchivio {
        val altra = osm("Via Cesare Fani 12", 43.1108, 12.3890, "Via Cesare Fani 12, Perugia")
        // C'è quella giusta: l'altra non serve.
        assertEquals(listOf("Via Roma 12"), Civici.unisci("via Roma 12 Perugia", quiPg, 10, listOf(altra)).filter { "Ponte" !in it.address.orEmpty() }.map { it.name }.distinct())
        // Il 14 non ha posizione: resta l'approssimato sulla via giusta, non il 14 di un'altra via.
        val r = Civici.unisci("via Roma 14 Perugia", quiPg, 10, listOf(altra.copy(name = "Via Cesare Fani 14", address = "Via Cesare Fani 14, Perugia")))
        assertTrue(r.isNotEmpty() && r.none { "Fani" in it.name })
        // Solo l'altra via: si mostra, ma lo dice.
        val sola = Civici.unisci("via Inesistente 12 Perugia", quiPg, 10, listOf(altra)).single()
        assertTrue(sola.avviso.orEmpty().contains("altra via"))
    }

    @Test fun specieDiversaEParolaInPiuSiDice() = conArchivio {
        val corte = Civici.rifinisci("via Cavour 5, Perugia", listOf(osm("Corte Prima Cavour 5", 43.111, 12.391))).single()
        assertTrue(corte.avviso.orEmpty().contains("altra via"))
        // Solo la specie diversa: resta senza avviso.
        assertNull(Civici.rifinisci("via del Lavoro 5, Perugia", listOf(osm("Viale del Lavoro 5", 43.111, 12.391))).single().avviso)
    }

    @Test fun ilNomeAbbreviatoDiOsmEUgualmenteLaViaChiesta() = conArchivio {
        val r = Civici.unisci("via Garibaldi 99 Perugia", quiPg, 10, listOf(osm("Via Giuseppe Garibaldi 99", 43.1112, 12.3911, "Via Giuseppe Garibaldi 99, Perugia")))
        assertEquals("Via Giuseppe Garibaldi 99", r.first().name)
        assertNull(r.first().avviso)
    }

    @Test fun avvisoSempreColNumeroVero() = conArchivio {
        val r = Civici.unisci("via Roma 999, Perugia", quiPg, 10, emptyList()).first()
        assertTrue(r.avviso!!.startsWith("Approssimato") && "999" in r.avviso!!); assertFalse("999" in r.name); assertFalse("999" in r.address.orEmpty())
        val altro = Civici.rifinisci("via Verdi 40, Perugia", listOf(osm("Via Verdi 38", 43.111, 12.391))).single()
        assertTrue("40" in altro.avviso!! && "38" in altro.avviso!!)
    }

    @Test fun puntoToccatoEMappa() = conArchivio {
        assertEquals("Via Roma 12", Civici.vicino(app.vela.core.model.LatLng(43.1101, 12.3901))?.riga)
        assertNull(Civici.vicino(app.vela.core.model.LatLng(43.2, 12.2)))
        assertTrue("i punti generici non si disegnano", Civici.nelRiquadro(43.1198, 12.3998, 43.12, 12.4).isEmpty())
        assertTrue(Civici.nelRiquadro(43.1095, 12.3895, 43.1106, 12.3906).any { it.testo == "12/A" })
    }

    // Numerazione a metri, inventata sul Comune delle altre prove: CIVICO vuoto, il numero in METRICO (quattordicesima colonna).
    private fun metrico(n: String, m: String, esp: String = "", x: String = "12.3900", y: String = "43.1100", civico: Boolean = true) =
        "X;054039;1;;VIA DEI METRI;;;;1;;${if (civico) n else ""};$esp;;$m;;$x;$y;;1"
    private fun costruisci(testa: String, righe: List<String>) = ArchivioInMemoria().also { Costruttore(it).daZip(ByteArrayInputStream(zip(righe, testa))) }

    @Test fun numerazioneMetrica() {
        val r = Ricerca { listOf(costruisci(testa, listOf(metrico("", "53", "B"), metrico("", "435", x = "12.3910")))) }
        fun primo(q: String) = r.cerca(q, null, null).first()
        for (q in listOf("via dei Metri 53/B Perugia", "via dei Metri 53b Perugia", "via dei Metri 53/b, Perugia")) {
            assertEquals(q, Esattezza.ESATTO, primo(q).esattezza); assertEquals(q, "Via dei Metri 53/B", primo(q).etichetta)
        }
        val e = primo("via dei Metri 53 Perugia")
        assertEquals(Esattezza.MANCA, e.esattezza); assertEquals("Via dei Metri 53/B", e.etichetta)
        assertTrue(Civici.avviso(e)!!.contains("il civico 53 non c'è"))
        assertEquals(Esattezza.ESATTO, primo("via dei Metri 435, Perugia").esattezza)
    }

    @Test fun civicoPrimaDelMetrico() {
        val a = costruisci(testa, listOf(metrico("7", "300"), metrico("", "0"), metrico("", ""), metrico("x", "9")))
        assertEquals(listOf("7"), a.stradeDelComune("054039").flatMap { a.civici(it.id) }.map { it.testo })
    }

    @Test fun fileSenzaColonnaMetrico() {
        val vecchia = testa.replace(";METRICO", "")
        val a = costruisci(vecchia, listOf("X;054039;1;;VIA ROMA;;;;1;;3;;;;12.3900;43.1100;;1", "X;054039;1;;VIA ROMA;;;;1;;;;;;12.3900;43.1100;;1"))
        assertEquals(listOf("3"), a.stradeDelComune("054039").flatMap { a.civici(it.id) }.map { it.testo })
    }

    @Test fun regioni() {
        assertEquals(20, Regioni.tutte.size)
        assertTrue("ogni Comune ha una regione", Comuni.tutti.keys.all { Regioni.delComune(it) != null })
        assertEquals("UMBR", Regioni.delPunto(43.11, 12.39)?.codice); assertNull(Regioni.delPunto(48.85, 2.35))
        assertEquals("UMBR", Regioni.delFile(setOf("054039", "054001"))?.codice); assertNull(Regioni.delFile(setOf("054039", "037006")))
    }
}
