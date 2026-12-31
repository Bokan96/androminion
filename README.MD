# Cherry Realms: Unofficial Dominion for Android

Based on [Androminion](https://github.com/mehtank/androminion) by Ankur Mehta and the contributors.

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

The app talks to its own game engine over a connection on the device itself, and Android needs the network permission
even for that. A game against computer players, or with several people on one phone, sends nothing to anyone.

Data leaves the phone only for these:

* **Online games:** your name and what happens in the game go to the other players' phones, directly on the same Wi-Fi,
  or else through the relay in `relay/`. The relay only passes it on and doesn't keep it.
* **Updates:** once a day, and when you ask for it in About, the app asks the relay for the newest version. It sends
  nothing about you or your games.
* **Error reports:** after a crash, the app offers to share a report. It is sent only if you share it, and to whom you
  choose.

An app built without `relay.url` in `local.properties` has no relay: no updates, and online games only on the same Wi-Fi.
