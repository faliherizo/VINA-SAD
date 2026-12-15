# Profil usager — portail web et application mobile — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-usager.json`](donnees/profil-usager.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `louise.tremblay` — Louise Tremblay, usagère (clé `usagere` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_USAGER` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« ne voit que son dossier ») ; `OVH-A-8` ; onglets mobiles de `e2e/appel-et-messagerie/appel-et-messagerie-usager-infirmiere.spec.ts` |
| Surface | Portail web 1280 × 800 (diapositives 1 à 5), puis application mobile (export web d'Expo, API relayée vers OVH), 360 × 800 (diapositives 6 à 9) |
| Place dans le film | Acte 8 du film : la personne suivie, chez elle |
| Écrans ouverts au profil | 3 écrans web (`OVH-A-8`) : `/mon-suivi`, `/messagerie`, `/nouveautes` ; onglets mobiles accueil, tâches, questionnaires, messages, santé, fiches, compte |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- Le suivi de Louise Tremblay a au moins une mesure attendue aujourd'hui (protocole de démonstration) ; sinon la diapositive 2 montre « rien à faire aujourd'hui » et la narration le dit.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Aucun accès n'est retiré pendant le film (le proche aidant de l'acte 9 en dépend) : l'écran « Mon compte » est lu, non modifié.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/mon-suivi` | 45 s |
| 2 | Solution et documentation en français | 1.1 | `/mon-suivi` | 50 s |
| 3 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/messagerie` | 55 s |
| 4 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/mon-suivi` | 45 s |
| 5 | File de travail filtrable des demandes | 2.1, 10.1 | `/mon-suivi` | 40 s |
| 6 | Solution et documentation en français | 1.1 | `mobile : accueil` | 55 s |
| 7 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `mobile : messages` | 45 s |
| 8 | Fiche usager complète | 3.2 | `mobile : santé` | 35 s |
| 9 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `mobile : compte` | 35 s |
| | **Total** | | | **6 min 45 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Louise Tremblay, usagère se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil usager — DEMO-USA-01.
- **Écran** : `/mon-suivi` — titre « Bonjour ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `louise.tremblay` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | Louise Tremblay, la personne suivie, se connecte à son portail. Son espace s'affiche en français, une chose à la fois. |
| 2 | Laisser l'accueil se charger, sans aucun geste | « Bonjour » : les mesures attendues aujourd'hui, en français | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Ce qui est demandé aujourd'hui : transmettre une mesure (valeur nulle refusée), dans des mots simples.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil usager — DEMO-USA-02.
- **Écran** : menu Mon suivi → `/mon-suivi` — titre « Bonjour ».
- **État de départ** : Mon suivi.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu « Accueil », « Saisir ma mesure » ; taper 0 | « Envoyer » reste inactif | Elle saisit sa mesure : tant que la valeur n'est pas supérieure à zéro, l'envoi reste inactif. |
| 2 | Taper 94, « Envoyer » | La mesure transmise, à la liste de ce qui est déjà transmis | Avec la bonne valeur, elle l'envoie : la mesure rejoint ce qu'elle a déjà transmis. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Envoyer » inactif à 0 ; la mesure apparaît à « déjà transmis ».
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Mon suivi reste ouvert.

## Diapositive 3 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Elle écrit à son équipe de soins : le message reste dans l'application, partagé avec l'équipe seulement.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil usager — DEMO-USA-03.
- **Écran** : menu Messages (barre du haut) → `/messagerie` — titre « Messagerie et appels ».
- **État de départ** : Mon suivi.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Barre du haut → « Messages », puis sa conversation | Son fil avec l'équipe | Elle ouvre sa messagerie : un seul destinataire possible, son équipe de soins. |
| 2 | Taper « Ma tension était plus basse ce matin. », « Envoyer » | Le message au fil, avec son nom | Elle écrit à son équipe : le message s'affiche au fil, à son nom. |
| 3 | Revenir à l'accueil (menu « Accueil »), pointer le rappel d'urgence | « Composez le 911 » | En cas d'urgence, cet espace ne remplace pas un appel : son écran le rappelle. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun champ de destinataire libre n'est offert.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La messagerie reste ouverte.

