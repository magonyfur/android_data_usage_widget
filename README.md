# 🦊 PawBytes — a furry data-usage tracker for Android

PawBytes keeps a (very fluffy) nose on your data:

- **Home-screen widget** showing today's **Wi-Fi** and **mobile** usage in **MB**, an
  **hourly bar chart** (a little paw marks your busiest hour), the network you're on, how much
  you used this hour and how much of your data plan is left. It reshapes itself for 2×1, 4×1,
  2×2 and 4×2+ sizes, wears the same coat as the app and can be made see-through. Tap it to
  open the app, tap ⟳ to sniff right now.
- **Today**: a ring that splits the day into Wi-Fi and mobile, ↓ download / ↑ upload, yesterday
  for comparison, your data plan, an hour-by-hour chart you can tap, an hour log in MB and a
  live speed readout for the connection you're on. Use the arrows to step back through earlier
  days.
- **History**: daily Wi-Fi and mobile bars for the last 7, 14 or 30 days, with totals and daily
  averages. Tap a day to see its hours.
- **Networks**: usage **per Wi-Fi network (SSID)** and **per mobile carrier**, for today, 7 days,
  30 days or all time, plus a 14-day chart for each network. Give a network a nickname
  ("Home den", "Office") and it shows up everywhere, the widget included.
- **Apps** ("Hungry Critters"): which apps used the most Wi-Fi and mobile data today, this week,
  this month or ever, with a podium for the top three. Needs Usage access.
- **Mobile data plan**: enter your monthly allowance and the day it resets (and an optional daily
  limit). PawBytes shows what's used and left, works out a daily budget for the rest of the
  cycle and sends a notification at 80% and 100%.
- **Coats (themes)**: 🦊 Fox Den, 🐺 Wolf Moon, 🐱 Kitty Candy, 🐉 Dragon Hoard, 🦦 Otter River,
  🐰 Bunny Meadow and 🎨 Wallpaper (Material You colours, Android 12+), each in light and dark.
  Pick Auto, Light or Dark. The widget follows along.
- **Export**: daily totals (last 90 days) or the full per-hour, per-network log as CSV, for any
  spreadsheet.
- **Furry flavour**: a rounded font, paw prints everywhere, and a sniffing buddy you choose
  (🦊 🐺 🐱 🐶 🐰 🐉 🦝 🐯 🐻 🦦) and name. It comments on your usage
  (*"Awoo! 3,412 MB of Wi-Fi?! Somebody's been binge-watching all day! OwO"*).

Everything stays on the phone. There are no ads, no accounts and no internet permission.

## Install

Grab the APK from the
[Releases page](https://github.com/magonyfur/android_data_usage_widget/releases), open it on
your phone and allow "install unknown apps" when asked. Requires Android 8.0 (API 26) or newer.

What changed in each version is in [CHANGELOG.md](CHANGELOG.md). Releases are signed with the
same PawBytes key, so a newer one installs over an older one and keeps your history and widgets.

> **Coming from an early test build?** APKs built before v1.0.0 was released (including CI
> artifacts) were signed with a debug key, and Android refuses to update across different keys.
> Uninstall that build first, then install the release.

Then:

1. Open **PawBytes**, pick your buddy and coat, and go through the permission checklist:
   - **Usage access** (recommended): exact Wi-Fi/mobile totals straight from Android, including
     the time before you installed PawBytes, and the per-app breakdown.
   - **Location → "Allow all the time"**: Android only tells apps the name of the Wi-Fi network
     if they have location access. PawBytes never reads or stores your location. Without it,
     Wi-Fi traffic is still counted, under "Mystery Wi-Fi". Location must also be switched on.
   - **Unrestricted battery** (optional): keeps background sampling on schedule.
2. Long-press your home screen → **Widgets** → **PawBytes Sniff-o-meter**.

Notifications are only used for data-plan warnings; on Android 13+ PawBytes asks for them when
you switch the warnings on. PawBytes asks to see your installed apps (`QUERY_ALL_PACKAGES`) only
to show app names and icons in the Apps tab.

## Build

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

```bash
./gradlew assembleRelease      # minified; app/build/outputs/apk/release/app-release.apk
```

```bash
./gradlew testDebugUnitTest lintDebug
```

You need JDK 17+ and the Android SDK (platform 35); Android Studio has both.

### Signing

Release builds are signed with the release key when one is configured, and with the debug key
otherwise (handy for local testing, but such APKs can't update a real release). Configure the key
in either of two ways:

- a `keystore.properties` file in the project root (it's in `.gitignore`, never commit it):

  ```properties
  storeFile=/absolute/path/to/pawbytes-release.jks
  storePassword=…
  keyAlias=pawbytes
  keyPassword=…
  ```

- or the environment variables `PAWBYTES_KEYSTORE`, `PAWBYTES_KEYSTORE_PASSWORD`,
  `PAWBYTES_KEY_ALIAS` and `PAWBYTES_KEY_PASSWORD`.

Keep the keystore and its password backed up somewhere safe. If they are lost, future versions
can't be installed as updates.

### CI and releases

- `.github/workflows/build.yml` runs the tests and builds both APKs on every push and pull
  request, and attaches them to the run as an artifact.
- `.github/workflows/release.yml` runs when a GitHub release is published (or by hand from the
  Actions tab, for an existing tag). It builds a signed APK and attaches it to the release as
  `PawBytes-<version>.apk`.

Both use the release key when these repository secrets exist (Settings → Secrets and variables →
Actions):

| Secret | Value |
| --- | --- |
| `PAWBYTES_KEYSTORE_BASE64` | the keystore file, base64-encoded (`base64 -w0 pawbytes-release.jks`) |
| `PAWBYTES_KEYSTORE_PASSWORD` | the keystore password |
| `PAWBYTES_KEY_PASSWORD` | optional, if the key's password differs from the keystore's |

The key alias defaults to `pawbytes`; set a `PAWBYTES_KEY_ALIAS` repository *variable* to change
it. Without the secrets, `build.yml` falls back to a debug key and `release.yml` skips the build
with a notice, so nothing debug-signed is ever attached to a release.

To cut a release: bump `versionCode` and `versionName` in `app/build.gradle.kts`, push, then
publish a release with a tag like `v1.2.0`.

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
- The data plan counts what this phone measured. Carriers count differently (rounding, tethering,
  roaming, zero-rated apps), so treat it as a close guide rather than your bill.
- Per-app mobile data needs Android 10 or newer. On Android 8 and 9 the Apps tab shows Wi-Fi only.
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
├── data/        Models, SQLite store, Android stats readers (totals, per app), plan math,
│                repository, prefs
├── theme/       Coats: colour swatches shared by the app and the widget
├── tracking/    Sampler + its pure math, network/SSID detection, plan alerts, worker &
│                receivers
├── widget/      AppWidgetProvider, RemoteViews builder, chart bitmap
├── ui/          Compose app: Today, History, Networks, Apps, Settings, onboarding, theme
└── util/        Formatting (MB), CSV, permissions helpers, mascots & furry flavour text
```

Font: [Fredoka](https://fonts.google.com/specimen/Fredoka) by the Fredoka Project Authors,
licensed under the SIL Open Font License 1.1 (see `licenses/Fredoka-OFL.txt`).
