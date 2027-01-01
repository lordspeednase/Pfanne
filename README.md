# Pfanne 🍳

Ein Startbildschirm für Fernseher mit Android TV und Google TV: nur deine Apps, keine Werbung.
Vorschläge gibt es nur von Apps, bei denen du sie willst. Gehört zu [Spiegelei](https://github.com/lordspeednase/Spiegelei).

![Die Startseite im Entwurf](docs/konzept/startseite.png)

## Was sie kann

- Große Uhr, Begrüßung, Datum und Wetter. Der gelbe Ring am Pfannenrand zeigt die Minuten.
- Deine Apps in einer Reihe, der Rest unter „Alle Apps“. OK lange drücken öffnet das Menü einer App:
  verschieben, auf die Startseite oder herunter, beim Einschalten öffnen, App-Info, deinstallieren.
- Empfehlungen und angefangene Titel von Netflix, YouTube und Disney+: Sie erscheinen oben, sobald du auf der App
  stehst. „Hoch“ führt hinein, OK startet den Titel. Für jede App abschaltbar (OK lange drücken).
- Spotify-Karte mit Cover, Pause und Weiter, solange Spotify auf dem Fernseher läuft.
- HDMI-Eingänge direkt auf der Startseite, mit grünem Punkt bei Signal.
- Schnellzugriff mit WLAN, Ton, Bild und Sleeptimer. Dazu ein Ruhebild und Ausschalten.
- Tagsüber hell, abends dunkel (abschaltbar).

## Einrichten

1. `Pfanne-v1.1.0.apk` auf dem Fernseher installieren und öffnen. Sie geht über ältere Versionen drüber.
2. „Home-Taste einrichten“ öffnen und die **Bedienungshilfe** einschalten: Einstellungen → System →
   Bedienungshilfen → „Pfanne: Home-Taste“.
3. Home auf der Fernbedienung drücken. Die Pfanne geht auf, auch aus einer anderen App heraus.
4. Für das Wetter: Schnellzugriff → Wetter → Ort suchen. Kleine Orte kennt der Wetterdienst manchmal nicht,
   dann hilft der nächstgrößere.
5. „Empfehlungen einschalten“ und auf die Frage von Android mit **Zulassen** antworten. Was eine App liefert,
   entscheidet sie selbst. Unter Schnellzugriff → „Home-Taste und Test“ steht, wie viele Titel ankommen.
6. „Spotify-Karte einrichten“ und der Pfanne den Zugriff auf Benachrichtigungen geben. Hat dein Fernseher dafür
   keine Seite, geht es am PC (siehe unten).

**Home lange drücken öffnet immer Google TV.** Mit „Pfanne an“ → aus (Schnellzugriff →
„Home-Taste und Test“) gehört Home wieder ganz Google TV.

## Einmal am PC: die Freigabe schützen

Manche TCL-Fernseher schalten Bedienungshilfen alle paar Tage ab. Damit die Pfanne ihre eigene wieder
einschalten darf, braucht sie einmal eine Erlaubnis über ADB:

1. Am Fernseher: Einstellungen → System → Info, siebenmal OK auf „Android TV OS-Build“. Danach unter
   Entwickleroptionen **USB-Debugging** einschalten. Die IP-Adresse steht unter Netzwerk & Internet.
2. Am PC die [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) laden, dann:

       adb connect IP-DES-TVS:5555
       adb install -r Pfanne-v1.1.0.apk
       adb shell pm grant app.pfanne.tv android.permission.WRITE_SECURE_SETTINGS
       adb shell cmd notification allow_listener app.pfanne.tv/app.pfanne.tv.MusicAccess

   Der letzte Befehl ist für die Spotify-Karte. Am Fernseher erscheint beim ersten Mal eine Frage, die du bestätigst. Klappt Port 5555 nicht, geht es
   über „Drahtloses Debugging“ in den Entwickleroptionen: erst `adb pair`, dann `adb connect` mit den
   Adressen, die dort stehen.
3. Danach USB-Debugging wieder ausschalten. Die Erlaubnis bleibt, bis du die Pfanne deinstallierst.

Protokoll am PC lesen: `adb shell dumpsys activity service app.pfanne.tv/.HomeService`

## Was die Pfanne sieht

Die Bedienungshilfe sieht Tastendrücke und merkt sich davon nur die Home-Taste. Fenster meldet Android ihr
nur vom Startbildschirm des Fernsehers. Bildschirminhalte kann sie nicht lesen.

Die Empfehlungen legen die Apps selbst im TV-Speicher von Android ab, für den Startbildschirm. Die Pfanne liest sie
dort und schickt sie nirgendwohin. Für die Spotify-Karte verlangt Android den Zugriff auf Benachrichtigungen. Die
Pfanne meldet sich davon sofort wieder ab und bekommt keine einzige Benachrichtigung.

Ins Internet geht sie nur für zwei Dinge: das Wetter ([Open-Meteo](https://open-meteo.com), nur mit
eingestelltem Ort) und die Bilder zu den Empfehlungen und Liedern. Die lädt sie von den Adressen, die Netflix,
YouTube, Disney+ und Spotify dafür angeben.

## Lizenz

[GPL-3.0](LICENSE). Teile der Oberfläche stammen aus Spiegelei und damit aus
[CastBay](https://github.com/weenas/castbay). Symbole: Ionicons (MIT). Schrift: Inter (OFL). QR-Code: ZXing
(Apache 2.0). Wetterdaten: [Open-Meteo](https://open-meteo.com) (CC BY 4.0). Die Texte liegen in `app/src/main/assets/licenses`.
