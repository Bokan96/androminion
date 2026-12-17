# Androminon: Unofficial Dominion for Android

[All releases](https://github.com/mehtank/androminion/releases)

This is neither supported nor endorsed by Rio Grande Games.

### How to compile

You need JDK 17 and the Android SDK. On Windows, `dev.ps1` in this folder builds the app, starts an emulator,
installs the app and plays AI-only games on the PC:

    .\dev.ps1 build
    .\dev.ps1 run

Card images are not part of this repository, because they are copyrighted. To build them into the app, set
`cardImages.dir` in `local.properties` to a folder with the images as `.jpg` files.

### On network permissions

The app talks to its own game engine over a connection on the device itself. No data leaves the phone. Android
still needs the network permission for that.
