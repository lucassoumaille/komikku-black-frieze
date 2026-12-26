#!/usr/bin/env bash
# À lancer UNE fois (PC, Termux ou Codespace ; il faut Java). Crée la clé qui signe tes APK.
set -euo pipefail
umask 077
f=komikku-noir.p12
[ -e "$f" ] && { echo "$f existe déjà, je ne l'écrase pas."; exit 1; }
mdp=$(LC_ALL=C tr -dc 'A-Za-z0-9' < <(head -c 4096 /dev/urandom) | cut -c1-32)
MDP="$mdp" keytool -genkeypair -keystore "$f" -storetype PKCS12 -alias noir -storepass:env MDP \
  -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Komikku Noir"
echo "$mdp" > komikku-noir.motdepasse.txt
base64 < "$f" | tr -d '\n' > komikku-noir.base64.txt
cat <<TXT

Sur GitHub : Settings > Secrets and variables > Actions > New repository secret
  CLE_BASE64        = contenu de komikku-noir.base64.txt
  CLE_MOT_DE_PASSE  = contenu de komikku-noir.motdepasse.txt

SAUVEGARDE $f et le mot de passe hors de ce dossier : sans eux, plus de mise à jour possible
(il faudrait désinstaller l'appli). Ne les partage et ne les commite jamais.
TXT
