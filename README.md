# SuperSant Sikhi

A quiz about the Sikh faith for children and families: fifteen questions, four answers, four lifelines, and a star
for every one you get right. Veer and Noor cheer you on. Play alone, or in teams with the game on the TV.

- 687 questions in five levels, plus The Big Climb through all of them
- Questions don't repeat until a level has run out, and the answers are in a new order every time
- Family game for 2 to 6 teams, each at its own level
- Runs on phones, tablets and Google TV, with its own full-screen TV picture: see [docs/TV_SETUP.md](docs/TV_SETUP.md)
- Tells you on the home screen when there is a new version, and updates itself
- No ads, accounts or tracking

## Download

**[supersant.apk](https://github.com/GSP1/supersant-sikhi/raw/main/supersant.apk)**: version 1.4, one file for phones, tablets and Google TV.

On a TV, open that link in a downloader app or web browser, then allow it to install apps when asked.
From version 1.4 on, the app says when there is a newer one and installs it itself. Trophies and best scores stay.

## Putting out a new version

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run the tests below, then `./gradlew :app:assembleRelease`.
3. `python3 tools/publish.py "What is new, in a line"`, then commit and push. Everyone's app offers it the next time it is opened.

**Every version has to be signed with the same key**, or Android refuses it and the app has to be removed first, trophies and
all. `publish.py` checks this. The key is not in this repository and must never be: it is public.

## Build

Open the folder in Android Studio, or:

```
./gradlew :app:assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew :app:bundleRelease        # the file Google Play wants
```

Built for Android 17 (API 37). Runs on Android 7 and later, and on Google TV and Android TV from the same file.

For Google Play, first take the two update permissions out of `AndroidManifest.xml`: Play does its own updating.

Without a signing key, release builds use the debug key: fine for your own phones, refused by Google Play. For Play, make
an upload key in Android Studio and add a `keystore.properties` file next to this one. Git ignores it; keep a safe copy.

```
storeFile=upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

## Questions

They live in `content/` as plain text, one per line. `content/README.txt` explains the format. After editing:

```
python3 tools/build_questions.py
```

That checks every line, rebuilds the app's question file and writes `docs/question-bank.csv`, a spreadsheet with
columns for a reviewer's name and notes. **Please have a Granthi or Punjabi school teacher read it before you publish.**

## Where things are

| Folder | What it holds |
| --- | --- |
| `app/src/main/java/.../game` | The rules, with no Android in them |
| `app/src/main/java/.../ui` | The screens |
| `app/src/main/java/.../tv` | The links to a TV |
| `tv/` | The TV page, also packed inside the app |
| `content/` | The questions |
| `art-src/`, `tools/art/` | Character pictures at full size, and the scripts that prepare them: see [docs/CHARACTERS.md](docs/CHARACTERS.md) |

## Tests

```
./gradlew testDebugUnitTest -Proborazzi.test.record=true   # rules, tap-through games, pictures of every screen in app/build/shots
node tools/check_tv.js                                     # draws the TV page from real messages into app/build/tv
```

## Credits

Lettering: Baloo Paaji 2 and Mukta Mahee by Ek Type, under the SIL Open Font License (`fonts-src/`).
