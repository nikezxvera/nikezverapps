# Private Google Play testing for Android Auto (draft)

Goal: get Maps and Cats listed in Android Auto without a public Play Store release, by installing it through a private Play test track,
so Android Auto sees a Play-installed app. This is a plan, not a promise: **nobody has confirmed that this is what Android Auto checks**
(see `docs/NATIVE.md`, "Car listing"). Do the adb check first if a PC is handy: `adb logcat | grep CAR.VALIDATOR`, reconnect Android Auto,
look for `DENIED ... app.mapsandcats`.

Facts below that came from search results, not Google's own current pages, are marked (verify).

## What it costs and takes
- A Google Play developer account (one-time registration fee, amount to check in Play Console) and identity verification (government ID,
  address, can take days) (verify).
- Accounts created after 13 Nov 2023 must run a closed test with 12+ testers for 14 days **before production access**
  ([Google's help page](https://support.google.com/googleplay/android-developer/answer/14151465)). We do not want production. An **internal
  testing** track is separate, up to 100 testers (verify) and normally needs no review (verify).
- Needs a Google account for the tester (you).

## Things in our app that Play will not accept as they are
1. **In-app APK updater.** The app has `REQUEST_INSTALL_PACKAGES` and downloads APKs from GitHub. Play restricts that permission and forbids apps
   updating themselves outside Play (verify the exact policy). Plan: a separate Gradle **flavor "play"** with the updater, the permission and the
   update UI removed. The GitHub flavor stays as it is.
2. **Target SDK.** We target API 34. Play requires new apps/updates to target a recent level (API 35 was required from Aug 2025; the level is higher
   now) (verify the current number in Play Console). Raising targetSdk needs a test pass (edge-to-edge, foreground service types, permissions).
3. **Signing.** Play App Signing re-signs the app with Google's key. A Play-installed app and our GitHub APK would then have different signatures
   and cannot update each other: uninstall one before installing the other. Play can instead be told to use our existing key at enrolment
   (upload via the Play export tool) (verify). Decide before the first upload because it cannot be changed later.
4. **Store listing and policy forms** (privacy policy URL, data safety, content rating, ads, location use). Location is used for navigation only;
   no accounts, no analytics. A privacy policy page can live on this repo's GitHub Pages.
5. **Android for Cars.** Navigation-category car apps get an extra quality review on Play for production; whether an internal test track is exempt
   is unknown (verify in Play Console's Android for Cars section).

## Steps (once a decision is made)
1. Create the developer account and finish identity verification.
2. Create the app in Play Console (name Maps and Cats, package `app.mapsandcats`, free). Choose the signing option (point 3).
3. Add the `play` flavor: no updater, no `REQUEST_INSTALL_PACKAGES`, targetSdk raised; build an `.aab` (`./gradlew bundlePlayRelease`) in CI.
4. Testing > Internal testing > create a release, upload the `.aab`, add your Google account as a tester, copy the opt-in link.
5. On the phone: open the opt-in link, accept, install Maps and Cats from the Play Store page.
6. Android Auto: reconnect the phone to the Essgoo, open Customise launcher, tick Maps and Cats. If it is still missing, Play does not solve it for
   this app and we stop spending effort on the car.

## Decision for the owner
Spend the fee and the setup time (flavor, target SDK, signing, store forms), or park the car and finish the phone-native app first (current plan)?
