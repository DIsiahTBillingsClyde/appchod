# AI remix policy

## What it does
AI remix rewrites what you type into a style (Shakespearean insult, pirate captain, nature documentary narrator, etc.). Only the rewritten line is sent to your friend.

## Where it runs
- **On your phone, entirely.** The model runs locally with llama.cpp. What you type and what the model writes never leave your phone until you choose to send the result.
- The project doesn't run an AI server, use an AI API or pay for AI usage.
- If your phone can't run the model, or you choose not to download it, the app uses hand-written preset templates instead.

## The model
- An open-weight model released under the Apache-2.0 licence (or an equally permissive licence), small enough for mid-range phones. The exact model and version are listed in the app's About screen and in `app/src/main/assets/remix/model.json` once M3 ships.
- Downloaded only after you agree, over HTTPS. The file's SHA-256 checksum is checked against the value shipped in the app before it is loaded. A file that doesn't match is deleted.
- You can delete the model in Settings at any time.

## Safety controls
1. **Fixed prompts.** The app writes the instruction for each style. It tells the model to keep the meaning, stay short and never use slurs or attack protected groups. In chats without spicy mode it also bans real profanity.
2. **Output filter.** Every result goes through the on-device safety filter (`SafetyFilter`) before the Send button is enabled. Results with slurs, hate terms, threats or (outside spicy mode) profanity are blocked and the user is asked to reroll.
3. **Limits.** At most 40 words, and at most 10 remixes a minute.
4. **Labelled.** Remixed messages always show an "AI remix" label to the recipient.
5. **Reportable.** Remixed messages can be reported like any other.

Small models are less reliable than large ones, so the filter, not the prompt, is the control we rely on.

## What we don't do
- We don't train any model on users' messages.
- We don't collect remix inputs, outputs or usage statistics.
- We don't offer AI features that generate images, voices or impersonate real people.

## Optional bring-your-own-key (future)
If added later, it will be off by default, the key will be stored in Android Keystore, requests will go directly from the phone to the provider the user chose, and the same output filter will apply.
