# Changelog

All notable changes to Warden are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/). Each release's notes on GitHub are taken from its section below.

## [Unreleased]

## [1.5.0] - 2026-12-26

### Added

- Choose how long settings stay off after you leave a watched app: 5, 15 or 30 seconds, or 1 or 2 minutes. It's "Turn back on after", under What to switch off, and stays at 15 seconds unless you change it. Turning the screen off, pausing or opening Warden still restores right away.
- Restore now, a button on the status notification while it counts down after you leave a watched app.

### Changed

- Menus are lighter than the cards they open over and have rounder corners, so they stand out in dark mode.

## [1.4.0] - 2026-12-14

### Added

- Check for updates, at the end of Help. It shows your Warden version and opens the newest release on GitHub. Warden still has no internet access, so it never checks by itself.

## [1.3.0] - 2026-12-13

### Added

- Report a problem, at the end of Help and in a self-test that found a problem. It opens a GitHub bug report with your Warden version, phone, Android version and setup already filled in. It never includes your apps or activity, and you see everything before sending.

### Changed

- Dialogs open and close smoothly on slower phones. They now draw inside Warden's own window, which cut dropped frames from about 1 in 7 to about 1 in 30 on a low-end phone.
- Recent activity now says when your settings came back: "Switched off, then put back: ...". A session Warden finished after being stopped is marked "Put back after Warden restarted".
- Tapping a watched app opens a menu with Add home screen shortcut and Remove, instead of removing it straight away.
- After adding a shortcut, the message has an App info button, so the one-time force stop is one tap away.
- The self-test result starts with a verdict, "Works on this phone." or "Something didn't work.", so "Already off" no longer reads like a failure.
- Once setup is done, the Setup card moves to the bottom of the screen, and Help puts "Not working?" near the top.
- "Pauses: All accessibility services" now reads "Switches off: All accessibility services", so it isn't confused with pausing Warden.
- Clearer setup and help text: where to get adb and where to type the command, where Shizuku's pairing code goes, that you can turn debugging off again after the grant, that hiding the notification is not Stop monitor, and that the one-time force stop is for the complaining app, not Warden. What to switch off now says "Currently on" or "Currently off", and the self-test explains what it does in plain words.

## [1.2.0] - 2026-11-28

### Added

- A short message when your settings come back 15 seconds after you leave a watched app: "Warden restored your settings after you left ...". Going back to the app after that may need its shortcut. Turning the screen off, pausing or opening Warden still restores without one.
- While you're away from a watched app, the status notification counts down to the restore.

### Changed

- Apps to watch now adds a home screen shortcut instead of a widget: Add home screen shortcut. It protects the launch the same way, and unlike a widget it can go in a folder, so you can keep all your protected apps together. Launchers that can't add shortcuts still get a widget, and widgets you already have keep working.

### Fixed

- Opening Warden straight from a watched app no longer shows "Already off" under settings it has just put back on. What to switch off now updates whenever Warden switches settings off or back.

## [1.1.0] - 2026-11-19

### Changed

- Settings now come back 15 seconds after you leave a watched app instead of at once. A quick trip to the camera, a browser tab, a payment app or Recents and back no longer gives the app a moment with them on. Turning the screen off, pausing or opening Warden still restores right away.

### Fixed

- Screens a watched app opens from an app with no home screen icon now count as part of that app: the phone number picker, Google sign-in and SMS code prompts (drawn by Google Play services), the file and photo pickers, the passkey sheet. Before, settings came back on underneath them and the app caught them on when you returned.

## [1.0.1] - 2026-11-10

### Changed

- Help and the Apps to watch hint now say to come back to a widget-protected app through its widget, not Recents. Leaving restores your settings, and an app that checks again when you return would catch them on; the widget switches them off before bringing the app back.
- After adding a widget, the confirmation and Help now say to force stop the app once if it's open, then open it from the widget. An app opened from its own icon may already have caught the settings on.

## [1.0.0] - 2026-11-07

First public release.

### Added

- Switches off USB and wireless debugging, Developer options and accessibility services while a watched app is in front, and restores the exact previous state when it leaves or the screen turns off.
- A permission prompt or share sheet that a watched app opens counts as part of that app, so settings don't come back on underneath it.
- Protected launch widget, for apps that check the instant they open and refuse to run even though Warden is watching them. The widget switches the settings off first, then opens the app. Leaving the app restores everything as usual. If Warden can't protect the launch, the widget says why and opens the app normally.
- Add home screen widget, under Apps to watch: places a Protected launch widget already set to the app, through your launcher's own dialog. Launchers that can't do this get the manual steps.
- Accessibility: all enabled services by default, or only the ones you pick.
- Crash-safe restore: the previous state is saved before anything is switched off and restored after a crash, force stop, reboot or update.
- On-device self-test that checks your phone accepts each change.
- Pause for 15 minutes, an hour, or until the screen turns off, and a Quick Settings tile. The notification pauses for an hour in one tap.
- No-computer setup on Android 11+: grant the one-time permission through Shizuku instead of adb.
- Recent activity log with Undo for clearing it, and Undo when removing a watched app.
- Guided setup with phone-specific steps for Samsung, Xiaomi / Redmi / Poco, Oppo / Realme / OnePlus and Vivo / iQOO. Every unfinished step is one tap from its fix, and the self-test is suggested once setup is done.
- In-app Help with a copyable adb command.
- Works with large text sizes, TalkBack, tablets and foldables, and follows the system "remove animations" setting live.
- Light and dark themes that follow the system setting. Dark is true black for OLED screens.
- Failure alerts when a setting could not be switched off or put back.
- Hide button on the status notification: turn off its Monitor category and Warden keeps running, with failure alerts still on.
- Recovers from a damaged settings or activity file instead of failing on every launch, and alerts you if a pending restore may have been lost.
- Light on battery: Warden only checks which app is in front while the screen is on and something is being watched.
