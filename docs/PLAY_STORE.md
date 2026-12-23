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
| Internet / data collection | ❌ No `INTERNET` permission; no SDKs |
| Sensitive access without disclosure | ✅ Prominent disclosure dialog with explicit **Agree** before *every* path to notification access (onboarding, Dashboard, Settings) |
| Outdated target API | ✅ `targetSdk 36` (check Play Console → *Policy status* for the current requirement before each release) |
| Third-party brands in metadata (impersonation) | ✅ Listing uses generic wording + "not affiliated" disclaimer; no third-party logos |

> **Honest note:** no one can guarantee approval. Play review is partly human and policies change.
> The above removes every known trigger. If a reviewer asks a question, answer with the
> justifications in section 3. Don't remove the disclosure or add permissions to work around one.

Verify before uploading. The merged manifest of the release bundle must contain **only** these
`uses-permission` entries:

```
android.permission.POST_NOTIFICATIONS
android.permission.RECEIVE_BOOT_COMPLETED
```

Check in Android Studio: open `app/src/main/AndroidManifest.xml` → **Merged Manifest** tab with the
`playRelease` variant selected. Library-added permissions such as `WAKE_LOCK` or
`ACCESS_NETWORK_STATE` are fine, but there must be no `INTERNET`, SMS or battery permissions.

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

> Kural Pay turns your phone into a payment soundbox. When money arrives in your UPI or bank app,
> Kural Pay reads the payment notification and announces it out loud with the sender's name and amount:
> "Ramesh அவர்களிடமிருந்து 500 ரூபாய் வந்துள்ளது".
>
> • Voice announcements in Tamil, Hindi or English
> • Works with popular UPI payment apps and bank apps that show payment notifications. You choose which apps
> • Never announces the same payment twice
> • Today's total, 7-day chart, searchable history and CSV export
> • Quiet hours, minimum amount, volume boost and speaking speed
> • Private by design: no internet permission, no ads, no tracking. Nothing leaves your phone
>
> How it works: with your permission, Kural Pay uses Android's notification access to read payment
> notifications from the apps you select. It does not make or request payments and never asks for
> your UPI PIN or bank details.
>
> Kural Pay is an independent app. It is not affiliated with, endorsed by or sponsored by NPCI or any
> bank or payment app.

**Category:** Finance. **Contact email:** required. **Privacy policy URL:** host
[`docs/PRIVACY_POLICY.md`](PRIVACY_POLICY.md) (GitHub Pages / Google Sites) after adding the email.

**Graphics:** 512×512 icon, 1024×500 feature graphic, and 2–8 screenshots.
- Use **made-up names** ("Ramesh", "Priya") in screenshots, never real people's payments.
- **No third-party logos or app icons** in any graphic. In History screenshots, prefer showing
  the "All" filter rather than a chip that names another company's app.

## 3. App content declarations

### Data safety
Play counts data as "collected" only if it leaves the device. Kural Pay has no internet permission.

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all user data encrypted in transit? | Not applicable (no data leaves the device) |
| Can users request deletion? | Yes: in-app "Clear payment history", or uninstall |

### Permissions and sensitive APIs: what to tell reviewers

| Permission / API | Justification |
|---|---|
| **Notification listener** (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Core and only function: detect incoming payments from the user-selected payment apps' notifications and announce them aloud. A prominent in-app disclosure with an explicit **Agree** button is shown before the user is sent to the system screen. Notifications from other apps are discarded without being stored. Nothing leaves the device (no `INTERNET` permission). |
| `RECEIVE_BOOT_COMPLETED` | Reconnect the notification listener and prepare text-to-speech after a reboot so announcements keep working. |
| `POST_NOTIFICATIONS` | Optional, user-enabled "Kural Pay is listening" status notification. |

### Other forms
- **Ads:** No.
- **Content rating:** answer the questionnaire; expected rating: Everyone.
- **Target audience:** 18+. Not designed for children.
- **Financial features:** the app does **not** provide payments, transfers, loans, credit or banking.
  It only reads payment notifications on the device.
- **Government / news / health:** No.

## 4. Pre-launch checklist

- [ ] `gradlew.bat test` passes
- [ ] Merged manifest (`playRelease`) has no SMS, battery-exemption, `INTERNET` or `QUERY_ALL_PACKAGES` permission
- [ ] Release build on a real phone: the disclosure dialog appears before notification access, from onboarding **and** from the Dashboard card
- [ ] A real ₹1 payment is announced, with the paying app's icon in the list
- [ ] Reboot test: payment announced without opening the app
- [ ] Listing text and graphics contain no third-party brand names or logos
- [ ] Privacy policy hosted, contact email filled in
- [ ] `versionCode` increased
