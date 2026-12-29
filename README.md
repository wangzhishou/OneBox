<div align="center">
  <img src=".github/readme/icon.webp" width="92" alt="OneBox icon" />

  <h1>OneBox (万宝盒)</h1>

  <p><strong>Your Private, Offline-First AI Agent &amp; 120+ Craft Toolbox for Android</strong></p>

  <p>
    Run AI models <b>100% on-device</b>, connect <b>your own API key or LAN Ollama</b> with zero middleman, or use the optional cloud —<br />
    paired with <b>120+ continuously polished offline tools</b> and <b>124 file formats</b> that work even in <b>Airplane Mode</b>.
  </p>

  <p>
    <b>English</b> · <a href="README.zh-CN.md">简体中文</a> ·
    <a href="#ai-routing">Transparent AI Routing</a> ·
    <a href="#offline">Offline Stack</a> ·
    <a href="#audit">Verify, Don't Trust</a> ·
    <a href="#download">Download</a>
  </p>

  <p>
    <a href="https://github.com/wangzhishou/OneBox/releases/latest"><img src="https://img.shields.io/github/v/release/wangzhishou/OneBox?label=GitHub%20APK&logo=github&color=24292e" alt="GitHub Releases" /></a>
    <a href="https://f-droid.org/packages/com.shifenmiao.app"><img src="https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=f-droid&logoColor=white" alt="F-Droid" /></a>
    <a href="https://play.google.com/store/apps/details?id=com.shifenmiao.app"><img src="https://img.shields.io/badge/Google%20Play-OneBox-34A853?logo=google-play&logoColor=white" alt="Google Play" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="Apache-2.0 License" /></a>
    <a href="https://ko-fi.com/wangzhishou"><img src="https://img.shields.io/badge/Ko--fi-donate-ff5e5b?logo=ko-fi&logoColor=white" alt="Ko-fi" /></a>
    <img src="https://img.shields.io/github/stars/wangzhishou/OneBox?style=social" alt="GitHub Stars" />
  </p>
  <a href=".github/readme/hero-en-light.webp?v=1"><picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/readme/hero-en-dark.webp?v=1" />
    <source media="(prefers-color-scheme: light)" srcset=".github/readme/hero-en-light.webp?v=1" />
    <img src=".github/readme/hero-en-light.webp?v=1" width="100%" alt="OneBox — Private AI Agent &amp; 120+ Craft Tools" />
  </picture></a>
</div>

---

<div align="center">
  <table>
    <tr>
      <td align="center"><a href=".github/readme/showcase-en-tools-full.webp?v=1"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/showcase-en-dark-tools.webp?v=1" /><source media="(prefers-color-scheme: light)" srcset=".github/readme/showcase-en-light-tools.webp?v=1" /><img src=".github/readme/showcase-en-light-tools.webp?v=1" width="185" alt="120+ offline tools in one native open-source app" /></picture></a><br /><sub><b>120+ Craft Offline Tools</b></sub></td>
      <td align="center"><a href=".github/readme/showcase-en-ai-full.webp?v=1"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/showcase-en-dark-ai.webp?v=1" /><source media="(prefers-color-scheme: light)" srcset=".github/readme/showcase-en-light-ai.webp?v=1" /><img src=".github/readme/showcase-en-light-ai.webp?v=1" width="185" alt="Five on-device AI modalities that work in Airplane Mode" /></picture></a><br /><sub><b>5 On-Device AI Modalities</b></sub></td>
      <td align="center"><a href=".github/readme/showcase-en-oss-full.webp?v=1"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/showcase-en-dark-oss.webp?v=1" /><source media="(prefers-color-scheme: light)" srcset=".github/readme/showcase-en-light-oss.webp?v=1" /><img src=".github/readme/showcase-en-light-oss.webp?v=1" width="185" alt="Auditable Apache-2.0 FOSS build with adaptive light and dark themes" /></picture></a><br /><sub><b>Apache-2.0 · Yours to Verify</b></sub></td>
      <td align="center"><a href=".github/readme/showcase-en-viewer-full.webp?v=1"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/showcase-en-dark-viewer.webp?v=1" /><source media="(prefers-color-scheme: light)" srcset=".github/readme/showcase-en-light-viewer.webp?v=1" /><img src=".github/readme/showcase-en-light-viewer.webp?v=1" width="185" alt="124 file formats in one native offline viewer" /></picture></a><br /><sub><b>124 Formats · One Viewer</b></sub></td>
    </tr>
  </table>
