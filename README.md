<p align="center">
  <img src="docs/images/banner.png" alt="GradeScoop" width="100%" />
</p>

<h1 align="center">GradeScoop</h1>

<p align="center">
  <strong>Your grades. On your phone. Offline.</strong>
</p>

<p align="center">
  <a href="https://github.com/uniphora/gradescoop"><img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Platform" /></a>
  <a href="app/src/main/res"><img src="https://img.shields.io/badge/Languages-EN%20%7C%20zh--HK%20%7C%20KO%20%7C%20JA-informational" alt="Languages" /></a>
  <a href="https://github.com/uniphora/gradescoop/releases"><img src="https://img.shields.io/github/v/release/uniphora/gradescoop?include_prereleases&label=Release" alt="Release" /></a>
  <a href="https://github.com/uniphora/gradescoop/releases"><img src="https://img.shields.io/github/downloads/uniphora/gradescoop/total?label=Downloads" alt="Downloads" /></a>
</p>

<!-- Keep each badge link on one line: GitHub otherwise treats the image as a bare asset and opens the PNG. -->
<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.uniphora.gradescoop%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Funiphora%2Fgradescoop%22%2C%22author%22%3A%22uniphora%22%2C%22name%22%3A%22GradeScoop%22%7D"><img src="docs/images/badge_obtainium.png" alt="Get it on Obtainium" height="40" /></a>&nbsp;&nbsp;<a href="https://github.com/uniphora/gradescoop/releases"><img src="docs/images/badge_github.png" alt="Get it on GitHub" height="40" /></a>
</p>

GradeScoop is an Android GPA companion from [Project Uniphora](https://www.uniphora.com/). Track courses and assessments, see where you stand, and plan what you still need — without sending your academic life to the cloud.

<p align="center">
  <img src="docs/images/screenshots.png" alt="GradeScoop screenshots" width="100%" />
</p>

## Why GradeScoop

- **Built for university GPA** — CGPA, SGPA, year GPA, credits, and honours-style targets
- **Nested assessments** — exams, quizzes, projects, and sub-parts with relative weighting
- **What-If mode** — try scores before you commit them
- **Stay oriented** — Gray’s tips, home-screen widgets, and optional grade reminders
- **Private by design** — data stays on your device; no account required for core tracking
- **Languages** — English, 中文（香港）, 한국어, 日本語, **Adaptive language when supported**

## Get the app

### Obtainium (recommended)

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.uniphora.gradescoop%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Funiphora%2Fgradescoop%22%2C%22author%22%3A%22uniphora%22%2C%22name%22%3A%22GradeScoop%22%7D"><img src="docs/images/badge_obtainium.png" alt="Get it on Obtainium" height="40" /></a>&nbsp;&nbsp;<a href="https://github.com/uniphora/gradescoop/releases"><img src="docs/images/badge_github.png" alt="Get it on GitHub" height="40" /></a>
</p>

Tap the Obtainium badge on your phone with [Obtainium](https://github.com/ImranR98/Obtainium) installed — it tracks [GitHub Releases](https://github.com/uniphora/gradescoop/releases) and keeps GradeScoop up to date for you. Prefer a direct download? Use the GitHub badge (or the steps below).

### Manual APK

1. Download the latest APK from [Releases](https://github.com/uniphora/gradescoop/releases).
2. Allow install from that source (Files / browser / ADB).
3. Open the APK and install.

```bash
adb install -r path/to/GradeScoop.apk
```

## Quick start

1. **Welcome** — set your name and programme.
2. **University & year** — choose campus (or Other), year of study, and current semester.
3. **Credits & scale** — total credits to graduate, default course credits, 4.3 or 4.0 scale, target CGPA.
4. **Courses** — add this semester’s modules (you can refine later).
5. **Dashboard** — your CGPA hero, Gray’s tips, upcoming work, and semester list.

Skip steps you do not need; you can change almost everything later in **Settings**.

## Using GradeScoop

### Dashboard

- See **CGPA**, credit progress, and current-semester context.
- Open a semester to browse courses, or jump into a course for detail.
- Gray rotates short, data-aware encouragement (tap Gray to advance the line).

### Courses & assessments

- Set **target letter**, category, and whether the course counts toward GPA.
- Add assessments with weight and full mark; nest sub-assessments when a component has parts.
- Sub-assessment weights are **shares of the parent** (siblings should total 100%). Use **Split even** when you want equal shares.
- Log scores as you get them; projected letters and “what I need” tips update from your structure.

### What-If

- Switch to What-If to try scores without overwriting real logs.
- Apply to real when you are ready, or reset the session.

### Projector

- Explore projected CGPA and reverse planning (“what average do I need on remaining credits?”).
- Share a clean summary image when you want to post progress.

### Widgets & reminders

- Add the **CGPA** or **Semester** widget from your launcher.
- Optional reminders nudge you to log a grade after a scheduled assessment.

### Backup & language

- **Settings → Backup** — export / import JSON, export CSV.
- **Settings → Appearance** — app language (English, 中文（香港）, 한국어, 日本語, or Adaptive language when supported), colors, and hero looks.

## Privacy

GradeScoop keeps grades **on device**. All data entered in the app is stored locally only. Core tracking does not require an account or network. OCR is optional: on first use it downloads a ~4MB English language model from [tesseract-ocr/tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) on GitHub; recognition itself runs on device.

## Branding

**GradeScoop**, **Gray / 靚龜**, and **Uniphora** branding are reserved — see [`NOTICE`](NOTICE). Forks should use a clearly different name and identity.

## Support

- Website: [Project Uniphora](https://www.uniphora.com/)
- Issues: use this repository’s Issues tab for bugs and feature requests

## Use of Generative AI

This project was created with the help of generative AI. AI assistants were used for drafting code, copy, and documentation; Project Uniphora reviewed and decided what shipped.

## Build from source

For developers who want to compile GradeScoop themselves.

### Requirements

- JDK 17+
- Android SDK (API levels as defined in the project)
- A local release keystore for signed builds (**not** included in this repository)

### Commands

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew test
```

Signed release builds need your own `keystore.properties` and keystore file on the machine. Those files are gitignored — never commit them.

## License

See [`LICENSE.md`](LICENSE.md).
