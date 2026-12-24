# Androminon: Unofficial Dominion for Android

[All releases](https://github.com/mehtank/androminion/releases)

This is neither supported nor endorsed by Rio Grande Games.

### How to compile

You need JDK 17 and the Android SDK. On Windows, `dev.ps1` in this folder builds the app, starts an emulator,
installs the app and plays AI-only games on the PC:

    .\dev.ps1 build
    .\dev.ps1 run

Card images are not part of this repository, because they are copyrighted. There are three ways to add them:

- In the app: Settings, Appearance, Import card pictures, and choose a zip file with the images.
- Copy them to `Android/data/com.mehtank.androminion/files/cards` on the device, e.g. from a PC, and open the app's
  main menu.
- Build them into the app: set `cardImages.dir` in `local.properties` to a folder with the images.

The [card importer](https://github.com/VE7OGQ/androminion-card-importer) makes the pictures: it leads you through
saving the wiki's pages in your browser, makes the zip and can copy the pictures to the phone.

The first two need `.webp` or `.jpg` files with the card's English name in small letters, without spaces and
punctuation, such as `abandonedmine.webp` or `kingscourt.webp`. They stay when the app is updated, and come before the
ones built into the app. Uninstalling the app deletes them.

### On network permissions

The app talks to its own game engine over a connection on the device itself. No data leaves the phone. Android
still needs the network permission for that.
