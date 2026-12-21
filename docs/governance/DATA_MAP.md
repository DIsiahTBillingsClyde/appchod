# Data map and retention schedule

The rule is **collect the least possible, keep it the shortest possible**. Any change that adds a row to this table needs a pull request reviewed by the project owner and an update to the privacy policy.

| Data | Where it lives | Why | Lawful basis (GDPR) | Retention | Who can access |
|---|---|---|---|---|---|
| Username, display name | Homeserver | Identify you to friends | Contract | Until account deletion | You, your contacts, server admins |
| Password | Homeserver, as a salted hash only | Sign in | Contract | Until account deletion | Nobody can read it |
| Recovery email (optional) | Homeserver | Password reset | Consent | Until you remove it or delete the account | Server admins |
| Age confirmation ("18+ confirmed" and the date) | Homeserver account data | Prove the age gate was shown | Legal obligation | Until account deletion | Server admins |
| Date of birth | **Not stored.** Checked on the phone, then discarded | — | — | — | — |
| Message content | Homeserver, **end-to-end encrypted**; the server can't read it | Deliver messages | Contract | 90 days on the server (Synapse retention policy), then deleted. Copies on members' phones until they delete the chat | Chat members only |
| Message metadata (sender, room, time) | Homeserver | Routing and sync | Contract | 90 days | Server admins |
| Friends and rooms | Homeserver | Who you can chat with | Contract | Until you leave the room or delete the account | You, server admins |
| Encryption keys | Your phone; optional encrypted key backup on the server | Read your messages | Contract | Until you delete them | Only you |
| IP address and user agent | Server access logs | Security and abuse prevention | Legitimate interests | **14 days** (see CERT-In note in COMPLIANCE.md) | Server admins |
| Push endpoint (UnifiedPush) | Homeserver | Notifications | Contract | Until you sign out | Server |
| GIF search terms | Sent to the GIF provider through our proxy; the proxy keeps no logs | Find GIFs | Contract | Not stored by us | GIF provider (without your IP) |
| AI remix input | **Your phone only.** Never sent anywhere | Remix | — | Discarded after remixing | Only you |
| AI model file | Your phone | Run remixes | — | Until you delete it in Settings | — |
| Reports | Moderation inbox | Handle abuse | Legitimate interests; legal obligation | 180 days after the case closes, unless law requires longer | Moderators |
| Blocks and mutes | Homeserver account data | Enforce your choices | Contract | Until you undo them or delete the account | You |
| Spicy-mode setting | Room account data | Enforce mutual consent | Contract | Until you change it | You, chat members see whether it's on |
| Crash reports and analytics | **None** collected | — | — | — | — |

## Account deletion

Deleting your account in the app:
1. Deactivates your Matrix account with `erase: true`, which removes your profile and marks your messages for erasure from other members' future syncs.
2. Removes your recovery email, push endpoints and account data.
3. Keeps only what the law requires (for example an open moderation case), for the periods above.

## Data processors

| Processor | Purpose | Data | Agreement |
|---|---|---|---|
| Server host (TBD) | Runs the homeserver and proxy | Everything on the server | Data processing agreement required |
| GIF provider (TBD) | GIF search | Search terms only | Their API terms |
