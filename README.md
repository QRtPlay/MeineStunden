# MeineStunden
Private working-hours tracker for employees in Germany (Android). Offline, no ads, no account.

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-blue.svg)](https://developer.android.com/about/versions/12)
[![Made with AI](https://img.shields.io/badge/Made%20with-AI-orange.svg)](https://github.com)

> **AI disclosure**: Made with AI under human supervision.

> **Disclaimer**: Estimates only. Wage tax, social contributions and net pay shown in the app are ESTIMATES, not an official payslip and not tax or legal advice. The calculations have not been checked by a tax advisor. Always compare with your real payslip.
> 
> *Provisional 2027 values*: 2027 health and care contribution ceilings (6.375 € vs 6.075 € current law), 2027 care childless surcharge (0.6 points, 0.9 planned), and 2027 Midijob factor F (0,6619).

---

## Features
- Multiple employers and job types (full-time, part-time, Mini job, student job)
- Daily hours entry via calendar with worked, planned, sick, vacation, and public holiday days
- Custom shift templates for rapid logging
- Carry-over of over- and underpaid hours between months
- Estimate calculation and manual payslip entry with dynamic deductions and live net
- Professional PDF summaries (Timesheet and Payslip) in German and English
- Backup and restore to a folder of your choice
- German and English localization with automatic phone language selection

---

## Screenshots
| | | |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01_home.png" width="200"><br>Home screen with employers | <img src="docs/screenshots/02_month.png" width="200"><br>Month calendar view | <img src="docs/screenshots/03_add_hours.png" width="200"><br>Add hours dialog |
| <img src="docs/screenshots/04_time_wheel.png" width="200"><br>Time wheel picker | <img src="docs/screenshots/05_payslip_entry.png" width="200"><br>Payslip entry dialog | <img src="docs/screenshots/06_custom_shifts.png" width="200"><br>Custom shifts screen |
| <img src="docs/screenshots/07_settings.png" width="200"><br>Settings screen | <img src="docs/screenshots/08_payslip_pdf.png" width="200"><br>Estimated payslip PDF | <img src="docs/screenshots/09_timesheet_pdf.png" width="200"><br>Timesheet PDF |
| <img src="docs/screenshots/10_month_de.png" width="200"><br>German locale view | | |

---

## Download and Install
Open the [Releases page](https://github.com/QRtPlay/MeineStunden/releases), download the latest `.apk` file, open it on your phone and allow the installation when Android asks. Android may show a Play Protect warning because the app is not from the Play Store. Requires Android 12 or newer. Updates install over the old version. Verify the download with `shasum -a 256 <file>` against the checksum on the release page.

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
- **Installation**: Über die [Releases-Seite](https://github.com/QRtPlay/MeineStunden/releases/latest) herunterladen und installieren (Android 12+).
