# Code style

Write source code and tests without explanatory comments or docstrings. Use names and control flow that make the behavior clear. Put user-facing examples in `README.md` and implementation notes in `CLAUDE.md`.

Prefer React and Helix for UI state and effects. Let React Router manage navigation and URL updates. Use browser APIs directly for capabilities such as clipboard access.

# Commits

Run `npm run release` before every commit, including documentation-only commits. Verify that both the CSS and JavaScript builds succeeded and include any resulting changes to tracked release files in the commit.
