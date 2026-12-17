# Poker Study developer handoff

Reviewed December 4, 2026 at `cd2a770` on `main`. The repository contains a static, browser-based preflop range trainer. The central workflow is to build a spot in Create, copy its quiz link, reconstruct the strategy in Test, and inspect which hands account for the score.

## A spot you can replay

[Open the six-handed baseline quiz](https://poker-study.onrender.com/?strategy=0%2C10000%2C0%2C0%3AAA&actions=F-R3-C&tablesize=6&depth=80&title=Baseline%20six-max). This is the link copied from the deployed Creator during the walkthrough.

1. The table starts 80 BB deep. With `F-R3-C`, LJ folds, HJ raises to 3 BB, and CO calls. The display showed both contributors at 77 BB and a 7.5 BB pot including the blinds.
2. This scoring check used an incomplete preflop strategy. It assigned AA a 100% raise and left the other 168 hand classes unassigned, so their squares appeared blacked out. A complete preflop strategy specifies an action mix for every hand class, including a 100% fold for hands that always fold.
   Test opened with AA shown as a fold. Submitting immediately scored **0%** and listed AA under **Blunders**.
3. **Match Answer** changed the guess to raise, cleared the blunder, and scored **100%**. Reloading the copied link restored the original exercise.

On the live Creator, painting AKs with the default brush wrote a 25/25/25/25 mix into the URL. Submitting a solver range then replaced that painted strategy. With **by-suit?** off, entering `AA` in Raise produced the quiz above. With it on, entering `AsAh 1, AsAd 1, AsAc 1, AhAd 1, AhAc 1, AdAc 1` produced the same strategy. Omitting the weights or using a colon before the suit-specific weight produced `NaN` in the URL. A legacy quiz using `10000,0,0:AA` also loaded and matched the same raise-only answer.

## Where behavior lives

| Area | Entry points | Details that matter when making changes |
| --- | --- | --- |
| Routes and state | [core.cljs](src/main/app/core.cljs), [creator.cljs](src/main/app/components/creator.cljs), [rangetest.cljs](src/main/app/components/rangetest.cljs) | React Router mounts Create at `/create` and Test at `/`. Each page owns its state through Helix hooks. Creator edits the reference. Test decodes it into an answer and a separate guess. A bare Test URL starts all-fold, even though the router passes a built-in EP opening range that the component currently ignores. |
| Range model and sharing | [strategy.cljs](src/main/app/utils/strategy.cljs) | A strategy is an ordered map over 169 hand classes. An empty mix means the hand is absent. An explicit fold counts toward the range. The sum of a hand’s action weights determines its displayed height. Quiz initialization puts that weight on fold, and painting in Test preserves the hand’s height. |
| Action identity and rendering | [actions.cljs](src/main/app/styles/actions.cljs), [cardchart.cljs](src/main/app/components/cardchart.cljs), [theme.css](src/main/app/styles/theme.css) | The data-layer order is all-in, raise, call, fold. It determines both segment order and URL field order. Keep existing positions stable. Labels and color assignments live in `app.styles.actions`. |
| Table and controls | [tablelogic.cljs](src/main/app/utils/tablelogic.cljs), [pokertable.cljs](src/main/app/components/pokertable.cljs), [mixbuttons.cljs](src/main/app/components/mixbuttons.cljs) | Seat order depends on table size. Action replay derives bets, stacks, folded players and the next seat. Create supports 2–10 seats and a shared starting depth. In Test, selecting one or two action checkboxes determines the available preset pies, including all-in. |
| Scoring and feedback | [strategy.cljs](src/main/app/utils/strategy.cljs), [accreport.cljs](src/main/app/components/accreport.cljs) | Pairs have 6 combinations, suited hands 4, and offsuit hands 12. The per-hand error is half the sum of absolute action differences in combos. Accuracy uses the answer’s total combo count. The report lists errors of 2–5 combos as mistakes and over 5 as blunders. |

Shared links carry `strategy`, `actions`, `tablesize`, `depth`, and optionally `title`. Both routes also accept `preflop_actions` on input. The strategy encoder groups hands with identical mixes, abbreviates their ranges and stores percentages in hundredths of a percentage point. This makes `0,10000,0,0:AA` a compact reference for the example above.

## History and development

- The project began as poker notes in January 2025. The 13×13 grid (`e3cb80e`), drag painting (`c5ee9df`), and accuracy report (`734fc55`) mark its shift toward recall practice. Full scenario URLs (`f6e7f05`) made the exercise portable.
- Partial-range handling and scoring landed in `f5c88f8` and `380d60b`. The four-action refactor merged at `0aa4642`, followed by the checkbox presets (`ec4006b`) and CSS consolidation (`cd2a770`). The README still lists all-in presets and stack-size input as planned. Both exist today. Per-player stack depths and postflop study remain outside the current workflow.
- Use `npm run dev` for the ClojureScript and shadow-css watchers, browser app on port 8080 and CIDER/FlowStorm nREPL on port 9000. Use `npm run release` for the production CSS and JavaScript build. The served site and committed release artifacts live under `docs/`. See [CLAUDE.md](CLAUDE.md), [package.json](package.json), and the [release script](scripts/release.sh).
- This baseline covers source inspection and manual checks against Render. The checkout has no automated test suite. A local development build and production rebuild were outside this walkthrough. The gauge overlap and horizontal overflow were observed in the very narrow ChatGPT desktop browser side panel. The walkthrough did not assess the report at ordinary desktop widths.
