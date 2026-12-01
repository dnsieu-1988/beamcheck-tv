# BeamCheck TV

**Offline Wi‑Fi and Bluetooth diagnostics for Android TV and projectors.**

When a projector’s Wi‑Fi switch turns itself off, a blank MAC field gives you little to work with. BeamCheck records what Android reports, shows the results on the TV, and exports a plain-text report. A remote and a way to sideload the APK are enough to get started.

[Download the preview APK](https://github.com/dnsieu-1988/beamcheck-tv/releases/tag/v0.1.0-preview) · [Tiếng Việt](README.vi.md) · [Report a device result](https://github.com/dnsieu-1988/beamcheck-tv/issues/new?template=device-report.yml)

## What you can check

| Check | What the report shows |
|---|---|
| Wi‑Fi startup on Android 9 | Timestamped radio states during a 12-second startup attempt, including whether the radio starts and turns off |
| Wi‑Fi scan and connection | Access-point count from an updated scan, blocked or timed-out scans, and Android’s Wi‑Fi connection and Internet validation status |
| Bluetooth discovery | Adapter state and count of discoverable devices seen during a bounded Classic Bluetooth discovery |
| Device context | Android release, reported build and board, plus the Toptech package state on recognized Wanbo builds |
| Export | On-screen summary, text file through Android’s document picker, or a Downloads fallback on Android 9 |

The app works without a network connection, account, root or ADB. It has no Android Internet permission. Its report does not include SSIDs, Bluetooth names, MAC or IP addresses, or device serial numbers.

## Use it

1. Download the APK and verify it against the accompanying SHA‑256 file. Copy it to a USB drive, then open it from the TV’s file manager. Sideloading must be supported by the device.
2. Run **Run diagnostics**. To test Bluetooth discovery, put a speaker or headset into pairing mode first. On first use, Android may ask for Location and Nearby devices so it can perform discovery. You can continue with the permissions already granted.
3. On Android 9, if Wi‑Fi is off, choose **Test Wi‑Fi startup** for a 12-second timeline. The action attempts to enable Wi‑Fi and leaves it enabled if successful.
4. Choose **Save report**. If the picker is absent on Android 9, choose **Save to Downloads**, or photograph the on-screen result.

## Preview status

The initial target is the original Wanbo T2 Max on Android 9 (API 28). Support on other firmware is experimental. An empty scan can reflect permissions, scan throttling, an accessory outside pairing mode, or the environment. BeamCheck cannot determine from app-level observations alone whether a MAC record, driver, or radio component has failed. Firmware and factory data are never written.

This preview uses a preview signing key. A future APK signed with a different key may require uninstalling this build before installing the update.

## Build from source

Install JDK 17 or later, Android SDK platform 35 and build tools 35.0.0, plus Bash, zip and shasum. Set `ANDROID_SDK_ROOT` or `ANDROID_HOME`.

```sh
sdkmanager 'platforms;android-35' 'build-tools;35.0.0'
bash test.sh
bash build.sh
```

The APK and checksum appear in `dist/`. Build output is signed with a locally generated preview key unless `BEAMCHECK_KEYSTORE`, `BEAMCHECK_KEY_ALIAS`, and `BEAMCHECK_STORE_PASS` are provided. Keep signing files and passwords outside the repository.

## Help verify more devices

If you test the APK, share your TV or projector model, Android version, and which checks worked. Review any attached report or photo before posting. Real-device reports will determine what the app supports next.

Initiated by **Sammi** after troubleshooting a Wanbo T2 Max. Designed and built with **OpenAI ChatGPT (Codex)**.

[Apache-2.0 license](LICENSE)
