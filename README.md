<div align="center">
  <img src="docs/spotifly/wing.png" width="144" height="144" alt="Spotifly green wing logo">
  <h1>Spotifly</h1>
  <p><strong>An open-source music player for Android by Shazam Creations</strong></p>
  <p>Android 7.0+ &nbsp; · &nbsp; Kotlin &amp; Jetpack Compose &nbsp; · &nbsp; <a href="LICENSE">GPL v3</a></p>
  <p><a href="#screenshots">Screenshots</a> &nbsp; / &nbsp; <a href="#install-on-android">Install</a> &nbsp; / &nbsp; <a href="#debug">Debug</a> &nbsp; / &nbsp; <a href="#keep-your-history">Backups</a> &nbsp; / &nbsp; <a href="#build-from-source">Build</a> &nbsp; / &nbsp; <a href="#troubleshooting">Help</a> &nbsp; / &nbsp; <a href="#credits-and-license">Credits</a></p>
</div>

## Screenshots

<p align="center">
  <a href="docs/spotifly/screens/home.png"><img src="docs/spotifly/screens/home.png" width="31%" alt="Home with recent rotation, artist shortcuts and the mini-player"></a>
  <a href="docs/spotifly/screens/track.png"><img src="docs/spotifly/screens/track.png" width="31%" alt="Now Playing with album artwork and a synced lyric"></a>
  <a href="docs/spotifly/screens/library.png"><img src="docs/spotifly/screens/library.png" width="31%" alt="Library with favorites, downloads and playlists"></a>
</p>
<p align="center"><strong>Home &nbsp; · &nbsp; Now Playing &nbsp; · &nbsp; Library</strong></p>

Start a song and swipe up. The cover slides away, the playback controls stay within reach, and the lyrics, artist profile and credits appear below. Tap the pinned title to return to the cover.

<p align="center">
  <a href="docs/spotifly/screens/details.png"><img src="docs/spotifly/screens/details.png" width="31%" alt="Lyric preview with a pinned playback bar"></a>
  <a href="docs/spotifly/screens/artist.png"><img src="docs/spotifly/screens/artist.png" width="31%" alt="Artist photo and profile in the scrolling player"></a>
  <a href="docs/spotifly/screens/credits.png"><img src="docs/spotifly/screens/credits.png" width="31%" alt="Credits, upcoming tracks and the queue shortcut"></a>
</p>
<p align="center"><strong>Lyrics &nbsp; · &nbsp; Artist profile &nbsp; · &nbsp; Up next</strong></p>

