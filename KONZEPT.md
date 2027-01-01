# Konzept der Pfanne

Ziel: der Startbildschirm von Google TV ohne Werbung und Vorschläge, im Design von Spiegelei. Ruhig und
aufgeräumt, aber mit Charakter. Farbe haben nur die App-Symbole und das Ei. Weiß ist nur die Kachel, auf der
man gerade ist.

Genaue Maße, Farben und Abläufe stehen in [`docs/konzept/Startseite.dc.html`](docs/konzept/Startseite.dc.html)
(gezeichnet für 1920×1080, also in dp durch 2 teilen).

| | |
|---|---|
| ![Startseite](docs/konzept/startseite.png) | ![Morgens](docs/konzept/morgens.png) |
| ![Alle Apps](docs/konzept/alle-apps.png) | ![Schnellzugriff](docs/konzept/schnellzugriff.png) |
| ![App-Menü](docs/konzept/app-menue.png) | ![Verschieben](docs/konzept/verschieben.png) |
| ![Ruhebild](docs/konzept/ruhebild.png) | |

## Startseite

- Große Uhr, darüber eine Begrüßung nach Tageszeit und Anlass („Guten Morgen“, „Guten Rutsch“), darunter
  Datum und Wetter.
- Spiegelei in der Pfanne. Der gelbe Ring am Rand zeigt die Minuten der Stunde.
- „Bereit zum Spiegeln“ mit grünem Punkt, wenn Spiegelei installiert ist und läuft (Spiegelei muss das erst
  noch melden, siehe AGENTS.md).
- Eine Reihe mit den eigenen Apps (das App-Symbol auf einer ruhigen Kachel, nicht das bunte Banner), am Ende
  „Alle Apps“.
- Empfehlungen (seit 1.1.0) sind keine Dauerreihe: Sie ersetzen Uhr und Pfanne nur, solange man auf Netflix, YouTube
  oder Disney+ steht. Apps ohne Titel sehen aus wie sonst.
- Spotify-Karte in der Mitte unten, nur solange auf dem Fernseher Musik läuft.
- Unten links die HDMI-Eingänge mit grünem Punkt bei Signal, unten rechts Schnellzugriff, Ruhebild und
  Ausschalten.
- Tagsüber hell, abends dunkel.

## Bedienung

- OK öffnet eine App. OK lange drücken öffnet ihr Menü: Verschieben, von der Startseite nehmen, beim
  Einschalten öffnen, App-Info, Deinstallieren.
- Verschieben: Die Kachel hebt sich an, Links und Rechts schieben, OK legt ab.
- Schnellzugriff: WLAN, Ton, Bild, Sleeptimer (30, 60, 90 Minuten) und Schalter für Wetter, Minutenring,
  Begrüßung und hellen Modus.
- Ruhebild: schwarz, das Ei schläft. Es wandert langsam, damit nichts einbrennt.
- Home lange drücken öffnet immer Google TV.

## Was die Testversion auf dem TCL geklärt hat

- Die Home-Taste kommt bei der Bedienungshilfe an. Ob die Freigabe über Tage hält, zeigt erst die Zeit.
- Die Eingänge sind sichtbar und lassen sich öffnen. Ohne eingeschaltetes Gerät melden alle HDMI-Eingänge
  „Standby“. Ob der grüne Punkt stimmt, zeigt sich erst mit laufender Konsole. AV meldet immer ein Signal und
  fehlt deshalb auf der Startseite.
- „Ausschalten“ funktioniert, der Sleeptimer nutzt denselben Weg.

## Entscheidungen

- Der Startbildschirm von Google TV bleibt installiert und an. Erst wenn Home sicher bei der Pfanne landet,
  reden wir über das Abschalten per ADB.
- Wetter braucht Internet und den Ort. Beides ist abschaltbar, ohne Ort fragt die Pfanne nichts ab.
