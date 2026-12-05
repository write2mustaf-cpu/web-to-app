# App Modifier

Repackage an *installed* app. Open it from [⋮ → App Modifier](/guide/main-screen/more).

## Install copy

App Modifier has one output: **Install copy**. It repackages the installed app with a new identity and installs it as a separate app, next to the original.

Startup screens are part of the copy itself:

- **Splash screen** — image or video shown before the app's own UI, with duration, click-to-skip, countdown, orientation and fill mode.
- **Activation** — a code gate (local codes or a remote verification endpoint) that must pass before the app opens.
- **Announcement** — a one-shot notice with an optional link.
- **Ad screen** — one or more ads in fullscreen, dialog, bottom sheet, banner, toast or carousel form, with rich text, media, up to three buttons, an activation-code field, scheduling, targeting and appearance options.

Order is fixed: activation → announcement → ads → splash → the original app. Every stage runs inside the copy's own launcher activity, so it survives a reboot and needs no host app.

## Features

- **App library** — browse installed apps (system / user), sorted by name, size or install time, with search.
- **Identity** — new name, **custom icon**, and **custom package name** (pre-filled with a unique value).
- **Startup screens** — the single install-copy card expands to switch splash, activation and ad screens on or off.
- **Ad editor** — per-ad format, content, media, buttons, timing, targeting and appearance, with a live preview, a test-show counter, JSON export/import and templates.
- **Best compatibility** — the device's Android version and vendor are detected before building, and the plan plus vendor-specific install warnings are shown in the editor.
- **Build log** — every stage (preflight, repackaging, alignment, signing, verification, installer) is recorded; on failure the log shows what broke and offers **Retry** and **Copy log**.

## Notes

- A copy must use a package name that is not installed; the editor pre-fills a unique one and rejects a package that is already in use.
- The copy is verified before install: manifest identity, MAIN/LAUNCHER entry point, injected classes, config asset, embedded media, signature and alignment.
- If a startup screen fails at runtime, the copy falls back to the original app instead of crashing, and the failure is written to its on-device log.
- Split APKs cannot be cloned: the source must be a single APK.
- Apps with signature-bound encryption cannot be cloned, because the copy changes the package and signature.
- The clone's launcher label is written into the binary manifest, so the new name is used even when the original label came from an Activity, a literal, or a localized resource.
- The modified APK is patched at the binary level (AXML/ARSC) and re-signed.
- Intended for icon/name/package experiments and repackaging research — use only with appropriate rights.
