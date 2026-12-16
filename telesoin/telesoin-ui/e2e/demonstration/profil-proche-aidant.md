# Profil proche aidant — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-proche-aidant.json`](donnees/profil-proche-aidant.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `proche.demonstration` — Proche aidant de Louise Tremblay (clé `proche` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_PROCHE` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« portée définie par le consentement de l'usager ») ; `OVH-A-9` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 9 du film : le proche, dans la limite de ce qui est consenti |
| Écrans ouverts au profil | 3 écrans (`OVH-A-9`) : `/mes-acces`, `/messagerie`, `/nouveautes` |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- L'accès du proche au suivi de Louise Tremblay est actif (données de démonstration) ; il n'est pas modifié pendant le film.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Aucune écriture hors du message envoyé.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/mes-acces` | 45 s |
| 2 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/mes-acces` | 60 s |
| 3 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/messagerie` | 50 s |
| 4 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/messagerie` | 40 s |
| | **Total** | | | **3 min 15 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le proche aidant se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil proche aidant — DEMO-PRO-01.
- **Écran** : `/mes-acces` — titre « Les personnes que j'accompagne ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `proche.demonstration` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | Le proche aidant de Louise Tremblay se connecte. Il voit les personnes qu'il accompagne. |
| 2 | Laisser l'accueil se charger, sans aucun geste | « Les personnes que j'accompagne » : Louise Tremblay, et ce qu'elle lui permet | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Chaque portée est accordée séparément par la personne suivie ; ce qui n'est pas autorisé est dit aussi.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil proche aidant — DEMO-PRO-02.
- **Écran** : menu Mon suivi → `/mes-acces` — titre « Les personnes que j'accompagne ».
- **État de départ** : Accueil du proche.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer la carte de Louise Tremblay | Les trois portées que Louise Tremblay lui accorde | Consulter ses mesures, en saisir pour elle, être prévenu de ce qui la concerne : chaque portée est accordée séparément. |
| 2 | Pointer « qui vous a autorisé » | Louise Tremblay elle-même | C'est Louise Tremblay qui a ouvert cet accès, depuis son propre compte. |
| 3 | « Ouvrir son suivi » | Son espace, dans la limite consentie | Il ouvre son suivi : seulement ce qui est consenti. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les trois portées sont affichées, chacune sur sa ligne.
- Tenue ≥ 1,2 s après chaque geste ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le suivi de Louise Tremblay reste ouvert.

## Diapositive 3 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Il écrit à l'équipe de Louise Tremblay : la messagerie reste bornée à l'équipe responsable.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil proche aidant — DEMO-PRO-03.
- **Écran** : menu Messages (barre du haut) → `/messagerie` — titre « Messagerie et appels ».
- **État de départ** : Suivi de Louise Tremblay.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Barre du haut → « Messages », puis la conversation de Louise Tremblay | Le fil de l'équipe de Louise Tremblay | Il ouvre la messagerie : le fil de l'équipe de Louise Tremblay. |
| 2 | Taper « Louise a bien pris ses médicaments ce matin. », « Envoyer » | Le message à son nom, avec sa qualité de proche | Son message s'affiche à son nom, comme proche aidant. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'auteur est nommé, jamais par un identifiant.
- Tenue ≥ 1,2 s après chaque geste ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La messagerie reste ouverte.

## Diapositive 4 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Ce que le profil proche aidant ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil proche aidant — DEMO-PRO-04.
- **Écran** : `/messagerie`.
- **État de départ** : Messagerie.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/registre-usagers` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | Le registre des usagers lui est fermé : il ne voit que la personne qui l'a autorisé. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/registre-usagers` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/registre-usagers` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/taches` et `GET /api/tableau-bord/cohorte` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour le personnel de la résidence (acte 10).

