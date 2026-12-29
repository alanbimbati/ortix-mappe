# Ortix Mappe: progetto

Fork di [Vela](https://github.com/PimpinPumpkin/Vela) (GPL-3.0). Fonti consultate il 26 dicembre 2026.
Base di partenza: commit `81929a85` di Vela; il remoto `upstream` è in sola lettura.

## Intento

Trovare i numeri civici italiani, senza Google. Vela e CoMaps prendono i civici da OpenStreetMap: dove lì
mancano, cambiare app non basta. Serve una seconda fonte, e prima di scrivere l'app va misurato che cosa aggiunge.

## Criteri di accettazione

1. **Decisione.** Il fork si fa solo se una fonte con licenza chiara trova più civici di CoMaps sugli stessi
   indirizzi. Altrimenti ci si ferma alla misura.
2. **Senza Google.** Dal primo avvio nessuna richiesta a host di Google, verificato intercettando il traffico
   in emulatore. Nessun Google Play Services.
3. **Civici.** Visibili a zoom alto. Cercabili come «via Roma 12», «via Roma 12/A», «12 bis», con nomi
   abbreviati e nelle frazioni. Se il numero manca, l'app lo dice e propone il più vicino sulla stessa via,
   indicato come approssimato. Nessuna posizione stimata è mostrata come certa.
4. **Offline.** Mappa, ricerca, civici e percorsi per regione, con il peso dichiarato prima di scaricare.
5. **Servizi.** Una schermata elenca ogni servizio esterno e che cosa riceve.
6. **Sincronizzazione.** Preferiti, luoghi salvati e impostazioni in file aperti in una cartella scelta.
   Unione delle modifiche compatibili, conflitti con i due valori e una correzione suggerita, copia di
   sicurezza, annulla. La cronologia non entra mai nella cartella. Il codice che trova la cartella e ne legge
   lo stato sta dietro una piccola interfaccia: in seguito Ortix File potrà fornire cartella, stato e conflitti
   con una API locale. Quel client non fa parte della prima versione.
7. **Identità.** Nome «Ortix Mappe» ovunque (icona, titoli, Informazioni), `it.ortix.mappe`, italiano predefinito, icona della serie, autori e licenze originali citati.

8. **Colori.** Tema chiaro e scuro con i colori comuni Ortix, predefiniti in schermate, finestre e notifiche;
   Material You al massimo come opzione spenta. Restano invariati i colori che hanno un significato: errori,
   traffico, linee dei mezzi e disegno della mappa. Lo stato non è mai indicato dal solo colore.

9. **Manutenzione.** Versioni fisse in `gradle/libs.versions.toml`, formati dei file con numero di versione,
   modifiche Ortix in pacchetti propri (`it.ortix.mappe`), permessi minimi. Alla consegna ci sono
   `docs/componenti.json` e `docs/MANUTENZIONE.md`.

Fuori dalla prima versione: i widget. Il rapporto ne propone due o tre, senza realizzarli.

## Fonti dei civici

| Fonte | Licenza | Esito |
| --- | --- | --- |
| [ANNCSU](https://www.anncsu.gov.it/it/consultazione-dellarchivio/open-data/Accedi-ai-servizi-di-dowload-massivo-in-Open-data/), Agenzia delle Entrate e Istat | CC BY 4.0, indicata nella scheda del dataset su dati.gov.it | Candidata. File per regione, aggiornati ogni mese; usata l'edizione del 1 dicembre 2026 |
| OpenStreetMap | ODbL 1.0 | È la fonte di Vela e di CoMaps: termine di confronto |
| OpenAddresses, `it/countrywide` | CC BY 4.0 | Riprende ANNCSU (file del 3 luglio 2026), quindi meno recente dell'originale |
| Overture Maps, indirizzi | Quella della fonte | Per l'Italia riprende ANNCSU tramite OpenAddresses (dicembre 2025) |
| Open data regionali e comunali | Diverse, da verificare una per una | Non usati: nessuna licenza verificata caso per caso |

ANNCSU contiene le coordinate, ma non per tutti i civici. Il campo `METODO` dice come sono state rilevate:

| Metodo | Significato |
| --- | --- |
| 1, 2 | Rilievo sul campo, errore sotto i 5 m (1) o da 5 m in su (2) |
| 3, 4 | Metodo indiretto, errore sotto i 5 m (3) o da 5 m in su (4) |
| 5 | Posizione indicata sul portale dei Comuni |

Il file non riporta il nome del Comune, solo i codici catastale e Istat.

## Licenze

| Che cosa | Licenza |
| --- | --- |
| Codice di Vela e di Ortix Mappe | GPL-3.0 |
| CoMaps (solo confronto, nessun codice ripreso) | Apache 2.0 |
| Dati OpenStreetMap | ODbL 1.0, «© OpenStreetMap contributors» |
| Civici ANNCSU | CC BY 4.0, da citare Agenzia delle Entrate e Istat |
| Luoghi Overture Maps | CDLA-Permissive 2.0 |
| Stile e schema OpenMapTiles | Codice BSD 3-Clause, disegno CC BY 4.0 |
| Icone della mappa (Maki, da OpenFreeMap) | CC0 1.0 |
| Material Icons | Apache 2.0 |
| Google Sans Flex, Vazirmatn | SIL OFL 1.1 |
| Noto Sans (scritte sulla mappa) | SIL OFL 1.1 |
| Farmacie del Ministero della Salute (solo per la misura) | IODL 2.0 sul sito del Ministero, CC BY 4.0 su dati.gov.it |

## Condizioni dei servizi

| Servizio | Limiti dichiarati | Conseguenza |
| --- | --- | --- |
| [OpenFreeMap](https://openfreemap.org/tos/) | Uso libero; aree offline fino a 3.000 riquadri e 50 MB, 4 richieste insieme, User-Agent proprio | Le regioni intere non si scaricano da qui |
| [Nominatim](https://operations.osmfoundation.org/policies/nominatim/) | 1 richiesta al secondo per tutti gli utenti dell'app; vietati i suggerimenti mentre si scrive | Solo su richiesta esplicita |
| [Photon](https://photon.komoot.io/) | Uso corretto, rallenta chi esagera | Ricerca in linea |
| [FOSSGIS, percorsi](https://routing.openstreetmap.de/about.html) | 1 richiesta al secondo, User-Agent valido | Percorsi in linea |
| [Transitous](https://transitous.org/api/) | Non commerciale, codice pubblicato, User-Agent con un contatto | Il codice non è pubblico e manca un contatto: spento finché le due condizioni non sono soddisfatte |

I pacchetti offline di Vela (mappa, percorsi, luoghi) stanno nelle sue release su GitHub. Se spariscono, le
regioni già scaricate continuano a funzionare, ma non se ne possono scaricare altre né aggiornarle.
I civici ANNCSU non dipendono da Vela: arrivano dal server dell'archivio nazionale.

## Metodo della misura

- Nove Comuni estratti a caso con seme fisso (20261226): nord, centro e sud, ciascuno con una città grande
  (almeno 60.000 civici), una media (da 10.000 a 40.000) e un paese (da 800 a 5.000). La scelta non guarda
  quanti civici hanno la posizione, per non favorire ANNCSU.
- I punti OSM sono contati dentro i confini comunali Istat del 2026.
- Stessa via e stesso numero nelle due fonti: distanza tra le posizioni, mediana e novantesimo percentile.
- Fino a otto farmacie per Comune come indirizzi pubblici con una posizione indipendente dalle due fonti,
  da cercare uguali in CoMaps e in Ortix Mappe.

## Esito della misura

**Il fork si fa.** ANNCSU aggiunge civici che in OpenStreetMap, e quindi in CoMaps, non ci sono. Non li ha
però tutti: l'app deve usare le due fonti insieme.

### Italia intera

ANNCSU ha 27.264.580 civici, 20.620.700 con una posizione (76%). I pacchetti di Vela
ricavati da OpenStreetMap (2 dicembre 2026) ne hanno 4.672.395.

### Nove Comuni estratti a caso

| Comune | Zona e taglia | Civici ANNCSU | Con posizione | Punti OSM | ANNCSU assenti in OSM | Distanza mediana | 90% entro |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Perugia (Umbria) | centro, città grande | 61.627 | 100% | 1.581 | 98% | 7,1 m | 51,7 m |
| Itri (Lazio) | centro, città media | 11.150 | 100% | 20 | 100% | - | - |
| Monsampolo del Tronto (Marche) | centro, paese | 2.209 | 100% | 16 | 100% | - | - |
| Bologna (Emilia-Romagna) | nord, città grande | 77.619 | 100% | 53.554 | 38% | 4,7 m | 7,3 m |
| Voghera (Lombardia) | nord, città media | 14.580 | 100% | 4.301 | 61% | 12,7 m | 41,9 m |
| Ottone (Emilia-Romagna) | nord, paese | 1.117 | 100% | 503 | 95% | 5,7 m | 26,8 m |
| Messina (Sicilia) | sud, città grande | 66.699 | 4% | 10.931 | 86% | - | - |
| Casarano (Puglia) | sud, città media | 16.409 | 100% | 4.396 | 86% | 9,9 m | 120,0 m |
| Piano di Sorrento (Campania) | sud, paese | 3.720 | 0% | 632 | 88% | - | - |

- «Assenti in OSM» confronta via e numero. È una stima per eccesso dove OSM scrive il nome della via in un altro
  modo, soprattutto nei paesi. Il conteggio dei punti OSM non risente di questo limite.
- Messina ha una posizione solo per il 4% dei civici e Piano di Sorrento per nessuno: lì ANNCSU non aiuta a
  collocarli. A Messina le poche posizioni coincidono con quelle di OSM, quindi non misurano la precisione.
- Frazioni: ANNCSU le indica nel campo della località, ma pochi Comuni lo compilano. Messina lo fa per 24.390
  civici in 86 località, di cui 538 con posizione.

### Indirizzi veri: farmacie dei nove Comuni

Farmacie attive con un numero civico leggibile: 241. Trovate con posizione, per via e numero esatto:

| Fonte | Trovate |
| --- | ---: |
| OpenStreetMap | 132 (55%) |
| ANNCSU | 148 (61%) |
| Le due insieme | 176 (73%) |

Il guadagno è di 44 indirizzi: 22 su 44 a Perugia, 16 su 106 a Bologna, nessuno su 64 a Messina.

Le coordinate del Ministero sono un riferimento debole. Molte farmacie hanno lo stesso punto generico, quindi
si usano solo quelle con coordinate uniche. Anche tra queste, in 19 casi su 51 ANNCSU e OSM distano entrambi
più di un chilometro dal punto del Ministero.

### Prova dentro le due app

Le stesse 46 farmacie di `prove/riferimenti.csv`, cercate in CoMaps 2026.12.27-9 (mappe 261225, senza rete) e in
Ortix Mappe (emulatore, rete attiva, civici ANNCSU di Umbria, Emilia-Romagna, Lazio, Marche, Puglia e Lombardia).
Conta solo la via chiesta con il numero chiesto, nel Comune o nella frazione. I suggerimenti approssimati, le altre vie
e gli altri Comuni valgono come non trovato.

| | Ortix Mappe | CoMaps |
|---|---:|---:|
| Trovati | 30 | 18 |
| Non trovati | 16 | 28 |

Li trovano entrambe in 15 casi, solo Ortix Mappe in 15, solo CoMaps in 3 (Via Emilia 94 a Voghera, Piazza della
Repubblica 24 e Corso Italia 88 a Piano di Sorrento). Nei 14 casi trovati da entrambe con la coordinata letta, i due
punti distano al massimo 39 m. Le condizioni di rete sono diverse e il campione non rappresenta l'Italia.
Risultati in `prove/risultati-ortix.json` e `prove/risultati-comaps.json`.

### Conseguenze per l'app

- Ricerca e mappa uniscono ANNCSU e OSM.
- Un civico presente in ANNCSU senza posizione è dichiarato tale, e l'app propone il più vicino sulla via.
- Il server di ANNCSU può interrompere uno scaricamento pur rispondendo 200: vanno controllate la lunghezza
  dichiarata e l'integrità dello ZIP.
