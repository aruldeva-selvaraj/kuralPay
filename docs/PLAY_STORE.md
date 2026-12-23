# Kural Pay — Google Play release guide

Publish the **`play`** flavor only. The `full` flavor (bank SMS + battery-exemption dialog) is for
sideloading and must **never** be uploaded to Play.

## Policy design: what the `play` build avoids

| Possible rejection trigger | Status in `play` |
|---|---|
| SMS / Call Log permissions (restricted) | ❌ Not declared; SMS exists only in `full` |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (restricted) | ❌ Not declared; users are sent to the battery list screen instead, which needs no permission |
| `QUERY_ALL_PACKAGES` (restricted) | ❌ Not declared; a launcher-intent `<queries>` entry plus named packages, which Play allows |
| Accessibility Service misuse | ❌ Not used |
| Foreground service types (Android 14+ declarations) | ❌ No foreground service |
| Internet / data collection | ✅ No servers, analytics or ads SDKs. Only Google Play Billing, which talks to the Play Store app on the phone |
| Sensitive access without disclosure | ✅ Prominent disclosure dialog with explicit **Agree** before *every* path to notification access (onboarding, Dashboard, Settings) |
| Outdated target API | ✅ `targetSdk 36` (check Play Console → *Policy status* for the current requirement before each release) |
| Third-party brands in metadata (impersonation) | ✅ Listing uses generic wording + "not affiliated" disclaimer; no third-party logos bundled. App icons shown in the payment list come from the phone at runtime, and screenshots must avoid them (section 2) |
| Debug / test tools in production | ✅ Debug tab and test tools removed; raw-notification recording forced off |

> **Honest note:** no one can guarantee approval. Play review is partly human and policies change.
> The above removes every known trigger. If a reviewer asks a question, answer with the
> justifications in section 3. Don't remove the disclosure or add permissions to work around one.

Verify before uploading. The merged manifest of the release bundle must contain **only** these
`uses-permission` entries:

```
android.permission.POST_NOTIFICATIONS
android.permission.RECEIVE_BOOT_COMPLETED
com.android.vending.BILLING            (added by the Play Billing library)
```

The billing library may also add `INTERNET` / `ACCESS_NETWORK_STATE`. That's fine: the app's
texts say "no servers, no analytics", not "no internet permission". Payment data still never
leaves the phone; only Google Play talks to Google.

Check in Android Studio: open `app/src/main/AndroidManifest.xml` → **Merged Manifest** tab with the
`playRelease` variant selected. Library-added permissions such as `WAKE_LOCK` or
`ACCESS_NETWORK_STATE` are fine. There must be no SMS or battery-exemption permission. If
`INTERNET` appears, it must come only from the Play Billing library (the app's own wording no
longer claims "no internet permission").

## 1. Build the bundle

```
copy keystore.properties.example keystore.properties   :: then fill it in (once)
gradlew.bat test
gradlew.bat bundlePlayRelease
```

Output: `app/build/outputs/bundle/playRelease/app-play-release.aab`

Before each update, increase `versionCode` in `app/build.gradle.kts`. Enrol in **Play App Signing**
when you create the app, and back up `kural-pay-release.jks` and its passwords: that's your upload key.

## 2. Store listing (generic wording, no third-party brand names)

**App name:** Kural Pay - UPI Payment Voice Alert

**Short description (≤ 80 chars):**
Hear every UPI payment you receive, spoken aloud in Tamil, Hindi or English.

**Full description:**

> Kural Pay turns your phone into a payment speaker. When money arrives in your UPI or bank app,
> Kural Pay reads the payment notification and announces it out loud with the sender's name and amount:
> "Ramesh அவர்களிடமிருந்து 500 ரூபாய் வந்துள்ளது".
>
> • Voice announcements in Tamil, Hindi or English
> • Works with popular personal and business UPI apps and bank apps that show payment notifications. You choose which apps
> • Pauses your music or video while it announces, then continues it
> • Works with Bluetooth speakers: wakes a sleeping speaker so no word is cut off
> • Never announces the same payment twice
> • Today's total, 7-day chart, searchable history and CSV export
> • Quiet hours, minimum amount, volume boost and speaking speed
> • Private by design: no ads, no tracking. Your payments never leave your phone
> • Free for 14 days, then ₹250 per year through Google Play. Cancel any time
>
> How it works: with your permission, Kural Pay uses Android's notification access to read payment
> notifications from the apps you select. It does not make or request payments and never asks for
> your UPI PIN or bank details.
>
> Kural Pay is an independent app. It is not affiliated with, endorsed by or sponsored by NPCI or any
> bank or payment app.