</div>

## Why OneBox?

To merge a PDF, redact an ID photo, strip EXIF GPS tags, scan a document, translate offline, or track expenses, most people end up installing 15 ad-bloated apps that nag for subscriptions and phone home in the background. Meanwhile, almost every mobile AI client is a closed-source black box — you have no way to verify where your prompts, files, or API keys actually go.

**OneBox takes the opposite path: open-source, auditable, offline-first by default, and relentlessly polishing every built-in offline tool to standalone quality.**

| | OneBox | Typical Toolbox Apps | Closed-Source AI Wrappers |
| --- | --- | --- | --- |
| **Privacy & Transparency** | **100% Apache-2.0 open source** — inspect every route, header, and storage path | Closed source, splash ads, hidden trackers | Black-box servers; unknown key/prompt handling |
| **On-Device Offline AI** | **5 on-device AI modalities** (Chat · 102-lang Translate · Whisper ASR · OCR · Cutout) | None or minimal | Useless without internet |
| **Remote LLMs (BYOK)** | **Direct multi-protocol** (OpenAI Chat · Responses API · Anthropic · **LAN Ollama**) or self-hosted proxy | None | Locked to vendor plans or marked-up proxies |
| **Tool Craftsmanship** | **120+ offline tools continuously refined** + 124 file formats opened natively | Rushed feature bloat, abandoned UI | Chat box only — can't execute local tools |
| **Agent Safety** | Android sandbox boundary + **human approval for sensitive calls** + **full local audit log** | None | Either read-only or opaque execution |
| **Zero-Tracker Build** | Dedicated **FOSS build** (zero GMS, zero Firebase, zero ad SDKs) | Almost never | Almost never |

> **✈️ Take the Airplane Mode Test**: install the FOSS build and switch your phone to **Airplane Mode** right away. You can still chat with on-device Gemma/Qwen, translate 102 languages (even from camera photos), transcribe speech with Whisper, extract text with PP-OCR, cut out image subjects, open Word/Excel/PDF/code files, use the encrypted password vault, redact sensitive images, edit photos, log expenses, and play board games — **zero bytes leave your phone**.

---

<a id="ai-routing"></a>

## 🔀 Transparent AI Routing: Your Models, Your Rules

OneBox never locks you into one model or hides where a request goes. Pick any of the four routes per engine — **zero middlemen, zero guesswork**:

```mermaid
flowchart LR
    Phone["📱 Your Phone · OneBox\n120+ Offline Tools · 124 File Formats · Local SQLite"]

    Phone -->|"Mode 1 · LOCAL_ON_DEVICE\n0 bytes leave device"| Local["🧠 On-Device Runtime\nLiteRT-LM / ONNX / TFLite\nChat · Translate · Whisper · OCR · Cutout"]
    Phone -->|"Mode 2 · DIRECT (BYOK)\nPhone → Endpoint · No login, no fee"| Direct["🔑 Your API / Self-Hosted LLM\nOpenAI · Responses · Anthropic\nGemini · OpenRouter · LAN Ollama"]
    Phone -->|"Mode 3 · OWN_PROXY\nYour own gateway"| SelfHost["🏠 Self-Hosted Proxy"]
    Phone -.->|"Mode 4 · PROXY (Optional)\nZero-setup fallback"| Cloud["☁️ Hosted Proxy"]
```

