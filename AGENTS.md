# Poker Study

[Poker Study](https://poker-study.onrender.com/) is a browser-based poker trainer.
Users build a table scenario, paint or import a strategy, share a link and test
their recall against the saved answer. The app uses ClojureScript and
[Helix](https://github.com/lilactown/helix) for React.

`AGENTS.md` is the shared project guide. `CLAUDE.md` links to it.

## Code style

- Write source code and tests without explanatory comments or docstrings. Use
  names and control flow that make behavior clear. Keep technical notes in
  [Implementation notes](#implementation-notes).
- Edit `README.md` only when the user explicitly requests a change to that file.
  Put user-facing examples there when requested.
- Parse data only at app boundaries, such as form inputs, URLs and imports. Use
  consistent data structures internally and pass them directly between components
  and functions.
- Prefer React and Helix for UI state and effects. Pass values and setters
  directly to controls. Use callbacks when an event needs translation. Let
  React Router manage navigation and URL updates. Use browser APIs directly for
  capabilities such as clipboard access.
- Keep instructions and examples off the page. Use clear labels and show concise
  validation feedback only when input needs correction.

## Development

- Reuse the running REPL and hot reload for development and browser checks.
  If no REPL is running, start one with `npm run dev`. Do not run production
  builds during development, including in temporary copies.
- `src/dev/repl.clj` starts the shadow-cljs `:app` watcher, shadow-css hot reload
  and CIDER/FlowStorm nREPL. Keep [the app](http://localhost:8080) open to
  evaluate ClojureScript. Connect with `cider-connect-cljs` on localhost at the
  reported port (normally 9000). FlowStorm instruments the `app` prefix via
  `deps.edn`. Plain `npm run watch` skips the CSS watcher and `repl/start`.
- Keep `Editor`, `RangeTest` and `Equity` registered with Helix Fast Refresh. React Router
  retains the route components created at startup. The replayer and hand form
  also use Fast Refresh to preserve drafts.
- The CSS watcher scans `src/main` and reloads shared breakpoints. Changes to
  `src/dev/build.clj` itself require a JVM restart with `npx shadow-cljs stop`
  followed by `npm run dev`.
- Run `npm test` for the ClojureScript tests under `test/app`. Focus tests on
  distinct failure modes and user-visible behavior. Avoid redundant permutations
  and assertions about implementation details.

## Commits and releases

Reserve production builds for pre-commit checks and explicit releases.
Run `npm run release` **before every commit**, including documentation-only
commits. Verify that both CSS and JavaScript builds succeeded and include all
resulting changes to tracked release files in the commit.

`scripts/release.sh` builds CSS first, then uses `--config-merge` to exclude
FlowStorm from the JavaScript build. Direct `shadow-cljs release app` conflicts
with the debugger dependencies. Check both stages even if the script prints
its completion message. `docs/` is the development web root and deployed site.
Check `git status` for generated files including `docs/css/ui.css` and
`docs/js/main.js`.

## Implementation notes

### Source layout and routes

Keep only `core.cljs` and `dev.cljs` at the root of `src/main/app/`. Put Helix
components and rendering logic in `components/`, domain logic in `utils/` and
the theme, breakpoints, sprites and shared styles in `styles/`. Tests mirror
the utility namespaces under `test/app/utils/`. The development and build
scripts in `src/dev/` use JVM Clojure.

`app.core` defines three routes that use `StudyLayout`. Child components take
data and callbacks independently of routing.

- `/editor` mounts `Editor` with `HandReplayer` and `StrategyEditor`. Editor
  reads the scenario and answer from incoming links. It replaces the query
  synchronously on edits to preserve the caret and reuses the scenario for
  its own URL updates. The brush and unsubmitted drafts stay in React state.
- `/` mounts `RangeTest` with a read-only `Scenario` and an interactive
  `StrategyTest`. The URL supplies the answer. The guess stays local.
- `/equity` mounts `Equity` with the shared poker table and a card or range
  picker. The board, players and results stay in React state.

### Styling

Use [shadow-css](https://github.com/thheller/shadow-css) utilities, aliases and
variants directly on each element. Keep layout utilities on the container.
Combine classes with Helix vectors such as `:class [form/button (css :flex-none)]`.
Check the installed aliases and `src/dev/build.clj` for available utilities.
Avoid hand-written class names, component stylesheets and selectors that reach
into child markup. Use property maps or scoped selectors inside `(css ...)` only
when utilities and variants cannot express a rule, such as a slider thumb.
Reserve `:style` for runtime values such as seat coordinates.

- `app.styles.breakpoints/desktop` drives table orientation and the `:desktop`
  alias. `:narrow` is its complement.
- Define the palette once as root custom properties in
  `src/main/app/styles/theme.css`. `app.core` includes it via `:shadow.css/include`.
  `build/css-release` generates aliases such as `:bg-fuchsia`, `:text-charcoal`,
  `:border-slate` and `:accent-charcoal`. The by-suit checkbox uses the charcoal
  accent at every width.
- Use `(theme/color :green)` and other palette keys for SVG and ECharts values.
  Never hardcode palette RGB values. One-off hover, overlay, chart, card-back
  and accuracy report accents stay outside the palette.
- `app.styles.actions` owns action labels, `action-colors` and `bg-class`.
  `mix->segments` supplies ordered `:pct` and `:color` values for charts.

### Strategies and sharing

Ranges and strategies use the same keys. A key represents a hand class
(`:A5s`) or an exact pair (`["Ah" "5h"]`). A range maps each key to its
inclusion percentage. A strategy splits that amount among actions, so
`{:raise 30 :call 20}` represents a 50% holding. Explicit folds count
toward the range. An empty mix means unassigned.

The editor uses Flatland ordered maps for `all-fold` and `blank-strat`.
`app.utils.hand` derives the 169 grid cells and their suit combinations
from the same deck. `ordered-pair` puts either card order in canonical form.

- Keep `actions` **append-only**. `[:allin :raise :call :fold]` fixes both
  left-to-right drawing order and the positional fields in shared links.
- `encode-strategy` groups identical mixes into `allin,raise,call,fold:rangestr|...`
  at 0.01 percentage point precision. `decode-strategy` also accepts legacy
  `raise,call,fold` groups. An omitted `strategy` means all-fold. An empty
  parameter means a blank grid.
- `hand-range` uses `pair-range` and `unpair-range` to expand shorthand such as
  `77+`, `A5s+`, `ATo+` and `QJs-QTs`. `combos` counts 6 combinations for pairs,
  4 for suited hands and 12 for offsuit hands. `six-strat` holds six-max
  opening and three-bet response ranges by position.
- `strategy/parse-range` reads one solver range. `parse-strategy` combines
  those ranges by action and preserves exact pairs for `:suited?` input.
  `convert-ranges` also applies `to-grid` for the editor and existing URL
  format. Only this step averages suits and rounds to URL precision.
- `simplify-strat` reduces mixes to at most two actions and rounds frequencies
  to sixths for pairs, quarters for suited hands and the closer interval for
  offsuit hands. `abbrv-strat` produces the range summary. `combodize`,
  `action-summary`, `diff-summary` and `strat-accuracy` use combination counts
  to summarize and score the guess against the answer.

### Range analysis

`app.utils.range` accepts a range, a strategy or a list of hands.
`from-hands` expands shorthand at full weight. `from-action` extracts one
action's range using its original percentages. Use the raise range when
studying opens from `six-strat`, since `strat-ranges` fills other hands with folds.

- `analyze` expands classes, removes blocked combinations and classifies
  each remaining pair once. A 50% combination has `:weight` 0.5.
  Strategy rows also carry the original `:mix`.
- `hand/classify` gives each row one `:made-hand` and one `:draw-category`.
  Three of a kind always uses `:three-of-a-kind`. For one pair, a pocket pair
  above the board is `:overpair`, a hole card matching the highest board rank
  gives `:top-pair`, and all other pairs, including board-only pairs, are
  `:weak-pair`. Ace-high and king-high refer to unpaired hole cards.
- `summary` groups draws into combo draw, nut flush draw, flush draw,
  open-ended (including double gutshots), gutshot, two-card backdoor flush
  draw, one-card backdoor flush draw or no draw. A combo draw needs both
  a direct straight draw and a direct flush draw. The nut draw holds the
  highest card of its suit missing from the board.
- `(breakdown :draws rows)` counts the underlying tags independently.
  Double gutshots keep their own tag. Nut flush draws retain the general
  flush draw tag, and straight draws retain any backdoor flush draw.
- `summary` and `breakdown` report each group's share of the supplied rows
  as `:pct`. For strategies, `:mix` sums action weights within the group
  before normalizing to 100%.
- Editor's `RangeBreakdown` runs `analyze` and `summary` on click using the
  painted strategy and the board at the current replay step. Changing either
  clears both tables. The legend filters the classified rows with `action-rows`
  using each combo's original percentage for the selected action. Each bar
  shows the category's share of the filtered range on a 0–100% scale. Action
  colors divide only the filled portion.

### Hand ranking and equity

- `app.utils.hand-rank` builds on the five-card tables in
  `poker-hand-evaluator`. Each added rank extends a prime product and keeps the
  lowest score. Suited rank masks handle flushes and straight flushes. The
  five-, six- and seven-card lookups are built on demand. Only `hand/best-hand`
  needs to recover the selected five cards for display.
- `app.utils.equity/exact` and `estimate` take players in seat order, a board
  (`[]` preflop) and optional `:dead-cards` in an options map. A player can be
  a hole-card pair, a hand class, any input to `range/combos` or `:random`.
  Each entry in the returned `:players` vector has `:win-pct`, `:tie-pct` and
  `:equity-pct`. Equity divides each shared pot among its winners. All players
  compete for one pot.
- Exact equity weights compatible deals by the product of their hand weights
  and counts unordered board completions in `:trials`. For two postflop ranges,
  `equity.heads-up` sorts the hands on each completed board and subtracts
  blocked cards from the running weight of stronger hands.
- Use `estimate` for broad preflop or multiway ranges. It defaults to 20,000
  accepted deals. Set `:samples` for a different count and `:random` for a
  zero-argument generator returning values in [0, 1). Colliding range draws
  discard the whole deal. After 10,000 consecutive rejections it throws.
  Random opponents and missing board cards come from the remaining deck.
- `equity/calculation` returns a function that advances the current calculation
  until it returns a result. Fixed preflop hands use exact enumeration in
  batches grouped by the first three cards of each unordered board. Small
  postflop calculations use `exact`. Other spots use Monte Carlo sampling.
  The Equity page yields between batches and cancels pending work on edits.
- `equity.input` reads blank seats as random and a blank board as preflop.
  Ranges accept shorthand and exact pairs with optional fractional weights.
  A lone exact pair with an explicit weight stays a range when painted.

### Charts and brushes

`Strategy` combines `ActionLegend`, `CardChart`, `ActionBar` and `StrategySummary`.
`CardSquare` renders a hand or brush preview. `CardChart` accepts `:highlighted`
hands. Only charts with `:on-paint` handle gestures and painting hover styles.
Each pointer event sends the hands crossed since the previous event together,
using `data-hand` for hit testing. Accuracy report charts are read-only.

Both brushes use `ActionInputs` and `MixSlider`. The slider moves cumulative
boundaries in action order. `EditorBrush` sets the action mix and range height,
the total weight of the hand. `brush-mix` drives preview and painting.
`TestBrush` includes `MixButtons` presets. Painting in Test distributes each
hand’s original weight across the brush actions. Clear uses `keep-heights`
and `convert-fold` to restore that weight as a fold.

### Scenario inputs

`app.utils.scenario` reads amounts as numbers in big blinds. The default
`depth` is 150 BB. Seat parameters such as `BTN` and `BB` override it. Links
omit overrides equal to the default and retain others across table size changes.

`app.utils.postflop` stores `:actions` as a map from street to a vector of action
codes, omitting empty streets. The board and each hole-card pair are vectors
of card codes. Links use `board`, `preflop_actions`, `flop_actions`, `turn_actions`
and `river_actions`. Older links may use a single `actions` parameter.

`HandReplayer` adds playback, seeking, settings and `HandHistoryForm` to
`Scenario`. The form keeps one draft for the full hand. `hand-input` formats it
and `parse-hand` validates it on submit. Only submitted values reach the table
and Test URL.

- Action and board fields use colored street labels and wrap horizontally.
  The first action field accepts slashes or inline deals if later fields are
  blank. On an empty board, pasting four or five cards into Flop fills the
  corresponding street fields.
- Editor stores pairs in parameters such as `BTN_cards`. `BTN_hidden=1` keeps
  the pair in the editor link and shows card backs. A replacement pair
  stays hidden. Clearing the field removes the assignment.
- Validate seated pairs against one another and the full board. Preserve
  submitted pairs for seats outside the current table.

### Hand histories

`HandImport` submits one English PokerStars no-limit Hold’em hand to
`app.utils.pokerstars/parse`. The parser maps player names to positions, converts
amounts to BB and checks the recorded actions against `postflop/timeline`.
Only a valid hand replaces the table settings and hand fields. Player names
and raw text stay out of links.

- `sb` sets the small blind when it differs from 0.5 BB. `BTN_showdown=1`
  reveals a pair at showdown. Dealt cards start visible and mucked cards
  stay hidden.
- `BTN_won` and similar fields record net collections in `:awards`. Changing
  cards, actions or table settings clears recorded payouts. Test links omit
  collections and unrevealed cards before the result.

### Betting and pots

`app.utils.tablelogic/opening-states` takes ordered seats, a shared depth or
per-seat stacks, a vector of action codes, a starting pot and options.
`next-street-states` takes the previous state and the next action vector.
`derive-table-state` and `next-street` accept text for single-street replay.
The README lists the action notation.

- An omitted pot starts preflop with blinds. An explicit `pot`, including zero,
  starts on the flop with empty bets and action left of the button. Skipped
  streets add no chips or actions. A board without preflop history starts with
  zero chips unless a pot was supplied or the forced bets closed the action.
- Individual antes come out before blinds. For a big blind ante, post the live
  blind first and pay the ante from the remaining stack. A short big blind
  still requires a full blind to call while two or more seats can bet. A lone
  live stack acts only to match an outstanding wager or fold.
- Each state tracks stacks, wagers, folds, next actor, button and pot. The
  center stack shows `:collected-pot` from antes and earlier streets. Current
  wagers stay at the seats. `:pot` includes both and carries forward with
  remaining stacks and folds.
- Record each accepted action in `:history` with its seat and total street bet
  before returning unmatched chips. A call with nothing to match is a check.
  An invalid action leaves the last valid position with an `:error`. A started
  betting round must close before the next deal.
- A street's closing state records uncalled chips in `:returned`. Cumulative
  `:contributions` determine side pots. A starting pot or big blind ante goes
  into the main pot.
- `app.utils.resolution/settle` adds `:result` to the final step after a fold
  win or closed river. It credits winners and clears the pot. If live hands
  are unknown and no payouts were recorded, the pot stays on the table.
- Round replay arithmetic to 15 significant digits to protect minimum raises
  from floating-point noise. Show full amounts and cap each stack at 256 chip
  images.

### Replay and Test URLs

Editor memoizes the submitted hand’s timeline. `at=0` selects the opening
position. Each accepted action and board deal adds a step, including all-in
runouts. Clamp integers to the valid range. Missing or malformed indices and
new submissions select the end. Seeking preserves the full hand in the URL.

- `ActionHistory` shows each street’s new cards and actions. In Editor all rows
  remain visible. A heading selects the street opening and a tile selects the
  state after that action. The pending actor appears only at the end.
- The timeline stores one `:hole-cards` map. `table-state` omits folded seats
  and returns visible pairs or `[nil nil]` for hidden or unassigned hands.
  Rewinding restores earlier visibility. From the flop, `MadeHands` uses
  `app.utils.hand/best-hand` with visible pairs and the board. Labels reflect
  the best five cards in input order, even when the board plays.
- Test URL copies a link to `/`. `through-position` keeps the title, answer,
  settings, visible pairs, board and actions through the selected step. It
  excludes hidden, folded and absent hands, `at` and all later actions and
  deals. Opening a full hand with `at` on Test applies the same truncation.

### Table rendering

`Scenario` binds each stack callback to its seat. Both `PokerTable` layouts
position the same seats, bets and board. `PokerSeat` and `EquitySeat` share
`Seat`, `HoleCards` and `SeatIcon`. The replay seat displays remaining chips
and reports edits to the starting stack. `EditableStack` owns its draft and
focus. The equity seat selects a holding and shows its equity after calculation.
`TableCenter` and `Board` are shared by the replay and the board picker.
`card-img` uses the board sprite sheet for faces and `docs/blackback.svg` for backs.
