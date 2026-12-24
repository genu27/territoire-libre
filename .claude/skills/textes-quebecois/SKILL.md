---
name: textes-quebecois
description: Terminology, tone and typography for all user-facing French text in Territoire Libre, following Québec (OQLF) usage. Use before writing or changing strings.xml, notifications, error messages, the README or release notes.
---

# Québec French text

Reference: the OQLF's Grand dictionnaire terminologique and Banque de dépannage linguistique (`https://vitrinelinguistique.oqlf.gouv.qc.ca`). Check there when unsure of a term.

## Tone

Formal, neutral and short. Use "vous". Buttons are infinitives ("Télécharger", "Annuler"). Errors say what happened, then what to do: "Espace insuffisant. Libérez 240 Mo, puis réessayez." No exclamation marks, humour or emoji.

## Terms

| Use | Avoid |
|---|---|
| point d'intérêt | POI, waypoint |
| groupe | dossier, folder |
| téléchargement, télécharger | download |
| importer, exporter | uploader |
| paramètres | settings, préférences |
| imagerie satellite | vue satellite |
| carte standard | carte normale |
| mise à jour | update |
| réseau Wi-Fi, données cellulaires | données mobiles |
| hors ligne | offline |
| position | localisation, for the GPS point |
| relèvement | bearing, cap |
| territoire public, terres du domaine de l'État | terres de la Couronne |
| zec, pourvoirie, réserve faunique | translated or invented names |

Government categories (vocations, land types) keep the exact wording of the source.

## Typography

- Non-breaking space before `:`, `%`, `$` and units, and inside « ». No space before `;`, `!` or `?`.
- Decimal comma and non-breaking space for thousands: `1 234,5 km`.
- Units: `m`, `km`, `Mo`, `Go`. Time: `14 h 30`. Date: `24 décembre 2026`.
- Capital only on the first word of titles and buttons. Keep accents on capitals: `À propos`, `Île`.
- West is `O`, not `W`.
- In `strings.xml`, escape apostrophes (`\'`), use `\u00A0` for non-breaking spaces and `plurals` for quantities. In French, 0 and 1 are singular.
