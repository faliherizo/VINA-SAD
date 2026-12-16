# Profil intervenante (infirmière) — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-intervenante.json`](donnees/profil-intervenante.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `inf.tremblay` — Julie Tremblay, infirmière (clé `intervenante` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_INTERVENANT`, `ROLE_TS_INSCRIPTION` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` (`inf.tremblay` : `ROLE_TS_INTERVENANT` et `ROLE_TS_INSCRIPTION`) ; `OVH-A-1` ; section M de `e2e/ovh/campagne-ovh.md` pour le mobile |
| Surface | Application web 1280 × 800 (diapositives 1 à 43), puis application mobile (export web d'Expo servi localement, API relayée vers OVH comme `e2e/ovh/librairie/mobile-ovh.ts`), 360 × 800 (Samsung S21) (diapositives 44 à 48) |
| Place dans le film | Acte 5 du film : la journée de l'intervenante, du tableau de bord au service rendu, puis sur le téléphone |
| Écrans ouverts au profil | 27 écrans web (`OVH-A-1`) : tableau de bord, demandes, listes d'attente, usagers, plans, tâches, agenda, mon horaire, échanges, messagerie… ; l'application mobile de l'intervenante |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- Le pilote a, à l'acte 4, publié le questionnaire « Prise de tension à domicile » (version 2), ciblé le plan de soins, inscrit le partenaire VINA Aide à domicile et appliqué la journée des routes : rien n'est préparé par l'API pour ces diapositives.
- Pour les diapositives 37 à 40 et 44 à 48, des visites d'aujourd'hui chez Sophie Boucher sont planifiées et assignées à Julie Tremblay par l'API (comme les sections 7 et M de la campagne OVH) ; la visite de la veille consignée par la tournée (diapositive 25) et la demande « Première visite d'évaluation » reçue la veille à 9 h (diapositive 10) aussi.
- Le compte `partenaire.demonstration` est rattaché au partenaire inscrit (geste de l'administration, fait par l'API comme dans la section 8 de la campagne OVH).

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Personne-ressource, adresse, préférence et consigne ajoutées à la fiche de démonstration sont retirées dans leur diapositive (filmé).
- Les notes, plans et services rendus restent au dossier : un dossier clinique ne s'efface pas ; leur texte porte le suffixe de l'exécution.
- L'absence déclarée est annulée dans sa diapositive ; le brouillon est supprimé dans la sienne.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/accueil` | 50 s |
| 2 | Solution et documentation en français | 1.1 | `/tableau-bord` | 55 s |
| 3 | Solution et documentation en français | 1.1 | `/agenda` | 50 s |
| 4 | File de travail filtrable des demandes | 2.1 | `/demandes` | 85 s |
| 5 | File de travail filtrable des demandes | 2.1 | `/demandes` | 65 s |
| 6 | Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif | 2.2 | `/demandes` | 95 s |
| 7 | Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif | 2.2 | `/demandes` | 75 s |
| 8 | Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif | 2.2 | `/demandes` | 80 s |
| 9 | Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif | 2.2 | `/demandes` | 65 s |
| 10 | Délais entre réception, assignation, première intervention et prise en charge | 2.3 | `/demandes` | 70 s |
| 11 | Orientation d'une demande vers une équipe ou un partenaire, et son suivi | 2.4 | `/demandes` | 75 s |
| 12 | Orientation d'une demande vers une équipe ou un partenaire, et son suivi | 2.4 | `/demandes` | 70 s |
| 13 | Listes d'attente par service | 2.5 | `/demandes` | 55 s |
| 14 | Échanges bidirectionnels avec les partenaires | 8.4, 2.4 | `/demandes` | 60 s |
| 15 | Fiche usager complète | 3.2 | `/usagers/:identifiant/fiche` | 50 s |
| 16 | Fiche usager complète | 3.2 | `/usagers/:identifiant/fiche` | 70 s |
| 17 | Fiche usager complète | 3.2, 3.4 | `/usagers/:identifiant/fiche` | 75 s |
| 18 | Historique des modifications du dossier | 3.4 | `/usagers/:identifiant/fiche/historique` | 60 s |
| 19 | Fiche usager complète | 3.2 | `/usagers/:identifiant/sante` | 45 s |
| 20 | Consignes pour une prestation sécuritaire | 3.5 | `/usagers/:identifiant/fiche` | 60 s |
| 21 | Chronologie des notes, filtrable | 3.6 | `/usagers/:identifiant/chronologie` | 70 s |
| 22 | Documents et médias joints au dossier | 3.7 | `/usagers/:identifiant/documents` | 65 s |
| 23 | Documentation selon le rôle et le champ d'exercice | 4.1 | `/usagers/:identifiant/notes-et-formulaires` | 60 s |
| 24 | Saisie progressive et brouillons | 4.5 | `/usagers/:identifiant/notes-et-formulaires` | 60 s |
| 25 | Notes tardives et addendas sans masquer l'original | 4.6 | `/usagers/:identifiant/notes-et-formulaires` | 55 s |
| 26 | Correction associée à son auteur, sa date et son motif | 4.7, 4.6 | `/usagers/:identifiant/notes-et-formulaires` | 65 s |
| 27 | Préremplissage avec provenance | 4.4 | `/usagers/:identifiant/notes-et-formulaires` | 40 s |
| 28 | Formulaires configurables avec validations | 4.3 | `/usagers/:identifiant/notes-et-formulaires` | 60 s |
| 29 | Plans du SAD produits et suivis | 4.2 | `/usagers/:identifiant/plans` | 75 s |
| 30 | Outils configurables selon la profession, le service et le contexte | 4.9 | `/usagers/:identifiant/plans` | 50 s |
| 31 | Signature, approbation et cosignature | 4.8 | `/usagers/:identifiant/plans` | 80 s |
| 32 | Évolution des plans dans le temps | 4.11 | `/usagers/:identifiant/plans` | 70 s |
| 33 | Tâche ponctuelle avec échéance et réalisation | 5.7 | `/taches` | 120 s |
| 34 | Horaires, disponibilités et absences | 5.1 | `/mon-horaire` | 70 s |
| 35 | Agenda unique des visites, appels et rencontres | 5.8 | `/agenda` | 60 s |
| 36 | Horaire, route et renseignements transmis à l'intervenant | 6.4 | `/agenda` | 45 s |
| 36 bis | Notifications de la tournée modifiée, par la cloche | 6.5 | `/agenda` | 60 s |
| 37 | Confirmation du service rendu | 7.1, 7.6 | `/agenda/occurrences/:id/service-rendu` | 65 s |
| 38 | États de réalisation distingués | 7.2 | `/agenda/occurrences/:id/service-rendu` | 55 s |
| 39 | Justification d'un service non entièrement réalisé | 7.3 | `/agenda/occurrences/:id/service-rendu` | 55 s |
| 40 | Correction d'un service rendu journalisée et approuvée | 7.5 | `/agenda/occurrences/:id/service-rendu` | 60 s |
| 41 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/echanges` | 60 s |
| 42 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `/messagerie` | 45 s |
| 43 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/messagerie` | 40 s |
| 44 | Horaire, route et renseignements transmis à l'intervenant | 6.4, 1.1 | `mobile : Ma journée` | 55 s |
| 45 | Saisie progressive et brouillons | 4.5 | `mobile : visite` | 45 s |
| 46 | Confirmation du service rendu | 7.1 | `mobile : visite` | 45 s |
| 47 | Mode hors ligne sécurisé | 6.8 | `mobile : Ma tournée` | 55 s |
| 48 | Synchronisation automatique au retour du réseau | 6.9 | `mobile : état des envois` | 45 s |
| | **Total** | | | **49 min 40 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Julie Tremblay, infirmière se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil intervenante — DEMO-INT-01.
- **Écran** : `/accueil`.
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `inf.tremblay` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | L'infirmière Julie Tremblay se connecte au vrai serveur de démonstration. Son accueil s'affiche en français. |
| 2 | Laisser l'accueil se charger, sans aucun geste | Son accueil « Ma journée », en français : ce qui l'attend aujourd'hui | Voici ce qui l'attend en arrivant. |
| 3 | Parcourir la navigation du pointeur, une rubrique après l'autre, sans la quitter | Les rubriques du profil, en français, et seulement elles | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Son tableau de bord : la file des alertes, ses compteurs, ses filtres, jusqu'au bas de la page.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil intervenante — DEMO-INT-02.
- **Écran** : menu Ma journée → `/tableau-bord` — titre « Tableau de bord populationnel ».
- **État de départ** : Accueil « Ma journée ».

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Ma journée → « Tableau de bord » | Alertes ouvertes, urgentes ou critiques, délai dépassé, alerte la plus ancienne | Elle ouvre son tableau de bord : les alertes ouvertes, les urgentes, celles dont le délai est dépassé. |
| 2 | Filtre « Critiques », puis « Toutes » | La file se restreint puis revient | La file se filtre par niveau. |
| 3 | « Actualiser » | La file, relue | Et s'actualise à la demande. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les quatre compteurs sont visibles avant le filtre.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le tableau de bord reste à l'écran.

## Diapositive 3 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le mode d'emploi de l'écran s'ouvre, en français, à la bonne section.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil intervenante — DEMO-INT-03.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Tableau de bord.
- **Reprend** : `OVH-1.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Agenda » | L'agenda, en français | Elle ouvre son agenda, et cherche de l'aide sur cet écran. |
| 2 | Menu du compte → « Mode d'emploi de cet écran » | Le mode d'emploi, ouvert sur « Sur l'écran « Agenda et planification des interventions » » | L'aide s'ouvre directement sur la section qui décrit l'agenda, rédigée en français. |
| 3 | Menu Agenda et tournées → « Agenda » | Retour à l'agenda | L'aide lue, elle revient à son agenda par le menu. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La section d'aide de l'agenda est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste à l'écran.

## Diapositive 4 — File de travail filtrable des demandes (critère 2.1)

**Ce que montre la diapositive** : Une demande se reçoit pour une usagère du registre, urgente et incomplète.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes » — profil intervenante — DEMO-INT-04.
- **Écran** : menu Demandes → `/demandes` — titre « Demandes de services ».
- **État de départ** : Agenda.
- **Reprend** : `OVH-2.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » | Le formulaire | Les demandes de services. Julie Tremblay ouvre la file, et reçoit une nouvelle demande. |
| 2 | Taper « Bou » (caractère par caractère), « Chercher l'usager » | L'usagère trouvée, déjà choisie dans la liste | Elle cherche l'usagère au registre par son nom : Sophie Boucher est trouvée. |
| 3 | Soins infirmiers ; provenance « Médecin » | Les listes remplies | Elle choisit le service demandé, les soins infirmiers, et la provenance : un médecin. |
| 4 | Priorité « Urgente », équipe du secteur Nord | Les listes remplies | La demande est urgente ; elle la confie à l'équipe du secteur Nord. |
| 5 | Objet « Suivi de la glycémie après hospitalisation » ; élément manquant « Liste de médicaments à jour » ; « Enregistrer la demande » | « Demande de Boucher, Sophie reçue. » | La liste de médicaments à jour manque : elle l'inscrit comme élément manquant, puis enregistre. |
| 6 | Ouvrir la demande reçue | Urgence, provenance, élément manquant | Sa fiche dit l'urgence, la provenance, et l'élément qui manque. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La demande créée porte le suffixe de l'exécution.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche de la demande reste ouverte.

## Diapositive 5 — File de travail filtrable des demandes (critère 2.1)

**Ce que montre la diapositive** : La file compte chaque catégorie et se filtre ; la demande reçue fait monter les compteurs.

- **Carton-titre** (4 s, README § 4.1) : « 2.1 — File de travail filtrable des demandes » — profil intervenante — DEMO-INT-05.
- **Écran** : menu Demandes → `/demandes` — titre « Demandes de services ».
- **État de départ** : Fiche de la demande.
- **Reprend** : `OVH-2.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Revenir à la file (fil d'Ariane) | Les compteurs nouvelles, urgentes, incomplètes | De retour à la file, chacun des trois compteurs a augmenté d'une unité. |
| 2 | Filtre « Urgentes » | La demande y figure | Elle filtre les urgentes : la nouvelle demande y figure. |
| 3 | Filtre « Incomplètes » | Elle y figure aussi | Et parmi les incomplètes, puisqu'il lui manque un élément. |
| 4 | Filtres « Assignées », « En attente », « Échues » | Le décompte change à chaque filtre | La file se filtre aussi sur les assignées, les demandes en attente, et les échues. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Chaque compteur a augmenté de 1 par rapport à la valeur lue avant la diapositive 4.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file reste ouverte.

## Diapositive 6 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif (critère 2.2)

**Ce que montre la diapositive** : Prioriser exige un motif ; s'assigner la demande ; la réassigner à une collègue, motif exigé.

- **Carton-titre** (4 s, README § 4.1) : « 2.2 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif » — profil intervenante — DEMO-INT-06.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : File des demandes.
- **Reprend** : `OVH-2.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Évaluation de l'autonomie », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : évaluation de l'autonomie. Julie Tremblay l'ouvre. |
| 2 | « Changer la priorité » → « Prioritaire », « Confirmer » sans motif | Refus : le motif est demandé | Elle veut la rendre prioritaire ; sans motif, le changement est refusé. |
| 3 | Motif « Proche aidant épuisé », « Confirmer » | Prioritaire ; motif à l'historique | Avec le motif, un proche aidant épuisé, la priorité change, et l'historique le garde. |
| 4 | « Assigner », choisir `inf.tremblay` dans « Intervenant de l'équipe », « Confirmer » | « Assignée à inf.tremblay » | Elle s'assigne la demande. |
| 5 | « Assigner » de nouveau, choisir `inf.cote` (Marie Côté), « Confirmer » sans motif | « La réassignation exige un motif. » | Elle part en congé : elle la réassigne à Marie Côté ; sans motif, c'est refusé. |
| 6 | Motif, « Confirmer » | « Assignée à inf.cote » ; motif à l'historique | Avec le motif, la demande est confiée à Marie Côté. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux refus visibles ; l'historique porte les deux motifs.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 7 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif (critère 2.2)

**Ce que montre la diapositive** : Prendre en charge, suspendre (motif exigé), reprendre.

- **Carton-titre** (4 s, README § 4.1) : « 2.2 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif » — profil intervenante — DEMO-INT-07.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande réassignée.
- **Reprend** : `OVH-2.2-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Soins de plaie », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : soins de plaie. Julie Tremblay l'ouvre. |
| 2 | « Prendre en charge », confirmer | Consigné à l'historique | Elle la prend en charge. |
| 3 | « Suspendre » sans motif, puis motif « Hospitalisation de l'usagère » | Refus « exige un motif », puis demande suspendue | L'usagère est hospitalisée : sans motif, la suspension est refusée ; avec le motif, la demande est suspendue. |
| 4 | « Reprendre » | Reprise à l'historique | Au retour de l'usagère, elle reprend la demande. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus « exige un motif » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 8 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif (critère 2.2)

**Ce que montre la diapositive** : Fermer exige un motif ; la demande se rouvre ; l'historique entier se déploie.

- **Carton-titre** (4 s, README § 4.1) : « 2.2 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif » — profil intervenante — DEMO-INT-08.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande reprise.
- **Reprend** : `OVH-2.2-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Enseignement sur la médication », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : enseignement sur la médication. Julie Tremblay l'ouvre. |
| 2 | « Prendre en charge », puis « Fermer » sans motif ; puis motif « Objectifs atteints » | Refus, puis demande fermée | Les objectifs sont atteints : sans motif, la fermeture est refusée ; avec le motif, la demande est fermée. |
| 3 | « Rouvrir », motif « Nouvelle ordonnance reçue » | Demande rouverte | Une nouvelle ordonnance arrive : elle rouvre la demande, motif à l'appui. |
| 4 | Déployer l'historique complet | Fermeture et réouverture, signées de son identifiant | L'historique complet : la fermeture et la réouverture y figurent, signées de son identifiant. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'historique contient la fermeture et la réouverture avec leurs motifs.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 9 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif (critère 2.2)

**Ce que montre la diapositive** : Refuser une demande avec motif, puis la rouvrir.

- **Carton-titre** (4 s, README § 4.1) : « 2.2 — Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif » — profil intervenante — DEMO-INT-09.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande rouverte.
- **Reprend** : `OVH-2.2-4` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Demande hors mandat », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : demande hors mandat. Julie Tremblay l'ouvre. |
| 2 | « Refuser », motif « Relève du centre de jour » | Refusée ; motif à l'historique | Elle relève du centre de jour : elle la refuse, avec son motif. |
| 3 | « Rouvrir », motif « Précision du médecin reçue » | Réouverture à la suite du refus | Le médecin précise sa demande : elle la rouvre, en donnant la raison. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Refus et réouverture visibles à l'historique.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 10 — Délais entre réception, assignation, première intervention et prise en charge (critère 2.3)

**Ce que montre la diapositive** : Les délais se calculent depuis la réception : assignation, prise en charge, première intervention.

- **Carton-titre** (4 s, README § 4.1) : « 2.3 — Délais entre réception, assignation, première intervention et prise en charge » — profil intervenante — DEMO-INT-10.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande rouverte.
- **Reprend** : `OVH-2.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la demande « Première visite d'évaluation » reçue hier à 9 h (préparée par l'API) | Sa fiche | Les délais. Julie Tremblay ouvre une demande reçue hier, à neuf heures. |
| 2 | « Assigner » à `inf.tremblay`, « Confirmer », puis « Prendre en charge » | Son identifiant comme porteuse | Elle s'assigne la demande, puis la prend en charge. |
| 3 | « Autres gestes », « Première intervention », date et heure, « Confirmer » | « Première intervention déclarée. » | Elle déclare la première intervention, faite aujourd'hui. |
| 4 | Faire défiler jusqu'au tableau des jalons | Chaque jalon et son délai depuis la réception | Le tableau des jalons se complète, chacun avec le délai écoulé depuis la réception. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Quatre jalons ont un délai affiché.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 11 — Orientation d'une demande vers une équipe ou un partenaire, et son suivi (critère 2.4)

**Ce que montre la diapositive** : La demande s'oriente vers une autre équipe, se commente, et l'équipe destinataire l'accepte.

- **Carton-titre** (4 s, README § 4.1) : « 2.4 — Orientation d'une demande vers une équipe ou un partenaire, et son suivi » — profil intervenante — DEMO-INT-11.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande et ses jalons.
- **Reprend** : `OVH-2.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Suivi après déménagement », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : suivi après déménagement. Julie Tremblay l'ouvre. |
| 2 | « Orienter » vers l'équipe de Rimouski, motif « Réside maintenant à Rimouski », « Confirmer » | Orientation proposée | L'usagère vient de déménager : elle oriente la demande vers l'équipe de Rimouski. |
| 3 | « Commenter » : « Visite possible jeudi matin » | Le commentaire au fil | Elle ajoute un commentaire pour l'équipe qui la reçoit. |
| 4 | « Accepter », « Confirmer la réponse » | Statut « Acceptée » ; la demande relève de Rimouski | L'orientation est acceptée : la demande relève désormais de l'équipe de Rimouski. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le statut « Acceptée » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 12 — Orientation d'une demande vers une équipe ou un partenaire, et son suivi (critère 2.4)

**Ce que montre la diapositive** : Retirer une orientation exige un motif ; une nouvelle orientation est refusée par l'équipe, motif à l'appui.

- **Carton-titre** (4 s, README § 4.1) : « 2.4 — Orientation d'une demande vers une équipe ou un partenaire, et son suivi » — profil intervenante — DEMO-INT-12.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande orientée.
- **Reprend** : `OVH-2.4-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Orientation à retirer », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : orientation à retirer. Julie Tremblay l'ouvre. |
| 2 | « Orienter » vers Rimouski, puis « Retirer » l'orientation sans motif, puis avec motif | Refus, puis orientation retirée | Une orientation par erreur : son retrait sans motif est refusé ; avec le motif, elle est retirée. |
| 3 | Orienter de nouveau ; l'équipe la refuse, motif « Secteur complet pour le mois » | Statut « Refusée » | Orientée de nouveau, elle est refusée par l'équipe de Rimouski, avec son motif. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le statut « Refusée » et son motif sont visibles.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 13 — Listes d'attente par service (critère 2.5)

**Ce que montre la diapositive** : La demande s'inscrit en liste d'attente ; une seconde inscription est refusée.

- **Carton-titre** (4 s, README § 4.1) : « 2.5 — Listes d'attente par service » — profil intervenante — DEMO-INT-13.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande refusée par l'équipe.
- **Reprend** : `OVH-2.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Aide au bain hebdomadaire », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : aide au bain hebdomadaire. Julie Tremblay l'ouvre. |
| 2 | « Inscrire en liste d'attente » | « Demande inscrite en liste d'attente. » | Aucune place n'est libre : elle inscrit la demande en liste d'attente. |
| 3 | « Inscrire en liste d'attente » de nouveau | « déjà inscrite » | Une seconde inscription est refusée. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus « déjà inscrite » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte.

## Diapositive 14 — Échanges bidirectionnels avec les partenaires (critères 8.4 et 2.4)

**Ce que montre la diapositive** : La demande s'oriente vers le partenaire du réseau : lui seul en décidera, depuis son portail.

- **Carton-titre** (4 s, README § 4.1) : « 8.4 — Échanges bidirectionnels avec les partenaires · 2.4 — Orientation d'une demande vers une équipe ou un partenaire, et son suivi » — profil intervenante — DEMO-INT-14.
- **Écran** : menu Demandes → `/demandes` — titre « Demande — Boucher, Sophie ».
- **État de départ** : Demande en liste d'attente.
- **Reprend** : `OVH-8.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Demandes », « Recevoir une demande » : Sophie Boucher (taper « Bou »), soins infirmiers, médecin, priorité Régulière, objet « Soins de plaie confiés au partenaire », « Enregistrer », puis ouvrir la demande | Le formulaire rempli, la confirmation, puis la fiche de la demande | Une nouvelle demande arrive pour Sophie Boucher : soins de plaie confiés au partenaire. Julie Tremblay l'ouvre. |
| 2 | « Orienter » vers le partenaire « VINA Aide à domicile » (inscrit à l'acte 4), motif | « Proposée — vers VINA Aide à domicile » | Elle l'oriente vers le partenaire du réseau, VINA Aide à domicile, avec son motif. |
| 3 | Lire le statut | Aucun bouton « Accepter » pour elle | L'orientation est proposée : c'est au partenaire, et non à elle, de l'accepter. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun bouton d'acceptation n'est offert à l'intervenante.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La demande reste ouverte ; le partenaire la recevra à l'acte 7.

## Diapositive 15 — Fiche usager complète (critère 3.2)

**Ce que montre la diapositive** : La fiche de l'usagère : le NAM est masqué ; l'afficher est un geste consigné.

- **Carton-titre** (4 s, README § 4.1) : « 3.2 — Fiche usager complète » — profil intervenante — DEMO-INT-15.
- **Écran** : `/usagers/:identifiant/fiche` — titre « Boucher, Sophie ».
- **État de départ** : Demande orientée.
- **Reprend** : `OVH-3.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Usagers → « Usagers », chercher « Boucher » (caractère par caractère), ouvrir Sophie Boucher : sa fiche s'affiche | Identifiants, coordonnées, langue, préférences | Julie Tremblay ouvre la fiche de Sophie Boucher. |
| 2 | Pointer le NAM | Seuls les quatre derniers chiffres | Le numéro d'assurance maladie est masqué. |
| 3 | « Afficher le NAM » | Le NAM entier et le rappel de la consignation | Elle l'affiche en entier : l'écran rappelle que ce geste est consigné au journal des accès. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le rappel de consignation est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche reste ouverte.

## Diapositive 16 — Fiche usager complète (critère 3.2)

**Ce que montre la diapositive** : Une personne-ressource s'ajoute à la fiche, puis se retire.

- **Carton-titre** (4 s, README § 4.1) : « 3.2 — Fiche usager complète » — profil intervenante — DEMO-INT-16.
- **Écran** : `/usagers/:identifiant/fiche` — titre « Boucher, Sophie ».
- **État de départ** : Fiche de Sophie Boucher.
- **Reprend** : `OVH-3.2-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Modifier la fiche », « Ajouter une personne-ressource » | Le formulaire | Elle passe la fiche en modification, et ajoute une personne-ressource. |
| 2 | Nom « Julie Boucher », lien « Enfant », rôle « Personne à joindre en cas d'urgence », téléphone 418-555-0142 | Les champs remplis | Elle inscrit son nom, son lien avec l'usagère, son rôle, et son téléphone. |
| 3 | « Enregistrer la fiche » | La personne-ressource à la fiche | Elle enregistre : la fiche l'affiche. |
| 4 | « Modifier la fiche », « Retirer la personne », « Enregistrer la fiche » | La fiche comme au départ | Elle la retire ensuite, et la fiche revient à son état d'origine. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La fiche finale égale la fiche lue au départ.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche reste ouverte.

## Diapositive 17 — Fiche usager complète (critères 3.2 et 3.4)

**Ce que montre la diapositive** : Une adresse s'ajoute ; l'historique de la fiche garde chaque version ; l'adresse se retire.

- **Carton-titre** (4 s, README § 4.1) : « 3.2 — Fiche usager complète · 3.4 — Historique des modifications du dossier » — profil intervenante — DEMO-INT-17.
- **Écran** : `/usagers/:identifiant/fiche` — titre « Boucher, Sophie ».
- **État de départ** : Fiche de Sophie Boucher.
- **Reprend** : `OVH-3.2-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Modifier la fiche », « Ajouter une adresse » : adresse temporaire, 12, rue de la Mer, Percé, QC, G0C 2L0 | Les champs remplis | L'usagère a déménagé : elle ajoute une adresse temporaire. |
| 2 | « Enregistrer la fiche » | La nouvelle adresse | La fiche affiche la nouvelle adresse. |
| 3 | Lien « Historique de la fiche » | La nouvelle version, l'adresse ajoutée | L'historique de la fiche : la nouvelle version y figure. |
| 4 | Onglet « Fiche », « Modifier la fiche », « Retirer l'adresse », « Enregistrer la fiche » | L'adresse retirée | Elle retire ensuite l'adresse de démonstration. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'historique compte une version de plus.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche reste ouverte.

## Diapositive 18 — Historique des modifications du dossier (critère 3.4)

**Ce que montre la diapositive** : L'historique dit qui a modifié quoi, et quand : champ par champ, avant et après.

- **Carton-titre** (4 s, README § 4.1) : « 3.4 — Historique des modifications du dossier » — profil intervenante — DEMO-INT-18.
- **Écran** : `/usagers/:identifiant/fiche/historique` — titre « Historique de la fiche ».
- **État de départ** : Fiche de Sophie Boucher.
- **Reprend** : `OVH-3.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Modifier la fiche », préférence « Visites le matin de préférence », « Enregistrer la fiche » | La préférence | Elle note une préférence : des visites le matin. |
| 2 | Lien « Historique de la fiche » | Son identifiant, la date et l'heure ; avant et après | La nouvelle version porte son identifiant, la date et l'heure ; chaque champ se lit avant et après. |
| 3 | Onglet « Fiche », « Modifier la fiche », rétablir la préférence d'origine, « Enregistrer la fiche » | La fiche d'origine | Elle rétablit ensuite la préférence d'origine. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- `inf.tremblay` et l'heure sont visibles dans la version.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'historique reste ouvert.

## Diapositive 19 — Fiche usager complète (critère 3.2)

**Ce que montre la diapositive** : Le dossier de santé regroupe problèmes, allergies et médication.

- **Carton-titre** (4 s, README § 4.1) : « 3.2 — Fiche usager complète » — profil intervenante — DEMO-INT-19.
- **Écran** : `/usagers/:identifiant/sante` — titre « Boucher, Sophie ».
- **État de départ** : Historique de la fiche.
- **Reprend** : `OVH-3.2-4` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Santé » | Trois volets | Le dossier de santé de Sophie Boucher. |
| 2 | Pointer « Problèmes de santé », « Allergies et intolérances », « Profil médicamenteux » | Chaque volet, et ce qui y est consigné | Trois volets le composent : ses problèmes de santé, ses allergies et intolérances, son profil médicamenteux. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les trois volets sont visibles.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le dossier de santé reste ouvert.

## Diapositive 20 — Consignes pour une prestation sécuritaire (critère 3.5)

**Ce que montre la diapositive** : Une consigne de sécurité s'affiche en tête du dossier, puis se retire avec motif.

- **Carton-titre** (4 s, README § 4.1) : « 3.5 — Consignes pour une prestation sécuritaire » — profil intervenante — DEMO-INT-20.
- **Écran** : `/usagers/:identifiant/fiche` — titre « Boucher, Sophie ».
- **État de départ** : Dossier de santé.
- **Reprend** : `OVH-3.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Fiche », « Ajouter une consigne », catégorie « Risque au domicile », texte « Chien au domicile : prévenir avant la visite », « Enregistrer la consigne » | Le formulaire rempli | Elle ajoute une consigne de sécurité : chien au domicile, prévenir avant la visite. |
| 2 | Pointer le bandeau en tête du dossier ; ouvrir l'onglet « Chronologie » : il y est aussi | La consigne en tête, sur chaque onglet | La consigne s'affiche aussitôt en tête du dossier, là où toute intervenante la verra. |
| 3 | Onglet « Fiche », « Retirer » la consigne, motif « Chien confié à un voisin », « Confirmer le retrait » | Le bandeau disparaît | Elle la retire ensuite, motif à l'appui. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le bandeau est visible sur deux onglets avant le retrait.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche reste ouverte.

## Diapositive 21 — Chronologie des notes, filtrable (critère 3.6)

**Ce que montre la diapositive** : La chronologie du dossier se filtre par texte, période, service et auteur, et se déplie.

- **Carton-titre** (4 s, README § 4.1) : « 3.6 — Chronologie des notes, filtrable » — profil intervenante — DEMO-INT-21.
- **Écran** : `/usagers/:identifiant/chronologie` — titre « Boucher, Sophie ».
- **État de départ** : Fiche.
- **Reprend** : `OVH-3.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Chronologie » | Le plus récent d'abord | La chronologie : tout ce qui est arrivé au dossier, le plus récent d'abord. |
| 2 | Texte cherché « Demande », « Appliquer les filtres » ; « Détails » du premier élément | Le détail | Elle la filtre par un mot, et déplie le premier élément trouvé. |
| 3 | Période « aujourd'hui » | Les éléments du jour, ou « rien ce jour-là » | Puis par période : aujourd'hui seulement. |
| 4 | « Effacer les filtres » ; service « Soins infirmiers » ; « Plus de filtres » : auteur `inf.tremblay` | Ce qu'elle a consigné | Par service, puis par auteur : ce qu'elle a elle-même consigné. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Chaque filtre change la liste.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La chronologie reste ouverte.

## Diapositive 22 — Documents et médias joints au dossier (critère 3.7)

**Ce que montre la diapositive** : Un PDF se joint au dossier et se télécharge ; un format interdit est refusé.

- **Carton-titre** (4 s, README § 4.1) : « 3.7 — Documents et médias joints au dossier » — profil intervenante — DEMO-INT-22.
- **Écran** : `/usagers/:identifiant/documents` — titre « Boucher, Sophie ».
- **État de départ** : Chronologie.
- **Reprend** : `OVH-3.7-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Documents » ; type « document clinique », titre « Ordonnance de démonstration » | Le formulaire | Les pièces jointes : elle décrit la pièce. |
| 2 | Joindre une photo, alors que ce type de pièce n'admet que le PDF | Le refus, et sa raison | Une photo, que ce type de pièce n'admet pas, est refusée, et l'écran le dit. |
| 3 | Joindre le PDF | La pièce dans la liste | Elle joint cette fois l'ordonnance, en PDF : la pièce paraît au dossier. |
| 4 | « Télécharger » | Le téléchargement | Elle la télécharge. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus du format est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les documents restent ouverts.

## Diapositive 23 — Documentation selon le rôle et le champ d'exercice (critère 4.1)

**Ce que montre la diapositive** : Une note d'évolution s'inscrit selon le champ d'exercice de l'infirmière.

- **Carton-titre** (4 s, README § 4.1) : « 4.1 — Documentation selon le rôle et le champ d'exercice » — profil intervenante — DEMO-INT-23.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Documents.
- **Reprend** : `OVH-4.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Notes et formulaires » | « Seuls les types de note que votre champ d'exercice permet de consigner sont proposés. » | Seuls les types de note que son champ d'exercice permet lui sont proposés. |
| 2 | Nature « Appel téléphonique », service « Soins infirmiers », durée 15 | Les champs remplis | Un appel téléphonique, en soins infirmiers, de quinze minutes. |
| 3 | Taper le texte, « Inscrire la note » | La note au dossier, avec sa durée et son service | Elle écrit ce qui a été fait, et inscrit la note. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La note inscrite affiche sa durée et son service.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les notes restent ouvertes.

## Diapositive 24 — Saisie progressive et brouillons (critère 4.5)

**Ce que montre la diapositive** : Un brouillon survit au rechargement de la page, se reprend depuis « Mes brouillons », puis se supprime.

- **Carton-titre** (4 s, README § 4.1) : « 4.5 — Saisie progressive et brouillons » — profil intervenante — DEMO-INT-24.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Notes.
- **Reprend** : `OVH-4.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Commencer une note : « Brouillon : visite à compléter » | « Brouillon enregistré à … » | Elle commence une note : le brouillon s'enregistre au fil de la saisie. |
| 2 | Recharger la page (F5) | Rien n'est perdu | Elle recharge la page, comme après une coupure. |
| 3 | « Mes brouillons », « Reprendre » | « Brouillon repris. » ; le texte revient | Le brouillon l'attend : elle le reprend, tel qu'elle l'avait laissé. |
| 4 | « Supprimer le brouillon » | « Brouillon supprimé. » | Elle le supprime ensuite. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le texte repris égale le texte saisi.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les notes restent ouvertes.

## Diapositive 25 — Notes tardives et addendas sans masquer l'original (critère 4.6)

**Ce que montre la diapositive** : Une note consignée en retard est signalée tardive ; un addenda la complète ; l'original reste lisible.

- **Carton-titre** (4 s, README § 4.1) : « 4.6 — Notes tardives et addendas sans masquer l'original » — profil intervenante — DEMO-INT-25.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Notes.
- **Reprend** : `OVH-4.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer la note de la veille consignée aujourd'hui | « Note tardive » | Une visite d'hier, consignée aujourd'hui, est signalée comme tardive. |
| 2 | « Ajouter un addenda » (bouton inactif tant que le texte manque), taper le texte, « Ajouter » | L'addenda sous la note ; l'original intact | Elle y ajoute un addenda ; la note d'origine reste lisible, telle quelle. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le texte d'origine est inchangé.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les notes restent ouvertes.

## Diapositive 26 — Correction associée à son auteur, sa date et son motif (critères 4.7 et 4.6)

**Ce que montre la diapositive** : Une note se rectifie : auteure, date, heure et motif affichés ; l'originale reste au dossier.

- **Carton-titre** (4 s, README § 4.1) : « 4.7 — Correction associée à son auteur, sa date et son motif · 4.6 — Notes tardives et addendas sans masquer l'original » — profil intervenante — DEMO-INT-26.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Notes.
- **Reprend** : `OVH-4.7-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Inscrire une note « Appel de suivi : 30 minutes avec la fille de l'usagère » | La note inscrite | Elle inscrit une note d'appel de trente minutes. |
| 2 | « Rectifier » : texte « 20 minutes », motif « Durée mal reportée », « Rectifier » | La rectification, son motif, son auteure, sa date | La durée est fausse : elle rectifie la note, avec son motif. |
| 3 | Pointer la rectification, puis l'originale | L'original toujours au dossier | La rectification s'affiche avec son motif et son auteure ; rien n'est effacé. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Original et rectification visibles ensemble.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les notes restent ouvertes.

## Diapositive 27 — Préremplissage avec provenance (critère 4.4)

**Ce que montre la diapositive** : Le formulaire se préremplit depuis la fiche, et en indique la provenance.

- **Carton-titre** (4 s, README § 4.1) : « 4.4 — Préremplissage avec provenance » — profil intervenante — DEMO-INT-27.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Notes.
- **Reprend** : `OVH-4.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Formulaire à remplir » : « Prise de tension à domicile (version 2) », publiée à l'acte 4 ; « Ouvrir la saisie » | Le nom déjà inscrit | Le préremplissage : le nom de l'usagère est déjà inscrit. |
| 2 | Pointer la mention de provenance | « Prérempli depuis : Nom (fiche de l'usager) » | Il vient de sa fiche, et l'écran en indique la provenance. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La provenance est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le formulaire reste ouvert.

## Diapositive 28 — Formulaires configurables avec validations (critère 4.3)

**Ce que montre la diapositive** : Le formulaire se remplit : réponse obligatoire et validation croisée refusées, puis la fiche est finalisée.

- **Carton-titre** (4 s, README § 4.1) : « 4.3 — Formulaires configurables avec validations » — profil intervenante — DEMO-INT-28.
- **Écran** : `/usagers/:identifiant/notes-et-formulaires` — titre « Boucher, Sophie ».
- **État de départ** : Formulaire prérempli.
- **Reprend** : `OVH-4.3-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Diastolique 82, « Finaliser la fiche » | La systolique obligatoire manque : refus | La systolique, obligatoire, manque : la fiche est refusée. |
| 2 | Systolique 70, « Finaliser la fiche » | La validation croisée dit quoi corriger | Une systolique sous la diastolique : la validation croisée le dit. |
| 3 | Systolique 128, « Finaliser la fiche » | La fiche, parmi les fiches remplies, avec ses réponses et leur provenance | Elle corrige, et finalise : la fiche est enregistrée. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux refus distincts avant l'enregistrement.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les fiches remplies restent affichées.

## Diapositive 29 — Plans du SAD produits et suivis (critère 4.2)

**Ce que montre la diapositive** : Un plan (PTI) s'ouvre et se révise : objectif, échéance, résultat attendu ; chaque version garde sa date, son auteure, son motif.

- **Carton-titre** (4 s, README § 4.1) : « 4.2 — Plans du SAD produits et suivis » — profil intervenante — DEMO-INT-29.
- **Écran** : `/usagers/:identifiant/plans` — titre « Boucher, Sophie ».
- **État de départ** : Notes et formulaires.
- **Reprend** : `OVH-4.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Plans », lire le plan « Plan thérapeutique infirmier — plaie au talon » | Problématique, objectif, moyens | Les plans : le plan thérapeutique infirmier de Sophie Boucher. |
| 2 | « Réviser le plan », motif ; objectif « Cicatrisation complète en 6 semaines » ; échéance +42 j ; résultat attendu | Les champs remplis | Elle révise le plan : nouvel objectif, échéance, résultat attendu. |
| 3 | « Enregistrer » | Deux versions à la chronologie du plan, avec le motif | La chronologie du plan compte maintenant deux versions. |
| 4 | « Lire la version 1 » | Telle qu'elle était | Elle relit la première version, telle qu'elle était. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux versions, chacune avec date, auteure et motif.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 30 — Outils configurables selon la profession, le service et le contexte (critère 4.9)

**Ce que montre la diapositive** : Un type de plan n'est proposé que dans le contexte ciblé par le pilotage, et l'écran dit pourquoi.

- **Carton-titre** (4 s, README § 4.1) : « 4.9 — Outils configurables selon la profession, le service et le contexte » — profil intervenante — DEMO-INT-30.
- **Écran** : `/usagers/:identifiant/plans` — titre « Boucher, Sophie ».
- **État de départ** : Plan révisé.
- **Reprend** : `OVH-4.9-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Ouvrir un plan » | « Certains types de plan ne sont proposés que dans un contexte. » | Un nouveau plan : certains types ne sont proposés que dans un contexte. |
| 2 | Contexte « Téléconsultation » | « Plan de soins » absent de la liste ; il figure parmi les types non proposés | En téléconsultation, le plan de soins n'est pas proposé. |
| 3 | Contexte « Visite à domicile » | « Plan de soins » proposé | En visite à domicile, il apparaît. |
| 4 | « Annuler » | Retour aux plans | Elle annule. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La liste des types change avec le contexte.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les plans restent ouverts.

## Diapositive 31 — Signature, approbation et cosignature (critère 4.8)

**Ce que montre la diapositive** : La version du plan se signe (identité confirmée au besoin) ; la signature se vérifie ; la révision suivante attend la cosignature du pilotage.

- **Carton-titre** (4 s, README § 4.1) : « 4.8 — Signature, approbation et cosignature » — profil intervenante — DEMO-INT-31.
- **Écran** : `/usagers/:identifiant/plans` — titre « Boucher, Sophie ».
- **État de départ** : Plans.
- **Reprend** : `OVH-4.8-1`, `OVH-4.8-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Lire le PTI, « Signer le document », confirmer l'identité si demandé | « Signature faite par Julie Tremblay » ; empreinte SHA-256 du contenu signé | Elle signe : le contenu est figé ; la signature porte son nom et l'empreinte. |
| 2 | « Vérifier la signature » | « Contenu intact » ; « sceau valide » | Elle vérifie : le contenu est intact, le sceau est valide. |
| 3 | « Réviser le plan » : moyens « pansement aux 3 jours », « Enregistrer », « Signer le document » | « cosignature attendue » | Elle révise et signe de nouveau : la règle publiée à l'acte 2 exige la cosignature du pilotage, désormais attendue. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « sceau valide » visible ; la nouvelle version attend la cosignature.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert ; le pilote cosignera à l'acte 6.

## Diapositive 32 — Évolution des plans dans le temps (critère 4.11)

**Ce que montre la diapositive** : Les versions du plan se comparent : ajouts, modifications, cessations, auteurs et dates.

- **Carton-titre** (4 s, README § 4.1) : « 4.11 — Évolution des plans dans le temps » — profil intervenante — DEMO-INT-32.
- **Écran** : `/usagers/:identifiant/plans` — titre « Boucher, Sophie ».
- **État de départ** : Plan en attente de cosignature.
- **Reprend** : `OVH-4.11-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Réviser le plan », motif ; état « Cessé » pour l'élément en cours (« Plaie refermée ») ; ajouter « Risque de chute à la mobilisation » | Les changements saisis | Elle révise : un élément cesse, un autre s'ajoute. |
| 2 | « Enregistrer » | Une version de plus | Elle enregistre la nouvelle version. |
| 3 | « Comparer » la version 1 à la dernière | Ajouts, modifications, cessations | La comparaison énumère ce qui a été ajouté et ce qui a cessé. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La comparaison mentionne l'ajout et la cessation.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 33 — Tâche ponctuelle avec échéance et réalisation (critère 5.7)

**Ce que montre la diapositive** : Les tâches : en ajouter une (échéance exigée), la démarrer, la confier à une collègue (rechercher puis assigner), la terminer, lire son historique ; en annuler une autre.

- **Carton-titre** (4 s, README § 4.1) : « 5.7 — Tâche ponctuelle avec échéance et réalisation » — profil intervenante — DEMO-INT-33.
- **Écran** : menu Ma journée → `/taches` — titre « Tâches de suivi ».
- **État de départ** : Plans.
- **Reprend** : `OVH-5.7-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Ma journée → « Tâches » | Ouvertes, en retard, achevées ; la file | Julie Tremblay ouvre ses tâches de suivi : les ouvertes, celles en retard, les achevées. |
| 2 | « Ouvrir une tâche » ; taper « Tremblay », choisir Louise Tremblay ; « Ce qu'il y a à faire » : « Rappeler la pharmacie pour le renouvellement » | Le formulaire rempli, champ par champ | Elle ajoute une tâche : rappeler la pharmacie pour Louise Tremblay. |
| 3 | « Ouvrir la tâche » sans échéance | « Indiquez l'échéance » | Sans échéance, la tâche est refusée : l'écran demande la date. |
| 4 | Échéance demain, « Ouvrir la tâche » | « Tâche ouverte. » ; la tâche « À faire » dans la file | Avec l'échéance de demain, la tâche s'ouvre, à faire. |
| 5 | « Démarrer », puis le filtre « En cours » | « Démarrer : fait. » ; état « En cours » | Elle la démarre : la tâche passe en cours. |
| 6 | « Réassigner… » ; taper « inf.co », choisir Marie Côté parmi les suggestions ; motif ; « Réassigner » | « Tâche réassignée. » ; le porteur devient inf.cote, l'identifiant de Marie Côté | Elle la confie à sa collègue : elle la cherche par son identifiant, la choisit, donne le motif. |
| 7 | « Terminer… » : constat « Renouvellement confirmé par la pharmacie », « Terminer et consigner » | « Terminer : fait, réalisation consignée. » ; la tâche sous le filtre « Faites » | La tâche faite, elle la termine en notant son constat. |
| 8 | « Historique » | Ouverture, réassignation avec motif, réalisation | L'historique garde tout : l'ouverture, la réassignation et son motif, la réalisation. |
| 9 | Ouvrir une seconde tâche (« Appeler l'usagère pour confirmer la visite », échéance demain), puis « Annuler… », motif ; filtre « Annulées » | La seconde tâche « Annulée » et son motif, toujours listée sous « Annulées » | Une tâche devenue inutile s'annule ; elle reste listée, rien ne s'efface. |
| 10 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les transitions affichées sont celles que l'API permet à ce profil depuis cet état (« Démarrer », « Terminer… », « Annuler… »).
- Le filtre « Annulées » liste la seconde tâche.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les tâches restent ouvertes.

## Diapositive 34 — Horaires, disponibilités et absences (critère 5.1)

**Ce que montre la diapositive** : Mon horaire : déclarer une absence, chevauchement refusé, annulation motivée.

- **Carton-titre** (4 s, README § 4.1) : « 5.1 — Horaires, disponibilités et absences » — profil intervenante — DEMO-INT-34.
- **Écran** : menu Agenda et tournées → `/mon-horaire` — titre « Mon horaire ».
- **État de départ** : Tâches.
- **Reprend** : `OVH-5.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Mon horaire » | Ses jours et ses absences | Elle ouvre son horaire : ses jours de la semaine, et ses absences. |
| 2 | « Déclarer une absence » : maladie, un mercredi dans quelques semaines, « Rendez-vous médical » | « Absence déclarée. » | Elle déclare une absence pour un rendez-vous médical. |
| 3 | Seconde absence le même jour | « Une absence déclarée couvre déjà une partie de cette période » | Une seconde absence le même jour est refusée. |
| 4 | « Annuler » la saisie ; « Annuler » la première, motif « Rendez-vous déplacé » | « — Annulée », toujours listée | Elle annule la première : elle reste à sa liste, marquée annulée. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de chevauchement est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Mon horaire reste ouvert.

## Diapositive 35 — Agenda unique des visites, appels et rencontres (critère 5.8)

**Ce que montre la diapositive** : L'agenda en calendrier : semaine, jour, ouvrir une visite ; lecture seule pour l'intervenante.

- **Carton-titre** (4 s, README § 4.1) : « 5.8 — Agenda unique des visites, appels et rencontres » — profil intervenante — DEMO-INT-35.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Mon horaire.
- **Reprend** : `OVH-5.8-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Agenda » | Une colonne par jour ; aucun bouton de planification | Son agenda : une colonne par jour. Elle le lit ; la planification revient au pilotage. |
| 2 | Avancer jusqu'à la semaine de la visite du jeudi 14 h (créée hors champ si le pilote n'en a pas laissé) | La visite chez Sophie Boucher | Elle avance jusqu'à sa visite à domicile chez Sophie Boucher. |
| 3 | Vue « Jour », puis « Semaine » | Une colonne, puis sept | La vue d'un jour, puis de nouveau la semaine. |
| 4 | Ouvrir la visite | Lieu et intervenante assignée | Le panneau en donne le lieu et l'intervenante assignée. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun bouton « Planifier » pour ce profil.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste ouvert.

## Diapositive 36 — Horaire, route et renseignements transmis à l'intervenant (critère 6.4)

**Ce que montre la diapositive** : L'intervenante reçoit sa journée : l'avis d'affectation des visites que le plan des routes lui confie.

- **Carton-titre** (4 s, README § 4.1) : « 6.4 — Horaire, route et renseignements transmis à l'intervenant » — profil intervenante — DEMO-INT-36.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Agenda.
- **Reprend** : `OVH-6.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu → « Agenda » ; pointer « Avis d'affectation » | Les visites confiées, avec le motif « Tournée de démonstration » | Un avis d'affectation l'attend : les visites que le plan lui confie, avec le motif. |
| 2 | « J'en prends connaissance » de la première visite | Elle ne demande plus sa lecture ; le nombre d'avis à lire diminue d'un | Elle prend connaissance de la première visite confiée. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'avis porte le motif saisi par le pilote à l'acte 4 (ou celui d'un plan semblable, appliqué hors champ s'il n'en reste aucun à lire).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste ouvert.

