# Changelog

What changed in each AskCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/AskCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.11 (2027-01-01)

Checked before this release was published, with a made-up AI server on a computer and without a crash of AskCtrl.

**On a Samsung Galaxy S9**, with test builds shrunk like the released one: the update from 0.1.10 with the app lock on, where the PIN, the API key, a project and a chat were kept, also after a restart, and a new message went out once; a wrong PIN; the PIN page on its side in English, German and Dutch; Cancel and Back while the lock is saved, and the lock off and on again; the settings in light and dark mode. With the phone on its side, in English and in German with the largest text: a message typed, an earlier message edited, and the last switch of the panel behind the "+" tapped.

**On an Android emulator:** the same, and the message field with a file attached and with the note that an API key is missing; a chat's menu at six heights and text sizes, tapped and closed with Back; a chat renamed with the phone on its side; every setting, "About you", a project and a provider changed, and still there after a new start; the settings and projects saved to a file and brought back, a broken file refused, and a chat exported; a wrong PIN in German with the phone on its side. In a test build that isn't shrunk: every page with its panels and questions in German and French with the largest text, upright and on its side.

**Not tried:** a real AI provider, a real fingerprint, and TalkBack.

### Fixed
- With the phone on its side, the panel for adding something to a message scrolls to its last line.
- A field low on a page no longer ends up behind the keyboard: a provider's API key and address, and, with the phone on its side, "About you" and a project's instructions.
- With the phone on its side and the keyboard open, a question with a field to type in shows the field, and its buttons can be scrolled to.
- With the phone on its side and the keyboard open, a chat's title makes room for the message field, and the message field for an earlier message you edit. Files you attached aren't shown then; the "+" is coloured instead.
- With large text and the phone on its side, the note that an API key is missing no longer pushes the message field behind the keyboard. The note scrolls when it has less room.
- What you changed in an earlier message is no longer lost when that message is scrolled off the page before you send it.
- A panel from the bottom that is almost as tall as the screen could stick, with the phone on its side and large text: no tap and no Back closed it. It keeps a fixed distance from the top now. This was seen in two other apps of this series that have the same kind of panel, not in AskCtrl.
- With large text, a setting's choice stands under its name, and more of names, chats and models is shown before it's cut off. A question's buttons that don't fit beside each other go below each other.
- In light mode, a switch that is on is easier to see: a darker colour behind its white knob.

## v0.1.10 (2026-12-29)

Checked before this release was published, with a made-up AI server on a computer and test builds shrunk like the released one, without a crash of AskCtrl.

On a Samsung Galaxy S9: the update from 0.1.9 with the app lock on, where the PIN, the API key, a project and a chat were kept, also after a restart, and a new message went out once; a wrong PIN, the PIN page on its side, Cancel and Back while the lock is saved, and the lock off and on again. A chat exported from the chat list and from its own page while Android ended AskCtrl behind its file page: written whole. When a made-up storage app refused, no file was left, and an earlier file stayed as it was.

On an Android emulator: the same from a project, and with the app lock on, where the file was written after the PIN; an open chat that came back after Android had ended AskCtrl, the chat list when that chat was gone, and the message with "Try again" when the chats couldn't be opened; settings that can't be read, with "Try again" and "Start over"; long questions in German with the largest text and the phone on its side, readable to the last word (their pictures from a test build that allows screenshots there); and words typed into a question, still there after turning the phone.

**Not tried:** a real AI provider, a real fingerprint, and a phone that is really full.

### Fixed
- **A chat you export from the chat list or a project is saved also when Android ends AskCtrl behind its file page**, which it does when memory is short. That left an empty file and no message. If the chat can't be read any more, AskCtrl says so and leaves no empty file.
- An open chat stays open when Android ended AskCtrl in the meantime, also when reading your chats takes a moment. AskCtrl could go back to the list before they were read.
- A question whose words don't fit on the screen, with large text or the phone on its side, scrolls. The end of it was cut off. With the phone on its side its title scrolls along with the words.

## v0.1.9 (2026-12-27)

