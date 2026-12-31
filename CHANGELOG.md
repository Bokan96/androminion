# Changelog

## 13.2b (not released yet)

### Added
- **The nine new cards of the second edition of Hinterlands can be played:** Guard Dog, Nomads, Trail, Weaver, Berserker, Cauldron, Souk, Wheelwright and Witch's Hut, with texts in all nine languages. Computer players buy and use them. Settings > Editions has a choice for Hinterlands: the first edition, the second, or the cards of both, which is the default.
- **23 presets with these cards**, from the current Dominion Companion: newer versions of 22 presets, such as Bargains, Wine Country and Big Blue, and Runners, which is new. They are listed under Hinterlands 2E. Six more need cards that the app doesn't have.
- **Designer's changes**, a switch in Settings > Editions that is off at first: Cache, Duchess, Harvest, Ill-Gotten Gains, Mandarin, Margrave, Noble Brigand and Oracle with the rules that the game's designer suggested later. Games use the changed card, which has a * in its name, wherever the original would be, also in presets and rematches. In online games, the host's switch counts. The Glossary shows both versions (`Cards.getChangedCard()`).
- **How to Play** says what the coin and the number at the bottom of a pile are: the cost, and how many cards are left. The buying tip of the first game says it too, and points at both.
- **AI disclaimer:** a section about music and sound effects, which were all made by people.

### Changed
- **New art for 113 cards:** those of Cornucopia, Guilds, Hinterlands and Dark Ages. Until now, their pictures were enlarged from small ones. As always, the pictures are not in this repository.
- **Seven cards follow their newest texts.** Hermit becomes a Madman if you gained nothing in your Buy phase, instead of bought nothing in the turn. Hovel and Farmland work when you gain a card, not only when you buy it, and Farmland can't gain another Farmland. Haggler, Highway and Princess work for the rest of the turn, also when they leave play. Counterfeit doesn't play Durations. A game that was saved before goes on with the old rules (`Game.savedBefore132`).
- **The coins in the middle of the basic Treasures** have a rim of small dots, so that they look different from the cost (`CardValueView`).
- **Piles in the Images card style:** the cost and the number of cards are closer to the corners, so that more of the picture can be seen.
- **Credits:** Bojan Bozovic is listed below Ankur Mehta. The AI disclaimer refers to Credits instead of giving names.
- **The relay has a second address** with the app's name (`relay/cherry-realms.toml`), which this version uses for online games, updates and invitation links. The old one goes on for older versions, and both share the rooms and the releases, so links that were shared before stay valid.
- The app's old name is gone from the app's texts and from the documentation. The package name, the scheme of the invitation links, the network service and the relay's first address still have it: without them, the app couldn't be updated, and older versions couldn't join a game.

### Fixed
- **Glossary:** a tap on a tab far away could leave the basic cards on the screen while the tab was already the new one. A tapped tab now shows its cards at once.
- **Village Green** discarded in another player's turn, e.g. by an attack, was played by that player, who drew its card. Now its owner plays it.

## 13.1b (2026-12-31)

### Added
- **What the basic cards are worth** is in the middle of their piles in the Images card style: a coin with its number on the Treasures, and the shield with the points on the Victory cards and Curse (`CardValueView`). A row doesn't have it in games whose tokens come to the same place: Trade Route on the Victory cards, Aqueduct on the Treasures, Embargo and Tax on all of them. The switch "Icons on the basic cards" in Settings, Appearance turns it off.
- **AI disclaimer**, a new tab in About: which parts of the app were made by people and which with AI (`AiFragment`).

### Changed
- **Glossary in other languages than English:** the cards have their name, rules and types in that language, in the list and when you open one. Until now, that was only one of the choices for the card details, and the list had English cards with the translated name below. Making a card for the list takes about a third of the time that it took before (`TranslatedCard.getSmall()`).
- **New logo and icon:** the shield has two cherries with a gold edge instead of the D. The launcher icon is made from the same drawing (`logo_shield.xml`), on a dark background.
- **Credits** begin with Ankur Mehta. The copyright notice of the original app moved there from the About page.

### Fixed
- **Astrolabe** didn't say that it also gives a coin and a Buy at the start of your next turn. The rules text only had that for Actions (`Strings.getRules()`).

## 13.0b (2026-12-30)

### Changed
- **Volume sliders** for sounds and music move in steps of 5, also with a finger. A volume saved between two steps moves to the nearer one (`VolumePreference`).

### Fixed
- **A game ended with an error** when a card asked for a card, e.g. Investment, after the language had been changed in Settings without closing the app. The app kept the names of these cards in the first language. It now uses names that are the same in all languages (`Strings.SIMPLE_ACTIONS`, `ACTION_TEXTS`).
- **A question without a text** no longer ends the game. It shows a plain text instead.

## 12.9b (2026-12-30)

### Added
- **14 new sounds** for what was silent until now: you draw cards, discard them (not at the end of a turn), or set them aside, exile them or put them on a mat; you block an attack; you gain a Curse; you get Victory point tokens, Coffers or Villagers; you receive a Boon or a Hex; a supply pile runs out; the game is over; Undo; card details or a list of cards close; and somebody joins your online game. Together they have 43 KB. All are CC0: Kenney, tinysized, artisticdude, rubberduck, StarNinjas and HaelDB (OpenGameArt).

### Changed
- **Buttons in a game** all have the sound of the buttons in the menus. Until now, many of them were silent: Skip, End turn, the answers to questions, Accept, the entries of the ⋮ menu and its windows, the counters in the top bar, All cards, the tips of the first game, and Replay and Main Menu after a game. Skip, Cancel and others that go back or decline have the lower sound (`SoundEffects.click(View)`, `setGoesBack()`). Buttons with a sound of their own, such as Buy with its coins, keep only that one.
- **The phone's own click** no longer plays on top of the app's sound when you tap a card, a pile or a label on the table.
- **Answers with amounts**, e.g. those of Pawn, Steward, Nobles, Governor, Boons and Ways, show the icon that the cards have for cards, Actions, Buys and coins, with the number on it, instead of words. Victory point tokens have their green token. This works in all languages, and screen readers still read the words (`AmountSpan`). More than three short answers are in two columns.
- **Texts of answers:** Pawn's first one is "+1 Card" instead of "Draw a card". Those of Governor, Wild Hunt and Catacombs are clearer.
- **Music:** both pieces are another 20% quieter at every position of the volume slider (`Music.LOUDNESS`).

## 12.8b (2026-12-30)

### Changed
- **Music:** both pieces are about half as loud (by 10 dB) at every position of the volume slider, which stays where it was (`Music.LOUDNESS`). The full slider is now about as loud as half of it was.
- **Labels next to the players:** one that matches the label before it is counted, e.g. "Revealed hand ×2", instead of shown again. Until now, only cards were counted, and only within a turn. Now whole hands are, too, and the turns of the opponents that follow a player's turn count together, e.g. for two attacks in a row. A tap on a counted hand shows all of those hands (`CardAnimator.getSame()`).

### Fixed
- **The language:** Play Treasures, Buy and other texts on the table could be in the phone's language instead of the one chosen in Settings. Android can go back to the phone's language without telling the app. Now every screen opens in the chosen language and keeps it (`AppActivity`, `ThemeSetter.withLanguage()`), and the texts of that button come from the same place as those of the button next to it (`Strings`).

## 12.7b (2026-12-30)

### Changed
- **The ⋮ menu** opens below the top bar, with a gap to the right edge, instead of on top of the bar. So the bar and the camera stay clear, also in Statistics.
- **Opponents' cards** make the same quiet sound as your Treasures when they land on the table, also without animations or with very fast opponents (`SoundEffects.Sound.PLACE`).
- **Buying** has the sound of coins that Play Treasures had. The sound that buying had is gone.
- **Playing Treasures:** the button sounds like any other button, and then each Treasure lands with its quiet sound, as before. The same goes for a single Treasure.
- **The log and the ⋮ menu** have the sound of a button during a game as well, and the lower one when the log closes (`SoundEffects.menuOpened()`).
- **Music:** the main menu has the next piece after every game that you leave, not only after one that is over.
- **Copper, Silver, Gold and Platinum** have the same golden colour as all other Treasures, instead of the colour of their metal.

