# Liquid Glass Launcher

A lightweight, ultra-glossy **Liquid Glass** Android Home Launcher featuring dark obsidian & jewel glass orb icons, per-app animated color glow halos, 3D depth parallax wallpapers, a live frosted glass depth clock, and water-drop touch & scroll transitions — **with NO app drawer** (all system and downloaded apps live directly on the home screen).

**[Download Latest APK (`LiquidGlassLauncher-Universal.apk` — 670 KB)](https://github.com/nischaymagre28-commits/LiquidGlassLauncher-Universal/raw/main/releases/LiquidGlassLauncher-Universal.apk)** · [Release Notes (`v1.0.0`)](https://github.com/nischaymagre28-commits/LiquidGlassLauncher-Universal/releases/tag/v1.0.0)

![Liquid Glass Launcher Preview](docs/preview.png)

## Compatibility (32-bit & 64-bit Universal)
- **Android Versions:** Android 7.0 Nougat (`minSdk 24`) through Android 15 / 16+ (`targetSdk 35`)
- **Architectures:** 100% Universal pure DEX bytecode — **zero native `.so` libraries** (works natively on `armeabi-v7a`, `arm64-v8a`, `x86`, and `x86_64`)
- **Tested design targets:** **Google Pixel 10a** and **Realme C83** (with safe fallbacks for devices without gyroscopes and tighter RAM limits)
- **APK Signatures:** Verified APK Signature Scheme v2 + v3 (plus v1 `META-INF/` entries)

## Features
- **Photorealistic Liquid Glass Icons (No Background Box):**
  - Uses a studio-rendered specular glass orb shell (`res/drawable-nodpi/glass_orb_specular.png`) with thick chrome rims, bright crescent reflections, sparkling star glints, and vibrant app-color internal caustic lighting.
  - **55+ custom 3D embossed frosted-silver chrome vector glyphs** (Calculator `+ - =`, WhatsApp, Facebook, Messenger, Instagram, YouTube, YT Music, Telegram, Snapchat, X/Twitter, TikTok, Discord, Spotify, Netflix, Prime Video, Phone, Messages, Camera, Gallery, Chrome/Browser, Settings, Clock, Calendar, Contacts, Maps, Play Store, Gmail, Files, Notes, Weather, Games, Wallet/UPI, Shopping, Food, Security, Health, AI Sparkle, and more).
  - **Dynamic Glass Icon Engine for All Other Apps:** Automatically extracts app foreground icons and dominant vibrant brand colors, strips uniform square backgrounds, sculpts them into 3D embossed frosted chrome, and wraps them inside the same liquid glass orb.
- **Animated Per-App Matching Color Glow:** Breathing outer radial halo matching each app's exact color, sparkle shimmer glint animation, floating micro-motion, and spring tap feedback.
- **Home Screen Only (Zero App Drawer):** All system and downloaded apps appear across paginated horizontal home screens with a customizable floating Liquid Glass Dock and an instant frosted glass search overlay.
- **3D Depth Wallpaper & Parallax Tilt:** Includes 3 built-in studio depth wallpapers (**Emerald Obsidian**, **Deep Ocean Aqua**, **Cosmic Amethyst**), 2 live animated wallpapers (**Aurora**, **Sunset**), and native **System Live Wallpaper** mode with multi-layer tilt/scroll parallax.
- **Live Frosted Glass Depth Clock:** Sweeping light shimmer, overlapping foreground depth glass orbs, live date, and battery `%` glass pill.
- **Water Drop Touch & Transition Effects:** Expanding refractive water droplet ripples + micro-splash droplets on touch/drag anywhere on screen, 5 scroll transitions (**Water Drop Elastic**, **Liquid Wave**, **3D Glass Depth**, **Ripple Zoom**, **Bubble Cascade**), and stretching water-drop page dots.
- **Full Customization Settings:** Live icon preview strip, glass style (**Obsidian**, **Crystal Jewel**, **Clear Liquid**), icon shape (**Orb**, **Squircle**, **Crystal Pill**, **Hexagon**), glyph style (**Chrome Silver**, **Tinted Color**), glow intensity/speed, grid size, dock opacity/count, battery saver / lite mode, and a **Device & Compatibility** diagnostics card.

## Stability & Crash Safeguards
- Pure Java/Android SDK implementation with zero heavy external dependency bloat.
- Safe `Sensor.TYPE_ROTATION_VECTOR` → `Sensor.TYPE_ACCELEROMETER` fallback for phones without a gyroscope.
- Memory-aware `LruCache` sized from `ActivityManager.getMemoryClass()` + `RGB_565` wallpapers to prevent OOM on budget RAM.
- Uses `windowShowWallpaper` instead of `WallpaperManager.getDrawable()` to avoid Android 13–16+ permission crashes.
- Safe Android 13+ `Context.RECEIVER_EXPORTED` package receiver registration and `WindowInsets` cutout/gesture-bar padding on Android 15/16.
- Built-in `CrashActivity` recovery screen with copyable error log and one-tap settings reset.

## Building from Source
Requires Java 11+ and Android SDK build-tools `35.0.0` + platform `android-35`:

```bash
chmod +x build.sh
./build.sh
```

The script automatically compiles resources with `aapt2`, compiles Java sources, runs `d8`, aligns with `zipalign`, generates a local signing keystore if missing (`release.keystore` — ignored by git), signs with `apksigner`, and outputs `out/LiquidGlassLauncher-Universal.apk`.

## Installation
1. Download `LiquidGlassLauncher-Universal.apk` directly from [**here (`releases/LiquidGlassLauncher-Universal.apk`)**](https://github.com/nischaymagre28-commits/LiquidGlassLauncher-Universal/raw/main/releases/LiquidGlassLauncher-Universal.apk).
2. Install the APK on your Android phone (allow *Install unknown apps* if prompted).
3. Open **Liquid Glass**, tap **⚙ Settings → Set as Default Launcher**, and select **Liquid Glass**.
