# Manutenzione

**Strumenti.** JDK 17, Android SDK 37 (`ANDROID_HOME`), Gradle dal wrapper. Le versioni delle librerie sono in
`gradle/libs.versions.toml`. Prima della prima compilazione servono i file di [componenti.json](componenti.json)
in `app/libs` e `core/libs`: i comandi sono in [BUILDING.md](BUILDING.md), senza la parte su Cronet.

**Provare e compilare.**

```sh
./gradlew :core:test :app:testDebugUnitTest
./gradlew :app:assembleRelease -PabiSplits
```

**Firma.** Chiave e password in `~/.config/ortix-mappe/`, fuori dal repository. Lo script di firma legge
`VELA_KEYSTORE_PATH`, `VELA_KEYSTORE_PASSWORD` e `VELA_KEY_ALIAS` dall'ambiente. Se la chiave va persa, gli
aggiornamenti non si installano più sopra l'app.

**Novità da Vela.** Il remoto `upstream` è in sola lettura, base `81929a85`.
`git fetch upstream && git merge upstream/main`. Conflitti probabili: `MapViewModel`, `MapScreen`, `VelaMapView`,
impostazioni e stringhe. Dopo l'unione:

1. cercare `OkHttpClient.Builder()` senza `.dns(Confine)` e nuovi `WebView`;
2. ripetere la prova del traffico in emulatore;
3. compilare la release e cercare `VerifyError` nel registro (`MapScreen` è al limite di dimensione).

**Punti fragili.**

- Le regioni offline e i caratteri della mappa vengono dalle release di Vela. Se spariscono, le regioni già scaricate
  continuano a funzionare, le altre no. Gli script per rigenerarle sono in `scripts/build-*`.
- Un cambio di indirizzo o di colonne in ANNCSU ferma lo scaricamento: l'app lo dice e resta l'importazione a mano.
- `material3` è una versione alpha ereditata da Vela.
- I formati dei file hanno un numero (`ArchivioSqlite.FORMATO`, `Formato.VERSIONE`): chi lo alza deve saper leggere
  i file precedenti e aggiungere un test.