## 12.6b (2026-12-30)

### Changed
- **List of your cards:** when the cards join or split, their numbers count from the old to the new one while they move, instead of changing at once (`PileDialog.count()`).
- **Buying with a double tap:** the second tap has to come within 300 ms, as long as Android's own double tap, instead of 400 ms. Two single taps bought cards by accident.

### Fixed
- **Leaving the game by accident:** a swipe over the hand from the edge of the screen was Android's gesture for Back, and the second one within three seconds led to the main menu. Over the hand and its buttons, a swipe now only scrolls the cards. Back works everywhere else, as before.
- **Sounds lost their beginning** after a few seconds of silence, above all the one for your turn: phones switch their audio output off then, and it takes a moment to come back. While a screen of the app is open, a loop that can't be heard now keeps it on (`SoundEffects.stayAwake()`, `sfx_silence.wav`). Behind other apps it stops.
- **After an error**, the main menu offers the report at once. Until now, when Android opened the menu again by itself, it said nothing until a later start. The report now also covers what the app can't notice itself, e.g. that Android closed it because it needed too much memory (`ErrorReport.takeFromAndroid()`, Android 11 and later).
- **Memory:** the connection between the engine and the table kept everything it had sent until the end of the game, up to 50 MB in a long one. Now it's less than 1 MB (`Comms.SendingThread`).
- **An error while something is sent to the table** no longer closes the app: the table opens again where the game was.
- **The sound of opening cards** came late. It's now played before the card's image is loaded, and the recording begins without the 80 ms in which it slowly swelled.
- **The language:** when the phone switched to dark mode or another text size during a game, new texts such as the question before "Restart Game" were in the phone's language instead of the one chosen in Settings.

## 12.5b (2026-12-30)

### Changed
- **Peddler** shows during the Action phase what it will cost in the Buy phase, so its cost goes down with each Action you play (`GameStatus.buyCosts`). The rules are the same: until the Buy phase it costs 8, and that's what the table shows when a card asks what to trash or to gain, e.g. Remodel.

### Fixed
- **Treasures** such as Hoard, Collection, Royal Seal and Harem were grey like Silver, and Loan, Talisman or Venture brown like Copper, because the colour came from their worth. Now only Copper, Silver, Gold and Platinum have the colour of their metal, and all other Treasures are golden.

## 12.4b (2026-12-30)

Sounds are heard at once and there are more of them, a table on the whole screen, a clearer page for the players, and card images with translated texts.

### Added
- **Settings, Appearance, Card details, "Translated image":** in all languages but English, the card's image with its name, rules and types in the app's language (`TranslatedCard`). Only the English letters are erased, so the paper, the numbers for the cost and the symbols stay. The fonts are Cinzel for names and types and Tinos for the rules, both under the SIL Open Font License, reduced to Latin and Cyrillic letters (36 KB each).
- **A card to try the card details with**, at the right of that setting and in the chosen style: "Tap to preview". The preview has a button for another random card, which slides in (`CardDetailsPreference`, `CardPreview.setNext()`).
- **Players can be reordered:** drag one by the grip, or hold and drag (`DragList`). They sit at the table in this order; who begins is still random (`Game.SEAT_ORDER_ARG`).
- **Custom games:** the cards show the symbol of their expansion at the lower right.
- **More sounds:** a turned page when card details or a list of cards open ("book page" by tinysized, CC0, OpenGameArt), a lower tone for deselecting and for going back in the menus, and a very quiet tap for each Treasure that lands after "Play Treasures".
- **A text for Knights** ("10 different Knights, shuffled"), and the points of Miserable and Twice Miserable. They had none.

### Changed
- **The game table covers the whole screen**, without the clock and the battery (`FullScreen`). The top bar keeps the camera's place free. A swipe down from the top edge shows the clock for a moment.
- **Undo** is the first entry of the ⋮ menu instead of a button in the top bar.
- **Players:** "Choose players" and "Random players" are two buttons at the top. For random players you choose the numbers of players that are allowed, instead of a probability for each number. "Person (local)" and "Person (online)" are "Local" and "Online", without a second line below the name, and new persons are called "Player 2" and so on until you rename them.
- **Custom games:** Events, Landmarks and the like are wide tiles in the middle below the ten kingdom cards. The note that the chosen expansions have none is gone.
- **Updates** install without a question from Android 12 on, once the app may install them (`Updates.installQuietly()`). A notification tells you when the new version is ready. The update to this version still asks, because the old version installs it.
- **Lists of cards:** with "All cards", the cards of a group land on their pile and only then disappear, in 0.3 seconds. They flew to the pile's old place before.
- **Shuffling** isn't heard when the game starts and during your first turn.
- **Settings, Appearance:** "Images" is the first card style, and the table "Random for each game" is called "Random".
- **Sound effects** begin without the silence or the quiet noise that some of them had: trash 240 ms, coins 100 ms, selecting 60 ms, gaining 40 ms, losing 25 ms. Shuffling is half as long and begins louder. Their loudness is the same as before.
- **All sounds have 48 kHz**, the rate of nearly all phones; Android plays other rates with a delay. Playing and gaining a card have three ready-made pitches instead of a changing speed (`SoundEffects`). Together the files are a quarter smaller.
- **Buying and playing cards** are heard with the button, not only when the game has answered (`GameTable.playChoiceSound()`).
- **Taps on the cards of the table** count as soon as the finger is lifted. Android's grids wait for 64 ms (`BoardGridView.tap()`).

### Fixed
- The types of Hovel were missing in all languages but English, and Vampire wasn't called Doom.

## 12.3b (2026-12-30)

The music follows the game.

### Changed
- **Background music:** a game starts with the other piece, also a rematch or one that is continued from the menu. At the end of a game the music gets quieter (by 10 dB, from the "Game over" banner on), and after the scores the main menu has the other piece at the normal volume. The pieces fade into each other in about a second (`Music.gameStarts()`, `gameEnds()`, `gameLeft()`). Undo, a new theme and leaving an unfinished game don't change the piece.

## 12.2b (2026-12-30)

Music in the background, a new list of players before a game, a new announcement for achievements, and a table that changes with every game.

### Added
- **Settings, Appearance, Table:** "Random for each game". Every new game, also a rematch, gets felt, wood, stone or damask, but never the same as the last one. A game that continues keeps its table. Choosing it changes the table of the open game at once, choosing it again does so again (`TableBackground.startGame()`, `drawAnother()`). Plain isn't among them.
- **Background music:** two calm medieval pieces take turns, with a pause of 12 seconds between them, in the menus and during games (`util/Music.java`). Settings, Sound and vibration has a switch and a volume for it. It stops behind other apps, fades in and out, gets quieter while another app speaks, and doesn't start while another app plays music. "The Old Tower Inn" and "The Bard's Tale" by RandomMind (CC0, OpenGameArt), as Opus files of 1.2 MB in all.
- **A quiet sound for achievements:** the seal is pressed on, then four small bells. It follows the settings for sound effects. The stamp is by rubberduck (CC0, OpenGameArt), the bells are made for this app.

### Changed
- **Players:** the page before a game lists only those who play. You are the first, "+" adds a player, a tap on a player changes them, and the cross takes them out (`PlayerSeats`). Before, there were always six numbered places, and the empty ones said "None". The players of the last game are still there the next time. The name of a removed person comes back with the next person you add.
- **Random players** have a box of their own below the list. While it is ticked, the list is greyed out.
- **Achievements** are announced at the top of the table instead of in a small box of Android: a golden seal with a ribbon and the symbol of the achievement, and a frame like that of a card that unrolls from it, with the symbol of the expansion (`AchievementNotice`, `SealDrawable`). Several at once follow one another, one that comes while another app is open waits, and a tap closes it.
- **The Coin tokens of Pirate Ship** in a player's row are a doubloon on crossbones with their number (`symbol_pirate.xml`), instead of a red circle.

