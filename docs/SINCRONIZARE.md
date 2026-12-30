# Sincronizarea comunitară a raportărilor (Firebase, activă)

Raportările „funcționează / nu funcționează” sunt **comune tuturor
utilizatorilor**, fără conturi și fără date personale. Local rămân salvate
în `localStorage` (cheia `fantani-reports-v1`, format
`{ "<osmId>": {status, at, source:"local"} }`), ca aplicația să funcționeze
și offline.

## Arhitectură

- **Proiect Firebase**: `fantani-timisoara-161a8` (plan gratuit Spark),
  creat de dezvoltator la 30 decembrie 2026. Configurația web publică e în
  `index.html` (`FIREBASE_CONFIG`); nu e secretă — securitatea e dată de
  regulile Firestore. **Fără Analytics** (`getAnalytics` nu e inițializat).
- **Autentificare anonimă** (Firebase Authentication, cu auto clean-up
  activat): fiecare dispozitiv primește automat un `uid` aleatoriu,
  invizibil pentru utilizator. Nu se cere nume, e-mail sau parolă.
- **Firestore** (production mode), colecția `reports`, câte un document per
  utilizator și fântână:
  `reports/{fountainId}_{uid} = {fountainId: string, uid, status: bool,
  updatedAt: serverTimestamp}`. Nimic altceva: fără locație, fără nume,
  fără identificator de dispozitiv.
- **SDK**: Firebase JS modular 13.5.1, încărcat lazy/async de pe CDN-ul
  oficial `https://www.gstatic.com/firebasejs/13.5.1/`
  (`firebase-app.js`, `firebase-auth.js`, `firebase-firestore-lite.js`),
  prin `import()` dinamic, cu `try/catch`. Dacă SDK-ul nu se încarcă
  (offline, CDN blocat), aplicația rămâne pe raportările locale și
  reîncearcă la evenimentul `online`.

## Reguli Firestore publicate

Permit doar: citirea colecției `reports` de către utilizatori autentificați
(anonim); crearea/actualizarea propriului document
(`reportId == fountainId + '_' + uid`, `uid == request.auth.uid`), cu
câmpurile exacte `fountainId` (string), `uid`, `status` (bool),
`updatedAt == request.time` (serverTimestamp). Ștergerea e interzisă, la fel
orice altceva. Consecință în interfață: raportarea nu se mai șterge la
apăsare repetată pe același buton, ci se schimbă cu celălalt buton.

## Fluxul în aplicație (`index.html`)

1. La pornire, cu rețea: `signInAnonymously`, apoi citirea tuturor
   documentelor din `reports` (sunt puține) și agregarea per fântână:
   număr „funcționează” / „nu funcționează”, cea mai recentă dată.
2. Afișare în detaliile fântânii (și în cardurile din „Arată toate”), în
   toate cele 8 limbi: ex. „✔ Funcționează — raportat de 3 utilizatori,
   ultima raportare azi”; la raportări contradictorii se arată ambele
   numere. **Starea dominantă = majoritatea; la egalitate decide raportarea
   cea mai recentă.**
3. Butoanele salvează local și scriu în Firestore, cu actualizare
   optimistă a afișării. Dacă scrierea eșuează (offline), raportarea
   rămâne locală și se retrimite la următoarea pornire cu rețea: la
   încărcare, raportările locale lipsă/diferite sau mai noi decât cele din
   cloud pentru același `uid` se rescriu.
4. Filtrul „Raportate funcționale” include fântânile a căror stare
   comunitară dominantă e „funcționează” sau pe care utilizatorul le-a
   raportat local funcționale. Insigna de pe card arată starea dominantă
   comunitară, altfel raportarea locală.

## Administrare

- Consola: https://console.firebase.google.com → proiectul
  `fantani-timisoara-161a8` → Firestore Database → colecția `reports`
  (vizualizare/ștergere manuală a documentelor abuzive, ca proprietar).
- Reguli: Firestore → Rules. Nu relaxa regulile fără motiv: ele sunt
  singura barieră anti-abuz (un document per utilizator și fântână).
- Limite plan gratuit Spark: suficiente la scara asta (citiri/scrieri
  zilnice mult peste nevoile unei aplicații locale).
- Atenție: auto clean-up șterge conturile anonime mai vechi de 30 de zile
  de inactivitate; un dispozitiv care revine după aceea primește un `uid`
  nou, deci raportarea lui veche rămâne numărată separat. Acceptabil la
  această scară; documentele vechi pot fi curățate manual din consolă.
- Dacă volumul crește mult (mii de raportări), citirea întregii colecții
  la pornire trebuie înlocuită cu un agregat (funcție cloud / document de
  sumar) și eventual App Check.

## Consecințe Google Play (deja reflectate în materiale)

- Politica de confidențialitate descrie raportările anonime prin Firebase.
- Data Safety: se colectează ID anonim de utilizator + activitate în
  aplicație (raportări), fără partajare cu terți pentru publicitate,
  criptat în tranzit; vezi `play-store/data-safety.md`.
