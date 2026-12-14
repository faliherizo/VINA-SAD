# Profil accueil et inscription — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-accueil-et-inscription.json`](donnees/profil-accueil-et-inscription.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `agent.inscription` — Agent d'inscription (clé `inscription` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_INSCRIPTION` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« Inscription, activation, suspension et fermeture d'un suivi ») ; `OVH-A-3` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 3 du film : une personne entre au registre, et sa demande dans la file |
| Écrans ouverts au profil | 16 écrans (`OVH-A-3`), dont `/registre-usagers`, `/doublons-d-usagers`, `/demandes`, `/listes-d-attente` |

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- La fiche créée (suffixée) reste au registre : un dossier ne s'efface pas. Elle sert à l'acte 6 (liste d'attente, diapositive du pilote).

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/accueil` | 45 s |
| 2 | Recherche d'usager multicritère | 3.3 | `/registre-usagers` | 45 s |
| 3 | Création ou rapprochement du dossier, prévention des doublons | 3.1 | `/registre-usagers` | 70 s |
| 4 | Création ou rapprochement du dossier, prévention des doublons | 3.1 | `/registre-usagers` | 50 s |
| 5 | File de travail filtrable des demandes | 2.1 | `/demandes` | 75 s |
| 6 | Listes d'attente par service | 2.5 | `/demandes` | 60 s |
| 7 | File de travail filtrable des demandes | 2.1 | `/demandes` | 55 s |
| 8 | Création ou rapprochement du dossier, prévention des doublons | 3.1 | `/doublons-d-usagers` | 45 s |
| 9 | Création ou rapprochement du dossier, prévention des doublons | 3.1 | `/doublons-d-usagers` | 40 s |
| | **Total** | | | **8 min 05 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : L'agent d'inscription se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil accueil et inscription — DEMO-INS-01.
- **Écran** : `/accueil`.
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `agent.inscription` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | L'agent d'inscription se connecte. C'est par lui qu'une personne entre au registre, et que sa demande arrive. |
| 2 | Laisser l'accueil se charger, sans aucun geste | L'accueil de l'agent d'inscription : le registre, les demandes, les listes d'attente | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, ouvrir le premier menu, puis le refermer (Échap) | Les menus du profil, en français, et seulement eux | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Recherche d'usager multicritère (critère 3.3)

**Ce que montre la diapositive** : Avant de créer, on cherche : la recherche détaillée dit clairement qu'aucun usager ne répond.

- **Carton-titre** (4 s, README § 4.1) : « 3.3 — Recherche d'usager multicritère » — profil accueil et inscription — DEMO-INS-02.
- **Écran** : menu Suivi → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Accueil de l'agent d'inscription.
- **Reprend** : `OVH-3.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Suivi → « Usagers », puis « Recherche détaillée » | Les critères : nom, prénom, date de naissance, NAM, numéro de dossier, adresse, identifiant source | Le registre des usagers. Avant toute création, l'agent cherche la personne, par tous les critères que l'écran offre. |
| 2 | Taper « Lavoie » et « Rose » (caractère par caractère), « Rechercher » | « Aucun usager ne répond » | Rose Lavoie n'est pas encore au registre : l'écran le dit clairement. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le message « aucun usager » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La recherche reste affichée ; la création part d'ici.

## Diapositive 3 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Une fiche se crée : un NAM à clé de contrôle fausse est refusé, puis la fiche est créée.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-03.
- **Écran** : menu Suivi → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Recherche sans résultat, laissée par la diapositive 2.
- **Reprend** : `OVH-3.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Nouvelle fiche » ; taper nom, prénom, date de naissance, et un NAM dont la clé est fausse | Le formulaire rempli champ par champ | Il commence une nouvelle fiche : nom, prénom, date de naissance, et un numéro d'assurance maladie dont la clé de contrôle est fausse. |
| 2 | Quitter le champ du NAM | « ne passe pas la clé de contrôle » ; « Créer » inactif | L'écran le dit aussitôt, et le bouton de création reste inactif. |
| 3 | Corriger le NAM (clé valide, calculée pour l'exécution) | « Créer » s'active | Il corrige le numéro : la création devient possible. |
| 4 | « Créer » | La fiche de Rose Lavoie, au registre | Il crée la fiche : Rose Lavoie entre au registre. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de la clé est visible et « Créer » est inactif tant qu'il dure.
- La fiche créée s'ouvre sur son titre.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche de Rose Lavoie reste ouverte.

## Diapositive 4 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Une seconde saisie au même NAM reprend la fiche existante : une personne, un seul dossier.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-04.
- **Écran** : menu Suivi → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Fiche de Rose Lavoie.
- **Reprend** : `OVH-3.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Revenir au registre (fil d'Ariane), « Nouvelle fiche », ressaisir la même personne au même NAM, « Créer » | Aucun second dossier : la fiche existante est reprise | Il saisit de nouveau la même personne, au même numéro : aucun second dossier n'est créé, la fiche existante est reprise. |
| 2 | Ouvrir la fiche reprise | Le même identifiant de dossier qu'à la diapositive 3 | C'est bien le dossier unique de Rose Lavoie. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'identifiant du dossier est celui créé à la diapositive 3.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche reste ouverte.

## Diapositive 5 — File de travail filtrable des demandes (critère 2.1)

**Ce que montre la diapositive** : Une demande se reçoit pour la nouvelle usagère, incomplète : l'élément manquant est inscrit.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes » — profil accueil et inscription — DEMO-INS-05.
- **Écran** : menu Suivi → `/demandes` — titre « Demandes de services ».
- **État de départ** : Fiche de Rose Lavoie.
- **Reprend** : `OVH-2.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Suivi → « Demandes », « Recevoir une demande » | Le formulaire de réception | Une demande de services arrive pour Rose Lavoie. L'agent ouvre la file des demandes et la reçoit. |
| 2 | Chercher « Lavoie » au registre, choisir Rose Lavoie | L'usagère choisie | Il cherche l'usagère au registre : Rose Lavoie est trouvée. |
| 3 | Service « Soins infirmiers », provenance « Médecin », priorité « Régulière », équipe du secteur Nord | Les listes remplies | Les soins infirmiers, demandés par un médecin, pour l'équipe de soutien à domicile du secteur Nord. |
| 4 | Taper l'objet, puis l'élément manquant « Résumé de congé », « Enregistrer » | « Demande de Lavoie, Rose reçue. » | Il en décrit l'objet ; le résumé de congé manque : il l'inscrit comme élément manquant, et enregistre. |
| 5 | Ouvrir la demande reçue | Sa fiche : priorité, provenance, élément manquant | La fiche de la demande dit ce qui manque. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La demande est listée dans « Incomplètes ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 6 — Listes d'attente par service (critère 2.5)

**Ce que montre la diapositive** : Aucune place n'est libre : la demande s'inscrit en liste d'attente du service ; une seconde inscription est refusée.

- **Carton-titre** (4 s, README § 4.1) : « 2.5 — Listes d'attente par service » — profil accueil et inscription — DEMO-INS-06.
- **Écran** : menu Suivi → `/demandes` — titre « Demandes de services ».
- **État de départ** : La demande de Rose Lavoie, ouverte.
- **Reprend** : `OVH-2.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Inscrire en liste d'attente », confirmer | « Demande inscrite en liste d'attente. » | Aucune place n'est libre : il inscrit la demande en liste d'attente du service. |
| 2 | « Inscrire en liste d'attente » de nouveau | « déjà inscrite » : refusé | Une seconde inscription est refusée : la demande est déjà inscrite. |
| 3 | Menu Suivi → « Listes d'attente », service « Soins infirmiers » | L'inscription, avec sa date et sa priorité | La liste d'attente du service la montre, avec sa date d'inscription et sa priorité. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'inscription est listée une seule fois.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La liste d'attente reste ouverte ; le pilote la reprendra à l'acte 6.

## Diapositive 7 — File de travail filtrable des demandes (critère 2.1)

**Ce que montre la diapositive** : La file des demandes se filtre : nouvelles, urgentes, incomplètes, assignées, en attente, échues.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes » — profil accueil et inscription — DEMO-INS-07.
- **Écran** : menu Suivi → `/demandes` — titre « Demandes de services ».
- **État de départ** : Listes d'attente.
- **Reprend** : `OVH-2.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Suivi → « Demandes » | Les compteurs par catégorie | La file des demandes compte chaque catégorie. |
| 2 | Filtre « Incomplètes » | La demande de Rose Lavoie y figure | Les incomplètes : la demande de Rose Lavoie y figure. |
| 3 | Filtres « Assignées », « En attente », « Échues », un à un | Le décompte change à chaque filtre | La file se filtre aussi sur les demandes assignées, en attente, et échues. |
| 4 | Avancer d'une page dans la file, puis revenir | « Lignes x à y sur n » | Elle se pagine, sans rien perdre des filtres. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Chaque filtre change le décompte affiché.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file reste ouverte.

## Diapositive 8 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Les doublons signalés par l'index patient arrivent dans une file ; aucune fusion sans motif.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-08.
- **Écran** : menu Suivi → `/doublons-d-usagers` — titre « Doublons d'usagers ».
- **État de départ** : File des demandes.
- **Reprend** : `OVH-3.1-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Suivi → « Doublons d'usagers » | La file et son état réel | Les doublons signalés par l'index patient arrivent dans une file. |
| 2 | Lire l'état de la file | L'index patient régional n'est pas branché (⛔ E-01) : l'écran le dit, sans rien inventer | Sur la démonstration, l'index patient régional n'est pas branché : la file dit ce qu'elle contient, et aucune fusion ne se fait sans motif. |
| 3 | « Afficher aussi les doublons décidés » | Les décisions passées, ou la file vide annoncée | Il affiche aussi les doublons déjà décidés. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'état réel de la file est affiché (aucune donnée simulée).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file des doublons reste ouverte.

## Diapositive 9 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Ce que le profil accueil et inscription ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-09.
- **Écran** : `/doublons-d-usagers`.
- **État de départ** : Doublons d'usagers.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/rapports` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | L'agent d'inscription tente d'ouvrir les rapports de l'établissement : l'accès lui est refusé. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/rapports` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/rapports` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/exploitation/billetterie` et `GET /api/administration/parametres` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour le pilote clinique (acte 4).

