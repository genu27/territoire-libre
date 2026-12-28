#!/usr/bin/env bash
# Écrit « application=oui » si la dernière fusion touche un fichier qui peut changer l'application ou ses tests, sinon « application=non ».
# Dans le doute, la réponse est oui : seuls les fichiers de cette liste sont sans effet. Pour les vérifications de GitHub.
set -euo pipefail

sans_effet='^(docs/|\.claude/|outils/|(AGENTS|CLAUDE|PLAN|README)\.md$|LICENSE$|NOTICE$|\.gitignore$|\.github/workflows/donnees\.yml$)'
fichiers="$(git diff --name-only --no-renames "${1:-HEAD^1}" "${2:-HEAD}")"
application=non
while IFS= read -r fichier; do
  # codes.json est lu par les tests de l'application.
  if [ "$fichier" = outils/paquets/codes.json ] || { [ -n "$fichier" ] && ! [[ "$fichier" =~ $sans_effet ]]; }; then
    application=oui
    echo "À cause de $fichier" >&2
    break
  fi
done <<< "$fichiers"
echo "application=$application"
