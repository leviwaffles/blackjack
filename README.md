# Blackjack

A Blackjack game for Android: Kotlin, Jetpack Compose and Material 3. No ads, no network, no analytics.

## Layout

- `app/src/main/java/com/blackjack/engine/`: the rules as pure Kotlin with no Android imports (`Card`, `Shoe`, `Hand`, `GameRules`, `GameState`, `BlackjackEngine`, `BasicStrategy`). Every move takes an immutable `GameState` and returns a new one. Illegal moves throw `IllegalActionException`. The shoe takes an injected `Random`, so tests are repeatable.
- `data/`: DataStore repositories for settings, stats, and the table (bankroll plus any round in progress).
- `ui/`: `BlackjackViewModel` (StateFlow), the screens, card and chip drawing, haptics and synthesized sounds.

## Build and test

Use JDK 21 (for example `~/.jdks/jbr-21.0.11`):

```bash
./gradlew testDebugUnitTest          # engine, stats and Compose UI tests (Robolectric, no device needed)
./gradlew assembleRelease            # signed APK in app/build/outputs/apk/release/
./gradlew testDebugUnitTest -Pscreenshots --tests "*ScreenshotTest*"   # PNGs in app/build/screenshots/
```

Release builds are signed with `release.jks`, using the passwords in `keystore.properties`. Both files are gitignored, so **back them up**. Without them you can never ship an update to this app.

## Design decisions

- **Mid-round persistence restores the round.** It doesn't refund the bet. The whole table (shoe order, hands, bets, count) is saved as JSON after every move. A refund would let a player escape a bad hand by killing the app.
- **Rounding.** Payouts that don't divide evenly round down to whole chips: 3:2 on 25 pays 37, insurance on 25 costs 12, and surrendering 25 returns 12.
- **Broke.** The refill is offered when the rack can't cover the table minimum and nothing is bet.
- **Streaks** count rounds by their net result. Win, loss and push counts are per hand, split hands included.
- **Rule changes** apply between rounds. Changing the deck count brings a fresh shoe.
- **Chip sets** (Low 1/5/25/100, Standard 5/25/100/500, High roller 100/500/1K/5K, VIP 1K/5K/25K/100K) are part of the table rules. Picking one also sets its table limits. The bankroll and refills stay at 1,000, so the high sets are something to grow into.
- **Table styles** (Classic, Ocean, Crimson, Midnight, Royal) each set the felt, accent and card-back colors, in both dark and light modes.
- **Font**: Cinzel, a variable font under the SIL Open Font License (see `licenses/Cinzel-OFL.txt`).
