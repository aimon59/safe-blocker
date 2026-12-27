<div align="center">

<img src="src/assets/icon.png" width="128" alt="Safe Blocker icon" />

# Safe Blocker

**A free content blocker for Android with accountability controls.**

**Developed by Md Shajedul Islam Aimon**

**[⬇️ Download the latest APK](https://github.com/aimon59/safe-blocker/releases/latest)**

</div>

---

## 🛡️ Overview

Safe Blocker helps you stay away from adult content and distractions. It blocks sites, searches and apps, shows a motivational pause when an adult search is typed, and lets someone you trust hold the PIN that protects your settings.

## 🆕 What's new

- **Wider adult-word detection**, including some Bangla and Banglish words
- **New motivational messages** alongside the Quran verses on the 10-second pause screen
- **Updates from this repository**: tap Check for updates inside the app
- **Signed releases**, so new versions install over the old one without losing data
- **Updated About section**

## ✨ Features

| | Feature | What it does |
|---|---|---|
| 🚫 | Website blocking | Block any domain and its sub-domains |
| ✅ | Whitelist | Always allow chosen sites |
| 🔤 | Keyword blocking | Close searches containing your blocked words |
| 🕌 | Motivational pause | Adult search → 10-second screen with a verse or motivational line |
| 📱 | App blocking | Block whole apps |
| 🎬 | Short videos | Block YouTube Shorts, Reels and Spotlight |
| ⏰ | Schedules | Lock apps during study or sleep time |
| 🌐 | Family DNS | Cloudflare 1.1.1.3 filters adult sites and malware |
| 🤝 | Partner PIN | Needed to loosen any protection |
| 🧷 | Uninstall protection | PIN required before the app can be removed |
| 🚨 | Partner alerts | Your partner is notified through the free ntfy app |

## 📸 Screenshots

| Home | Sites | Apps | Schedule | Settings |
|:---:|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" width="150"/> | <img src="docs/screenshots/sites.png" width="150"/> | <img src="docs/screenshots/apps.png" width="150"/> | <img src="docs/screenshots/schedule.png" width="150"/> | <img src="docs/screenshots/settings.png" width="150"/> |

## ⬇️ How to download and install

Requires Android 7.0 or newer.

1. Open the **[latest release](https://github.com/aimon59/safe-blocker/releases/latest)**.
2. Under **Assets**, tap `SafeBlocker-x.x.x.apk`.
3. Open the downloaded file and allow **Install unknown apps** if asked.
4. Tap **Install**.

**Share with others:** send them this link. No GitHub account is needed.

`https://github.com/aimon59/safe-blocker/releases/latest`

> **Play Protect:** it may warn about or block this app because it is installed outside the Play Store and asks for powerful permissions. Only install it if you trust this source. If you turn scanning off to install, turn it back on immediately.

## ⚙️ First-time setup

1. **Set the partner PIN.** Ideally a trusted person chooses and keeps it.
2. **Turn on the DNS filter** and accept the VPN request.
3. **Turn on the Security overlay** (Accessibility). On Android 13+, first open **App info → ⋮ → Allow restricted settings**.
4. **Turn on Uninstall protection** and tap **Activate**.
5. Optional: enable **Always-on VPN**, but leave **Block connections without VPN** off.

## 🔄 Updating

Go to **Settings → About → Check for updates → Update now**. Your rules and settings are kept.

## 🔐 Privacy and limits

- Rules stay on your phone. The PIN is stored only as a hash.
- DNS lookups go to Cloudflare Family. Partner alerts go through ntfy.sh.
- No blocker is unbreakable: safe mode, factory reset or ADB can bypass it.
- Google sign-in sync is **not set up** for this build.
- Android only.

## 🛠️ For developers

Built with [Flet](https://flet.dev) (Python) and Kotlin Android services.

Every push to `main` runs **GitHub Actions**, which builds a signed APK and publishes it under Releases. To do this in your own copy:

1. Delete `release.jks`.
2. Add an Actions secret called `KEY_PASSWORD` (16+ random characters).
3. Run the **Build APK** workflow.

Run tests:

```bash
pip install "flet==1.0.5" "segno==1.6.6" "cryptography==48.0.0" -e extensions/flet_safeblocker_native
PYTHONPATH=src python -m unittest discover -s tests
```

## 👨‍💻 Credits

**Developed by Md Shajedul Islam Aimon**

Based on [GuardPulse](https://github.com/3th4n-J/GuardPulse), Copyright (C) 2026 Ethan Johnston.