Checked before this release was published, with a made-up AI server on the PC and without a crash of AskCtrl. **On a Samsung Galaxy S9, with a test copy shrunk like the released one:** updating from 0.1.8 with a PIN, a key, a project and a chat, all still there; a new message; a wrong PIN and then the right one; the PIN page on its side in English, German and Dutch, also with larger text and with the phone turned while typing; "Cancel" and Back while the lock is being turned off and on; Settings, light and dark, with normal and larger text; the settings backup, restored after a setting was changed and a project deleted: both were back; the backup over an older, longer file; a chat exported as Markdown; a place that refuses to be written, which says so, leaves no empty file and leaves an older file as it was; and a chat after its server was removed. **On an Android emulator:** settings that can't be read, also at the largest text size: nothing is sent, "Try again" brings the settings back and then the message goes out once; a setting that can't be saved; fingerprint unlock with a stand-in for the finger; the settings backup when Android had ended AskCtrl behind the file page; and the main pages in English, German, French and Dutch, also with the largest text. **Not tried:** a real AI provider in this version, a real fingerprint, and a phone that is really full.

### Fixed
- **Turning on fingerprint unlock asks for your app PIN first.** Before, somebody who got hold of the unlocked phone and could add a fingerprint to it could keep a way into AskCtrl.
- **The PIN page fits a phone on its side**, with the digits next to the dots. The keys no longer lose their background after a wrong PIN, and a long message that goes away doesn't move them. While a PIN is being saved the page says so, and Cancel and Back wait for it.
- **While your settings can't be read, a chat says so.** A chat with a server of your own asked for "your ep-... API key", with an internal ID and no way on. Now it says that your settings can't be read and offers "Try again". When you tap Send, a dialog says that nothing was sent; the short message was cut off at the largest text sizes.
- When the server of a chat was removed, the chat asks you to pick another model instead of asking for a key.
- A setting that can't be saved, for example on a full phone, says so. The switch only jumped back.
- In Settings, the switches under "Privacy and security" have the same icon tile as the other rows.
- A long name of a setting isn't cut off after two lines any more with large text.

## v0.1.8 (2026-12-26)

Checked before this release was published, with a stand-in for the AI provider and made-up chats, projects and keys. **On a Samsung Galaxy S9, with a build shrunk like the released one:** updating from 0.1.7 with a PIN, with a wrong and the right PIN; the app lock off and on; chats with answers; deleting one chat and all chats, with a restart after each; a backup to a new file and over an existing one. **On the same phone with a test build:** deleting when the folder doesn't allow it; a chat with an attachment deleted while its answer was still coming in; a backup when the projects can't be opened any more once the file is picked; settings that can't be read, with "Try again"; and a lock that stays on because nothing can be saved. Almost all of this was repeated on an Android emulator, partly with a test build instead of the shrunk one, and there also the changed messages in English, German, French and Dutch, dark with normal text and light with the largest. **Not tried:** a real provider or API key, a real fingerprint, and a phone that is really full.

### Fixed
- **Deleting chats only counts when they are gone.** "Delete all chats" said "Deleted" before the files were gone, and nobody looked. Now a chat that is still on the phone stays in the list, and AskCtrl says that not everything could be deleted.
- **A backup leaves no empty file behind.** When the chats or projects couldn't be opened any more by the time you had picked a file, an empty one stayed. AskCtrl now only opens the file when it has something to write, and never deletes a file that was there before with something in it.
- **Turning the app lock off only counts once that's saved.** If it can't be saved, for example on a full phone, the lock stays on with the same PIN and says so.
- The message for settings that can't be read starts with what matters: nothing was sent.

## v0.1.7 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with a stand-in server, made-up keys, chats and projects: updating from 0.1.6 with a PIN and changing the PIN; the app lock's file damaged, its copy damaged, and both, with the lock's reset; the PIN's key lost, with the reset; the key of the chats and projects lost and working again, "Start empty", and a backup and a restore while they can't be opened; the API keys closed for a while, lost and typed again; the settings file damaged, "Try again" and "Start over", with a count of what was sent; a question whose answer never came; the phone turned with a half-typed name. **Only found and repaired by reading the code, not tried on a phone:** what 0.1.6 did with a backup made at such a moment, a full phone, and putting the old projects back when the settings can't be saved. **Not tried at all:** a real provider or API key, a real fingerprint, a real screen lock for the reset (a stand-in confirmed it), and a phone that lost its keys in a real update.