### Fixed
- After changing the language, "You" stayed in the old one until the nickname was changed.
- With large text on a small phone, the choices for a player lost their stars, and "Person (local)" and "Person (online)" looked the same. Their text is smaller there now.

## 12.1b (2026-12-29)

Questions don't name the card that asks them any more, it is highlighted instead, and nothing asks "Are you sure?".

### Changed
- **Questions:** "Pick a card from your hand to trash" instead of "… to trash [Expand]". The card whose effect asks has a gold edge until the question is answered: the newest copy in play, a Reaction in the hand, or an Event and the like on the table (`GameTable.setAsker()`, `Strings.withoutName()`). The rows of cards and the table scroll to it. The name stays when the card can't be seen: it is somewhere else, e.g. trashed or just bought, or too far down while you choose from the supply piles.
- **Questions with buttons** that only had the card's name as their title say "Choose one", and "Jester revealed Copper" is "Revealed: Copper". Arranging cards, e.g. with Lookout, has its instructions as the title.
- **Militia, Margrave, Mercenary, Sir Michael, Urchin, Prince, Procession and Secret Chamber** use the same words as the other cards that let you keep, set aside, play twice or discard for coins.

### Removed
- **"Are you sure?"** after None, Skip and End turn: Undo takes a choice back. A second tap within 0.3 seconds is ignored, because the next question can have its button in the same place. Online games have no Undo, so there these buttons are final.

## 12.0b (2026-12-29)

Fewer settings for the appearance, sounds for the buttons in the menus, and clearer tokens of Trade Route.

### Added
- **Buttons have a sound** on all screens outside of the game: the one for selecting a card. It follows the settings for sound effects and volume (`util/ButtonSounds.java`, `SoundEffects.click()`). Tabs, the rows in the settings, in What's new and in the history, and the arrow for going back have it, too.
- **Settings, Card rules:** each expansion has its symbol, which changes with the edition where there are two.
- **Tips of the first game:** the one about a turn has the icons for Actions and Buys in its text, right after the words for them (`IconSpan`).

### Changed
- **Trade Route:** the wagon wheel on Victory cards is larger and in the middle of the picture, on the basic ones and on Kingdom cards such as Mill alike (`PictureTokenLayout`). It leaves the cost and the number of cards free, so it is a little smaller where there is less room, e.g. with Colony. In the styles without pictures, it is a little larger.
- **Tips of the first game:** arrows go straight up or down and stay where they are while an icon at the edge of the screen grows. The box moves to the side if that takes it (`TipView.getBoxLeft`).
- **Opened cards:** with Image, the name, the types and the text are below the picture in every language but English, because the pictures are in English. Phones in a language that the app doesn't have count as English.

### Fixed
- **Tokens on narrow tiles:** several of them on a Kingdom card move closer together instead of being cut off, they don't push the number of cards out of the tile in the styles without pictures, and a small one keeps its number (`TokensRow`).

### Removed
- **Card details "Image and text":** Text only and Image are left. In English, whoever had chosen both has the image now.
- **Button style:** buttons and boxes always have the frame of a card. The flat look from before 11.7b is only left for Android 5 and 6, which can't draw the frame (`Look.Flat` in `styles.xml`).
- **Font:** all texts are in the font of the phone. The font Dominion is gone, and with it Cinzel, Crimson Pro and Tinos.
- **Players:** the number of cards and the victory points of every player are always shown. This is also how it was without a change in the settings. The engine always sends the points, so a game that was started without them shows them as soon as it is continued (`RemotePlayer`).

What was chosen for these settings before is deleted when the app starts (`util/ThisApplication.java`).

## 11.9b (2026-12-29)

Help with Forge and Coppersmith, and a quieter shuffle.

### Added
- **Forge:** while you select the cards to trash, the piles that you can gain a card from are highlighted. They change with every card you select; with none, they are the ones that cost 0 (`SelectCardOptions.gainCosts`).

### Changed
- **Coppers show what they give after Coppersmith**, in the hand and in play, as Bank and Fool's Gold do. Silver and Gold show 1 while you are Envious (`RemotePlayer.getCoinsNow`).
- **The sound for shuffling** is quieter, by 8 dB.
- **The tip about holding a card** shows it as it is: the finger comes down fast, the card grows while it is held, and both go back when the finger is lifted (`ui/TipView.java`).

### Fixed
- **The tips during the first game:** the icon for Actions grew unevenly at the edge of the screen, and the real icon for Buys could be seen behind the larger one.

## 11.8b (2026-12-29)

New sounds.

### Changed
- **Seven new sound effects:** selecting a card, trashing, shuffling, an attack on you, the start of your turn, winning and losing. Playing cards, Treasures, gaining and buying sound as before. All are CC0: card sounds and jingles by Kenney, ripped paper by Luckius, a sword by artisticdude and a bass guitar by Fupi (OpenGameArt).
- **The new sounds are Opus files** without metadata, each with the settings that suit it. Together they have 29 KB, instead of 67 KB for the ones they replace (Ogg Vorbis).

## 11.7b (2026-12-29)

Buttons with the frame of a card, presets for the second editions of Seaside and Prosperity, and tips that point at things.

### Added
- **A new look for buttons, boxes and windows, "Card frame":** a double line and cut corners, like the title of a card, in the colours of each theme. Pressed buttons go down a little. Settings, Appearance, Button style has the old look as "Classic". The new one needs Android 7.0; older versions keep the old one (`ui/FrameDrawable.java`, `values/look_frame.xml`).
- **Trashed cards** have a label with a bin in the player's row, as gained and revealed ones do. They are back when an unfinished game is continued, too (`ui/CardAnimator.java`).
- **39 presets with the new cards of Seaside and Prosperity**, from the current Dominion Companion: newer versions of 38 presets, such as High Seas, Beginners and Pirate Bay, and Otter Chaos, which is new. They are listed under Seaside 2E and Prosperity 2E, as those of Base 2E and Intrigue 2E are.
  - The edition of each expansion in Settings, Card rules decides which ones are shown: those of the first edition, of the second, or both. Eight presets of the first edition have no newer version and none of the removed cards, so they are shown with both (`util/Editions.java`).
  - The Companion has 15 more sets with these cards, but they also need cards that this game doesn't have.
- **Wishing Well and Mystic** show how many of each card are in the deck, next to its name. When the deck is empty, the numbers are those of the discard pile, which becomes the deck (`Player.getCountToDraw`). The list no longer has "None", and it has two columns when there are more than three cards.
- **The preset's name** in an opened game of the History. Older games are recognised by their cards (`CardSet.findPreset`).

### Changed
- **The tips during the first game point at what they are about:** the icons for Actions and Buys, the costs on the cards, the deck, the points, the Provinces and so on are drawn larger in a gentle pulse, with an arrow from the text. Without the phone's animations they are only larger. The Actions and Buys of a turn have a tip of their own now, so there are nine (`ui/TipView.java`, `ui/GuideTips.java`).
- **Statistics** has two pages, History and Achievements. The one with wins and losses is gone. "Rematch" is the new name of "Play again with these cards".
- **Chuck**, the computer player that buys almost at random, is now called **Bakula**.

### Fixed
- **A question's panel covered the end of the game log**, also when it was folded. Now it is hidden while the log is open, and comes back as it was.
- **Raid** could end a game with an error when a gained Silver put a card into play.
- **Presets that are made with Platinum and Colony or with Shelters** only had them by chance, although the start page promised them. Now they always have them, and the ones that are made without them never do.
- **The title in the main menu** was cut off on narrow phones with the Dominion font.
- **Cutpurse** was missing in custom games with the second edition of Seaside, which it is a part of.
- Games that were saved before go on as they were started.

## 11.6b (2026-12-29)

18 new cards, computer players that use more of their cards, a guide for the first game, and easier online games.

