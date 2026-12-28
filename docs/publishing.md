# Publishing

## Release flow (automated)

Pushing a tag that starts with `v` triggers `.github/workflows/android.yml`, which
runs the unit tests, builds a signed release APK and attaches it to a GitHub
Release.

```bash
# bump versionCode / versionName in app/build.gradle.kts first, then:
git tag v0.2.0
git push origin v0.2.0
```

Signing uses these GitHub Actions secrets (already set):
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
`ANDROID_KEY_PASSWORD`. Locally, signing reads `keystore.properties` (gitignored);
the keystore itself lives outside the repo.

> Keep the keystore and its passwords safe. Losing them means future releases
> cannot update installs signed with the old key.

## IzzyOnDroid (fastlane repo, easiest)

The repo ships fastlane metadata under `fastlane/metadata/android/`. Once there is
at least one signed GitHub Release, request inclusion by opening an issue on the
IzzyOnDroid request tracker and pointing it at this repository. IzzyOnDroid picks
up new releases from GitHub automatically after that.

Screenshots are optional but help: drop real device captures into
`fastlane/metadata/android/en-US/images/phoneScreenshots/`. Avoid screenshots that
show a real card UID.

## F-Droid (main repo)

F-Droid builds from source. Submit a Request For Packaging (RFP) issue on the
`fdroiddata` repository, or a merge request adding a build recipe. F-Droid requires
a reproducible build from source and no non-free dependencies; the current
dependency set (AndroidX, Compose, Room, kotlinx-serialization) qualifies.
