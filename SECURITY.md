# Security policy

Thank you for helping keep AskCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/AskCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of AskCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

AskCtrl has no server of its own: it talks only to the providers you set up, and everything else stays on your phone. So these count:

- Any way for AskCtrl to send your chats, attachments or API keys anywhere other than the provider of the chat's model, or a key to a provider it doesn't belong to
- An API key ending up in a log, a backup, a crash report, the clipboard or anywhere outside its encrypted file
- A server's answer (or a redirect) that makes AskCtrl contact another host, run code, open a file or crash in a way that could be abused
- Ways to read the chats, projects, attachments or keys without the phone's secure hardware, or around the app lock
- Protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to read AskCtrl's data or make AskCtrl do something you didn't ask for (for example through Share or its shortcuts)
- Weaknesses in the app lock PIN

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
14:95:B9:7C:CB:51:B0:71:BA:13:C5:9E:69:50:99:E7:9C:85:EC:7B:08:CA:02:B9:D2:FD:C3:AA:8C:86:90:10
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
