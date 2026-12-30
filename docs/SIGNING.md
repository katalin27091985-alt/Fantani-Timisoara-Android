# Semnare și publicare (upload key)

Google Play folosește **Play App Signing**: Google păstrează cheia finală de
semnare, iar tu încarci AAB-ul semnat cu o **cheie de upload** proprie.
Cheia de upload se generează o singură dată și **nu se comite niciodată în
repository** (e în `.gitignore`: `*.jks`, `*.keystore`).

## 1. Generează keystore-ul de upload (o singură dată)

Cu JDK 17 instalat:

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

- Alege parole puternice pentru keystore și cheie; notează-le într-un
  manager de parole. Fără ele nu mai poți încărca actualizări cu aceeași
  cheie (Google poate reseta cheia de upload, dar durează și cere verificări).
- Fă o copie de rezervă a fișierului `upload-keystore.jks` în afara
  calculatorului (cloud privat / stick). **Nu** îl pune în GitHub.

## 2. Secrete GitHub pentru build semnat în Actions

Repository → Settings → Secrets and variables → Actions → New repository secret:

| Secret | Valoare |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | conținutul keystore-ului codat base64: `base64 -w0 upload-keystore.jks` (Linux) sau `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))` (PowerShell) |
| `ANDROID_KEYSTORE_PASSWORD` | parola keystore-ului |
| `ANDROID_KEY_ALIAS` | aliasul cheii (ex. `upload`) |
| `ANDROID_KEY_PASSWORD` | parola cheii |

Workflow-ul `.github/workflows/android.yml` decodează keystore-ul într-un
fișier temporar pe runner și semnează AAB-ul release. Fără secrete, AAB-ul
iese nesemnat (bun doar pentru verificare locală, Play îl refuză).

## 3. Semnare locală (opțional)

```bash
export ANDROID_KEYSTORE_PATH=/cale/catre/upload-keystore.jks
export ANDROID_KEYSTORE_PASSWORD='...'
export ANDROID_KEY_ALIAS=upload
export ANDROID_KEY_PASSWORD='...'
gradle bundleRelease
# AAB: app/build/outputs/bundle/release/app-release.aab
```

## 4. Verificare înainte de încărcare

```bash
# semnătura AAB-ului (cu bundletool sau jarsigner)
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

La prima încărcare în Play Console, acceptă Play App Signing și încarcă
AAB-ul semnat cu cheia de upload. Actualizările viitoare trebuie semnate cu
aceeași cheie de upload și cu `versionCode` mai mare.

## 5. Cheia DEBUG: vechea cheie e compromisă, cea nouă stă doar ca secret

Vechea cheie de semnare debug era **publică**: încorporată base64 în
`app/build.gradle` și comisă ca `debug.keystore` în repository (cu excepția
`!debug.keystore` în `.gitignore`). Oricine a avut acces la repository o are,
deci e **compromisă** și nu mai trebuie folosită niciodată — nici măcar
pentru teste, pentru că un APK semnat cu ea ar putea fi confundat cu un
build oficial de test. Ambele copii au fost scoase din repository
(blocul base64 din `app/build.gradle`, excepția din `.gitignore` și
fișierul `debug.keystore`). Istoricul Git vechi o conține în continuare,
de aceea rotirea cheii, nu ștergerea, e remediul.

Noua cheie debug (PKCS12, alias `androiddebugkey`, parole standard
`android`, valabilitate ~27 de ani) **nu se comite**. Ea ajunge în build
doar prin una din căile de mai jos; fără ea, build-ul folosește semnarea
debug implicită Android și nu eșuează (doar semnătura diferă între mașini).

### 5.1. În GitHub Actions (calea recomandată)

1. Repository → Settings → Secrets and variables → Actions →
   New repository secret:
   - Name: `DEBUG_KEYSTORE_BASE64`
   - Value: conținutul base64 al noii chei debug (o singură linie, fără
     spații). Valoarea se ia din copia locală păstrată în afara
     repository-ului, niciodată dintr-un fișier comis.
2. Workflow-ul `.github/workflows/android.yml` (jobul `build-debug`, pasul
   „Decode debug keystore") decodează secretul, **doar dacă există și nu pe
   `pull_request`**, în `debug.keystore` la rădăcina repository-ului —
   adică `../debug.keystore` față de modulul `app/`, unde îl caută
   `app/build.gradle` — și setează `DEBUG_KEYSTORE_PATH`. Fișierul decodat
   e acoperit de `*.keystore` din `.gitignore`, deci nu poate fi comis din
   greșeală de pe runner (oricum runnerul e efemer).
3. Jobul `build-release` (secretele de upload) nu rulează deloc pe
   `pull_request`, ca secretele de semnare să nu fie expuse codului dintr-un
   PR. `permissions: contents: read` rămâne.

> Notă: fișierul de workflow nu poate fi împins prin conectorul GitHub
> folosit până acum (lipsește permisiunea **Workflows** a GitHub App).
> Până la acordarea permisiunii sau editarea manuală a
> `.github/workflows/android.yml` în interfața GitHub, workflow-ul de pe
> GitHub rămâne cel vechi, iar secretul `DEBUG_KEYSTORE_BASE64` nu are
> efect acolo. Vezi și `docs/API36.md`.

### 5.2. Local (opțional)

```bash
export DEBUG_KEYSTORE_PATH=/cale/in-afara-repository-ului/debug.keystore
gradle assembleDebug
```

Sau pune fișierul ca `debug.keystore` la rădăcina repository-ului
(`../debug.keystore` față de `app/`): e ignorat de git, dar verifică cu
`git status` că nu apare ca fișier nou înainte de orice commit.

### 5.3. Dezinstalare unică pe telefon (semnătură nouă)

Prima versiune de test semnată cu noua cheie debug **nu se poate instala
peste** versiunea veche semnată cu cheia publică: Android refuză
actualizarea cu semnătură diferită. E nevoie, o singură dată, de:

1. Dezinstalează vechea versiune de test de pe telefon.
2. Instalează noul APK debug.

Consecințe: **raportările locale** (cele salvate doar pe telefon, în
localStorage) și setările locale (temă, limbă) **se pierd la dezinstalare**.
**Raportările comunitare rămân în Firebase** și reapar după reinstalare.
După această dezinstalare unică, actualizările următoare merg normal, cât
timp secretul `DEBUG_KEYSTORE_BASE64` rămâne același.
