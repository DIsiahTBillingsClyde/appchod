# Project governance

## Roles

| Role | Who | Can |
|---|---|---|
| **Owner** | Repository owner ([@DIsiahTBillingsClyde](https://github.com/DIsiahTBillingsClyde)) | Final decisions, releases, holds the app-signing key, names the legal contacts |
| **Maintainer** | Appointed by the owner | Review and merge pull requests, triage issues |
| **Server admin** | Appointed by the owner | Operate the homeserver; no access to chat content (it's encrypted) |
| **Moderator** | Appointed by the owner | Handle reports under the [moderation policy](MODERATION_POLICY.md) |
| **Contributor** | Anyone | Open issues and pull requests |

Access is the least needed for the role and is reviewed **every 3 months**. Access is removed the same day someone leaves a role.

## How decisions are made
- Day-to-day changes: a pull request approved by a maintainer.
- Changes to the **spec, data map, privacy policy, terms, moderation policy or AI policy**: a pull request approved by the owner, with the reason recorded in the description.
- Disagreements: the owner decides.

## Repository protection (owner to switch on in GitHub settings)

- [ ] Settings → Branches: protect `main`. Require a pull request, 1 approval, passing status checks, and linear history. Block force pushes and deletion.
- [ ] Settings → Code security: turn on Dependabot alerts and security updates, secret scanning, push protection and private vulnerability reporting.
- [ ] Settings → Actions: allow only actions from GitHub and verified creators; set the default workflow token to read-only.
- [ ] Account: two-factor authentication on, using an authenticator app or security key.
- [ ] Require signed commits once all maintainers have signing set up.

> While the project is just starting, the owner may push directly to `main`. Turn on branch protection before inviting other contributors.

## Releases
1. Update `CHANGELOG.md` and the version numbers.
2. CI must be green, including security scans.
3. Build the release from a tagged commit. The build must be reproducible (M4).
4. Sign with the release key **offline** on the owner's machine. The key never goes into GitHub, CI or chat.
5. Publish the APK and its SHA-256 checksum on GitHub Releases; F-Droid builds independently from the tag.

## Secrets
- No secrets in the repository. CI and pre-commit checks scan for them.
- Server credentials live only on the server and in the owner's password manager.
- The app contains no API keys.

## Supply chain
- Dependencies are pinned in `gradle/libs.versions.toml`; Dependabot proposes updates, which go through review like any change.
- Gradle dependency verification (checksums) will be turned on at M4.
- A software bill of materials (SBOM) is published with each release from M4.