## Diapositive 36 bis — Notifications de la tournée modifiée, par la cloche (critère 6.5)

**Ce que montre la diapositive** : L'intervenante est avisée que sa tournée a changé : la cloche de la barre porte le nombre de notifications, son panneau les présente, mène à l'écran concerné, et se range quand l'avis est lu (ADR-0268).

- **Carton-titre** (4 s, README § 4.1) : « 6.5 — Notifications de la tournée modifiée » — profil intervenante — DEMO-INT-36B.
- **Écran** : `/agenda` — titre « Agenda »; la cloche, en haut à droite de la barre.
- **État de départ** : Agenda, ouvert à la diapositive 36.
- **Reprend** : `OVH-6.5-2` (gestes et données éprouvés sur OVH le 2026-12-14).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer la cloche, sans cliquer | La pastille rouge et son nombre (« Notifications, n nouvelles ») | En haut à droite, la cloche porte une pastille : le nombre de notifications qui l'attendent. |
| 2 | Cliquer la cloche | Le panneau « Notifications » se déroule sous la cloche; rien de la page n'est masqué hors du panneau | Elle ouvre la cloche : le panneau des notifications se déroule. |
| 3 | Pointer l'avis « Votre tournée a changé » | Son titre, son texte et son heure, avec « Ouvrir » et « Masquer » | L'avis dit que sa tournée a changé, et l'invite à voir ses interventions à jour. |
| 4 | « Ouvrir » | L'agenda s'affiche, le panneau se referme | Elle choisit Ouvrir : l'agenda s'affiche, et le panneau se referme. |
| 5 | Rouvrir la cloche, « Masquer » sur l'avis | L'avis quitte la liste, la pastille diminue d'un | Déjà lu, elle le masque : la pastille diminue d'autant. |
| 6 | Échap | Le panneau se ferme, le focus revient sur la cloche | Échap referme le panneau; le focus revient sur la cloche. |

