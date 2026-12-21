# Data map and retention schedule

The rule is **collect the least possible, keep it the shortest possible**. Any change that adds a row to this table needs a pull request reviewed by the project owner and an update to the privacy policy.

| Data | Where it lives | Why | Lawful basis (GDPR) | Retention | Who can access |
|---|---|---|---|---|---|
| Username, display name | Homeserver | Identify you to friends | Contract | Until account deletion | You, your contacts, server admins |
| Password | Homeserver, as a salted hash only | Sign in | Contract | Until account deletion | Nobody can read it |
| Age confirmation ("18+ confirmed" and the date) | Your phone (app storage). Sign-up also records agreement to the Terms | Prove the age gate was shown | Legal obligation | Until account deletion | Server admins |
| Date of birth | **Not stored.** Checked on the phone, then discarded | — | — | — | — |
| Message content | Homeserver, **end-to-end encrypted**; the server can't read it | Deliver messages | Contract | 90 days on the server (Synapse retention policy), then deleted. Copies on members' phones until they delete the chat | Chat members only |
| Message metadata (sender, room, time) | Homeserver | Routing and sync | Contract | 90 days | Server admins |
| Friends and rooms | Homeserver | Who you can chat with | Contract | Until you leave the room or delete the account | You, server admins |
| Friend requests | Homeserver (room invites) | Ask someone to be friends | Contract | Until accepted, declined or the account is deleted | You, the person invited, server admins |
| Encryption keys | Your phone only, in the Matrix SDK database, encrypted with a random passphrase kept in an Android Keystore-protected vault. No server key backup yet | Read your messages | Contract | Until you sign out or delete the account | Only you |
| IP address and user agent | Homeserver `user_ips` table. Access logs that contain IPs are switched off | Security and abuse prevention | Legitimate interests | **14 days** (`user_ips_max_age`; see CERT-In note in COMPLIANCE.md) | Server admins |
| Push endpoint (UnifiedPush) | Homeserver | Notifications | Contract | Until you sign out | Server |
| GIF search terms | Sent to the GIF provider through our proxy; the proxy keeps no logs | Find GIFs | Contract | Not stored by us | GIF provider (without your IP) |
| AI remix input | **Your phone only.** Never sent anywhere | Remix | — | Discarded after remixing | Only you |
| AI model file | Your phone | Run remixes | — | Until you delete it in Settings | — |
| Reports (your note plus the text of the messages you chose, copied by your phone) | Homeserver report tables, **not** end-to-end encrypted | Handle abuse | Legitimate interests; legal obligation | 180 days after the case closes, unless law requires longer. Synapse doesn't expire reports by itself: moderators delete closed ones through the admin API | Moderators |
| Blocks | Homeserver account data (`m.ignored_user_list`) | Enforce your choices | Contract | Until you undo them or delete the account | You, server admins |
| Spicy-mode setting | Room state event `app.appchod.spicy`. **Not end-to-end encrypted** | Enforce mutual consent | Contract | Until you change it or the room is deleted | You, chat members, server admins |
| Crash reports and analytics | **None** collected | — | — | — | — |

## Account deletion

Deleting your account in the app:
1. Deactivates your Matrix account with `erase: true`, which removes your profile and marks your messages for erasure from other members' future syncs.
2. Removes your push endpoints, account data and devices. (Appchod collects no email or phone number.)
3. Deletes the session, encryption keys and chats from the phone.
4. Keeps only what the law requires (for example an open moderation case), for the periods above.

## Data processors

| Processor | Purpose | Data | Agreement |
|---|---|---|---|
| Server host (TBD) | Runs the homeserver and proxy | Everything on the server | Data processing agreement required |
| GIF provider (TBD) | GIF search | Search terms only | Their API terms |
