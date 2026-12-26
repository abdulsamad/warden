# 🚢 Releasing Warden

Releases are built and signed on GitHub by the **Release** workflow (`.github/workflows/release.yml`), which runs `scripts/release.sh` and leaves a draft on [GitHub Releases](https://github.com/abdulsamad/warden/releases). You test the draft's APK, then publish it. Obtainium users get it automatically.

The workflow has two jobs on separate machines. **build** has the signing key and runs Gradle, but its GitHub token can only read. **draft** can publish, but never runs Gradle or sees the key, and it checks the APK again before creating the draft. Code from a plugin or library still runs next to the key during the build, so review dependency changes before you approve a run.

## 🔑 Signing key (one-time)

The release key is **not** in this repository.

| What | Where |
|---|---|
| Keystore (PKCS12, RSA 4096, valid to 2056, alias `warden`) | `~/.android/keystores/warden/release.keystore` |
| Passwords and path | `~/.android/keystores/warden/signing.env` (read by `app/build.gradle.kts`) |
| Public certificate SHA-256 | README "Install" section and `EXPECTED_CERT_SHA256` in `scripts/release.sh` |

Like any other project's signing key, it lives in its own folder under `~/.android/keystores/`:

```
~/.android/keystores/warden/
├── release.keystore
└── signing.env
```

`signing.env` holds:

```properties
WARDEN_RELEASE_KEYSTORE=/Users/<you>/.android/keystores/warden/release.keystore
WARDEN_RELEASE_STORE_PASSWORD=...
WARDEN_RELEASE_KEY_ALIAS=warden
WARDEN_RELEASE_KEY_PASSWORD=...
```

> [!CAUTION]
> **Back up the whole `~/.android/keystores/warden/` folder off this machine** (a password manager or encrypted backup). If the key is lost, no future APK can install over an existing Warden: every user would have to uninstall, lose their settings and redo the adb grant. Never commit the key; `.gitignore` excludes `*.jks`, `*.keystore`, `*.p12`, `keystore.properties` and `signing.env`.

Without this file, `assembleRelease` fails on purpose rather than producing an unsigned or debug-signed APK.

## 🔒 GitHub setup (one-time)

The workflow reads the key from an environment named `release`. Set it up **before** the first run: a run without it creates an environment with no protection. If `release` already exists, check its rules before adding secrets.

1. **Settings > Environments > New environment**, name it `release`.
2. Turn on **Required reviewers** and add yourself. Leave **Prevent self-review** off, and turn off **Allow administrators to bypass**.
3. Under **Deployment branches and tags**, choose **Selected branches and tags** and add `main`.
4. Add the two secrets to the environment (not to the repository):

   ```bash
   base64 -i ~/.android/keystores/warden/release.keystore | gh secret set WARDEN_KEYSTORE_BASE64 --env release
   gh secret set WARDEN_SIGNING_ENV --env release < ~/.android/keystores/warden/signing.env
   ```

GitHub now holds a copy of the key, so anyone who takes over the maintainer's account could use it. Keep two-factor authentication on, and review any change under `.github/workflows/` or `scripts/release.sh` carefully. Secrets can't be read back, so they are not a backup.

## 🔢 Versioning

- `VERSION_NAME` in `gradle.properties` is the only place the version is set (semver `MAJOR.MINOR.PATCH`, each part 0-99).
- `versionCode` is derived from it: `1.2.3` becomes `10203`, so it always increases with the version.
- Tags are `v<version>`. Asset names carry **no version** (`warden.apk`), so `https://github.com/abdulsamad/warden/releases/latest/download/warden.apk` always serves the newest release. The README and the website link to that URL: never rename the asset.

## 📦 Cutting a release

1. Move the notes from `## [Unreleased]` in `CHANGELOG.md` into a new `## [x.y.z] - YYYY-MM-DD` section.
2. Set `VERSION_NAME=x.y.z` in `gradle.properties`.
3. Commit, push `main`.
4. Start the workflow and approve the run when GitHub asks:

   ```bash
   gh workflow run release.yml -f version=x.y.z
   ```

5. Download the APK from the draft and install it on a phone:

   ```bash
   gh release download vx.y.z -p warden.apk -D dist --clobber
   adb install -r dist/warden.apk
   ```

   Run through the app: setup, **Test on this device**, open and leave a watched app. R8 only runs on release builds, so the debug build doesn't prove this.
6. Publish the draft, on the Releases page or with:

   ```bash
   gh release edit vx.y.z --draft=false --latest
   ```

   This creates the tag. If `gh` answers 404, publish from the Releases page. To reject a draft instead, run `gh release delete vx.y.z`; also delete any older draft that a newer version replaces, so it can't be published over it.

`scripts/release.sh x.y.z --dry-run` still builds and verifies on your machine, without uploading anything. If GitHub Actions is unavailable, `scripts/release.sh x.y.z` creates the same draft from there. `--publish` skips the build and creates the draft from what is already in `dist/`; the workflow uses it for its second job.

The script stops at the first problem. Before creating the draft it checks that:
- `gh` is installed and logged in
- it's on a clean `main` that matches `origin`
- the tag (locally and on `origin`) and the GitHub release don't exist yet
- the version is higher than the last `v*` tag (Android won't install a lower version over a higher one)
- `VERSION_NAME` and the changelog section match the version

It then runs `lintRelease` and `assembleRelease`, checks that the APK is v2-signed **with the expected certificate**, has the right version and matches its checksum, and creates the draft release with these assets (run by hand, it asks for confirmation first):

| Asset | Purpose |
|---|---|
| `warden.apk` | The app. The only APK, so Obtainium needs no filter. |
| `warden.apk.sha256` | Checksum users can verify. Also at a fixed URL, `releases/latest/download/warden.apk.sha256`, for anything that shows the current checksum. |
| `warden-mapping.txt` | R8 mapping, to read stack traces from user reports. Each release keeps its own copy; `dist/` only holds the latest. |

The release notes are that version's changelog section, plus a link to the one-time setup, the checksum and the certificate fingerprint. Only the title and notes can be edited afterwards.

Releases are **immutable** (repository setting): once published, the assets can't be replaced and the tag can't be moved or deleted. GitHub also signs a release attestation, so anyone can check a download is the published file:

```bash
gh release verify-asset vX.Y.Z warden.apk
```

## 🧯 If something goes wrong

- **Wrong release published:** its files and tag are locked, so don't try to fix it in place. Release a **new patch version** with the fix, and edit the bad release's notes to say which version replaces it. Never reuse a version number: installed copies and Obtainium have already seen it.
- **The workflow failed:** no tag exists yet. Delete any half-made draft with `gh release delete vX.Y.Z`, fix the cause and start a new run (**Re-run** would build the old commit).
- **Script refuses the certificate:** the build picked up a different key. Check the environment secrets (or `~/.android/keystores/warden/signing.env` for a local run) before doing anything else.
