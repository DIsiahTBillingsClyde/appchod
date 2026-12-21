# Moderation policy

Appchod chats are private and end-to-end encrypted, so moderators **cannot** read chats. Moderation works on what users report, on account-level signals (spam rates, many blocks) and on the content packs we ship.

## 1. What users can do

| Action | Effect |
|---|---|
| Block | The server stops delivering that person's messages and friend requests to you (Matrix ignore). Undo any time from the chat menu |
| Report | Sends moderators the messages **you** choose (your phone copies their text into the report), the sender's username and your note |
| Turn off spicy mode | Real swears are hidden and spicy messages blur, for that chat |

### How reports reach moderators

Reports arrive in Synapse's report tables (`GET /_synapse/admin/v1/user_reports`). The reason field starts with `[Appchod report v1]`, then the reporter's note, then one line per reported message: its event ID, kind and text. Moderators check the event IDs exist, decide, and delete the report through the admin API once the case has been closed for 180 days ([DATA_MAP.md](DATA_MAP.md)). See [server/DEPLOY.md](../../server/DEPLOY.md) for the admin commands.

## 2. Response times

| Report type | Acknowledge | Decide |
|---|---|---|
| Threats, child safety, non-consensual intimate content, terrorism | Within 24 hours | Within 24 hours |
| Harassment, hate, spam | Within 24 hours | Within 7 days |
| Grievance from India (IT Rules) | Within 24 hours | Within 15 days |

## 3. Enforcement ladder

1. **Warning** for a first minor breach.
2. **Temporary suspension** (7 days) for a repeat or a moderate breach.
3. **Permanent ban** for severe breaches (threats, child sexual abuse material, doxxing) or a third strike.

Severe illegal content is also reported to the authorities where the law requires it (for example, child sexual abuse material to NCMEC or the relevant national body).

Every action comes with a **statement of reasons**: which rule, what content, and how to appeal.

## 4. Appeals

Any enforcement can be appealed once, within 30 days, through the in-app form. A different moderator decides when possible. Decisions on appeal are final.

## 5. Content packs

The insults, quotes, swears, emoji riddles and mad-lib words shipped in the app are content **we** publish, so they get the strictest review.

- Each pack change is a pull request reviewed by a maintainer who didn't write it.
- **Never accepted:** slurs; content attacking people for race, ethnicity, religion, caste, gender, sexuality, disability or nationality; threats or encouragement of self-harm; sexual content; real people's private information.
- Entries with real profanity are tagged `spicy` and only appear when spicy mode is on.
- Real quotes need an accurate attribution, or must be marked as invented or misattributed for comedy.
- Anyone can report a pack entry; reported entries are reviewed within 7 days and removed if they break the rules.

## 6. Transparency

We publish a yearly transparency report: number of reports by category, actions taken, appeals and outcomes, and government requests.

## 7. Moderator safeguards

- Moderator access is limited to the report inbox; they can't read chats.
- Every moderator action is written to an audit log.
- Moderator access is reviewed every 3 months.
