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
