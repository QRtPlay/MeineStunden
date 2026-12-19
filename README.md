# MeineStunden
Private working-hours tracker for employees in Germany (Android). Offline, no ads, no account.

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-blue.svg)](https://developer.android.com/about/versions/12)
[![Made with AI](https://img.shields.io/badge/Made%20with-AI-orange.svg)](https://github.com)

> **AI disclosure**: This app was made with AI under human supervision and testing. It may contain mistakes.

> **Disclaimer**: Estimates only. Wage tax, social contributions and net pay shown in the app are ESTIMATES, not an official payslip and not tax or legal advice. The calculations have not been checked by a tax advisor. Always compare with your real payslip.
> 
> *Provisional 2027 values*: 2027 health and care contribution ceilings (6.375 € vs 6.075 € current law), 2027 care childless surcharge (0.6 points, 0.9 planned), and 2027 Midijob factor F (0,6619).

---

## Features
- Several employers
- Job types: full-time, part-time, Mini job, student job
- Daily hours via calendar
- Planned shifts
- Carry-over of over- and underpaid hours
- Estimate and payslip entry
- PDF summaries
- Backup and restore to a folder you choose
- German and English

---

## Screenshots
![Home Screen](docs/screenshots/home.png)
![Month Screen](docs/screenshots/month.png)

---

## Download and Install
Open the [Releases page](https://github.com/meinestunden/MeineStunden/releases/latest), download the latest `.apk` file, open it on your phone and allow the installation when Android asks. Android may show a Play Protect warning because the app is not from the Play Store. Requires Android 12 or newer. Updates install over the old version. Verify the download with `shasum -a 256 <file>` against the checksum on the release page.

---

## How It Works
- **Hours & Carry-Over**: Log daily shifts; unpaid or extra hours automatically roll over to the next month.
- **Estimate vs Payslip**: Automatic calculation or manual payslip override.
- **Mini Job**: Only 3.6% pension share, with opt-out possible.
- **Student Job**: Pension only within 20 hours/week limit.
- **Part-Time / Full-Time**: Wage tax and all social contributions.
- **Church Tax**: Calculated based on home state.
- **Midijob Range**: Reduced contribution base between the Mini job limit and 2.000 €.

---

## Privacy
See [PRIVACY.md](PRIVACY.md).

---

## Known Limitations
- Estimates are approximate.
- Contains provisional 2027 values.
- No cloud backup yet (local storage and folder backups only).
- Tested on an emulator and one phone.
- Android only.

---

## Build From Source
- JDK 17, current Android Studio.
- `./gradlew assembleDebug`
- `./gradlew testDebugUnitTest`
- Release signing requires the owner's keystore, which is not in the repository.

---

## License
[MIT License](LICENSE).

---

## Kurzbeschreibung (Deutsch)
**MeineStunden** ist ein privater Arbeitsstunden- und Gehalts-Tracker für Arbeitnehmer in Deutschland (Android). Offline, werbefrei, ohne Account.
- **Mit KI unter menschlicher Aufsicht erstellt.**
- **Schätzung statt Lohnabrechnung**: Alle Berechnungen sind unverbindliche Schätzungen und keine offizielle Lohnabrechnung.
- **Installation**: Über die [Releases-Seite](https://github.com/meinestunden/MeineStunden/releases/latest) herunterladen und installieren (Android 12+).
