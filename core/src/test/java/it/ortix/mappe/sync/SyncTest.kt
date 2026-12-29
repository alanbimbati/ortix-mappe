package it.ortix.mappe.sync

import app.vela.core.model.ListPlace
import app.vela.core.model.PlaceList
import app.vela.core.model.SavedPlace
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Due telefoni finti e una cartella in memoria, come la terrebbe Syncthing. */
class SyncTest {
    private class CartellaFinta(val file: MutableMap<String, String> = sortedMapOf()) : Cartella {
        var scritture = 0
        override fun elenca() = file.keys.toList()
        override fun leggi(nome: String) = file[nome]
        override fun scrivi(nome: String, testo: String) { file[nome] = testo; scritture++ }
        override fun cancella(nome: String) { file.remove(nome) }
        override fun segnale() = Segnale.QUI
    }

    private class Apparecchio(id: String, val nome: String) : Telefono, Memoria {
        var dati = Salvati(); var impostazioni: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()
        var stato: String? = null; val copie = linkedMapOf<String, String>()
        var ora = 1_800_000_000_000L
        val sync = Sincronizzatore(this, this, Io(id, nome)) { ora }
        override fun leggi() = mapOf(
            Tipo.LUOGHI to Raccolta.luoghi(dati), Tipo.ELENCHI to Raccolta.elenchi(dati), Tipo.PERCORSI to Raccolta.percorsi(dati),
            Tipo.IMPOSTAZIONI to if (impostazioni.isEmpty()) emptyMap() else mapOf("impostazioni:vela_settings" to impostazioni),
        )
        override fun scrivi(nuovi: Map<Tipo, Valori>): Map<Tipo, Valori> {
            val v = leggi() + nuovi
            dati = Raccolta.salvati(v.getValue(Tipo.LUOGHI), v.getValue(Tipo.ELENCHI), v.getValue(Tipo.PERCORSI), dati, "Elenco")
            impostazioni = v.getValue(Tipo.IMPOSTAZIONI)["impostazioni:vela_settings"].orEmpty()
            return leggi()
        }
        override fun stato() = stato
        override fun salvaStato(testo: String) { stato = testo }
        override fun salvaCopia(nome: String, testo: String) { copie[nome] = testo }
        fun giro(c: Cartella, vararg d: Decisione): Esito { ora += 60_000; return sync.giro(c, d.toList()) }
        fun preferito(id: String) = dati.preferiti.firstOrNull { it.id == id }
        fun cambia(id: String, f: (SavedPlace) -> SavedPlace) { dati = dati.copy(preferiti = dati.preferiti.map { if (it.id == id) f(it) else it }) }
    }

    private val duomo = SavedPlace("pin:1", "Duomo", 45.4641, 9.1919, "Piazza del Duomo")
    private val colosseo = SavedPlace("pin:2", "Colosseo", 41.8902, 12.4922)
    private val a = Apparecchio("aaaaaa", "Telefono A"); private val b = Apparecchio("bbbbbb", "Telefono B")
    private val c = CartellaFinta()

    /** Entrambi con gli stessi dati, già uniti. */
    private fun insieme() {
        a.dati = Salvati(preferiti = listOf(duomo, colosseo), elenchi = listOf(PlaceList("l1", "Viaggio", places = listOf(ListPlace("p1", "Museo", 45.0, 9.0, note = "chiuso")))))
        a.giro(c); b.giro(c); a.giro(c); assertEquals(a.dati, b.dati); assertEquals(0, a.giro(c).arrivate)
    }

    @Test fun `il secondo telefono riceve tutto e poi nessuno riscrive`() {
        insieme()
        val prima = c.scritture; repeat(3) { a.giro(c); b.giro(c) }
        assertEquals(prima, c.scritture)
    }

    @Test fun `il file dei luoghi è GeoJSON con longitudine e latitudine`() {
        insieme()
        val t = c.file.getValue("luoghi.geojson").replace(Regex("\\s+"), "")
        assertTrue(t, "\"type\":\"FeatureCollection\"" in t && "\"coordinates\":[9.1919,45.4641]" in t && "\"name\":\"Duomo\"" in t)
    }

