#!/bin/bash
# Installe un échantillon de la carte de base (Shawinigan et parc de la Mauricie, environ 15 Mo)
# dans la version de débogage de l'application, sur l'émulateur ou le téléphone branché.
# Provisoire : l'écran d'installation (étape 5 de PLAN.md) le remplacera.
#
#   outils/carte-essai.sh            ajoute l'échantillon en région 04
#   outils/carte-essai.sh retirer    le retire
set -euo pipefail

app="ca.territoirelibre.app"
region=4
zone="-73.3,46.4,-72.5,47.0"
dossier="$(cd "$(dirname "$0")/.." && pwd)/donnees/essai"
recepteur="$app/.InstallationEssai"

if ! adb shell pm path "$app" >/dev/null 2>&1; then
  echo "Erreur : application absente ou aucun appareil. Lancer d'abord ./gradlew installDebug" >&2
  exit 1
fi

if [ "${1:-}" = "retirer" ]; then
  adb shell am broadcast -n "$recepteur" --ei region $region >/dev/null
  echo "Échantillon retiré."
  exit 0
fi

mkdir -p "$dossier"
if [ ! -f "$dossier/base.mbtiles" ]; then
  # Protomaps ne conserve que les versions récentes : prendre la dernière disponible.
  for jours in 0 1 2 3 4 5 6 7; do
    date="$(date -u -v-"${jours}"d +%Y%m%d)"
    adresse="https://build.protomaps.com/$date.pmtiles"
    curl -sfI -o /dev/null "$adresse" && break
    adresse=""
  done
  if [ -z "$adresse" ]; then
    echo "Erreur : aucune version récente de Protomaps n'est accessible." >&2
    exit 1
  fi
  echo "Extraction de la version $date..."
  pmtiles extract "$adresse" "$dossier/base.pmtiles" --bbox="$zone" >/dev/null 2>&1
  tile-join -q -f -pk -o "$dossier/base.partiel.mbtiles" "$dossier/base.pmtiles"
  mv "$dossier/base.partiel.mbtiles" "$dossier/base.mbtiles"
fi

# run-as ne peut lire que les fichiers rendus accessibles par adb.
adb push "$dossier/base.mbtiles" /data/local/tmp/essai.mbtiles >/dev/null
adb shell "run-as $app sh -c 'mkdir -p files && cp /data/local/tmp/essai.mbtiles files/essai.mbtiles'"
adb shell rm /data/local/tmp/essai.mbtiles
adb shell am broadcast -n "$recepteur" --ei region $region --es paquet essai.mbtiles >/dev/null
echo "Échantillon envoyé. Zoomer sur Shawinigan, au nord de Trois-Rivières."