| AI Route | Network Path | Passes Through OneBox Servers? | Account / Cost | Best For | Code Proof |
| --- | --- | --- | --- | --- | --- |
| **1. Pure On-Device (`LOCAL_ON_DEVICE`)** | **Zero HTTP traffic** (URL resolution explicitly throws) | Never | No login · Free forever | Airplane mode, sensitive notes, pocket offline LLM | [`AiRequestProtocol.kt`](core/model/src/main/java/com/shifenmiao/model/ai/AiRequestProtocol.kt) |
| **2. Direct BYOK / Local Server (`DIRECT`)** | Phone ➔ Your endpoint (native OpenAI Chat, OpenAI Responses API, Anthropic Messages) | Never | No login · Zero markup | Free tiers (Gemini / OpenRouter) or your home **Ollama / LM Studio / vLLM** | [`AiRequestUrlResolver.kt`](core/network/src/main/java/com/shifenmiao/network/AiRequestUrlResolver.kt) |
| **3. Self-Hosted Proxy (`OWN_PROXY`)** | Phone ➔ Your own server | Never | Fully yours | Personal/team centralized auth & logging | [`AiRequestUrlResolver.kt`](core/network/src/main/java/com/shifenmiao/network/AiRequestUrlResolver.kt) |
| **4. Hosted Cloud Proxy (`PROXY`, Optional)** | Phone ➔ Official proxy | Only the chosen chat | Login + points | Zero-config convenience (completely optional; absent in source builds) | Isolated; never required |

---

<a id="offline"></a>

## ✈️ The Airplane-Mode Stack: Everything That Runs Offline

### 1. Five On-Device AI Modalities (Download Once, Run Forever Offline)

Once downloaded to local storage, these models work with **no network, no account, and no points** — your photos, voice, and text stay strictly on your phone:

| On-Device Task | Runtime | Model | Download Size | Highlights |
| --- | --- | --- | --- | --- |
| **Offline Chat** | LiteRT-LM (GPU first, CPU fallback) | **Gemma 3 1B** (int4), **Qwen3 0.6B**, or **import any `.litertlm`** | ~585 MB / ~615 MB | 4K context; gracefully releases engine under memory pressure |
| **Offline Translate (102 langs)** | LiteRT-LM + On-Device OCR | **Tencent Hy-MT3 1.8B** | ~1.83 GB | 102 languages + auto-detect; camera translate runs local OCR so photos never upload |
| **Offline Speech-to-Text (ASR)** | LiteRT-LM | **Whisper Tiny** | ~42 MB | Offline transcription in Voice Studio; private meetings & voice memos stay local |
| **Offline Photo OCR** | LiteRT / ONNX Runtime + OpenCV | **PP-OCRv6 Small** | ~26 MB | **SHA-256 verified** on download; CJK + Latin text, line copy, Markdown export |
| **Offline Subject Cutout** | TFLite | On-device segmentation model | ~84 MB | Available in every build; instant offline background removal & ID photos |

> **Honest limits**: long multi-page document reasoning and complex multimodal vision still work best on cloud models. LiteRT-LM (local chat, translation, Whisper ASR) ships in the **Google Play and FOSS builds** ([`OnDeviceAiCapabilities.kt`](core/model/src/main/java/com/shifenmiao/model/channel/OnDeviceAiCapabilities.kt)); domestic China store builds disable local chat/translation due to local compliance while keeping on-device OCR and cutout in every build. Board games (Xiangqi, Chess, Gomoku, Go) also support local AI play.

---

### 2. 120+ Offline Tools — Continuously Polished Like Standalone Apps

Most all-in-one toolboxes ship dozens of throwaway screens and never touch them again. **OneBox treats offline utilities as first-class craft**:

- **Cohesive, modern native UI**: built end-to-end in Jetpack Compose + Material 3 with adaptive Liquid Glass styling, crisp light/dark themes, and phone/tablet responsive layouts — never a stitched-together WebView grab bag.
- **Built to keep working without a server**: all non-network utilities compute 100% locally; your personal records live in an on-device SQLite database with full local backup & restore.
- **Details that earn a spot on your home screen**: non-destructive image editing with zoom & before/after comparison, 1440p replay GIF export for board games, a native syntax-highlighted code editor with undo stack, and even an optional offline SQLite classical poetry corpus.

#### Highlighted Offline Suites