### Added
- **The 18 new cards of the second editions can be played:** Astrolabe, Monkey, Sea Chart, Blockade, Sailor, Tide Pools, Corsair, Pirate and Sea Witch of Seaside, and Anvil, Clerk, Investment, Tiara, Charlatan, Collection, Crystal Ball, Magnate and War Chest of Prosperity. Computer players buy and use them, and the numbers on the icons and the labels in the players' rows work for them too.
  - Settings, Card rules has a choice for each of the two expansions: the cards of the first edition, of the second, or all of them, which is the default. The chosen expansions of a custom game stay chosen (`util/Editions.java`).
  - The cards' texts are in English and Serbian, the questions in all languages.
- **Undo** is also a button on the table, left of the deck icon. It shows only when there is something to take back, and not in online games. If the bar is too narrow, Undo stays in the menu.
- **Play again** in an opened game of the History starts a new game with the same kingdom cards.
- **"It's your turn":** when an online game waits for you and another app is in front, a notification says so, and a tap on it opens the table. Guests now have a small permanent notification during an online game, as the host already had, because Android soon stops apps in the background (`server/GameNotifications.java`, `server/GuestService.java`).
- **A link for the invitation:** Share in the lobby sends a link with the code in it. A tap opens the app and joins the game, or shows the code if it isn't installed. The relay has a small page for it (`relay/src/invite.ts`), and its address stays out of the repository.
- **Tips during the first game:** a new installation asks "Do you know Dominion?", and if not, eight short tips come during the game, each once and next to the place it is about. The table stays usable while a tip shows (`ui/GuideTips.java`, `ui/TipView.java`).
- **How to Play** is a page with sections instead of one long window. It opens from the "?" in the main menu and from the menu of a game, and has a switch for the tips.
- **Error reports:** after a crash, the next start offers to share a report with the error, the version of the app and the model of the phone. Nothing is sent by itself (`util/ErrorReport.java`).

### Changed
- **Computer players** (`core/WayPlan.java`, `core/BasePlayer.java`):
  - They use Ways: a card is played as a Way when that brings more than the card itself, e.g. when no Action is left for the others.
  - Better choices with Transmogrify, Church, Druid, Duplicate, Exorcist and Way of the Rat.
  - Measured against their choices in 11.5b, with the same cards. In games with a Way (about 11,500 for each player), they now win this much instead of 50%: Mary 53.6, Chuck 53.2, Sarah 52.8, Drew 52.4, Vera 51.4, Otto 50.6, Earl 50.5, Bill 50.0, Patrick 50.0, Gus 49.9 (within the error of 0.1 to 0.6). In random games with all expansions they win 50.0 to 50.6%, as most of these cards are rare there.
  - A game that was saved before goes on with the choices they made then.
- **Cards of the other players** start from the number of cards in their hand when they are played, not from their name.
- **Players' rows:** the ">" between the labels is gone, so more of them fit. A line still separates two turns.
- **Trade Route** shows how many coins it gives now, in the hand and in play. Its tokens are small wagon wheels instead of coins. With the first card from a Victory pile, that pile's wheel rolls to the pile of Trade Route, where a larger wheel has the number of tokens on it.
- **Contraband:** the named pile is greyed out and gets a red cross for the rest of the turn.
- A new installation no longer begins with What's new, which stays under About.

### Fixed
- **Church and Mastermind:** when one of them had nothing to do at the start of a turn, because the hand was empty or had no Action, the other cards that should have done something then were skipped.
- The tokens on the Treasure and Victory piles were covered by the card's name. They now get closer together or smaller where they don't fit, so the pile's number is never cut off (`ui/TokensRow.java`).
- **Several people on one device:** a new game, a restart or Undo took ten seconds unless it was the first person's turn, because the old game still waited for the others. And after an Undo that goes back to somebody else, the app now asks to pass the device first.
- A question with an empty hand left a gap at the bottom and pushed the top row of piles off the screen.
- The readme says what the app sends, and when.

## 11.5b (2026-12-28)

Cards that move, clearer questions and sharper pictures.

### Added
- **Cards that move:** a card glides from your hand to the cards in play, from its pile to your deck icon when you buy or gain it, and to the trash icon when it is trashed; other players' cards come from and go to their row. Cards you draw come into your hand from the right side of the screen, and cards you discard leave to the left; the deck icon only pops. It takes about 0.2 s and never delays the game: a tap goes through, and cards still on their way follow a changed hand. When several cards are played one after the other, such as all Treasures, each one leaves from its own place, and the hand closes up after the last one. "Moving cards" under Cards in the Appearance settings turns it off, together with the wiggle of played Actions, which has no setting of its own any more.
- **"Your turn"** shows for a second over the board when your turn begins; not on an extra turn, nor when several people share the phone.
- **More filters in the Glossary:** by the art of the cards (new, old, or old and made larger by AI), from the same list as below.
  - "Availability" finds the 51 cards that a second edition of their expansion left out, and the cards that can't be played yet. A card opened in the Glossary says so too, and whether games use it: the removed cards of Base and Intrigue depend on Editions in the settings, the others are always in (`util/CardStatus.java`).
  - Seven types always show: Action, Attack, Treasure, Event, Duration, Victory and Reaction. The others show after a tap on "More types"; types with one or two cards are left out.
  - A type that only one expansion has shows the symbol of that expansion.
  - The two knobs of the cost are coins with the number on them, "8+" for the highest. The filters for Potion and Debt are gone.
  - "Show 691 cards" is a large button that always stays in sight, next to Reset. Back or a tap outside closes the filters without a change.
  - "Group by expansion", in the filters and above the cards that were found, switches between a heading for each expansion and all cards together, sorted by name, type or cost.
  - "Group by edition" splits each expansion that has a second edition into the cards of both editions, those of the first only and those of the second only, in its tab and among the cards that were found (`util/CardEdition.java`).
- **Font**, in the Appearance settings: Standard is the font of the phone. Dominion looks like the cards, with Cinzel for the names of cards and headings, Crimson Pro for the numbers on coins, and Tinos for all other texts. They are free look-alikes of Trajan Pro, Minion Pro and Times New Roman, under the SIL Open Font License (`assets/licences/`, `util/Fonts.java`). Letters that a font doesn't have, such as Russian ones in names, come from the phone's font.
- **Two more tables:** Stone, the blocks of a castle wall, and Damask, a cloth with lilies woven into it. The setting shows a small preview of the table at its right, and so does each table in its list (`ui/TablePreference.java`).
- **What an expansion is about:** choosing a preset shows a few sentences about its expansion below the cards, in English and Serbian. The texts, `expansion-texts*.txt` in `cardImages.dir`, are not in this repository; without them the presets look as before (`util/ExpansionTexts.java`).
- **A flag** in front of each language in the settings.
- **History of your games**, a new tab in Statistics: when a game ended, whether you won and everyone's points, newest first. When several people shared the phone, it names the winner.
  - A tap on a game opens its graph, which can be held as after a game, the kingdom cards with Events, Projects, Landmarks and Ways, the number of turns and the playing time. The cards are boxes with a border, five in a row; tapping one shows the card.
  - The last 200 games are kept, in a file on the phone (`util/GameHistory.java`). Games that ended before this version weren't recorded. "Reset Statistics" can also reset the history.
- **42 more achievements**, three for each expansion that can be played, e.g. winning with Gardens worth 4 or more VP each. The checks are in `core/AchievementChecks.java`.
- **The 18 new cards of the second editions of Seaside** (Astrolabe, Monkey, Sea Chart, Blockade, Sailor, Tide Pools, Corsair, Pirate and Sea Witch) **and Prosperity** (Anvil, Clerk, Investment, Tiara, Charlatan, Collection, Crystal Ball, Magnate and War Chest) are in the Glossary, under "Not playable yet", in English and Serbian.
- **Where a picture is from:** a card opened in the Glossary says under its picture whether that is new art, with the sheet it was cut from, old art, or old art made sharper by AI. The list, `picture-sources.txt` in `cardImages.dir`, is not in this repository; without it there is no such line.

