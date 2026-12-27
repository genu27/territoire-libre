# Territoire Libre: guide for AI agents

Offline Android app, in Québec French, that shows public land on a map of all Québec, locates the user by GPS, states what kind of land they are on, and manages waypoints. The overlay sits on a full map: the app stays useful off public land.

**Read `PLAN.md` before any work.** It holds the decisions, architecture, design rules and ordered steps. Work on the first unticked step unless asked otherwise. Data details are in `docs/DONNEES.md`. To find where something is done, or what to change to add something, read `docs/CARTE-DU-CODE.md` first, and update it when a file is added, moved or changes role.

## Current stage: in development, one user

Stated by the user on 2026-12-25: the owner of this project is the app's only user, even though releases are public on GitHub. The user will say when the app is shared with other people; update this section then.

- Do not design, test or delay work for an existing user base: no gradual rollout, no compatibility with old app versions or old map packs, and no explanations about "current users", unless the user asks.
- Prefer the simplest change, even if the user must download maps again or redo settings. Say so when it happens.
- Still in force: the rules below, including never losing the user's own waypoints, the signing key, and asking before a release.

## Non-negotiable rules

1. **Offline.** Network use is limited to downloading map packs and the optional update check. No analytics, accounts, ads or Google Play Services.
2. **No bloat.** Add only dependencies listed in `PLAN.md`. Ask the user before adding any other.
3. **Never overstate land status.** Private or public status comes from STF `DOMANIALIT`, never from missing PATP data. Unknown is shown as "Statut inconnu".
4. **Not official.** Never use the Québec government logo or signature.
5. **Waypoints and zones belong to the user.** Never lose them in a migration, and never send them anywhere without an explicit export.
6. **Public repository.** No personal names, emails, absolute local paths, keys, raw data or map packs in commits. Exception: the owner's own name and email, see "Commits".
7. **Never gatekeep public data** (user's decision, 2026-12-27): withholding it goes against the ideology of free software. Never leave out, hide or blur part of a public dataset because showing it could be sensitive or cause harm. Show it, with a short warning if useful. Leaving data out for size, readability, errors or licence is still allowed, but tell the user what is missing. This overrides older notes in `docs/`, such as those on threatened species.

## Conventions

- Kotlin, Jetpack Compose, one Gradle module. Package `ca.territoirelibre.app`.
- Domain names in code are French without accents (`carte`, `statut`, `points`); technical terms stay in English.
- All user-facing text is in `strings.xml`, in Québec French (OQLF usage).
- No disk, database or tile decoding work on the main thread.
- Prefer the platform API over a library, and simple code over abstraction with a single use.
- Test pure logic (GPX, status, tile decoding, distance, manifest) with JVM unit tests.

## Ideas and known errors

- **Idea outside the current step:** add a line to `docs/IDEES.md` and tell the user. Do not build it until the user approves moving it into `PLAN.md`.
- **Something fails:** search `docs/DEPANNAGE.md` for the message first. After solving an error that is likely to return or took real effort, add its symptom, cause and fix. Prefer a script or test that prevents it.

## Commits

- One commit per feature, in French, saying what the change does. Example: `Ajouter l'exportation GPX d'un groupe`.
- **No AI attribution:** no `Co-Authored-By`, no "Generated with".
- Identity is `genu27` with the GitHub no-reply address, set locally. Check with `git config user.email` before committing; setup is in `PLAN.md`.
- **The owner's name and email may be public** (user's decision, 2026-12-26). GitHub adds them as the author of merge commits: do not report it, change the history or block a push or release for it. Commits made locally keep the `genu27` identity, and other people's details stay forbidden.
- Tick the completed step in `PLAN.md` in the same commit.
- Publish a release or map packs, or change GitHub settings, only when the user asks.

### Versions and changelog

- During development, raise only the last number: 0.1.0, 0.1.1, 0.1.2, and so on. Never move to 0.2.0 or 1.0.0 unless the user asks.
- Raise `versionName` and add 1 to `versionCode` in `app/build.gradle.kts`, in the commit that completes a step or fix that changes the app. Documents and scripts alone do not count.
- Never create a release without its `CHANGELOG.md` entry, in Québec French. Create the file with the first release. Details are in `PLAN.md`, "Versions and changelog". The app shows this text: only `##` and `###` titles and `-` lists on one line, without bold, code or links. Put the most useful changes first, because the first three are announced after an update.

### Branches, once 0.1.11 is published

Requested by the user on 2026-12-25. `main` holds only finished work: it is what people see on GitHub, and what the weekly job runs. Never develop on it directly.

1. **Start:** from an up-to-date `main`, create one branch per version, named after it: `git switch -c version-0.1.12`. For an urgent fix to the published version, use `correction-0.1.12` from `main`, then bring `main` into the branch in progress.
2. **Develop:** one commit per feature on that branch. Push it with `git push -u origin version-0.1.12` after the checks below. Unfinished features may stay there, but never anything that breaks the build.
3. **Finish:** when every feature is complete, the version and `CHANGELOG.md` are up to date, and tests, lint and the `tester-app` minimum check pass, open a pull request to `main` with `gh pr create`. Ask the user to try the version and to approve the merge.
4. **Merge:** `gh pr merge --merge --delete-branch`, which keeps the commits. Never squash, force-push or merge with a failed check.
5. **Release:** only with the user's approval, from `main`: tag `v0.1.12`, signed APKs built from that commit, then `outils/publier-paquets.py --version-application`.

Changes limited to documents follow the same path: put them in the version branch.

### Automatic push

Push the current branch without asking once a `PLAN.md` step, or a feature or fix the user requested, is complete. Before 0.1.11 is published, that branch is `main`. Before each push:

1. Unit tests and lint pass, once they exist. If a check fails or could not be run, do not push: tell the user.
2. Review everything about to be published with `git log -p origin/main..HEAD`: no keys, passwords, personal names or emails, absolute local paths, raw data, map packs or unexpectedly large files. Check every commit, since a later deletion does not remove content from history.
3. Every author and committer is `genu27` with the no-reply address, except in merge commits made by GitHub: `git log --format='%an <%ae> | %cn <%ce>' origin/main..HEAD`.
4. Use a plain `git push`. Never force-push or bypass a hook. If the push is rejected, stop and explain.