    @Test fun `campi diversi dello stesso luogo si uniscono da soli`() {
        insieme()
        a.cambia("pin:1") { it.copy(name = "Il Duomo") }; b.cambia("pin:1") { it.copy(icon = "star") }
        a.giro(c); assertTrue(b.giro(c).conflitti.isEmpty()); a.giro(c)
        assertEquals("Il Duomo", b.preferito("pin:1")!!.name); assertEquals("star", a.preferito("pin:1")!!.icon); assertEquals(a.dati, b.dati)
    }

    @Test fun `lo stesso campo con due valori resta com'è finché non si sceglie`() {
        insieme()
        a.cambia("pin:1") { it.copy(name = "Cattedrale") }; b.cambia("pin:1") { it.copy(name = "Piazza") }
        a.giro(c); val e = b.giro(c)
        assertEquals(1, e.conflitti.size); assertEquals("Piazza", b.preferito("pin:1")!!.name)
        a.giro(c); assertEquals("Cattedrale", a.preferito("pin:1")!!.name)
        assertEquals(2, a.sync.conflitti().single().varianti.size)
        val k = e.conflitti.single(); assertEquals(Perche.PIU_RECENTE, k.perche)
        assertTrue(b.giro(c, Decisione(k.tipo, k.voce, k.campo, JsonPrimitive("Cattedrale"))).conflitti.isEmpty())
        assertTrue(a.giro(c).conflitti.isEmpty()); assertEquals("Cattedrale", a.preferito("pin:1")!!.name); assertEquals(a.dati, b.dati)
    }

    @Test fun `una nota che contiene l'altra è quella proposta`() {
        insieme()
        fun nota(x: Apparecchio, n: String) { x.dati = x.dati.copy(elenchi = x.dati.elenchi.map { l -> l.copy(places = l.places.map { it.copy(note = n) }) }) }
        nota(a, "chiuso il lunedì"); nota(b, "chiuso")
        a.giro(c); assertTrue(b.giro(c).conflitti.isEmpty()) // B non ha cambiato nulla
        nota(a, "apre alle 9"); nota(b, "apre alle 9, biglietti online"); a.ora += 3_600_000
        b.giro(c); val k = a.giro(c).conflitti.single()
        assertEquals(Perche.CONTIENE_ALTRA, k.perche); assertEquals(JsonPrimitive("apre alle 9, biglietti online"), k.varianti[k.proposta].valore)
    }

    @Test fun `un'eliminazione arriva e non torna indietro`() {
        insieme()
        a.dati = a.dati.copy(preferiti = listOf(colosseo)); a.giro(c); b.giro(c); a.giro(c)
        assertNull(b.preferito("pin:1")); assertNull(a.preferito("pin:1"))
        assertFalse("Duomo" in c.file.getValue("luoghi.geojson"))
        b.dati = b.dati.copy(preferiti = b.dati.preferiti + duomo); b.giro(c); a.giro(c)
        assertEquals("Duomo", a.preferito("pin:1")!!.name)
    }

    @Test fun `eliminato qui e modificato là si chiede e si propone di tenere`() {
        insieme()
        a.dati = a.dati.copy(preferiti = listOf(colosseo)); b.cambia("pin:1") { it.copy(name = "Duomo di Milano") }
        a.giro(c); val k = b.giro(c).conflitti.single()
        assertEquals(Perche.NON_PERDERE, k.perche); assertEquals("Duomo di Milano", b.preferito("pin:1")!!.name)
        a.giro(c); assertNull(a.preferito("pin:1"))
        a.giro(c, Decisione(k.tipo, k.voce, k.campo, k.varianti[k.proposta].valore)); b.giro(c)
        assertEquals("Duomo di Milano", a.preferito("pin:1")!!.name); assertEquals(a.dati.preferiti.toSet(), b.dati.preferiti.toSet())
        assertTrue(a.sync.conflitti().isEmpty() && b.sync.conflitti().isEmpty())
    }

