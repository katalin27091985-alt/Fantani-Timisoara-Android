# Fântâni Timișoara 💧

Aplicație Android care arată fântânile cu apă potabilă din Timișoara pe hartă,
cu căutare după stradă/cartier, fântâna cea mai apropiată, rută prin
Google Maps/Waze și raportarea stării (funcționează / nu funcționează).

## Starea actuală (30 decembrie 2026)

- ✅ Aplicația completă este în `app/src/main/assets/index.html` (autonomă,
  ~31 KB): hartă Leaflet + OpenStreetMap cu clustering, listă căutabilă,
  sortare după distanță, buton „Cea mai apropiată”, detalii per fântână,
  rută externă, raportare stare locală + comunitară (Firebase anonim), mod întunecat.
  Lista funcționează și offline; harta are nevoie de internet (tile-uri OSM).
- ✅ **8 limbi**: română (implicită), engleză, germană, maghiară, franceză,
  italiană, spaniolă și ucraineană — selector 🌐 în antet, alegerea se
  salvează în `localStorage` (`fantani-lang`); la prima deschidere limba se
  alege după `navigator.language` dacă e una dintre cele 8, altfel română.
  Toate textele interfeței sunt traduse, inclusiv cei 10 parametri Aquatim,
  etichetele tabelului de calitate și mesajele; numele proprii (străzi,
  cartiere, locații Aquatim) rămân netraduse.
- ✅ Date reale: **95 de fântâni** cu apă potabilă din Timișoara, extrase din
  OpenStreetMap la 30.12.2026 (`amenity=drinking_water` / `man_made=water_tap`),
  cu adrese aproximative (cea mai apropiată stradă) și cartier, obținute prin
  Nominatim. Copia datelor: `docs/fantani-date.json`.
- ✅ Înveliș Android WebView (`ro.timisoara.fantani`), permisiune de locație
  cerută doar la utilizare, pictogramă adaptivă, `targetSdk 36`
  (cerința Google Play din 31 august 2026), `minSdk 23`, versiune 1.0.0 (2).
- ✅ GitHub Actions (`.github/workflows/android.yml`) construiește APK debug
  + AAB release la fiecare push pe `main`. AAB-ul iese **semnat** doar dacă
  secretele de semnare sunt setate (vezi `docs/SIGNING.md`); altfel nesemnat,
  doar pentru verificare.
- ✅ **Sincronizarea comunitară a raportărilor e activă** (Firebase,
  proiect `fantani-timisoara-161a8`): autentificare anonimă, fără conturi
  și fără date personale; raportările sunt văzute de toți utilizatorii,
  cu stare dominantă după majoritate (la egalitate decide cea mai recentă).
  Offline, raportările rămân locale (`localStorage`) și se sincronizează
  la următoarea pornire cu rețea. Detalii: `docs/SINCRONIZARE.md`.
- ⏳ Publicarea în Google Play: vezi materialele pregătite (descrieri,
  politică de confidențialitate, Data Safety, checklist) și `docs/SIGNING.md`.

## Date și licență

