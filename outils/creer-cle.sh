#!/bin/bash
# Crée la clé qui signe les APK publiés. À lancer une seule fois.
# Android refuse toute mise à jour signée par une autre clé : une clé perdue ne se remplace pas.
set -euo pipefail

racine="$(cd "$(dirname "$0")/.." && pwd)"
dossier="$HOME/territoire-libre-signature"
proprietes="$racine/keystore.properties"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"

if [ -e "$dossier" ] || [ -e "$proprietes" ]; then
  echo "Erreur : une clé existe déjà. Rien n'a été modifié." >&2
  exit 1
fi

umask 077
mkdir "$dossier"
# Le mot de passe passe par l'environnement : il n'apparaît ni à l'écran ni dans la liste des processus.
MOT_DE_PASSE="$(openssl rand -hex 24)"
export MOT_DE_PASSE
"$JAVA_HOME/bin/keytool" -genkeypair -keystore "$dossier/territoire-libre.jks" -storetype PKCS12 \
  -alias territoire-libre -keyalg RSA -keysize 4096 -validity 18250 \
  -dname "CN=Territoire Libre" -storepass:env MOT_DE_PASSE
cat > "$dossier/keystore.properties" <<FIN
fichier=$dossier/territoire-libre.jks
alias=territoire-libre
motDePasse=$MOT_DE_PASSE
FIN
cp "$dossier/keystore.properties" "$proprietes"

echo "Clé créée dans $dossier"
echo "Copiez ce dossier au complet dans un endroit sûr, hors de ce Mac (gestionnaire de mots de passe, clé USB)."
echo "Ne le partagez pas et ne le placez jamais dans git."
