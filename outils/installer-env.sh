#!/bin/bash
# Installe les outils de développement : données cartographiques, SDK Android et émulateur.
# Peut être relancé sans danger : ce qui est déjà présent est conservé.
# L'installation du SDK suppose l'acceptation des conditions de Google :
# https://developer.android.com/studio/terms
set -euo pipefail

if [ "$(uname -s)-$(uname -m)" != "Darwin-arm64" ]; then
  echo "Erreur : ce script est prévu pour un Mac Apple Silicon." >&2
  exit 1
fi
if ! command -v brew >/dev/null; then
  echo "Erreur : Homebrew est requis. Voir https://brew.sh" >&2
  exit 1
fi

racine="$(cd "$(dirname "$0")/.." && pwd)"
prefixe="$(brew --prefix)"
sdk="${ANDROID_HOME:-$prefixe/share/android-commandlinetools}"
bin="$prefixe/share/android-commandlinetools/cmdline-tools/latest/bin"
avd="territoire-libre"
image="system-images/android-37.0/google_apis/arm64-v8a"

echo "==> Outils Homebrew"
export HOMEBREW_NO_INSTALL_UPGRADE=1 HOMEBREW_NO_INSTALL_CLEANUP=1
brew install openjdk@21 gdal tippecanoe pmtiles python xz gh
[ -x "$bin/android" ] || brew install --cask android-commandlinetools

export JAVA_HOME="$prefixe/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$sdk"

echo "==> SDK Android (environ 2 Go au premier passage)"
"$bin/android" --no-metrics --sdk="$sdk" sdk install --no-downgrade \
  platform-tools emulator platforms/android-37.2 build-tools/37.0.0 "$image"

echo "==> Téléphone virtuel"
if "$sdk/emulator/emulator" -list-avds | grep -qx "$avd"; then
  echo "« $avd » existe déjà."
else
  # « no » : refuser la personnalisation du profil matériel.
  echo no | "$bin/avdmanager" create avd --name "$avd" \
    --package "$(echo "$image" | tr / ';')" --device pixel_9
fi

# Gradle lit l'emplacement du SDK dans ce fichier, qui n'est pas versionné.
if [ ! -f "$racine/local.properties" ]; then
  echo "sdk.dir=$sdk" > "$racine/local.properties"
fi

echo
echo "Installation terminée. Pour démarrer l'émulateur : outils/emulateur.sh"