### Changed
- **"Custom" instead of "Random"** when starting a game: choose the expansions, with All and None, and three extras: how many Events and similar cards (0, 1 or 2, only from the chosen expansions), Platinum & Colony, and Shelters. As before, the cards show at the top, and a tap swaps one. The limit of expansions, how the cards are divided among them, the percentages and the separate amounts of Events, Projects, Landmarks and Ways are gone. Earlier choices carry over where they still exist.
- **The names of the cards are in the middle** of their tiles. With "Names on one line", a name that is too long still starts at the left and scrolls.
- **Questions:** each answer is a button of its own, two short ones next to each other, and a long list scrolls.
  - The card that a question is about, e.g. the one Library or Scrying Pool revealed, is shown next to the answers; holding it shows its details.
  - The cards in play stay in sight above the question.
  - Taps in the first 0.3 s don't count, as the question can open under a finger that is still tapping.
- **Each player has a colour:** a light tint of their row, the same colour as in the log and in the graph after a game. The row no longer says which turn it is; holding it does, and so does the log.
  - Where the effect of a card names a player, in questions, in the notes about discarded and trashed cards and in the log, the name has the colour of that player, made lighter or darker where it would be hard to read (`ui/PlayerNames.java`).
- **Wishing Well and Mystic** list only the cards that are in your deck, as only those can be on top of it. If the deck is empty, they list all your cards, as before.
- **Mint** follows the second edition of Prosperity: it trashes your Treasures in play whenever you gain it, not only when you buy it. A game that was saved before goes on with the old rule. Computer players don't gain it while that would cost them good Treasures.
- **The button names the card:** "Buy Village" or "Play Smithy" when one card is picked.
- **The log says who passed a card:** with Masquerade, "Estate gained from Drew" and "Copper passed to Drew", only on the phones of the two players who know the card.
- **Secret cards in the log:** a card that goes onto the deck or aside unseen is named only for the player who moved it, e.g. with Courtyard, Haven or Native Village; the others only read that it happened. Several of these had no line before, or none with a name. On a phone that several people share, no such card is named.
- **Philosopher's Stone, Bank and Fool's Gold** show on their coin how much they give now in your hand, and what they gave when they were played.
- **Native Village, Island, Tavern and Exile** are one tile each on the table, as large as a card in the hand, with the number of cards on the mat. A tap shows the cards. The tiles of Tavern and Exile have the picture of the first card on them. The tiles are there during the turns of others too, and only while a mat has cards (`ui/MatTiles.java`).
  - They are always your own mats. Before, Tavern and Exile showed those of the player whose turn it was. Another player's mats are below their cards when you tap their row, and the game status now has the Tavern and Exile mats of every player.
  - Your card list has Native Village, Tavern and Exile as parts of their own.
- **The labels next to a player** say what happened to the card with a small icon: a plus for a gained card, an eye for a revealed one, and arrows for a card that goes onto the deck, is set aside or exiled, or is passed to another player. The last three had no label before.
  - They start at the same place in every row, as the names take up equal space, at most 30% of the row. Tokens and numbers are closer together on the right, which leaves more room for the labels.
  - A new label slides in from the right with a gold edge, one after another in the order in which things happened, also across the players. Arrows between the labels of a row show that order, and a line separates labels from different turns, including another player's turn. The others make way smoothly (`ui/CardAnimator.java`).
  - All labels stay until the player's next turn is over; before, some went after 2 s and the others when that turn began. Those from an earlier turn are paler, and the oldest ones hide first if there is too little space.
  - A player who reveals the whole hand gets one label, "Revealed hand", instead of one for each card, and the game pauses once for it. The log still names every card. The cards reveal the hand with `Player.revealHand()`.
  - A tap on a label shows the card, or all cards of a revealed hand.
  - Several of the same card in a row are one label, e.g. "Market ×2". A gained card's label is back after a short one that took its place; before, it was gone.
- **Names of cards in the log** can be tapped to see what the card does. This includes every card of the game that a line names, not only the one that the line is about.
- **Game over fits on the screen:** the board is as high as all cards of the game need, without what was still on the table, and nobody has to scroll to see them.
  - The players' boxes are lower, in the colour of the player. The number of cards is only in an open box.
  - The graph fills the space that is left. Its list of names is gone, as the boxes have the same colours.
  - If there is too little space, e.g. with six players, the boxes go into two columns (`ui/ScoreBoxes.java`), then the tiles on the board get lower; only after that the graph scrolls.
- **Achievements** are hidden until they are unlocked. "Show all" adds the locked ones in grey, and the app remembers that. They are grouped by expansion, each with one of 12 icons instead of a check mark.
- **The deck and the trash take their cards:** when a card is on its way to one of them, the icon in the top bar first grows and comes a little towards the table, nods with each card and goes back after the last one (`ui/PileIcon.java`). The number of another player's cards grows for a moment, too.
- **The numbers in the players' rows are on their icons:** the deck of the top bar for all cards of another player, a fan of cards for the hand, and the shield of the cards for the victory points (`ic_pile_deck.xml`, `ic_pile_hand.xml`, `symbol_vp.xml`). The deck is a new drawing, a pile of three cards.
- **Victory points that change:** "+6" or "-1" shows next to a player's points for half a second. Then the shield grows and counts to the new number while the difference counts down (`ui/VpChange.java`).
- **Victory cards in your hand** show the shield with what they are worth, for cards such as Gardens or Duke what they are worth now (`GameStatus.handPoints`).
- **The end of a game** doesn't come at once: the table stays for 2.5 s after the last turn, with "Game over" and the reason, e.g. "No Provinces left", and then fades into the scores.
- **Hold the graph after a game** to go back to a turn: the lines retract to it, and the graph and the players' boxes show the points that everyone had then. The turn is a little left of the finger, and so are the numbers, so that the finger doesn't cover them; at the right edge the turn is under the finger, as the last turns couldn't be reached otherwise. Moving the finger goes to other turns, and letting go returns to the end.
  - The board goes back, too: it shows how many of each card the selected player had after that turn, and the cards gained in it, or since the turn before, have a gold edge.
- **Livelier numbers and tiles:** Actions, Buys, coins and potions pop when they change, a tile gives a little when pressed, and a picked card rises smoothly.
- **Vibration** is short and soft, with the effects of the system, and on at first for new installations.
- **Computer players at Normal speed** take 0.25 s for each step instead of 0.1 s, and their cards stay on the table for half a second at the end of their turn. Slow and Fast are as before.
- **Names on one line** is an option of the card style Images too, not only of Minimal, and leaves more room for the pictures.
- **The hand is always sorted** by type; the setting for that is gone. So is the one that hid the status bar: the clock and the battery always show.
- **The main menu has a picture of a card behind the logo**, which moves very slowly and fades into another one from time to time (`ui/MenuArtView.java`); without bundled pictures the menu is as before. The shield is now a drawing (`logo_shield.xml`) and sharp at every size, also at the start and in About. On large screens the menu's column is wider.
- **Sharper pictures** of the basic cards, Base, Intrigue, Seaside, Alchemy and Prosperity: 155 cards cut from larger sheets instead of the old pictures made larger by AI. The pictures are not in this repository.
- **The small pictures of the basic cards** show a slightly lower part of the card, so that the number stays out of them also on newer pictures. `tools/transparent_card_edges.py --no-text` is for pictures without a text at the bottom.

### Fixed
- **Cards that the others shouldn't see:** the log named the card that Zombie Spy and Mandarin put onto the deck to everyone, and in a network game the cards set aside with Archive were shown on the other phones during that player's turn.
- **Piles outside the Supply**, e.g. Horses, became a thin line when the display size of the device was changed during a game.
- **Continuing a game with several people on one device** sometimes left out some of the cards that the players had gained.

## 11.4b (2026-12-23)

Network play: people on other phones, on the same Wi-Fi or over the internet, for free. Tested with 52 whole games through the network code (half of them with a connection cut in the middle, all ended), 4 through the live relay, two emulators, and 270 saved games continued identically.

### Added
- **Network games:** on the start screen, "Person on another phone" for players 2 to 6, together with computer players. Each person plays on their own phone, so a game has either people on this phone or people on other phones.
- **The host's lobby**, after Start game: how the others join, the players (computer players included), and Start once everyone has joined.
  - On the same Wi-Fi, the others' Join screen finds the game by itself, also on a phone's hotspot without internet.
  - Elsewhere they join over the internet with a code, a short English word such as SUN, which Share sends. The relay gives each room a word that no other room has at the time.
