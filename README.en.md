# Muse Auto Approve for Android

[日本語](README.md) | [English](README.en.md) | [繁體中文](README.zh-TW.md)

An unofficial Android client for [Muse](https://muse.ai/). It automatically approves only the low-risk approval cards you have explicitly trusted, and leaves everything else for you to review.

This is the Android port of the desktop Chrome extension [muse-auto-approve](https://github.com/tonbiattack/muse-auto-approve), with the same decision rules reimplemented in Kotlin.

> **Unofficial app.** Not affiliated with Muse. Use it at your own risk and in accordance with Muse's terms of service. Auto-approval depends on Muse's UI, so it can stop working when the site changes.

## Screenshots

| Approval card and pending badge | Manual approvals |
| --- | --- |
| ![Approval card](docs/screenshots/01-approval-card.png) | ![Pending approvals](docs/screenshots/02-pending.png) |
| When Muse shows an approval card, the bell at the bottom right shows how many are waiting. Review it and choose "Allow once" or "Trust this site". | Anything you have not trusted is never clicked automatically; it waits here for review. |

| Settings | History |
| --- | --- |
| ![Settings](docs/screenshots/03-settings.png) | ![History](docs/screenshots/04-history.png) |
| Mode, trusted sites/actions/chats, language, and the emergency stop live here. | Approved, handled, waiting and failed approvals, newest first, up to 200 entries. |

| Auto-approve off | Monitoring stopped |
| --- | --- |
| ![Off](docs/screenshots/05-off.png) | ![Monitoring stopped](docs/screenshots/06-monitoring.png) |
| Nothing is automated while it is off. The banner takes you straight back. | If scanning stopped while the screen was off or the app was in the background, you are told when you return. |

> The approval cards in these screenshots are **mock cards** used to check the UI on a real device (they are not real Muse tasks). Screenshots were taken on an OPPO CPH2699 (Android 16).

## Quick start

1. **Install**: get the signed APK from [Releases](https://github.com/tonbiattack/muse-auto-approve-android/releases), or add `https://github.com/tonbiattack/muse-auto-approve-android` to [Obtainium](https://github.com/ImranR98/Obtainium).
2. **Sign in**: open the app and sign in on Muse's login screen (the session is kept in the WebView's cookies).
3. **Turn it on**: Settings → "Enable auto-approval", and accept the risk notice. It is **off** by default.
4. **Start manually**: keep the mode on "Only trusted" (the default). When an approval card appears, read it and choose "Allow once".
5. **Trust what you repeat**: if you keep approving the same site, action or chat, choose "Trust this site", "Trust this action" or "Trust this chat" from the pending list. Those are approved automatically from then on.
6. **Stop it**: tap the status chip at the top, or use "Emergency stop" in Settings.

## What it does

- Opens Muse in an in-app WebView and keeps you signed in (session cookies live in the WebView)
- Reads approval cards and auto-approves only trusted sites, chats and actions
- Auto-approval on/off, mode ("only trusted" / "allow all"), and an emergency stop
- Approval history on the device (up to 200 entries), a manual-approval list, and a notification
- Task-completed / task-failed notifications (opt-in, experimental)
- Tells you when monitoring stopped while the screen was off or the app was in the background
- Detects pending approvals in the official Muse app and notifies you (experimental; never taps)
- Japanese, English and Traditional Chinese UI

## What it does not do (by design)

- **It never auto-approves purchases or payments.** They stay manual regardless of trust settings (only a tap on "Allow once" in the app approves them).
- **It never auto-approves destructive actions** such as deletes or overwrites. Review and tap those yourself.
- **It never auto-approves actions that send secrets**, such as passwords, API keys or tokens.
- Unknown approval cards, cards missing their type or destination, and contradictory cards always stay manual. Purchases, destructive actions, secret-sending actions and unknown/incomplete/contradictory cards are never auto-approved, even in a trusted chat or with "Allow all".
- Risk checks look at the action name and body as well as the heading, so changing the heading does not bypass them.
- Downloads, pop-up windows and sites other than Muse are not handled in-app (they are handed to an external browser or blocked).
- It does not replace Muse's UI; it only displays the site in a WebView.
- Official Muse integration is **detection and notification only**. It never taps Allow or Deny in the official app.

## Official Muse app integration (experimental)

An AccessibilityService reads the official Muse app (`com.facebook.aura`) and notifies you only when an approval looks pending. **It never taps Allow or Deny.**

1. In the app, open Settings → "Official Muse app (experimental)" and turn it on.
2. Follow the prompt to device settings and enable "Muse approval watcher".
3. When the official app shows a pending approval, you get a notification. Tapping it opens the official app.

- Screen reading is limited to the official Muse app. Text is never stored or sent.
- This is independent of the WebView login and auto-approval. The existing WebView mode keeps working.
- The official approval card has not been verified while signed in. Whether it is detected on a real approval screen is unverified. If detection fails, you simply get no notification; the official app is unaffected.
- On 2026-12-14, on an OPPO A201OP (Android 12), the service was enabled and the official app's sign-in screen produced no false notification. The approval card itself remains unverified.
- Purchases, payments, deletes and other important actions stay manual in the official app.

## Install

Signed APKs are published on [Releases](https://github.com/tonbiattack/muse-auto-approve-android/releases). [Obtainium](https://github.com/ImranR98/Obtainium) is the easiest way to follow updates.

### Installing with Obtainium

1. In Obtainium, choose "Add app" and paste
   `https://github.com/tonbiattack/muse-auto-approve-android`
2. Leave the repository type on auto-detect (GitHub Releases).
3. The latest release's `muse-auto-approve-vX.Y.Z.apk` is installed.

You can also use the deep link
`obtainium://add/https://github.com/tonbiattack/muse-auto-approve-android`.

### Building it yourself

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Requires JDK 21 and the Android SDK (compileSdk 36, build-tools 36.1.0).

To build a signed release locally, set these environment variables and run `:app:assembleRelease`.

| Variable | Value |
| --- | --- |
| `RELEASE_KEYSTORE_FILE` | path to the keystore |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias |
| `RELEASE_KEY_PASSWORD` | key password |

Pushing a `v*` tag makes `.github/workflows/release.yml` build a signed APK and attach it to a GitHub Release.

## Usage in detail

1. Open the app; Muse's login screen appears. Sign in.
2. While the status chip reads "Manual", nothing is automated.
3. Settings → "Enable auto-approval". You must accept the risk notice.
4. Choose the scope:
   - **Only trusted** (default): approve only the sites, chats and actions you trust.
   - **Allow all**: approve every site navigation and action Muse asks for. Purchases, destructive actions, secret-sending actions and unknown/incomplete/contradictory cards stay manual.
5. When an approval card appears, review it yourself first. If you want to trust it, use the pending list at the bottom: "Trust this site", "Trust this action" or "Trust this chat". The next one from the same source is approved automatically.
6. If anything looks wrong, tap the status chip at the top or use "Emergency stop" in Settings to stop all auto-approval immediately.

Settings → "About" links to this README (Japanese / English / Traditional Chinese) and the FAQ.

### Approval rules

Decisions are fail-closed. A card is auto-approved only when it has the evidence required for its type and does not trigger a risk check.

| Card type | Auto-approved when |
| --- | --- |
| Site navigation | It has access wording and a valid host, and matches a trusted site (subdomains optional) or mode is "allow all" |
| Upload | It has the upload policy and a valid destination site, and matches a trusted action rule that names that site, or mode is "allow all" and "include actions" is on |
| Tool action | It has a policy and action name, and matches a trusted action rule (tool name or policy, optionally scoped to a site), or mode is "allow all" and "include actions" is on |
| Purchase / payment | Never auto-approved (only "Allow once") |
| Destructive action | Never auto-approved |
| Sending secrets | Never auto-approved |
| Unknown card | Never auto-approved (the type is not guessed from the heading or body alone) |
| Incomplete or contradictory card | Never auto-approved (missing destination or policy, access and upload requested together, etc.) |

A trusted chat applies only to cards that have a known type and all required information. It never covers unknown, incomplete or contradictory cards, or risky actions. The reason an approval was sent to manual review is shown in the pending list and in History.

The app never clicks the same approval twice within 5 seconds, clicks at most one card per scan, waits at least 700 ms between clicks, and caps clicks at 12 per minute. A single approval is clicked at most 3 times before it falls back to manual. Approvals already handled stay handled across app restarts.

### Everyday shortcuts

- **Quick Settings tile**: add the "Muse Auto Approve" tile to Quick Settings to toggle the emergency stop from anywhere. When auto-approval is off, tapping the tile opens the app instead.
- **Open from the share sheet**: share a muse.ai URL from a browser and pick "Muse Auto Approve" to open it in the app. URLs from other sites are ignored, so external pages are never pulled into the WebView.
- **Dry run**: turn on "Dry run" in Settings to evaluate rules without clicking anything. Matches are recorded in History as "Planned". Turn it off and approvals that were only planned can still be approved.
- **Settings backup**: Settings → "Back up settings" exports and imports your trust rules and preferences as a JSON file. It stays on the device and contains no history, cookies or login data.
- **Risk summary**: pending cards show a short line about what will happen ("Navigate to an external site", "Upload a file"). Purchases, destructive actions and secret-sending actions come first. The reason for manual review is shown as well.

## Differences from the Chrome extension

| | Chrome extension | This app |
| --- | --- | --- |
| Runtime | Desktop Chrome | Android WebView |
| Decision logic | content scripts (JavaScript) | Kotlin (`ApprovalPolicy` / `ApprovalEngine`) |
| Injected scripts | content / shared / bridge | one script in the main world (DOM scan + click only) |
| Notifications | toolbar badge | manual approvals + task completed/failed (experimental) |
| Background | works while the tab lives | stops while the screen is off or the app is backgrounded (see below) |
| Tabs | multiple tabs | a single WebView |
| Purchases / destructive actions | automatable depending on settings | always manual |

<a id="faq"></a>
## FAQ

**Auto-approval does not happen.**
Check, in order: (1) the status chip reads "Auto" (if it reads "Manual", enable it in Settings); (2) with "only trusted", whether you have trusted that site, action or chat; (3) purchases, destructive actions, secret-sending actions and unknown/incomplete/contradictory cards are always manual by design—check the reason shown in the pending list or History; (4) approving many cards in a short time temporarily falls back to manual as a runaway guard (12 per minute, 3 clicks per approval).

**The Muse page is blank.**
On some device/WebView combinations, Muse's layout collapses to zero height and the page renders blank (seen on OPPO CPH2699 / Android 16 / WebView 158). If the same URL opens fine in Chrome, this is the cause. From v0.1.2, the app measures the viewport height and corrects `h-dvh`-style layouts ([Issue #8](https://github.com/tonbiattack/muse-auto-approve-android/issues/8)). If the page is still blank, report the device, Android version and WebView version on Issue #8. Card detection still works, so manual approval is possible even on a blank page.

**An approval card is showing but is not detected.**
Muse's page structure may have changed. Try reloading; if that does not help, open an [issue](https://github.com/tonbiattack/muse-auto-approve-android/issues) with a screenshot of the Muse screen (with personal information removed).

**I do not get notifications.**
Android 13+ requires notification permission (the app asks on first run). Check that "Notify pending approvals" / "Notify task results" are on in Settings and that the system allows notifications for the app. Scanning stops while the screen is off, so approvals during that time are not notified.

**I was signed out.**
Either the app was reinstalled, the WebView data was cleared, or Muse expired the session. Sign in again. The app never sends cookies off the device.

**Does it drain the battery?**
It scans the DOM only while Muse is on screen. Scanning stops while the screen is off or the app is in the background.

## Background, screen-off and notifications

- **Scanning stops while the screen is off (verified on a device).** On an OPPO CPH2699 (Android 16), an approval card inserted while the screen was off was not detected for 30 seconds, then was detected immediately after the screen came back on. The OS suspends WebView timers; the app cannot work around it.
- When scanning stopped, the app says so when you return ("scanning stopped while the screen was off or the app was in the background") and rescans. It does not pretend it was running.
- Approvals that arrive while scanning is stopped are **not approved until you return**; they are evaluated again after the app resumes.
- Behaviour while the app is closed is not guaranteed (there is no always-on background service).
- Settings → "Keep the screen on while monitoring" prevents screen-off while the app is in the foreground with auto-approval on (off by default; uses more battery). It does not bypass OS limits.

### Notifications

- **Pending manual approvals**: a notification while approvals are waiting (with a count). Tapping it opens the app and, when the approval was found on a trusted muse.ai URL, navigates to that chat.
- **Repeated reminders**: while approvals are still waiting, the notification repeats up to 3 times, every 3 minutes (turn off "Repeat pending reminders" in Settings). It stays quiet while the app is in the foreground. On some devices the OS freezes backgrounded apps, which can delay the reminder (seen on a Reno7 A / ColorOS: the timer stops and the reminder appears when the app runs again).
- **Task completed / failed**: when enabled in Settings. This is experimental and detects Muse's task state from the page's react-query cache, so it may not fire for every task. The same task/result is not notified twice within 30 minutes.
- You cannot approve from the notification. Approvals always happen inside the app.

### Multiple chats

- Approval cards currently on screen are evaluated regardless of chat. The pending list shows the chat name, so you can tell which chat it belongs to.
- "Trust this chat" auto-approves that chat's actions only. Per-chat lists or per-chat monitoring are not supported.

## Known limitations

- **Verification covers an emulator and an OPPO device (Android 16).** Launching, showing muse.ai, detecting an approval card, manual/auto approval, trust settings, history, Japanese UI, and recovery after screen-off were checked. Besides **test cards that mimic Muse's DOM**, auto-approval was also confirmed **against the real Muse approval flow on 2026-12-04** (the exact device and approval kind were not recorded). Changes to Muse's page structure or card DOM can break auto-approval (manual approval keeps working).
- **On some devices the Muse screen is blank.** The WebView reports the CSS viewport height as 0, collapsing Muse's `h-dvh` layout (Chrome renders it correctly). From v0.1.2 the app detects this and supplies the measured height ([Issue #8](https://github.com/tonbiattack/muse-auto-approve-android/issues/8)). Devices where the correction does not apply may still show a blank page.
- **It stops while the screen is off or the app is backgrounded.** See above.
- **Official Muse integration is detection-only.** Detection on a real approval card is unverified, and it never clicks. It runs only while the user has enabled the AccessibilityService.
- **Auto-approval is fail-closed.** The app infers the type, destination and risk from the card text, so changed Muse wording or cards missing information fall back to manual review. Cards whose heading, action name or body mentions risky words or secrets also stay manual (false positives are preferred over unsafe approvals).
- Downloads, pop-ups and `target="_blank"` links do not open in the app.
- Clearing the WebView's cookies requires signing in again. Uninstalling the app also clears settings and history.
- Muse's UI can change. The card detection relies on selectors such as `data-testid="hatch-inline-approval-card"`.

## Privacy

- All decisions happen on the device. Nothing is sent to external servers or paid APIs.
- Settings and history are stored only in the app's local storage (SharedPreferences).
- The WebView only opens `muse.ai` and its subdomains over HTTPS; everything else is handed to an external browser. The exception is the authentication domains used while signing in (`facebook.com`, `meta.com`, `messenger.com`, `appleid.apple.com`, `accounts.google.com` and their subdomains, HTTPS only), which are opened in the WebView so the login can finish. Those pages are not treated as trusted: approval scanning and auto-approval never run on them.
- The official-integration AccessibilityService reads only `com.facebook.aura`. Text used for detection is neither stored nor sent and never appears in a notification.

## Development

```
app/src/main/
├── assets/muse_approval.js      # DOM scan and card clicks (main world)
├── java/com/tonbiattack/museautoapprove/
│   ├── core/Hosts.kt            # host normalization and matching
│   ├── data/                    # settings/history models and storage
│   ├── engine/                  # card parsing, approval policy, rate limiting
│   ├── web/                     # WebView, bridge, URL policy
│   ├── notify/                  # pending-approval notifications
│   └── ui/                      # Compose screens
└── res/                         # strings (en / ja / zh-TW), theme, icons
```

```bash
./gradlew :app:testDebugUnitTest   # unit tests for the decision logic
./gradlew :app:assembleDebug       # APK
```

The decision logic (`engine/`, `core/Hosts.kt`, `web/MuseUrlPolicy.kt`) has no Android dependencies and is covered by JVM unit tests. DOM scanning is confined to `assets/muse_approval.js`, and every risky decision is made in Kotlin.

Report bugs and Muse UI changes in [Issues](https://github.com/tonbiattack/muse-auto-approve-android/issues).

## License

[MIT License](LICENSE)