Datele despre fântâni: © contribuitorii
[OpenStreetMap](https://www.openstreetmap.org/copyright), licența
[ODbL](https://opendatacommons.org/licenses/odbl/). Atribuirea apare și în
aplicație. Adresele sunt aproximative; unele fântâni pot fi închise sezonier
sau pentru întreținere – verifică apa înainte de consum.

Calitatea apei: [Aquatim – Fântâni publice forate Timișoara](https://aquatim.ro/informa%C8%9Bii-utile/calitatea-apei/f%C3%A2nt%C3%A2ni-publice-forate-timi%C8%99oara/),
PDF semestrul I 2026 (`fpf-timisoara-2026-sem-i.pdf`); apa e analizată de
DSP Timiș și Laboratorul Control Calitate Apă Aquatim. PDF-ul conține 95 de
fântâni testate; **60 sunt potrivite** cu fântânile din aplicație: 42 după
nume/adresă și 18 geografic (locația Aquatim geocodată prin Nominatim,
potrivire acceptată doar la ≤150 m de o fântână fără date Aquatim, unică —
a doua cea mai apropiată semnificativ mai departe — și fără conflicte;
marcate în date cu `matchMethod: "geografic"` și în interfață cu nota
„Potrivire aproximativă după locație”). Fântânile potrivite afișează
parametrii (bacterii coliforme, enterococi, E. coli, amoniu, duritate
totală, nitrați, nitriți, oxidabilitate, pesticide, turbiditate) cu limite
CMA și indicator conform/neconform. Rezultatele sunt semestriale, nu în
timp real. Restul de 35 de fântâni din aplicație afișează „Fără date
Aquatim pentru această fântână”, cu link la pagina oficială; cele 35 de nume
Aquatim rămase nepotrivite nu au trecut pragul prudent (locație negăsită în
Nominatim, distanță >150 m sau potrivire ambiguă, ex. Ion Creangă,
Electrotimiș, Parc Măslinului).

Verificare neconformități (30 decembrie 2026): dintre cele 60 de fântâni cu
date Aquatim integrate, **niciuna nu are vreun parametru în afara limitelor
CMA** în raportul ian–iun 2026 (bacterii coliforme, enterococi și E. coli = 0
peste tot; amoniu ≤0,10 mg/l față de CMA 0,50; duritate totală 7–21 °G față
de minim 5; nitrați 1 mg/l față de 50; nitriți ≤0,04 mg/l față de 0,50;
oxidabilitate ≤1,7 mg O2/l față de 5; pesticide <0,1 µg/l față de 0,50;
turbiditate ≤2,2 NTU față de maxim 5). Aplicația are filtrul „⚠ Neconforme
Aquatim” și insigna „⚠ Neconformă Aquatim”, care se activează automat dacă un
raport viitor aduce valori peste limite; deocamdată filtrul afișează mesajul
că nu există fântâni neconforme dintre cele verificate în aplicație.

Actualizarea datelor Aquatim e automată pentru utilizatori: aplicația
descarcă la pornire `data/aquatim.json` din acest depozit public
(raw.githubusercontent.com), îl validează și îl folosește dacă e mai nou
decât datele curente, cu copie salvată local pentru offline și datele
înglobate ca fallback inițial. La un raport semestrial nou e suficient un
push cu `data/aquatim.json` actualizat — procedura completă e în
`docs/AQUATIM-ACTUALIZARE.md`.

Actualizarea datelor despre fântâni: interogare Overpass pentru Timișoara
(`amenity=drinking_water` + `man_made=water_tap`), reverse geocoding Nominatim
(max. 1 cerere/secundă), apoi înlocuirea tabloului `FOUNTAINS` din
`index.html` și a copiei `docs/fantani-date.json`.

## Structură

```
app/src/main/assets/index.html        aplicația web (date incluse)
app/src/main/java/ro/timisoara/fantani/MainActivity.java
app/src/main/res/                     pictogramă adaptivă, temă, șiruri
app/build.gradle                      compileSdk/targetSdk 36, semnare din env
.github/workflows/android.yml         build APK debug + AAB release
docs/                                 semnare, sincronizare, date
```

## Build local

Necesită JDK 17 și Gradle 8.13 (sau Android Studio):

```bash
gradle assembleDebug      # APK de test
gradle bundleRelease      # AAB (semnat doar cu variabilele din docs/SIGNING.md)
```

## Semnare debug (test)

APK-ul de test e semnat cu un keystore debug propriu (PKCS12, alias
`androiddebugkey`, parole standard „android”) care **nu mai e în
repository**: vechea cheie, încorporată base64 în `app/build.gradle` și
comisă ca `debug.keystore`, era publică, deci compromisă, și a fost
rotită. Noua cheie ajunge în build doar din secretul GitHub
`DEBUG_KEYSTORE_BASE64` (decodat de workflow în `debug.keystore` la
rădăcina repository-ului) sau local prin `DEBUG_KEYSTORE_PATH`; fără ea,
build-ul folosește semnarea debug implicită Android. Astfel semnătura e
identică la fiecare compilare CI și actualizările se instalează peste
versiunea existentă. **Acest keystore e DOAR pentru debug/test, niciodată
pentru Play Store** – publicarea folosește upload key-ul separat, din
secrete (vezi `docs/SIGNING.md`). Trecerea de la versiunea semnată cu
vechea cheie publică cere dezinstalarea o singură dată a versiunii vechi
(raportările locale se pierd, cele comunitare rămân în Firebase).
