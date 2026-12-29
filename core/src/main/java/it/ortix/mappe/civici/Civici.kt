package it.ortix.mappe.civici

import app.vela.core.model.LatLng
import app.vela.core.model.Place
import app.vela.core.model.distanceTo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** I civici scaricati, come li usano la ricerca, i segnaposto e la mappa di Vela. */
object Civici {
    @Volatile private var archivi: List<Archivio> = emptyList()
    private val ricerca = Ricerca { archivi }

    /** Lingua degli avvisi: italiano, o inglese per chi usa l'app in inglese. */
    @Volatile var inglese = false

    private val _daScaricare = MutableStateFlow<Regione?>(null)

    /** La regione del Comune nominato nell'ultima ricerca, quando i suoi civici non sono scaricati. */
    val daScaricare: StateFlow<Regione?> = _daScaricare

    /** Cambia gli archivi aperti (dopo uno scaricamento, una rimozione, all'avvio). */
    fun usa(nuovi: List<Archivio>) { archivi = nuovi; _daScaricare.value = null }
    val attivi: Boolean get() = archivi.isNotEmpty()

    /** Prefisso degli id dei luoghi trovati qui. */
    const val ID = "civico:"
    private const val STESSO_POSTO_M = 150.0
    private const val STESSO_COMUNE_M = 12_000.0
    private const val VICINO_M = 35.0

    fun nostro(p: Place) = p.id.startsWith(ID)

    /** «Via Roma 12» invece di «12 Via Roma»: null quando la via non comincia con una specie italiana. */
    fun riga(numero: String?, via: String?): String? {
        if (numero.isNullOrBlank() || via.isNullOrBlank()) return null
        val p = Testo.parole(via)
        return if (p.size > 1 && p[0] in Testo.SPECIE) "$via $numero" else null
    }

    /** Il testo comincia con una specie italiana («via», «p.za», «c.so») seguita da un nome. */
    fun sembraIndirizzo(testo: String): Boolean = cominciaConVia(testo) ||
        // «Perugia via Roma 12»: il Comune davanti.
        Indirizzo.leggi(testo).any { it.numero != null && it.luogo.isNotEmpty() && cominciaConVia(it.via) }

    private fun cominciaConVia(testo: String): Boolean {
        val p = Testo.parole(testo)
        return p.size > 1 && Testo.specie(p[0]) != null && p.drop(1).any { it.length > 1 }
    }

    fun cerca(testo: String, vicino: LatLng?, limite: Int = 10): List<Esito> =
        if (!attivi) emptyList() else runCatching { ricerca.cerca(testo, vicino?.lat, vicino?.lng, limite) }.getOrDefault(emptyList())

    fun luogo(e: Esito, vicino: LatLng?): Place {
        val qui = LatLng(e.lat, e.lng)
        val nome = if (e.civico == null) e.comune?.nome ?: e.via else e.etichetta
        return Place(
            id = "$ID${e.strada.istat}:${e.strada.id}:${e.civico?.testo.orEmpty()}",
            name = nome,
            location = qui,
            category = "Address",
            address = if (e.civico == null) e.luogo else "$nome, ${e.luogo}",
            distanceMeters = vicino?.distanceTo(qui),
            avviso = avviso(e),
        )
    }

    /** Che cosa dire quando il punto non è quello del civico chiesto. Mai il numero chiesto sul punto di un altro. */
    fun avviso(e: Esito): String? = when (e.esattezza) {
        Esattezza.ESATTO, Esattezza.VIA -> null
        Esattezza.PUNTO_GENERICO ->
            if (inglese) "Approximate: the municipality gave one point for many numbers of this street."
            else "Approssimato: il Comune ha indicato lo stesso punto per molti numeri di questa via."
        Esattezza.SENZA_POSIZIONE ->
            if (inglese) "Approximate: number ${e.chiesto} exists but has no position. This is the nearest one on the street, ${e.civico?.testo}."
            else "Approssimato: il civico ${e.chiesto} esiste ma non ha una posizione. Questo è il più vicino sulla stessa via, il ${e.civico?.testo}."
        Esattezza.MANCA ->
            if (inglese) "Approximate: number ${e.chiesto} was not found. This is the nearest one on the street, ${e.civico?.testo}."
            else "Approssimato: il civico ${e.chiesto} non c'è. Questo è il più vicino sulla stessa via, il ${e.civico?.testo}."
        Esattezza.SOLO_COMUNE ->
            if (inglese) "Approximate: ${e.via} exists but has no position. This is the center of the municipality."
            else "Approssimato: ${e.via} esiste ma non ha posizioni. Questo è il centro del Comune."
    }

