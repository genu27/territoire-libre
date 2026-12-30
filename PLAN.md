# Territoire Libre: plan

The app is shown to users as "TLQC" under its icon and "TLQC - Territoire Libre du Québec" elsewhere (chosen 2026-12-25). The project keeps the name Territoire Libre.

## Context

Build a small, professional Android app in Québec French. It shows public land on an offline map of all Québec, locates the user by GPS, tells them what kind of land they are on, and manages waypoints (points d'intérêt). The network is used only to download map packs and, optionally, to check for new data.

The user has never built an Android app and tests on a Mac (emulator and USB phone). **This plan is meant to be executed by a separate AI session, starting at step 1.**

### Progress

Step 0 (project documents and git setup) is done. Tick each step here in the same commit that completes it.

- [x] Step 0
- [x] Step 1
- [x] Step 2
- [x] Step 3
- [x] Step 4
- [x] Step 5
- [x] Step 6
- [x] Step 7
- [x] Step 8
- [x] Step 9
- [x] Step 10
- [x] Step 11
- [x] Step 12
- [x] Step 13
- [x] Step 14
- [x] Step 15
- [x] Step 16
- [x] Step 17
- [x] Step 18
- [x] Step 19
- [x] Step 20
- [x] Step 21
- [x] Step 22
- [x] Step 23
- [x] Step 24
- [x] Step 25
- [x] Step 26
- [x] Step 27
- [x] Step 28
- [x] Step 29
- [x] Step 30
- [x] Step 31
- [x] Step 32
- [x] Step 33
- [x] Step 34
- [x] Step 35
- [x] Step 36
- [x] Step 37
- [x] Step 38
- [x] Step 39
- [x] Step 40
- [x] Step 41
- [x] Step 42
- [x] Step 43
- [x] Step 44
- [x] Step 45
- [x] Step 46
- [x] Step 47

Each completed step is pushed to GitHub automatically after the checks in `AGENTS.md`, section "Automatic push". Releases and map packs still need the user's approval.

## Decisions made with the user

| Topic | Decision |
|---|---|
| Satellite | Open Sentinel-2 imagery (ESA WorldCover 2021), never the government files (404 GB, false-colour infrared) |
| Overlay | PATP coloured by vocation, plus a separate TRQ layer (zecs, pourvoiries, réserves, parcs) |
| Hosting | GitHub Releases on `github.com/genu27/territoire-libre` (public, exists, empty, branch `main`) |
| Setup screen | One checkbox per region, none checked at first (changed 2026-12-25, at the user's request: all of Québec is over 5 GB), one "Imagerie satellite" switch, live space needed on the device. No download sizes, except in the mobile-data warning and the update offer (2026-12-25) |
| Base map | No contour lines |
| Export | Waypoints in GPX: one, one group, or all. Zones in KML or GeoJSON (2026-12-25), because GPX has no areas |
| Extras | Dark theme, distance and bearing, tap to identify, on-screen status of the current position |
| Distribution | APK; test on emulator and phone |
| Versions | Very small increments during development: 0.1.0, 0.1.1, 0.1.2, and so on. Every release has a changelog entry. See "Versions and changelog" |
| Licence | Apache-2.0 with `NOTICE`, credited to "Territoire Libre – les contributeurs du projet" |
| Commits | One per feature, no Claude attribution or co-author line, authored as `genu27` with the GitHub no-reply address |

## Data: verified facts

| Source | Use | Facts |
|---|---|---|
| **PATP** (MRNF, CC BY 4.0) `https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Local/PATP/SHP/PATP_Affectation.zip` | Coloured overlay | 100 MB, dated 2024-03-27. 7,874 polygons and 590 points. EPSG:32198. Server returns `ETag` and `Last-Modified` |
| **STF** (MRNF, CC BY) `https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/LIM_TERRITOIRE_FOREST_PUBLIC/STF/STF_GPKG.zip` | Public/private status | 264 MB, dated 2026-12-09. `DOMANIALIT` is `PU` (public), `PR` (private) or `PP` (mixed lot). 11 of 12 test points across Québec returned a value |
| **TRQ** (MRNF) `https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/TRQ/FGDB/TRQ.gdb.zip` | Zecs, pourvoiries, réserves, parcs | 34 MB, dated 2026-10-15. 17 categories |
| **SDA 1/100 000** (CC BY 4.0) `https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/SDA_100k/FGDB/BDAT(adm).gdb.zip` | Outlines of the 17 regions | 29 MB |
| **Protomaps** daily build `https://build.protomaps.com/AAAAMMJJ.pmtiles` | Vector base map | OpenStreetMap, ODbL. Extracted by range requests, never downloaded whole |
| **Earth Genome Sentinel-2 mosaics** `https://data.source.coop/earthgenome/sentinel2-temporal-mosaics/{MGRS}_2023-01-01_2024-01-01/TCI.tif`, catalogue `https://stac.earthgenome.org` | Rejected in step 13 | CC BY 4.0, natural colour, 10 m source, cloud-optimized GeoTIFF in EPSG:3857. 343 scenes cover Québec for each of 2022 and 2023, about 200 to 370 MB each |
| **ESA WorldCover 2021 Sentinel-2 composite** `https://esa-worldcover-s2.s3.eu-central-1.amazonaws.com/rgbnir/2021/` | Satellite | CC BY 4.0. Public bucket, 285 one-degree GeoTIFFs (138 GB) touch the regions. Chosen in step 13 for all of Québec |

### Traps

- **PATP text is CP850**, not Latin-1 or UTF-8 (LDID `0x1d`, no `.cpg`). Confirm that `résiduelle` and `forêt` decode correctly.
- **PATP is not a public/private map.** Nord-du-Québec is almost absent, and private land is marked only in region 01. Regions 06, 13 and 16 have no records. Never infer "private" from missing PATP. Use STF.
- PATP `SUPERFICIE` is 0 for 964 polygons: compute area from geometry. One `UUID` is duplicated: do not use it as a key. Draw the 590 points too, and exclude `VOCATION = 'Privé'` from the public overlay.
- The Nord-du-Québec PATP web services are consultation drafts. Do not use them.
- **Do not use EOX Sentinel-2 cloudless.** The 2016 layer has thick cloud streaks over Outaouais, Mauricie and the north, 2017 is blank over Québec, and 2018 onward is non-commercial.
- **Earth Genome is a yearly median.** Samples in Outaouais and further north in the forest zone were clear, with forest roads visible, but a Nunavik scene had snow and ice, and some scenes show colour seams. Step 13 compared all of Québec: 2023 has a large snowy area over Côte-Nord and central Nord-du-Québec, 2022 is worse, and WorldCover 2021 is nearly free of snow and seams with the same detail. WorldCover is used everywhere.
- Confirm TRQ and STF field names with `ogrinfo`: the names above for STF and TRQ come from the web service.

### Sizes

Measured in step 4 for three regions, with a projection for all Québec (about 2.3 GB to download, 3 GB installed): see `docs/DONNEES.md`. The estimates below came first.

- Satellite to zoom 14 as WebP (raised from 13 on 2026-12-24, at the user's request: roads and shorelines are visibly sharper). About three times the size of zoom 13. Nord-du-Québec stays at zoom 13, because of GitHub's file limit.
- Base map: roughly 0.6 to 1 GB before the compression below. Mauricie about 38 MB. Cap Nord-du-Québec at zoom 13.
- Territory layers: not measured.

The app always shows exact sizes from the manifest, never these estimates.

## Architecture

### App

Kotlin, Jetpack Compose, one Gradle module, `minSdk 26`, package `ca.territoirelibre.app`.

Versions current on 2026-12-24: MapLibre Android 13.8.1, AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2026.12.00, Room 2.8.5, WorkManager 2.12.0, DataStore 1.3.0, KSP 2.3.16. Check mutual compatibility, then pin them in `gradle/libs.versions.toml`.

**Allowed dependencies:** those above plus AndroidX core and activity, and `org.tukaani:xz`. Use platform `LocationManager` (not Play Services), `HttpURLConnection`, the SAX parser (GPX and KML), `JsonReader` (GeoJSON) and `org.json`. No dependency injection framework, analytics, crash reporting or accounts.

```
app/src/main/java/ca/territoirelibre/app/
  geo/         coordinates, projection, vector tiles, distance; depends on nothing
  territoire/  codes, colours and names of the government data; depends on nothing
  carte/       map, layers, style, attribution, state of the map screen
  position/    GPS, compass
  statut/      tile lookup, status rules, banner and place sheet
  recherche/   search by name or coordinates
  points/      Room entities, list, groups, drawn zones; GPX, KML and GeoJSON in fichiers/
  donnees/     manifest, download, installation, update check
  parametres/  DataStore and screen
  conditions/  first-launch notice, limited screen after a refusal
  ui/          theme, shared components
outils/        pack-building scripts (Python and shell)
```

### Map storage

Settled in step 3; measurements and reasons are in `docs/DONNEES.md`.

**Vector layers: local MBTiles files read by the app.** `base.mbtiles` and `territoire.mbtiles`. Each downloaded region pack is a small MBTiles file whose tiles are merged into the matching file, then deleted. `MagasinTuiles` reads and writes them, and MapLibre receives the tiles through `CustomVectorSource`.

- One source per file whatever the number of regions, so few style layers and good performance.
- A border tile is stored once, so there are no seams or double-drawn transparent fills.
- An extra column holds a region bitmask. Removing a region clears its bit and deletes tiles with no bits left, then frees the space.
- MBTiles rows are TMS (Y is flipped).

- Never open these files with MapLibre's `mbtiles://` source: it stopped the app in three of four tests when a region was added while the map was displayed.

**Optional layers: one MBTiles file per layer** (`facultative-<id>.mbtiles`), with the same merge, region bitmask and removal.

**Satellite: one PMTiles file per region** (`pmtiles://file://`), because `CustomVectorSource` only accepts vector tiles. Installing means renaming a verified file, and removing means deleting it. Each region adds a single raster layer. Put the version in the file name, because MapLibre remembers the header of a path it has already opened.

### Pack building (`outils/`)

1. Convert SDA, PATP, TRQ and STF to EPSG:4326 with GDAL; keep only the needed attributes; repair invalid geometry.
2. Build all-Québec territory tiles with tippecanoe to zoom 13: layers `patp`, `patp_points`, `trq`, `tenure`. Disable feature dropping and simplification at the maximum zoom, because the status lookup uses those tiles.
3. Extract the base map with `pmtiles extract --region`, then `tile-join` to drop unused layers and write MBTiles.
4. Build satellite tiles from the GeoTIFFs with GDAL, a few squares at a time, deleting each source after use. This reads about 138 GB **once, on the build Mac only**; users never download it. Make it resumable and keep the finished packs.
5. Cut each layer by region: keep tiles that intersect the region's land outline, not its offshore area.
6. Compress as described below, then write `manifest.json`: schema version; per pack URL, download size, installed size, SHA-256 and version; per source date and SHA-256.

Publish to a fixed release tag `donnees`. Pack names include their version; only `manifest.json` is overwritten. Each file must stay under 2 GiB. App APKs use separate `vX.Y.Z` releases.

### Compression

Applies to every file downloaded from GitHub, and to the app itself.

| File | Method |
|---|---|
| Satellite | WebP, `method=6`, brightened first (gamma 0.6), quality 80. Chosen by the user from a side-by-side comparison. No outer compression: `xz` gained nothing in testing |
| Base map | Keep only the layers, attributes and languages the style uses (`name`, `name:fr`). Measured gain: 4 to 18%. `landuse` was 65% of the raw bytes in the sample, so simplify it further and check the result |
| Base and territory packs | Store tiles **uncompressed** in the pack and compress the whole file with `xz` (preset 9e, 8 MiB dictionary: same size as 64 MiB, and phones need only 9 MB of memory to decompress). On samples this was 15 to 43% smaller than normal per-tile gzip. The app decompresses, then stores each tile with gzip, so the installed size stays small too |
| Territory data | Short numeric codes for vocation, category and tenure, with text labels in the app. No unused attributes |
| Identical tiles | Vector: not deduplicated, the gain was only 0.2% in the step 3 sample. Satellite: PMTiles does it by itself |
| `manifest.json` | Minified |
| APK | R8 full mode, resource shrinking, separate arm64 and armv7 APKs, vector icons, only the font glyphs needed |
| Repository | SVG sources, optimized PNG screenshots, no data packs or raw data in git |

- Compression must never degrade what the status lookup relies on: no extra simplification of territory boundaries at zoom 13.
- `xz` needs one small extra dependency, `org.tukaani:xz` 1.13 (about 170 KB, pure Java). Decompress as a stream with a memory limit, and verify the SHA-256 first.
- The setup screen shows only the space used once installed. Free-space checks include the temporary file.
- Record the before and after size of each stage in `docs/DONNEES.md`.

### Detecting government updates

A weekly GitHub Actions job compares `ETag`/`Last-Modified` for five sources: PATP, TRQ, STF, the property assessment roll and the official place names. If they changed, it downloads the file and compares SHA-256. If the content really changed, it rebuilds only the territory packs and updates the manifest. The app compares the manifest with its installed version.

The phone does not check the government file itself, because it could not use the raw file until packs are rebuilt. GitHub disables scheduled jobs after 60 days without repository activity: document this and how to re-enable it.

### Status of the current position

Read the zoom 13 territory tile at the position directly from SQLite, decode it and test point in polygon. The same code serves tap-to-identify. It must not depend on what is drawn on screen.

| Condition, in order | Text shown |
|---|---|
| Region not installed | Données non installées |
| Outside Québec | Hors Québec |
| In a TRQ area | Category and name, e.g. "Zec du Lac-au-Sable" |
| STF `PR` modes 26 or 36, or `PU` mode 96 | Terre de catégorie I |
| STF `PU`, modes 90 or 93 | Réserve ou établissement indien |
| STF `PU`, modes 91, 92, 94 or 95 | Terrain fédéral |
| STF `PR` otherwise | Terrain privé |
| STF `PP` | Statut indéterminé (lot mixte) |
| STF `PU`, water (modes 52 or 99) | Plan d'eau public |
| STF `PU`, park or protected area | Territoire public protégé |
| STF `PU`, modes 30, 41, 51 or 60 | Terrain public attribué à un organisme |
| STF `PU`, other listed modes | Territoire public libre |
| STF `PU`, unlisted mode | Statut inconnu |
| No match | Statut inconnu |

- STF codes federal land, Indian reserves and category IA land as `PU`: never show "libre" from `PU` alone. The protected modes and all tile codes are listed in `docs/DONNEES.md`.
- For a TRQ area, read its rights (`d`): a zec may cover salmon fishing only.
- "Hors Québec" means the tile exists but its `regions` layer has no polygon at the position. If the tile itself is missing, the app cannot tell a region that is not installed from a place outside Québec: it needs simplified region outlines, bundled in the APK.
- If TRQ and private land overlap, show both. Show the PATP vocation as a second line, and highlight "Protection stricte".
- If a boundary lies within the GPS accuracy radius, add "Limite à proximité".
- State in the app that the information is indicative and has no legal value.

### Waypoints

- `groupe(id, nom, couleur, visible)` and `point(id, nom, note, latitude, longitude, altitude?, creeLe, groupeId?, icone?)`. Deleting a group asks whether to delete its points or move them to "Sans groupe".
- Create by long-press on the map or from the current position. The point is saved at once, then completed in optional steps (2026-12-26, step 34).
- **Drag a point** (requested 2026-12-26, step 34): hold it, then drag. Saved on release, with "Annuler" to put it back, altitude included.
- **Move an existing point farther** (approved 2026-12-24, step 10): from its card or form, choose the new place on the map or use the current position. Show the new coordinates, and change nothing until the user confirms; cancelling keeps the old place. Name, note, group and creation date stay the same. Clear the altitude, which belonged to the old place.
- GPX 1.1: name in `<name>`, note in `<desc>`, group in `<type>`, icon in `<sym>`. Import one or many through the system file picker or "Ouvrir avec"; preview the count; skip exact duplicates. Reject malformed files with a clear message, and disable external entities.
- Export to a file or the share sheet.
- **Local backup copy** (approved 2026-12-24, step 11): Android deletes a corrupted database file, which would lose every point. Keep a recent copy of points and groups in the app's private storage, refreshed after changes. If the database is corrupted, restore the copy and tell the user. Never replace a good copy with an empty or damaged one, and never send it off the device. It does not protect against uninstalling the app: only a GPX export does.

## Design

- Sober institutional style: white or near-black surfaces, one deep blue accent, system font, thin dividers, no gradients or decorative motion. Contrast at least 4.5:1, touch targets at least 48 dp, TalkBack labels, usable at 200% font size.
- The map fills the screen. Status banner on top; buttons for position, layers, points and settings at bottom right, and search alone at bottom left.
- **Status banner:** closed, one line with the place, a tree whose colour gives the kind of land, and a `((•))` symbol for GPS quality. Open, an information sheet: coordinates, accuracy, vocation, zone and buttons. Colours and reasons are in `AGENTS.md`.
- PATP colours follow the government legend: Utilisation multiple `#FBDD7A`, multiple modulée `#CFB7A6`, prioritaire `#C085DB`, spécifique `#ED6262`, Protection `#FFAA00`, Protection stricte `#B3C77E`, différée `#7CBDDE`. "Projetée" variants use the same colour with a dashed outline. TRQ uses outlines and hatching so both layers stay readable.
- **Logo:** the tree of the status banner, alone, with relief, on a blue gradient (2026-12-25). It is the only decorative image in the app. Draw original SVG, convert to vector drawables, and provide adaptive and monochrome icons.
- **Not official:** never use the Québec government logo or signature. "À propos" and the README state "Application indépendante, non affiliée au gouvernement du Québec".
- **Progress:** shown in the region list itself, never on another screen (2026-12-25): beside each name, a ring in the accent colour that fills with the real percentage, then disappears: the checked box on the left is enough. The overall percentage is at the bottom, without byte counts; steps "Téléchargement", "Vérification", "Installation". No fake progress.
- **Language:** Québec French following OQLF usage. All text in `strings.xml`. Always credit MRNF, OpenStreetMap, Protomaps, ESA WorldCover and Copernicus Sentinel.

## Git setup

Already applied in the original working copy. Repeat it in any new clone, because git does not copy these settings. The global git identity of the build machine must not reach this public repository.

```sh
git config user.name "genu27"
git config user.email "373296425+genu27@users.noreply.github.com"
git config core.sshCommand "ssh -o IdentitiesOnly=yes -i ~/.ssh/genu27-id_ed25519"
```

Before the first push, check `git log --format='%an <%ae>'`. Keep personal names, emails and absolute local paths out of committed files.

## Versions and changelog

First public release: 0.1.11, on 2026-12-25. Newer versions are developed on their own branch: see "Branches" in `AGENTS.md`.

- While the app is in development, raise only the last number: 0.1.0, 0.1.1, 0.1.2, and so on. After 0.1.9 comes 0.1.10. Move to 0.2.0 or 1.0.0 only when the user asks.
- Raise the version in the commit that completes a step or fix that changes the app. Changes limited to documents or scripts do not raise it.
- In `app/build.gradle.kts`, change `versionName` and add 1 to `versionCode` together. Android refuses an update whose `versionCode` is lower than the installed one.
- Every release needs an entry in `CHANGELOG.md`, written in Québec French for users: version, date, then what was added, changed and fixed. Create the file with the first release, and use the same text for the GitHub release notes.
- Map packs have their own versions, separate from the app's.

## Steps, one commit each

0. **Project documents** and git setup. Done.
1. **Dev environment.** `brew install gdal tippecanoe pmtiles gh` and `brew install --cask android-commandlinetools`. With `sdkmanager`: platform-tools, emulator, a platform, build-tools and an arm64 image such as `system-images;android-37.0;google_apis;arm64-v8a`. Java 21 is already in Homebrew, but macOS does not register it: set `JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`. Add `outils/installer-env.sh` and `outils/emulateur.sh`.
2. **App skeleton:** Gradle wrapper, theme (light and dark), navigation, empty map screen.
3. **Offline map proof:** one small region in MBTiles, displayed in airplane mode with fonts and icons bundled in the APK. Also test merging while the map is open. Decide between MBTiles and the fallback, and record it in `AGENTS.md`.
4. **Pack building:** scripts, compression and manifest, tested on Mauricie (04), Lanaudière (14) and Montérégie (16), then served locally. Also compare satellite sources on one Nunavik scene. Report the measured sizes to the user before building all regions.
5. **Setup screen and downloads:** region checkboxes, satellite switch, sizes, free-space check, mobile-data warning, resume, SHA-256 check, cancel.
6. **Map layers:** standard/satellite selector, PATP and TRQ toggles, legend. Also handle Nord-du-Québec, whose base tiles stop at zoom 13: `CustomVectorSource` asks for zooms 14 and 15 and may draw nothing there. Test it, and if needed derive the missing tile from its zoom 13 ancestor.
7. **GPS position:** accuracy circle, recentre, clear handling of refused permission or disabled GPS.
8. **Status banner and tap to identify.**
9. **Waypoints and groups:** create, edit, delete, show/hide by group.
10. **Distance and bearing** from the current position, and **moving an existing waypoint**. Rules for moving are in "Waypoints".
11. **GPX import and export, and a local backup copy of the waypoints.** Backup rules are in "Waypoints".
12. **Settings and update check.** Settings: one line for the maps (regions and space used), which opens the single screen where they are downloaded and removed (2026-12-25), satellite, theme, overlay opacity, coordinate format, keep screen on, Wi-Fi only, check for updates. The update dialog offers "Télécharger", "Plus tard" and the checkbox "Ne plus demander", which is reversible in settings.
13. **Publishing:** all 17 regions, GitHub Release with its `CHANGELOG.md` entry, weekly job, signed APK. **Ask the user** to sign in to `gh` as `genu27` (`gh auth login`), since the SSH key alone cannot create releases, and to approve the first public release. The signing key stays outside git and the user must back it up.
14. **Logo and final README** in French, with real screenshots, setup, phone installation, data sources, limits and licence.
15. **Approved 2026-12-24, before the first release.** The map follows the position, on by default, until the user drags it. The open banner outlines the zec, park, reserve or land-use zone, with a button to see all of it. A search button accepts coordinates, and place names later. Coordinates can be copied. Each land use and territory type can be hidden from the map.
16. **Approved 2026-12-24, before the first release.** The app tells the user when a newer version of itself exists, during the existing update check, and opens its GitHub page.
17. **Requested 2026-12-25.** Public or private land drawn on the map, from the STF data (`tenure`), because PATP colours do not show it. Reuse the rules of `statutTenure`, never draw "libre" from `PU` alone, and account for zecs and parks, where "libre" is not shown. The installed packs only have `tenure` at zoom 13: for lower zooms, add a simplified version and measure the pack size. Options are in `docs/REFLEXIONS.md`, section 2.1.
18. **Requested 2026-12-25.** The first launch opens the map, not the download screen, with a card inviting the user to download regions. A simplified base map bundled in the app is shown wherever no region is installed, instead of grey.
19. **Requested 2026-12-25.** The territory layers cover all of Québec from afar, whatever regions are installed, from a simplified copy bundled in the app. Up close, a notice names the missing region and offers its download.
20. **Approved 2026-12-25.** A beam on the blue dot shows where the top of the screen points, from the device's own sensors, corrected to true north. It widens when the compass is less reliable, and disappears when it is unusable or when the position is old or approximate.
21. **Requested 2026-12-25.** The map opens zoomed in on the user's position instead of all of Québec. Location access is requested once, at the first opening.
22. **Requested 2026-12-25.** Optional "Propriétés municipales" layer, off by default: one point per property, from the property assessment roll. Parks and playgrounds as plain dots, without a pictogram, and woodlots or undeveloped land of 1 ha or more as pale dots with their own switch, off by default. No boundaries exist, so the banner and the land status never use it.
23. **Requested 2026-12-25.** A notice at the first opening, over the map and before the location request, states the limits of the data. The user accepts or refuses. After a refusal, the app shows only the simplified map bundled in it, without layers or downloaded maps, the position if allowed, a way to read the notice again, and the export of existing waypoints. Done.
24. **Requested 2026-12-25.** Catalogue of optional layers: a new layer is a recipe, not app development. One engine builds the packs, `catalogue.json` describes the layers, and the app draws lines, areas or points from it, with a legend, switches and a sheet. Chosen in "Cartes hors ligne", downloaded for every installed region. First layer: chemins multiusages. Not included: a weekly rebuild of these layers, and layers imported by the user.
25. **Requested 2026-12-25.** "Baux de villégiature et d'abri sommaire": leases of public land for a cabin or a forest shelter, one point per lease, with two switches. A default layer: it comes with every region and is visible at first. Built as a recipe marked `incluse`, so its monthly update weighs under 1 MB per region instead of a whole territory pack.
26. **Requested 2026-12-25.** Zones drawn on the map as polygons, one corner per tap, never freehand or fixed shapes. Named, with a note, area and perimeter, in the same groups as the waypoints, with an optional colour of their own. The outline can be edited later. Import and export in KML and GeoJSON. Not included, at the user's choice: the share of public and private land in a zone, which is a later step. Also left out: walking an outline with the GPS, lines and KMZ files.
27. **Requested 2026-12-25.** Zone corners are dragged with the finger, instead of a tap on the corner then on its new place. The map button for waypoints opens a menu beside it: add a waypoint, draw a zone (polygon icon with visible corners) or see the list.
28. **Requested 2026-12-25.** The waypoint and zone button widens to the left into one connected bar of three icons, instead of opening a separate menu. While a zone is drawn, its line and corners are finer.
29. **Requested 2026-12-25.** Search by name: official place names (lakes, rivers, municipalities, townships, unorganized territories and more), the zecs, parks, reserves and outfitters of the TRQ, and the user's own waypoints and zones. The names are bundled in the app, so all of Québec can be searched offline. A territory found by name is outlined and shown whole. The sheet of a place also gives its municipality or unorganized territory, and a lake or river, tapped or under the user's position, shows its name instead of the land status. Not included: streets and addresses.
30. **Requested 2026-12-26.** The improvements of `docs/REVUE-CODE.md`, one commit per lot: fix the defects found (B1 to B6), compare the codes shared by Python and Kotlin, check the package dependencies and run the checks on GitHub, then split `EcranCarte`, `VueCarte`, the sheet of a place and the shared components. What the app does stays the same, apart from the fixes. Left out, as the review itself advises: a third kind of user object, the list of layers in the manifest, a separate file for the update check, and the tests on a device, which need new libraries.
31. **Requested 2026-12-26.** The improvements of `docs/PERFORMANCE.md`: P1 to P3 (compass and position no longer redraw the map needlessly), M1 and M2 (place names loaded only on water), M3 and T2 (land use merged at low zooms), T1 (compressed map library). P4 (frame rate limit) was tried and dropped, because it made panning less smooth. Left out, as the document itself advises: P5 and P6, which need measurements on a real phone first, and M4, which is not a priority.
32. **Requested 2026-12-26.** "Portes d'entrée" (idea J1 of `docs/REMUE-MENINGES-2.md`): an optional layer that marks where a road or track enters free public land without crossing private land, from the RQTT, the STF and the TRQ. Icon chosen by the user: a tree in a round marker whose point shows the side of the public land. The texts say that the road leads there, never that access is allowed.
33. **Requested 2026-12-26.** Icons for waypoints: 143 icons in eleven categories, each with its own marker shape, drawn for this app and reviewed by the user. Chosen in the waypoint form from a grid by category, with a search field that also knows common words. Shown on the map, in the list and in the sheet, in the group's colour. Kept in the backup copy and in GPX (`<sym>`). Not included: fields of their own per type of waypoint, icons for zones, and icons on the optional layers.
34. **Requested 2026-12-26.** Adding a waypoint without leaving the map: it is saved at once, then a panel at the bottom asks for the name, the icon and the group, one small step at a time. Also: a waypoint is moved by holding and dragging it, with an undo; overlapping waypoints open a list at the bottom; and each icon category gets its own colour, the group's colour being kept for the plain pin.
35. **Requested 2026-12-26.** "Sentiers de motoneige" and "Sentiers de quad" (idea 2 of `docs/IDEES-COUCHES.md`): two optional layers from the RQTT, as recipes, without app development. Snowmobile trails by network (Trans-Québec, regional, local), quad trails by season.
36. **Requested 2026-12-26.** Civic numbers on the base map, from zoom 16: OpenStreetMap's, completed by the property assessment roll where it has none. Not included: address search, and other data from the roll.
37. **Requested 2026-12-26.** Search history: the last five choices when the search opens, matching ones before the other results, and a full page by date, opened by the clock button of the search bar, where one or all can be removed. Kept on the phone only.
38. **Requested 2026-12-27.** Performance modes in the settings, chosen in a dialog: "Performance élevée" (position every second, smoother beam), "Normal" (as before) and "Économie d'énergie" (position every 30 seconds, or 10 in a vehicle, no beam, map limited to 30 images per second). The boundary warning allows for the distance covered between two positions. Done. Still to measure: the battery on a real phone (`docs/PERFORMANCE.md`, section 7).
39. **Requested 2026-12-27** (issue 179). What is new after an app update: at most three changes, shown once when the map is free, never after a new installation. The last ten versions can be read offline from "À propos". The text comes from `CHANGELOG.md`, copied by Gradle, which refuses to build a release without an entry for its version.
40. **Requested 2026-12-27.** Security fixes for files received from other apps: limits on bytes, depth, values and corners while a file is read, a reading that can be cancelled and stops after a minute, and zone notes exported to KML as inert text. Done.
41. **Requested 2026-12-27.** Four optional layers from ideas 45, 46, 48 and 51 of `docs/IDEES-COUCHES.md`: "Vieilles forêts et forêts rares", "Chablis récents" (last ten years), "Type de forêt" (three classes, with its size reduced) and "Tourbières". Downloaded as a single entry, "Forêts et tourbières".
42. **Requested 2026-12-27.** Shorter layers menu: one line per layer, sorted by family, and a page per layer with its legend and types. Land status and land use become a single choice.
43. **Requested 2026-12-27.** Mountains on the base map, with an icon, a name and a height, visible from farther away when they stand alone. OpenStreetMap's peaks, completed by the official place names; a missing height comes from the Canadian terrain model and is marked approximate. Tapping one opens a sheet headed by its name and a mountain icon, with the land status right under it.
44. **Requested 2026-12-27.** "Courbes de niveau": an optional layer with a line every 20 m and a thicker one, with its height, every 100 m. Computed from the Canadian terrain model (MRDEM), under the Open Government Licence – Canada, approved by the user. The base map keeps no contour lines.
45. **Requested 2026-12-27.** Favourites in the layers menu: a star pins a layer to a "Favoris" section at the top, whatever its family, and handles set their order. A line in the settings opens the layers menu on the map.
46. **Requested 2026-12-27.** "Faune (expérimental)": ten optional layers showing where a mammal is likely to live, year-round, so that people can see, photograph or hunt it: orignal, cerf de Virginie, lièvre d'Amérique, ours noir, renard roux, raton laveur, marmotte, lapin à queue blanche, coyote and loup. All ship together in 0.1.37. Computed on the Mac from the ecoforest map, the terrain model, the official range maps, the deer winter yards and the number of houses nearby, with one documented model per animal, based on published studies. Two shades per animal, "bon" and "excellent", one colour and one switch each, all off at first, several at once. A "?" on every computed layer explains its data and method. Southern Québec only. No legal advice about hunting. No birds yet.
47. **Requested 2026-12-28.** "Réseau cellulaire": two optional layers downloaded as one entry, from open data only. "Couverture cellulaire (9-1-1)" comes from the 9-1-1 service map of Québec. "Couverture LTE et 5G" comes from the Atlas of Canada (CRTC data, 2024), hidden at first. Not included: signal strength, because Québec's map is not open data, and antennas, dropped by the user.
48. **Requested 2026-12-28.** "Sentiers": a switch that makes the paths of the base map stand out, with their name along the line. On a named trail, or when one is tapped, its name heads the banner and the sheet with a hiker icon, and the land status stays right under it. OpenStreetMap only, already in the base map: no download. Not included for now: the Sépaq trails (CC BY 4.0).
49. **Requested 2026-12-28.** "Mycologie (expérimental)": one optional layer per researched edible mushroom, those that grow on trees included, showing large zones whose forest suits it, built with one documented model per mushroom. The season is in the description only: the map does not depend on the date. Open data only: ecoforest map, burned areas of Canada, climate normals. Common name first, Latin name paler in parentheses, and a "?" for each, which also says how the zones compare with real finds. Mushroom icons for the user's own points, in their own category. Southern Québec only. The map identifies no mushroom. Possible improvements are listed in `docs/IDEES-COUCHES.md`, section 28. **Done 2026-12-29.**
50. **Requested 2026-12-29.** Far fewer files on GitHub: the region packs of an optional layer are published end to end in a single file, and the app downloads only the slice of each region wanted. Same downloads and same space on the phone. From 868 files to 125. Released in 0.1.41, which is needed to download the optional layers: the old per-region packs were deleted. **Done 2026-12-29.**
51. **Requested 2026-12-29.** "Fruits sauvages (expérimental)": one optional layer per wild fruit, in the manner of the wildlife and mushroom layers, showing large zones whose habitat suits it, in two shades, and small spots that such averages hide: recent cuts and burns, rock, bogs, edges of fields and of every road. Where each plant grows is learned from 28,398 government plots, then corrected for the light its fruit needs, from published studies. The season is in the description only. Open data only. A "?" for each, whose figures come from a measurement file, never typed by hand. A fruit is kept only if people report it in its places more often than plants in general: strawberry, elderberry, lingonberry and grape were removed. Fruit icons for the user's own points, in their own category. Southern Québec only. The map identifies no plant and never says that a fruit is present. Possible improvements are listed in `docs/IDEES-COUCHES.md`, section 29. **Done 2026-12-29.**
52. **Requested 2026-12-29.** Layers menu in sections that open and close, because wildlife, mushrooms and fruits made it nearly eight screens long. Each section has an icon and a blue number, how many of its layers are shown. Its title stays at the top while its layers scroll. The open sections are remembered; only the favourites are open at first. Thinner rows: colours in a small square on the left, Latin name under the common name. Same sections in the "Modifier" page. **Done 2026-12-29.**
53. **Requested 2026-12-30.** Better mushroom models, with scientific data from all of eastern Canada and the north-eastern United States instead of mostly Québec papers, in the manner of the wild fruits: tree weights from studies, free herbarium labels and tree maps of both countries, sharper zones, small spots that averages hide, and figures in the "?" that come from a measurement file, checked on a half of Québec that served for no setting, except the choice of the kinds of spots. **Done 2026-12-30.**
54. **Requested 2026-12-30.** "Arbres remarquables": an optional layer in "Forêts et tourbières", with one switch and one icon, drawn for it and approved by the user. Big and old trees measured in the ministry's forest plots, one point per plot: 50 cm or more, or 200 years or more, or among the 50 biggest of a native species. Only the latest visit of a plot counts, and places cut, burned or blown down since are left out. City trees are not included. The icon is a new pattern, so the layer needs this version of the app. **Done 2026-12-30.**

Commit messages are in French, describe the change, and contain no attribution line.

## Files written in step 0

- `AGENTS.md`: single source for any AI tool: purpose, commands, architecture, conventions, data traps, allowed dependencies, commit rules.
- `CLAUDE.md`: imports `@AGENTS.md`, plus Claude-only notes.
- `.claude/settings.json`: empty commit and pull request attribution, and safe permissions for Gradle, `adb` and read-only git.
- `.claude/skills/`: `tester-app` (build, emulator, simulated GPS, screenshots), `construire-paquets` (data pipeline), `textes-quebecois` (OQLF terms and typography), `nouvelle-fonction` (checklist from code to commit).
- `docs/DONNEES.md`: sources, fields, licences and traps above.
- `LICENSE`, `NOTICE`: code is Apache-2.0. `NOTICE` lists data licences separately, because Apache-2.0 does not cover CC BY and ODbL data.

## Verification

- **Unit tests:** GPX round trip and malformed files, MVT decoding and point in polygon with holes, status table, distance and bearing, manifest parsing, region removal by bitmask, waypoint backup and restore.
- **Data checks:** accents correct, no empty, cloudy or snow-covered satellite tiles where a better source exists, each region readable. Every pack decompresses to its declared size. Compare at least 50 points with the STF web service `identify` results.
- **Emulator:** fresh install, download two regions, enable airplane mode, restart. Map, satellite, overlay, status and waypoints must all work. Simulate positions with `adb emu geo fix <longitude> <latitude>` on private land, public land, in a zec and outside Québec.
- **Failures:** cut the network mid-download, corrupt a pack, corrupt the waypoint database, fill storage, kill the app during installation. The app must recover without reinstalling.
- **Updates:** publish a changed local manifest; check the prompt, "Ne plus demander" and the settings toggle.
- **Phone:** GPS outdoors in airplane mode, with all regions installed. Targets: map visible within 2 seconds, smooth panning, arm64 APK under 20 MB. Measure and report actual values.
- **Privacy:** no network traffic after setup when update checks are off. Set `allowBackup="false"` so waypoints never leave the phone without an export.

## Later ideas

Kept in `docs/IDEES.md`, outside this plan. Do not build them until the user approves moving one into the steps above.