| Category | Flagship Offline Tools |
| --- | --- |
| **🔐 Privacy & Security** | **Privacy Redaction** (blur/mask faces & sensitive info), **Batch EXIF Stripper**, **Encrypted Local Password Vault**, **Image Cipher**, **Encrypted LAN QR File Transfer**, File Checksum |
| **🎨 Photo, Video & Audio** | Single-Image Studio, Multi-Layer Canvas, 100+ Filters & Masking, Draw & Spot Healing, Crop / Stitch / Split / Compare, ID Photo Maker, Text/Stego/Camera Watermarks, Text Cards (Markdown + LaTeX + Mermaid), **Video Tools**, **Voice Studio**, GIF/SVG & Target-Size Compression |
| **📄 Documents & Writing** | **Full PDF Toolbox** (preview, merge, split, compress, rotate, PDF ↔ image), **124-Format Offline Viewer**, Document Scanner, WYSIWYG Markdown Editor (PDF export), Native Code Editor, **Text Studio**, Offline OCR & Translate |
| **📋 Productivity & Life** | Bookkeeping (with AI voice/receipt entry), Household Item & Expiry Tracker, To-Do, Habit Tracker, 12-Metric Health Records, Period Tracker, Schedule & Reminders, Teleprompter, Loan Calculator, Lifetime Timeline, Calendar & Almanac |
| **🛠️ Dev, Sensors & Learning** | QR & Barcode Scanner/Generator, On-Screen Ruler & Protractor, Compass, GPS Altitude, **Noise Meter**, **Selfie Fill Light**, Dead-Pixel Test, LED Marquee, Unit Converter, Device & Network Info, **App Manager**, **Math Visualizer**, **Periodic Table**, **Piano** |
| **♟️ Board Games & Classics** | **Chess / Chinese Chess (Xiangqi) / Gomoku / Go (Weiqi)** (offline AI, game library, review, HD GIF export), Sudoku, Minesweeper, 2048, Snake, Pinball, Survive 30s, Polyhedral Dice, Decision Wheel |

#### One Unified Viewer for 124 File Formats (Fully Offline)

Tap an attachment in a chat app, open a file from any file manager, or share from another app — every entry point flows through one unified `ContentRouter`, replacing separate Office, PDF, archive, and media viewer apps:

| Type | Count | Common Extensions | Built-in Experience |
| --- | --- | --- | --- |
| **Images** | 24 | `jpg / png / gif / webp / heic / tiff / svg / avif / jxl / qoi` … | Swipe gallery with up to 5× pinch/double-tap zoom |
| **Documents & PDF** | 12 | `pdf / doc / docx / xls / xlsx / ppt / pptx / odt / ods / odp / rtf / epub` | Offline preview, page jump, text search, night mode |
| **Text / Code / Markdown** | 49 | `md / html / txt / log / json / xml / yaml / csv / kt / py / go / rs / sql` … | Syntax-highlighted code editor / Markdown editor / built-in browser |
| **Audio & Video** | 25 | `mp3 / flac / wav / opus / aac / mp4 / mkv / mov / webm` … | Background audio + notification controls; video with PiP |
| **Archives** | 14 | `zip / rar / 7z / tar / gz / xz` … | Browse & extract ZIPs in-app; hand off others to system |

<details>
<summary><b>📂 Expand full feature module directory (128 active feature modules)</b></summary>

> User-facing `feature/*` modules are listed below; internal shell/infrastructure modules are documented in [`docs/modules.md`](docs/modules.md).

**AI & Agent**
- `feature/ai` · `feature/ai-assistant` · `feature/a2ui` (dynamic native UI rendering) · `feature/ai-image` · `feature/ai-detect` · `feature/visual-automation`

**Privacy, Security & Metadata**
- `feature/privacy-redaction` · `feature/password-vault` · `feature/cipher` · `feature/delete-exif` · `feature/edit-exif` · `feature/checksum-tools` · `feature/base64-tools`