    /** I risultati per [testo]: prima l'archivio nazionale, poi [osm] (gli indirizzi di OpenStreetMap scaricati). */
    fun unisci(testo: String, vicino: LatLng?, limite: Int, osm: List<Place>): List<Place> {
        val nostri = cerca(testo, vicino, limite).map { luogo(it, vicino) }
        return rifinisci(testo, nostri + osm).take(limite)
    }

    /**
     * L'ultima passata su un elenco di risultati di qualsiasi origine. Prima la via cercata col numero esatto, poi
     * quella via con un altro numero, che lo dice, poi il resto. Un'altra via con lo stesso numero non passa mai per
     * quella cercata: sparisce se c'è di meglio, altrimenti lo dice. Lo stesso portone non si ripete.
     */
    fun rifinisci(testo: String, luoghi: List<Place>): List<Place> {
        val chiesti = Indirizzo.leggi(testo).filter { it.numero != null && cominciaConVia(it.via) }
        if (chiesti.isEmpty()) { _daScaricare.value = null; return luoghi }
        val giusta = luoghi.filterTo(HashSet()) { p -> nostro(p) || (indirizzo(p) && chiesti.any { viaChiesta(p, it) }) }
        val cercati = comuniChiesti(chiesti.first(), luoghi)
        _daScaricare.value = cercati.firstOrNull()?.let { Regioni.delComune(it.istat) }
            ?.takeIf { r -> archivi.none { a -> a.comuni().any { Regioni.delComune(it) == r } } }
        val altrove = luoghi.map { p -> cercati.isNotEmpty() && p in giusta && indirizzo(p) && !dentro(p, cercati, chiesti.first().luogo) }
        val segnati = luoghi.mapIndexed { i, p ->
            when {
                altrove[i] -> p.copy(avviso = altroComune(cercati.first()))
                p in giusta && indirizzo(p) && chiesti.all { quasi(p, it) } -> p.copy(avviso = nomeDiverso())
                nostro(p) || !indirizzo(p) || p.avviso != null -> p
                p !in giusta -> p.copy(avviso = altraVia(chiesti.first()))
                chiesti.any { portaIlNumero(p, it) } -> p
                else -> p.copy(avviso = manca(p, chiesti.first()))
            }
        }
        // L'archivio nazionale mette i numeri esatti solo nel Comune chiesto: se uno c'è, gli approssimati non servono.
        val sicuro = segnati.any { nostro(it) && it.avviso == null }
        val esatti = segnati.filterIndexed { i, p -> luoghi[i] in giusta && p.avviso == null }
        val vicini = segnati.indices.filter { luoghi[it] in giusta && segnati[it].avviso != null }
            .filterNot { i -> sicuro || esatti.any { stessoComune(segnati[i], it) && stessaVia(segnati[i], it) } }
            // Quello nel Comune chiesto, anche se approssimato, sta sopra quelli degli altri Comuni.
            .sortedWith(compareBy<Int> { altrove[it] }.thenBy { !nostro(segnati[it]) })
            .map { segnati[it] }
        val out = ArrayList<Place>()
        for (p in esatti.sortedBy { !nostro(it) }) if (out.none { it.location.distanceTo(p.location) < STESSO_POSTO_M && stessaVia(it, p) }) out += p
        out += vicini
        out += segnati.filterNot { indirizzo(it) }
        if (esatti.isEmpty() && vicini.isEmpty()) out += segnati.filterIndexed { i, p -> indirizzo(p) && luoghi[i] !in giusta }
        return out
    }

