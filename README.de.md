# Etmal

**Eine analoge 24-Stunden-Uhr als Android-Widget.** 0 Uhr unten, 12 Uhr oben, ein Umlauf des Zeigers pro Tag. Das Zifferblatt ist tagsüber hell und nachts dunkel, nach dem echten Sonnenstand an einem Ort deiner Wahl.

*English: [README.md](README.md)*

<p>
  <img src="docs/images/dial-winter.png" width="240" alt="Etmal-Zifferblatt im Winter um 14:30: obere Hälfte hell für den Tag, untere dunkel für die Nacht">
  <img src="docs/images/dial-time-date.png" width="240" alt="Etmal-Zifferblatt mit Uhrzeit und Datum">
  <img src="docs/images/dial-yellow.png" width="240" alt="Etmal-Zifferblatt mit gelber Akzentfarbe und Kontur">
</p>

*Etmal* ist seemännisch für einen Zeitraum von 24 Stunden.

## Funktionen

- **24-Stunden-Zifferblatt:** ein Zeiger, der sich einmal am Tag dreht. So sieht man auf einen Blick, wie viel vom Tag noch übrig ist.
- **Tageslicht auf dem Zifferblatt:** Sonnenaufgang, Sonnenuntergang und Dämmerung für eine von rund 60 Städten oder eigene Koordinaten. Die Berechnung läuft auf dem Gerät. Ein klassisches Zifferblatt ohne Sonnenstand gibt es auch.
- **Eigener Stil:** Akzentfarbe (Palette, Farbtafel oder Hex-Code), Kontur bei schwachem Kontrast, Randmarkierung für die genaue Zeit, Zeigerfarbe.
- **Anzeigen:** eigener Schriftzug, Uhrzeit oder Datum. Sie können dem Zeiger ausweichen.
- **Tippzonen:** Antippen der oberen oder unteren Hälfte öffnet die Uhr-App, den Kalender oder eine beliebige andere App.
- **Live-Vorschau** beim Einrichten, mit Lupe für die Details.
- **Größe frei wählbar**, auch auf dem Sperrbildschirm (wo der Startbildschirm das unterstützt), Einstellungsseite hell und dunkel.
- Deutsch und Englisch, folgt dem Handy oder lässt sich in der App umstellen.

## Datenschutz

Etmal sammelt keine Daten. Die App hat keinen Internetzugriff und fragt nicht nach deinem Standort. Alle Einstellungen bleiben auf deinem Gerät.

## Installieren

1. `etmal-<version>.apk` unter [Releases](https://github.com/betuloO/etmal/releases) auf dem Handy herunterladen und öffnen. Android fragt, ob der Browser oder Dateimanager Apps installieren darf.
2. Startbildschirm lange drücken, **Widgets** wählen und **Etmal** auf den Startbildschirm ziehen. Einstellungen wählen und **Fertig** tippen.
3. Die App **Etmal** einmal öffnen und **Wecker & Erinnerungen** erlauben. Ohne diese Erlaubnis aktualisiert Android das Widget unter Umständen nur etwa alle 10 Minuten.

Benötigt Android 8.0 oder neuer.

**Akku-Sparfunktionen:** Manche Handys stoppen Apps im Hintergrund, dann bleibt das Widget stehen. In dem Fall die Akkunutzung von Etmal auf „Nicht eingeschränkt“ stellen (die Etmal-App hat dafür einen Knopf). Bei Samsung Etmal zusätzlich unter „Apps nie in Standby“ eintragen.

### Berechtigungen

| Berechtigung | Wozu |
|---|---|
| Wecker & Erinnerungen (`SCHEDULE_EXACT_ALARM`) | damit der Zeiger zu jeder vollen Minute weiterrückt |
| Beim Start ausführen (`RECEIVE_BOOT_COMPLETED`) | damit der Minutentakt nach einem Neustart weiterläuft |

## Einstellungen

- **Sonnenstand:** aus (klassisch), eine Stadt oder eigene Koordinaten wie `48.8584, 2.2945`. Mit einem Namen bleibt der Ort für alle Widgets in der Liste (und lässt sich wieder entfernen). Neue Widgets starten mit einer Stadt in deiner Zeitzone, sofern die Liste eine hat.
- **Anzeige oben / unten:** aus, Schriftzug (bis 8 Zeichen), Uhrzeit oder Datum. Wahlweise weicht die Anzeige dem Zeiger aus.
- **Randmarkierung:** Strich, Punkt, Dreieck oder aus, in Größen von 0,5× bis 2×.
- **Kontur:** Auto (nur bei schwachem Kontrast), an oder aus, mit einstellbarer Stärke.
- **Akzentfarbe:** 10 Palettenfarben, bis zu 4 eigene Farben oder ein Hex-Code. Bei schwachem Kontrast erscheint ein Hinweis.
- **Zeigerfarbe:** von Weiß bis zur Akzentfarbe.
- **Antippen:** obere und untere Hälfte getrennt.

## Selbst bauen

Nötig sind JDK 17 und das Android SDK (Plattform 34).

```sh
./gradlew testDebugUnitTest assembleDebug
```

Die APK liegt dann in `app/build/outputs/apk/debug/`. Aufbau des Codes, Signieren, Tests und das Hilfsskript `tools/build_apk.py` beschreibt [docs/OVERVIEW.md](docs/OVERVIEW.md) (Englisch).

## Lizenz

Copyright © 2026 betuloO

Etmal ist freie Software: Du kannst sie unter den Bedingungen der GNU General Public License, wie von der Free Software Foundation veröffentlicht, weitergeben und/oder verändern, entweder gemäß Version 3 der Lizenz oder (nach deiner Wahl) jeder späteren Version. Siehe [LICENSE](LICENSE).
