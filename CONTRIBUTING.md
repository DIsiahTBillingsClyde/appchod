# Contributing to Appchod

Thanks for helping. Please read the [code of conduct](CODE_OF_CONDUCT.md) first.

## Ways to help
- **Content packs.** New insults, quotes, swears, emoji riddles and mad-lib words in `app/src/main/assets/packs/`. All entries must follow the content rules in the [moderation policy](docs/governance/MODERATION_POLICY.md#5-content-packs). Real profanity must be tagged `"spicy": true`.
- **Code.** Pick an issue labelled `good first issue`, or open an issue to discuss a bigger change first.
- **Translations and testing** on real phones.

## Building
See the README. You need JDK 21 and the Android SDK (API 36).

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

## Pull requests
1. Keep each pull request to one change.
2. Add or update tests. Content packs are checked by `ContentPackTest`.
3. Make sure CI is green.
4. Changes to anything in `docs/governance/`, `docs/security/` or `legal/` need the owner's approval.
5. Don't add dependencies that aren't open source or that phone home (analytics, ads, Google Play Services). F-Droid will reject them, and so will we.

## Licence
By contributing, you agree that your contribution is licensed under GPL-3.0-or-later.
