# Actualizarea datelor Aquatim

Datele de calitate a apei din aplicație se actualizează **fără o versiune
nouă de aplicație**: aplicația descarcă la pornire (cu rețea) fișierul
`data/aquatim.json` din acest depozit public, de pe
`https://raw.githubusercontent.com/katalin27091985-alt/Fantani-Timisoara-Android/main/data/aquatim.json`.
Dacă fișierul e mai nou decât datele curente (perioadă mai târzie sau
`generatedAt` mai recent), aplicația îl validează, îl salvează în
`localStorage` (cheia `fantani-aquatim-v1`) ca ultimă copie bună și îl
folosește. Fără rețea folosește copia salvată, iar dacă nu există nici
aceea, datele înglobate în `app/src/main/assets/index.html` (fallback
inițial). Un fișier invalid e ignorat, aplicația nu se blochează.

Deci, la un raport Aquatim nou, e suficient un **push cu
`data/aquatim.json` actualizat**; utilizatorii primesc datele noi la
următoarea pornire cu internet.

## Unde apare raportul nou

- Pagina oficială: <https://aquatim.ro/informa%C8%9Bii-utile/calitatea-apei/f%C3%A2nt%C3%A2ni-publice-forate-timi%C8%99oara/>
  („Fântâni publice forate Timișoara”) — acolo se publică semestrial
  (sem. I / sem. II) PDF-ul cu rezultatele analizelor DSP Timiș și ale
  Laboratorului Control Calitate Apă Aquatim.
- Raportul curent folosit: sem. I 2026 (ian–iun 2026),
  <https://aquatim.ro/media/2131/fpf-timisoara-2026-sem-i.pdf> —
  95 de fântâni testate, câte 10 parametri fiecare.

Verificarea unui raport nou se face periodic (de exemplu lunar) pe
pagina de mai sus: dacă PDF-ul semestrial e mai nou decât `period` din
`data/aquatim.json`, se urmează procedura de mai jos.

## Structura `data/aquatim.json`

```json
{
  "version": 1,
  "period": {"id": "2026-S1", "start": "2026-01", "end": "2026-06", "labelRo": "ian–iun 2026"},
  "sourceUrl": "https://aquatim.ro/media/2131/fpf-timisoara-2026-sem-i.pdf",
  "sourcePageUrl": "https://aquatim.ro/informa%C8%9Bii-utile/calitatea-apei/f%C3%A2nt%C3%A2ni-publice-forate-timi%C8%99oara/",
  "generatedAt": "2026-12-30T21:24:38Z",
  "limits": { "Amoniu": {"type": "max", "value": 0.5, "display": "0,50", "unit": "mg/l", "unitKey": "unitMg"}, "...": {} },
  "fountains": {
    "<id OSM al fântânii din aplicație>": {
      "name": "Dej",
      "matchMethod": "nume",
      "values": {"Bacterii coliforme": "0", "...": "..."}
    }
  }
}
```

- `period.start` / `period.end`: `AAAA-LL`; perioada afișată în
  aplicație se formatează din ele în fiecare dintre cele 8 limbi.
- `sourceUrl`: linkul PDF-ului raportului (trebuie să fie pe
  `https://aquatim.ro/`, altfel aplicația respinge fișierul); apare ca
  link „PDF <perioadă>” în detaliile fântânii.
- `generatedAt`: momentul generării (UTC, ISO 8601). La aceeași
  perioadă, o corectură se publică mărind `generatedAt`.
- `limits`: limitele CMA per parametru (`type`: `exact` / `min` /
  `max`, `value` numeric, `display` opțional pentru afișare).
  Aplicația le folosește pentru marcarea conform/neconform; dacă
  lipsesc, folosește limitele înglobate.
- `fountains`: doar fântânile potrivite, cheie = `id`-ul OSM din
  aplicație. `matchMethod`: `nume` sau `geografic` (cu
  `matchDistanceM`). `values`: toți cei 10 parametri, ca text în
  formatul din PDF (virgulă zecimală, `<` păstrat, ex. `"<0,10"`).

