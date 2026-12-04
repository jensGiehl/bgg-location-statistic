# Projektregeln

- Jede abgeschlossene Änderung direkt committen und auf den zugehörigen Remote-Branch pushen.
- Alle Dateien in UTF-8 speichern.
- Für Java-Projekte Maven und die aktuelle Java-Version verwenden. Objektorientiert arbeiten, Clean Code und aktuelle Java-Sprachfeatures nutzen. Das Basispaket ist `de.agiehl`.
- Kommentare im Code vermeiden. Javadoc auf Englisch schreiben.
- Die README bei Java-Projekten anlegen und aktuell halten, gerne auf Deutsch.
- Das Spring-Boot-Banner immer deaktivieren.
- Weboberflächen Mobile First gestalten und Bootstrap als WebJar einbinden.

## Docker

Bei Projekten mit Docker-Image ein Startskript nach diesem Muster in die README aufnehmen. `NAME` und `IMAGE` durch den konkreten Container- und Imagenamen ersetzen.

```sh
docker rm -f NAME 2>/dev/null
docker run -d \
  --name NAME \
  --pull=always \
  -p 8089:8080 \
  IMAGE
```

In der README darauf hinweisen, dass 8089 der Port am Host ist. Verwendet das Projekt eine Datenbank oder Ein- und Ausgabeordner, im Beispiel auch deren Einbindung zeigen.
