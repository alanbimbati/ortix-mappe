# Ortix Mappe

> **Fork modificato e non ufficiale di [Vela Maps](https://github.com/PimpinPumpkin/Vela).**
> **A modified, unofficial fork of [Vela Maps](https://github.com/PimpinPumpkin/Vela).** [English summary](#english)


Mappe e navigazione per Android che trovano i numeri civici italiani, senza Google.

È una versione modificata di [Vela Maps](https://github.com/PimpinPumpkin/Vela) di PimpinPumpkin e dei suoi
collaboratori, dal commit `81929a85`. Non è fatta né approvata dagli autori di Vela.

## Che cosa cambia rispetto a Vela

- **Civici italiani.** Oltre a OpenStreetMap usa ANNCSU, l'archivio nazionale di Agenzia delle Entrate e Istat.
  Si scarica una regione per volta. Se un numero manca l'app lo dice e propone il più vicino sulla stessa via,
  indicato come approssimato.
- **Niente Google.** Le funzioni che leggevano le pagine pubbliche di Google sono state tolte o spente senza
  possibilità di accenderle. Un filtro blocca ogni sito che non è nella schermata «Servizi usati».
- **Sincronizzazione.** Preferiti, elenchi, percorsi salvati e impostazioni in file GeoJSON e JSON dentro una
  cartella scelta da te, per esempio di Syncthing. La cronologia resta sul telefono.
- **Italiano predefinito**, con aspetto e icona della serie Ortix.

Senza Google mancano traffico in tempo reale, recensioni, foto dei locali e Street View. Gli orari ci sono solo
dove li riporta OpenStreetMap.

## Documenti

| File | Contenuto |
| --- | --- |
| [docs/progetto.md](docs/progetto.md) | Scopo, criteri di accettazione, misura dei civici |
| [docs/ORTIX.md](docs/ORTIX.md) | Come funzionano civici, filtro di rete e sincronizzazione |
| [PRIVACY.md](PRIVACY.md) | Che cosa riceve ogni servizio |
| [docs/MANUTENZIONE.md](docs/MANUTENZIONE.md) | Compilare, provare, aggiornare da Vela |
| [SPEC.md](SPEC.md), [docs/book](docs/book/README.md), [FEATURES.md](FEATURES.md) | Documenti di Vela, in inglese: dove parlano di Google valgono solo per Vela |

## Dati

- Mappa, strade, luoghi e parte dei civici: **© OpenStreetMap contributors**, [ODbL 1.0](https://www.openstreetmap.org/copyright).
- Civici: **ANNCSU, Agenzia delle Entrate e Istat**, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.it).
  I dati sono riordinati per la ricerca e uniti a quelli di OpenStreetMap.
- Nomi e posizione dei Comuni: **Istat**, CC BY 4.0.
- Luoghi: Overture Maps Foundation, CDLA-Permissive 2.0, e AllThePlaces, CC0 1.0.
- Schema e stile della mappa: **© OpenMapTiles**, serviti da [OpenFreeMap](https://openfreemap.org).
- Rilievo: Terrain Tiles, fonti indicate nella [pagina del progetto](https://github.com/tilezen/joerd/blob/master/docs/attribution.md).

## Licenza

Il codice è software libero con licenza [GPL 3.0](LICENSE), come Vela Maps.
I percorsi senza rete usano le librerie di [OsmAnd](https://osmand.net/) (GPL 3.0), la mappa
[MapLibre Native](https://maplibre.org/) (BSD 2-Clause), la voce [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)
(Apache 2.0). Google Sans Flex, Vazirmatn e Noto Sans sono caratteri con licenza SIL OFL 1.1: i testi delle prime
due stanno in `app/src/main/assets/licenses`. L'elenco completo di ciò che non passa da Gradle è in
[docs/componenti.json](docs/componenti.json).

Sorgenti delle librerie binarie (sherpa-onnx, eSpeak NG, OsmAnd, Trove) e APK: nella pagina delle
[release](https://github.com/alanbimbati/ortix-mappe/releases).

## English

Ortix Mappe is a modified version of Vela Maps by PimpinPumpkin and contributors, from commit `81929a85`,
under GPL-3.0. It is not made or endorsed by the Vela authors.

- Italian house numbers from ANNCSU (the national register), next to OpenStreetMap; a missing number is reported
  and the nearest one on the same street is offered, marked as approximate.
- No Google: the features reading Google's public pages are removed or permanently off.
- Favourites, lists, saved routes and settings sync as files in a folder you choose.
- Italian by default, with the Ortix look.

Android arm64 only, tested on an emulator only. Some house numbers are missing. No live traffic, satellite or
public transport. Build notes are in [docs/BUILDING.md](docs/BUILDING.md) and [docs/MANUTENZIONE.md](docs/MANUTENZIONE.md).
Map © OpenStreetMap contributors (ODbL); house numbers ANNCSU, Agenzia delle Entrate and Istat (CC BY 4.0).
