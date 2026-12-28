# NotifyMe — Android Call & SMS Forwarder (v2.0)

**NotifyMe** is a robust, privacy-first Android application that captures incoming **SMS**, **MMS text**, **incoming calls**, and **missed calls**, and reliably forwards them to **13 first-class notification channels** with persistent offline retries, filtering rules, encrypted credential storage, and full delivery history.

<a href="https://www.buymeacoffee.com/jinweijie" target="_blank"><img src="https://www.buymeacoffee.com/assets/img/custom_images/white_img.png" alt="Buy Me A Coffee"></a>

## Highlights in v2.0
- **13 First-Class Notification Channels** (add multiple destinations of any type):
  - **Push Services**: Bark, ntfy, Gotify, Pushover, ServerChan (Turbo & ServerChan³)
  - **Chat & Team Bots**: Telegram Bot, Discord (Rich Embed / Plain), Slack (Block Kit), WeCom (企业微信), Feishu / Lark (飞书 with HMAC-SHA256 signing), DingTalk (钉钉 with HMAC-SHA256 signing)
  - **Email**: SMTP (SSL/TLS, STARTTLS, None + quick presets for Gmail, Outlook, iCloud, QQ, 163/126, Fastmail)
  - **Universal**: Custom Webhook / HTTP (`POST`/`PUT`/`GET`, JSON/Form/Plain, custom headers with secret encryption + presets for PushPlus, PushDeer, Home Assistant)
- **Zero-Drop Reliability Engine**:
  - Persistent **Room + WorkManager** delivery queue with `NetworkType.CONNECTED` constraints and exponential backoff retries.
  - **SMS & MMS Inbox Fallback Observer** (`content://sms` + `content://mms`) with SHA-256 deduplication to catch SMS whose broadcasts are suppressed by OEM ROMs (MIUI/HyperOS/ColorOS/OriginOS) or converted to MMS by carriers.
  - **Android 14/15 Compliant Keep-Alive Foreground Service** (`specialUse`) with interactive **Readiness & Reliability Checklist** (permissions, battery optimization, OEM tips).
  - **JSON-safe & URL-safe Template Engine**: Multi-line SMS with quotes (`"`), backslashes (`\`), or emojis never break JSON payloads.
  - **Provider-level Error Validation**: Checks both HTTP 2xx and provider JSON status fields (`errcode`, `ok`, `status`, `code`).
- **Call Intelligence**:
  - Accurate **Incoming Call** and **Missed Call** detection with Android 9+ double-broadcast deduplication.
  - **Dual SIM** slot & carrier display name support.
  - Optional **Contact Name Lookup** (`READ_CONTACTS`).
- **Power Features & Security**:
  - **Filter Rules**: Allow/Block rules by event type, SIM slot, sender, or content (Contains / Exact / Regex) with an inline rule tester.
  - **Delivery History**: Searchable/filterable log with HTTP status, latency, error details, capture source badge, and one-tap **Retry / Retry All Failed**.
  - **Encrypted Secrets at Rest**: Passwords, bot tokens, keys, signing secrets, and secret headers are encrypted with Android Keystore AES-256-GCM (`allowBackup="false"`).
  - **JSON Backup & Restore**: Export/import full configuration via Android Storage Access Framework (with opt-in secret export).
  - **Seamless Upgrade from v1.5.0**: Existing `AppConfig` settings are migrated automatically on first launch.
  - **Material 3 Jetpack Compose UI**: Light / Dark / System themes and bilingual **English / 简体中文** support.

## Installation
1. Download the latest APK from [Releases](https://github.com/jinweijie/notify-me/releases).
2. Install the APK on Android 8.0+ (API 26–35).
3. Open **Dashboard → Readiness & Reliability Checklist** and grant:
   - **SMS** (`RECEIVE_SMS`, `READ_SMS`)
   - **Phone & Call Log** (`READ_PHONE_STATE`, `READ_CALL_LOG`)
   - **Notifications** (Android 13+)
   - **Ignore Battery Optimization**
   - **Contacts** *(optional, for caller name resolution)*
4. On Xiaomi MIUI/HyperOS, OPPO ColorOS, or Vivo OriginOS, open **App Info** from the Dashboard to enable **Autostart** and set Battery Saver to **No restrictions**.

## Template Variables
Supported in both global and per-channel templates (legacy `<TYPE>`, `<SENDER>`, `<MESSAGE>`, `<TIMESTAMP>` also remain supported):
- `{{TYPE}}` — `SMS`, `MMS`, `Call`, or `Missed Call`
- `{{SENDER}}` — Raw sender / caller number
- `{{CONTACT}}` — Resolved contact name (if available)
- `{{SENDER_DISPLAY}}` — `Name (Number)` or raw sender
- `{{MESSAGE}}` — SMS/MMS body or caller number
- `{{TIME}}` — Local timestamp (`yyyy-MM-dd HH:mm:ss`)
- `{{SIM_SLOT}}` — `SIM 1` / `SIM 2`
- `{{SIM_NAME}}` — Carrier / SIM display name
- `{{SUBJECT}}` / `{{CONTENT}}` — Rendered subject and content (for Webhook templates)

## Building from Source
Requires JDK 17 and Android SDK (API 35):
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

## License
This project is licensed under the WTFPL. See [WTFPL License](http://www.wtfpl.net).

## Donate
<a href="https://www.buymeacoffee.com/jinweijie" target="_blank"><img src="https://www.buymeacoffee.com/assets/img/custom_images/white_img.png" alt="Buy Me A Coffee"></a>