**Image Editing, Filters & Conversion**
- `feature/single-edit` · `feature/markup-layers` · `feature/draw` · `feature/image-viewer` · `feature/image-preview` · `feature/compare` · `feature/load-net-image`
- `feature/crop` · `feature/image-stitch` · `feature/image-splitting` · `feature/image-stacking` · `feature/image-cutting` · `feature/collage-maker`
- `feature/filters` · `feature/gradient-maker` · `feature/mesh-gradients` · `feature/noise-generation` · `feature/ascii-art` · `feature/color-tools` · `feature/palette-tools` · `feature/pick-color`
- `feature/format-conversion` · `feature/resize-convert` · `feature/weight-resize` · `feature/limits-resize` · `feature/gif-tools` · `feature/svg-maker`
- `feature/watermarking` · `feature/watermark-template` · `feature/camera-watermark` · `feature/id-photo` · `feature/wallpapers-export` · `feature/text-card`

**Documents, Files & Media**
- `feature/pdf-tools` · `feature/file-viewer` · `feature/document-scanner` · `feature/on-device-ocr` · `feature/ocr-document` · `feature/translator`
- `feature/markdown-edit` · `feature/code-editor` · `feature/text-studio`
- `feature/file-browser` · `feature/file-transfer` · `feature/zip` · `feature/media-player` · `feature/video-tools` · `feature/voice-studio` · `feature/audio-cover-extractor`

**Productivity, Sensors & Learning**
- `feature/bookkeeping` · `feature/marktodo` · `feature/habit-tracker` · `feature/household-items` · `feature/period` · `feature/record-center` · `feature/schedule` · `feature/loan-calculator` · `feature/lifetime` · `feature/express`
- `feature/scan-qr-code` · `feature/unit-converter` · `feature/compass` · `feature/measurement` · `feature/altitude` · `feature/noise-meter` · `feature/speed-test` · `feature/selfie-light` · `feature/teleprompter` · `feature/dead-pixel-test` · `feature/marquee` · `feature/device-status` · `feature/app-manager` · `feature/quick-tiles` · `feature/webview`
- `feature/calendar` · `feature/poem` · `feature/math-visualizer` · `feature/periodic-table` · `feature/piano` · `feature/decision-wheel` · `feature/blessing-wall` · `feature/iching-divination` · `feature/constellation` · `feature/chinese-zodiac`

**Offline Board Games & Classics**
- `feature/chess` · `feature/xiangqi` · `feature/gomoku` · `feature/weiqi` · `feature/boardgame` (shared UI & 480p/1440p replay GIF export)
- `feature/sudoku` · `feature/minesweeper` · `feature/game2048` · `feature/game-snake` · `feature/game-pinball` · `feature/game-survive30s` · `feature/dice-roller`

</details>

---

## 🤖 An AI Agent That Gets Work Done — With Hard Guardrails

Having 120+ tools shouldn't mean hunting through menus. OneBox's built-in AI Agent connects directly to **120+ in-app local tools** and chains multi-step workflows from plain language:

> "Merge these 5 receipt photos into one PDF and log the total under Dining."
> "Where did I store the spare AA batteries? Also build a weekend camping checklist."
> "Strip GPS EXIF metadata from this photo and compress it under 500 KB."

**Autonomy only works when you stay in control. OneBox enforces three hard safety rails:**

1. **Sandbox-Bounded Permissions**: every tool runs strictly inside OneBox's Android sandbox — **never requests contacts, SMS, or call logs**, with per-tool timeouts and loop iteration caps.
2. **Human-in-the-Loop Approval**: before sensitive writes or record updates run, the agent pauses and presents a risk-tagged confirmation card showing the exact parameters. **Nothing executes until you tap Approve.**
3. **Full Audit Trail + Zero-Permission PiP Robot**: every write action is logged locally in `ActivityLog` so you can inspect it anytime. Running a longer task? Leave the app — native Android Picture-in-Picture (zero overlay permission needed) turns into a mini robot showing live progress; one tap brings you right back.

<div align="center">
  <table>
    <tr>
      <td align="center"><img src=".github/readme/cards/en/12.webp" width="240" alt="Permission confirmation before execution" /><br /><sub><b>Approve Before Execution</b></sub></td>
      <td align="center"><img src=".github/readme/cards/en/11.webp" width="240" alt="Picture-in-picture agent robot" /><br /><sub><b>Zero-Permission PiP Robot</b></sub></td>
      <td align="center"><img src=".github/readme/cards/en/08.webp" width="240" alt="AI activity audit log" /><br /><sub><b>Complete Local Audit Log</b></sub></td>
    </tr>
  </table>