### Fixed
- **No answer is no longer the same as "couldn't reach the server".** When a server has taken a question and the connection breaks before its answer, AskCtrl says that no answer came and that the provider may have counted it. AskCtrl also makes sure that the phone's own network code can't send such a request again by itself. That repeat was only seen in a test on a computer; on the phone 0.1.6 sent the question once as well.
- **API keys no longer seem to be gone because the phone's secure storage failed for a moment.** AskCtrl looked only once, at the start, and a key added after that took the place of the others. Now it looks again, and keys it still can't open are set aside instead of written over. While they can't be opened AskCtrl says so and why, instead of "No key yet".
- **"Wrong PIN" for the right PIN after a phone update.** The PIN is checked with a key in the phone's secure hardware, and after a system update some phones can't use that key any more. AskCtrl now asks the hardware itself. If the key is lost, the lock screen says so, your fingerprint opens it, and you choose a PIN again. Without a fingerprint, the phone's screen lock lets you reset the lock and keep your chats, API keys and settings. If the secure storage only didn't answer, it says that instead of counting a wrong try.
- After a fingerprint was added on the phone, fingerprint unlock turns itself off once the PIN has opened the app, instead of saying so at every lock. Turn it on again in Settings.
- **Turning the phone keeps the page you were on,** with what you typed. It started again when the phone was turned on its side or back.
- **Chats, projects and attachments that can't be opened are never deleted or written over,** and come back by themselves as soon as the phone gives their key again. AskCtrl keeps trying and has a "Try again"; until now it looked only once per start. "Start empty" is your own choice: the old chats stay on the phone and join the new ones if their key ever works again. What was encrypted with a key the phone has lost for good can't be opened by any version of AskCtrl.
- **While your projects can't be opened, no backup is made.** The backup said "Saved", but it held no projects, and restoring it later would have removed them. The Projects page now says that they can't be opened, instead of "No projects yet".
- A backup only counts as restored once your projects are saved. On a full phone AskCtrl said "Restored" although they weren't. If the settings can't be saved after that, the projects you had come back.
- A save that fails halfway no longer costs the last good copy of the file.
- **A damaged file can no longer turn the app lock off.** Android reads such a file as empty, and AskCtrl then took it for "no PIN was ever set". The lock now has a second copy. If neither can be read, AskCtrl stays locked and offers the reset with the phone's own screen lock.
- **Settings that can't be read are no longer taken for the standard ones.** AskCtrl says so, keeps the file, and lets you try again or start over. Until then nothing is sent, because your own servers and addresses are among the settings, and "Hide in screenshots" and "Hide in recent apps" count as on.
- After "Start over" the API keys stay, but AskCtrl asks you to check a provider's address before it sends anything there. Your own address was among the settings that were lost, and without this a key could have gone to the provider's standard address.
- A damaged list of models or addresses inside the settings counts as damaged settings, no longer as an empty list.
- "About you" is only saved when you typed something in it. A new chat no longer keeps a provider or model that AskCtrl took because the settings couldn't be read.
- The usage counter is kept twice, and a damaged one is no longer written over.

### Security
- New keys for the PIN are no longer made in the separate security chip but in the phone's ordinary secure hardware, and a key that still works moves over by itself. This gives up some protection against someone who takes the phone apart, for keys that survive a phone update.
- The key your chats and API keys are encrypted with moves to the ordinary secure hardware in the same way, one step per start.
- The PIN's key is only replaced after the new copy was read back and opened, and nothing is deleted before that.

## v0.1.6 (2026-12-23)

Checked before this release was published, with test builds on a Samsung Galaxy S9 and a stand-in server: updating from 0.1.5 with the app lock on keeps the server, a project and its chat, and going back to the top on Usage (Chats and Projects had too little to scroll).

### Fixed
- **Tap the tab you're on to go back to the top** of its page, in the bar at the bottom and in the side rail in landscape. Until now that did nothing.

## v0.1.5 (2026-12-23)

Checked before this release was published: a debug build of this code on a Samsung Galaxy S9 without a screen lock, with a made-up API key, project and chat on a stand-in server. After updating from 0.1.4 with the app lock on, all three were still there and the chat could go on. A reset asked twice, and afterwards no file of AskCtrl was left and the lock was off. Not tried on a phone: confirming with the phone's screen lock, and finishing a reset that was cut off in 0.1.4.

