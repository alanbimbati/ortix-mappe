package it.ortix.mappe.rete

/** Un servizio esterno che l'app può contattare, con quello che riceve. */
class Servizio(
    val nome: String,
    val gestore: String,
    /** Gli indirizzi consentiti: il nome esatto, senza sottodomini. */
    val indirizzi: List<String>,
    /** Quando parte la richiesta. */
    val quando: String,
    /** Che cosa riceve, oltre all'indirizzo IP che ogni sito vede. */
    val riceve: String,
    val limiti: String,
    val pagina: String,
    val gestoreEn: String,
    val quandoEn: String,
    val riceveEn: String,
    val limitiEn: String,
)

/**
 * L'elenco completo dei servizi. È insieme la schermata «Servizi usati» e il filtro di rete
 * ([Confine]): un sito che non è qui non viene contattato, perciò le due cose non possono divergere.
 */
object Servizi {
    val tutti: List<Servizio> = listOf(
        Servizio(
            nome = "OpenFreeMap",
            gestore = "Progetto OpenFreeMap",
            indirizzi = listOf("tiles.openfreemap.org"),
            quando = "Quando guardi una zona che non hai scaricato.",
            riceve = "I riquadri di mappa richiesti, quindi la zona che stai guardando.",
            limiti = "Uso libero. Per una singola area offline al massimo 3.000 riquadri o 50 MB: per zone più grandi si scarica la regione.",
            pagina = "https://openfreemap.org/tos/",
            gestoreEn = "OpenFreeMap project",
            quandoEn = "When you look at an area you have not downloaded.",
            riceveEn = "The map tiles asked for, so the area you are looking at.",
            limitiEn = "Free use. At most 3,000 tiles or 50 MB for one offline area: for larger ones download the region.",
        ),
        Servizio(
            nome = "Photon",
            gestore = "komoot, Germania",
            indirizzi = listOf("photon.komoot.io"),
            quando = "Quando cerchi con la rete attiva.",
            riceve = "Il testo cercato e il centro della mappa.",
            limiti = "Uso moderato, senza garanzia di servizio.",
            pagina = "https://photon.komoot.io/",
            gestoreEn = "komoot, Germany",
            quandoEn = "When you search with a connection.",
            riceveEn = "The text searched and the center of the map.",
            limitiEn = "Moderate use, no service guarantee.",
        ),
        Servizio(
            nome = "Nominatim",
            gestore = "OpenStreetMap Foundation, Regno Unito",
            indirizzi = listOf("nominatim.openstreetmap.org"),
            quando = "Quando chiedi l'indirizzo di un punto che non è nei dati scaricati.",
            riceve = "Le coordinate del punto.",
            limiti = "Al massimo una richiesta al secondo; mai per i suggerimenti mentre scrivi.",
            pagina = "https://operations.osmfoundation.org/policies/nominatim/",
            gestoreEn = "OpenStreetMap Foundation, United Kingdom",
            quandoEn = "When you ask for the address of a point that is not in the downloaded data.",
            riceveEn = "The point's coordinates.",
            limitiEn = "At most one request a second; never for suggestions while you type.",
        ),
        Servizio(
            nome = "Percorsi OSRM e Valhalla",
            gestore = "FOSSGIS e.V., Germania",
            indirizzi = listOf("routing.openstreetmap.de", "valhalla1.openstreetmap.de"),
            quando = "Quando chiedi un percorso fuori dalle regioni scaricate, o per confrontarlo.",
            riceve = "Partenza, tappe e arrivo.",
            limiti = "Al massimo una richiesta al secondo, uso personale.",
            pagina = "https://routing.openstreetmap.de/about.html",
            gestoreEn = "FOSSGIS e.V., Germany",
            quandoEn = "When you ask for a route outside the downloaded regions, or to compare it.",
            riceveEn = "Start, stops and destination.",
            limitiEn = "At most one request a second, personal use.",
        ),
        Servizio(
            nome = "Pacchetti di mappa di Vela",
            gestore = "Progetto Vela Maps, su GitHub (Stati Uniti)",
            indirizzi = listOf(
                "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com",
                "pimpinpumpkin.github.io",
            ),
            quando = "All'avvio per l'elenco delle regioni e i caratteri della mappa, poi quando scarichi o guardi una regione.",
            riceve = "Il nome dei file richiesti, quindi la regione.",
            limiti = "Limiti generali di GitHub.",
            pagina = "https://github.com/PimpinPumpkin/Vela",
            gestoreEn = "Vela Maps project, on GitHub (United States)",
            quandoEn = "At launch for the list of regions and the map fonts, then when you download or look at a region.",
            riceveEn = "The names of the files asked for, so the region.",
            limitiEn = "GitHub's general limits.",
        ),
        Servizio(
            nome = "Numeri civici ANNCSU",
            gestore = "Agenzia delle Entrate e Istat, Italia",
            indirizzi = listOf("anncsu.open.agenziaentrate.gov.it"),
            quando = "Solo quando scarichi o aggiorni i civici di una regione.",
            riceve = "La regione scelta.",
            limiti = "Archivio aggiornato una volta al mese: l'app non controlla da sola.",
            pagina = "https://www.agenziaentrate.gov.it/portale/web/guest/schede/fabbricatiterreni/anncsu",
            gestoreEn = "Agenzia delle Entrate and Istat, Italy",
            quandoEn = "Only when you download or update a region's house numbers.",
            riceveEn = "The region chosen.",
            limitiEn = "Archive updated once a month: the app never checks by itself.",
        ),
        Servizio(
            nome = "Rilievo e quote",
            gestore = "Terrain Tiles, su Amazon (Stati Uniti)",
            indirizzi = listOf("s3.amazonaws.com"),
            quando = "Solo se accendi il rilievo sulla mappa o guardi il dislivello di un percorso a piedi o in bici.",
            riceve = "I riquadri della zona.",
            limiti = "Dati aperti, nessun limite dichiarato.",
            pagina = "https://registry.opendata.aws/terrain-tiles/",
            gestoreEn = "Terrain Tiles, on Amazon (United States)",
            quandoEn = "Only if you turn on relief on the map or look at the climb of a walking or cycling route.",
            riceveEn = "The area's tiles.",
            limitiEn = "Open data, no stated limit.",
        ),
    )

    private val consentiti: Set<String> = tutti.flatMap { it.indirizzi }.toSet()

    fun consentito(indirizzo: String): Boolean = indirizzo.lowercase().trimEnd('.') in consentiti
}
