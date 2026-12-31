# Hinweise für Coding-Agenten

Pfanne ist ein werbefreier Startbildschirm für Android-TVs. Zielgerät: TCL V6B (55 Zoll, Google TV, Android 11,
API 30, Realtek). Erst [KONZEPT.md](KONZEPT.md) lesen, dann den Stand unten.

## Stand

0.1.0 ist eine Testversion für Home-Taste, HDMI und Ausschalten. Im Emulator (Android 10) geprüft: Home kurz
und lang über eine nachgebildete Fernbedienung, Auffangen von Google TV, Selbstreparatur, Protokoll. **Auf dem
TCL noch nicht getestet.** Nächster Schritt: genau das tun, Ergebnisse unten eintragen, dann die Startseite bauen.

### Ergebnisse auf dem TCL

- (noch leer)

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
- `ui/`: Bausteine aus Spiegelei (`Parts.kt`, `Pressable.kt`, `Theme.kt`) und der Testbildschirm.
- Keine Internet-Berechtigung hinzufügen, bevor Wetter oder Updates wirklich gebaut werden.
