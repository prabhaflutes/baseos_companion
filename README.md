# BaseOS Companion (Android)

Kotlin + Jetpack Compose (Material 3) companion app for **ESP32 DevKit V1 running BaseOS v4.2** (`prabhaflutes/bt_phone`).

- **Classic BT HFP stays dedicated to calling** (no BLE or SPP stacks).
- **Local Wi-Fi / Hotspot HTTP transport** (`baseos.local` or handset IP on port `80`).
- **Demo Mode ON by default** — includes a mock 240×240 handset screen, simulated active-call banner, and a full **virtual 32 GB SD card filesystem**, while keeping real Android `NotificationListenerService` (WhatsApp, Telegram, Instagram, Bank/UPI OTP capture + `RemoteInput` replies) working live without hardware.

## Phase 1 Screens
1. **Home Dashboard** — Device status card, `No SD` amber badge, `Sync Now`, `Find`, live screen mirror preview, 2×3 feature grid, calm mint call-active Wi-Fi pause banner.
2. **Remote Control (`Mirror`)** — Live `/fb` 240×240 RGB565 RLE mirror, Screenshot (`Pictures/BaseOS`), Text Injector, `MENU`/`CALL`/`END` (muted `#7C3A2D`)/`BACK`, circular D-pad, 3×4 tactile keypad with synced speed-dial labels, `AUX1 · Torch`, and 1.5 s animated `Hold for SOS` (`#DC2626`).
3. **Find Handset** — Captures phone GPS pin on Classic BT HFP disconnect, offline vector map, `Ring Handset (Wi-Fi)`, `Flash Screen`, and `Open in Maps`.
4. **Alerts & Replies + Contact Filter Sheet** — `WhatsApp`, `Telegram`, `Instagram`, `Bank & UPI OTPs`, All vs. Selected VIP contacts, `Mute Group Chats`, Quick Replies, Custom T9 Reply toggle, Quiet Hours, `Send Test Message`, and live `RemoteInput` reply preview.
5. **Wireless SD Card File Manager (`Files`)** — Full directory browsing with breadcrumbs, color-coded storage bar, SAF multi-file upload with live progress bar, Download to `Downloads/BaseOS`, Android Share, Create Folder, Rename, Copy/Move with sticky paste bar, Delete (with system-file warning for `/contacts.vcf`), inline `.wav` playback, and quick-view `.txt`/`.vcf`/`.json` reader.
6. **Contacts (`Speed Dial`)** — Editable slots `1–9` synced to keypad sublabels and `/api/speeddial`.
7. **Settings** — Demo Mode + state simulators, Host/IP & optional 4-digit Mirror PIN (`?pin=XXXX`), Free Internal SRAM bar, and Soft Reboot.

## HTTP API Contract (`BaseOS v4.2`)

### Existing Firmware Endpoints (Supported Out of the Box)
| Endpoint | Purpose |
| :--- | :--- |
| `GET /` | Web mirror probe |
| `GET /fb?since=<seq>[&pin=]` | Live 240×240 `rle565` (or raw RGB565) frame |
| `GET /key?bit=<0..23>[&hold=1][&pin=]` | Virtual keypad tap / long-press |
| `POST /upload[?pin=]` | Multipart `.bapp` / `.bin` fallback upload to `/apps` |

### Lightweight Companion JSON Endpoints (Graceful `404` Fallback)
| Endpoint | Purpose |
| :--- | :--- |
| `GET /api/status` | Firmware version, battery, `sd_ready`, `sd_total_mb`, `sd_used_mb`, HFP `call_state`, free SRAM |
| `POST /api/sync` | Sync phone epoch time & timezone offset |
| `POST /api/notify` | Forward filtered alert / OTP / test message |
| `GET /api/replies/poll` | Poll quick / custom T9 replies to dispatch via Android `RemoteInput` |
| `POST /api/text` | Inject text directly from phone keyboard |
| `POST /api/find` | `{"action":"ring"\|"flash"\|"stop"}` |
| `POST /api/torch` | Toggle `AUX1` torch |
| `POST /api/sos` | Trigger/cancel SOS siren |
| `GET/POST /api/speeddial` | Sync slots `2–9` |
| `POST /api/reboot` | Soft reboot handset |
| `GET /api/fs/list?path=/...` | Streamed directory listing (`name`, `is_dir`, `size`) |
| `GET /api/fs/download?path=/...` | Streamed file download |
| `POST /api/fs/upload?path=/dir` | Streamed multipart upload for any file |
| `POST /api/fs/mkdir` | Create folder |
| `POST /api/fs/rename` | Rename or move file/folder |
| `POST /api/fs/copy` | Copy file |
| `POST /api/fs/delete` | Delete file or folder |

## Build & Download APK
- **GitHub Actions:** Every push runs `.github/workflows/build-apk.yml`, executes unit tests, and uploads `BaseOS-Companion-debug-apk` (`BaseOS-Companion-debug.apk`).
- **Local:**
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```