    /** Il Comune scritto: dopo il numero o tra virgole, oppure le ultime parole prima del numero. */
    private fun comuniChiesti(chiesto: Indirizzo, luoghi: List<Place>): List<Comune> {
        if (chiesto.luogo.isNotEmpty()) return Comuni.nel(Testo.nome(listOf("") + Testo.parole(chiesto.luogo)).parole.filter { it.isNotEmpty() }, Comuni.tutti.values)
        // «via Esempio Perugia 12»: vale solo se l'archivio ha trovato quella via proprio in quel Comune.
        val parole = Testo.parole(chiesto.via)
        return luoghi.mapNotNull(::comune).distinct()
            .filter { c -> c.chiave.isNotEmpty() && parole.size - c.chiave.size >= 2 && parole.takeLast(c.chiave.size) == c.chiave }
    }

    private fun dentro(p: Place, cercati: List<Comune>, luogo: String): Boolean {
        if (comune(p)?.let { it in cercati } == true) return true
        // Una frazione, o il nome del Comune scritto nell'indirizzo dopo la via.
        val resto = Testo.parole(p.address.orEmpty().removePrefix(p.name))
        val scritto = Testo.parole(luogo)
        if (scritto.isNotEmpty() && resto.containsAll(scritto)) return true
        if (cercati.any { c -> Testo.parole(c.nome).let { n -> resto.windowed(n.size).any { it == n } } }) return true
        if (nostro(p) || resto.isNotEmpty()) return false
        val punto = p.location
        return Comuni.tutti.values.minByOrNull { Comuni.metri(punto.lat, punto.lng, it.lat, it.lng) } in cercati
    }

    private fun altroComune(c: Comune) =
        if (inglese) "In another municipality, not in ${c.nome}." else "È in un altro Comune, non a ${c.nome}."

    /** La via di [p] è quella chiesta. Le ultime parole scritte possono essere il luogo, se sono nel suo indirizzo. */
    private fun viaChiesta(p: Place, chiesto: Indirizzo): Boolean {
        val vera = Testo.nome(letto(p)?.via ?: p.name)
        val scritte = Testo.parole(chiesto.via)
        val luogo = Testo.parole(p.address.orEmpty()).toSet() - Testo.parole(p.name).toSet()
        for (n in 0..minOf(4, scritte.size - 2)) {
            if (!luogo.containsAll(scritte.takeLast(n))) return false
            if (Ricerca.punti(Testo.nome(scritte.dropLast(n)), vera, false) != null) return true
        }
        return false
    }

    /** «Corte Prima Cavour» per «via Cavour»: specie diversa e una parola in più, quindi è un'altra strada. */
    private fun quasi(p: Place, chiesto: Indirizzo): Boolean {
        val vera = Testo.nome(letto(p)?.via ?: p.name)
        val scritta = Testo.nome(chiesto.via)
        if (vera.specie == null || scritta.specie == null || vera.specie == scritta.specie) return false
        return vera.parole.any { v -> v !in Testo.TITOLI && scritta.parole.none { Testo.somiglia(it, v, false) > 0 } }
    }

    private fun nomeDiverso() =
        if (inglese) "This is another street: its name is not the one you searched." else "Questa è un'altra via: il nome non è quello cercato."

    private fun altraVia(chiesto: Indirizzo) =
        if (inglese) "This is another street: ${chiesto.via.trim()} was not found." else "Questa è un'altra via: ${chiesto.via.trim()} non è stata trovata."

    private fun indirizzo(p: Place) = nostro(p) || p.id.startsWith("addr") || p.category == "Address"

    private fun letto(p: Place): Indirizzo? = Indirizzo.leggi(p.name).firstOrNull()

    private fun portaIlNumero(p: Place, chiesto: Indirizzo): Boolean = Indirizzo.leggi(p.name).any {
        it.numero == chiesto.numero && it.esponente == chiesto.esponente &&
            (it.colore == Colore.ROSSO) == (chiesto.colore == Colore.ROSSO)
    }

