---
name: ajouter-couche
description: Add, change or refresh an optional map layer (chemins, feux, habitats, campings...) in Territoire Libre by writing a recipe, without app development. Use when the user asks for a new data layer, or to update the data, colours or texts of an existing optional layer.
---

# Add an optional layer

A layer is one recipe, `outils/couches/<id>.toml`. The single engine, `outils/ajouter-couche.py`, builds every recipe: never write a script or app code for one layer. The only exception is a layer that must cross several sources: a `preparation` module called by the recipe (`portes.py` is the model, or `courbes.py` for a source read remotely), approved by the user. Use `outils/couches/chemins.toml` as the model. The catalogue format and size figures are in `docs/DONNEES.md`, "Couches facultatives".

## Steps

1. **Investigate.** Read the dataset's page on Données Québec: licence, format, coverage, date, update frequency, size. Open the file with `ogrinfo` and list the real values of the class field, with counts.
2. **Stop and tell the user** if the licence is not in the engine's allowed list, the source has no download, or the coverage is unclear. Never add a licence to the list without the user's agreement.
3. **Questions for the user:** which classes, which ones are hidden at first, and the estimated size on the phone.
4. **Write the recipe.** Add `incluse = true` only if the user wants the layer in every region by default, and it is small (`baux.toml` is the model). Texts follow the `textes-quebecois` skill. The warning says what the data does not know. One short sentence, or an empty text if nothing would be misread. No obvious advice. Never write that land is public, free or accessible.
   A computed layer also needs `methode`, the text of its "?" button: data, method, limits, exactly as the code does it.
5. **Build:** `outils/ajouter-couche.py <id>`. It stops on an unknown class, a missing object, broken accents, weak contrast or an oversized pack. Fix the recipe, never the check.
6. **Look at it** with the `tester-app` skill: light, dark and satellite, from the first zoom to 14, over coloured territory, and a tap on an object. Show the screenshots and sizes to the user, who approves them.
7. **Publish only when the user asks:** `outils/publier-paquets.py --couches --essai`, then without `--essai`. The layer then appears in installed apps without a new version. It is one file on GitHub, its recueil, whatever the number of regions.
8. Add the source to `docs/DONNEES.md`, `NOTICE` and `README.md`.

## Rules

- An optional layer never affects the banner, the land status or the territory layers.
- Never gatekeep public data: do not drop a class or objects because they seem sensitive. See rule 7 in `AGENTS.md`.
- Never renumber or reuse a class `valeur`, and never rename an `id`: installed packs and saved switches depend on them. Add new values at the end.
- The app knows a closed vocabulary (line, area or point, and a few patterns). It ignores a layer that uses anything else. A new pattern needs an app version.
- Without an argument, `outils/ajouter-couche.py` only rewrites `catalogue.json` and the recueils, identical if no pack changed: enough for a change of text or colour. The region packs must still be in `donnees/paquets`.