### Changed
- **"Forgot PIN?" now erases everything the app lock protects.** Until now your API keys, your "About you" text and AskCtrl's settings stayed, so someone who reset the lock could go on using your keys. Now they go together with your chats, projects and attachments. The page lists what is erased and AskCtrl asks a second time before it starts.
- A reset that was started in 0.1.4 and cut off also erases everything at the next start.

## v0.1.4 (2026-12-23)

Checked before this release was published: on a Samsung Galaxy S9 without a screen lock, with a made-up chat file: a reset with the app closed right after confirming, a reset that was cut off earlier, and updating from 0.1.3 with the app lock on. Not tried: confirming with a phone's screen lock, and a reset with real chats or API keys saved.

### Fixed
- **"Forgot PIN?" turns the app lock off only once your chats are really gone.** The files were deleted in the background, so an app that was closed at that moment could leave chats behind without a lock. The reset is now written down first, the lock goes last, and a reset that was cut off is finished at the next start, before anything is shown.

## v0.1.3 (2026-12-17)

### Security
- **Plain `http://` only works for servers on your own network** (192.168…, a .lan name, this phone). A new address on the internet needs `https://`, and AskCtrl says so in the dialog. A server you already added that way keeps working, with a warning on its page.
- A provider's page (where the API key is typed) never shows in screenshots or screen recordings, and copied text has no preview.
- The keyboard is asked not to learn from what you type in AskCtrl. Words it already knows are still suggested.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

### Fixed
- The chat list shows maths as in the chat instead of raw `$…$`, and a preview that is cut short ends in "…".
- Usage: the empty screen shows its whole explanation.
- The current tab always shows its name when there is room for it.
- A switch's explanation is never cut short; tiles next to each other are the same height; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.

## v0.1.2 (2026-12-15)

### Fixed
- Something shared to AskCtrl or an app shortcut tapped after Android had closed AskCtrl in the background is no longer ignored.
- **Phone on its side:** screens keep clear of the navigation buttons and the camera cutout at the left or right edge.
- **Large text:** the bottom bar shows the selected tab's name only when it fits whole (no "Vi…"); a switch's explanation in Settings is never cut short.

## v0.1.1 (2026-12-15)

### Changed
- The **bottom bar** sits lower, closer to the bottom edge, like the other Ctrl apps.

### Fixed
- **Sending from further up a chat** now goes to the end, to your message and the answer coming in; before, the chat stayed where you had scrolled to.
- **"Add your API key" in a new chat** with large text or a narrow screen: the button goes under the message instead of squeezing it to a word a line.
- **Back** tapped twice quickly could close the main screen too and leave an empty screen.
- **Large text:** the bottom bar's tabs always fit; the selected tab's name shortens if it must.

## v0.1.0 (2026-12-15)

The first Android version of AskCtrl, the Ctrl series' AI chat client for Claude, OpenAI and your own servers (until now only on Linux phones).

### New
- **Chats** with search, pinned chats and sections by day; rename, pin, move to a project, export or delete.
- **A model picker per chat** with the Claude and GPT models, your servers' models or any id you type, list prices shown; the lists can be fetched from the providers.
- **Streaming answers** with Stop, Regenerate (also with another model), editing an earlier message into a new branch, and arrows to flip between branches.
- **Markdown** with code colours and a copy button, tables, lists, quotes and maths shown simply (tap for the TeX).
- **Thinking** (Claude's adaptive thinking and effort, OpenAI's reasoning effort) with the summary folded above the answer.
- **Web search** per chat, with the sources under the answer.
- **Attachments:** pictures (made smaller when large; HEIC photos become JPEG), PDFs and text files from the pickers or the camera, or shared to AskCtrl from another app.
- **Projects** with their own instructions and model, and **About you** for every chat.
- **Share** a chat, copy it as Markdown or export a `.md` file.
- **Usage and cost** per provider and model, this month or all time, and on every answer.
- **Prompt caching** and declined-request fallbacks for Claude.
- **Your own OpenAI-compatible servers** (Ollama, OpenRouter, llama.cpp, vLLM, LM Studio…).
- Chats, projects and attachments **encrypted at rest**; API keys encrypted with their own key and never in a backup.
- **Settings backup** in the same format as AskCtrl for Linux, the **app lock** with PIN and fingerprint, **Hide in screenshots** and **Hide in recent apps**, launcher shortcuts.
- English, Dutch, French and German.
