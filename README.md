# Komikku Noir

[Komikku](https://github.com/komikku-app/komikku) officiel, plus une option qui noircit les marges blanches des
webtoons sans toucher aux cases ni aux bulles. Projet personnel, non affilié à Komikku.

Ce dépôt ne contient **pas** le code de Komikku, seulement notre ajout :

| | |
|---|---|
| `ajouts/` | Nos fichiers Kotlin : la détection (`Noircisseur.kt`), le lien avec le lecteur (`FondNoir.kt`), les tests |
| `outils/integrer.py` | Greffe ces fichiers sur les sources officielles |
| `.github/workflows/release.yml` | Toutes les 6 h : nouvelle release officielle ? greffe, tests, compilation, signature, publication |

## Mise en route (une seule fois)

1. **Dépôt public.** Sinon l'appli ne peut pas y lire ses mises à jour. Vérifie que l'onglet *Actions* est activé.
2. **Clé de signature.** Lance `outils/creer-cle.sh` (PC, Termux ou Codespace, avec Java) et ajoute les deux secrets
   qu'il indique. **Sauvegarde la clé** : la perdre oblige à désinstaller l'appli pour la suite.
3. **Première release.** *Actions > Suivre Komikku > Run workflow*. L'APK arrive dans *Releases*.
   En cas de doute, prends celui sans nom d'architecture.

## Dans l'appli

- Lecteur > réglages > mode de lecture : case **Fond noir (marges blanches)**, active par défaut. Décochée, la frise
  d'origine revient : les images enregistrées ne sont jamais modifiées. Marche aussi sur les chapitres téléchargés.
- Mets aussi la couleur de fond du lecteur sur noir, pour les espaces entre les pages.
- L'appli s'installe **à côté** du Komikku officiel. Pour transférer ta bibliothèque : sauvegarde dans l'un,
  restauration dans l'autre.

## Mises à jour

Au choix, un seul des deux suffit :

- **Dans l'appli** : Komikku Noir vérifie lui-même les releases de ce dépôt.
- **Obtainium** : *Ajouter une appli*, colle l'adresse de ce dépôt. Laisse activé le filtrage des APK par architecture ;
  s'il propose quand même plusieurs fichiers, prends `arm64-v8a` (téléphones récents) ou celui sans architecture.
  Filtre possible : `arm64-v8a`.

## Versions

`1.14.2.3` = Komikku 1.14.2, 3e révision de notre ajout. Modifier `ajouts/` sur `main` publie aussi une mise à jour.

## Si Komikku change trop

La construction s'arrête sans rien publier et ouvre un ticket (*issue*) avec le journal. L'appli installée continue
de marcher. Il faut alors adapter le motif signalé dans `outils/integrer.py`.

## Limites

- Bulles ouvertes ou sans contour : elles deviennent noires, avec texte clair ou contour clair.
- Dégradés vers le blanc : coupure nette avec le noir.
- La synchronisation Google Drive ne marche pas : elle demande des identifiants propres à l'appli officielle.

Licence Apache 2.0, comme Komikku.
