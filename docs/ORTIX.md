# Ortix Mappe: come funziona

Riguarda solo ciò che Ortix aggiunge a Vela. Il codice sta nei pacchetti `it.ortix.mappe` di `core` e `app`.

## Civici (`civici/`)

- **Fonte.** Uno ZIP per regione da `anncsu.open.agenziaentrate.gov.it`. Il server può interrompere la risposta pur
  dando 200: si controllano lunghezza dichiarata, integrità dello ZIP e regione contenuta.
- **Preparazione sul telefono.** `Costruttore` legge il CSV in streaming e scrive un file SQLite per regione
  (`ArchivioSqlite`, `FORMATO = 1`). Un file di un altro formato non si apre: la regione va riscaricata.
  Il file nuovo prende il posto del vecchio solo quando è completo.
- **Numerazione a metri.** Dove `CIVICO` è vuoto il numero si legge da `METRICO`, con lo stesso esponente; un file
  senza la colonna `METRICO` si legge come prima. Il formato dell'archivio resta 1: le regioni già scaricate si
  aprono, e prendono i civici a metri quando si aggiorna quella regione. In una sola regione (edizione del
  1 dicembre 2026) sono 37.063 righe in 38 Comuni.
- **Archivi di una versione precedente.** Ogni archivio annota la versione di chi ha letto il file ufficiale
  (`lettore`, `ArchivioSqlite.LETTORE = 2`). Se manca o è più bassa, l'archivio resta usabile, ma la ricerca e la
  pagina «Numeri civici» lo dicono, con data dell'importazione, numero di civici e un pulsante «Aggiorna»
  (`CiviciDaAggiornare`). Vale anche per gli archivi preparati da 0.1.1, che non scrivevano la versione.
  «Aggiorna» scarica sempre il file di nuovo, senza confrontare data o dimensione.
- **Regione non scaricata.** Se si cerca un civico di un Comune la cui regione non è sul telefono, la ricerca
  propone di scaricarla.
- **Ricerca** (`Ricerca`, `Indirizzo`, `Testo`). Riconosce via, numero, esponente («12/A», «12 bis»), Comune e
  frazione, e nomi abbreviati. L'ordine è: numero esatto in ANNCSU, numero esatto in OpenStreetMap, numero più
  vicino sulla stessa via.
- **Comune scritto.** Se la ricerca nomina un Comune (anche davanti alla via, con sigla, capoluogo o
  «provincia di»), gli indirizzi di altri Comuni avvisano di esserlo e stanno sotto quelli del Comune chiesto,
  anche quando quello è approssimato (`Comuni.nel`, `Civici.rifinisci`). Senza un Comune nel testo non si sceglie.
- **Lontano dalla mappa.** Il filtro di Vela che toglie le righe oltre 300 km dalla vista (`OfflineFar`) non si
  applica ai civici dell'archivio nazionale. Dopo uno scaricamento o un aggiornamento la ricerca aperta si rifà.
- **Approssimati.** L'etichetta porta il numero del punto mostrato, mai quello richiesto, e un avviso dice che
  cosa manca. L'interpolazione di Vela fra due civici è spenta.
- **Vie diverse.** Un'altra via con lo stesso numero si mostra solo se quella cercata non si trova, con un avviso.
- **Sulla mappa** (`CiviciSullaMappa`). I numeri compaiono con la stessa soglia di zoom dei civici di Vela.
- **Peso.** `Misure.kt` riporta per ogni regione megabyte da scaricare e occupati; il metodo è in `tools/ortix/pesi.md`.

## Rete (`rete/`)

`Servizi` è l'elenco dei siti consentiti e la fonte della schermata «Servizi usati». `Confine` è il risolutore di
nomi di tutti i client OkHttp, compreso quello di MapLibre: per un sito assente dall'elenco lancia
`UnknownHostException`, quindi non parte né la richiesta DNS né la connessione. Non c'è un interruttore.
La calibrazione remota e l'aggiornamento automatico di Vela sono spenti.

«Condividi» e «Apri sul web» usano collegamenti a openstreetmap.org. I filtri per valutazione, prezzo e accessibilità
dei risultati sono tolti: quei dati arrivavano solo da Google. I generi dei luoghi si traducono in `Categorie.kt`.

Overpass e Transitous non sono nell'elenco. Transitous chiede codice pubblico e un contatto, che oggi mancano.

## Ponte mappe (`ponte/`)

`PonteProvider` (`it.ortix.mappe.ponte`) fa leggere a Ortix Moto le regioni scaricate, i caratteri, i simboli e lo
stile. Il contratto è `docs/ponte-mappe.md` di Ortix Moto, versione 1; intento e criteri sono in `docs/PONTE.md`.

- Sola lettura, senza rete. Espone `/stato`, `/regioni` e i file elencati nel contratto: mai posizione, ricerche,
  preferiti o civici.
- A ogni chiamata controlla pacchetto e certificato del chiamante (`Ponte.AMMESSI`). Non usa permessi Android.
- Le regole stanno in `Ponte`, senza Android, con le loro prove in `PonteTest`.
- Un archivio è elencato solo se la testata si legge e il file è lungo quanto dichiara. Un aggiornamento a patch
  di Vela riscrive l'archivio sul posto: chi lo sta leggendo deve riaprirlo.

## Traccia GPX

Un file aperto da un'altra app si vede soltanto (`TrackRide.show`): linea, inquadratura e scheda col nome. Nessun
percorso e nessuna richiesta di rete.

## Sincronizzazione (`sync/`)

| File | Contenuto |
| --- | --- |
| `luoghi.geojson` | Luoghi salvati, casa e lavoro |
| `elenchi.json` | Elenchi |
| `percorsi.json` | Percorsi salvati |
| `impostazioni.json` | Le preferenze in `ScelteUnite.CHIAVI`, e nessun'altra |

- `versione` è 1. Un file con una versione più nuova non viene toccato. Limite 16 MB per file.
- Ogni campo ha un vettore di versioni (dispositivo e contatore). Modifiche a campi diversi si uniscono. Due valori
  nati senza conoscersi restano entrambi nel file finché non se ne sceglie uno; nel frattempo ogni telefono tiene
  il proprio. Le eliminazioni sono un campo (`cancellato`).
- Le copie `*.sync-conflict-*` di Syncthing si uniscono e poi si tolgono, dopo la copia di sicurezza.
- Prima di ogni modifica si salva una copia sul telefono, le ultime 10. «Annulla» riporta all'ultima.
- `.stfolder` indica che la cartella è di Syncthing. L'app non sa se gli altri dispositivi hanno ricevuto i file.
- `Cartella` e `Segnale` sono interfacce: un altro fornitore di cartella e stato si aggiunge senza toccare l'unione.
