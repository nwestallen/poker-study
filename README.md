# Poker Study Tool
This is currently a range-memorization tool that I'm building for myself that mimics similar tools available on several browser-based GTO platforms and adds features that I think will help improve my study

<https://poker-study.onrender.com/>

## Current Features
* Strategy-painter with arbitary strategy mix across four actions (all-in/raise/call/fold) and height (height signifies how often that hand combo is in your extant range)
  - In Create and Test, tap a hand to paint it or drag across several hands with one finger or the left mouse button. On a phone, start a swipe outside the editable grid to scroll the page.
  - Actions are canonical "color slots" — charts draw any number of them programmatically, and what each slot is called (e.g. relabeling Raise as 3-Bet) is a one-line change in `app.actions`
* Poker table visualization for 2–10 seats with small and big blinds. The felt turns vertically in portrait windows and on narrow screens.
* Responsive layouts for painting, testing, and reviewing results on phones, tablets, and desktops
* Scenario and (preflop/suit-isomorphic) strategy URL ecoding, so that links can be produced and saved to practice created spots
  - Links made before the all-in action existed (3-field format) still decode correctly
* Able to import strategies from GTO Wizard, Upswing via copying ranges for a given action
* Import scenarios from GTO Wizard via the preflop_actions URL query parameter
  - Strings of the form "F-F-F-R3-F-C-F" indicate actions of each player, starting with UTG, and can be hand-typed for custom scenarios
  - Use `F` to fold, `C` to call or check, `X` to check, `B3` to bet 3 BB, `R7` to raise to 7 BB total, and `AI` or `RAI` to go all-in. Replay stops at an invalid action and displays the last valid position.
  - Leave **Starting pot** empty to begin preflop with blinds. Enter an amount in big blinds (including zero) to start a later betting street with that pot, fresh bets and the specified stack behind each player. Action starts left of the dealer. The copied quiz link includes the starting pot.
* In Test, each hand can use only the weight that reached the spot. Clear resets the guess to fold at that weight. Hands omitted from the exercise stay unavailable. In Create, you can add hands to the range.
* Button to simplify strategies by naively rounding to preset intervals based on hand comob type:
  - Suited hands (e.g. AKs) snap to nearest 1/4th
  - Pairs snap to nearest 1/6th
  - Offsuit hands snap to either nearest 1/4th or 1/6th
* Strategy summary that displays ranges assigned each action mix
* Scoring based on comparing the number of correct hand combinations
* Convenience buttons for setting paint mix to selected mix intervals (1/6ths and 1/4ths)
* Variable number of seats

## Planned Features
* Enhancements for postflop scenarios:
  - Input for specifying cards on board (flop/turn/river)
  - Toggle/remove blinds, set remaining players
  - Corresponding import logic
  - Encoding for fully enumerated strategies (all 1,326 hands where suits matter)
  - Way to display action mixes for individual hands (e.g. AhKh vs. AsKs)
* Mix preset buttons that include all-in (the preset pies are still raise/call/fold only)
* Per-scenario action labels carried in the URL (relabel slots per spot without touching code)
* A 5th action if ever needed (append to `app.utils.strategy/actions` + one theme color; the URL format is positional, so append-only)
* Poker table scenario customization:
  - Blinds & antes
  - Input for stack sizes

## Dev Notes
Run `npm test` for the ClojureScript range, scenario-link and betting replay tests.

1. run `npm run dev` in command line
2. in Emacs cider-repl-connect-cljs
3. choose localhost, then the port reported from the command line (browser must be open to evaluate expressions)
4. use `npm run release` to build production deployment - this works around debugger conflict with `shadow-cljs release app`
