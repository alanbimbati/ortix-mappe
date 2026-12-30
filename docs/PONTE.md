# Ortix Mappe 0.1.3: ponte delle mappe e traccia GPX

## Intento

Ortix Moto disegna la mappa di un giro con le regioni che Ortix Mappe ha già scaricato, senza scaricarle di nuovo.
Il contratto (versione 1) è `docs/ponte-mappe.md` nel repository di Ortix Moto, commit `8a304d4`: questo
documento non lo ripete. Seconda modifica: un file GPX aperto da un'altra app mostra la traccia e basta.

## Criteri di accettazione

1. `content://it.ortix.mappe.ponte`, sola lettura: `/stato`, `/regioni`, i file di regioni, caratteri, simboli e
   stile. Nient'altro: nessuna posizione, ricerca, preferito o civico.
2. Risponde solo a `com.velocitrack.app` firmata con il certificato scritto nel contratto. Ogni altro chiamante
   riceve `SecurityException`, su `query` e su `openFile`.
3. Le regioni sono descrittori di file veri. Gli archivi a metà non compaiono. Un file che manca dà
   `FileNotFoundException`. I nomi chiesti sono controllati: non si esce dalle cartelle previste.
4. Letture concorrenti della stessa regione danno gli stessi byte.
5. Il ponte non usa la rete, non avvia scaricamenti e non modifica i dati dell'app.
6. L'aggiornamento dalla 0.1.2 conserva mappe e civici. Stessa firma.
7. Un GPX aperto da un'altra app disegna la traccia, la inquadra e mostra una scheda con il suo nome. Non calcola
   un percorso, non apre le indicazioni e non manda la traccia a nessun server. Chiudendo la scheda la traccia sparisce.

## Scelte

- `/stile/scuro` non c'è: il contratto lo dà come facoltativo.
- Lo stile è la copia già salvata di Liberty, o quella nell'APK, ridotta alla sola sorgente `openmaptiles`.
- Il nome di una regione viene dal suo identificativo: l'app non conserva il catalogo senza rete.

# Ortix Mappe 0.1.4: mappe che Ortix Moto può davvero usare

## Intento

Con la 0.1.3 il ponte consegna solo le regioni intere, ma dall'app la mappa di una regione arrivava solo insieme
a percorsi, ricerca ed edifici (circa 2,4 GB per il Nord-Ovest), e le aree salvate restavano nel database di
MapLibre: Ortix Moto riceveva zero mappe. La 0.1.4 fa scaricare la sola mappa di una regione, consegna anche le
aree salvate e le zone già guardate, e dice in chiaro che cosa Ortix Moto può usare. Mostra inoltre lo stato di
Syncthing letto da Ortix.

## Criteri di accettazione

1. In «Mappe offline» c'è l'elenco delle mappe delle regioni, «solo mappa»: nome e dimensione prima di scaricare,
   scarica ed elimina. Non scarica percorsi, edifici, ricerca né civici.
2. Senza Wi-Fi non a consumo lo scaricamento parte solo dopo una conferma che ripete la dimensione.
3. Il ponte, contratto versione 1, elenca anche le aree salvate e le zone già guardate come archivi PMTiles
   generati dal database di MapLibre, senza rete e senza modificarlo. La colonna nuova `copertura` vale
   `regione`, `area` o `guardata`. La versione resta 1 perché Ortix Moto 0.2.1 rifiuta un ponte con versione maggiore.
4. La lettura del database avviene in un processo separato (`:ponte`), perché MapLibre usa un proprio SQLite.
5. I chiamanti ammessi restano Ortix Moto con la sua firma, più l'app stessa per la riga del criterio 6.
6. «Mappe offline» mostra «Mappe disponibili per Ortix Moto: N (nomi)», presa dal ponte stesso.
7. «Cartella condivisa» mostra lo stato che Ortix conosce della cartella di Mappe (condivisa, con chi, allineata,
   conflitti) con un tocco per aprire Ortix; senza Ortix spiega come fare e l'app funziona come prima.
8. La cartella predefinita è `Ortix/Mappe`: se Ortix l'ha data a quest'app e nessuna cartella è stata scelta, l'app
   la usa da sola e unisce i dati del telefono ai suoi file, senza perderne né duplicarne. Se Ortix c'è ma non
   l'ha ancora data, l'app lo propone una volta. Chi ha già scelto un'altra cartella, o l'ha scollegata, resta com'è.
   Da «Cartella condivisa» si apre in Ortix la condivisione con un altro dispositivo.
9. L'app si installa da Android 7.1 (minSdk 25) senza togliere funzioni sui telefoni più nuovi.
10. Ortix Moto 0.2.1, pubblicata, disegna un giro finto su una mappa di un'area salvata e su una regione finta.
11. L'aggiornamento dalla 0.1.3 conserva mappe, civici e aree salvate. Stessa firma.
12. Il ponte elenca in `/strada` i file degli elementi della strada presenti e li apre con `/strada/<id>` (contratto di
    Ortix Moto 0.3.0, versione sempre 1); lo scaricamento «solo mappa» prende anche quel file. I tutor non ci sono.

## Limiti noti

- Aree e zone guardate hanno solo le tessere scaricate: dove non si è guardato o salvato, la mappa resta vuota.
- Le scritte arrivano con i caratteri di una regione scaricata o con quelli che MapLibre ha già in cache.
