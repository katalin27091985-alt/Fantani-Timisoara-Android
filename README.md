# Fântâni Timișoara – Android

Aplicație Android bazată pe WebView, cu interfață locală HTML.

## Stare actuală
- Proiectul Android și fluxul GitHub Actions pentru APK debug există.
- Fluxul de compilare a reușit anterior pentru versiunea de bază.
- Codul nativ Android a fost actualizat pentru a cere permisiunea de localizare numai când pagina solicită geolocația și pentru a returna corect rezultatul către WebView.
- **Atenție:** pagina HTML originală cu harta și cele 98 de fântâni nu este încă integrată în repository; fișierul curent este provizoriu.
- Firebase/Firestore nu este configurat. Sincronizarea comunitară între utilizatori nu este activă.
- APK-ul anterior este doar o versiune tehnică de test și nu trebuie considerat aplicația finală.

## Compilare
În fila Actions, workflow-ul „Build APK” generează un APK debug și îl publică drept artefact.
