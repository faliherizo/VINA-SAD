# Profil super-administration de la plateforme (exploitation) — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-superadmin.json`](donnees/profil-superadmin.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `exploitation` — Exploitation de la plateforme (clé `exploitation` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_SUPER_ADMIN` |
| Source du compte | Liquibase `028-registre-des-etablissements.sql` (compte `exploitation`, rôle `ROLE_TS_SUPER_ADMIN`) ; `Role.java` ; plan de navigation, groupe « Administration », entrées `/exploitation/**` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 1 du film (ouverture) : la plateforme unique, ses établissements et ses modules |
| Écrans ouverts au profil | 16 écrans (`OVH-A-6`) : `/exploitation` et ses 14 sous-écrans, `/nouveautes` |

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Aucune écriture : ce profil ne fait que lire (le catalogue des modules ne se modifie pas pendant le film).

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/exploitation` | 50 s |
| 2 | Intégration progressive des professions, programmes et territoires | 12.1 | `/exploitation/vue-d-ensemble` | 55 s |
| 3 | Intégration progressive des professions, programmes et territoires | 12.1 | `/exploitation/modules` | 60 s |
| 4 | Intégration progressive des professions, programmes et territoires | 12.1 | `/exploitation/modules` | 40 s |
| | **Total** | | | **3 min 25 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : L'exploitant de la plateforme se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil super-administration — DEMO-SUP-01.
- **Écran** : `/exploitation` — titre « Registre des établissements ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `exploitation` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | L'exploitant de la plateforme se connecte. Il ouvre le registre des établissements : deux établissements, sur une seule et même plateforme. |
| 2 | Laisser l'accueil se charger, sans aucun geste | Le registre des établissements : deux établissements, SQ-CN et SQ-AT, sur la même plateforme | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Intégration progressive des professions, programmes et territoires (critère 12.1)

**Ce que montre la diapositive** : Les établissements s'ajoutent à une plateforme unique, sans la dédoubler : vue d'ensemble, sans aucune donnée de santé.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires » — profil super-administration — DEMO-SUP-02.
- **Écran** : menu Administration → `/exploitation/vue-d-ensemble` — titre « Vue d'ensemble des établissements ».
- **État de départ** : Registre des établissements, laissé par la diapositive 1.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Vue d'ensemble des établissements » | Une ligne par établissement : état, licences utilisées sur le plafond, modules actifs, administrateurs actifs, dernier incident | La vue d'ensemble donne, pour chaque établissement, son état, ses licences d'intervenants utilisées sur le plafond, ses modules actifs et ses administrateurs. |
| 2 | Filtre « Licences » → « En alerte seulement », « Afficher », puis revenir à « Toutes » | Le décompte « Établissements retenus : x sur 2 » change puis revient | Elle se filtre : par état, par licences en alerte, par établissement sans administrateur actif. |
| 3 | Pointer la ligne de SQ-CN, puis celle de SQ-AT | Deux établissements, deux configurations, une seule plateforme | Chaque établissement a sa configuration ; la plateforme, elle, reste une. |
| 4 | S'arrêter sur les colonnes | Aucune colonne ne porte un nom d'usager ni une donnée clinique | Rien ici ne touche à la santé : l'exploitant n'en voit aucune. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les deux établissements `SQ-CN` et `SQ-AT` sont visibles ; « Établissements retenus » revient à « 2 sur 2 ».
- Aucun NAM ni nom d'usager dans `main` (expression régulière du NAM : aucune correspondance).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La vue d'ensemble reste à l'écran ; la suite passe par le menu.

## Diapositive 3 — Intégration progressive des professions, programmes et territoires (critère 12.1)

**Ce que montre la diapositive** : Les modules s'activent par paramètre, établissement par établissement : le catalogue des modules.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires » — profil super-administration — DEMO-SUP-03.
- **Écran** : menu Administration → `/exploitation/modules` — titre « Catalogue des modules ».
- **État de départ** : Vue d'ensemble des établissements.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Catalogue des modules » | Le tableau : module, version, prérequis, nature, offre (permissions, référentiels, réglages), état ; « n module(s) au catalogue » | Le catalogue des modules. Chacun porte sa version, ce qu'il requiert, et ce qu'il offre : permissions, référentiels, réglages. |
| 2 | Pointer la colonne « Nature » : une ligne « Socle, toujours actif », puis une ligne « Activable par établissement » | Les deux natures côte à côte | Le socle est toujours actif ; les autres modules s'activent établissement par établissement, sans rien réinstaller. |
| 3 | Déplier l'offre d'un module activable (ses réglages) | Les clés de réglage du module, en mots | Un établissement intègre ainsi une nouvelle pratique plus tard : c'est la même plateforme qui s'étend. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les deux natures « Socle, toujours actif » et « Activable par établissement » sont visibles.
- Aucun bouton d'enregistrement n'est cliqué (lecture seule pendant le film).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le catalogue reste à l'écran.

## Diapositive 4 — Intégration progressive des professions, programmes et territoires (critère 12.1)

**Ce que montre la diapositive** : Ce que le profil super-administration ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires » — profil super-administration — DEMO-SUP-04.
- **Écran** : `/exploitation/modules`.
- **État de départ** : Catalogue des modules.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/taches` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | L'exploitant tente d'ouvrir les tâches de suivi d'un établissement : c'est refusé. Il administre la plateforme, pas les soins. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/taches` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/taches` ; le titre de l'écran permis est visible.
- Lus hors champ par le spec avec le témoin de session : `GET /api/taches` et `GET /api/tableau-bord/cohorte` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : l'écran de connexion de l'application s'affiche, prêt pour l'administratrice (acte 2).

