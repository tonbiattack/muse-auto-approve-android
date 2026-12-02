# Muse Auto Approve for Android

An unofficial Android client for Muse ([muse.ai](https://muse.ai/)). It approves only the low-risk approval cards that **you explicitly trusted**, and leaves everything else to you.

It is the Android port of the Chrome extension [muse-auto-approve](https://github.com/tonbiattack/muse-auto-approve), with the same decision rules rewritten in Kotlin.

> **Unofficial app.** Not affiliated with Muse. Use it at your own risk and follow Muse's terms of service. Auto-approval depends on Muse's UI and can break when that UI changes.

## What it does

- Opens Muse in an in-app WebView, so you can log in and keep working (the session lives in the WebView cookies)
- Reads approval cards and automatically approves only trusted sites, chats and actions
- Turns auto-approve on and off, chooses a mode (trusted items only / everything), and provides an emergency stop
- Shows the approval history on the device (up to 200 entries), the manual approval queue, and a notification while approvals wait
- Optional notifications when a task completes or fails (experimental)
- Tells you when monitoring was paused by the screen going off or the app being in the background
- Japanese and English UI

## What it never does

- **Never approves purchases automatically.** They stay manual regardless of your settings (only the app's "Allow once" button approves one).
- **Never approves destructive actions** such as delete or overwrite automatically.
- Never approves an unknown card.
- Does not open downloads, pop-up windows or non-Muse sites inside the app.

## Install

Signed APKs are published on [Releases](https://github.com/tonbiattack/muse-auto-approve-android/releases).
[Obtainium](https://github.com/ImranR98/Obtainium) can follow the updates for you.

### Install with Obtainium

1. In Obtainium choose "Add app" and paste `https://github.com/tonbiattack/muse-auto-approve-android`.
2. Leave the source type on the automatic (GitHub Releases) choice.
3. The latest `muse-auto-approve-vX.Y.Z.apk` will be installed.

The deep link `obtainium://add/https://github.com/tonbiattack/muse-auto-approve-android` also works.

### Build it yourself

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Requires JDK 21 and the Android SDK (compileSdk 36, build-tools 36.1.0).

To build a signed release locally, set `RELEASE_KEYSTORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`, then run `:app:assembleRelease`.
Pushing a `v*` tag runs `.github/workflows/release.yml`, which attaches the signed APK to a GitHub Release.


## Usage

1. Open the app and log in to Muse.
2. While the status shows "OFF", nothing is automated.
3. In Settings, turn on "Enable auto-approve" and accept the risk notice.
4. Choose what to approve:
   - **Trusted items only** (default): only the sites, chats and actions you trust.
   - **Everything**: every navigation and action Muse asks for. Purchases and destructive actions stay manual.
5. When a card appears, read it first. To trust the sender, use the waiting list at the bottom: "Trust this site", "Trust this action" or "Trust chat". Next time it is approved automatically.
6. If anything looks wrong, press the status chip or use "Emergency stop" in Settings. Every automatic approval stops immediately.

### Rules

| Card type | Auto-approved when |
| --- | --- |
| Navigation | The site is trusted (optionally with subdomains), or mode is Everything |
| Upload | A trusted action rule names the destination site, or Everything with actions included |
| Tool action | A trusted action rule matches the tool name/policy (optionally per site), or Everything with actions included |
| Purchase | Never (only "Allow once") |
| Destructive action | Never |
| Unknown | Never |

Safety limits: the app clicks at most one card per scan, no more than once every 700 ms and 12 times a minute, never re-clicks the same approval within 5 seconds, and gives up after 3 clicks on one approval.

## Differences from the Chrome extension

| | Chrome extension | This app |
| --- | --- | --- |
| Runtime | Desktop Chrome | Android WebView |
| Decision logic | content script (JavaScript) | Kotlin (`ApprovalPolicy` / `ApprovalEngine`) |
| Injected scripts | content / shared / bridge | One main-world script that only reads the DOM and clicks |
| Notifications | Toolbar badge | Manual approvals + task completed/failed (experimental) |
| Background | Works while the tab lives | Stops with the screen off or in the background (below) |
| Tabs | Multiple | One WebView |
| Purchases / destructive actions | Configurable | Always manual |

## Background, screen-off and notifications

- **Scanning stops while the screen is off (verified on a physical device).** On an OPPO CPH2699 (Android 16), an approval card injected with the screen off was not detected for 30 seconds; it was detected immediately after turning the screen on. The OS suspends WebView timers, and the app cannot work around it.
- When monitoring was paused, the app says so after returning ("Monitoring stopped while the screen was off...") and scans again. It never pretends it kept working.
- Approvals that appear while scanning is paused are **not approved until you return**; they are judged again on return.
- Behaviour while the app is closed is not guaranteed; there is no continuous background monitoring.

### Notifications

- **Manual approvals**: a notification while approvals are waiting, with the count. Tapping opens the app.
- **Task completed / failed**: optional. This is an experimental detection based on the page state (react-query cache); it may not fire for every task. The same result for the same task is not repeated for 30 minutes.
- You cannot approve from a notification. Approvals always happen in the app.
- Tapping a notification only opens the app; it does not jump to the chat.

### Multiple chats

- Every approval card on the page is evaluated, whichever chat it belongs to. The pending list shows the chat name, so you can tell them apart.
- "Trust this chat" auto-approves only that chat. A per-chat list or per-chat monitoring switch is not implemented.

## Known limitations

- **Verification covers an emulator and an OPPO device (Android 16).** Launch, loading muse.ai, card detection, manual approval, auto-approval, trust settings, history, the Japanese UI and recovery from screen-off were checked. The approval cards were synthetic cards that mimic Muse's DOM; **the real Muse approval flow is not verified.** If Muse changes its card DOM, auto-approval stops working (manual approval still works).
- **Scanning stops with the screen off or in the background.** See "Background, screen-off and notifications".
- Downloads, pop-ups and `target="_blank"` links cannot be opened in the app.
- Clearing WebView cookies requires logging in again. Uninstalling removes settings and history.
- The app depends on Muse card selectors such as `data-testid="hatch-inline-approval-card"`.

## Privacy

- All decisions happen on the device. No external server or paid API is used.
- Settings and history are stored only in the app's local storage (SharedPreferences).
- The WebView opens only `muse.ai` and its subdomains over HTTPS; everything else goes to the external browser.

## Development

```bash
./gradlew :app:testDebugUnitTest   # unit tests for the decision logic
./gradlew :app:assembleDebug       # APK
```

`engine/`, `core/Hosts.kt` and `web/MuseUrlPolicy.kt` have no Android dependencies and are covered by JVM unit tests. DOM scanning lives in `assets/muse_approval.js`; every dangerous decision is made in Kotlin.

## License

[MIT License](LICENSE)
