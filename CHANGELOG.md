# Changelog

## Unreleased

Changes since upstream `bf7cf3c4` (v10.00-prealpha).

### Added
- **Continue an unfinished game** from the main menu, also after closing the app or restarting the phone. The cards, the log and the play time are the same as before. There is one saved game. Starting a new one asks first, and a finished game is removed. Games joined over the network aren't saved.
- **Card glossary** in the main menu: all cards with their images, one tab per expansion. A click on a card shows its details. Cards without an image appear as tiles. In other languages than English, the name is below the image.
- **Sound effects** for selecting and playing cards, Treasures, gained and trashed cards, shuffling, attacks on you, the start of your turn, and winning or losing. They have their own volume. Other players' turns are silent, except for attacks on you. Card, coin and sword sounds by [Kenney](https://www.kenney.nl) (CC0).
- **Serbian** (Latin script). Card names and terms are the ones from the official Serbian edition where it has them.
- **Card images can be built into the app.** Set `cardImages.dir=<folder>` in `local.properties` and the build packs the `.jpg` files from that folder into the APK. Long-press a card to see its image. No images are included in this repository.
- `dev.ps1`: Windows helper to build, run, take screenshots, read logs and simulate AI games from the command line.

### New look
- **Dark tabletop theme** with gold accents. The light themes have matching colours.
- **Game board:** cards are tiles with a coloured stripe for their type. The players are at the top, your hand and the buttons at the bottom, and the board in between scrolls.
- **Your hand and the cards in play** are single rows of square tiles. Identical cards overlap when there are too many.
- **Cards you can pick** have a bright edge, and all others are dimmed.
- **Symbols for cards, actions and buys**, next to the existing coin. Cards in your hand and in play show what they give instead of what they cost. A symbol without a number means 1.
- **Three card styles:** Condensed (small square tiles, 5 per row, with symbols), Images (the same size, with the card's picture instead of symbols) and Tiles with rules text. These replace the four old styles, and Settings shows what they look like. Images is only available if the app was built with card images, and cards without an image look like in Condensed.
- **One top bar** shows the actions, buys and coins that are left.
- **The buttons say what they do** ("Play Treasures", "Skip"), so the usual steps of a turn don't need an instruction. Special choices are still explained.
- **The game log** opens with a button in the top bar and no longer takes up space on the board.
- **Gained cards** stay next to each player's name until their next turn.
- **Discarded cards** are shown for a few seconds, with one row per player. Not at the end of a turn, when everyone discards their hand.
- **Card details** fill the screen: the card in the middle, the game darkened behind it. A tap anywhere closes them. Holding a card for a quarter of a second is enough to open them.
- **Sentry** shows both cards at once. Drag them to change their order, to discard or to trash them.
- **Starting a game** has two steps: first the game type, then the players. A preset shows its cards as tiles, and a click on a card shows its details.
- **Settings** are grouped in seven sections, with clearer names and explanations. A change of the theme or the language is visible at once, also on the Settings screen.
- **Main menu and score screen** are redesigned. The score screen lists the best player first.
- **Putting cards in order:** larger cards and clearer instructions.
- **Tablets** show more cards per row, also after rotating, and have the buttons next to the hand.
- **In-game help** matches the new layout in all languages.

### Changed
- The theme, the card style, the language and the counters can be changed during a game. They apply right away.
- The arrow at the top left of the game is gone. Leave a game with Back (twice) or with Quit in the menu.
- **Removed settings:** App bar (without it, the menu was missing in the game), Exit with back button (always on), Game log (it only hid the button) and Download images (the address of the images doesn't exist any more). Images in your own folder still work.
- The language list shows every language in its own words.
- Card details show image and text by default. Cards without an image show text only.
- Card details scroll when they don't fit on the screen.
- **The Patrick AI is much stronger.** He counted every treasure twice and bought Victory cards far too early.

### Fixed: app
- The arrow in Settings, About and Statistics led to the main menu and ended the game. Now it leads back to the game.
- The game comes back if Android has closed the app in the background.
- Game was lost about a minute after switching to another app ([#651]).
- Game was lost when a tablet was rotated ([#694]).
- "Connection failed!" when a game started before its server was ready ([#250]).
- Crash at game start when external storage is unavailable ([#695]).
- Tapping the app's icon could open a second menu on top of a running game.
- After changing the language, empty player slots turned into AI players.
- Changing the language opened the list of old versions.
- The victory point counter showed 0 for everyone when it was turned on during a game.
- The text of the Bad Omens card was never shown.
- Names with letters such as "Č" or "É" were sorted after "Z".

### Fixed: crashes and freezes
- **Changing the card style or the theme before the first choice of a game** ended in an endless "Loading your game…". The same happened when such a game was continued.
- **Leaving a game** in the buy phase: the game kept playing in the background and could crash the app.
- **Militia and similar attacks:** after an invalid choice, cards that should have been kept were discarded.
- **Mine:** declining to trash a Treasure ([#619], [#638]).
- **Loan / Venture / Vassal:** discarding a card with a reaction, such as Faithful Hound ([#581]).
- **Possession:** an AI controlling another player could play the same card forever and duplicate it.
- **Patrick AI:** crash or endless game once a supply pile was empty ([#642]), and a crash with Prince in hand.
- **Discard attacks:** AI crash when choosing which cards to keep ([#618], [#639]).
- **Banish, Changeling, Locusts, Young Witch:** crashes in rare situations.
- AI players could repeat an invalid action forever.

### Fixed: rules
- **Boons and Hexes** (e.g. Sacred Grove) affected the player whose turn it was instead of the player who received them ([#679]).
- **Haunted Castle:** your choice of cards to put back was ignored.
- **Trader:** the gained card vanished if the Silver pile was empty.
- **Talisman:** a buyer could gain a card from an empty pile.
- **Way of the Frog:** an exchanged Traveller was duplicated.
- **Plan, Ferry, Training, Lost Arts, Pathfinding, Teacher:** tokens can only be placed on Supply piles.
- Cards could end up in two places at once or disappear when an AI chose them.
- AI players made illegal choices for about a dozen cards, including Ambassador, Vault, Ghost Ship, Treasurer and Haggler.

### Testing
1,890 AI-only games and 960 games with a simulated human, across all expansions, ran without a crash. Before these changes, about 1 in 20 AI-only games crashed or froze.

Also, 2,698 simulated games were stopped at a random point and continued in a new process. All of them were exactly the same as before.

[#250]: https://github.com/mehtank/androminion/issues/250
[#581]: https://github.com/mehtank/androminion/issues/581
[#618]: https://github.com/mehtank/androminion/issues/618
[#619]: https://github.com/mehtank/androminion/issues/619
[#638]: https://github.com/mehtank/androminion/issues/638
[#639]: https://github.com/mehtank/androminion/issues/639
[#642]: https://github.com/mehtank/androminion/issues/642
[#651]: https://github.com/mehtank/androminion/issues/651
[#679]: https://github.com/mehtank/androminion/issues/679
[#694]: https://github.com/mehtank/androminion/issues/694
[#695]: https://github.com/mehtank/androminion/issues/695
