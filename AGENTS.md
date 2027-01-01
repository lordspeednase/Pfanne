# Hinweise für Coding-Agenten

Pfanne ist ein werbefreier Startbildschirm für Android-TVs. Zielgerät: TCL V6B (55 Zoll, Google TV, Android 11,
API 30, Realtek). Erst [KONZEPT.md](KONZEPT.md) lesen, dann den Stand unten.

## Stand

1.1.0: Empfehlungen von Netflix, YouTube und Disney+ (bewusst nur diese drei, `Suggestions.APPS`) und Spotify-Karte.
Im Emulator (Android 10) mit nachgebauten Apps geprüft, auch als signierter Build und als Update von 1.0.0. **1.1.0 auf
dem TCL noch nicht getestet:** Was die echten Apps liefern und ob der TV eine Seite für den Benachrichtigungszugriff
hat, ist offen. Die Testseite und das Protokoll zeigen die Anzahl je App.

### Ergebnisse auf dem TCL

- 1.0.0 läuft, das Wetter kommt an. Punkt bei laufender Konsole und Sleeptimer sind noch nicht getestet.
- Home kommt als KEYCODE_HOME an (Scan 102), kurz und lang. Google TV wird aufgefangen.
- Startbildschirm: `com.google.android.apps.tv.launcherx/.home.HomeActivity`, dazu
  `com.google.android.tungsten.setupwraith/.RecoveryActivity`.
- HDMI-Eingänge öffnen sich (`com.tcl.tv/.TVActivity`). Alle meldeten STANDBY, AV immer ON. Ob ein
  eingeschaltetes Gerät ON meldet, ist offen.
- Ausschalten über `GLOBAL_ACTION_LOCK_SCREEN` klappt.
- Die Erlaubnis für die Selbstreparatur war dort nicht erteilt.

### Offen

- Spiegelei meldet noch nicht, ob es bereit ist. Die Pfanne fragt `content://app.spiegelei.tv.status`,
  `call("status")`, und erwartet ein Bundle mit `ready` (Boolean). Ohne Antwort zeigt sie nichts an.

## Zusammenarbeit

- Vor größeren Änderungen kurz mit dem Besitzer absprechen. Er schreibt Deutsch, Antworten kurz und auf Deutsch.
- Texte in der App: einfaches Deutsch, du-Form.
- Nicht ohne Ja: Google TV abschalten (`pm disable-user`), Apps deinstallieren, Veröffentlichen.

## Bauen und testen

JDK 21, Android SDK 37, Build-Tools 36.1.0. Kein NDK nötig, läuft auch direkt unter Windows.

    ./gradlew :app:testDebugUnitTest :app:assembleDebug
    adb connect IP:5555
    adb install -r app/build/outputs/apk/debug/app-debug.apk
    adb shell pm grant app.pfanne.tv android.permission.WRITE_SECURE_SETTINGS
    adb shell dumpsys activity service app.pfanne.tv/.HomeService     # Protokoll und Zustand
    adb logcat -s Pfanne

- Release-Builds sind mit einem eigenen Schlüssel signiert, demselben wie Spiegelei. Eine anders signierte APK
  lässt sich nicht darüber installieren: vorher deinstallieren (Erlaubnis und Bedienungshilfe sind dann weg)
  oder mit dem Schlüssel bauen. Der Besitzer hat ihn als Textdatei. Die Datei nie ins Repository legen.
  Der Build liest `PFANNE_KEYSTORE_FILE`, `PFANNE_KEYSTORE_PASSWORD`, `PFANNE_KEY_ALIAS`, `PFANNE_KEY_PASSWORD`.
- `adb shell input keyevent HOME` geht an der Bedienungshilfe vorbei und testet nichts. Nur die echte
  Fernbedienung zählt (oder das Programm `hid` auf dem Gerät, Consumer-Code 0x223).
- Kommt Home nicht an: `adb shell getevent -l` zeigt, was die Taste sendet. In der App lernt „Home erkannt“ + OK
  eine andere Taste.

## Aufbau

- `HomeService.kt`: Bedienungshilfe. Fängt Home ab und Google TV auf. `HomePolicy.kt`: die Regeln dazu, ohne
  Android, mit Tests.
- `SelfRepair.kt`: schaltet nur die eigene Bedienungshilfe wieder ein. Andere Einträge bleiben stehen.
- `Inputs.kt`: HDMI über `TvInputManager`. `Report.kt`: Protokoll als Text und QR-Code (`tools/protokoll.py` liest ihn).
- `HomeModel.kt`: Zustand der Oberfläche (welche Seite, Reihenfolge der Apps, wo der Fokus war).
  `Apps.kt`: installierte Apps. `Weather.kt`: Open-Meteo. `Greeting.kt`: Begrüßung und hell/dunkel.
- `ui/StartPage.kt`: Startseite und Alle Apps. `ui/Panels.kt`: App-Menü, Schnellzugriff, Ort, Ruhebild.
  `ui/Look.kt`: Farben hell und dunkel. `ui/TestScreen.kt`: „Home-Taste und Test“ mit Protokoll.
  `Parts.kt`, `Pressable.kt`, `Theme.kt` stammen aus Spiegelei.
- `Suggestions.kt`: liest „Weiterschauen“ und Vorschau-Kanäle (`READ_TV_LISTINGS`, ohne Filter in der Abfrage und mit
  genannten Spalten, sonst lehnen manche TVs ab). `Pictures.kt`: Bilder dazu. `Music.kt`: Spotify über `MediaSession`.
  `MusicAccess` ist nur die Erlaubnis dafür und meldet sich sofort ab. `ui/Shelf.kt`: beides auf der Startseite.
- Internet nur für das Wetter und die Bilder zu Empfehlungen und Liedern. Keine weiteren Abfragen ohne Absprache.
- Im langsamen Emulator wiederholt eine nachgebildete Fernbedienung Pfeiltasten. Für einzelne Schritte
  `input keyevent` nehmen, nur Home braucht die echte Taste.