    /** Un numero esatto nel Comune accanto non sostituisce quello approssimato nel Comune giusto. */
    private fun stessoComune(a: Place, b: Place): Boolean {
        val x = comune(a); val y = comune(b)
        if (x != null && y != null) return x == y
        val c = x ?: y ?: return a.location.distanceTo(b.location) < STESSO_COMUNE_M
        val altro = if (x == null) a else b
        val scritto = altro.address?.let { Testo.piega(it) }.orEmpty()
        val punto = altro.location
        return Testo.piega(c.nome) in scritto || Comuni.tutti.values.minByOrNull { Comuni.metri(punto.lat, punto.lng, it.lat, it.lng) } == c
    }

    private fun comune(p: Place): Comune? = if (nostro(p)) Comuni.tutti[p.id.removePrefix(ID).substringBefore(':')] else null

    private fun stessaVia(a: Place, b: Place): Boolean {
        val x = Testo.nome(letto(a)?.via ?: a.name).parole; val y = Testo.nome(letto(b)?.via ?: b.name).parole
        return x.any { it.length > 2 && it in y }
    }

    private fun manca(p: Place, chiesto: Indirizzo): String {
        val suo = letto(p)?.civico.orEmpty()
        return when {
            inglese && suo.isEmpty() -> "Approximate: number ${chiesto.civico} was not found. This is a point on the street."
            inglese -> "Approximate: number ${chiesto.civico} was not found. This is number $suo."
            suo.isEmpty() -> "Approssimato: il civico ${chiesto.civico} non c'è. Questo è un punto della via."
            else -> "Approssimato: il civico ${chiesto.civico} non c'è. Questo è il $suo."
        }
    }

    /** Un civico da scrivere sulla mappa. */
    data class SullaMappa(val testo: String, val lat: Double, val lng: Double)

    /** I civici del riquadro, senza quelli con un punto generico: sulla mappa sembrerebbero portoni. */
    fun nelRiquadro(sud: Double, ovest: Double, nord: Double, est: Double, limite: Int = 1500): List<SullaMappa> {
        val out = ArrayList<SullaMappa>()
        for (a in archivi) runCatching {
            for (s in a.stradeNelRiquadro(sud, ovest, nord, est)) for (c in a.civici(s.id)) {
                if (c.haPosizione && !c.generica && c.lat in sud..nord && c.lng in ovest..est) out += SullaMappa(c.testo, c.lat, c.lng)
                if (out.size >= limite) return out
            }
        }
        return out
    }

    /** I civici dell'archivio bastano qui, quindi quelli di OpenStreetMap si possono nascondere per non averne due. */
    fun bastano(lat: Double, lng: Double): Boolean = archivi.any { a ->
        runCatching {
            val c = a.comuni().mapNotNull { Comuni.tutti[it] }.filter { Comuni.metri(lat, lng, it.lat, it.lng) <= it.raggioM }
            c.isNotEmpty() && c.all { a.copertura(it.istat) >= 0.5 }
        }.getOrDefault(false)
    }

    /** Il portone più vicino a un punto toccato: la via col numero e l'indirizzo intero. */
    data class Vicino(val riga: String, val indirizzo: String, val dove: LatLng)

    fun vicino(p: LatLng): Vicino? {
        val dLat = VICINO_M / 111_320; val dLng = dLat / Math.cos(Math.toRadians(p.lat))
        return archivi.flatMap { a ->
            runCatching {
                a.stradeNelRiquadro(p.lat - dLat, p.lng - dLng, p.lat + dLat, p.lng + dLng).flatMap { s ->
                    a.civici(s.id).filter { it.haPosizione && !it.generica }.map { Triple(Comuni.metri(p.lat, p.lng, it.lat, it.lng), s, it) }
                }
            }.getOrDefault(emptyList())
        }.filter { it.first <= VICINO_M }.minByOrNull { it.first }?.let { (_, s, c) ->
            val e = Esito(s, Comuni.tutti[s.istat], Esattezza.ESATTO, c.testo, c, c.lat, c.lng, 1.0)
            Vicino(e.etichetta, "${e.etichetta}, ${e.luogo}", LatLng(c.lat, c.lng))
        }
    }
}
