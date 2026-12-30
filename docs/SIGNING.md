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