- **Join a game** in the main menu: games found on this Wi-Fi, or a code.
- **Updates:** once a day the app asks the relay whether there is a newer version, and then the main menu shows "Version … is available · Update". About has "Check for updates".
  - Update downloads the new version, checks it against its SHA-256 and opens Android's installer. Saved games and settings stay.
  - Android's permission to install apps is asked for before the first download, not after it: coming back from that setting with the permission, the download starts by itself and the installer opens as soon as it is done. Without the permission, a note says why nothing happens.
  - The releases are kept privately in the relay's Cloudflare storage. `tools/upload_release.py` puts them there, see `relay/README.md`.
  - Someone without the app gets it from a private link of the relay, which always sends the newest version. Its key can be changed at any time, see `relay/README.md`.
  - The version code is now the build's date and hour.
- **Over the internet** through a small relay on Cloudflare's free plan (`relay/`, see its README). The host's phone runs the game; the relay only passes it on. The app gets the relay's address from `relay.url` in `local.properties`; without it, there is no internet option.
- **Lost connections:**
  - A phone that loses its connection makes it again by itself, and the others see a notice saying whom they are waiting for.
  - Someone whose app was closed joins again under the same name and gets the table at once.
- **When the host leaves**, the game ends for everyone with a message; after the final score, guests keep looking at it. The host can Continue the game later, and the lobby then waits for the same people.
- While hosting, a notification keeps the game running when the host switches apps. In network games every phone keeps its screen on.
- All new texts in nine languages.

