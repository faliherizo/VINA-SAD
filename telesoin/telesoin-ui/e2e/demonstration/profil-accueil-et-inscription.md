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

**Préalables** (hors champ, par l'API) :

- La file des demandes reçoit, hors champ, les demandes de `demandesDeLaFile` (diapositive 7) si elles n'y sont pas : sans elles, une plateforme neuve n'aurait ni pagination, ni demande assignée, en attente ou échue.
- L'inscription en liste d'attente (diapositive 6) se fait hors champ par l'intervenante : le rôle d'inscription lit les listes d'attente, il ne les gère pas.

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
- **Écran** : `/accueil` — titre « Bonjour ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `agent.inscription` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | L'agent d'inscription se connecte. C'est par lui qu'une personne entre au registre, et que sa demande arrive. |
| 2 | Laisser l'accueil se charger, sans aucun geste | L'accueil de l'agent d'inscription : ses espaces de travail | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, une rubrique après l'autre | Les rubriques du profil, en français, et seulement elles | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le rail.

## Diapositive 2 — Recherche d'usager multicritère (critère 3.3)

**Ce que montre la diapositive** : Avant de créer, on cherche : la recherche détaillée dit clairement qu'aucun usager ne répond.

- **Carton-titre** (4 s, README § 4.1) : « 3.3 — Recherche d'usager multicritère » — profil accueil et inscription — DEMO-INS-02.
- **Écran** : menu Usagers → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Accueil de l'agent d'inscription.
- **Reprend** : `OVH-3.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Rubrique Usagers → « Usagers », puis « Recherche détaillée » | Les critères : nom, prénom, date de naissance, NAM, numéro de dossier, adresse, identifiant source | Le registre des usagers. Avant toute création, l'agent cherche la personne, par tous les critères que l'écran offre. |
| 2 | Taper « Lavoie » et « Rose » (caractère par caractère), « Rechercher » | « Aucun usager ne répond à tous ces critères » | Rose Lavoie n'est pas encore au registre : l'écran le dit clairement. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le message « aucun usager » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La recherche reste affichée ; la création part d'ici.

## Diapositive 3 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Une fiche se crée : un NAM à clé de contrôle fausse est refusé, puis la fiche est créée.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-03.
- **Écran** : menu Usagers → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Recherche sans résultat, laissée par la diapositive 2.
- **Reprend** : `OVH-3.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Nouvelle fiche » ; taper nom, prénom, date de naissance, et un NAM dont la clé est fausse | Le formulaire rempli champ par champ | Il commence une nouvelle fiche : nom, prénom, date de naissance, et un numéro d'assurance maladie dont la clé de contrôle est fausse. |
| 2 | Regarder l'aide du champ, sous le NAM | « Ce numéro ne passe pas la clé de contrôle » ; « Créer la fiche » inactif | L'écran le dit aussitôt, et le bouton de création reste inactif. |
| 3 | Corriger le NAM (clé valide, calculée pour l'exécution) | « Créer la fiche » s'active | Il corrige le numéro : la création devient possible. |
| 4 | « Créer la fiche », retrouver la ligne au registre, puis ouvrir la fiche | La ligne de Rose Lavoie au registre, puis sa fiche | Il crée la fiche : Rose Lavoie entre au registre. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de la clé est visible et « Créer » est inactif tant qu'il dure.
- La fiche créée est au registre et s'ouvre sur le nom de la personne.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche de Rose Lavoie reste ouverte.

## Diapositive 4 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Une seconde saisie au même NAM reprend la fiche existante : une personne, un seul dossier.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-04.
- **Écran** : menu Usagers → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Fiche de Rose Lavoie.
- **Reprend** : `OVH-3.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Rubrique Usagers → « Usagers », « Nouvelle fiche », ressaisir la même personne au même NAM, « Créer la fiche » | Une seule ligne au registre pour ce NAM : la fiche existante est reprise | Il saisit de nouveau la même personne, au même numéro : aucun second dossier n'est créé, la fiche existante est reprise. |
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
- **Écran** : menu Demandes → `/demandes` — titre « Demandes de services ».
- **État de départ** : Fiche de Rose Lavoie.
- **Reprend** : `OVH-2.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Rubrique Demandes → « Demandes », « Recevoir une demande » | Le formulaire de réception | Une demande de services arrive pour Rose Lavoie. L'agent ouvre la file des demandes et la reçoit. |
| 2 | Chercher « Lavoie » au registre, choisir Rose Lavoie | L'usagère choisie | Il cherche l'usagère au registre : Rose Lavoie est trouvée. |
| 3 | Service « Soins infirmiers », provenance « Médecin », priorité « Régulière », équipe du secteur Nord | Les listes remplies | Les soins infirmiers, demandés par un médecin, pour l'équipe de soutien à domicile du secteur Nord. |
| 4 | Taper l'objet, puis l'élément manquant « Résumé de congé », « Enregistrer la demande » | « Demande de Lavoie, Rose reçue. » (le nom porte le suffixe de l'exécution) | Il en décrit l'objet ; le résumé de congé manque : il l'inscrit comme élément manquant, et enregistre. |
| 5 | Ouvrir la demande reçue, depuis la file | Sa fiche : priorité, provenance, élément manquant | La fiche de la demande dit ce qui manque. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La demande est listée dans « Incomplètes ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 6 — Listes d'attente par service (critère 2.5)

**Ce que montre la diapositive** : Aucune place n'est libre : l'équipe a inscrit la demande en liste d'attente du service ; l'agent d'inscription suit son rang, sa date et sa priorité, sans pouvoir les changer.

- **Carton-titre** (4 s, README § 4.1) : « 2.5 — Listes d'attente par service » — profil accueil et inscription — DEMO-INS-06.
- **Écran** : menu Demandes → `/demandes` — titre « Demandes de services ».
- **État de départ** : La demande de Rose Lavoie, ouverte.
- **Reprend** : `OVH-2.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Regarder la demande de Rose Lavoie, que l'équipe a inscrite en liste d'attente (inscription faite hors champ par l'intervenante) | La fiche de la demande : service, priorité, équipe ; aucun geste de traitement n'est offert à l'agent | Aucune place n'est libre : l'équipe a inscrit la demande de Rose Lavoie en liste d'attente. L'agent d'inscription la suit. |
| 2 | Rubrique Demandes → « Listes d'attente », service « Soins infirmiers » | L'inscription, avec sa priorité, sa date et ses jours d'attente | Chaque service a sa liste d'attente. Celle des soins infirmiers montre l'inscription, avec sa priorité, sa date et ses jours d'attente. |
| 3 | « Historique » de l'inscription | La priorité inscrite, avec la date et l'auteure | L'historique dit qui a inscrit la demande, quand, et avec quelle priorité. |
| 4 | Pointer l'inscription : ni « Changer la priorité », ni « Sortir de la liste » | Le seul bouton offert est « Historique » | Son rôle consulte la liste : changer une priorité ou sortir une demande revient à l'équipe, et l'écran ne le lui propose pas. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'inscription est listée une seule fois ; aucun bouton ne permet à l'agent de la changer.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La liste d'attente reste ouverte ; le pilote la reprendra à l'acte 6.

## Diapositive 7 — File de travail filtrable des demandes (critère 2.1)

**Ce que montre la diapositive** : La file des demandes se filtre : incomplètes, assignées, en attente, échues ; chaque catégorie est comptée.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes » — profil accueil et inscription — DEMO-INS-07.
- **Écran** : menu Demandes → `/demandes` — titre « Demandes de services ».
- **État de départ** : Listes d'attente.
- **Reprend** : `OVH-2.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Rubrique Demandes → « Demandes » | Les compteurs par catégorie | La file des demandes compte chaque catégorie. |
| 2 | Filtre « Incomplètes » | La demande de Rose Lavoie y figure | Les incomplètes : la demande de Rose Lavoie y figure. |
| 3 | Filtres « Assignées », « En attente », « Échues », un à un | Le décompte change à chaque filtre | La file se filtre aussi sur les demandes assignées, en attente, et échues. |
| 4 | « Toutes », avancer d'une page dans la file, puis revenir | « Lignes x à y sur n » | Elle se pagine : l'agent avance d'une page, puis revient. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Chaque filtre change le décompte affiché.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file reste ouverte.

## Diapositive 8 — Création ou rapprochement du dossier, prévention des doublons (critère 3.1)

**Ce que montre la diapositive** : Les doublons signalés se décident dans une file ; une fusion n'efface rien et s'annule.

- **Carton-titre** (4 s, README § 4.1) : « 3.1 — Création ou rapprochement du dossier, prévention des doublons » — profil accueil et inscription — DEMO-INS-08.
- **Écran** : menu Usagers → `/doublons-d-usagers` — titre « Doublons d'usagers ».
- **État de départ** : File des demandes.
- **Reprend** : `OVH-3.1-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Rubrique Usagers → « Doublons d'usagers » | La file et son état réel | Les doublons signalés entre deux dossiers arrivent dans une file, où ils se décident. |
| 2 | Lire l'état de la file | « Aucun doublon à décider. », ou chaque paire avec le dossier conservé et le dossier versé ; l'écran rappelle qu'une fusion n'efface rien et s'annule | L'écran dit ce que la file contient. Une fusion désigne le dossier conservé ; elle n'efface ni ne déplace rien, et elle s'annule. |
| 3 | Cocher « Afficher aussi les doublons déjà décidés » | Les décisions passées, s'il y en a | Il affiche aussi les doublons déjà décidés. |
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
| 1 | Taper dans la barre d'adresse `/rapports` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis l'accueil, avec la raison du refus | L'agent d'inscription tente d'ouvrir les rapports de l'établissement : l'accès lui est refusé. |
| 2 | Survoler les rubriques du profil | Aucune entrée ne mène à `/rapports` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/rapports` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/exploitation/billetterie` et `GET /api/administration/parametres` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour le pilote clinique (acte 4).

