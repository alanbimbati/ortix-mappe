# Ortix Mappe: riservatezza

Nessun account, nessuna statistica, nessun server di Ortix e nessuna richiesta a Google.

## Chi riceve qualcosa

Ogni sito contattato vede l'indirizzo IP del telefono. La schermata Impostazioni > Servizi usati riporta lo stesso
elenco, ed è generata dal filtro di rete: un sito che non è qui viene bloccato prima della connessione.

| Servizio | Quando | Che cosa riceve |
| --- | --- | --- |
| OpenFreeMap | Guardi una zona non scaricata | I riquadri, quindi la zona |
| Photon (komoot) | Cerchi con la rete attiva | Il testo cercato e il centro della mappa |
| Nominatim (OpenStreetMap) | Chiedi l'indirizzo di un punto assente nei dati scaricati | Le coordinate del punto |
| OSRM e Valhalla (FOSSGIS) | Chiedi un percorso con la rete attiva | Partenza, tappe e arrivo |
| Pacchetti di Vela (GitHub) | Avvio, e quando scarichi o guardi una regione | I nomi dei file, quindi la regione |
| ANNCSU (Agenzia delle Entrate) | Scarichi o aggiorni i civici di una regione | La regione |
| Terrain Tiles (Amazon) | Accendi il rilievo o guardi il dislivello a piedi o in bici | I riquadri della zona |

Un collegamento aperto nel browser esce dall'app e segue le regole del browser.

## Che cosa resta sul telefono

Posizione, cronologia di ricerche e luoghi, viaggi registrati, mappe scaricate e copie di sicurezza.
L'app non partecipa al backup di Android.

Ortix Moto, e nessun'altra app, può leggere le mappe scaricate, le aree salvate, le zone della mappa già
guardate, i file con semafori, stop e autovelox fissi delle regioni, i caratteri, i simboli e lo stile della mappa, in sola lettura e senza uscire dal telefono. Ortix Mappe riconosce Moto dal nome del pacchetto e dalla firma. Non
le dà posizione, ricerche, preferiti o civici.

## La cartella condivisa

Se scegli una cartella, l'app vi scrive preferiti, elenchi, percorsi salvati e un elenco fisso di preferenze
di aspetto e navigazione. Sono file leggibili da chiunque abbia accesso alla cartella: casa e lavoro compresi, se
li hai salvati. Cronologia e posizioni non ci finiscono mai. L'app non contatta Syncthing: legge e scrive file.

## Permessi

- Posizione: mostrarti sulla mappa e guidarti. Solo mentre l'app è in uso o durante la navigazione.
- Microfono: solo se usi la ricerca vocale sul telefono.
- Notifiche, vibrazione e servizio in primo piano: navigazione e scaricamenti.