</div>

---

<a id="audit"></a>

## 🔍 Verify, Don't Trust

Don't take privacy claims on faith — inspect the exact code paths yourself:

- **Audit offline isolation & BYOK routing**: [`AiRequestUrlResolver.kt`](core/network/src/main/java/com/shifenmiao/network/AiRequestUrlResolver.kt) & [`AiRequestProtocol.kt`](core/model/src/main/java/com/shifenmiao/model/ai/AiRequestProtocol.kt) — `LOCAL_ON_DEVICE` explicitly throws if an HTTP URL is ever requested; `DIRECT` sends traffic straight to your configured endpoint and key.
- **Audit the Agent tool registry & loop**: [`AgentToolRegistry.kt`](feature/ai/src/main/java/com/shifenmiao/ai/agent/tool/AgentToolRegistry.kt) & `feature/ai/.../agent/`.
- **Audit local storage isolation**: `AppStorageRegistry` enforces four strict tiers (`USER_DATA` / `MODELS` / `CACHE` / `WORKSPACE`) so user databases are never touched by cache cleanup.
- **Audit zero-backend source builds**: this repository ships **no production API keys, no backend domains, and no private tokens**. Builds straight from source never call official servers and remain 100% yours.

### Build Variants & Distribution Transparency

We believe open-source users deserve full honesty about every distribution channel so you can pick the exact build that fits your threat model:

| Flavor / Channel | Where to Get It | GMS / Firebase | Ads / Commercial SDKs | On-Device LLM · Translate · ASR | Direct BYOK / Ollama |
| --- | --- | --- | --- | --- | --- |
| **`foss` (Recommended)** | [GitHub Releases](https://github.com/wangzhishou/OneBox/releases/latest) · [F-Droid](https://f-droid.org/packages/com.shifenmiao.app) · Build from source | ❌ Zero | ❌ Zero | ✅ Full support | ✅ Free & open |
| **`google` (International)** | [Google Play](https://play.google.com/store/apps/details?id=com.shifenmiao.app) · [oneboxable.com](https://www.oneboxable.com) | Play basics only | Optional rewarded ads (for cloud points) | ✅ Full support | ✅ Free & open |
| **Domestic China (6 stores)** | [wanbaohe.com](https://www.wanbaohe.com) · Xiaomi / OPPO / vivo / Huawei / YYB | ❌ None | Store compliance / optional rewarded ads | OCR & Cutout only (chat/translate disabled per local rules) | VIP (unlocked in source builds) |

> Localized in **20 languages**: English, 简体中文, 繁體中文, 日本語, 한국어, Deutsch, Français, Español, Italiano, Português (BR), Русский, Українська, Polski, Türkçe, العربية, हिन्दी, ไทย, Tiếng Việt, Bahasa Indonesia, Filipino.

---

<a id="download"></a>

## 📥 Download

- **FOSS / Zero-Tracker APK (Recommended)**: [GitHub Releases (Latest APK)](https://github.com/wangzhishou/OneBox/releases/latest) · [F-Droid (in review)](https://f-droid.org/packages/com.shifenmiao.app)
- **International**: [Google Play](https://play.google.com/store/apps/details?id=com.shifenmiao.app) · [Official Website](https://www.oneboxable.com)
- **China**: [万宝盒官网](https://www.wanbaohe.com) · Search「万宝盒」on Xiaomi / Yingyongbao / OPPO / vivo / Huawei AppGallery

---

## 🛠️ Build from Source & Contribute

**No keystore, no API keys, and no backend setup required** — build a clean FOSS APK in two commands:

```bash
# 1. Shallow clone (saves bandwidth — the repo carries visual assets)
git clone --depth=1 https://github.com/wangzhishou/OneBox.git && cd OneBox

# 2. Build the 100% FOSS APK (or use :app:assembleGoogleArm64Debug)
./gradlew :app:assembleFossArm64Debug
```

- **Tech Stack**: Jetpack Compose · Material 3 · Decompose · Hilt · KSP · Room / MMKV · Retrofit / OkHttp · Coil · LiteRT-LM · ONNX Runtime / OpenCV / TFLite
- **Requirements**: JDK 21 + bundled Gradle Wrapper (see [`gradle/libs.versions.toml`](gradle/libs.versions.toml) and [`gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) as the source of truth)

### Contributors Wanted

OneBox is built by a one-person company (OPC) and its surface area is now far bigger than one person can test alone. Genuine help is deeply appreciated:

1. **Translations**: OneBox ships in 20 locales (`core/r/src/main/res/values*` & `fastlane/metadata/android/`). Native speakers spotting awkward phrasing make an immediate impact.
2. **Device & OEM ROM testing**: test builds and on-device models on your device and report what breaks.
3. **Open issues**: pick up a [`good first issue` or `help wanted`](https://github.com/wangzhishou/OneBox/contribute) task.
4. **Agent tool selection feedback**: tell us which prompt picked the wrong tool and what it should have picked instead.

See [`CONTRIBUTING.md`](CONTRIBUTING.md) to get started, and [`SECURITY.md`](SECURITY.md) for private vulnerability disclosure.

<details>
<summary><b>⚙️ Expand Developer & Maintainer Docs (Architecture, Signing, Multi-Channel Releases & CI)</b></summary>

#### Repository Map & Entry Points
- `app/`: application shell and packaging ([`AppActivity.kt`](app/src/main/java/com/shifenmiao/app/AppActivity.kt))
- `feature/app/`: root navigation, CompositionLocals, adaptive shell (`RootComponent.kt` / `ChildProvider.kt` / `NavigationChild.kt` / `ScreenSelector.kt` / `AdaptiveNavigationLayout.kt`)
- `feature/ai/`: chat, agent loop (`AgentLoopExecutor` / `ToolCallTaskManager`), on-device runtime (`src/litertlm`)
- `feature/*`, `core/*`, `libs/*`: 128 feature modules, foundation layers, and internal libraries (full Chinese catalog in [`docs/modules.md`](docs/modules.md); extra build commands in [`run.md`](run.md))
- `build-logic/convention/`: custom Gradle convention plugins; `web/`: esbuild frontend for LAN file transfer

#### Variants, Signing & Self-Hosting
- Two flavor dimensions: `app` (`foss` / `google` / `onebox` / `xiaomi` / `yyb` / `oppo` / `vivo` / `huawei`) × `abi` (`arm64`).
- Builds succeed out of the box without key files. For custom release signing or your own backend, copy `keystore.properties.template` → `keystore.properties` and `keystore-google.properties.template` → `keystore-google.properties` (both git-ignored), and point `core/r/**/UrlConstantsFlavor.kt` to your own server.
- **Forks & redistribution**: change `applicationId` (`com.shifenmiao.app` is taken), replace `app/src/google/assets/google-services.json`, and configure your own backend.

#### Multi-Channel Release Packaging & CI
- Local 7-channel release build (requires real `keystore.properties`):
  ```bash
  ./build_release.sh                                # all 7 channels (arm64)
  ./build_release.sh --channel xiaomi huawei        # selected channels
  ./build_release.sh --no-offline --clean           # fetch online + clean first
  ```
- CI (`.github/workflows/android.yml`) publishes overseas releases to GitHub Releases on tag pushes and mirrors domestic 6-channel builds to GitCode (requires `GITCODE_TOKEN` and the tag pushed to a public GitCode repo). Manual mirror publish:
  ```bash
  export GITCODE_TOKEN=xxx
  git push gitcode --tags
  python3 .github/scripts/publish_gitcode_release.py --tag 1.6.3 --dir release --abi arm64
  ```
- In-app update checks read GitHub Releases on `google`/`foss` and GitCode OpenAPI on domestic flavors, with optional `appUpdate` remote-config dialog thresholds.

</details>

---

<a id="community"></a>

## 💬 Community, Support & License

### Community & Feedback

The same links live in-app under **Profile → Join Community**:

- **Discord**: [discord.gg/7j4hEBYGWv](https://discord.gg/7j4hEBYGWv) — chat, show & tell, early builds
- **X (Twitter)**: [@OneBoxAndroid](https://x.com/OneBoxAndroid)
- **YouTube**: [@OneBoxAndroid](https://www.youtube.com/@OneBoxAndroid) — demos & walkthroughs
- **Issues & Ideas**: [GitHub Issues](https://github.com/wangzhishou/OneBox/issues) · [GitHub Discussions](https://github.com/wangzhishou/OneBox/discussions)
- **中文社区**: QQ & WeChat groups are in [README.zh-CN.md](README.zh-CN.md#community)

### Support the Project

OneBox is built and maintained independently by a one-person company (OPC). If it replaced a dozen bloated apps on your phone:

- **Drop a ⭐ Star** or share it with friends who care about privacy and offline-first software — it helps indie open source more than you think!
- **Donate**: [Ko-fi](https://ko-fi.com/wangzhishou) or in-app under *Profile → Buy Me a Coffee*.
- **Sponsorship & Partnerships**: AI providers or cloud partners open to sponsoring tokens/compute can reach us at `support@oneboxable.com`.

### License & Attribution

Licensed under **Apache-2.0** (see [`LICENSE`](LICENSE)). OneBox is a fork of [ImageToolbox](https://github.com/T8RIN/ImageToolbox) (T8RIN, Apache-2.0): the image-processing core intentionally stays close to upstream so diffs remain reviewable, and upstream copyright notices are preserved in their original files. Package paths under `com.t8rin.*` are kept for module-layout compatibility and do not alone indicate provenance — every file records its exact provenance via an explicit `Origin:` header (see [`NOTICE`](NOTICE)).

---

<details>
<summary><b>🖼️ Expand 18-Card Feature Gallery</b></summary>

<table>
  <tr>
    <td><img src=".github/readme/cards/en/01.webp" width="240" alt="AI bookkeeping" /></td>
    <td><img src=".github/readme/cards/en/02.webp" width="240" alt="Item tracker with dedupe" /></td>
    <td><img src=".github/readme/cards/en/03.webp" width="240" alt="Period tracker" /></td>
  </tr>
  <tr>
    <td><img src=".github/readme/cards/en/04.webp" width="240" alt="Health records" /></td>
    <td><img src=".github/readme/cards/en/05.webp" width="240" alt="Habit tracker" /></td>
    <td><img src=".github/readme/cards/en/06.webp" width="240" alt="Teleprompter" /></td>
  </tr>
  <tr>
    <td><img src=".github/readme/cards/en/07.webp" width="240" alt="Notes" /></td>
    <td><img src=".github/readme/cards/en/08.webp" width="240" alt="AI activity log" /></td>
    <td><img src=".github/readme/cards/en/09.webp" width="240" alt="Search and format conversion" /></td>
  </tr>
  <tr>
    <td><img src=".github/readme/cards/en/10.webp" width="240" alt="Customize your home" /></td>
    <td><img src=".github/readme/cards/en/11.webp" width="240" alt="Picture-in-picture agent" /></td>
    <td><img src=".github/readme/cards/en/12.webp" width="240" alt="Permission before execution" /></td>
  </tr>
  <tr>
    <td><img src=".github/readme/cards/en/13.webp" width="240" alt="Life tools" /></td>
    <td><img src=".github/readme/cards/en/14.webp" width="240" alt="Scrolling marquee" /></td>
    <td><img src=".github/readme/cards/en/15.webp" width="240" alt="Mini games" /></td>
  </tr>
  <tr>
    <td><img src=".github/readme/cards/en/16.webp" width="240" alt="Dev tools" /></td>
    <td><img src=".github/readme/cards/en/17.webp" width="240" alt="Handy tools" /></td>
    <td><img src=".github/readme/cards/en/18.webp" width="240" alt="Agents, prompts and sites" /></td>
  </tr>
</table>

</details>