Validarea din aplicație respinge fișierul dacă: structura/perioada/
sursa sunt greșite, o fântână nu are toți cei 10 parametri cu valori
numerice, metoda de potrivire e necunoscută sau mai puțin de 30 de
fântâni din fișier se potrivesc cu fântâni cunoscute din aplicație.

## Procedura la raport nou

1. **Descarcă PDF-ul** semestrial nou de pe pagina Aquatim de mai sus
   și notează perioada (sem. I = ian–iun, sem. II = iul–dec) și URL-ul.
2. **Extrage valorile**: tabelul din PDF are 95 de fântâni × 10
   parametri (Bacterii coliforme, Enterococi, Escherichia coli, Amoniu,
   Duritate totală, Nitrați, Nitriți, Oxidabilitate, Pesticide,
   Turbiditate) plus limitele CMA. Extrage programatic (ex. `pdftotext`
   / parsare tabel) și verifică manual câteva rânduri față de PDF.
   Păstrează valorile ca text, cu virgulă zecimală și `<` unde e cazul.
3. **Potrivește fântânile** Aquatim cu cele 95 din aplicație
   (`docs/fantani-date.json`), prudent, ca până acum:
   - întâi după **nume/adresă** (fără diacritice, inclusiv aliasuri
     certe), `matchMethod: "nume"`;
   - apoi **geografic**: geocodează numele rămase (Nominatim, max.
     1 cerere/secundă) și acceptă potrivirea doar dacă fântâna din
     aplicație fără date Aquatim e la **≤150 m**, potrivirea e unică
     (a doua cea mai apropiată semnificativ mai departe) și nu există
     conflict (două nume Aquatim pentru aceeași fântână — câștigă
     distanța cea mai mică). Marchează `matchMethod: "geografic"` +
     `matchDistanceM`; în aplicație apare nota „potrivire aproximativă
     după locație”.
   - **Nu atribui la ghici**: numele peste prag sau ambigue rămân
     nepotrivite (în sem. I 2026: 60 potrivite = 42 nume + 18
     geografic, 35 nepotrivite).
4. **Regenerează cele trei locuri cu date**, ca să rămână sincronizate:
   - `data/aquatim.json` — fișierul descărcat de aplicație (structura
     de mai sus, `generatedAt` = acum);
   - `docs/fantani-date.json` — lista completă a celor 95 de fântâni,
     cu obiectul `aquatim` (nume, perioadă, valori, metodă) la cele
     potrivite;
   - fallback-ul înglobat din `app/src/main/assets/index.html`
     (constanta `FOUNTAINS` + metadatele `aquatimData.current`:
     perioadă, `sourceUrl`, `generatedAt`) — ca instalările noi,
     offline, să pornească de la datele cele mai recente.
5. **Verifică** înainte de push:
   - JSON valid (`python3 -m json.tool data/aquatim.json`);
   - 95 de fântâni în aplicație, ID-uri unice; fiecare fântână
     potrivită are 10/10 parametri; niciun nume Aquatim folosit de
     două ori; fiecare fântână are cel mult un set Aquatim;
   - sintaxa JS (`node --check` pe scriptul extras din `index.html`)
     și paritatea cheilor i18n în cele 8 limbi;
   - **neconforme**: calculează parametrii în afara limitelor CMA
     (duritate: minim 5 °G; restul: maxime; bacterii/enterococi/
     E. coli: 0). Dacă apar fântâni neconforme, filtrul „⚠ Neconforme
     Aquatim” și insigna se activează automat — anunță utilizatorul.
6. **Push** pe `main` (cel puțin `data/aquatim.json`; ideal împreună
   cu `docs/fantani-date.json` și `index.html`). Nu e nevoie de build
   sau de versiune nouă în Play Store pentru ca utilizatorii să vadă
   datele noi — doar pentru fallback-ul înglobat, la următoarea
   versiune publicată din alte motive.
7. **Verifică după push**: deschide URL-ul raw de mai sus și confirmă
   că servește fișierul nou; pornește aplicația cu internet și
   verifică perioada afișată în detaliile unei fântâni verificate.
