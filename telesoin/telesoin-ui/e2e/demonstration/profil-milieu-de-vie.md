# Profil personnel de milieu de vie (résidence) — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-milieu-de-vie.json`](donnees/profil-milieu-de-vie.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `rpa.demonstration` — Personnel de résidence (clé `milieuDeVie` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_MILIEU_VIE` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« Personnel de ressource intermédiaire ou de résidence privée pour aînés — saisie assistée ») ; `OVH-A-7` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 10 du film : la résidence, dans la limite de ce que chaque résident consent |
| Écrans ouverts au profil | 3 écrans (`OVH-A-7`) : `/mes-acces`, `/messagerie`, `/nouveautes` |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- Au moins un résident a accordé un accès au compte de la résidence (données de démonstration) ; sinon la diapositive 2 montre « Aucun accès pour l'instant » et la narration le dit.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Aucune écriture.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/mes-acces` | 45 s |
| 2 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/mes-acces` | 50 s |
| 3 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/mes-acces` | 40 s |
| | **Total** | | | **2 min 15 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le personnel de la résidence se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil milieu de vie — DEMO-MDV-01.
- **Écran** : `/mes-acces` — titre « Les personnes que j'accompagne ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `rpa.demonstration` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | Le personnel d'une résidence pour aînés se connecte. Il ne voit que les résidents qui l'ont autorisé. |
| 2 | Laisser l'accueil se charger, sans aucun geste | Les résidents qui l'ont autorisé, et rien d'autre | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : La saisie assistée, pour un résident, dans la limite de ce qu'il a consenti.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil milieu de vie — DEMO-MDV-02.
- **Écran** : menu Mon suivi → `/mes-acces` — titre « Les personnes que j'accompagne ».
- **État de départ** : Accueil.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer la carte d'un résident | Ses portées : par exemple « Transmettre une mesure » autorisé ou « non autorisé » | Pour chaque résident, ce qu'il permet : par exemple, transmettre une mesure pour lui. |
| 2 | « Ouvrir son suivi » | L'espace du résident, borné à la portée | Il ouvre son suivi : seulement ce qui est consenti. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les portées affichées sont celles de l'accès accordé (lecture API hors champ).
- Tenue ≥ 1,2 s après chaque geste.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le suivi reste ouvert.

## Diapositive 3 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Ce que le profil milieu de vie ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil milieu de vie — DEMO-MDV-03.
- **Écran** : `/mes-acces`.
- **État de départ** : Suivi d'un résident.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/cohorte` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | La cohorte de l'établissement lui est fermée : la résidence n'est pas l'équipe de soins. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/cohorte` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/cohorte` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/taches` et `GET /api/tableau-bord/cohorte` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour le magasinier (acte 11).

