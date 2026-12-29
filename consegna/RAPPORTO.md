# Ortix Mappe 0.1.0

27 dicembre 2026. Android arm64, codice 3, `it.ortix.mappe`, da Vela `81929a85` (GPL-3.0).

## File

- APK: `consegna/OrtixMappe-0.1.0.apk` e `~/Documenti/LeMieApp/ortix-mappe/OrtixMappe-0.1.0.apk`
- SHA-256 `58fbe95a0eede52b71f7e3984895496003b7ca0e0f93452ee57afc2499737d81`
- Firma: `CN=Ortix Mappe`, certificato SHA-256 `90d6f3adcc7f0a87640e8d44ae9df6261d25c6d75fe6d2a2252ebad0ebe575bd`. Chiave nuova in
  `~/.config/ortix-mappe/`: va conservata, senza quella non si aggiorna l'app.
- Permessi: posizione precisa e approssimata, INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, FOREGROUND_SERVICE
  (posizione e trasferimento dati), POST_NOTIFICATIONS, POST_PROMOTED_NOTIFICATIONS, VIBRATE, WAKE_LOCK, RECORD_AUDIO,
  due di androidx.car.app e quello interno dei ricevitori.

## Commit

- `039275c9` misura e progetto
- `3fbc7548` civici, rete consentita, cartella condivisa
- `7f9cc6d0` nome, icona, colori, niente Google
- `97f38a0f` vie esatte per prime, generi in italiano, condivisione con OpenStreetMap
- `dff57914` avviso per le vie dal nome diverso (l'APK corrisponde a questo)

## Prove

- Test automatici sul codice finale: core 3.019 e app 896, zero falliti, saltati 34 e 6.
- Emulatore Android 15 x86_64 in italiano, posizione finta in una piazza di Perugia. Primo avvio, permessi, civici
  umbri (426.885), ricerche esatte e approssimate, civici sulla mappa, mappa Centro in modalità aereo con ricerca e
  percorso di 8,7 km, ripresa dopo il riavvio, cartella finta con conflitto e annullamento (queste su `7f9cc6d0`).
- Su `97f38a0f`, installata sopra la versione precedente con i dati conservati: la via chiesta esce per prima,
  «Condividi» dà un link a OpenStreetMap (il percorso un link `geo:`), generi in italiano, km con la virgola, percorso
  e guida avviati, civici importati da file e scaricati per cinque regioni. Nessun `VerifyError` o arresto.
- Sull'APK finale: ricontrollate solo le due ricerche toccate dalla correzione, percorso, condivisione e traffico.
  «Corte Prima Cavour» non esce più in testa per «via Cavour»; il suo avviso è provato dai test, non visto a schermo.

## Traffico osservato

Cattura della sola app (per UID). Comparsi: github.com, release-assets.githubusercontent.com,
pimpinpumpkin.github.io, tiles.openfreemap.org, photon.komoot.io, routing.openstreetmap.de, valhalla1.openstreetmap.de,
anncsu.open.agenziaentrate.gov.it. **Nessun sito di Google.** Il sistema Android, a parte, contatta Google da solo.

## Servizi e che cosa ricevono

Ogni sito vede anche l'indirizzo IP. L'elenco è anche nell'app, in «Servizi e privacy».

| Servizio | Che cosa riceve |
|---|---|
| OpenFreeMap | la zona di mappa guardata |
| Photon (komoot) | il testo cercato e il centro della mappa |
| Nominatim | le coordinate, per dare un indirizzo a un punto |
| OSRM e Valhalla (FOSSGIS) | partenza, tappe, arrivo |
| GitHub (release e pagine di Vela) | quali pacchetti si scaricano |
| Agenzia delle Entrate (ANNCSU) | la regione scelta |
| Terrain Tiles (Amazon) | i riquadri, per quote e rilievo |

## Civici: Ortix Mappe contro CoMaps

46 farmacie pubbliche di nove comuni. CoMaps 2026.12.27-9 con mappe 261225, senza rete. Ortix con rete attiva, mappa
Centro e civici di Umbria, Emilia-Romagna, Lazio, Marche, Puglia e Lombardia (non Sicilia e Campania: lì ANNCSU non ha
posizioni utili per questi indirizzi). Condizioni diverse, e il campione non rappresenta l'Italia.

- **Ortix Mappe: 30 trovati, 16 non trovati.**
- **CoMaps: 18 trovati, 28 non trovati.**

Vale solo la via chiesta col numero chiesto nel Comune giusto. La distanza è in linea d'aria dal punto del Ministero,
solo per i riferimenti unici: mediana 476 m su 13 casi per Ortix, 241 m su 10 per CoMaps (casi diversi, non
confrontabili). Quei punti sono deboli: il peggiore è a 31,8 km per entrambe (Via del Lavoro, Bologna), e le due app
tra loro distano al massimo 39 m nei 14 casi trovati da entrambe e letti.

| Comune | Indirizzo | Ortix Mappe | CoMaps |
|---|---|---:|---:|
| Perugia | Piazza Matteotti, 26 | Sì | No |
| Perugia | via benedetto croce,65 | Sì | No |
| Perugia | Via Dell' Ala, 15/D | Sì | Sì |
| Perugia | Via Bellini, 36 | Sì | No |
| Perugia | Via della Cooperativa, 5 | Sì | No |
| Perugia | Via Della Pallotta, 5/O | Sì, 476 m | No |
| Perugia | Strada Ponte Felcino - Ponte Pattoli, 11/L | Sì | No |
| Perugia | Strada Trasimeno Ovest 159z18 | No | No |
| Itri | Via Italo Balbo, 72/b | Sì | No |
| Itri | Piazza Incoronazione, 21 | Sì | No |
| Monsampolo del Tronto | Via Reginaldo Binni, 6 | Sì, 31 m | Sì, 32 m |
| Monsampolo del Tronto | Via NINO BIXIO, 8 | Sì, 1896 m | Sì, 1895 m |
| Bologna | Via De Nicola, 1 | Sì, 10694 m | Sì, 10708 m |
| Bologna | Via Ferrarese, 153/a | Sì | No |
| Bologna | Viale PIETRAMELLARA, 20/A | No | No |
| Bologna | Via Deledda, 26 | Sì, 6318 m | Sì, 6317 m |
| Bologna | Via Stendhal, 5/a | Sì | No |
| Bologna | Via della Battaglia, 25 | Sì, 34 m | Sì, 30 m |
| Bologna | Via M. Emilio Lepido, 222/2 | Sì, 1269 m | No |
| Bologna | Via del Lavoro, 19 | Sì, 31784 m | Sì, 31803 m |
| Voghera | Piazza Duomo, 35 | Sì | No |
| Voghera | Via emilia, 251 | Sì | Sì |
| Voghera | Via Plana, 55 | No | No |
| Voghera | Via Emilia, 94 | No | Sì |
| Voghera | Piazza Duomo, 16 | Sì | Sì |
| Voghera | Via Giuseppe Garibaldi, 61 | Sì, 243 m | Sì, 241 m |
| Voghera | Via del Lavoro, 11 | Sì, 37 m | Sì, 26 m |
| Voghera | Via Emilia, 41 | Sì | Sì |
| Ottone | Piazza Vittoria, 40 | Sì, 2548 m | No |
| Messina | Via Madonna delle Grazie, 1 | No | No |
| Messina | Stradale 114 Km 4,750 Via Giorgio La Pira, 20 | No | No |
| Messina | Via Nuova, 21 | No | No |
| Messina | Viale San Martino, 166 Ang. Via N.bixio | No | No |
| Messina | Via MICHELANGELO RIZZO, 33 | No | No |
| Messina | Via Nazionale, 237 | No | No |
| Messina | Viale Boccetta is.381, 20 | No | No |
| Messina | Via SANTA CECILIA angolo Via CEsare Battisti,, 125 | No | No |
| Casarano | Via Mazzini, 56 | Sì, 94 m | Sì |
| Casarano | Viale Francesco Ferrari, 100 | Sì | No |
| Casarano | Via Carlo Magno, 36 | Sì, 35 m | Sì, 35 m |
| Casarano | Via Solferino Ang. Via Poerio, 138 | No | No |
| Casarano | Via CAVOUR, 5 | No | No |
| Casarano | Via CALATAFIMI, 40 | Sì | No |
| Piano di Sorrento | Piazza della Repubblica, 24 | No | Sì, 186 m |
| Piano di Sorrento | Corso Italia, 261 | Sì | Sì |
| Piano di Sorrento | Corso Italia, 88 | No | Sì |

## Regioni offline

Mappe, percorsi e ricerca (pacchetti di Vela): Centro 859 MB, Isole 537 MB, Nord-Est 1,3 GB, Nord-Ovest 1,2 GB,
Sud 740 MB. Alcuni nomi del catalogo sono in inglese.

Civici ANNCSU, a parte (scarico / sul telefono, MB): Abruzzo 10/8, Basilicata 5/4, Calabria 17/13, Campania 25/16,
Emilia-Romagna 30/20, Friuli 6/5, Lazio 25/16, Liguria 10/6, Lombardia 37/27, Marche 10/7, Molise 4/3, Piemonte 21/16,
Puglia 28/17, Sardegna 14/10, Sicilia 38/23, Toscana 26/17, Trentino 5/4, Umbria 6/5, Valle d'Aosta 1/1, Veneto 28/18.

Se spariscono le release di Vela, le mappe già scaricate restano; per averne di nuove servono pacchetti e caratteri
rigenerati (vedi `docs/MANUTENZIONE.md`).

## Limiti

- Provata solo su emulatore x86_64. L'APK arm64 è controllato come file, mai avviato. Nessuna prova su strada, in auto,
  del microfono, della voce (nell'emulatore non ce n'era una) o di tutte le regioni.
- Se nel Comune chiesto la via non si trova, escono vie con lo stesso nome e numero di **altri Comuni senza avviso**:
  si riconoscono solo da indirizzo e distanza.
- Scegliendo «Da un file» mentre è in corso un altro scaricamento di civici, la scelta è ignorata senza messaggio.
- Toccando «Ristoranti» e simili, la casella di ricerca mostra la parola in inglese («Restaurants»).
- Molti civici restano senza posizione o mancano (Messina, Piano di Sorrento). Niente traffico in tempo reale,
  satellite o trasporti.
- Contrasto dei colori non misurato su ogni schermata. Test saltati non controllati uno per uno.
- Due test di Vela (`DepartmentsParseTest`) falliscono con la JVM in italiano: i test di core girano in inglese.
- Il controllo dei luoghi privati (`check-location.sh`) non gira: manca la lista.

## Scelte, scostamenti, idee

- Tolte: funzioni che interrogano Google (e satellite), Transitous (chiede un contatto), Overpass, bici condivise.
- Eccezioni ai colori: mappa e segnaposto del parcheggio tengono i propri.
- Manutenzione: restano `material3` 1.4.0-alpha06, molte dipendenze ereditate e un jar OsmAnd senza versione.
- Widget proposti, non fatti: cerca un civico, portami a un preferito, dov'è il parcheggio.
