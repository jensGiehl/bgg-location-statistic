# Rundenbuch

Rundenbuch erzeugt aus den BoardGameGeek-Plays eines Benutzers eine mobile Statistik-Website. Die Startseite `target/pages/index.html` verlinkt Spielorte mit mindestens zwei verschiedenen Spieltagen, deren letzte Partie weniger als ein Jahr zurückliegt. Jeder dieser Orte hat einen eigenen Bericht mit Kreisdiagramm, Spieletabelle, Spielrunde und Chronik. Für jedes Spiel am jeweiligen Ort gibt es eine Detailseite mit Bestwerten, Chronik, Dauerstatistiken und Links zu den protokollierten Partien auf BoardGameGeek. Das Generierungsdatum steht im Footer jeder Seite.

Die UTF-8-Ausgabe lässt sich direkt im Browser öffnen. Alle Seiten nutzen eine gemeinsame CSS-Datei mit Bootstrap aus dem WebJar. Spielcover lädt der Browser von BoardGameGeek. Beim Kopieren der Website den gesamten Ausgabeordner mit `assets/` und `orte/` übernehmen.

## Auf GitHub Pages veröffentlichen

1. Unter **Settings → Pages → Build and deployment → Source** die Option **GitHub Actions** auswählen.
2. Unter **Settings → Secrets and variables → Actions → Repository secrets** das Secret `BGG_API_KEY` anlegen. Den API-Token erhältst du über deine registrierte Anwendung bei [BoardGameGeek](https://boardgamegeek.com/applications).
3. Das Projekt auf `main` oder `master` pushen. Der Workflow **Rundenbuch veröffentlichen** baut und testet die Anwendung, erzeugt die Seite und veröffentlicht sie. Die URL steht beim erfolgreichen Deployment unter **Environments → github-pages**.

Der Workflow ist jeden Freitag für **05:17 Uhr deutscher Ortszeit** (`Europe/Berlin`) auf dem Standardbranch geplant. Der Zeitplan verwendet denselben Build und dasselbe Deployment wie ein Push. Über **Actions → Rundenbuch veröffentlichen → Run workflow** lässt er sich manuell starten. Ein fehlgeschlagener BGG-Abruf stoppt den Build vor dem Deployment. [GitHub-Dokumentation zum Zeitplan](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule)

| Actions-Secret | Verwendung |
| --- | --- |
| `BGG_API_KEY` | Erforderlicher API-Token für den Generator |
| `BGG_USERNAME` | Optionaler BGG-Benutzer, standardmäßig `JensG` |
| `BGG_CONFIG_JSON` | Optionale Spring-Konfiguration für Spieler- und Ortsnamen sowie die Ausschlussliste |

In `src/main/resources/application.yaml` stehen die Mappings `bgg.names` und `bgg.locations`. So erscheint `Frankenthal (bei uns)` als **🏠 Home** und `Remote` als **Boardgamearena**. Auf der Übersicht stehen abweichende Originalnamen aus BoardGameGeek in kleiner Schrift unter dem Anzeigenamen. Weitere Mappings können über `BGG_CONFIG_JSON` ergänzt werden. Die eckigen Klammern erhalten Leerzeichen, Großschreibung und Satzzeichen im Originalnamen.

`bgg.most-plays-excluded-names` enthält die Anzeigenamen, die bei **Meiste gespielte Partien** übersprungen werden. Standardmäßig sind das `Jens` und `Anonymous player`. Für **Meiste Siege** gilt `bgg.most-wins-excluded-names` mit `Anonymous player` als Vorgabe. Eine Liste in `BGG_CONFIG_JSON` ersetzt die jeweilige Vorgabe.

```json
{"bgg":{"names":{"[Jens G.]":"Jens"},"locations":{"[Alter Spieleclub]":"Spieleclub"},"most-plays-excluded-names":["Jens","Anonymous player","Gast"],"most-wins-excluded-names":["Anonymous player","Gast"]}}
```

## Lokal bauen und ausführen

Der Generator verwendet JDK 27, Maven 3.9 und Spring Boot 4.2. Der Workflow installiert den BGG-Client aus dem festgelegten Release-Commit. Lokal genügt dieser Schritt einmalig mit JDK 21 als `JAVA_HOME`. [bggClient 1.0.6](https://github.com/jensGiehl/bggClient/tree/706748ad23212c313f46d47944d27f27eab30c50)

```sh
git clone --branch v1.0.6-6 --depth 1 https://github.com/jensGiehl/bggClient.git vendor/bgg-client
mvn -B -ntp -f vendor/bgg-client/pom.xml install -DskipTests -Dmaven.javadoc.skip=true
```

Anschließend JDK 27 für Maven und `java` auswählen. `mvn clean verify` führt die Integrationstests mit einer lokalen XML-Testquelle aus und leert die vorherige Ausgabe in `target`. Zum Erzeugen der Website muss `BGG_API_KEY` in der Umgebung gesetzt sein.

```sh
mvn -B -ntp clean verify
java -jar target/bgg-location-overview.jar
```

Alle Einstellungen lassen sich als Spring-Boot-Parameter übergeben. `bgg.output` gibt die Datei für die Startseite an. Die Ortsberichte, Spielseiten und gemeinsamen Dateien für Gestaltung und Tabellensortierung landen in Unterordnern daneben. Der folgende Aufruf funktioniert in Bash und PowerShell.

```sh
java -jar target/bgg-location-overview.jar --bgg.username=JensG "--bgg.names.[Jens G.]=Jens" "--bgg.locations.[Frankenthal (Jochen)]=Frankenthal (Ellen & Jochen)" --bgg.output=target/pages/index.html
```

## Was gezählt wird

- Der Generator liest alle Play-Seiten und gruppiert die Partien nach dem gemappten Ortsnamen. Mehrere Originalnamen mit demselben Ziel bilden einen gemeinsamen Ort. Partien ohne Ort werden unter **Ohne Ortsangabe** zusammengefasst. Die Ortsfilter gelten für diese Gruppen am Tag der Generierung in der Zeitzone `Europe/Berlin`.
- Jeder Ortsbericht zeigt den ersten und letzten Spieltag sowie die Zeitspanne dazwischen. Mehrere Einträge am selben Datum zählen als ein Spieltag.
- Auf der Ortskarte und im Ortsbericht steht unter **Längste Partie** der Spieltitel mit der erfassten Dauer. Liegt eine BGG-Partie-ID vor, führt der Spieltitel direkt zum Partieprotokoll auf BoardGameGeek. Für den Bestwert zählen nur Einträge mit genau einer Partie und positiver Dauer. Bei Gleichstand erscheint die jüngste Partie, bei gleichem Datum der alphabetisch erste Titel. Gibt es keine Einzelpartie mit Zeitangabe, entfällt die Angabe.
- In der Spieleliste und im Jahresverlauf lässt sich jede Spalte über ihre Überschrift auf- oder absteigend sortieren. Die aktive Spalte ist hervorgehoben. Auf kleinen Bildschirmen zeigt der Ortsbericht jedes Spiel als Karte unter den Sortierbuttons. Die Spieleliste startet mit den meisten Spieltagen zuerst. Bei Gleichstand entscheidet der Spieltitel. Der Jahresverlauf startet mit dem frühesten Jahr. Pro Spiel stehen in der Spieleliste das erste und letzte Partiedatum und die längste Pause zwischen zwei aufeinanderfolgenden Partien an diesem Ort. Hat ein Spiel nur einen Spieltag, steht bei der längsten Pause `-`. Beim Sortieren nach der längsten Pause bleiben diese Spiele am Tabellenende.
- Die Spieleliste zeigt pro Spiel die Anzahl der Partien und der verschiedenen Spieltage am jeweiligen Ort. Für Partien und Teilnahmen zählt die BGG-Menge `quantity`. Die protokollierte Dauer `length` wird als Gesamtzeit des jeweiligen Eintrags einmal addiert. Fehlende Minuten zählen als null. Das Kreisdiagramm zählt je BGG-Spiel-ID die verschiedenen Spieltage. Wurden an einem Datum mehrere Spiele gespielt, zählt das Datum im Diagramm einmal je Spiel. Die Mitte zeigt die Summe dieser Spieltage.
- Die Standardnamen sind **Jochen** für `Jochen (Frankenthal)`, **Torben** für `Torben (Nachbar von Jochen)`, **Georg** für `Georg (Freundeskreis Jochen)` und **Tim** für `Tim (Freundeskreis Jochen)`. Weitere Mappings ergänzen diese Vorgaben oder überschreiben einzelne Namen. Ansonsten bleibt der erfasste Name erhalten. Bei leerem Namensfeld dient der BGG-Benutzername als Ersatz. Gleiche Anzeigenamen zählen innerhalb eines Eintrags einmal.
- Ein Klick auf einen Namen öffnet die persönlichen Partien, neueste zuerst. Der Spieltitel führt zum jeweiligen Partieprotokoll auf BoardGameGeek. Neben Datum und Dauer erscheint ein 🏆, wenn für diese Person ein Sieg eingetragen ist. Bei einem Sammeleintrag stehen die Anzahl der Partien und deren Gesamtdauer zusammen.
- Die Chronik färbt das Monatsraster nach der Anzahl verschiedener Spieltage. Es enthält alle Jahre zwischen dem ersten und letzten Spieltag, auch vollständig leere Jahre. Beim Öffnen der Seite sind alle Jahre zugeklappt. Ein Klick auf eine Jahreszeile zeigt die Partienzahlen pro Datum. Im Ortsbericht stehen dort zusätzlich die Spiele mit Covern.
- Die Spieldetailseite zeigt Partien und verschiedene Spieltage pro Jahr, Teilnahmen und BGG-Einträge mit Siegmarkierung. In der Partienliste erscheinen die bei BoardGameGeek eingetragenen Teams oder Farben neben den Namen.
- Für **Meiste Siege** zählt jede Siegmarkierung einmal pro BGG-Eintrag. Bei Gleichstand zeigen **Meiste Siege** und **Meiste gespielte Partien** alle führenden Personen in alphabetischer Reihenfolge. Der **Spieltag mit den meisten Partien** addiert die Mengen aller Einträge des Spiels am jeweiligen Datum. Bei gleich vielen Partien an mehreren Tagen erscheint das jüngste Datum.
- Die durchschnittliche Dauer berücksichtigt Einträge mit Zeitangabe. Für die Dauer einzelner Partien zählen Einträge mit genau einer Partie und erfasster Dauer. Die Dauer eines Spieltags ist die Summe der erfassten Spielzeit für dieses Spiel am jeweiligen Ort. Tage ohne Zeitangabe fehlen in der Dauerstatistik. Wenn nur ein Teil der Einträge eine Zeitangabe hat, ist das am jeweiligen Tag vermerkt. Die typische Dauer ist der Median.
