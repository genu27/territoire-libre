@AGENTS.md

## Claude Code

- `AGENTS.md` is the single source of project rules, shared with other AI tools. Update it there, not here.
- Skills in `.claude/skills/`:
  - `nouvelle-fonction`: start here for any plan step or feature.
  - `tester-app`: build, run on emulator or phone, simulate GPS, take screenshots.
  - `construire-paquets`: build and check map packs.
  - `ajouter-couche`: add an optional layer with a recipe, without app development.
  - `textes-quebecois`: before writing or changing user-facing text.
- Versions go up in very small steps (0.1.0, 0.1.1), and every release needs a `CHANGELOG.md` entry: see "Versions and changelog" in `AGENTS.md`.
- Commit and pull request attribution is disabled in `.claude/settings.json`. Do not add it by hand.
