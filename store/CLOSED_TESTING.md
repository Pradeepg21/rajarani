# Closed testing — Raja Mantri Chor Sipahi

Everything needed to publish version 1.0 to a closed testing track on Google Play.
Store text and graphics are in [`listing.md`](listing.md).

| Item | Value |
|---|---|
| App name | Raja Mantri Chor Sipahi |
| Package | `com.satya.rajarani` (cannot be changed after the first upload) |
| Version | 1.0 (versionCode 1) |
| Upload file | `store/release/raja-mantri-chor-sipahi-v1.0.aab` (built locally; not in git) |
| Privacy policy URL | https://pradeepg21.github.io/rajarani/privacy-policy.html |
| Support / contact | support.satyadigital@gmail.com |
| Min / target Android | 7.0 (API 24) / API 37 |

---

## Step 0 — Turn on internet play (Firebase, one time, ~5 minutes)

Room-code games need a Firebase Realtime Database. Without it the app still works, but the
"Play over the internet" section is hidden and only Wi-Fi play is offered.

1. Open https://console.firebase.google.com and sign in with your Google account.
2. **Create a project** → name it `rajarani` → you can turn **off** Google Analytics (the app doesn't use it) → Create.
3. Left menu **Build → Realtime Database → Create Database**.
   - Location: **Singapore (asia-southeast1)** is closest to India.
   - Security rules: choose **Start in locked mode** → Enable.
4. Open the **Rules** tab, replace everything with the contents of [`firebase/database.rules.json`](../firebase/database.rules.json) and press **Publish**.
5. On the **Data** tab, copy the URL shown at the top, for example
   `https://rajarani-1a2b3-default-rtdb.asia-southeast1.firebasedatabase.app`
6. Put it in `app/src/main/res/values/config.xml` (`firebase_db_url`) and rebuild the AAB.

The free **Spark plan** is enough for testing: 100 phones connected at the same time
(about 25 games), 1 GB stored and 10 GB downloaded per month. A game uses well under 1 MB.
If the app grows past that, switch to the pay-as-you-go **Blaze** plan.

Once in a while, delete leftover rooms (from apps that were closed unexpectedly):
Realtime Database → Data → hover over `rooms` → delete. Games in progress will end, so do it when nobody is playing.

## Step 1 — Create the app in Play Console

1. https://play.google.com/console → **Create app**.
2. App name `Raja Mantri Chor Sipahi`, default language **English (India) – en-IN**, **Game**, **Free**.
3. Accept the declarations → Create app.

## Step 2 — Store listing (Grow users → Store presence → Main store listing)

- Short and full description: copy from [`listing.md`](listing.md).
- App icon: `store/graphics/icon_512.png`
- Feature graphic: `store/graphics/feature_graphic_1024x500.png`
- Phone screenshots: up to 8 from `store/screenshots/phone/` (suggested: 01, 02, 03, 04, 05, 06, 07, 08)
- 7-inch and 10-inch tablet screenshots: `store/screenshots/tablet7/`, `store/screenshots/tablet10/` (optional)
- Category: **Card**. Contact email: **support.satyadigital@gmail.com** (shown publicly on the store page).
- Add **Hindi – hi-IN** as a translation if you want the Hindi short description shown to Hindi users.

## Step 3 — App content (Policy → App content)

| Section | Answer |
|---|---|
| Privacy policy | https://pradeepg21.github.io/rajarani/privacy-policy.html |
| Ads | No, my app does not contain ads |
| App access | All functionality is available without special access (no login) |
| Content rating | Run the IARC questionnaire: category **Game**. Violence, fear, sexuality, language, drugs: **No**. Gambling: **No real-money gambling, no simulated gambling** (it is a points-based chit game). User interaction: **Yes, users can interact** (room-code multiplayer shares the player nickname with other players), no chat, no sharing of location. Expected rating: Everyone / PEGI 3 / IARC 3+ |
| Target audience | **13 and over** is the simplest choice. Choosing younger ages brings in the Families policy and extra review. |
| News app | No |
| Data safety | See below |
| Government app | No |
| Financial features | None |
| Health | None |

### Data safety form

1. **Does your app collect or share any of the required user data types?** → **Yes**
2. **Is all of the user data collected by your app encrypted in transit?** → **Yes** (HTTPS to Firebase)
3. **Do you provide a way for users to request that their data is deleted?** → **No.** Room data is deleted automatically when the game ends, and no account exists to delete. If Play asks for a reason, say that data is deleted automatically when the game ends.
4. Data types: tick only these two.

| Data type | Collected | Shared | Processed ephemerally? | Required or optional | Purpose |
|---|---|---|---|---|---|
| Personal info → **Name** (the nickname typed for internet games) | Yes | No | No | Optional (users can play offline or type any nickname) | App functionality |
| App activity → **App interactions** (game moves in internet games) | Yes | No | No | Optional | App functionality |

Firebase is Google's service acting for you as a service provider, so this is not "sharing".
Nothing else is collected: no location, contacts, device IDs, analytics or crash logs.

### Permissions declaration (only if Play asks)
- `INTERNET`, `ACCESS_NETWORK_STATE`: internet games with a room code.
- `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `ACCESS_LOCAL_NETWORK`: same-Wi-Fi/hotspot games and finding rooms nearby.
- `VIBRATE`: haptic feedback.

## Step 4 — Closed testing track

1. **Test and release → Testing → Closed testing → Create track** (or use the default "Closed testing – Alpha").
2. **Countries/regions**: add India (and any others your testers are in).
3. **Testers**: create an email list with the testers' Gmail addresses, or use a Google Group. Feedback email: support.satyadigital@gmail.com.
4. **Create new release**:
   - Play App Signing: accept (Google keeps the app signing key; your file `keystore/upload-keystore.jks` is the **upload key**).
   - Upload `store/release/raja-mantri-chor-sipahi-v1.0.aab`.
   - Release name: `1.0`
   - Release notes: copy the block below.
5. **Review release → Start rollout to Closed testing**. The first review usually takes from a few hours to a few days.
6. Once approved, copy the **opt-in link** from the track's Testers tab and send it to testers.

> **New personal developer accounts:** to publish to production later, Google requires a closed test
> with **at least 12 testers opted in for 14 days in a row**. Invite a few more than 12 in case some drop out.

### Release notes (paste into the release)
```
<en-IN>
First test version of Raja Mantri Chor Sipahi!
• Play vs computer, with friends on one phone, or online
• Online: create a room and share the 6-letter code with friends anywhere, or play on the same Wi-Fi
• Real paper chits, English + Hindi, scoreboard, rule book and help
Please report bugs and ideas to the feedback link. Thank you!
</en-IN>
<hi-IN>
राजा मंत्री चोर सिपाही का पहला टेस्ट वर्ज़न!
• कंप्यूटर के साथ, एक फ़ोन पर दोस्तों के साथ, या ऑनलाइन खेलें
• ऑनलाइन: रूम बनाएँ और 6 अक्षर का कोड कहीं भी बैठे दोस्तों को भेजें, या एक ही Wi-Fi पर खेलें
• असली जैसी पर्चियाँ, हिंदी + अंग्रेज़ी, स्कोरबोर्ड, नियम पुस्तिका और मदद
कोई गड़बड़ी या सुझाव हो तो फ़ीडबैक लिंक पर बताएँ। धन्यवाद!
</hi-IN>
```

### Message for testers
```
Hi! Please help me test my game "Raja Mantri Chor Sipahi".
1) Open this link on your Android phone and tap "Become a tester": <opt-in link>
2) Install the app from the Play Store link on that page.
3) Try all modes, especially Play Online → Create a Room, and share the code with another tester.
Please keep the app installed for at least 14 days. Send bugs or ideas to support.satyadigital@gmail.com
```

## What to test
- [ ] Play vs Computer: a full 5-round game, scoreboard, final ranking, history saved
- [ ] Play with Friends: 2, 3 and 4 people on one phone; the "pass the phone" screen hides chits
- [ ] Internet: create a room on mobile data, join from another phone on a different Wi-Fi, play to the end
- [ ] Internet: a player closes the app mid-game, and the computer takes their seat within about a minute
- [ ] Internet: the host leaves, and the other players see "host ended the game"
- [ ] Wi-Fi: host and join on the same Wi-Fi, and through a phone hotspot
- [ ] Rule Book, Help, Settings (sound/vibration), Hindi text displays correctly
- [ ] Tablet and small phone layouts

## Privacy policy hosting
The privacy policy is hosted with GitHub Pages from the `docs/` folder of this repo:
https://pradeepg21.github.io/rajarani/privacy-policy.html
Paste this link into Play Console → Policy → App content → Privacy policy. Edits to `docs/privacy-policy.html`
go live a minute or two after they are pushed to `main`.

## Keep safe (never upload to GitHub)
- `keystore/upload-keystore.jks` and `keystore.properties`: the upload key and its password. Back them up
  (e.g. to a private Google Drive folder). If they are lost, you can ask Google Play support to reset the upload key.
