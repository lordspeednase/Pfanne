# Pfanne 🍳

Ein Startbildschirm für Fernseher mit Android TV und Google TV: nur deine Apps, keine Werbung und keine
Vorschläge. Gehört zu [Spiegelei](https://github.com/lordspeednase/Spiegelei).

![So soll die Startseite aussehen](docs/konzept/startseite.png)

**Stand: Testversion 0.1.** Sie prüft erst, was auf dem Fernseher überhaupt geht: die Home-Taste, das
Umschalten auf HDMI und das Ausschalten. Die Startseite aus dem [Konzept](KONZEPT.md) kommt danach.

## Testen

1. `Pfanne-v0.1.0.apk` auf dem Fernseher installieren und öffnen.
2. **Bedienungshilfe** einschalten: Einstellungen → System → Bedienungshilfen → „Pfanne: Home-Taste“.
3. Home auf der Fernbedienung drücken. Die Pfanne muss aufgehen, auch aus einer anderen App heraus.
4. Eingänge und Ausschalten ausprobieren.
5. „Protokoll als QR-Code“ öffnen und fotografieren, oder es am PC auslesen (siehe unten).

**Home lange drücken öffnet immer Google TV.** Mit „Pfanne an“ → aus gehört Home wieder ganz Google TV.

## Einmal am PC: die Freigabe schützen

Manche TCL-Fernseher schalten Bedienungshilfen alle paar Tage ab. Damit die Pfanne ihre eigene wieder
einschalten darf, braucht sie einmal eine Erlaubnis über ADB:

1. Am Fernseher: Einstellungen → System → Info, siebenmal OK auf „Android TV OS-Build“. Danach unter
   Entwickleroptionen **USB-Debugging** einschalten. Die IP-Adresse steht unter Netzwerk & Internet.
2. Am PC die [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) laden, dann:

       adb connect IP-DES-TVS:5555
       adb install -r Pfanne-v0.1.0.apk
       adb shell pm grant app.pfanne.tv android.permission.WRITE_SECURE_SETTINGS

   Am Fernseher erscheint beim ersten Mal eine Frage, die du bestätigst. Klappt Port 5555 nicht, geht es
   über „Drahtloses Debugging“ in den Entwickleroptionen: erst `adb pair`, dann `adb connect` mit den
   Adressen, die dort stehen.
3. Danach USB-Debugging wieder ausschalten. Die Erlaubnis bleibt, bis du die Pfanne deinstallierst.

Protokoll am PC lesen: `adb shell dumpsys activity service app.pfanne.tv/.HomeService`

## Was die Pfanne sieht

Die Bedienungshilfe sieht Tastendrücke und merkt sich davon nur die Home-Taste. Fenster meldet Android ihr
nur vom Startbildschirm des Fernsehers. Bildschirminhalte kann sie nicht lesen. Die App hat keine
Internet-Berechtigung, es verlässt also nichts den Fernseher.

## Lizenz

[GPL-3.0](LICENSE). Teile der Oberfläche stammen aus Spiegelei und damit aus
[CastBay](https://github.com/weenas/castbay). Symbole: Ionicons (MIT). Schrift: Inter (OFL). QR-Code: ZXing
(Apache 2.0). Die Texte liegen in `app/src/main/assets/licenses`.
