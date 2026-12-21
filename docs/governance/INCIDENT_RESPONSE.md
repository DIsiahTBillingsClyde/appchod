# Incident response plan

An incident is anything that could expose, change or destroy user data, or take the service down: a leaked key, a server breach, a vulnerability being exploited, a malicious release, or a large abuse wave.

## Severity

| Level | Example | Response starts |
|---|---|---|
| **SEV1** | Server breach, leaked signing key, malicious APK published, user data exposed | Immediately |
| **SEV2** | Exploitable vulnerability with no known exploitation; service down | Within 4 hours |
| **SEV3** | Minor bug with a security angle; abuse wave contained by rate limits | Next working day |

## Steps

1. **Detect and record.** Open a private incident note (never a public issue). Write down the time, who noticed and what was seen.
2. **Contain.** Rotate the affected credentials, take the affected server offline or into read-only mode, revoke the bad release.
3. **Assess.** What data, how many users, which countries, is it still happening?
4. **Notify** (clocks start when we become aware):

   | Who | When | Applies when |
   |---|---|---|
   | CERT-In (India) | Within **6 hours** | Reportable cyber incident affecting Indian users (**Counsel** to confirm applicability) |
   | EU/UK data protection authority | Within **72 hours** | Personal data breach unless unlikely to cause risk |
   | India Data Protection Board | Without delay; detailed report within 72 hours | Personal data breach affecting Indian users |
   | Affected users | Without undue delay | High risk to them (GDPR) or any breach (DPDP) |
   | F-Droid and GitHub | Immediately | A malicious or compromised release |

5. **Fix.** Patch, release, verify.
6. **Review.** Within 2 weeks, write a blameless post-mortem: timeline, cause, what changed. Publish a summary if users were affected.

## Signing-key compromise

The app-signing key is the most sensitive secret: anyone who has it can ship a fake update.
- Keep it offline, encrypted, with two backups in separate places.
- If it leaks: announce immediately on the repository and website, publish the new key fingerprint, ask F-Droid to pull the affected builds, and tell users to reinstall. Android does not allow rotating the key in place for apps installed outside a store with key rotation support, so prevention matters most.

## Contacts

Keep a private, offline list of: the operator, the server host's abuse and support contacts, CERT-In's reporting address, the relevant data protection authority, and counsel.
