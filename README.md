# 🦊 PawBytes — a furry data-usage tracker for Android

PawBytes keeps a (very fluffy) nose on your data:

- **Home-screen widget** showing today's **Wi-Fi** and **mobile** usage in **MB**, an
  **hourly bar chart** (a little paw marks your busiest hour), the network you're on and how
  much you used this hour. It reshapes itself for 2×1, 4×1, 2×2 and 4×2+ sizes and follows the
  system's light/dark theme. Tap it to open the app, tap ⟳ to sniff right now.
- **Today**: Wi-Fi and mobile totals (with ↓ download / ↑ upload), an hour-by-hour chart you can
  tap, and an hour log in MB. Use the arrows to step back through earlier days.
- **History**: daily Wi-Fi and mobile bars for the last 7, 14 or 30 days, with totals and daily
  averages. Tap a day to see its hours.
- **Networks**: usage **per Wi-Fi network (SSID)** and **per mobile carrier**, for today, 7 days,
  30 days or all time, plus a 14-day chart for each network.
- **Furry theme**: a cuddly fox palette, a rounded font, paw prints everywhere, and a sniffing
  buddy you choose (🦊 🐺 🐱 🐶 🐰 🐉 🦝 🐯 🐻 🦦) and name. It comments on your usage
  (*"Awoo! 3,412 MB of Wi-Fi?! Somebody's been binge-watching all day! OwO"*).

Everything stays on the phone. There are no ads, no accounts and no internet permission.

## Install

Download the APK (see below), open it on your phone and allow "install unknown apps" when asked.
Then:

1. Open **PawBytes**, pick your buddy and go through the permission checklist:
   - **Usage access** (recommended): exact Wi-Fi/mobile totals straight from Android, including
     the time before you installed PawBytes.
   - **Location → "Allow all the time"**: Android only tells apps the name of the Wi-Fi network
     if they have location access. PawBytes never reads or stores your location. Without it,
     Wi-Fi traffic is still counted, under "Mystery Wi-Fi". Location must also be switched on.
   - **Unrestricted battery** (optional): keeps background sampling on schedule.
2. Long-press your home screen → **Widgets** → **PawBytes Sniff-o-meter**.

Requires Android 8.0 (API 26) or newer.

## Build

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

```bash
./gradlew assembleRelease      # minified, signed with the debug key for easy sideloading
```

```bash
./gradlew testDebugUnitTest    # unit tests for the sampling math
```

You need JDK 17+ and the Android SDK (platform 35); Android Studio has both. The GitHub Actions
workflow in `.github/workflows/build.yml` builds both APKs and runs the tests on every push. The
APKs are attached to each run as an artifact.

> The release build is signed with the debug key so it installs straight away. Use your own
> signing key before you publish it anywhere. CI runners generate a fresh debug key each time, so
> to update an installed CI build, uninstall the old one first.

## How it works

Android doesn't let regular apps see how much data went over *which* Wi-Fi network, so PawBytes
measures that itself. It also uses Android's own counters for the totals when it may.

| What | Where it comes from |
| --- | --- |
| Wi-Fi / mobile totals per hour and day | `NetworkStatsManager` (Android's own accounting) when **Usage access** is granted. Otherwise PawBytes' sniffer. |
| Per-network (SSID / carrier) usage | Always PawBytes' sniffer |

**The sniffer** (`tracking/TrafficSampler.kt`, with the logic in `tracking/SampleMath.kt`) reads
`TrafficStats` byte counters and stores what changed since the previous reading in a small SQLite
table, per local clock hour and per network:

- Mobile bytes are measured directly and credited to the carrier of the default data SIM.
- All other bytes are credited to the Wi-Fi network that was connected at the previous reading
  (or to "Other" when there was none: Ethernet, Bluetooth tethering and so on).
- A reading that spans several hours is spread over them in proportion to time, so the hourly
  chart stays smooth.
- Reboots (counters reset to zero) are detected through the boot count, and clock changes and
  long gaps are handled.

Readings are taken:

- whenever a network connects (a `PendingIntent` network callback wakes the app, even when it's
  closed), so traffic lands on the right network;
- every 15 minutes in the background (WorkManager, adjustable to 30/60);
- when the widget updates or you tap ⟳;
- every minute while the app is open.

### Known limitations

- Per-network numbers start when PawBytes is installed; Android keeps no per-SSID history for apps.
- Without Usage access, the totals come from the sniffer, which can't count traffic from before
  install, and loses up to one sampling interval of traffic around a reboot.
- In sniffer mode, a VPN or the phone's own hotspot can make Wi-Fi numbers higher than reality
  (Android counts those bytes on two interfaces). With Usage access the totals come from Android
  and aren't affected.
- If the background-location permission isn't granted, Wi-Fi names can only be read while the
  app is open. PawBytes remembers the name for that connection and reuses it until you reconnect.

## Project layout

```
app/src/main/java/com/pawbytes/tracker/
├── data/        Models, SQLite store, Android stats reader, repository, prefs
├── tracking/    Sampler + its pure math, network/SSID detection, worker & receivers
├── widget/      AppWidgetProvider, RemoteViews builder, chart bitmap
├── ui/          Compose app: Today, History, Networks, Settings, onboarding, theme
└── util/        Formatting (MB), permissions helpers, mascots & furry flavour text
```

Font: [Fredoka](https://fonts.google.com/specimen/Fredoka) by the Fredoka Project Authors,
licensed under the SIL Open Font License 1.1 (see `licenses/Fredoka-OFL.txt`).