If a secret or personal detail is found, stop and tell the user before changing history. After pushing, tell the user what was published.

## Commands

Keep this list accurate.

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
outils/installer-env.sh          # install the SDK, emulator and data tools
outils/emulateur.sh              # start the emulator
./gradlew assembleDebug          # build
./gradlew installDebug           # install on emulator or phone
outils/construire-paquets.py     # build and check the map packs (regions 4, 14 and 16 by default)
outils/construire-paquets.py -e noms   # rebuild the bundled place names and municipalities, after deleting them from assets/
outils/paquets/test_paquets.py   # tests of the pack-building code
outils/publier-paquets.py --essai   # show which packs would be published and deleted; without --essai, do it
outils/publier-paquets.py --version-application   # after an app release: announce it to installed apps
outils/ajouter-couche.py chemins   # build an optional layer from outils/couches/chemins.toml; without a name, only rewrite catalogue.json
outils/publier-paquets.py --couches --essai   # same check for the optional layers; without --essai, publish them
outils/actualiser-territoire.py  # weekly job: rebuild the territory packs if government data changed
outils/creer-cle.sh              # create the APK signing key, once
./gradlew assembleRelease        # signed APKs, one per processor type
outils/servir-paquets.py         # serve donnees/paquets on this Mac, with resumable downloads
adb reverse tcp:8765 tcp:8765    # let the debug app download those packs (repeat after a reconnection)
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug              # static checks
./gradlew lintAnalyzeDebug --rerun lintDebug   # before a push: plain lintDebug missed a manifest change
```

## Data traps

- PATP `.dbf` text is **CP850** and has no `.cpg` file.
- PATP barely covers Nord-du-Québec and has no records for regions 06, 13 and 16.
- STF `PU` includes federal land, Indian reserves and category IA land: check `MODE_GEST` before calling land free.
- PATP `SUPERFICIE` is often 0, and `UUID` is not unique.
- MBTiles rows are TMS: `row = 2^z - 1 - y`.
- Do not use EOX Sentinel-2 imagery (clouds or non-commercial licence) or the government's 404 GB mosaic.
- Zoom 13 territory tiles feed the status lookup: never simplify them or drop features.

## Decisions recorded during development

Add dated entries here when a choice is settled, under the package they concern.

### Tools, build and release

- **2026-12-24, SDK tools:** `sdkmanager` is deprecated and only wraps the new `android` CLI. Use `android --no-metrics --sdk=<sdk> sdk install <package>` with `/` in package names. `--no-metrics` turns off Google usage statistics.
- **2026-12-24, SDK location:** `/opt/homebrew/share/android-commandlinetools`, written to the untracked `local.properties`. The virtual phone is named `territoire-libre` (Android 17, API 37.0, arm64).
- **2026-12-24, Android versions:** `minSdk 26` (Android 8.0), about 99.2% of devices. The libraries need at least 24, which would add only 0.3 points. `compileSdk 37.2`, because Compose 1.13 requires at least 37.1.
- **2026-12-24, Kotlin:** AGP 9 compiles Kotlin itself. The compiler version is set by the `classpath` line in the root `build.gradle.kts`. Do not add the `org.jetbrains.kotlin.android` plugin.
- **2026-12-24, MapLibre artifact:** `android-sdk-opengl`. The default artifact needs Vulkan, which some Android 8 phones lack.
- **2026-12-24, tests:** JUnit 4, for unit tests only. It is not included in the app.
- **2026-12-24, permissions:** the manifest removes those MapLibre adds. The network permissions were restored in step 5 and location in step 7. `ACCESS_WIFI_STATE` stays removed.
- **2026-12-24, backups:** cloud backup and phone-to-phone transfer are both disabled. Waypoints move to a new phone only through a GPX export, and zones through a KML or GeoJSON export.
- **2026-12-24, signing key:** in `~/territoire-libre-signature`, with a copy of its properties in the untracked `keystore.properties`. Never open, print or replace them: Android refuses an update signed with another key.
- **2026-12-24, APKs:** one per processor type (arm64, armv7), with the same `versionCode`, since they are not distributed by a store.
- **2026-12-26, compressed library:** `useLegacyPackaging` compresses `libmaplibre.so` in the APK (20.4 to 12.6 MB for arm64), because GitHub, unlike a store, compresses nothing. The installed app takes about 4 MB more.
- **2026-12-24, app name:** `nom_court` ("TLQC") under the icon, `nom_app` ("TLQC - Territoire Libre du Québec") everywhere else (capital L in "Libre" requested by the user; chosen on 2026-12-25 over the plural "Territoires libres du Québec"; "TLQC - Territoire Libre Québec" before). The project, package, repository, GPX creator and signing key keep the name Territoire Libre. The user may revert: restore `nom_app`, remove `nom_court` and the activity's `android:label`.
- **2026-12-24, logo:** the source is `docs/images/logo.svg`. Change the matching vector drawables (`ic_lanceur_avant`, `ic_lanceur_fond`, `ic_lanceur_monochrome`) at the same time. The logo is the banner's tree (`ic_arbre`) alone, with relief, on a blue gradient (2026-12-25): keep the same outline. The banner's tree and the monochrome icon stay plain. Hills and several trees were rejected as too crowded. **No decorative image other than the logo in the app** (user's decision, 2026-12-25): the wildlife drawing was removed. Icons that carry a function stay.

### Pack building (`outils/`)

- **2026-12-24, pack tools:** Python standard library plus GDAL, tippecanoe, pmtiles and `xz`, nothing from pip. Scripts start with `python3 -I`, because they read downloaded files.
- **2026-12-24, base map packs:** `COUCHES` in `outils/paquets/base.py` lists what `style.json` reads. Change both together (a test checks it), then rebuild the packs.
- **2026-12-26, civic numbers:** `outils/paquets/adresses.py` adds an `adresses` layer (attribute `n`) to the base tiles, at zoom 15, or 13 for region 10. User's choice: OpenStreetMap's place when it has the number, otherwise the assessment roll, whose point is the centre of the property. Matched over all of Québec at once, so that border tiles stay identical: it needs the raw base tiles of the 17 regions. The result is kept in `donnees/travail/adresses.mbtiles`: delete it after a new roll or a new Protomaps version. Numbers only, never values, dates or anything about owners. Display only: never used for the banner or the land status.
- **2026-12-27, mountains:** `outils/paquets/sommets.py` adds a `sommets` layer to the base tiles for all of Québec at once, so that border tiles stay identical. A height from the terrain model is always rounded to 10 m and marked `a`: never show it as exact, because the 30 m model shaves sharp peaks. The list is kept in `donnees/travail/sommets.json`: delete it after new place names or a new Protomaps version.
- **2026-12-24, tile codes:** vocation, category, rights and tenure are numbers, listed in `docs/DONNEES.md`. Never renumber them: installed packs would become wrong.
- **2026-12-24, map pack zooms:** base to 15, but 13 for region 10; territory to 13; satellite to 14, because zoom 13 lost some of the 10 m detail at Québec latitudes, but 13 for region 10.
- **2026-12-24, region outlines:** `assets/regions.mvt` is built by the `zones` step. See `docs/DONNEES.md`.
- **2026-12-24, satellite source:** ESA WorldCover 2021 for all 17 regions, not Earth Genome, which is snowy over Côte-Nord and central Nord-du-Québec. Comparison in `docs/DONNEES.md`.
- **2026-12-24, satellite quality:** WebP quality 80. Region 10 stops at zoom 13 to stay under GitHub's 2 GiB per file: zoom 14 took 3.07 GB even at quality 60, and would have needed about quality 30, which smears ground texture and is less faithful than zoom 13 at 80 in most samples. Contrast and colour are raised by the app when it draws (`VueCarte.kt`), because the same effect in the files doubles their size.
- **2026-12-25, old map packs:** `outils/publier-paquets.py` keeps the current and previous version of each pack on GitHub and deletes older ones, only after the new manifest is online. The weekly job does the same.
- **2026-12-24, weekly job:** runs on macOS so that it uses the same Homebrew tools as the build Mac. It publishes only after every check passes.
- **2026-12-26, land use at low zooms:** at zooms 4 to 7, `patp` is merged by vocation and has no zone name. `patp_zones` keeps the name of the zones too large to be shown whole at zoom 8, each from the zoom where it can fit, only for their outline. `Etendue.kt` starts at zoom 8: never raise `ZOOM_ZONES` above it.
- **2026-12-26, shared codes:** `outils/paquets/codes.json` lists the codes that Python writes in the tiles and Kotlin reads. Both test suites compare themselves with it: change the three together.

### Navigation, theme and settings (root, `ui/`, `parametres/`, `conditions/`)

- **2026-12-24, navigation:** an `Ecran` enum with a parent per screen (`Navigation.kt`), no navigation library.
- **2026-12-24, screen state:** a screen replaced by another loses its `rememberSaveable` values. Only the map is kept, by the `SaveableStateHolder` in `Navigation.kt`. The waypoint form opens over the current screen, so the map stays in place.
- **2026-12-25, first launch:** the app always opens on the map, except during a download. Without a region, `InvitationTelechargement` replaces the position banner.
- **2026-12-25, conditions notice:** `AvecConditions` (`conditions/EcranConditions.kt`) wraps `Navigation`, so nothing in the app runs before acceptance: no location request, update check or GPX import. A received GPX file waits in the activity. The buttons come after the text, so it must be read through on a small screen. "À propos" shows the same text. Raise `VERSION_CONDITIONS` only when its meaning changes, because everyone must then answer again. `ReponseConditions` names are stored on the device: never rename them.
- **2026-12-25, conditions not accepted:** behind the notice and after a refusal (`EcranLimite`), `CarteSimple` shows the bundled base overview through `VueCarte(apercuSeulement = true)`: it can be moved and zoomed (to 10), but reads neither installed regions nor any territory tile, even if maps are on the phone. A plain outline of Québec was rejected by the user as less professional. Waypoints are kept and can still be exported (rule 5). A refusal stops a download in progress.
- **2026-12-24, settings:** `Reglages` (`parametres/Reglages.kt`) is read once by the activity and given to every screen by `LocalReglages`. Enum names are stored on the device: never rename them.
- **2026-12-24, preferences:** DataStore, in `parametres/Reglages.kt`. The map type and visible layers are kept between uses.
- **2026-12-24, theme choice:** `ThemeTerritoireLibre` replaces the Compose configuration and context, so `isSystemInDarkTheme()` and `values-night` resources follow the chosen theme. Never read the night mode from the activity or application context.
- **2026-12-24, coordinate format:** display only. Points imported without a name always get decimal coordinates as their name, otherwise a second import would not recognize them.
- **2026-12-27, what is new:** the Gradle task `copierNouveautes` puts the last ten entries of `CHANGELOG.md` in the assets, read by `lireJournal` (`parametres/Nouveautes.kt`). It stops any build on an unknown format, and a release without an entry for its version. `versionVue` holds the last `versionCode` announced, written when the notice is closed. `reconnaitreInstallationNeuve` runs at every start, before the conditions are answered: with neither a version nor an answer stored, the installation is new and nothing is announced. The notice comes before the offers of new maps or of a new version, and waits for the restored waypoints notice.
- **2026-12-26, packages:** `geo` (coordinates, projection, tiles) and `territoire` (codes, colours, legend names) depend on no other package, and `Navigation` is at the root because it knows every screen. `ArchitectureTest` refuses any new circle between two packages. `Endroit` is the only type of coordinates: MapLibre's `LatLng` stays in `VueCarte` and the layers.

### Installation and tiles (`donnees/`)

- **2026-12-24, map storage:** vector tiles live in one local MBTiles file per layer, read and written only by `MagasinTuiles` and passed to MapLibre through `CustomVectorSource`. Satellite will use one PMTiles file per region. Never use MapLibre's `mbtiles://` source: it bundles a second SQLite, ignores Android's locks and aborts the app on any SQLite error. Tests are in `docs/DONNEES.md`.
- **2026-12-24, SQLite:** Android 8 to 10 has no `UPSERT`, and `ATTACH` turns off reading during a write (WAL).
- **2026-12-24, downloads:** one unique WorkManager job, `TravailInstallation`, handles packs one at a time: download, SHA-256, `xz`, merge. The requested packs are its tags, because the screen can read tags but not input data. Installed packs are skipped, so any interruption is resumed by running the job again.
- **2026-12-24, mobile data:** a download started on Wi-Fi requires an unmetered network, so it never moves to mobile data by itself. The user must choose mobile data explicitly.
- **2026-12-24, "Wi-Fi only":** off by default, because mobile data already needs an explicit choice. When on, that choice is not offered, the automatic check also waits for an unmetered network, and a download already on mobile data is moved back to Wi-Fi.
- **2026-12-24, manifest address:** `BuildConfig.ADRESSE_MANIFESTE` is GitHub in release and `localhost:8765` in debug. Only the debug build allows unencrypted HTTP, and only to `localhost`.
- **2026-12-24, manifest tests:** `org.json` is a stub in JVM tests, so unit tests cover the validation rules but not the JSON reading itself.
- **2026-12-25, region choice:** no region is checked at first on the download screen, so nobody downloads all of Québec (over 5 GB) by accident. "Toutes les régions" still selects everything in one tap.
- **2026-12-25, download progress:** followed in the region list, chosen by the user over a separate screen. The ring disappears once the region is installed: a second check mark was rejected. `avancementRegions` (`Installation.kt`) splits the job's progress by region. At the end, a button opens the map: it no longer opens by itself.
- **2026-12-25, one screen for maps:** "Cartes hors ligne" (`EcranInstallation.kt`) chooses, downloads and removes regions, at the user's request. The trash button takes the ring's place once a region is installed, in the private land red (`COULEUR_PRIVE`) in both themes. Without a network, the screen uses the saved manifest, so maps can still be removed.
- **2026-12-24, removing a region:** `Installation.retirer` shares its lock with the download job, and the screen hides removal while a download is active or waiting. Sizes per region come from the manifest and are approximate, because border tiles are shared. The total is measured on disk.
- **2026-12-24, update check:** on by default. It runs when the app comes to the screen, at most once every 7 days, counted from the user's answer or from a check that found nothing. Failures stay silent and are retried at the next opening. It never runs without an installed region or during a download. Only installed packs are offered.
- **2026-12-24, new app version:** the manifest's optional `application` field gives the latest published version, compared as numbers with `versionName`. `outils/publier-paquets.py` fills it from the latest GitHub release, never from `build.gradle.kts`, which may hold an unreleased version. After each app release, run it with `--version-application`. The notice opens a fixed address in the browser: the app never installs an APK itself. A map update offer comes first.
- **2026-12-25, bundled overview:** `assets/apercu/base` (world to zoom 2, Québec to zoom 6) and `assets/apercu/territoire` (zooms 4 to 6), about 4.5 MB in the APK, are built by the `base` and `territoire` steps if absent. The providers in `VueCarte.kt` read the installed regions, then the overview, then throw so that MapLibre enlarges a lower zoom. An empty tile counts as loaded and leaves a hole.
- **2026-12-25, overview limits:** territory tiles are enlarged only to zoom 9, because their boundaries are off by several hundred metres and could show private land as public. Closer, `AvisRegionManquante` names the region to download. The status lookup never reads the overview. Before an app release, rebuild `assets/apercu/territoire` if the weekly job has published new territory packs.
- **2026-12-26, tile reading errors:** `LecteurTuiles` remembers a missing or damaged tile, but not a temporary failure, so it is read again.

