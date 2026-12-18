# Code style

Write source code and tests without explanatory comments or docstrings. Use names and control flow that make the behavior clear. Put implementation notes in `CLAUDE.md`.

Edit `README.md` only when the user explicitly requests a change to that file. Put user-facing examples there when requested.

Prefer React and Helix for UI state and effects. Let React Router manage navigation and URL updates. Use browser APIs directly for capabilities such as clipboard access.

Keep instructions and examples off the page. Use clear labels and show concise validation feedback only when input needs correction.

# Commits

Run `npm run release` before every commit, including documentation-only commits. Verify that both the CSS and JavaScript builds succeeded and include any resulting changes to tracked release files in the commit.
