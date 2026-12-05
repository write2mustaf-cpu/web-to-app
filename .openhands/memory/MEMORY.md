# Project memory — web-to-app

## Building in this sandbox (no JDK/SDK preinstalled)
- JDK: `/workspace/tools/jdk-21.0.13.1+2` (Temurin 21, downloaded tarball; `apt-get` is unusable — not root).
- Android SDK: `/workspace/tools/android-sdk` (cmdline-tools 13114758, platform-tools, platforms;android-36, build-tools;36.0.0). Unzip via python `zipfile` — `unzip` is absent.
- `local.properties` must exist (`sdk.dir=...`), and a release keystore must be configured (`signing.storeFile/storePassword/keyAlias/keyPassword`) or `app/build.gradle.kts` throws at *configuration* time even for debug tasks.
- Build: `./gradlew :app:assembleStandardRelease -Pkotlin.daemon.jvmargs=-Xmx4g -Dorg.gradle.jvmargs="-Xmx5g -XX:MaxMetaspaceSize=1g"` (~8 min cold, 4 cores/15 GB).
- `-PskipShellTemplateSync=true` skips embedding `assets/template/webview_shell.apk`; build it with `:shell:assembleRelease :app:syncShellTemplateApk` (~5 min) before packaging a usable APK.
- Verification: `build-tools/36.0.0/apksigner verify -v --min-sdk-version 21 <apk>` (v1 must be true), `aapt2 dump badging`.

## Known test failures unrelated to feature work (as of v2.9.8 tree)
- `BackupRestoreIntegrityTest` (asserts `AppCloner.kt` has no `writeEntryDeflated`; HEAD has 7).
- `SigningMigrationTest` (backup keystore unlock message mismatch).
- `WebDownloadTransferTest` ×5 (JDK 21 `sun.security.ssl.NamedGroup$SupportedGroups` init failure in Robolectric TLS tests).