### Map (`carte/`)

- **2026-12-26, no frame rate limit:** `MapView.setMaximumFps` adds its wait to that of the screen. On an emulated 120 Hz screen, a limit of 70 lowered panning from about 40 to 33 images per second. Do not use it without a measurement on a real phone, except the limit of 30 in "Économie d'énergie", accepted by the user.
- **2026-12-24, `CustomVectorSource`:** give the source a new name at every `setStyle`, otherwise MapLibre 13.8 keeps the old tiles and never requests new ones. Decompress tiles before returning them, and cancel pending reads on the main thread before replacing the style or destroying the map.
- **2026-12-24, zooms 14 and 15 in region 10:** `CustomVectorSource` draws nothing for an empty tile. Above zoom 13, the tile provider throws when a tile is missing, and MapLibre then enlarges the zoom 13 tile. MapLibre logs "Failed to load tile" for each one: this is expected.
- **2026-12-25, replacing a map:** a new `MapView` shows nothing until its first image. `FondCarte` covers it until all visible tiles are drawn, with a still of the previous map (`TransitionCarte`) or the land colour. Any screen that waits for a map must use `FondCarte`, never a theme colour.
- **2026-12-24, fonts:** three Noto Sans styles, limited to Latin and punctuation glyphs. Syllabics are not included: nearly all northern places also have a Latin name, and the packs keep one name per place, French first.
- **2026-12-24, layer order:** imagery, then PATP, then TRQ, all under the `limites` layer of `style.json`. Imagery covers the standard map, which stays visible where imagery is missing. It uses its own palette in both themes.
- **2026-12-24, territory layers:** built in Kotlin (`CouchesTerritoire.kt`), not in `style.json`, so the map and the legend share the same codes, colours and patterns. TRQ categories are drawn in six groups, each with its own hatching so they can be told apart without colour.
- **2026-12-25, land status layer:** `CouchesStatut.kt` colours the map from the same `d` and `m` codes as the banner. Its MapLibre expression is generated from `statutTenure`: change the rules only there. No group is called "libre", because the map does not know whether a place is inside a TRQ area. Water is never coloured by status (user's request, 2026-12-26): the fill goes under the `eau` layer of `style.json`, and over imagery, which hides that layer, a copy of the water is drawn above the status. Group names (`GroupeStatuts`) are stored on the device: never rename them.
- **2026-12-25, status or land use:** the two fills are never shown together (`Affichage.avecStatut`, `avecAffectation`). Status is the default since 2026-12-27, chosen by the user; it was land use before.
- **2026-12-25, `statut` tiles:** a simplified copy of `tenure` for zooms 4 to 12, for display only. `RechercheStatut` still reads only `tenure`. Packs older than `VERSION_APERCU` lack it, so the layer appears only from zoom 13 and the legend says so. Never publish a territory pack without `statut` under that version or a later one.
- **2026-12-24, hidden types:** each land use and territory type has its own small switch in the layers panel. It filters only what the map draws, never the banner, the place sheet or the blue outline. Hidden types are stored by enum name (`Vocation`, `GroupeTerritoires`): never rename them.
- **2026-12-24, overlay opacity:** one percentage, 10 to 100, default 50. The PATP fill uses it as is (70% of it over imagery) and the TRQ hatching 1.4 times it. Outlines stay opaque.
- **2026-12-24, territory outline:** drawn by filtering the territory tiles on category and name (`CouchesContour.kt`), so it needs no extra data. PATP zones that share a name are all outlined, but "Voir l'étendue" frames only the connected part (`Etendue.kt`).
- **2026-12-24, following the position:** on at every fresh start (`suivi` in `EcranCarte.kt`). A one-finger drag, "Voir l'étendue", a search or going to a waypoint stops it; a pinch does not. It pauses while a place sheet or the search is open. Only an exact, current position is followed.
- **2026-12-25, opening view:** the map opens at Android's last known GPS position, whatever its age (`dernierePosition`), then moves to the current one. That old position only frames the map: it is never drawn or used for the status. When no position is known, it shows the area from Montréal to Québec at zoom 6.5: from farther away, the layers are too cluttered to read (user's request). Without an installed region, the zoom stops at 8, because the bundled overview is nearly empty closer.
- **2026-12-24, position display:** drawn with our own GeoJSON layers (`CouchesPosition.kt`), not MapLibre's `LocationComponent`. The permission is requested once at the first opening (2026-12-25, at the user's request), then only when the user taps the position button. A refusal at opening shows no notice.
- **2026-12-25, municipal properties:** `CouchesMunicipal.kt` draws the `municipal` points of the territory packs. They come from a tax exemption, not from an owner's name, and have no boundaries: never use them for the banner or the land status, never call them public or "libre", and never draw a circle sized by area, which would look like a limit. Plain dots only (user's decision, 2026-12-25): a bench pictogram was rejected, because it suggests facilities such as a boat ramp that the data does not know about. A park's official name is matched by distance, left out at the slightest doubt, and shown only in its sheet, never on the map (user's decision). Lot numbers are there too, so the user can find the boundaries in Infolot: the app itself never opens that site. The sheet of a tapped property leaves out "Terrain privé", which STF gives to all land outside the State's domain, but shows any other status. Undeveloped land has its own switch, off by default. Names of `TypeMunicipal` are stored on the device: never rename them. Never publish a territory pack without `municipal` under `VERSION_MUNICIPAL` or a later version. The colour is reserved for this layer.
- **2026-12-26, state of the map screen:** `EtatCarte` (`carte/EtatCarte.kt`) is one mode (`Mode`) and one selected object (`Selection`), pure and unit tested. `Navigation` holds it, and changes are functions of the current state. A new mode is a new value of `Mode`: the compiler then names every place to complete. Do not add booleans beside it.
- **2026-12-26, list of layers:** each layer of the app is registered once, in `COUCHES_CARTE` (`carte/CouchesCarte.kt`), from bottom to top, with the data it depends on: it is redrawn only when that data changes. The touch order is different and stays explicit in `selectionSous`. The orientation and a dragged corner are drawn directly.

