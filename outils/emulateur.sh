#!/bin/bash
# Démarre le téléphone virtuel et attend qu'il soit prêt.
# Les arguments supplémentaires sont transmis à l'émulateur, par exemple -no-window.
set -euo pipefail

sdk="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
avd="territoire-libre"
adb="$sdk/platform-tools/adb"
journal="${TMPDIR:-/tmp}/territoire-libre-emulateur.log"

if [ ! -x "$sdk/emulator/emulator" ] || [ ! -x "$adb" ]; then
  echo "Erreur : émulateur introuvable. Lancer d'abord outils/installer-env.sh" >&2
  exit 1
fi

if "$adb" devices | grep -q '^emulator-'; then
  echo "Un émulateur est déjà en marche."
  exit 0
fi

echo "Démarrage de l'émulateur (une minute ou deux la première fois)..."
nohup "$sdk/emulator/emulator" -avd "$avd" "$@" >"$journal" 2>&1 &
pid=$!

for _ in $(seq 150); do
  if ! kill -0 "$pid" 2>/dev/null; then
    echo "Erreur : l'émulateur s'est arrêté. Journal : $journal" >&2
    tail -n 15 "$journal" >&2
    exit 1
  fi
  if [ "$("$adb" -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
    echo "Émulateur prêt."
    exit 0
  fi
  sleep 2
done

echo "Erreur : l'émulateur n'est pas prêt après 5 minutes. Journal : $journal" >&2
exit 1
