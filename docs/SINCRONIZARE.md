# Sincronizarea comunitară a raportărilor (pas viitor)

Acum raportările „funcționează / nu funcționează” se salvează **doar local**
(`localStorage`, cheia `fantani-reports-v1`, format
`{ "<osmId>": {status, at, source:"local"} }`). Asta e intenționat pentru
prima versiune: zero date personale, zero backend, Data Safety simplu.

## Cum se adaugă sincronizarea (fără conturi de utilizator)

Varianta recomandată: **Firebase Firestore** (plan gratuit Spark e suficient
la scara asta) sau **Supabase** (Postgres + REST).

Model de date minim:

- Colecție/tabel `reports`: `{ fountainId: number, status: "ok"|"bad",
  at: timestamp }` – fără nume, fără locație, fără identificator de dispozitiv
  persistent (cel mult un ID aleatoriu per instalare pentru rate-limit).
- Agregat citit de aplicație: pentru fiecare fântână, ultima stare +
  numărul de raportări din ultimele 30 de zile. Se poate calcula cu o
  funcție cloud sau o interogare pe ultimele N raportări.

Reguli de securitate (Firestore Rules / RLS):

- citire publică a agregatului;
- scriere doar cu câmpurile de mai sus, `status` valid, `fountainId` existent;
- limitare anti-abuz: max. X raportări/oră per IP/instalare (funcție cloud
  sau reguli + App Check).

Pași în cod (`index.html`, funcțiile `loadReports`/`saveReport` sunt deja
izolate):

1. La pornire: descarcă agregatul (cu timeout scurt; dacă eșuează, mergi pe
   datele locale – aplicația rămâne funcțională offline).
2. La raportare: salvează local imediat, apoi trimite în fundal; la eșec,
   reîncearcă la următoarea pornire (coadă în `localStorage`).
3. Afișează starea comunitară („3 raportări: funcționează, acum 2 zile”)
   separat de raportarea proprie.

## Consecințe pentru Google Play când se activează

- Politica de confidențialitate trebuie actualizată (raportări anonime
  trimise către Firebase/Supabase).
- Formularul **Data Safety** se completează din nou: se colectează
  „activitate în aplicație” (raportări), fără date personale, criptat în
  tranzit; ștergerea la cerere devine relevantă.
- Dacă se folosește Firebase, se adaugă `google-services.json` (nu e secret,
  dar se comite doar după crearea proiectului Firebase propriu).
