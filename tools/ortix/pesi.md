# Pesi dei civici per regione

Edizione ANNCSU del 1 dicembre 2026. `Misure.kt` riporta MB da scaricare (lo ZIP ufficiale), MB occupati sul telefono
e quanti civici restano dopo aver tolto i doppioni e le posizioni fuori dal Comune. I totali di `docs/progetto.md`
contano invece le righe del file ufficiale.

Per rifarli:

1. scaricare i 20 ZIP come `<CODICE>.zip` in una cartella vuota, uno per volta;
2. `./gradlew :core:testDebugUnitTest --tests '*PesiTest' -DvelaAnncsu=<zip> -DvelaAnncsuUscita=<righe>`;
3. `python3 -I tools/ortix/pesi.py <righe> <temporanea> core/src/main/java/it/ortix/mappe/civici/Misure.kt`.

La riga del Veneto conta anche i civici numerati a metri (colonna `METRICO`). Le altre regioni sono misurate senza e
possono risultare più basse del vero finché non si rifanno.