**Contrôles** :

- La pastille est visible avant le premier geste, et le nom de la cloche dit le nombre.
- Panneau ouvert : il tient dans la fenêtre, sous la cloche, sans la recouvrir; axe-core sans violation panneau ouvert.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste ouvert; la diapositive 37 part de lui par le menu.

## Diapositive 37 — Confirmation du service rendu (critères 7.1 et 7.6)

**Ce que montre la diapositive** : Confirmer un service rendu : début, fin, durée, lieu, tâches ; par le mécanisme que son profil lui offre.

- **Carton-titre** (4 s, README § 4.1) : « 7.1 — Confirmation du service rendu · 7.6 — Plusieurs mécanismes de confirmation selon le profil » — profil intervenante — DEMO-INT-37.
- **Écran** : `/agenda/occurrences/:id/service-rendu` — titre « Service rendu ».
- **État de départ** : Agenda : la première visite d'aujourd'hui, déjà passée (8 h, préparée par l'API ; une autre demi-heure passée si 8 h est prise ou à venir).
- **Reprend** : `OVH-7.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | À l'agenda, « Aujourd'hui », « Jour », ouvrir la première visite, « Service rendu » | Le mécanisme de confirmation : un seul choix, « Confirmation par l'intervenant » | Elle confirme elle-même : c'est le mécanisme que son profil lui offre. |
| 2 | « Réalisé » ; début cinq minutes après l'heure prévue, fin trente minutes plus tard, durée 30 ; lieu prérempli ; cocher « Prise des signes vitaux » | Le formulaire rempli | Réalisé : le début, la fin, la durée ; le lieu est déjà rempli ; la tâche réalisée est cochée. |
| 3 | « Confirmer le service » | « Version 1 — Réalisé », « En vigueur » | Elle confirme : la version 1 est en vigueur. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Version 1 — Réalisé » visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le service rendu reste ouvert.

## Diapositive 38 — États de réalisation distingués (critère 7.2)

**Ce que montre la diapositive** : Les états de réalisation se distinguent ; « partiellement réalisé » exige un motif et crée un écart.

- **Carton-titre** (4 s, README § 4.1) : « 7.2 — États de réalisation distingués » — profil intervenante — DEMO-INT-38.
- **Écran** : `/agenda/occurrences/:id/service-rendu` — titre « Service rendu ».
- **État de départ** : Service rendu confirmé.
- **Reprend** : `OVH-7.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Retour à l'agenda », ouvrir la deuxième visite du jour, écourtée, « Service rendu » ; passer chaque état au champ « Statut de réalisation » | Réalisé, partiellement réalisé, non réalisé, refusé, annulé, reporté, remplacé | L'écran distingue chaque état de réalisation. |
| 2 | « Partiellement réalisé », motif « À la demande de l'usager », « Confirmer le service » | « Version 1 — Partiellement réalisé » ; l'écart signalé | Partiellement réalisé, avec son motif : l'occurrence porte aussitôt un écart. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Les sept états sont listés.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le service reste ouvert.

## Diapositive 39 — Justification d'un service non entièrement réalisé (critère 7.3)

**Ce que montre la diapositive** : Un service non réalisé sans justification est refusé ; la justification se consigne.

- **Carton-titre** (4 s, README § 4.1) : « 7.3 — Justification d'un service non entièrement réalisé » — profil intervenante — DEMO-INT-39.
- **Écran** : `/agenda/occurrences/:id/service-rendu` — titre « Service rendu ».
- **État de départ** : Service partiellement réalisé.
- **Reprend** : `OVH-7.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Retour à l'agenda », ouvrir la troisième visite du jour, qui n'a pas eu lieu, « Service rendu » ; passer de « Réalisé » à « Non réalisé » | Les heures, puis leur disparition | Non réalisé : les heures disparaissent du formulaire. |
| 2 | « Confirmer le service » sans motif | « choisissez le motif qui le justifie » | Sans motif, c'est refusé, et l'écran dit quoi corriger. |
| 3 | « Autre motif », précision « Usagère hospitalisée la veille », « Confirmer le service » | « Version 1 — Non réalisé » | Avec le motif et sa précision, la non-réalisation est consignée. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le service reste ouvert.

## Diapositive 40 — Correction d'un service rendu journalisée et approuvée (critère 7.5)

**Ce que montre la diapositive** : Corriger un service rendu : journalisé, soumis à l'approbation d'une autre personne.

- **Carton-titre** (4 s, README § 4.1) : « 7.5 — Correction d'un service rendu journalisée et approuvée » — profil intervenante — DEMO-INT-40.
- **Écran** : `/agenda/occurrences/:id/service-rendu` — titre « Service rendu ».
- **État de départ** : Service non réalisé.
- **Reprend** : `OVH-7.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Retour à l'agenda », rouvrir la première visite confirmée ; « Proposer une correction » ; fin cinq minutes plus tard | Le formulaire | La visite a fini plus tard que noté : elle propose une correction. |
| 2 | « Soumettre la correction » sans motif, puis motif « Fin de visite notée trop tôt », « Soumettre la correction » | Refus, puis « Version 2 — Réalisé » en attente d'approbation | Sans motif, refusée ; avec le motif, la version 2 attend l'approbation d'une autre personne. |
| 3 | Pointer « La version 2 attend son approbation par une autre personne. » | Aucun bouton « Approuver la correction » pour elle | Elle ne peut pas l'approuver elle-même. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Correction en attente d'approbation » visible ; aucun bouton d'approbation.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le pilote approuvera à l'acte 6.

## Diapositive 41 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Les échanges entre intervenants sont protégés et limités aux destinataires autorisés.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil intervenante — DEMO-INT-41.
- **Écran** : menu Messages → `/echanges` — titre « Échanges entre intervenants ».
- **État de départ** : Services rendus.
- **Reprend** : `OVH-10.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Messages », en haut → « Échanges entre intervenants », « Écrire à un collègue » | Les collègues de l'établissement | Elle écrit à un collègue de l'établissement. |
| 2 | Parcourir la liste « Collègue » | Des collègues seulement : l'usagère Louise Tremblay n'y est pas | La liste ne propose que des collègues : l'usagère n'y figure pas. |
| 3 | Choisir le docteur Gagnon, « Ouvrir le fil », écrire « Visite de Mme Boucher déplacée à demain matin », « Envoyer » | Le message au fil à deux | Elle écrit au docteur Gagnon : le message s'affiche au fil. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- `louise.tremblay` n'est pas dans la liste ; hors champ, le serveur refuse un fil avec ce compte.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les échanges restent ouverts.

## Diapositive 42 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : La messagerie avec les usagers : chaque auteur se lit par son nom, jamais par un identifiant.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — profil intervenante — DEMO-INT-42.
- **Écran** : menu Messages → `/messagerie` — titre « Messagerie et appels ».
- **État de départ** : Échanges.
- **Reprend** : `OVH-10.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Messages », en haut → « Messagerie avec les usagers » | Les fils : qui a écrit en dernier, par son nom | Sa messagerie avec les usagers : chaque fil dit qui a écrit en dernier. |
| 2 | Ouvrir le premier fil | Chaque message nomme son auteur | Chaque message nomme son auteur, jamais par un identifiant. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucun identifiant de dossier ni de connexion n'est affiché comme auteur.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La messagerie reste ouverte.

## Diapositive 43 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Ce que le profil intervenante ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil intervenante — DEMO-INT-43.
- **Écran** : `/messagerie`.
- **État de départ** : Messagerie.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/referentiels` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, l'accueil | Julie Tremblay n'administre pas les listes de valeurs : l'adresse des référentiels lui est refusée. |
| 2 | Parcourir les rubriques du profil, du pointeur | Aucune entrée ne mène à `/referentiels` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/referentiels` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/administration/comptes`, `GET /api/exploitation/etablissements`, `GET /api/etablissement/modules` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Fin de la partie web : la diapositive suivante ouvre l'application mobile, sur le téléphone de Julie Tremblay.

## Diapositive 44 — Horaire, route et renseignements transmis à l'intervenant (critères 6.4 et 1.1)

**Ce que montre la diapositive** : Sur le téléphone : la journée, « Ma tournée », la fiche de la visite (adresse, consignes, plan).

- **Carton-titre** (4 s, README § 4.1) : « 6.4 — Horaire, route et renseignements transmis à l'intervenant · 1.1 — Solution et documentation en français » — profil intervenante — DEMO-INT-44.
- **Écran** : `mobile : Ma journée` — titre « Ma journée ».
- **État de départ** : Écran de connexion de l'application mobile (360 × 800).
- **Reprend** : `OVH-M-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter (`inf.tremblay`) | Sa journée, en français | Sur son téléphone, Julie Tremblay ouvre l'application : sa journée s'affiche. |
| 2 | « Ma tournée » | Ses visites du jour chez Sophie Boucher, à leur heure | Sa tournée du jour : ses visites, heure par heure. |
| 3 | Ouvrir la première visite | Adresse, consignes de sécurité, plan en vigueur | La fiche donne l'adresse, les consignes et le plan d'intervention en vigueur. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Cibles tactiles ≥ 44 px ; aucun débordement à 360 px.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche de la visite reste ouverte.

## Diapositive 45 — Saisie progressive et brouillons (critère 4.5)

**Ce que montre la diapositive** : Sur le téléphone : une note commencée n'est jamais perdue.

- **Carton-titre** (4 s, README § 4.1) : « 4.5 — Saisie progressive et brouillons » — profil intervenante — DEMO-INT-45.
- **Écran** : `mobile : visite` — titre « Visite ».
- **État de départ** : Fiche de la visite.
- **Reprend** : `OVH-M-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Commencer la note « Pansement refait, plaie propre » | Le texte saisi | Elle commence sa note d'intervention. |
| 2 | Revenir à « Ma tournée » sans envoyer, puis rouvrir la visite | Le texte toujours là | Elle revient à sa tournée, puis rouvre la visite : le texte commencé est toujours là. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le texte repris égale le texte saisi.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La visite reste ouverte.

## Diapositive 46 — Confirmation du service rendu (critère 7.1)

**Ce que montre la diapositive** : Sur le téléphone : le service rendu se confirme depuis la visite et part aussitôt.

- **Carton-titre** (4 s, README § 4.1) : « 7.1 — Confirmation du service rendu » — profil intervenante — DEMO-INT-46.
- **Écran** : `mobile : visite` — titre « Visite ».
- **État de départ** : Visite.
- **Reprend** : `OVH-M-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Réalisé », « Mettre la confirmation en file » | La confirmation mise en file, puis envoyée | Elle confirme le service : avec le réseau, la saisie part aussitôt. |
| 2 | « Mes saisies » | La saisie envoyée | Elle paraît à Mes saisies. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Mes saisies » montre la confirmation envoyée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Retour à « Ma tournée ».

## Diapositive 47 — Mode hors ligne sécurisé (critère 6.8)

**Ce que montre la diapositive** : Hors ligne : bandeau, fiche lue sans réseau, confirmation gardée sur l'appareil, chiffrée.

- **Carton-titre** (4 s, README § 4.1) : « 6.8 — Mode hors ligne sécurisé » — profil intervenante — DEMO-INT-47.
- **Écran** : `mobile : Ma tournée` — titre « Ma tournée ».
- **État de départ** : Ma tournée.
- **Reprend** : `OVH-6.8-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Couper le réseau (le spec coupe le relais) | Le bandeau « hors ligne » | Le réseau tombe : l'application le dit. |
| 2 | Ouvrir la seconde visite, « Réalisé », « Mettre la confirmation en file » | « Hors ligne : 1 saisie attend sur l'appareil » | Sans réseau, elle ouvre la fiche et confirme : la saisie se garde sur l'appareil. |
| 3 | « État des envois » | La saisie en attente | L'état des envois la montre, en attente. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucune requête n'atteint OVH pendant la coupure.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'état des envois reste ouvert.

## Diapositive 48 — Synchronisation automatique au retour du réseau (critère 6.9)

**Ce que montre la diapositive** : Retour du réseau : la file part seule, sans perte.

- **Carton-titre** (4 s, README § 4.1) : « 6.9 — Synchronisation automatique au retour du réseau » — profil intervenante — DEMO-INT-48.
- **Écran** : `mobile : état des envois` — titre « État des envois ».
- **État de départ** : État des envois, une saisie en attente.
- **Reprend** : `OVH-6.9-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Retour » à la tournée ; rétablir le réseau ; ne rien toucher | La saisie part seule | Le réseau revient : la confirmation en attente part seule, sans aucun geste. |
| 2 | Rouvrir l'état des envois | « Rien n'attend sur l'appareil. » | Rien n'attend plus sur l'appareil. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le serveur a reçu la confirmation (lecture API hors champ).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Fin de l'acte 5. Le pilote se reconnecte sur l'application web (acte 6).