### Optional layers (`outils/couches/`)

- **2026-12-25, optional layers:** each one is a recipe (`outils/couches/*.toml`) built by one engine and listed in `catalogue.json`, separate from `manifest.json`. Use the `ajouter-couche` skill. They never affect the banner or the land status. The app interprets a closed vocabulary (`Catalogue.kt`, `CouchesFacultatives.kt`) and ignores a layer it does not understand, without failing the catalogue. Never renumber class values or rename an `id`: installed packs and saved switches use them.
- **2026-12-25, optional layers on the phone:** one tap downloads a layer for every installed region, and regions added later bring it too (user's choice). They are chosen in "Cartes hors ligne", under the regions. An installed layer that leaves the catalogue is kept, marked `offerte: false`, until the user removes it.
- **2026-12-25, chemins multiusages:** the first optional layer, only `Che_Multi = 'OUI'` of the RQTT, in four classes chosen by the user, "Impraticable" hidden at first. The year is when the road was classified, not a proof of its present condition: keep the one-sentence warning.
- **2026-12-25, leases layer:** `outils/couches/baux.toml`, a catalogue layer marked `incluse`: downloaded with every region, counted in its size, offered as an update to regions that lack it, and never removable alone. Kept out of the territory pack because its source changes monthly. Expiry dates are left out: nearly all leases renew within a year, and a date could suggest that a place is becoming free. A lease does not change the banner or the land status. A "Bail à proximité" warning in the banner was rejected by the user as unnecessary. Drawn as blue triangles (user's choice, 2026-12-25): filled for villégiature, hollow for abri sommaire, never dots. The sheet shows the manager, the original issuer and the file number, at the user's request. Points are drawn above lines, and lines above areas.
- **2026-12-26, portes d'entrée:** `outils/couches/portes.toml`, computed by `outils/paquets/portes.py` (recipe field `preparation`). "Libre" means exactly what the app says: `MODES_LIBRES`, shared through `codes.json`, outside every TRQ area. User's rule: no icon when reaching the place means crossing private land. A public road is not a crossing, whoever owns the land beside it; a private road, or a track over private, reserve, category I or federal land, is. Two kinds, both on the limit: a track that leaves the reachable network into free land, and a public road that crosses the limit. A track that leaves a public road already on free land gets no pin: tried, then removed at the user's request, because about 9,000 pins sat in the middle of public land. A private pocket inside free land counts too: a public road gets a pin on each side of it, from 250 m of road in the pocket (an earlier 2 km minimum hid about 1,550 entrances). The layer's name ends with "(expérimental)", at the user's request. Tracks that are impassable or of unknown condition are ignored. The warning is only "Le chemin y mène, selon les cartes. Un vieux chemin forestier peut être inaccessible." (user's request): never make it longer, and never say that access is allowed. One switch for the whole layer (`classes_commutables = false`), chosen by the user over one per road type. Optional, not `incluse`. After a new STF or TRQ, rebuild it by hand.
- **2026-12-27, four forest and wetland layers:** `vieillesforets`, `chablis`, `foret`, `tourbieres`, all optional. In `vieillesforets`, the exceptional forests of type "refuge", which shelter threatened plants, are shown at the user's request, in their own class. `chablis` has no ice storm class, because the source maps none after 2012. `foret.py` generalizes the ecoforest map to three classes: water and land without a type stay empty, never filled by a neighbour. Measures and thresholds are in `docs/DONNEES.md`. After changing a constant in `foret.py`, delete `donnees/travail/foret.gpkg`.
- **2026-12-27, courbes de niveau:** `outils/couches/courbes.toml`, optional, computed by `outils/paquets/courbes.py`. The user approved the Open Government Licence – Canada for it. The base map keeps no contour lines. The `fin` and `filet` patterns are thinner lines, and `etiquette` writes a height along them. Zoom 12 is the last one on purpose: the app enlarges it.
- **2026-12-27, groups of layers:** the four forest and wetland layers are downloaded and removed as one entry, "Forêts et tourbières". `GROUPES` in `facultatives.py` defines it, and `LotCouches` (`Planification.kt`) is what is chosen or removed at once. Packs stay separate, so that one update does not download the others. On the map, each layer has its own switch only: a main switch for the group was built, then removed at the user's request.
- **2026-12-27, layers menu:** one line per layer (name, small legend, switch), sorted by family; the name opens the layer's own page with its legend, types and notes. Chosen by the user from six rendered sketches: tiles, tabs, colour bars and an always visible legend were not kept. `LegendeCouches` builds a `CoucheMenu` for every layer, and `PanneauCouches` shows them all the same way. Land status and land use are one choice, "Couleurs du territoire". The family of an optional layer comes from the recipe field `famille`, or from its group.
- **2026-12-26, icon of the portes:** the `balise` pattern, a tree in a round marker whose point follows the tile attribute `cap` (0 to 15 from north), chosen by the user from twelve sketches. Diamond, road, arch, signpost, arrows and barrier were not kept. Forest green: blue would look like the leases, or like the position and its beam. Sixteen images per class keep the tree upright in a single layer.
- **2026-12-26, trails:** `motoneige.toml` and `quad.toml`, optional, from the same file as `chemins`. One colour per layer, teal and olive, with the class shown by the pattern. The source stays "MRNF", so the map credit is not repeated: the federation is named in the description. "Voies navigables" are left out, because they are mostly ferries.
- **2026-12-26, short warnings:** at the user's request, a layer's warning is one short sentence, only for what would be misread without it. The general limits are in the notice accepted at the first launch: do not repeat them. No advice that goes without saying, such as leaving no trace (user's request, 2026-12-27): `avertissement` may be empty.
- **2026-12-26, optional points:** drawn above the roads and under the place names (`PREMIER_NOM`). Lines and areas stay under `limites`.

### Land status, water and place sheet (`statut/`)

- **2026-12-24, status lookup:** `statut/RechercheStatut.kt` reads zoom 13 territory tiles with our own decoder (`geo/TuileVectorielle.kt`), never what the map draws. Create a new instance when installed regions change, because it keeps recent tiles. If polygons overlap, the order of `Statut` decides, with "libre" last.
- **2026-12-24, "libre" is an explicit list:** an STF mode missing from `MODES_LIBRES` gives "Statut inconnu", so a new government mode is never announced as free. Inside a TRQ area, "libre" is not shown, only the area.
- **2026-12-24, nearby boundary:** the status is compared at 144 points inside the accuracy circle. Beyond 500 m of accuracy, no status is given.
- **2026-12-24, position banner:** closed, it shows only the place and the warnings that prevent a misreading (salmon only, nearby boundary, strict protection, age of an old position). Everything else opens with a tap. A `((•))` symbol gives the GPS quality (`niveauGps`: up to 10 m, up to 30 m, beyond, lost) by colour, number of waves and a slash, never by colour alone. Bars were rejected: they looked like cell signal.
- **2026-12-24, banner colour:** a white tree on a coloured tile, the same tree everywhere except on water (see "fish icon"), chosen by the user. `couleurLieu` gives the map's own colour: bright blue `COULEUR_EAU` for a lake or river, even near a shore or in a zec (user's choice, 2026-12-25; the app's own blue is also that of wildlife reserves), red for private land, then the territory group (zec, park, reserve), then the PATP vocation, darkened if needed for the white tree. Grey near a boundary on land, with an old position, or when the data does not settle it. The text always says the same thing. The sheet of a tapped place or waypoint uses the same tree, and "Vocation" carries the legend's colour square. Coloured outlines, dots, one icon per type and see-through panels were rejected. Everything placed over the map uses `CadreCarte` or `CadreBouton`.
- **2026-12-26, fish icon:** `ic_poisson` replaces the tree on the blue tile, in the banner and the place sheet, exactly when `surEau` is true. Solid with an eye, chosen by the user from six sketches: angular, plain, finned, outlined and wave versions were not kept. The tree stays everywhere else, including a lake whose status is still shown.
- **2026-12-27, mountain sheet:** a tapped mountain (`Selection.Montagne`) puts its name first with `ic_montagne`, but the land status always stays under it, unlike a lake: a mountain can be private. The tile keeps the colour of the land. The icon has the shape of the waypoint icon `SOMMET`. A mountain found by name gets the same icon.
- **2026-12-25, municipality of a place:** from `assets/municipalites.mvt`, simplified, so two names are given within 100 m of a boundary. Shown in the sheet and in the open position banner. Never used for the land status.
- **2026-12-25, lake and river names:** the name of a lake or river replaces the status at the top of the sheet and of the position banner, always, even near a shore (user's decision: lakes in Québec are public, and the rare exceptions are ignored; rivers added at the user's request). It replaces only free, private, mixed, water or unknown: Indian reserves, federal, category I, protected and assigned land are still shown. `PlanEau.kt` follows the water in the base tiles: official lake point first, then the river line of the base map. Near a named river, a lake counts only if the straight line to its official point is mostly water, otherwise the St. Lawrence becomes "Lac Saint-Pierre". In doubt, no name rather than a wrong one: part of the Saguenay fjord has no river line in the map, so no name.
- **2026-12-25, water is never "Terrain privé":** user's decision, for rivers and lakes of any width (`Lieu.avecEau`). Without a known name, private water says "Plan d'eau" or "Cours d'eau". Most narrow rivers have only a line on the map: a tap on the line counts, within the finger's radius and at most 100 m, or within 10 m for the GPS position and saved waypoints. Only a stream (`kind` other than `river`, and no "rivière" in its name) keeps the land status under its name, and only when tapped, because it can cross private land. `SuiviEau` reuses its answer on the same water, so tiles are not read at every position update.
- **2026-12-26, sections of the place sheet:** anything other than the status reaches `FicheEndroit` as a `Section` (`statut/Sections.kt`), prepared before display. A section never changes the status, which stays apart at the top.

### Position (`position/`, `geo/`)

- **2026-12-24, position:** `suivrePosition()` (`position/Position.kt`) reads only the platform `GPS_PROVIDER`, never the network or fused provider, which may contact Google. GPS runs only while the map is on screen. A position older than 30 seconds is shown in grey with its age, and dropped after one hour. With approximate permission, Android updates it only every 10 minutes, so the limit is 15 minutes.
- **2026-12-25, direction beam:** `suivreOrientation` (`position/Orientation.kt`) reads the platform rotation vector, never the game rotation vector, which does not know north. The magnetometer's status and the estimated error set the beam's width; unreliable means no beam. The azimuth comes from the screen's horizontal edge, so it holds with the phone flat or upright. Android gives magnetic north: `montrerOrientation` adds the declination. The sensors run only while the map is on screen with a current, exact position. Never put the orientation in state read by the screen: it changes several times a second. The map itself does not rotate.
- **2026-12-26, cost of the beam:** any change to a symbol layer redraws the whole map and restarts the fade of its labels, so the style has no fade (`TransitionOptions(0, 0, false)`) and the beam moves at most five times a second (ten in "Performance élevée"). The sensors stop when nothing shows the beam: position off screen or under the top panel (`faisceauVisible`), layers panel or form open.
- **2026-12-26, unchanged position:** `memeEtat` ignores the time of a position, so a still phone sends nothing new: never count on a new position every two seconds. `PositionDessinee` redraws the position only when it moves by 1 dp or more, and checks again when the map stops, because a zoom can make the gap visible.
- **2026-12-27, performance modes:** `ModePerformance` (`parametres/`) holds the choices, `Cadence` (`position/`, pure and unit tested) the GPS timing. Names are stored on the device: never rename them. "Normal" is the default and keeps the earlier values. In "Économie d'énergie", a position stays current for 90 seconds instead of 30, and the search for a nearby boundary adds `deplacement`, the distance the user may have covered since the position (at least at walking speed): never lengthen an interval without it, because the banner would overstate the land status. Opening the map or tapping the position button asks for positions every 2 seconds until a good one arrives, because Android may otherwise answer with an old one. A slider and joined buttons were sketched: the user chose the dialog.
- **2026-12-24, distance and bearing:** computed on a sphere in `geo/Distance.kt` (at most 0.5% off), so it can be unit tested. The bearing is from true north and labelled "Relèvement géographique", not magnetic. Within the GPS accuracy, only "À moins de" is shown, without a bearing. Keep these lines outside TalkBack live regions, because they change with every position.

### Search (`recherche/`)

- **2026-12-24, search:** `rechercher` (`recherche/Recherche.kt`) returns a list, so place names can be added to it. A longitude typed without a sign or letter is taken as west when it fits Québec.
- **2026-12-25, search by name:** `IndexNoms` reads `assets/noms.xz`, written by `outils/paquets/noms.py`: change both together (the same bytes are tested on each side). Names stay in two long strings, because 130,000 objects would use too much memory. Order: match quality, then towns, territories and large lakes, then distance from the position, or from the map centre. Bundled in the app at the user's choice, so all of Québec is searchable without a region. Not included: streets. Before an app release, delete the file and run the `noms` step if fresh names are wanted.
- **2026-12-25, territory found by name:** outlined and shown whole, with its own sheet and no status, because the status varies inside it. A named place other than a lake says that the status is only that of the marker.

- **2026-12-26, search history:** `recherche/Historique.kt` keeps the chosen place, never the typed text, at most 200, in its own DataStore file, on the phone only: never export it. Waypoints and zones are kept by number, so their names follow and deleted ones disappear. The line format is stored on the device: keep reading the old one after a change. At most three matching past searches come before the other results. In the open search bar, the magnifying glass becomes the history button, and the "Tout l'historique" link stays under the recent ones (user's choices, from sketches).

### Waypoints and zones (`points/`)

- **2026-12-24, waypoint storage:** Room, in `points/BasePoints.kt`. Every structure change needs a new version and a tested migration, never `fallbackToDestructiveMigration`. KSP writes each version's structure to `app/schemas/`: commit those files.
- **2026-12-24, waypoint altitude:** empty for points created in the app, because Android gives the height above the ellipsoid while GPX expects sea level. It is there for GPX import.
- **2026-12-24, waypoint names on the map:** `nomSurCarte` removes characters missing from the bundled fonts, such as emojis, because one missing glyph range could stop MapLibre from drawing the whole layer. Any user text drawn on the map must go through it.
- **2026-12-24, waypoint backup:** `points/CopieSecours.kt` writes `points.copie` (own binary format with a checksum) to `noBackupFilesDir` one second after each change. Restoring happens only in Room's `onCreate`: a database created while a copy exists replaces a lost one. An empty list never replaces the copy. When the database structure changes, raise the copy's `VERSION`, keep reading the old one, and update the `INSERT` statements in `BasePoints.kt`.
- **2026-12-24, corruption during use:** Room keeps the closed connection for good, so retrying is useless. The app stops, and the next launch restores the copy and tells the user.
- **2026-12-24, group colours:** stored as `CouleurPoint` codes. Never renumber them. Group names are unique, ignoring case, because GPX identifies a group by its name.
- **2026-12-26, waypoint icons:** `IconePoint` (`points/IconePoint.kt`) holds the category, texts and drawing of each icon. Its names are stored in the database, the backup copy and GPX `<sym>`: never rename one. An unknown name gives the plain pin. The marker shape (`FamilleIcones`) shows the category, and so does its colour, from the first sketch. **The group never changes the colour of an icon**: its colour is only for the plain pin (user's decision, 2026-12-26, which replaces the group's colour on icons). The shape is centred on the place; only the personal markers are pins that point to it. The selected icon gets a white disc behind it, because the marker of a place would hide it. The user removed the hiking category, and rejected an arch as a shape because it looked like a tombstone. Each icon has a `_mots` string, never shown, with common words for the search: fill it for every new icon. Database version 3, backup copy version 3 (1 and 2 are still read). The icon is ignored when looking for duplicates in a GPX file.
- **2026-12-26, adding a waypoint:** it is saved at the first touch, then `Ajout` (`points/Ajout.kt`, pure and unit tested) takes one step at a time in a panel at the bottom of the map. No title or question on a step: grey example text in the fields, and names for TalkBack only (user's decision). Order chosen by the user: name, icon, group. A single panel with everything was rejected as too much, and a full screen as not fluid. Every answer is written at once by `TravailCarte.completer`, in order (`Execution.enchainer`), so closing loses nothing. "Annuler" deletes the point, and is offered only until the summary has been shown. The keyboard opens only when the field is touched. The full form stays for existing points.
- **2026-12-26, dragging a waypoint:** `GlissementPoint` takes the gesture after a long press on a point, or at once for the point being added. Saved on release: `Selection.Deplace` keeps the old place and altitude for "Annuler". The point is drawn directly during the drag, never through the state of the screen.
- **2026-12-26, overlapping waypoints:** `superposes` (`CouchesPoints.kt`) lists the markers that cover the nearest one, even if they are not under the finger. A single one opens directly. Only the user's own points, not the other layers.
- **2026-12-26, bottom panel:** `EtatCarte.bas` is what the bottom panel shows (adding, list, undo). It takes the place of the buttons, and a tap beside it only closes it.
- **2026-12-24, moving a waypoint:** the new place is chosen on the map screen (`PanneauDeplacement`) and written only by `deplacerPoint`, which changes the coordinates and clears the altitude. The form is hidden meanwhile and keeps its unsaved text in its own `SaveableStateHolder`: call `removeState` when it closes.
- **2026-12-25, waypoint and zone button:** `BarrePoints` widens to the left into one connected bar of three icons, and its pin becomes a cross. Icons only, chosen by the user over icons with words: holding one shows its name, and TalkBack reads it. The separate menu of 0.1.22 was replaced at the user's request. It opens in 260 ms and closes in 140 ms, without bounce. A choice runs only once the bar has closed. The progress is read only during layout and drawing. "Ajouter un point" waits for a tap on the map (`PanneauPlacement`). Drawing does not start from the sheet of a tapped place.
- **2026-12-25, zones:** table `zone`, database version 2, backup copy version 2 (version 1 is still read). The outline is text written by `ConversionForme`: never change that format without a migration. It holds holes and several parts, which an imported file may have, but only a simple polygon of at most `MAXIMUM_COINS` corners can be edited. Zones share the waypoints' groups. `couleur` is null to follow the group, or a `CouleurPoint` code (user's request): the same eight colours as groups, readable on the map and the imagery.
- **2026-12-25, drawing a zone:** `Dessin` (`points/Dessin.kt`) is pure and unit tested; the map only reports which corner or side middle is under the finger. One tap per corner (user's decision): no freehand, squares or circles. Corners are then dragged; tapping one, then its new place, was rejected by the user. `Glissement` (`VueCarte.kt`) takes a gesture only if it starts on a corner or a side middle, so the map still pans elsewhere. The state during a drag is read only by `PanneauDessin`: never put it in state read by the whole screen. Tapping the first corner closes the outline. A crossed outline cannot be saved. `Navigation` holds the drawing, so it survives a rotation and the naming form, but not a forced stop of the app.
- **2026-12-25, look of a drawing:** thin pink line, small white corners with a pink ring, tiny dots at the side middles, and a halo around the selected corner or the first one when it can close the zone. Chosen by the user from four sketches; solid dots, permanent halos and the app's blue were not kept. The drawn dots are much smaller than the touch radius: change one without the other.
- **2026-12-25, tapping a zone:** only its outline or name opens its sheet. Inside, a tap still describes the land, with a link to the zone: never let a zone hide the land status.
- **2026-12-24, GPX reading:** the platform SAX parser (`points/fichiers/Gpx.kt`), not `XmlPullParser`, which is a stub in JVM tests. Any `DOCTYPE` is refused, so no entity is ever read. Files over 10,000 waypoints are refused, and long texts are cut to the form's limits: a very large text would make the row unreadable.
- **2026-12-24, GPX duplicates:** same name, note, place, altitude and group. The creation date is ignored, because other apps drop or round it. A waypoint without a name gets its coordinates as its name, so it is recognized on the next import.
- **2026-12-27, limits on imported files:** checked while reading, before anything is kept: `FluxBorne` counts the bytes (50 MB for XML, 20 MB for GeoJSON), `PROFONDEUR_MAXIMALE` the nesting, `ValeursJson` the JSON values, `LecteurKml` the corners before cleaning. A new format or field must go through them. Use only strict `android.util.JsonReader` for GeoJSON, never `JSONTokener`, which recurses without a limit.
- **2026-12-27, files of other apps:** always read through `lireAvecDelai` (`LectureAnnulable.kt`), because another app can block the opening or the reading forever. It has three threads of its own and never makes the screen wait. An app that ignores the cancellation keeps one thread until TLQC restarts.
- **2026-12-27, KML notes:** many KML readers show `description` as HTML. A note containing `<` or `&` is written as HTML-escaped text, with a `noteHtml` mark in `ExtendedData` so that the app reads it back unchanged. Never write the raw note elsewhere in the file.
- **2026-12-25, KML and GeoJSON:** `lireFichier` (`points/fichiers/LectureFichier.kt`) recognizes the format from the content. KML goes through the same guarded SAX parser as GPX, and the nearest `Folder` gives the group. GeoJSON uses `JsonReader`, a stub in JVM tests, so all the rules are in `zonesGeoJson`, which takes plain maps and lists. Coordinates outside degrees, as in a projected file, are refused. Points and lines are counted and left out. Never write a KML `TimeStamp`: Google Earth would hide the zone outside that date.
- **2026-12-24, "Ouvrir avec":** the manifest accepts `application/octet-stream`, because even Android 17 gives `.gpx` files that type, often without their name. The activity is `singleTask`, so opening a file never creates a second map.

## The user

New to Android: explain steps plainly, give exact commands, and say what they should see. Works on an Apple Silicon Mac and tests on an emulator and a USB phone.
