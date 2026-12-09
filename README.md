# PureBlack

True AMOLED `#000000` black customization suite for **Samsung Galaxy Z Fold 8 (SM-F971B, One UI 9 / 9.5, Android 17)** designed to crush washed-out dark grays without touching photos, videos, or text contrast.

## 3-Layer Architecture

1. **Layer 1 — KernelSU / Temp-Root RRO Overlay (`:overlay` + `ksu-module/`)**
   - Remaps Android `system_neutral1_*` and dark surface tokens to `#000000` while preserving light neutral steps for text readability.
   - Persistent mode via `PureBlack-KSU-v0.1.0.zip` (`service.sh` + `sepolicy.rule`), or on-demand via `su -c` (`cmd overlay`) on temp root.
2. **Layer 2 — Vector (libxposed API 101) Per-App UI Surface Hook (`:app/hook`)**
   - Targets only UI background surfaces (`Window.setBackgroundDrawable`, `ColorDrawable`, `GradientDrawable`, `MaterialShapeDrawable`, `View.setBackgroundColor`, Jetpack Compose `AndroidCanvas.drawRect` / `drawRoundRect` solid fills) plus `#000000` status/navigation bars.
   - Explicitly skips `ImageView`, `SurfaceView`, `TextureView`, `VideoView`, and shader/bitmap draws.
   - Uses a WCAG relative luminance + HSV saturation cap filter (`DarkSurfaceFilter`).
   - Supports **Off**, **Pure `#000000`**, and **Pure Black + 1px Card Hairlines** (`#1F1F23`).
   - **Fail-closed on One UI 9:** reads live configuration through an exported read-only `ContentProvider` (`content://com.dinesh.pureblack.config/app/<pkg>`) rather than `XSharedPreferences.canRead()`, defaulting to `OFF` if unreachable.
3. **Layer 3 — Companion App (`:app/ui`)**
   - One UI-inspired true-black dark interface with per-app search, filter chips, 3-state mode toggles, auto-exclusion for games/camera/gallery apps, live luminance & saturation sliders, one-tap RRO toggle (KernelSU + temp-root auto-detection), and JSON preset export/import.

## Build Instructions

### GitHub Actions (Recommended)
Push to `main` or trigger **Build PureBlack APK & KernelSU Module** manually from the Actions tab.
Optional repository secrets for persistent PKCS12 signing:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

### AndroidIDE / Termux (No `python3` Required)
```sh
gradle :app:assembleDebug :overlay:assembleRelease
sh scripts/package-ksu-module.sh 0.1.0
```

## Setup on Galaxy Z Fold 8
1. Install `PureBlack` APK and enable it in **Vector** (scope the third-party apps you want to darken).
2. Flash `PureBlack-KSU-v0.1.0.zip` in **KernelSU** (or install `overlay-release.apk` and toggle via Temp Root `su -c` inside the app).
3. Open **PureBlack**, adjust Luminance Threshold & Saturation Cap if needed, and assign per-app modes (**Pure** or **Hairline**).