**Category:** Business (the app is a shop-counter payment speaker). Finance also fits, but
Business avoids being grouped with loan and banking apps that get extra review in India.
**Contact email:** required. **Privacy policy URL:** host
[`docs/PRIVACY_POLICY.md`](PRIVACY_POLICY.md) (GitHub Pages / Google Sites) after adding the email.

**Graphics:** 512×512 icon, 1024×500 feature graphic, and 2–8 screenshots.
- Use **made-up names** ("Ramesh", "Priya") in screenshots, never real people's payments.
- **No third-party logos or app icons** in any graphic. ⚠️ The Dashboard and History now show
  each payment app's real icon. Take screenshots on a phone or emulator **without** those apps
  installed, so the rows show the payer's initial instead.
- Don't screenshot the first onboarding page (it names GPay, PhonePe, Paytm and BHIM) or the
  Settings → UPI apps list (it shows their names).
- In History screenshots, show the "All" filter rather than a chip that names another company's app.

## 3. App content declarations

### Data safety
Play counts data as "collected" only if it leaves the device. Kural Pay never sends payment,
notification or settings data off the phone.

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all user data encrypted in transit? | Not applicable (no data leaves the device) |
| Can users request deletion? | Yes: in-app "Clear payment history", or uninstall |
| Purchase history (Pro subscription) | Handled by Google Play Billing; the app only checks ownership on the phone and sends nothing to you. Read the current Play Console help for "Google Play Billing" in the Data safety form before answering, as Google's guidance for this changes |

### Permissions and sensitive APIs: what to tell reviewers