    @Test fun `la copia in conflitto di Syncthing viene unita, salvata e tolta`() {
        insieme()
        val altra = CartellaFinta(c.file.toMutableMap()) // B scrive senza rete
        a.cambia("pin:1") { it.copy(name = "Cattedrale") }; a.giro(c)
        b.cambia("pin:2") { it.copy(name = "Anfiteatro") }; b.giro(altra)
        val n = "luoghi.sync-conflict-20261227-101500-ABCDEFG.geojson"; c.file[n] = altra.file.getValue("luoghi.geojson")
        val e = a.giro(c)
        assertEquals(1, e.copieUnite); assertTrue(e.conflitti.isEmpty()); assertFalse(n in c.file); assertTrue(a.copie.values.any { n in it })
        assertEquals("Anfiteatro", a.preferito("pin:2")!!.name); assertEquals("Cattedrale", a.preferito("pin:1")!!.name)
        b.giro(c); assertEquals(a.dati, b.dati)
    }

    @Test fun `annulla riporta il telefono a prima e vale per tutti`() {
        insieme()
        b.cambia("pin:1") { it.copy(name = "Sbagliato") }; b.giro(c); val e = a.giro(c)
        assertEquals("Sbagliato", a.preferito("pin:1")!!.name)
        a.sync.ripristina(a.copie.getValue(e.copia!!)); assertEquals("Duomo", a.preferito("pin:1")!!.name)
        a.giro(c); assertTrue(b.giro(c).conflitti.isEmpty()); assertEquals("Duomo", b.preferito("pin:1")!!.name)
    }

    @Test fun `un file rovinato non cancella nulla e viene rifatto`() {
        insieme()
        c.file["luoghi.geojson"] = c.file.getValue("luoghi.geojson").take(200)
        val e = a.giro(c)
        assertEquals(listOf("luoghi.geojson" to false), e.problemi); assertEquals(2, a.dati.preferiti.size)
        assertEquals(2, b.also { it.giro(c) }.dati.preferiti.size); assertTrue(a.copie.isNotEmpty())
    }

    @Test fun `un file di un'app più recente non si tocca`() {
        insieme()
        val nuovo = c.file.getValue("elenchi.json").replace("\"versione\": 1", "\"versione\": 2"); c.file["elenchi.json"] = nuovo
        a.dati = a.dati.copy(elenchi = emptyList())
        assertEquals(listOf("elenchi.json" to true), a.giro(c).problemi); assertEquals(nuovo, c.file["elenchi.json"])
    }

    @Test fun `correzioni a mano e punti aggiunti da altri programmi`() {
        insieme()
        c.file["luoghi.geojson"] = c.file.getValue("luoghi.geojson").replace("\"name\": \"Duomo\"", "\"name\": \"Duomo corretto\"")
            .replace("\"features\": [", "\"features\": [{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[11.0,44.0]},\"properties\":{\"name\":\"Rifugio\"}},")
        a.giro(c); b.giro(c); a.giro(c)
        assertEquals("Duomo corretto", b.preferito("pin:1")!!.name); assertTrue(b.dati.preferiti.any { it.name == "Rifugio" }); assertEquals(a.dati.preferiti.toSet(), b.dati.preferiti.toSet())
    }

    @Test fun `le impostazioni di un telefono nuovo propongono quelle della cartella`() {
        a.impostazioni = mapOf("dark" to Raccolta.impostazione(true)!!, "zoom" to Raccolta.impostazione(3)!!); a.giro(c)
        b.impostazioni = mapOf("dark" to Raccolta.impostazione(false)!!)
        val e = b.giro(c); val k = e.conflitti.single()
        assertEquals("dark", k.campo); assertEquals(Perche.GIA_IN_CARTELLA, k.perche); assertEquals(true, Raccolta.preferenza(k.varianti[k.proposta].valore!!))
        assertTrue(e.impostazioniCambiate); assertEquals(3, Raccolta.preferenza(b.impostazioni.getValue("zoom")))
    }

    @Test fun `un luogo aggiunto a un elenco eliminato altrove non si perde`() {
        insieme()
        a.dati = a.dati.copy(elenchi = emptyList())
        b.dati = b.dati.copy(elenchi = b.dati.elenchi.map { it.copy(places = it.places + ListPlace("p2", "Bar", 45.1, 9.1)) })
        a.giro(c); b.giro(c); a.giro(c); b.giro(c)
        assertTrue(a.dati.elenchi.single().places.any { it.name == "Bar" }); assertTrue(b.dati.elenchi.single().places.any { it.name == "Bar" })
    }
}
