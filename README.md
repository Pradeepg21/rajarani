# Raja Mantri Chor Sipahi · राजा मंत्री चोर सिपाही

<img src="docs/logo.png" width="160" align="right" alt="Paper chits: Raja 1000, Mantri 800, Chor 0, Sipahi 500">

The classic Indian chit game for Android, in English and Hindi.

- **Play vs Computer:** you against three computer players, offline
- **Play with Friends:** 2–4 people pass one phone, and the computer fills empty seats
- **Play Online:** create a room and share the 6-letter code with friends anywhere (internet), or play on the same Wi-Fi / hotspot without internet
- Paper chits that look real, a round-by-round scoreboard, game history, a rule book and help

## Build

Open in Android Studio, or:

```
./gradlew assembleDebug        # debug APK
./gradlew bundleRelease        # signed AAB (needs keystore.properties, see below)
./gradlew testDebugUnitTest    # unit tests
```

Kotlin, Android Views and Canvas. The only libraries are AndroidX AppCompat, Core and Material. minSdk 24, targetSdk 37.

### Release signing
`keystore.properties` and `keystore/` are kept out of git. Create `keystore.properties` in the project root:
```
storeFile=keystore/upload-keystore.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

### Internet play
Room-code games relay messages through a Firebase Realtime Database over its REST API (no Firebase SDK).
Put the database URL in `app/src/main/res/values/config.xml` (`firebase_db_url`) and publish the rules in
[`firebase/database.rules.json`](firebase/database.rules.json). With an empty URL, the app offers only Wi-Fi play.

To run the transport test against a database: `RR_RTDB=<database url> ./gradlew testDebugUnitTest`.

## Project layout
| Path | What |
|---|---|
| `app/src/main/java/.../core` | Game rules (`GameEngine`, `Model`), controllers for offline/host/client, preferences, sounds |
| `app/src/main/java/.../net` | Wi-Fi play (`Lan.kt`), internet play (`Cloud.kt`), shared interfaces (`Transport.kt`) |
| `app/src/main/java/.../ui` | Screens, paper chit drawing (`ChitView`), table (`TableView`) |
| `store/` | Play Store listing text, graphics, screenshots, closed-testing guide |
| `docs/` | Website and privacy policy (GitHub Pages) |

## Privacy
See the [privacy policy](docs/privacy-policy.html). Support: support.satyadigital@gmail.com.
