#!/usr/bin/env python3
"""Greffe Komikku Noir sur une copie des sources officielles.

    python3 outils/integrer.py DOSSIER_KOMIKKU --version 1.14.2.3 --depot moi/komikku-noir

Tout notre code est dans ajouts/. Ici, seulement quelques accroches repérées par motif plutôt que par
numéro de ligne, pour survivre aux mises à jour. Une accroche introuvable arrête tout : mieux vaut
pas de release qu'une release sans la fonction.
"""
import argparse
import re
import shutil
import sys
from pathlib import Path

LECTEUR = "app/src/main/java/eu/kanade/tachiyomi/ui/reader/viewer/webtoon"


def remplacer(racine, fichier, motif, par, nombre=1):
    chemin = racine / fichier
    if not chemin.is_file():
        sys.exit(f"ERREUR : {fichier} n'existe plus chez Komikku")
    texte, n = re.subn(motif, par, chemin.read_text(encoding="utf-8"), flags=re.M)
    if n != nombre:
        sys.exit(f"ERREUR : {fichier} : motif trouvé {n} fois au lieu de {nombre}\n  {motif}")
    chemin.write_text(texte, encoding="utf-8")
    print(f"ok  {fichier}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("sources", type=Path)
    ap.add_argument("--version", required=True)
    ap.add_argument("--depot", required=True)
    a = ap.parse_args()
    if not re.fullmatch(r"\d+(\.\d+){3}", a.version) or not re.fullmatch(r"[\w.-]+/[\w.-]+", a.depot):
        sys.exit("ERREUR : version (X.Y.Z.N) ou dépôt (nom/depot) invalide")
    s = a.sources
    if (s / "app/src/main/java/noir").exists():
        sys.exit("ERREUR : ces sources sont déjà modifiées")

    # --- La fonction ---
    remplacer(s, f"{LECTEUR}/WebtoonPageHolder.kt",
              r"process\(Buffer\(\)\.readFrom\(it\)\)",
              "noir.FondNoir.traiter(process(Buffer().readFrom(it)))")
    # « () » : préférences en fonctions jusqu'à la 1.14, en propriétés ensuite
    remplacer(s, f"{LECTEUR}/WebtoonConfig.kt",
              r"^( *)(readerPreferences\.webtoonSidePadding(?:\(\))?\s*\n\s*\.register)",
              r"\1noir.FondNoir.actif.register({}, { imagePropertyChangedListener?.invoke() })" "\n\n" r"\1\2")
    remplacer(s, "app/src/main/java/eu/kanade/presentation/reader/settings/ReadingModePage.kt",
              r"^    CheckboxItem\(\n[^\n]*pref_crop_borders\),\n"
              r"(?=[^\n]*\.(?:cropBordersWebtoon|cropBordersContinuousVertical)\b)",
              "    CheckboxItem(label = noir.FondNoir.libelle, pref = noir.FondNoir.actif)\n\n" r"\g<0>", 2)

    # --- L'identité : appli distincte, mises à jour prises dans notre dépôt ---
    remplacer(s, "app/build.gradle.kts", r'applicationId = "app\.komikku"', 'applicationId = "app.komikku.noir"')
    # versionCode reste celui de Komikku : ses migrations de données en dépendent
    remplacer(s, "app/build.gradle.kts", r'versionName = "[^"]+"', f'versionName = "{a.version}"')
    remplacer(s, "app/src/main/java/eu/kanade/tachiyomi/data/updater/AppUpdateChecker.kt",
              r'"komikku-app/komikku"', f'"{a.depot}"')
    remplacer(s, "i18n/src/commonMain/moko-resources/base/strings.xml",
              r'(<string name="app_name"[^>]*>)[^<]*<', r"\1Komikku Noir<")
    remplacer(s, "app/src/main/res/drawable/ic_launcher_background.xml", r'"#FAFAFA"', '"#101014"')

    shutil.copytree(Path(__file__).resolve().parent.parent / "ajouts", s, dirs_exist_ok=True)
    print("ok  ajouts/")


if __name__ == "__main__":
    main()
