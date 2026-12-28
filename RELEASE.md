# Releasing Cyzer Calendar

This is the maintainer procedure for producing and publishing a signed Cyzer
Calendar APK.

## Signing key

All Cyzer Suite apps are signed with the same release key:

- Keystore: `~/.android/cyzer-suite-signing/release.keystore`
- Alias: `cyberpass`
- Certificate SHA-256:
  `57:AD:4C:6E:22:75:2E:D4:99:CF:37:D5:AD:FF:8F:06:6F:90:08:68:AE:EE:FF:94:3B:A2:34:87:5F:B2:0A:5C`

The keystore and its passwords must never be committed. Keep an offline backup;
losing the key prevents future updates to every installed copy.

This app has no Gradle signing config, so `assembleRelease` produces an
unsigned APK that must be aligned and signed with `apksigner`.

## Procedure

1. Update `versionCode` and `versionName` in `app/build.gradle.kts`, plus the
   version line, download section and `CHANGELOG.md`.
2. Run the checks:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```

3. Build the unsigned release:

   ```bash
   ./gradlew clean :app:assembleRelease
   ```

4. Align and sign it:

   ```bash
   cd /tmp/opencode
   zipalign -p -f 4 \
     "/path/to/Cyzer Calendar/app/build/outputs/apk/release/app-release-unsigned.apk" \
     CyzerCalendar-v1.0.0-aligned.apk
   apksigner sign \
     --ks ~/.android/cyzer-suite-signing/release.keystore \
     --ks-key-alias cyberpass \
     --out CyzerCalendar-v1.0.0.apk \
     CyzerCalendar-v1.0.0-aligned.apk
   rm CyzerCalendar-v1.0.0-aligned.apk
   sha256sum CyzerCalendar-v1.0.0.apk > SHA256SUMS.txt
   ```

5. Verify the signature and manifest:

   ```bash
   apksigner verify --verbose --print-certs CyzerCalendar-v1.0.0.apk
   aapt2 dump badging CyzerCalendar-v1.0.0.apk | head -3
   ```

   The certificate digest must match the fingerprint above.

6. Commit the version and documentation changes, then tag and publish:

   ```bash
   git tag -a v1.0.0 -m "Cyzer Calendar v1.0.0"
   git push origin main v1.0.0
   gh release create v1.3.0 \
     --repo jorgeh-nemesis/CyzerCalendar-FOSS \
     --title "Cyzer Calendar v1.3.0" \
     --notes-file /tmp/opencode/CyzerCalendar-v1.3.0-notes.md \
     /tmp/opencode/CyzerCalendar-v1.3.0.apk /tmp/opencode/SHA256SUMS.txt
   ```

   Create the release as a draft, upload the assets, then publish it, so the
   publish event carries notes and assets together.

7. The push and the published release trigger the
   [Mirror to CyzerCorp](.github/workflows/mirror.yml) workflow, which copies
   the tag and the release (notes + assets) to the download mirror
   `CyzerCorp/CyzerCalendar-FOSS`. Wait for it to finish, then confirm:

   ```bash
   gh run list --repo jorgeh-nemesis/CyzerCalendar-FOSS --workflow mirror.yml --limit 3
   gh release view v1.3.0 --repo CyzerCorp/CyzerCalendar-FOSS
   ```

   If the release was edited or an asset was replaced after publishing, re-sync
   it with:

   ```bash
   gh workflow run mirror.yml --repo jorgeh-nemesis/CyzerCalendar-FOSS -f tag=v1.3.0
   ```

   Setup and token rotation live in [`docs/MIRROR.md`](docs/MIRROR.md).

8. Re-download the published asset (from the mirror) and repeat the signature
   and checksum verification.
