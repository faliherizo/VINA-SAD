# Profil parc d'appareils (magasinier) — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-parc.json`](donnees/profil-parc.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `magasin.capitale` — Magasinier du parc (clé `magasinier` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_PARC` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« Attribution, états et logistique des appareils ») ; `OVH-A-5` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 11 du film (clôture) : la logistique, sans aucune donnée de santé |
| Écrans ouverts au profil | 6 écrans (`OVH-A-5`) : `/parc`, `/objets-connectes`, `/integration`, `/console-objets`, `/taches`, `/nouveautes` |

**Préalables** (hors champ, par l'API) :

- Le parc reçoit, hors champ, les appareils de `appareils` (diapositive 2) s'ils n'y sont pas : une plateforme neuve a un parc vide.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Aucune écriture à l'écran : le parc est lu, non modifié. Les appareils posés hors champ restent au parc.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/accueil` | 45 s |
| 2 | Intégration progressive des professions, programmes et territoires | 12.1 | `/parc` | 45 s |
| 3 | Intégration progressive des professions, programmes et territoires | 12.1 | `/parc` | 40 s |
| | **Total** | | | **2 min 10 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le magasinier se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil parc — DEMO-PRC-01.
- **Écran** : `/accueil` — titre « Bonjour ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `magasin.capitale` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | Le magasinier du parc se connecte : les appareils, leurs états, leur logistique. |
| 2 | Laisser l'accueil se charger, sans aucun geste | L'accueil du magasinier : le parc d'appareils et les objets connectés, en français | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, une rubrique après l'autre, puis ouvrir le parc depuis son accueil | Les rubriques du profil, en français, et seulement elles ; puis le parc d'appareils | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le parc reste à l'écran.

## Diapositive 2 — Intégration progressive des professions, programmes et territoires (critère 12.1)

**Ce que montre la diapositive** : Un module activé pour l'établissement (télésurveillance) a son propre rôle, borné à son métier : le parc des appareils.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires » — profil parc — DEMO-PRC-02.
- **Écran** : menu Administration → `/parc` — titre « Parc d'appareils ».
- **État de départ** : Parc.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Filtrer les appareils par état (« Actif au domicile », « Défaut signalé »), revenir à tous les états, puis avancer d'une page et revenir | Les appareils et leurs états | Chaque appareil, son état, sa date d'attribution : le magasinier filtre son parc, et le parcourt page par page. |
| 2 | Pointer les en-têtes des colonnes | Numéro de série, famille, état, usager (référence abrégée), attribution, cycles : aucune donnée clinique | Aucune donnée de santé ne paraît ici. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun NAM dans `main`.
- Tenue ≥ 1,2 s après chaque geste.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le parc reste ouvert.

## Diapositive 3 — Intégration progressive des professions, programmes et territoires (critère 12.1)

**Ce que montre la diapositive** : Ce que le profil parc ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires » — profil parc — DEMO-PRC-03.
- **Écran** : `/parc`.
- **État de départ** : Parc.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/registre-usagers` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis l'accueil, avec la raison du refus | Le registre des usagers lui est refusé : il gère des appareils, pas des dossiers. |
| 2 | Survoler les rubriques du profil | Aucune entrée ne mène à `/registre-usagers` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/registre-usagers` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/tableau-bord/cohorte` et `GET /api/administration/comptes` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Fin du film : menu du compte → « Se déconnecter » ; dernier carton « Fin de la démonstration ».

