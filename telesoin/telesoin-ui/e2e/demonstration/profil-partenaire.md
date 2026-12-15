# Profil partenaire du réseau (prestataire) — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-partenaire.json`](donnees/profil-partenaire.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `partenaire.demonstration` — Prestataire partenaire (VINA Aide à domicile) (clé `partenaire` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_PARTENAIRE` |
| Source du compte | Liquibase `246-compte-partenaire-de-demonstration.sql` ; `Role.java` (« n'ouvre que le portail partenaire ») ; `OVH-A-10` |
| Surface | Application web, 1280 × 800 — portail partenaire |
| Place dans le film | Acte 7 du film : le partenaire reçoit, accepte, confirme et signale |
| Écrans ouverts au profil | 2 écrans (`OVH-A-10`) : `/portail-partenaire`, `/nouveautes` |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- Le compte est rattaché au partenaire inscrit par le pilote à l'acte 4 (fait par l'API, comme dans la section 8 de la campagne OVH).
- La demande « Soins de plaie confiés au partenaire » lui a été orientée par l'intervenante à l'acte 5 (diapositive 14) : rien n'est préparé d'autre.
- Le second facteur du compte, exigé de tout partenaire (ADR-0234), est activé par l'API avant le film ; sa clé reste dans les résultats ignorés de git.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Le mandat, le service déclaré et le signalement restent : ils sont la trace des échanges avec le partenaire.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/portail-partenaire` | 45 s |
| 2 | Notifications aux partenaires | 8.6 | `/portail-partenaire` | 45 s |
| 3 | Portail partenaire sécurisé | 8.2, 8.4 | `/portail-partenaire` | 75 s |
| 4 | Confirmation des services et signalement d'écarts par le partenaire | 8.5, 7.6 | `/portail-partenaire` | 65 s |
| 5 | Types de prestataires et règles propres à chacun | 8.3, 8.2 | `/portail-partenaire` | 40 s |
| | **Total** | | | **4 min 30 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le partenaire se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil partenaire — DEMO-PAR-01.
- **Écran** : `/portail-partenaire` — titre « Portail partenaire ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `partenaire.demonstration` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), choisir « Se connecter », puis taper le code de son application d'authentification | Le mot de passe masqué, puis la seconde étape : le code à six chiffres | Le prestataire partenaire se connecte : son mot de passe, puis le code de son application d'authentification. Il n'a qu'un écran : son portail. |
| 2 | Laisser l'accueil se charger, sans aucun geste | Son portail, en français : ses avis, ses demandes, ses mandats — rien d'autre | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Notifications aux partenaires (critère 8.6)

**Ce que montre la diapositive** : Les partenaires sont notifiés : la nouvelle demande, action requise, vient en premier.

- **Carton-titre** (4 s, README § 4.1) : « 8.6 — Notifications aux partenaires » — profil partenaire — DEMO-PAR-02.
- **Écran** : `/portail-partenaire` — titre « Portail partenaire ».
- **État de départ** : Portail ouvert.
- **Reprend** : `OVH-8.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer la liste des avis | « Action requise » en tête : la nouvelle demande à accepter | Ses avis mettent d'abord les actions requises, dont la nouvelle demande à accepter. |
| 2 | Suivre l'avis | La demande orientée, pour Sophie Boucher | Il suit l'avis : il mène à la demande orientée. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'avis en tête porte « Action requise ».
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande orientée reste ouverte.

## Diapositive 3 — Portail partenaire sécurisé (critères 8.2 et 8.4)

**Ce que montre la diapositive** : Le portail ne montre que ce que son type lui ouvre ; le partenaire commente, ne refuse pas sans motif, accepte : un mandat lui est confié.

- **Carton-titre** (4 s, README § 4.1) : « 8.2 — Portail partenaire sécurisé · 8.4 — Échanges bidirectionnels avec les partenaires » — profil partenaire — DEMO-PAR-03.
- **Écran** : `/portail-partenaire` — titre « Portail partenaire ».
- **État de départ** : Demande orientée.
- **Reprend** : `OVH-8.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Lire la demande | Nom de l'usager, objet, motif de l'orientation, échéance — rien d'autre | Il n'y voit que ce que son type lui ouvre : la demande, son objet, le motif de l'orientation. |
| 2 | « Commenter » : « Nous pouvons commencer lundi. » | Le commentaire au fil de la demande | Il commente la demande : le commentaire s'ajoute au fil. |
| 3 | « Refuser » sans motif ; puis renoncer | Refus : motif exigé | Refuser sans motif n'est pas possible ; il y renonce. |
| 4 | « Accepter » | « Demande acceptée : un mandat vous est confié. » | Il accepte : un mandat lui est confié, pour Sophie Boucher. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun NAM, aucune adresse complète, aucun dossier clinique dans `main`.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le mandat reste ouvert.

## Diapositive 4 — Confirmation des services et signalement d'écarts par le partenaire (critères 8.5 et 7.6)

**Ce que montre la diapositive** : Le partenaire confirme le service dispensé et signale un écart ; l'établissement reconnaîtra l'un et prendra l'autre en charge.

- **Carton-titre** (4 s, README § 4.1) : « 8.5 — Confirmation des services et signalement d'écarts par le partenaire · 7.6 — Plusieurs mécanismes de confirmation selon le profil » — profil partenaire — DEMO-PAR-04.
- **Écran** : `/portail-partenaire` — titre « Portail partenaire ».
- **État de départ** : Mandat ouvert.
- **Reprend** : `OVH-8.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Déclarer un service rendu » : aujourd'hui, 45 min, « Réfection du pansement », « Déclarer le service » | « en attente de l'établissement » | Il déclare le service rendu aujourd'hui : il attend la reconnaissance de l'établissement. |
| 2 | « Signaler un écart » : « Écart de service », « Matériel de pansement manquant au domicile », « Envoyer » | « en attente de prise en charge » | Il signale aussi un écart : du matériel de pansement manque au domicile. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le service et le signalement paraissent au mandat.
- Tenue ≥ 1,2 s après chaque envoi ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le mandat reste ouvert.

## Diapositive 5 — Types de prestataires et règles propres à chacun (critères 8.3 et 8.2)

**Ce que montre la diapositive** : Ce que le profil partenaire ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 8.3 — Types de prestataires et règles propres à chacun · 8.2 — Portail partenaire sécurisé » — profil partenaire — DEMO-PAR-05.
- **Écran** : `/portail-partenaire`.
- **État de départ** : Portail partenaire.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/taches` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | Les écrans de l'établissement lui restent fermés : la séparation des données est stricte. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/taches` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/taches` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/taches` et `GET /api/tableau-bord/cohorte` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour l'usagère (acte 8).

