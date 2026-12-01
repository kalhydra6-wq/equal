# Privacy policy

Last updated: 30 November 2026

Equal is an offline Android app. It collects no personal data and sends nothing anywhere.

- **No internet.** The app does not request the internet permission, so it cannot send or receive data over
  a network. (On the `amla-full-port` branch the optional live spectrum asks for RECORD_AUDIO and MODIFY_AUDIO_SETTINGS; Visualizer returns only low-quality FFT data for display, and nothing is recorded or stored.)
- **No analytics, ads, accounts or network crash reporting.** None of these are built in. If the app exits unexpectedly, it may write a short crash report (time, app/Android version, the page shown, the exception and a few navigation breadcrumbs) to its private storage. It is only shown under ABOUT, PRIVACY & LICENCES so you can copy or delete it; Equal never sends it anywhere.
- **Your profiles stay on your phone.** EQ profiles and settings are stored in the app's private storage.
  App data is excluded from Android cloud backup and device-to-device transfer. Equal also makes local
  copies of library files under `Android/data/<package>/files/backup/` in its app-specific external files
  directory (including a pre-v1 copy and optional review dumps). These are not cloud backups or a substitute
  for exporting profiles; they remain readable through a connected computer while the app is installed.
  Existing copies are not deleted by this policy. Uninstalling the app normally deletes app-specific data,
  including those local copies.
- **Optional phone EQ (only on the `amla-full-port` branch).** A separate, opt-in screen can attach to Android's global audio effects (equalizer, bass boost, virtualizer, loudness, reverb) to change the sound of the phone itself. It uses no microphone or audio recording, stores no audio, and never sends anything; switching it off releases the effects. This is in addition to, and independent of, Equal's USB DAC write path.
- **Gear Locker and sound log (only on the `amla-full-port` branch).** Gear items, optional photos and a small log of EQ changes are kept in the app's private storage and can be deleted in the app. No audio or song titles are stored.
- **Local player (only on the `amla-full-port` branch).** The optional player opens an audio file you pick and plays it on the phone through an on-device EQ/limiter. It does not upload the file, does not read your music library without your pick, and keeps no copies.
- **Diagnostics and capture (only on the `amla-full-port` branch).** The optional diagnostics screen can play a test tone or pink noise and, with your one-time MediaProjection consent, analyse playback in memory into seven band levels. No audio is recorded to a file, no app names are stored, and the foreground notification says so.
- **USB.** The app talks only to the supported USB DAC you plug in, and only after you allow access in
  Android's USB permission dialog. It reads the DAC's EQ settings and writes new ones when you ask it to.
- **DAC factory reset.** Before a factory reset, Equal saves a copy of the DAC's USER slots, their names and its
  settings as a text file in the app's private storage, so it can write them back afterwards. Uninstalling the app
  deletes it.
- **Clipboard.** When you open the new-profile sheet, the app reads the clipboard on the phone to offer pasting an
  EQ profile, and reads it again if you plug in a different DAC while the sheet is open. Nothing leaves the phone.
- **Sharing.** If you use SHARE on a profile, Android's share sheet sends the profile text to the app you pick.
- **Files.** SAVE .TXT writes a profile to the file and place you pick in Android's file dialog, and BACKUP writes
  all your profiles to one file at the place you pick there. When you open or share a .txt file with Equal, it
  reads only that file, shows you what it found and imports it after you confirm; OPEN FILE in the new-profile sheet
  reads the file you pick, and RESTORE FROM BACKUP, under it, reads only the backup file you pick. The app has no
  storage permission.
- **Permissions.** Vibration, for haptic feedback. Access to the DAC is granted in Android's USB dialog (see USB
  above). Nothing else.
- **Device reports.** When Equal does not support a DAC you plug in, it can help you report it through the Add a DAC
  page at contoureq.app/add. On a phone, tapping SEND REPORT opens that page in your browser with the report inside the
  link and no personal contact details; nothing leaves the phone until you press Send report on the web page. The app
  itself still has no internet access: your browser sends the report. On a computer, pressing Check DAC reads hardware
  details through the browser; if you choose to run the optional safe write test, the page backs up your current EQ
  first, temporarily writes a small cut to a single band and checks read-back, then restores your original EQ. When
  sent, the website posts a public GitHub issue in the public repository `kalhydra6-wq/equal` with the DAC's name,
  maker, USB ID, USB and HID descriptors, chip family, currently read EQ bands and preamp, optional write-test result,
  your phone model and Android version (or browser details), the Equal version and the optional public name you typed;
  there is no serial number and no profile library in it. If you also optionally enter contact details (email address or
  Discord handle) to hear about support progress or test builds, that contact is never included in the public issue: it
  is stored separately in the private repository `Chronosauros/equal-dev` and deleted once the DAC is added or whenever
  you ask (email privacy@contoureq.app or open an issue in `kalhydra6-wq/equal`).
- **This website.** contoureq.app counts anonymous visits with Vercel Web Analytics, without cookies. According to
  Vercel, a visitor is identified only by a hash created from the request, which is discarded after 24 hours, and the
  counts are not tied to any individual or IP address.

Questions or requests to delete a private contact: email privacy@contoureq.app or open an issue at https://github.com/kalhydra6-wq/equal/issues.
