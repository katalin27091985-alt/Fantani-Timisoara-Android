# Migrarea la API 36 (Android 16) — pași, nu încă făcută

## Starea actuală (verificată în repository)

| Componentă | Acum | Unde |
|---|---|---|
| `compileSdk` / `targetSdk` | 35 / 35 | `app/build.gradle` |
| Android Gradle Plugin (AGP) | 8.7.3 | `build.gradle` (rădăcină) |
| Gradle în workflow (fișierul local) | 8.13 | `.github/workflows/android.yml` |
| JDK | 17 | workflow |

**Nu am schimbat `compileSdk`/`targetSdk` la 36 acum**, din motivele de mai
jos. Migrarea e o schimbare separată, testată ca atare.

## De ce nu merge doar „36” în build.gradle

- AGP 8.7 suportă oficial cel mult API 35. `compileSdk 36` cere
  **AGP 8.9.1 sau mai nou** (documentația Android Developers leagă explicit
  `compileSdk = 36` de AGP 8.9.1+:
  https://developer.android.com/health-and-fitness/health-connect/get-started).
- AGP 8.9 cere **Gradle 8.11.1 sau mai nou** (tabelul oficial AGP/Gradle:
  https://developer.android.com/build/releases/about-agp — AGP 8.7 cere
  Gradle 8.9, AGP 8.9 cere Gradle 8.11.1).
- Fișierul local de workflow folosește deja Gradle 8.13, deci ar satisface
  AGP 8.9. Dacă workflow-ul de pe GitHub e încă la Gradle 8.9, el trebuie
  actualizat odată cu AGP — iar fișierul de workflow **nu poate fi împins
  prin conectorul GitHub** (GitHub App nu are permisiunea **Workflows**).
  E nevoie de acordarea permisiunii sau de editarea manuală a
  `.github/workflows/android.yml` în interfața GitHub. Același blocaj
  privește pasul `DEBUG_KEYSTORE_BASE64` din `docs/SIGNING.md`.
- Nu folosiți `android.suppressUnsupportedCompileSdk=36` ca scurtătură:
  ar ascunde exact incompatibilitatea de mai sus și ar produce un build
  nesuportat oficial.

## Pașii exacți de migrare (în ordinea aceasta)

1. **Workflow mai întâi** (permisiunea Workflows sau editare manuală):
   `gradle-version` cel puțin `8.11.1` (păstrați `8.13` din fișierul local
   dacă e deja acolo). Verificați că runnerul are platforma SDK
   `android-36` și Build-Tools 36; dacă nu, adăugați un pas de instalare
   (`android-actions/setup-android` sau `sdkmanager "platforms;android-36"
   "build-tools;36.0.0"`) înainte de build.
2. **AGP**: în `build.gradle` (rădăcină), `com.android.application` de la
   `8.7.3` la cel puțin `8.9.1` — practic, la cel mai nou patch stabil
   8.x disponibil la momentul migrării, verificat în notele de lansare
   AGP. JDK rămâne 17. Nu săriți direct la AGP 9.x în aceeași schimbare:
   e o migrare separată, cu propriile ei rupturi de compatibilitate.
3. **SDK**: în `app/build.gradle`, `compileSdk 36` și `targetSdk 36`;
   creșteți `versionCode` (și `versionName` după caz).
4. **Build de verificare în CI**: `assembleDebug` + `bundleRelease`
   trebuie să treacă ambele; descărcați artefactele și verificați
   semnăturile (debug cu noua cheie, release cu cheia de upload).
5. **Testare pe Android 16** (dispozitiv sau emulator API 36), minim:
   - pornire, hartă (tile-uri OSM), Leaflet local din `assets/vendor/`;
   - linkuri externe (Google Maps, Waze, Aquatim, Revolut, OSM/ODbL) se
     deschid în afara aplicației, nimic http/https nu se încarcă în WebView;
   - „Cea mai apropiată”: permisiunea de locație cerută la utilizare,
     refuzul nu blochează aplicația;
   - raportări comunitare (Firebase) + raportări locale persistente după
     închidere/redeschidere și după rotație (restaurare stare);
   - comportamentul Back (inclusiv predictive back, implicit pe
     Android 16 pentru aplicațiile target 36 — `onBackPressed()` e
     depreciat; dacă animația/gestul se comportă ciudat, migrarea la
     `OnBackPressedCallback` e pasul următor, separat);
   - edge-to-edge (deja impus de la target 35): bara de stare/navigare nu
     acoperă conținutul;
   - ecran mare / tabletă / pliabil: Android 16 ignoră restricțiile de
     orientare și redimensionare pe ecrane mari — manifestul nu blochează
     orientarea, dar verificați layoutul pe lățime mare;
   - offline: lista de fântâni merge fără internet; verificați și
     `navigator.onLine` după scoaterea `ACCESS_NETWORK_STATE` din manifest
     (niciun cod nativ nu-l folosea; dacă starea online/offline din pagină
     se dovedește inexactă pe Android 16, readăugați permisiunea — e o
     permisiune normală, fără dialog).
   - 16 KB page size: aplicația nu are biblioteci native proprii (doar
     WebView), deci nu ar trebui să fie afectată; confirmați în raportul
     Play Console / bundletool la încărcare.
6. **Play Store**: verificați în Play Console cerința curentă de
   `targetSdk` la momentul primei încărcări (termenul pentru API 36 a fost
   anunțat pentru 2026; dacă e deja în vigoare, prima încărcare trebuie să
   fie direct pe target 36, deci migrarea aceasta devine blocantă pentru
   publicare, nu opțională).

## Ce NU se schimbă la migrare

- Originul paginii rămâne `file:///android_asset/index.html` (fără
  WebViewAssetLoader), ca localStorage-ul existent să rămână vizibil —
  vezi comentariul din `MainActivity.java`.
- Politica de navigare WebView și semnarea (debug prin secret, release
  prin cheia de upload) rămân ca în `docs/SIGNING.md`.