- **Table** in the Appearance settings, next to Theme: Plain (the theme's colours, as before), Felt or Wood. The textures are made by the app (`util/TableBackground.java`): only light and shadow on the theme's colours, so they suit every theme, and they repeat without a seam. Only the game table has them.
- **Color strip** under Cards in the Appearance settings: turned off, the tiles have no strip in the colour of the card type on their left and are tinted a little more in that colour instead.
- **Sorting in the Glossary:** a small button next to Filters goes from Name to Type to Cost, in the tabs and in the results of a search, and the Glossary remembers it. By type: Actions, Night cards, Treasures, Victory cards, Curses and the rest, each by their other types, then by cost and name. Under each heading, wide cards such as Events stay after the others.

### Changed
- **The main menu is shorter:** the big buttons are only for playing (Continue, Start Game, Join a game). Glossary, Statistics, Settings and About are four tiles with an icon in one row below them, and Exit is a smaller button at the bottom.
- **Choosing players:** a player's choices open in a window.
  - The computer players are in two columns, the hardest first: by stars, then by the tournament's win rates. Random comes after them.
  - Then People: "Person (local)", formerly "Person", and "Person (online)" for someone on another phone. None comes last.
  - The field of a chosen computer player shows how it plays, and a long press in the window shows it before choosing.
- **One pile icon:** the deck and discard pile are one icon in the top bar, with the number of their cards together. A tap opens all your cards (deck, discard pile, hand and in play) under a framed title, "All cards". A tap on the title splits them into deck, discard pile, hand and Island mat, leaving out the empty ones. Another tap puts them together again, and the title stays in the same place. A tap on your own player row opens the same list.
  - Each card moves between its place among all the cards and its places in the parts: splitting, a card's tiles come out of its tile among all the cards; putting them together, they move into it and fade. Nothing cuts the cards off on the way, and no card shows at its new place before it moves.
- **The Island mat** is no longer on the table, where it showed the mat of the player whose turn it was. It is a part of your card list, and below another player's cards when you tap their row, since everyone may see it. The game status now has every player's Island mat.
- **Game over:** "Game over" is in the middle of the top bar. Each player's box has the name, the number of cards and, on the right, the points with the victory point symbol; the turns and the Card counts button are gone. The player on this device is selected at first, or the best one if nobody plays on it. A tap on another player's box selects them:
  - the box gets the gold frame, which no longer marks the winner (the winner's name and points stay gold);
  - the board shows the player's numbers of each card;
  - the other boxes close, and the new one stays closed.

  A tap on the selected box opens or closes where the points come from.
- **Card styles:** Condensed is no longer a style of its own but Minimal with "Card icons" on; saved settings with Condensed become that. Below the styles, "Options for …" has the options of the chosen style:
  - Minimal: **Card icons**, **Names on one line** (the tiles get lower) and, with names on one line, **Scrolling names**: a long name slides to its end now and then and back, mostly showing its start, with a soft edge where it goes on. Without scrolling, it ends with "…". The names are on one line on the board, in the hand and in the other lists of cards.
  - Images: **Moving picture**, the slow pan of the selected pile's picture, and **Icons on your cards**, what a card gives on the cards in hand and in play. Both are on at first; a card without a picture always shows its icons.
  - The style examples show Throne Room, so that a long name shows the options. Changing an option during a game redraws the table when you come back to it.
- **Appearance settings:** Status bar is next to Theme; Card details, Link to the Dominion wiki and Sort cards in hand are under "Cards".
- **What's new** lists the versions one below the other; a tap on a version opens or closes it, and the newest is open.
  - The news of 11.0b to 11.4b are much shorter, with headings in 11.4b, bullets and more space. The full lists are in [docs/whatsnew-11-full.md](docs/whatsnew-11-full.md).
- **Scrying Pool, Spy and Zombie Spy** ask "Discard" or "Put on top of the deck", instead of "Replace".
- **The note from Rio Grande Games** is shorter and on the About page instead of at the top of What's new: please don't publish this app in any public app store.
- **A pile whose number goes down dips slightly, and its number pops**, when anyone buys or gains a card from it. Not when a saved game is continued, nor when the system turns animations off.
- In the Images style, a selected pile's picture comes less close (1.14 times instead of 1.25) and pans more slowly (6 seconds instead of 4).
- In network games there is no Undo, Restart or Replay, which would undo the others' choices.
- **Connections between the app and its engine only accept the game's own data:** anything else closes the connection.
- With one person on a device, the log shows that person's drawn cards also when others play on other phones.
- **The pile icon counts all your cards**, wherever they are, like the "All cards" title of its list. Split, the list has two more parts, so that the parts add up to that number: **Played**, your cards in play during your turn, Durations included, and **Set aside**, the rest, e.g. on the Tavern mat, Native Village or Exile. Both are what is left of all your cards after the other parts.
- **The trash pops** (1.2 times and back) when a card goes into it or comes out of it, but not with the first numbers of a new or continued game.
- **The row of played cards follows the newest card** when they don't fit, also when identical cards lie together and the newest one isn't the last on the right.
- **A played Action card wiggles once**, slowly and only a few degrees, also those of the other players. "Wiggling Actions" under Cards in the Appearance settings turns it off; not in a continued game, nor when the system turns animations off. The game status tells which cards were just played: the row of played cards is hidden while it is empty and uses its tiles again.
- **An empty pile has a red cross**, in a muted red and dimmed with the pile. Not at game over, where a 0 is a card that a player doesn't have.
- **The end warning is shorter**: "3 Provinces left · 2/3 piles empty", without "Game can end soon" and without the names of the empty piles.
- **Potions have their own counter**, a light blue flask with the number next to the coin, which now shows only coins. It appears only when there are potions to spend this turn; a tap explains it.
- **Start Game:** the game type "Last played" is gone; Replay, in the game's menu and after a game, does the same. A saved choice of it opens Preset.
- **The graph after a game** draws itself: the lines grow from the first turn to the last one, and the number of the turn counts up and moves along below them. It takes 1 to 3.5 seconds, longer for a longer game, and starts when the graph is in sight. When the system turns animations off, the whole graph shows at once.
  - The points in the players' boxes count along with the lines, from those after the first turn to the final ones. They don't wait for a graph that is out of sight.
- **Golem** shows both Action cards it found, with what they give, in two places: "First" and "Then". Dragging one to the other place swaps them, and holding one shows its details, as with Sentry. Before, there were two buttons with only the names. Games saved with the old question continue as before.
- **Glossary:** the search field just says "Search".
- **Actions have a new symbol**, lightning instead of an arrow, in the top bar and on the cards. It is thick in the middle, so that the number fits on it.
- **All numbers in the top bar are in one line**, in the middle of their icons, and so are the numbers of the symbols on a card. The bag for Buys and the potion flask are drawn a little higher for that.

### Fixed
- **A seat whose connection was lost** opens again at once, not only at the next event of the game.
  - A question now waits until its person is back.
  - The error of an old connection no longer breaks the new one.
- **After continuing a saved game**, the people who weren't being asked saw an empty table until the next event.
- **The numbers on coins and other symbols** were too low with the fonts of some phones, because Android centres the height of the font. Now the digits themselves are in the middle, with any font (`NumberView`).

## 11.3b (2026-12-21)

A bug hunt: 1,875 games between computer players in every expansion (0 crashes), 450 saved games continued in another process (all identical), and the newest features on the emulator.

### Added
- **Expansion symbols** in the glossary tabs, on the expansion chips of the glossary filters, in the expansion list of the presets and on the Random expansion buttons. They come from the Complete Dominion Companion and, like the card pictures, are not in this repository: the build takes them from an `expansions` folder in `cardImages.dir`.
- **Allies in Serbian:** all 78 cards and the new types; Favor is "Naklonost", the expansion "Saveznici".
- **Four new computer players**, each with a style of its own: **Bill** plays Big Money (Treasures and one card that draws), **Vera** attacks first, **Otto** builds an engine (villages, card draw, +Buy) and **Gus** goes for points early (Gardens, Duke, Silk Road, otherwise early Duchies). Random picks among all ten.
- **How each computer player plays:** in a player's list on the start screen, a second, smaller line under each name, in all nine languages. The stars of all ten come from a new round robin of 2,517 games among them: Vera, Otto and Bill 5, Drew and Sarah 4, Earl 3, Patrick and Gus 2, Chuck and Mary 1.
- **Player rows in columns:** the other players' rows show their cards in hand, all their cards and their points, each count in a cell of the same width, so that the numbers of all rows sit one below another; a Stash in hand is in the hand cell. Your own row only has your points: your deck and discard pile are in the top bar.
- **A selected pile's picture pans** slowly back and forth in the Images style, e.g. when buying it, until it is no longer selected.
- **Points after the game:** each row shows the card's picture in the Images style and the copies times their points, e.g. "2 × 3" with the VP symbol, next to the total.
- **A sound for buying a card**, instead of the sound for gaining one (Kenney, CC0).
- **Card pictures without the black around them and without the illustrator and copyright text at their bottom:** `tools/transparent_card_edges.py` makes them, keeping the wooden posts at the sides of the cards and giving them a smooth outline; the pictures themselves are not in this repository.
- **Midnight theme:** the dark tabletop in deep navy with a pale gold accent, next to Dark and Light.
- **Minimal card style:** the piles are short tiles with only the name, the cost, any tokens and the pile count, without the symbols for what a card gives. The basic cards and the hand look as in Condensed.
- **Double-tap to buy:** in the buy phase, a quick second tap on the pile just picked buys it, also an Event. A slower second tap still puts it back.

### Changed
- The explanation of Actions, Buys or Coins also closes with a second tap on the symbol or a tap on its text.
- **Selected cards** have a thick gold frame in every theme and rise above the others, also on the table; the tick is gone, numbers stay where the order matters. A selected pile keeps its count.
- **Patrick uses Vault better:** he discards every card that is of no use this turn for $1 each, not at most 2.

### Fixed
- **Random games with all expansions and "Proportional" allocation** had the wrong number of kingdom cards every time, because each expansion's share was rounded on its own. They now always have 10.
- **Computer players** chose wrongly for Ambassador (cards that aren't in the Supply), Vault (Patrick picked a card twice or discarded Silver and Gold, and sent an empty choice when discarding to draw), Gear (more than 2 cards) and, under Possession, Harbinger, Scavenger (the wrong discard pile) and Cathedral (a card from their own hand instead of the possessed player's).
- **Ambassador** reported revealing a card that isn't in the Supply as an error even when the hand held nothing else; that is legal, and Ambassador then does nothing.
- **Archive and Crypt** made the engine log a false error at the start of every turn with set-aside cards.
- **Develop** gained nothing when the only card at the other cost had a Debt or Potion cost (Engineer, City Quarter, Familiar…): a correct choice was taken for an invalid one.
- **Cathedral** trashed nothing when a computer player chose a card that isn't in the hand; now it trashes a random card, as trashing one is not optional.
- **Transmute** with an empty hand asked for a card to trash and reported an error; now it does nothing then.

## 11.2b (2026-12-17)

### Added
- **Presets by expansion:** the start screen first asks for an expansion, with its number of presets, then for one of its presets: those of that expansion alone first, then the ones mixed with other sets, e.g. "Reach for Tomorrow + Base 2E". A star makes a preset a favorite, and the favorites have their own group at the top. Before, all 214 presets were one long list.
- **Preview of random games:** with game type Random, the cards are shown before the start. "New cards" draws all of them again, a tap on a card swaps only that one, and a long press shows its details. Changing an option draws again. The game starts with exactly these cards, including Platinum and Colony or Shelters when they come up.
- **Game end warning** below the top bar, when 3 or fewer Provinces or Colonies are left, or one more empty pile would end the game, e.g. "Game can end soon: 3 Provinces left · 2 of 3 piles empty (Village, Cellar)".
- **All of a player's cards:** a tap on a row in the player list shows all cards of that player, each once with its number; on your own row, all your cards.
- **Lookout and Cartographer** use the drag-and-drop panel of Sentry, so all their cards are visible at once. Lookout's OK only works with exactly one card in the trash and one in the discard pile. Doctor is unchanged: when played it only orders the cards, and when overpaid it decides about each card before the next one is seen.
- **Sharper card pictures:** the app takes WebP pictures as well as JPEG, and `tools/upscale_card_images.py` makes them twice as large with Real-ESRGAN. The pictures and the model weights are not in this repository.
- **Allies in the glossary:** all 78 cards of Allies, with their costs, types and texts: the kingdom cards, the cards in its six split piles such as Townsfolk, and the 23 Allies. The type filter has the new types Liaison, Augur, Clash, Fort, Odyssey, Townsfolk, Wizard and Ally. Their rules are not implemented yet, so games never use these cards. The texts are in English in every language for now.
- **Filters in the glossary:** a Filters button next to the search replaces the two dropdowns. It chooses a range of costs, cards with a Potion or Debt, types (a card must have all chosen ones) and expansions, and shows how many cards match before they are applied.
- **What the counters mean:** a tap on Actions, Buys or Coins in the top bar explains it in one line.
- **Close log:** while the log is open, a Close log button takes the place of the buttons and the hand.
- **Exit** in the main menu. An unfinished game stays saved.

### Changed
- Cards have less rounded corners, on the table and enlarged.

### Fixed
- After Undo, Restart or Replay, a panel like Lookout's stayed on the screen although its question was gone.
- A Way of the Mouse card from "Last played" or Replay became a whole pile in the supply instead of one card beside it.

## 11.1b (2026-12-17)

### Added
- **Local multiplayer (pass and play):** every player on the start screen can be a Person with a name, next to the computer players, up to 6 players in all. When another person has to choose something, on their turn or against an attack like Militia, a screen asks to pass the device to them and hides the cards until they tap it. Continue, Undo, Replay and Restart keep the people. The log, the sounds and the achievements belong to the owner of the phone, and the statistics count every person by their name. Names must differ from each other and from the computer players. With other people, an owner who hasn't set a name in Settings is "Player 1".
- **Undo** in the game menu takes back the last choice: a card played, bought or chosen, or the end of a turn. Several Undos in a row are possible.
- **Points graph** on the game over screen: every player's victory points after each of their turns.
- **Strength of the computer players** on the start screen, 1 to 5 stars, from a tournament of 3,000 games among them: Sarah 5, Earl and Drew 4, Patrick 3, Mary 2, Chuck 1.

### Changed
- **Hand order:** Victory cards are always last, after Actions, Treasures, Night cards and Curses. "Sort hand" is on by default.
- **Discarded and trashed cards** are shown for a few seconds right below the piles, where the trash used to be, instead of over the top of the board. Mostly they take the empty space there, so the cards in play don't move. In the Images style, they have their pictures.
- **The trash** is a bin in the top bar, next to your deck and discard pile, with the number of trashed cards on it. A tap shows them, each once with its number. It no longer takes up room on the board.
- **New defaults:** card details show the image only, and the victory point counter is on.
- **The score screen** uses the right number forms ("1 turn", "2 turns"), with three forms in Serbian and Russian.
- The "Game starting" message is gone.

### Fixed
- **Mary no longer trashes her whole deck.** With Raze, Chapel, Steward, Temple and Mint, and with cards that make her trash, she keeps at least 5 cards and enough money. Raze had a counting mistake and always trashed the first card in hand. The other computer players use the same limit for Chapel. In about 1,000 test games against Sarah and herself, none got stuck.
- A crash when a computer player played Mountain Village during a Possession turn.
- After Undo, Replay or Restart, the cards gained in the last game no longer stay next to the players' names.

## 11.0b (2026-12-17)

Changes since upstream `bf7cf3c4` (v10.00-prealpha).

### Added
- **Continue an unfinished game** from the main menu, also after closing the app or restarting the phone. The cards, the log and the play time are the same as before. There is one saved game. Starting a new one asks first, and a finished game is removed.
- **Card glossary** in the main menu: all cards with their images, one tab per expansion. A click on a card shows its details. Cards without an image appear as tiles. In other languages than English, the name is below the image. A search finds cards of all expansions by name, also the English one, or by rules text, without minding accents. Two filters show only cards of one cost or one type.
- **Sound effects** for selecting and playing cards, Treasures, gained and trashed cards, shuffling, attacks on you, the start of your turn, and winning or losing. They have their own volume. Other players' turns are silent, except for attacks on you. Card, coin and sword sounds by [Kenney](https://www.kenney.nl) (CC0).
- **Serbian** (Latin script). Card names and terms are the ones from the official Serbian edition where it has them.
- **Card images can be built into the app.** Set `cardImages.dir=<folder>` in `local.properties` and the build packs the `.jpg` files from that folder into the APK. Long-press a card to see its image. No images are included in this repository.
- **Speed of computer players:** slow, normal or fast.
- **Replay and Restart Game:** the game over screen has Replay, a new game with the same cards and players, and Main Menu. Restart Game in the menu does the same during a game, after asking.
- **Play Treasures automatically:** plain Treasures are played without asking. It still asks if holding one back can matter, for example with Grand Market or Mint.
- `dev.ps1`: Windows helper to build, run, take screenshots, read logs and simulate AI games from the command line.

### New look
- **Dark tabletop theme** with gold accents. The light themes have matching colours.
- **Game board:** cards are tiles with a coloured stripe for their type. The players are at the top, your hand and the buttons at the bottom, and the board in between scrolls.
- **Player rows** at the top are larger, with drawn icons for the cards in deck, in hand and in all, and for victory points.
- **Your hand and the cards in play** are single rows of square tiles. Identical cards overlap when there are too many.
- **Cards you can pick** have a bright edge, and all others are dimmed.
- **Symbols for cards, actions and buys**, next to the existing coin. Cards in your hand and in play show what they give instead of what they cost. A symbol without a number means 1.
- **Three card styles:** Condensed (small square tiles, 5 per row, with symbols), Images (the same size, with the card's picture instead of symbols) and Tiles with rules text. These replace the four old styles, and Settings shows what they look like. Images is only available if the app was built with card images, and cards without an image look like in Condensed. In Images, your hand, the cards in play and the Treasure, Curse and Victory piles show their pictures too, with what a card gives on its picture. The basic cards show a part of their picture without the printed number.
- **One top bar** shows the actions, buys and coins that are left, and your deck and discard pile with their number of cards. A tap on a pile shows its cards, each once with its number, so the order of the deck stays secret.
- **The buttons say what they do** ("Play Treasures", "Skip"), so the usual steps of a turn don't need an instruction. Special choices are still explained.
- **The game log** opens with a button in the top bar and no longer takes up space on the board. Every turn is a tile in the colour of its player, without technical lines, and the same lines in a row are counted. The cards bought in a turn are shown on the right as small tiles.
- **Gained cards** stay next to each player's name until their next turn.
- **Discarded and trashed cards** are shown for a few seconds, with one row per player. Not at the end of a turn, when everyone discards their hand. The slow messages for trashed cards are gone.
- **Card details** fill the screen: the card in the middle, the game darkened behind it. A tap anywhere closes them. Holding a card for a quarter of a second is enough to open them.
- **Sentry** shows both cards at once. Drag them to change their order, to discard or to trash them.
- **Starting a game** has two steps: first the game type, then the players. A preset shows its cards as tiles, and a click on a card shows its details.
- **Settings** are grouped in six sections, with clearer names and explanations. A change of the theme or the language is visible at once, also on the Settings screen.
- **Main menu and score screen** are redesigned. The score screen lists the best player first, and a tap on a player shows where their points come from.
- **Statistics, achievements and About** have panels like the rest of the app.
- **A sharp app icon** that fills the icon shape of current phones.
- **Putting cards in order:** larger cards and clearer instructions.
- **Tablets** show more cards per row, also after rotating, and have the buttons next to the hand.

### Changed
- The theme, the card style, the language and the counters can be changed during a game. They apply right away.
- The arrow at the top left of the game is gone. Leave a game with Back (twice) or with Main Menu in the menu.
- **The menu during a game** only has Restart Game, How to Play, Settings and Main Menu (formerly Quit). The interface help is gone. About and Statistics are still in the main menu.
- **28 settings instead of 47.** Removed: App bar (without it, the menu was missing in the game), Exit with back button (always on), Game log (it only hid the button), Download images (the address doesn't exist any more), Quick play (it made 118 kinds of choices, some of them badly), Skip needless reactions (always on), Action chains, Hide AI names, log files, Current turn only, the details for Castles and Victory tokens in the final log, the theme Light with dark app bar, and two of three Black Market options. Vibration is one switch, and the rule changes of six single cards are one switch, Old card rules. Images in your own folder still work.
- **Join Game is gone.** The app could never host a game, and joining one on a PC could freeze it. The game now only listens on the phone itself, not in the whole Wi-Fi.
- **End turn** doesn't ask "Are you sure?" if you can only afford Copper and Curse.
- **Computer players** make fewer obvious mistakes. They keep their better cards against Militia and with Warehouse, Haven or Courtyard, don't buy Copper or Curses, don't end the game while they are behind, buy Duchies and Estates near the end, keep enough money with Chapel, and don't buy Mint while they have Gold in play. Against their old versions, they win 55–65% of the games, Patrick about half.
- Games with a test option don't count for statistics and achievements.
- The language list shows every language in its own words.
- Card details show image and text by default. Cards without an image show text only.
- Card details scroll when they don't fit on the screen.
- **The Patrick AI is much stronger.** He counted every treasure twice and bought Victory cards far too early.

### Fixed: app
- Card details: "Text only" showed only the picture, and a change didn't apply to a running game.
- Starting a new game from the menu after a game, then going back, covered the scores.
- Back during the in-game help started leaving the game.
- Reset Statistics didn't update the screen. A win streak wasn't shown for names with spaces.
- "Win with 100 points" and three other achievements were also given when you lost or tied.
- A nickname could be empty or the name of a computer player, which mixed up the statistics.
- The players page was wrong after rotating with random players. On tablets, Start Game did nothing and the page next to the menu could be outdated.
- Two quick taps on Continue opened the game twice.
- The Moneylender rule stayed old after switching it back, until the app was closed.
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
- **Secret Passage:** the app crashed when you chose where to put the card in your deck.
- **Black Market deck size:** an empty number crashed every new game.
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
- **Venture** played the Treasure before discarding the other cards.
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