Spotifly is an independent fork of [Metrolist](https://github.com/MetrolistGroup/Metrolist). It uses YouTube Music for catalog searches and streaming. You don’t need a Spotify account. Some tracks require a YouTube Music sign-in.

## Install on Android

Download the [signed APK](https://spotifly-web.vercel.app/Spotifly.apk) from [Spotifly](https://spotifly-web.vercel.app/). See the [installation guide](https://spotifly-web.vercel.app/guide), [privacy policy](https://spotifly-web.vercel.app/privacy) and [legal notices](https://spotifly-web.vercel.app/legal).

1. Open the APK on your Android device, review the installer prompt and tap **Install**.
2. Choose your language, lyrics provider and playback settings.
3. Pick a song on Home or search for an artist. Tap the mini-player to open Now Playing.

The signed release uses `app.spotifly.music`. The [debug APK](#debug) uses `app.spotifly.music.debug`. The two apps have separate libraries, sessions and downloads. To update in place, use an APK signed with the same key. Back up local playlists before uninstalling.

## Debug

**[Download Spotifly 14.3.0 debug](https://raw.githubusercontent.com/ScripterLol-Bot/Spotifly/main/debug/Spotifly-debug.apk)** · [SHA-256](debug/Spotifly-debug.apk.sha256) · [Browse the source](androidApp/src/main)

This test build adds a playlist preview, a local history count, a readable history download and a manual sync button. Look for the monochrome Spotifly wing in playback notifications. These changes are in the debug build while the signed release remains on 14.2.0.

## Bring a playlist into Spotifly

1. In Spotify, open a public playlist and select **Share → Copy link**.
2. Open **Spotifly → Settings → Backup & import → Import a Spotify playlist**.
3. Tap **Paste**, then **Review**. Check the songs and continue to choose a destination.

A Spotify playlist URI works too. For private playlists, choose **Choose JSON file** and select a playlist JSON from your own Spotify data export. Review all playlists in the file together before continuing. Empty lists and podcast episodes are skipped.

Both paths work without signing in to Spotify. Spotifly uses song titles and artists to look for matches on YouTube Music. Different recordings may match, and some tracks may be unavailable. The original Spotify playlist stays unchanged.

## Keep your history

Open **Settings → Backup & import**. The number under **Your music** counts listening records on this installation, including repeats.

| Action | What it does |
| --- | --- |
| **Save listening history** | Saves readable JSON with song and artist details, play times when known, and the source of each record. Keep this file private. |
| **Sync history now** | Checks for available YouTube Music history. Sign in with the same Google account, enable sync and keep listening history active. Checks are limited to once every five minutes. |
| **Download my data** | Makes a restorable ZIP with the library, playlists, likes, history and settings. Treat it like a password because it can include session data. |
| **Restore** | Select a trusted backup ZIP and follow the prompts. Back up the current library first, as restoring replaces local data and restarts Spotifly. |

**Switching phones or builds?** Save the ZIP outside the app before uninstalling. Transfer it privately to the new device and choose **Restore**. The readable JSON is for inspection only. Offline audio must be downloaded again.

Google sign-in alone cannot restore every local play or another person’s account history. People sharing an installation may see local records left on that device after an account switch.

## Using the player

| To do this | Where to go |
| --- | --- |
| Start listening | Choose a recommendation in Home or search for a song, album or artist. |
| Play a personalized mix | Under **Your recent rotation**, tap **More like this** artwork or its green play button. It appears when there are related songs or matching artists. |
| Blend tracks | Open **Settings → Player and audio → Transition**. Turn it on and choose 1–10 seconds. Disable **Keep albums gapless** to blend adjacent tracks from the same album. |
| See this year’s Wrapped | Open Wrapped from Statistics. The recap starts on January 1 of your device’s current year. The Home shortcut appears from December 3 until dismissed. |
| Replay a recent song | Open **Home → All**. Once you have listening history, **Your recent rotation** shows up to six distinct tracks, newest first. Use the down arrow for up to twelve. Long-press a cover for track options. |
| Switch cover shape | Tap the artwork once in Now Playing to switch between square and circular covers. Double-tap either side to seek. |
| Connect a speaker | Tap the devices icon in the mini-player or Now Playing. Choose **Bluetooth devices** to pair headphones or a speaker in Android settings. On Android 14 and later, **Audio output** opens the system picker for available outputs. |
| Resume on connection | Open the devices panel and turn on automatic playback when a Bluetooth audio device connects. |
| Read along | Tap the mini-player, scroll to **Lyrics preview** and choose **Show lyrics**. |
| Find the artist | Open **About the artist** for the artist page. Credits list artists and songwriters when available. |
| Change songs | Select a track in **Up next** or open the full queue. |
| Save a favorite | Tap the plus beside the track title. Find liked tracks in **Library**. |
| Create a playlist | Tap **Add**, enter a name and choose where to save it. |

The scrolling layout is available in the modern portrait audio player. Video, landscape, full-screen lyrics and other player styles use their own controls. Lyrics, timing and artist details depend on the available metadata.

## Build from source

For IDE sync, use an Android Studio release that supports Android Gradle Plugin 9.5.3. The Gradle wrapper also works from a terminal independently of IDE sync.

Open the directory containing `settings.gradle.kts` in Android Studio. Configure the Android SDK through Android Studio or set `ANDROID_HOME`. Allow the first build to download Gradle and dependencies.

The tested toolchain uses the included Gradle 9.9.3 wrapper, Temurin 25.0.5.1, Kotlin 2.5.0, Android SDK platform 37.2, NDK 30.0.16248370 and CMake 4.1.2. The app can run on Android versions older than the SDK used to compile it.

Clone the Android repository and run the wrapper from its root. This repository includes both the protocol definitions and the Opus sources.

```sh
git clone https://github.com/ScripterLol-Bot/Spotifly.git
cd Spotifly
```

**Windows PowerShell**

```powershell
.\gradlew.bat :androidApp:assembleStandardDebug --max-workers=2
```

**macOS or Linux**

```sh
chmod +x gradlew
./gradlew :androidApp:assembleStandardDebug --max-workers=2
```

Gradle writes the installable APK to `androidApp/build/outputs/apk/standard/debug/androidApp-standard-debug.apk`.

### Where to change the app

| Path | Responsibility |
| --- | --- |
| [Android interface](androidApp/src/main/kotlin/com/metrolist/android/ui/) | Home, Library, navigation and the mini-player |
| [Scrolling player](shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/SpotiflyTrackFeed.kt) | Portrait playback controls, lyrics preview and track details |
| [Player integration](shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerScreen.kt) | Layout selection, queue, video and full lyrics |
| [Theme](shared/src/commonMain/kotlin/com/metrolist/shared/ui/theme/) | Colors, typography and component shapes |
| [Android resources](androidApp/src/main/res/) | Launcher artwork, splash screen and Android resources |

The source retains upstream desktop and iOS modules. This preview targets Android. Internal package names still use `com.metrolist` for compatibility with the shared code.

## Troubleshooting

**A mix is missing.** Check that listening history is enabled. The default minimum play time is five seconds. The app ranks related catalog tracks and familiar artists on your device, excludes recent plays and limits each lead artist to two songs. An empty result hides the section.

**Songs don’t overlap.** Let a local playback queue advance naturally. Transition needs a prepared next track. Check the same-album setting, repeat-one mode and the stop-after-song timer. Remote playback uses the other device’s controls.

**A saved track will not resume.** Try opening it again from Search. Check your network and any sign-in request from YouTube Music. During Android 15 emulator testing, some signed-out streams failed while another played and paused successfully.

**Lyrics or credits are missing.** Check the lyrics provider in Settings. Some recordings have no synced lyrics or songwriter data.

**The APK will not update.** Check that the package and signing key match your installed copy. A locally built debug APK can have a different key.

## Support and contributions

For help, email [lessai.support@gmail.com](mailto:lessai.support@gmail.com). Include the app version, Android version, device model, steps to reproduce and what you expected. Remove account details, cookies and tokens from screenshots and logs.

For code changes, describe the problem, list the devices or emulators you tested and include before-and-after screenshots for visual changes. Keep unrelated changes in separate pull requests.

## Credits and license

**Shazam Creations** is the solo developer of the Spotifly fork and maintains its Android design, branding and website.

**[Metrolist and its contributors](https://github.com/MetrolistGroup/Metrolist/graphs/contributors)** built the underlying client, playback engine, library and integrations. This fork started from [revision 33f3d2d](https://github.com/MetrolistGroup/Metrolist/tree/33f3d2d). Thanks also to [InnerTubeX](https://github.com/MetrolistGroup/innertubex), [MusicRecognizer](https://github.com/aleksey-saenko/MusicRecognizer), [metroserver](https://github.com/MetrolistGroup/metroserver) and [Opus](https://github.com/xiph/opus).

The Android project is distributed under the [GNU General Public License v3](LICENSE). Third-party components retain their own licenses. Music, lyrics, trademarks and cover art belong to their respective owners.

Spotifly is independent of Spotify, Google, YouTube and the Metrolist team. Review the terms of your music provider before use. The [upstream project](https://github.com/MetrolistGroup/Metrolist) warns that unofficial access may conflict with YouTube’s terms.
