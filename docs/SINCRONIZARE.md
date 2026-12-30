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
Consecință de confidențialitate: documentele brute (uid anonim, fântână,
stare, moment) sunt lizibile de orice utilizator autentificat anonim, nu
doar agregatul afișat — descris onest în politica de confidențialitate.

Reguli îmbunătățite, pregătite dar **încă nepublicate** (lipire manuală în
consola Firebase, de către proprietar): `docs/firestore-rules.txt` păstrează
formatul de mai sus și validează în plus `fountainId` în lista celor 95 de
ID-uri cunoscute, ca să nu se poată crea raportări pentru fântâni
inexistente. La adăugarea de fântâni noi, lista din reguli trebuie
actualizată înainte de sau odată cu versiunea aplicației care le conține.

## Fluxul în aplicație (`index.html`)

1. La pornire, cu rețea: `signInAnonymously`, apoi citirea **ultimelor 2000
   de raportări** din `reports`, ordonate descrescător după `updatedAt`
   (`orderBy('updatedAt', 'desc')` + `limit(2000)`) — nu a întregii
   colecții. Documentele cu `fountainId` necunoscut (nu e printre cele 95 de
   fântâni din aplicație) sunt **ignorate** la agregare. Agregarea per
   fântână se face pe client: număr „funcționează” / „nu funcționează”, cea
   mai recentă dată. Limita de 2000 ține citirea mărginită pe măsură ce
   colecția crește; dacă raportările relevante depășesc vreodată fereastra
   asta, agregatul poate pierde raportări vechi — vezi recomandarea de
   agregare server-side de mai jos.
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
- Dacă volumul crește mult (raportările relevante apropiindu-se de fereastra
  de 2000 citită la pornire), agregarea pe client trebuie înlocuită cu
  **agregare server-side** (funcție cloud care întreține un document de
  sumar per fântână, citit de client în locul documentelor brute) și
  eventual App Check. Rămâne o recomandare viitoare, nu e implementată;
  ar reduce și expunerea documentelor brute către alți utilizatori, dacă
  regulile de citire ar fi restrânse atunci la documentul de sumar.

## Consecințe Google Play (deja reflectate în materiale)

- Politica de confidențialitate descrie raportările anonime prin Firebase,
  inclusiv lizibilitatea documentelor brute de către alți utilizatori
  autentificați anonim și procedura de ștergere prin e-mail (cu uid sau
  detaliile raportării).
- Data Safety: se colectează ID anonim de utilizator + activitate în
  aplicație (raportări), criptat în tranzit, fără partajare pentru
  publicitate/urmărire; partajarea către ceilalți utilizatori ai funcției
  comunitare e declarată prudent, cu nota de interpretare din
  `play-store/data-safety.md`.