| Permission / API | Justification |
|---|---|
| **Notification listener** (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Core and only function: detect incoming payments from the user-selected payment apps' notifications and announce them aloud. A prominent in-app disclosure with an explicit **Agree** button is shown before the user is sent to the system screen. Notifications from other apps are discarded without being stored. Notification and payment data never leave the device (no servers, no analytics). |
| `RECEIVE_BOOT_COMPLETED` | Reconnect the notification listener and prepare text-to-speech after a reboot so announcements keep working. |
| `POST_NOTIFICATIONS` | Optional, user-enabled "Kural Pay is listening" status notification. |
| `<queries>` launcher intent (package visibility) | Lists the user's installed payment and bank apps so they can choose which ones to listen to, and shows each app's own icon next to its payments. On-device only; not `QUERY_ALL_PACKAGES`. |
| Audio focus (pausing other apps' media) | Standard `AUDIOFOCUS_GAIN_TRANSIENT` during an announcement so it can be heard; user can switch it off. |

### Other forms
- **Ads:** No.
- **Content rating:** answer the questionnaire; expected rating: Everyone.
- **Target audience:** 18+. Not designed for children.
- **Financial features:** the app does **not** provide payments, transfers, loans, credit or banking.
  It only reads payment notifications on the device.
- **Government / news / health:** No.

## 4. Pro subscription, promo codes and Automatic protection

The app gives every new install a **14-day free trial** (counted from first install, no sign-up).
After that, payments are still saved and shown, but only **Kural Pay Pro** announces them.
Only `playRelease` builds have the paywall; debug builds and the `full` flavor are never locked.

### 4.1 One-time setup in Play Console
1. **Payments profile:** *Setup → Payments profile*: link or create a merchant account (bank,
   PAN/GST details). Required before you can create paid products.
2. **Upload a build first:** products can only be created after a release with the billing
   library is uploaded (internal or closed testing is enough).
3. **Subscription:** *Monetize with Play → Products → Subscriptions → Create subscription*
   - Product ID: **`kural_pro`** (must match `ProProducts.SUBSCRIPTION`; can never be reused)
   - Name: Kural Pay Pro
   - Base plan ID: **`yearly`**, type **auto-renewing**, billing period **1 year**,
     price **₹250** (let Play convert other countries, or make it India-only)
   - **Do not add a Play free-trial offer.** The app already gives 14 days without sign-up.
   - Activate the base plan.
4. **Lifetime product for free users:** *Products → One-time products → Create*
   - Product ID: **`kural_pro_lifetime`**, any price (for example ₹999). The app never shows a
     buy button for it; it exists only so promo codes can unlock Pro forever.
   - Activate it.

### 4.2 Promo codes
| Goal | How |
|---|---|
| **KURALFREE**: a free period for anyone you share it with | *Monetize → Promotions → Create promotion → Custom code* → code **KURALFREE**, product **`kural_pro`**, choose the free period, a redemption limit and an end date. ⚠️ Anyone who learns the code can use it until the limit. After the free period the subscription **renews at ₹250** unless the person cancels: tell them. |
| **Free forever** for one specific person | *Promotions → Create promotion → One-time codes* → product **`kural_pro_lifetime`** → Play generates single-use codes. Give one code to each person. |

The person redeems a code in the app (**Settings → Kural Pay Pro → Have a promo code?**, which opens
Play's redeem screen) or in the Play Store app (*profile → Payments & subscriptions → Redeem code*).
The app picks it up when they return. Promo codes must be given away free, never sold.

### 4.3 Automatic protection
*Release → App integrity → Automatic protection → Turn on.* Requires **Play App Signing**.
After the next release, copies of the app installed outside Google Play (for example an APK
shared on WhatsApp) ask the user to get Kural Pay from Play. Keep it on.

### 4.4 Testing purchases
1. *Setup → License testing*: add your own and your testers' Gmail accounts. Their purchases
   are free test purchases, and a yearly subscription renews every 30 minutes in testing.
2. Install the app **from the Play testing link** (not from Android Studio) on a phone signed
   in with a license tester account.
3. Check:
   - Settings → Kural Pay Pro shows "Free trial: 14 days left" and the ₹250 price
   - Subscribe: Pro becomes active
   - Cancel in Play, wait for expiry: back to trial or "Free trial ended"
   - Redeem a KURALFREE and a one-time code
4. **Testing the end of the trial:** set the phone's date 15 days ahead. The Dashboard shows the
   red "Free trial ended" card, and a ₹1 payment is saved but not announced.

## 5. Before production: account requirements

- **New personal developer accounts** must run a **closed test with at least 12 testers opted in
  for 14 days in a row** before Play lets you apply for production. Start this early (family,
  friends, other shop owners). Organisation accounts are exempt.
- **16 KB memory pages:** apps targeting Android 15+ must support 16 KB pages. Kural Pay has no
  native code of its own; confirm with Android Studio → *Build → Analyze APK* that the bundle has
  no `lib/` folder, or that any `.so` files there are 16 KB-aligned.

## 6. Pre-launch checklist

- [ ] `gradlew.bat test` passes
- [ ] Merged manifest (`playRelease`) has no SMS, battery-exemption or `QUERY_ALL_PACKAGES` permission (`INTERNET` only if added by Play Billing)
- [ ] Play Console → *App content → App access*: "All functionality available without special access", plus a note for reviewers: "Tap the Test voice button on the Dashboard to hear an announcement. Real announcements need payment notifications from a UPI app."
- [ ] Play Console → *App content → Financial features*: "My app doesn't provide any financial features"
- [ ] Contact email filled in, in the privacy policy and the store listing
- [ ] Release build on a real phone: the disclosure dialog appears before notification access, from onboarding **and** from the Dashboard card
- [ ] A real ₹1 payment is announced, with the paying app's icon in the list
- [ ] Reboot test: payment announced without opening the app
- [ ] Listing text and graphics contain no third-party brand names or logos (screenshots taken
      without payment apps installed, so no real app icons appear)
- [ ] Bottom bar shows only Dashboard · History · Settings (no Debug)
- [ ] **Release build tested on a phone** (`installPlayRelease`): R8 obfuscation only applies to
      release, so check that payments are announced, History opens and settings survive an app update
- [ ] `app/build/outputs/mapping/playRelease/mapping.txt` saved privately for this `versionCode`
- [ ] Pro: `kural_pro` (yearly, ₹250) and `kural_pro_lifetime` active; purchase, cancel and
      promo codes tested with a license tester (section 4.4)
- [ ] Automatic protection turned on
- [ ] Closed test: 12+ testers for 14 days (new personal accounts only)
- [ ] Privacy policy hosted, contact email filled in
- [ ] `versionCode` increased