## Diapositive 4 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Qui voit son suivi : elle le lit dans son compte, et sait qu'elle peut retirer un accès elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil usager — DEMO-USA-04.
- **Écran** : menu Mon suivi → `/mon-compte` — titre « Mon compte ».
- **État de départ** : Messagerie.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu du compte → « Mon compte » | Les personnes qui ont accès : son proche aidant, et la portée accordée | Dans son compte, elle voit qui a accès à son suivi : son proche aidant, et ce qu'il peut faire. |
| 2 | Pointer « Retirer » sans cliquer | Le bouton, offert à elle seule | Elle peut retirer cet accès elle-même ; le retrait prend effet immédiatement. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le bouton de retrait est visible ; il n'est pas cliqué (l'acte 9 en dépend).
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Mon compte reste ouvert.

## Diapositive 5 — File de travail filtrable des demandes (critères 2.1 et 10.1)

**Ce que montre la diapositive** : Ce que le profil usager ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes · 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil usager — DEMO-USA-05.
- **Écran** : `/mon-suivi`.
- **État de départ** : Mon compte.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/demandes` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | Elle tente d'ouvrir la file des demandes de services, réservée aux intervenants : l'application la ramène à son espace. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/demandes` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/demandes` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/taches`, `GET /api/tableau-bord/cohorte`, `GET /api/administration/comptes` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » ; la diapositive suivante passe sur le téléphone de Louise Tremblay.

## Diapositive 6 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Sur le téléphone : l'application de l'usagère, en français ; ses onglets.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil usager — DEMO-USA-06.
- **Écran** : `mobile : accueil` — titre « Accueil ».
- **État de départ** : Écran de connexion de l'application mobile (360 × 800).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter (`louise.tremblay`) | L'accueil, en français | Sur son téléphone, Louise Tremblay ouvre l'application : tout est en français. |
| 2 | Parcourir les onglets : accueil, mesures, messages, santé, fiches, compte | Chaque onglet s'ouvre, sans débordement à 360 px | Ses onglets : ses mesures, ses messages, sa santé, ses fiches et questionnaires, son compte. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun débordement horizontal à 360 px ; cibles ≥ 44 px.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'onglet « Messages » s'ouvre ensuite.

## Diapositive 7 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Sur le téléphone : un message à l'infirmière, reçu par l'équipe seulement.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil usager — DEMO-USA-07.
- **Écran** : `mobile : messages` — titre « Messages ».
- **État de départ** : Onglets parcourus.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Messages », écrire « Merci pour la visite d'hier. », « Envoyer » | Le message au fil | Elle écrit à l'infirmière depuis son téléphone. |
| 2 | Rester sur le fil | Le message marqué envoyé | Le message part à son équipe de soins, et à elle seule. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Lecture API hors champ (compte de l'intervenante) : le message est au fil du dossier, auteur « Louise Tremblay ».
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les messages restent ouverts.

## Diapositive 8 — Fiche usager complète (critère 3.2)

**Ce que montre la diapositive** : Sur le téléphone : ce que l'équipe partage de son dossier de santé, à elle seule.

- **Carton-titre** (4 s, README § 4.1) : « 3.2 — Fiche usager complète » — profil usager — DEMO-USA-08.
- **Écran** : `mobile : santé` — titre « Santé ».
- **État de départ** : Messages.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Santé » | Ce que l'équipe partage avec elle | Son onglet Santé : ce que son équipe partage avec elle, et rien du dossier d'une autre personne. |
| 2 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun nom d'un autre usager à l'écran.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'onglet « Compte » s'ouvre ensuite.

## Diapositive 9 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Sur le téléphone : qui a accès à son suivi.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil usager — DEMO-USA-09.
- **Écran** : `mobile : compte` — titre « Compte ».
- **État de départ** : Santé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Compte » | Son proche aidant et sa portée | Dans son compte, sur le téléphone aussi, elle voit qui a accès à son suivi. |
| 2 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La portée du proche est la même que sur le portail web.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision ; cibles ≥ 44 px (grand public).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Fin de l'acte 8 ; retour à l'écran de connexion web pour le proche aidant (acte 9).

