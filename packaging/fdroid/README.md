# Paisa on F-Droid

This is a candidate recipe for the main F-Droid repository. No store flavour, paid features or licence server are involved. The application ID stays `dev.paisa`. The MIT licence covers the app and launcher artwork. The generated PC editor retains dependency notices.

## Before submitting

- Confirm the public donation recipient with the maintainer. Put the verified destination in [SUPPORT.md](../../SUPPORT.md) on the default branch. For a web donation page, add the same HTTPS address in the recipe's `Donate` field after `Changelog`. Do not publish bank credentials. Open More → Support Paisa from a test installation and verify where the link goes before announcing donations.
- Review [inclusion eligibility](https://f-droid.org/en/docs/Inclusion_Policy/). The first commit is dated 16 December 2026. Verify the actual public development period or document an applicable exception with independent evidence of real users. Do not submit private ledgers or identify users without consent.
- Confirm that the project URL, issues and privacy policy are public. Publish the reviewed release commit as tag `v0.4.0`. The recipe refers to that exact tag. Keep the tag immutable. Android version code 8 corresponds to Fastlane changelog 8.
- Verify a clean checkout with OpenJDK 17, SDK platform 37, Node.js and npm. No signing keys are needed. Run `npm --prefix pc ci --omit=dev --ignore-scripts --no-audit --no-fund` then `./gradlew :app:assembleRelease :app:testDebugUnitTest`. The generated bundle goes under app/build and is packaged as assets/app.js. F-Droid runs npm from the app subdirectory during the build after its source scan.

## Submission

In a fork of [fdroiddata](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md), create a branch named dev.paisa from master. Copy [dev.paisa.yml](dev.paisa.yml) to metadata/dev.paisa.yml. The descriptions, release notes and graphics stay in this project.

Run these commands in the fdroiddata checkout with fdroidserver installed.

```sh
fdroid checkupdates dev.paisa
fdroid rewritemeta dev.paisa
fdroid lint dev.paisa
fdroid build -v -l dev.paisa
```

Inspect the recipe diff and build logs. Open a new-app merge request with the tested recipe and evidence of eligibility. The F-Droid build infrastructure and maintainers make the final determination. For later releases, increase versionCode, update versionName, add a matching Fastlane changelog and push a new version tag.

## Signing and migration

The recipe requests normal F-Droid signing. A GitHub APK signed with the personal key cannot directly update an F-Droid installation or vice versa. Keep using the current signing source for seamless updates. Before changing sources, create an encrypted backup including receipts, verify it in a separate installation and retain a second copy. Never uninstall the only copy of a ledger to test an update.
