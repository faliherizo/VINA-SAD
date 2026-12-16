# Profil pilotage clinique — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-pilotage-clinique.json`](donnees/profil-pilotage-clinique.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `dr.gagnon` — Docteur Gagnon, pilote clinique (clé `pilote` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_PILOTAGE`, `ROLE_TS_EXTRACTION` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` (`dr.gagnon` : `ROLE_TS_PILOTAGE` et `ROLE_TS_EXTRACTION` — le rôle d'extraction n'a pas de compte à lui seul) ; `OVH-A-2` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Partie A, acte 4 du film : le pilote prépare (partenaire, outils cliniques, planification, routes) ; Partie B, acte 6 du film : le pilote supervise ce que l'intervenante vient de faire, puis analyse |
| Écrans ouverts au profil | 51 écrans (`OVH-A-2`) : demandes, agenda, horaires, continuité, routes, services rendus, partenaires, factures, rapports, dictionnaires, questionnaires, types de plan… |

**Préalables, hors champ** (posés par l'API avant le premier carton-titre, jamais filmés) :

- Les visites de la journée des routes (équipe de Rimouski, quatre adresses publiques et une adresse introuvable) sont planifiées par l'API avant la diapositive 11, comme `OVH-6.1-1`.
- La cartographie auto-hébergée de la démonstration répond (`OVH_CARTOGRAPHIE` ≠ 0) ; sinon les diapositives 11 à 15 ne sont pas tournées et le spec le dit (jamais de route inventée).
- Reconnexion du pilote par l'écran réel au début de la partie B (diapositive 16, première de la partie) : la session de la partie A a plus de 12 minutes.
- La facture du jour du partenaire (CSV conforme au format de l'entente) est préparée dans `e2e/resultats/` à partir des données de la diapositive 32 ; aucun fichier n'est versionné.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Les interventions planifiées (diapositives 7 à 10) sont annulées, motif « Nettoyage de la démonstration », après le film, hors champ.
- Le ciblage du type de plan (diapositive 5) est rétabli à la partie B (diapositive « rétablir »), filmé.
- Le ciblage du type de plan est rétabli (diapositive « rétablir », filmée).
- La vue enregistrée est supprimée dans sa diapositive ; la suspension des services est reprise dans la sienne.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/accueil` | 70 s |
| 2 | Répertoire des partenaires | 8.1 | `/partenaires` | 110 s |
| 3 | Formulaires configurables avec validations | 4.3 | `/questionnaires` | 95 s |
| 4 | Cycle de vie des outils cliniques | 4.10 | `/questionnaires` | 90 s |
| 5 | Outils configurables selon la profession, le service et le contexte | 4.9 | `/parametrage/types-de-plan` | 50 s |
| 6 | Horaires, disponibilités et absences | 5.1 | `/disponibilites-de-l-equipe` | 75 s |
| 7 | Planification d'interventions uniques ou récurrentes | 5.2 | `/agenda` | 95 s |
| 8 | Planification d'interventions uniques ou récurrentes | 5.2 | `/agenda` | 65 s |
| 9 | Conflits d'horaire et assignations incompatibles signalés | 5.3 | `/agenda` | 65 s |
| 10 | Agenda unique des visites, appels et rencontres | 5.8 | `/agenda` | 70 s |
| 11 | Génération et optimisation des routes | 6.1 | `/routes` | 70 s |
| 12 | Routes sur une carte : séquence, distances et temps | 6.3 | `/routes` | 60 s |
| 13 | Modifier, verrouiller et relancer une route | 6.2 | `/routes` | 65 s |
| 14 | Interventions impossibles, non assignées ou en chevauchement signalées | 6.7 | `/routes` | 50 s |
| 15 | Réaffectation rapide d'une route | 6.5 | `/routes` | 60 s |
| 16 | Signature, approbation et cosignature | 4.8 | `/signatures` | 60 s |
| 17 | Rapprochement autorisé, planifié, rendu et facturé | 7.4, 7.5 | `/services-rendus` | 85 s |
| 18 | Plusieurs mécanismes de confirmation selon le profil | 7.6 | `/services-rendus` | 60 s |
| 19 | Route planifiée, route exécutée et motifs d'écart | 6.6 | `/routes` | 50 s |
| 20 | Transfert ou réassignation d'une intervention avec traçabilité | 5.5, 2.7 | `/continuite` | 90 s |
| 21 | Transfert en bloc d'une charge de cas | 5.12, 2.7 | `/continuite` | 60 s |
| 22 | Suspendre, annuler, reporter ou reprendre les services | 5.11 | `/continuite` | 75 s |
| 23 | Suivi des interventions par état | 5.6 | `/suivi-des-interventions` | 50 s |
| 24 | Charge de travail de l'équipe et de chaque intervenant | 5.9 | `/charge-de-travail` | 60 s |
| 25 | Charges de cas par programme et territoire | 5.10 | `/charges-de-cas` | 45 s |
| 26 | Listes d'attente par service | 2.5 | `/listes-d-attente` | 75 s |
| 27 | Délais entre réception, assignation, première intervention et prise en charge | 2.3, 11.1 | `/rapports` | 65 s |
| 28 | Filtrer, trier, enregistrer des vues et voir le détail | 11.2 | `/rapports` | 80 s |
| 29 | Dictionnaire de données et exploitation autonome | 11.3 | `/dictionnaire-de-donnees` | 45 s |
| 30 | Recherche d'usager multicritère | 3.3 | `/registre-usagers` | 65 s |
| 31 | Export complet du dossier | 3.8 | `/usagers/:identifiant/documents` | 55 s |
| 32 | Concordance des services facturés | 9.1 | `/factures-des-prestataires` | 80 s |
| 33 | Transmission à I-CLSC | 2.6 | `/interfaces` | 45 s |
| 34 | Changements de situation venant des systèmes sources | 5.4 | `/changements-de-situation` | 40 s |
| 35 | Outils configurables selon la profession, le service et le contexte | 4.9 | `/parametrage/types-de-plan` | 35 s |
| 36 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/parametrage/types-de-plan` | 40 s |
| | **Total** | | | **39 min 10 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : Le pilote clinique se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil pilotage clinique — DEMO-PIL-01.
- **Écran** : `/accueil` — titre « Tableau de coordination ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `dr.gagnon` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | Le docteur Gagnon, pilote clinique, se connecte. Son tableau de coordination s'ouvre. |
| 2 | Parcourir l'accueil du regard : demandes, interventions, anomalies | Son tableau de coordination : demandes à traiter, interventions non assignées, anomalies, charge de l'équipe | Voici ce qui l'attend en arrivant : demandes à traiter, interventions à assigner, anomalies, et la charge de son équipe. |
| 3 | Survoler les rubriques de la navigation, une à une | Les rubriques du profil, en français, et seulement elles | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- La navigation ne contient que des rubriques du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'accueil reste à l'écran ; la diapositive suivante part de lui par le menu.

## Diapositive 2 — Répertoire des partenaires (critère 8.1)

**Ce que montre la diapositive** : Le répertoire des partenaires : inscrire (type manquant refusé), fiche complète, entente, capacité modifiée.

- **Carton-titre** (4 s, README § 4.1) : « 8.1 — Répertoire des partenaires » — profil pilotage clinique — DEMO-PIL-02.
- **Écran** : menu Partenaires → `/partenaires` — titre « Répertoire des partenaires ».
- **État de départ** : Demandes de services, en français.
- **Reprend** : `OVH-8.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Partenaires → « Répertoire des partenaires » | Le répertoire, paginé | Le pilote clinique ouvre le répertoire des partenaires. |
| 2 | « Inscrire un partenaire » | Le formulaire vide | Il inscrit un nouveau partenaire. |
| 3 | Taper seulement le nom « VINA Aide à domicile », « Enregistrer » | « Une valeur de « Types de partenaires et de prestataires » est obligatoire. » | Il ne donne que le nom, VINA Aide à domicile, et enregistre : la fiche est refusée, l'écran dit que le type manque. |
| 4 | Type EÉSAD, téléphone 418-555-0190 | Les champs remplis | Il choisit le type, entreprise d'économie sociale, et donne le téléphone. |
| 5 | Cocher « Territoire Nord », services « Soins infirmiers » et « Aide à domicile » | Les cases cochées | Il coche le territoire desservi, le territoire Nord, et les services offerts : soins infirmiers et aide à domicile. |
| 6 | Responsable « Martine Côté », 418-555-0191 | Les champs remplis | Il nomme la responsable, Martine Côté, avec son téléphone. |
| 7 | « Enregistrer » | « Partenaire inscrit au répertoire. » | Il enregistre : le partenaire est inscrit au répertoire. |
| 8 | Ouvrir la fiche | Territoire, services, responsable, statut « Actif » | Il ouvre la fiche : territoire, services, responsable, et statut actif. |
| 9 | « Ajouter une entente » : à compter d'aujourd'hui, soins infirmiers, « Enregistrer » | « Entente inscrite. » | Il ajoute une entente, à compter d'aujourd'hui, qui couvre les soins infirmiers. |
| 10 | « Modifier » la fiche : capacité 12, « Enregistrer » | Au répertoire, la capacité 12 | Il modifie ensuite la fiche, et lui donne une capacité de douze mandats. |
| 11 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus du type manquant est visible.
- La fiche finale porte le statut « Actif » et la capacité 12.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La fiche du partenaire reste ouverte ; c'est vers lui que l'intervenante orientera une demande (acte 5).

## Diapositive 3 — Formulaires configurables avec validations (critère 4.3)

**Ce que montre la diapositive** : Un questionnaire se conçoit sans programmation : code normalisé, doublon refusé, trois questions, validation croisée.

- **Carton-titre** (4 s, README § 4.1) : « 4.3 — Formulaires configurables avec validations » — profil pilotage clinique — DEMO-PIL-03.
- **Écran** : menu Administration → `/questionnaires` — titre « Questionnaires ».
- **État de départ** : Fiche du partenaire.
- **Reprend** : `OVH-4.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Questionnaires » | La conception des questionnaires | Le pilote ouvre la conception des questionnaires, sans aucune programmation. |
| 2 | « Nouveau brouillon » : titre « Prise de tension à domicile », code tapé en minuscules | Le code normalisé en majuscules | Il crée le brouillon d'une prise de tension à domicile : le code saisi en minuscules est aussitôt normalisé en majuscules. |
| 3 | Second brouillon au même code | « Ce code est déjà pris par un brouillon existant » ; création impossible | Il tente un second questionnaire au même code : l'écran le refuse dès la saisie. |
| 4 | « Annuler » | Retour à la liste | Il annule cette création. |
| 5 | Ouvrir le brouillon ; destination « L'intervenant, au dossier de l'usager » ; trois questions (nom prérempli depuis la fiche, systolique, diastolique) | Les trois questions ajoutées une à une | Il ajoute trois questions : le nom de l'usager, prérempli depuis sa fiche, puis les pressions systolique et diastolique. |
| 6 | Ajouter une validation croisée « systolique > diastolique », « Enregistrer la structure » | « Sections et validations enregistrées. » | Il ajoute une validation croisée : la pression systolique doit dépasser la diastolique. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus du doublon est visible.
- La validation croisée est listée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'éditeur du brouillon reste ouvert.

## Diapositive 4 — Cycle de vie des outils cliniques (critère 4.10)

**Ce que montre la diapositive** : Le cycle de vie d'un outil clinique : essai en bac à sable, publication, nouvelle version, retrait de la première.

- **Carton-titre** (4 s, README § 4.1) : « 4.10 — Cycle de vie des outils cliniques » — profil pilotage clinique — DEMO-PIL-04.
- **Écran** : menu Administration → `/questionnaires` — titre « Questionnaires ».
- **État de départ** : Éditeur du brouillon, laissé par la diapositive 3.
- **Reprend** : `OVH-4.10-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Essayer en bac à sable » | Le formulaire d'essai | Avant de publier, il l'essaie en bac à sable. |
| 2 | Systolique 80, diastolique 90, « Vérifier » | Le message de la validation croisée, venu du serveur | Il saisit une tension incohérente : le serveur signale l'incohérence, avec le message de la validation. |
| 3 | « Publier la version 1 » | Version 1 publiée | Il publie la version 1. |
| 4 | Modifier un libellé : « Pression systolique au repos (mm Hg) », enregistrer, « Publier la version 2 » | Version 2 publiée | Il modifie un libellé, et publie la version 2. |
| 5 | « Retirer » la version 1, motif | Le retrait daté et motivé ; les fiches déjà remplies restent intactes | Il retire enfin la version 1, motif à l'appui : les fiches déjà remplies ne sont pas touchées. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux versions à l'historique ; la version 1 marquée retirée avec son motif.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La version 2 est en vigueur : l'intervenante la remplira à l'acte 5.

## Diapositive 5 — Outils configurables selon la profession, le service et le contexte (critère 4.9)

**Ce que montre la diapositive** : Un type de plan se cible par contexte d'intervention : le plan de soins, réservé aux visites à domicile.

- **Carton-titre** (4 s, README § 4.1) : « 4.9 — Outils configurables selon la profession, le service et le contexte » — profil pilotage clinique — DEMO-PIL-05.
- **Écran** : menu Administration → `/parametrage/types-de-plan` — titre « Types et gabarits de plan ».
- **État de départ** : Questionnaires.
- **Reprend** : `OVH-4.9-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Types et gabarits de plan » | Les types de plan et leur ciblage | Les outils se configurent selon le contexte. Le pilote ouvre les types de plan. |
| 2 | Plan de soins → ciblage « Visite à domicile », enregistrer | Le ciblage affiché | Il réserve le plan de soins aux visites à domicile. |
| 3 | Relire la ligne | N'est plus « Proposé à tous » | Le ciblage le dit : le plan de soins n'est plus proposé à tous, mais aux visites à domicile. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le ciblage « Visite à domicile » est affiché.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'intervenante verra l'effet à l'acte 5 ; le ciblage est rétabli à l'acte 6.

## Diapositive 6 — Horaires, disponibilités et absences (critère 5.1)

**Ce que montre la diapositive** : Disponibilités de l'équipe et horaire d'un intervenant : exception prévue, puis annulée avec motif.

- **Carton-titre** (4 s, README § 4.1) : « 5.1 — Horaires, disponibilités et absences » — profil pilotage clinique — DEMO-PIL-06.
- **Écran** : menu Agenda et tournées → `/disponibilites-de-l-equipe` — titre « Disponibilités de l'équipe ».
- **État de départ** : Types de plan.
- **Reprend** : `OVH-5.1-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Disponibilités de l'équipe », équipe du secteur Nord | La semaine de l'équipe, jour par jour, statut de chacun | Le pilote ouvre les disponibilités de l'équipe : la semaine, jour par jour, avec le statut de chacun. |
| 2 | Menu Agenda et tournées → « Horaires », choisir Julie Tremblay | Son horaire type : version 1, en vigueur, quarts et secteurs | Il passe à la gestion des horaires : l'horaire type de Julie Tremblay paraît, avec ses quarts et ses secteurs. |
| 3 | « Prévoir une exception » : un jeudi non travaillé, motif « Formation régionale », enregistrer | L'exception à sa date | Il prévoit une exception : un jeudi non travaillé, pour une formation régionale. |
| 4 | « Annuler l'exception », motif « Formation reportée » | L'exception reste, marquée annulée | La formation est reportée : il annule l'exception ; elle reste à la liste, marquée annulée. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'exception annulée reste listée (rien ne s'efface).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La gestion des horaires reste ouverte.

## Diapositive 7 — Planification d'interventions uniques ou récurrentes (critère 5.2)

**Ce que montre la diapositive** : Une intervention unique se planifie : service, durée, fenêtre, priorité, lieu, compétence ; durée hors fenêtre refusée.

- **Carton-titre** (4 s, README § 4.1) : « 5.2 — Planification d'interventions uniques ou récurrentes » — profil pilotage clinique — DEMO-PIL-07.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Gestion des horaires.
- **Reprend** : `OVH-5.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Agenda », « Planifier une intervention » | Le formulaire | Le pilote ouvre l'agenda et planifie une intervention. |
| 2 | Équipe du secteur Nord, visite à domicile, soins infirmiers, priorité régulière | Les listes remplies | Une visite à domicile en soins infirmiers, de priorité régulière. |
| 3 | Taper « Bouch », choisir Sophie Boucher | L'usagère choisie | Il cherche l'usagère par les premières lettres de son nom. |
| 4 | Lieu, jour (jeudi, à trois semaines), fenêtre 09:00–11:00, compétence requise cochée | Les champs remplis | Il donne le lieu, le jour, une fenêtre de neuf à onze heures, et une compétence requise. |
| 5 | Durée 180, « Planifier » | « La durée de l'intervention dépasse sa fenêtre horaire. » | Une durée de trois heures dépasse la fenêtre : elle est refusée. |
| 6 | Durée 45, « Planifier » | « Intervention planifiée. » | Ramenée à quarante-cinq minutes, l'intervention est planifiée. |
| 7 | Avancer l'agenda jusqu'à la semaine de la visite, l'ouvrir | Le panneau : « À assigner », compétence requise | À l'agenda de l'équipe, la visite paraît, encore à assigner. |
| 8 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de la durée est visible.
- La visite paraît à l'agenda avec « À assigner ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le panneau de la visite reste ouvert.

## Diapositive 8 — Planification d'interventions uniques ou récurrentes (critère 5.2)

**Ce que montre la diapositive** : Une série hebdomadaire se planifie d'un coup : trois appels de suivi.

- **Carton-titre** (4 s, README § 4.1) : « 5.2 — Planification d'interventions uniques ou récurrentes » — profil pilotage clinique — DEMO-PIL-08.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Agenda, à la semaine de la visite.
- **Reprend** : `OVH-5.2-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Planifier une intervention » : appel, services psychosociaux, Sophie Boucher, 13:00–15:00, 30 min | Le formulaire rempli | Cette fois, un appel de suivi en services psychosociaux. |
| 2 | Répéter : chaque semaine, le lundi, 3 fois ; « Planifier » | Trois occurrences créées | Il fait répéter l'appel chaque semaine, le lundi, trois fois. |
| 3 | À l'agenda, lundi 13:00, puis semaine suivante | Le même appel, à la même heure | Le premier appel paraît le lundi, et revient la semaine suivante. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux semaines consécutives montrent l'appel à 13:00.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste ouvert.

## Diapositive 9 — Conflits d'horaire et assignations incompatibles signalés (critère 5.3)

**Ce que montre la diapositive** : Une assignation hors disponibilité est signalée ; l'accepter exige un motif, consigné.

- **Carton-titre** (4 s, README § 4.1) : « 5.3 — Conflits d'horaire et assignations incompatibles signalés » — profil pilotage clinique — DEMO-PIL-09.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Agenda.
- **Reprend** : `OVH-5.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Planifier une visite prioritaire un samedi 10:00–12:00 chez Sophie Boucher | « Intervention planifiée. » | Il planifie une visite prioritaire, un samedi. |
| 2 | Ouvrir la visite, « Assigner », cocher Julie Tremblay, « Envoyer » | L'avertissement « Hors de sa disponibilité » | À l'envoi, un avertissement : le samedi est hors de sa disponibilité. |
| 3 | Accepter l'avertissement avec le motif | Julie Tremblay assignée ; motif consigné au panneau | Il l'accepte en donnant son motif : il est consigné. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'avertissement est visible avant l'acceptation.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le panneau reste ouvert.

## Diapositive 10 — Agenda unique des visites, appels et rencontres (critère 5.8)

**Ce que montre la diapositive** : Une intervention se déplace (pas dans le passé), puis s'annule avec motif, à l'agenda même.

- **Carton-titre** (4 s, README § 4.1) : « 5.8 — Agenda unique des visites, appels et rencontres » — profil pilotage clinique — DEMO-PIL-10.
- **Écran** : menu Agenda et tournées → `/agenda` — titre « Agenda ».
- **État de départ** : Agenda.
- **Reprend** : `OVH-5.8-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Planifier une visite un vendredi 09:00–11:00, l'ouvrir | Le panneau | Il planifie une visite un vendredi, et l'ouvre. |
| 2 | « Déplacer » vers une date passée | « On ne déplace pas une occurrence dans le passé. » | Une date passée est refusée. |
| 3 | Déplacer à 13:30 le même jour | La mention « Déplacée » | Il la déplace à treize heures trente : elle porte la mention Déplacée. |
| 4 | « Annuler », motif « Usagère hospitalisée » | Le motif affiché sur la visite | Il l'annule, motif à l'appui : le motif s'affiche à l'agenda. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Déplacée » puis le motif d'annulation sont visibles.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'agenda reste ouvert.

## Diapositive 11 — Génération et optimisation des routes (critère 6.1)

**Ce que montre la diapositive** : Les routes se génèrent et s'optimisent ; une visite non localisée est nommée avec sa raison.

- **Carton-titre** (4 s, README § 4.1) : « 6.1 — Génération et optimisation des routes » — profil pilotage clinique — DEMO-PIL-11.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Agenda.
- **Reprend** : `OVH-6.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Routes de l'équipe », équipe « Soutien à domicile — Rimouski (démonstration des routes) », jour préparé | La journée de cinq visites | Le pilote ouvre les routes de l'équipe de Rimouski, pour une journée de cinq visites. |
| 2 | « Optimiser » | Les adresses localisées puis réparties ; une nouvelle version « Optimisation » | Il lance l'optimisation : une nouvelle version du plan paraît. |
| 3 | Parcourir les routes | Quatre visites placées | Les quatre visites de Rimouski sont placées, chacune sur une route. |
| 4 | Pointer la section des non affectées | « n'a pas pu être localisée » | La cinquième, à une adresse inexistante, est nommée à part, avec sa raison. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La raison de la non-affectation est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 12 — Routes sur une carte : séquence, distances et temps (critère 6.3)

**Ce que montre la diapositive** : Les routes s'affichent sur une carte : séquence, distances et temps ; la carte se manipule au clavier.

- **Carton-titre** (4 s, README § 4.1) : « 6.3 — Routes sur une carte : séquence, distances et temps » — profil pilotage clinique — DEMO-PIL-12.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Plan du jour.
- **Reprend** : `OVH-6.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Faire défiler jusqu'à la carte ; flèches et « + » au clavier | Le fond OpenStreetMap de la démonstration, déplacé et zoomé | La carte se dessine sur le fond OpenStreetMap hébergé par la démonstration ; elle se manipule aussi au clavier. |
| 2 | Faire défiler jusqu'au tableau des trajets | Séquence, distance et temps de chaque déplacement | Pour chaque intervenante, un tableau donne la séquence de ses visites, et la distance de chaque déplacement. |
| 3 | Pointer la dernière ligne d'une route | « Retour au point de départ » | Chaque route se clôt par le retour au point de départ. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La carte a le focus clavier et change après les touches.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 13 — Modifier, verrouiller et relancer une route (critère 6.2)

**Ce que montre la diapositive** : Le répartiteur modifie une route, verrouille une visite et relance l'optimisation.

- **Carton-titre** (4 s, README § 4.1) : « 6.2 — Modifier, verrouiller et relancer une route » — profil pilotage clinique — DEMO-PIL-13.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Plan du jour.
- **Reprend** : `OVH-6.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Descendre » la première visite d'une route | Nouvelle version « Modification à la main », distances recalculées | Il descend d'un cran la première visite : une nouvelle version paraît, faite à la main. |
| 2 | « Verrouiller » une visite chez Julie Tremblay, motif | Le cadenas et le motif | Il verrouille une visite, motif à l'appui : à garder avec la même intervenante. |
| 3 | « Optimiser » de nouveau | Une version de plus ; la visite verrouillée n'a pas bougé | Il relance l'optimisation : une version de plus paraît. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La visite verrouillée garde son intervenante après la relance.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 14 — Interventions impossibles, non assignées ou en chevauchement signalées (critère 6.7)

**Ce que montre la diapositive** : Les interventions non assignées ou en chevauchement sont relevées et signalées.

- **Carton-titre** (4 s, README § 4.1) : « 6.7 — Interventions impossibles, non assignées ou en chevauchement signalées » — profil pilotage clinique — DEMO-PIL-14.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Plan du jour.
- **Reprend** : `OVH-6.7-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Relever les anomalies » des sept prochains jours | La liste des anomalies et leur décompte | Il relève les anomalies de planification des sept prochains jours. |
| 2 | Pointer la visite de la rue Saint-Germain Est | Aucun intervenant ; son lieu | Une visite des prochains jours n'a aucun intervenant : elle paraît, avec son lieu. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le décompte des anomalies est annoncé.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le plan reste ouvert.

## Diapositive 15 — Réaffectation rapide d'une route (critère 6.5)

**Ce que montre la diapositive** : La route se réaffecte vite : le plan s'applique aux assignations, motif exigé.

- **Carton-titre** (4 s, README § 4.1) : « 6.5 — Réaffectation rapide d'une route » — profil pilotage clinique — DEMO-PIL-15.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Plan du jour.
- **Reprend** : `OVH-6.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Pointer « Appliquer aux assignations » | Inactif tant que le motif manque | Le bouton qui applique le plan reste inactif tant que le motif manque. |
| 2 | Motif « Répartition de la charge », précision « Tournée de démonstration », acceptation des avertissements motivée | Les champs remplis | Il choisit le motif et accepte d'avance les avertissements, motif à l'appui. |
| 3 | « Appliquer » | « appliquée » | Il applique le plan : chaque intervenante reçoit sa journée. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le bouton passe d'inactif à actif.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour l'intervenante (acte 5), qui recevra cette journée.

## Diapositive 16 — Signature, approbation et cosignature (critère 4.8)

**Ce que montre la diapositive** : Le plan signé par l'intervenante attend la cosignature du pilotage : il cosigne depuis sa file.

- **Carton-titre** (4 s, README § 4.1) : « 4.8 — Signature, approbation et cosignature » — profil pilotage clinique — DEMO-PIL-16.
- **Écran** : menu Coordination → `/signatures` — titre « Documents à cosigner ou à approuver ».
- **État de départ** : Écran de connexion : le pilote se reconnecte par l'écran réel (identifiant tapé), puis arrive à son tableau de bord.
- **Reprend** : `OVH-4.8-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter (`dr.gagnon`) | Le tableau de bord | Le docteur Gagnon revient. Un plan l'attend. |
| 2 | Menu Coordination → « À cosigner ou approuver » | Le PTI de Sophie Boucher, signé par Julie Tremblay | Il trouve le plan dans sa file des documents à cosigner, et l'ouvre. |
| 3 | « Cosigner », confirmer l'identité au besoin | La cosignature, à son nom ; la file se vide de ce document | Il le cosigne : la cosignature est faite, à son nom. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La cosignature porte `dr.gagnon` ; le document quitte la file.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file reste ouverte.

## Diapositive 17 — Rapprochement autorisé, planifié, rendu et facturé (critères 7.4 et 7.5)

**Ce que montre la diapositive** : Le rapprochement autorisé, planifié, rendu et facturé signale les écarts ; la correction de l'intervenante s'approuve ici.

- **Carton-titre** (4 s, README § 4.1) : « 7.4 — Rapprochement autorisé, planifié, rendu et facturé · 7.5 — Correction d'un service rendu journalisée et approuvée » — profil pilotage clinique — DEMO-PIL-17.
- **Écran** : menu Services rendus → `/services-rendus` — titre « Services rendus ».
- **État de départ** : File des cosignatures.
- **Reprend** : `OVH-7.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Services rendus → « Services rendus », période d'aujourd'hui, « Afficher » | La file de rapprochement | Le pilote ouvre les services rendus, pour la période d'aujourd'hui. |
| 2 | Parcourir les pages (pas à pas) | La visite écourtée : « Service qui n'a pas été entièrement réalisé » ; « Sans autorisation » | La file rapproche ce qui était autorisé, planifié, rendu et facturé : les écarts sont signalés. |
| 3 | Période dont la fin précède le début, « Afficher » | « La période va du premier au dernier jour » | Une période inversée est refusée. |
| 4 | Onglet « Corrections à approuver » | La correction de Julie Tremblay (acte 5) | Celle de Julie Tremblay attend son approbation. |
| 5 | « Approuver » | « Correction approuvée. » ; elle quitte la file | Il l'approuve : la correction est approuvée et quitte la file. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La correction approuvée est celle de la diapositive de l'intervenante (même occurrence).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les services rendus restent ouverts.

## Diapositive 18 — Plusieurs mécanismes de confirmation selon le profil (critère 7.6)

**Ce que montre la diapositive** : Un autre mécanisme de confirmation, propre à son profil : la saisie administrative a posteriori, provenance exigée.

- **Carton-titre** (4 s, README § 4.1) : « 7.6 — Plusieurs mécanismes de confirmation selon le profil » — profil pilotage clinique — DEMO-PIL-18.
- **Écran** : menu Services rendus → `/services-rendus` — titre « Services rendus ».
- **État de départ** : Services rendus.
- **Reprend** : `OVH-7.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir le service rendu d'une autre visite du jour | Un seul mécanisme offert : « Saisie administrative a posteriori » | Pour lui, un seul mécanisme : la saisie administrative a posteriori. |
| 2 | « Réalisé », « Confirmer » sans provenance | « cite sa provenance » : refusé | Sans provenance, c'est refusé. |
| 3 | Provenance « Feuille de route du jour », « Confirmer » | « Saisie administrative a posteriori par dr.gagnon » | Avec sa provenance, la saisie est consignée comme administrative. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le mécanisme affiché diffère de celui de l'intervenante (acte 5).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les services rendus restent ouverts.

## Diapositive 19 — Route planifiée, route exécutée et motifs d'écart (critère 6.6)

**Ce que montre la diapositive** : La route exécutée se compare à la route planifiée.

- **Carton-titre** (4 s, README § 4.1) : « 6.6 — Route planifiée, route exécutée et motifs d'écart » — profil pilotage clinique — DEMO-PIL-19.
- **Écran** : menu Agenda et tournées → `/routes` — titre « Routes de l'équipe ».
- **État de départ** : Services rendus.
- **Reprend** : `OVH-6.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Routes de l'équipe », équipe « Soutien à domicile — Rimouski (démonstration des routes) », jour du plan | Le plan appliqué | Le pilote relit le plan du jour. |
| 2 | « Route exécutée », « Comparer au réalisé » | Chaque visite du plan sous « Route exécutée de », son constat et son motif d'écart | La route exécutée se compare, visite par visite, à la route planifiée. Ce jour n'est pas encore venu : aucune visite n'y est constatée. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Route exécutée de » est visible pour chaque intervenante.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les routes restent ouvertes.

## Diapositive 20 — Transfert ou réassignation d'une intervention avec traçabilité (critères 5.5 et 2.7)

**Ce que montre la diapositive** : Une intervention se transfère à une collègue, avec motif, sans rien perdre : continuité des suivis.

- **Carton-titre** (4 s, README § 4.1) : « 5.5 — Transfert ou réassignation d'une intervention avec traçabilité · 2.7 — Continuité des suivis lors d'un changement d'intervenant » — profil pilotage clinique — DEMO-PIL-20.
- **Écran** : menu Agenda et tournées → `/continuite` — titre « Continuité des suivis ».
- **État de départ** : Routes de l'équipe.
- **Reprend** : `OVH-5.5-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Agenda : planifier une visite un mercredi 10:00–12:00, l'assigner à Julie Tremblay | « Intervenants assignés » : Julie Tremblay | Une visite du mercredi est assignée à Julie Tremblay. |
| 2 | Menu Agenda et tournées → « Continuité des suivis » ; interventions à venir de Julie Tremblay, ce mercredi | La visite de 10 h | Julie Tremblay sera absente : le pilote ouvre la continuité des suivis. |
| 3 | « Remplaçants possibles », choisir Marie Côté, motif « Absence de l'intervenant », « Remplacer » | La visite quitte la liste de Julie Tremblay | Il choisit sa collègue, Marie Côté, donne le motif, et remplace. |
| 4 | Agenda de l'équipe, mercredi | La visite au nom de Marie Côté | À l'agenda, la visite porte maintenant le nom de sa collègue. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le remplacement est visible à l'agenda.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La continuité reste ouverte.

## Diapositive 21 — Transfert en bloc d'une charge de cas (critères 5.12 et 2.7)

**Ce que montre la diapositive** : Un transfert en bloc se prépare : même intervenant refusé, aperçu de tout ce qui passerait, rien encore déplacé.

- **Carton-titre** (4 s, README § 4.1) : « 5.12 — Transfert en bloc d'une charge de cas · 2.7 — Continuité des suivis lors d'un changement d'intervenant » — profil pilotage clinique — DEMO-PIL-21.
- **Écran** : menu Agenda et tournées → `/continuite` — titre « Continuité des suivis ».
- **État de départ** : Continuité des suivis.
- **Reprend** : `OVH-5.12-1`, `OVH-2.7-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Transfert de charge » : part Julie Tremblay ; reçoit Julie Tremblay (erreur) ; date, motif ; « Aperçu » | Refus : même personne des deux côtés | Par erreur, il la choisit des deux côtés : c'est refusé. |
| 2 | Reçoit Marie Côté, « Aperçu » | « Passe à » devant chaque élément de la charge ; « Transférer » attend encore | L'aperçu énumère, élément par élément, ce qui passerait à sa collègue. Rien n'est encore transféré. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'aperçu énumère au moins un élément qui passe ; l'annonce aux lecteurs d'écran dit « rien n'est encore transféré ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La continuité reste ouverte.

## Diapositive 22 — Suspendre, annuler, reporter ou reprendre les services (critère 5.11)

**Ce que montre la diapositive** : Les services d'un usager se suspendent avec motif (pas dans le passé), puis reprennent ; l'historique garde tout.

- **Carton-titre** (4 s, README § 4.1) : « 5.11 — Suspendre, annuler, reporter ou reprendre les services » — profil pilotage clinique — DEMO-PIL-22.
- **Écran** : menu Agenda et tournées → `/continuite` — titre « Continuité des suivis ».
- **État de départ** : Continuité des suivis.
- **Reprend** : `OVH-5.11-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Chercher « Boucher », choisir Sophie Boucher ; motif « Hospitalisation » | Le formulaire de suspension | Une hospitalisation est prévue : il suspend les services de Sophie Boucher. |
| 2 | Date de début passée, « Suspendre » | « ne commence pas dans le passé » | Une suspension qui commence dans le passé est refusée. |
| 3 | Date à venir, soins infirmiers seulement, précision « Chirurgie prévue », « Suspendre » | La suspension à l'historique | À compter d'une date à venir, les soins infirmiers seulement : la suspension paraît à l'historique. |
| 4 | « Reprendre », date, note « Retour à domicile » | Marquée reprise, avec la note | À son retour, il reprend les services : la suspension est marquée reprise. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de la date passée est visible ; l'historique garde suspension et reprise.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La continuité reste ouverte.

## Diapositive 23 — Suivi des interventions par état (critère 5.6)

**Ce que montre la diapositive** : Le suivi des interventions compte chaque état et se filtre.

- **Carton-titre** (4 s, README § 4.1) : « 5.6 — Suivi des interventions par état » — profil pilotage clinique — DEMO-PIL-23.
- **Écran** : menu Services rendus → `/suivi-des-interventions` — titre « Services rendus ».
- **État de départ** : Continuité des suivis.
- **Reprend** : `OVH-5.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Services rendus → « Suivi des interventions », son équipe, « Afficher » | Le décompte des dix états | Le décompte donne, pour chacun des dix états, le nombre d'interventions de la période. |
| 2 | Filtre état « Annulée », « Afficher » | Les annulées retenues sur le total | Il filtre les annulées : le suivi dit combien sont retenues, sur le total. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le décompte change avec le filtre.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le suivi reste ouvert.

## Diapositive 24 — Charge de travail de l'équipe et de chaque intervenant (critère 5.9)

**Ce que montre la diapositive** : La charge de travail se lit par équipe et par intervenant : planifié contre réalisé, territoire, activité, heures directes.

- **Carton-titre** (4 s, README § 4.1) : « 5.9 — Charge de travail de l'équipe et de chaque intervenant » — profil pilotage clinique — DEMO-PIL-24.
- **Écran** : menu Agenda et tournées → `/charge-de-travail` — titre « Charge de travail ».
- **État de départ** : Suivi des interventions.
- **Reprend** : `OVH-5.9-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Charge de travail », son équipe, « Afficher » | Heures planifiées et réalisées par intervenant | Pour chaque intervenant, les heures planifiées en regard des heures réalisées. |
| 2 | Territoire Nord, activité « Visite à domicile », « Afficher » | Les heures directes à part | Restreinte au territoire Nord et aux visites à domicile, les heures directes avec l'usager se lisent à part. |
| 3 | Période inversée, « Afficher » | Le refus et ce qu'il faut corriger | Une période dont la fin précède le début est refusée. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le refus de la période est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La charge de travail reste ouverte.

## Diapositive 25 — Charges de cas par programme et territoire (critère 5.10)

**Ce que montre la diapositive** : Les charges de cas se gèrent par programme et territoire.

- **Carton-titre** (4 s, README § 4.1) : « 5.10 — Charges de cas par programme et territoire » — profil pilotage clinique — DEMO-PIL-25.
- **Écran** : menu Agenda et tournées → `/charges-de-cas` — titre « Charges de cas ».
- **État de départ** : Charge de travail.
- **Reprend** : `OVH-5.10-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Charges de cas » | Usagers attribués par intervenant ; « Aucune cible fixée » | Pour chaque intervenant, les usagers attribués, en regard de la cible de l'établissement : ici, aucune n'est fixée. |
| 2 | Territoire Nord, programme SAPA, « Afficher » | Le territoire Nord : usagers rattachés, avec un intervenant, par programme | Filtrées par territoire et par programme, les charges disent combien d'usagers ont déjà leur intervenant. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le territoire Nord paraît avec ses usagers rattachés.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les charges de cas restent ouvertes.

## Diapositive 26 — Listes d'attente par service (critère 2.5)

**Ce que montre la diapositive** : La liste d'attente : la priorité change avec motif, l'historique la garde, la demande sort de la liste.

- **Carton-titre** (4 s, README § 4.1) : « 2.5 — Listes d'attente par service » — profil pilotage clinique — DEMO-PIL-26.
- **Écran** : menu Demandes → `/listes-d-attente` — titre « Demandes de services ».
- **État de départ** : Charges de cas.
- **Reprend** : `OVH-2.5-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Demandes → « Listes d'attente », soins infirmiers | L'inscription de Rose Lavoie (acte 3) | Le pilote retrouve l'inscription faite à l'accueil pour Rose Lavoie. |
| 2 | Priorité « Prioritaire », « Enregistrer » sans motif | Refus : motif exigé | Il la rend prioritaire, sans motif : c'est refusé. |
| 3 | Motif « Proche aidant épuisé », « Enregistrer » | La priorité changée | Avec le motif, la priorité est changée. |
| 4 | Déplier l'historique des priorités | Le motif gardé | L'historique des priorités garde le motif. |
| 5 | « Sortir de la liste », motif « Prise en charge » | L'inscription disparaît de la liste | Une place se libère : il sort la demande de la liste, motif à l'appui. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'inscription traitée est celle créée par l'agent d'inscription.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les listes d'attente restent ouvertes.

## Diapositive 27 — Délais entre réception, assignation, première intervention et prise en charge (critères 2.3 et 11.1)

**Ce que montre la diapositive** : Les délais des demandes se mesurent : le rapport se produit et s'exporte.

- **Carton-titre** (4 s, README § 4.1) : « 2.3 — Délais entre réception, assignation, première intervention et prise en charge · 11.1 — Extraction de rapports » — profil pilotage clinique — DEMO-PIL-27.
- **Écran** : menu Indicateurs → `/rapports` — titre « Rapports ».
- **État de départ** : Listes d'attente.
- **Reprend** : `OVH-2.3-2`, `OVH-11.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Indicateurs → « Rapports », 90 jours | Les rapports offerts | Le pilote ouvre les rapports, sur les quatre-vingt-dix derniers jours. |
| 2 | « Délais des demandes de services », « Produire » | Le tableau : délais par service et par territoire | Il produit le rapport des délais des demandes : réception, assignation, première intervention, prise en charge. |
| 3 | « Exporter en CSV » | Le téléchargement ; mêmes lignes que le tableau | Il l'exporte : l'export porte les mêmes lignes que le tableau. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le nombre de lignes du CSV égale celui du tableau.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le rapport reste affiché.

## Diapositive 28 — Filtrer, trier, enregistrer des vues et voir le détail (critère 11.2)

**Ce que montre la diapositive** : Le rapport se trie, se filtre, s'enregistre en vue, et donne le détail derrière l'indicateur.

- **Carton-titre** (4 s, README § 4.1) : « 11.2 — Filtrer, trier, enregistrer des vues et voir le détail » — profil pilotage clinique — DEMO-PIL-28.
- **Écran** : menu Indicateurs → `/rapports` — titre « Rapports ».
- **État de départ** : Rapport des délais.
- **Reprend** : `OVH-11.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Trier une colonne, croissant puis décroissant | L'ordre change deux fois | Il trie le tableau, en ordre croissant, puis décroissant. |
| 2 | Filtre qu'aucune ligne ne satisfait, puis le retirer | Le tableau le dit, puis tout revient | Un filtre qu'aucune ligne ne satisfait : le tableau le dit. Il le retire. |
| 3 | « Enregistrer la vue » : « Délais de la démonstration » | La vue à ses vues | Il enregistre cette vue sous un nom. |
| 4 | Ouvrir le détail d'une ligne, puis le fermer | Le détail nominatif qui soutient l'indicateur | Il ouvre le détail qui soutient l'indicateur, puis le ferme. |
| 5 | Supprimer la vue | Elle quitte la liste | Puis il supprime la vue. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La vue est créée puis supprimée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le rapport reste affiché.

## Diapositive 29 — Dictionnaire de données et exploitation autonome (critère 11.3)

**Ce que montre la diapositive** : Le dictionnaire de données est documenté, se cherche et se télécharge, pour l'exploitation autonome.

- **Carton-titre** (4 s, README § 4.1) : « 11.3 — Dictionnaire de données et exploitation autonome » — profil pilotage clinique — DEMO-PIL-29.
- **Écran** : menu Indicateurs → `/dictionnaire-de-donnees` — titre « Dictionnaire de données ».
- **État de départ** : Rapports.
- **Reprend** : `OVH-11.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Indicateurs → « Dictionnaire de données » | Chaque table décrite | Le dictionnaire de données : chaque table y est décrite. |
| 2 | Chercher « usager » | Seules les tables concernées | Il cherche le mot usager : seules les tables qui en parlent restent. |
| 3 | « Télécharger en CSV » | Le téléchargement | Le dictionnaire se télécharge aussi. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le téléchargement a lieu.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le dictionnaire reste ouvert.

## Diapositive 30 — Recherche d'usager multicritère (critère 3.3)

**Ce que montre la diapositive** : La recherche détaillée trouve un usager par nom, prénom, NAM et date de naissance, et dit quand rien ne répond.

- **Carton-titre** (4 s, README § 4.1) : « 3.3 — Recherche d'usager multicritère » — profil pilotage clinique — DEMO-PIL-30.
- **Écran** : menu Usagers → `/registre-usagers` — titre « Usagers ».
- **État de départ** : Dictionnaire de données.
- **Reprend** : `OVH-3.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Usagers → « Usagers », « Recherche détaillée » | Les critères | Le pilote ouvre le registre, en recherche détaillée. |
| 2 | Nom « Boucher » | Sophie Boucher trouvée | Par son nom, Sophie Boucher est trouvée. |
| 3 | Effacer ; NAM | Trouvée encore | Par son numéro d'assurance maladie, encore. |
| 4 | Effacer ; date de naissance | Toujours elle | Par sa date de naissance : c'est toujours elle. |
| 5 | Nom « Zzyzx » | « aucun usager ne répond » | Un nom qui n'existe pas : l'écran dit qu'aucun usager ne répond. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Quatre critères mènent à la même fiche.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le résultat reste affiché ; la suite ouvre la fiche trouvée.

## Diapositive 31 — Export complet du dossier (critère 3.8)

**Ce que montre la diapositive** : Le dossier s'exporte en entier, en archive et au format FHIR R4, avec son empreinte.

- **Carton-titre** (4 s, README § 4.1) : « 3.8 — Export complet du dossier » — profil pilotage clinique — DEMO-PIL-31.
- **Écran** : `/usagers/:identifiant/documents` — titre « Boucher, Sophie ».
- **État de départ** : Résultat de recherche : la fiche de Sophie Boucher.
- **Reprend** : `OVH-3.8-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir Sophie Boucher, onglet « Documents » | Les documents du dossier | Le pilote ouvre les documents du dossier de Sophie Boucher. |
| 2 | « Exporter le dossier complet » (archive) | Le nom du fichier et son empreinte | Il exporte le dossier en archive : le fichier se télécharge, avec son empreinte. |
| 3 | Format « FHIR R4 », « Exporter » | Le second téléchargement | Il l'exporte de nouveau, au format FHIR R4. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Deux téléchargements ; l'empreinte est affichée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les documents restent ouverts.

## Diapositive 32 — Concordance des services facturés (critère 9.1)

**Ce que montre la diapositive** : Les services facturés se rapprochent des services autorisés et réalisés : tarif, facture, écart, contestation motivée.

- **Carton-titre** (4 s, README § 4.1) : « 9.1 — Concordance des services facturés » — profil pilotage clinique — DEMO-PIL-32.
- **Écran** : menu Services rendus → `/factures-des-prestataires` — titre « Services rendus ».
- **État de départ** : Documents du dossier.
- **Reprend** : `OVH-9.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Services rendus → « Factures des prestataires », partenaire VINA Aide à domicile | Son entente | Le pilote ouvre les factures des prestataires, et choisit le partenaire inscrit à l'acte 4. |
| 2 | Tarif : soins infirmiers, 40 $ l'heure, à compter d'aujourd'hui, « Ajouter » | Le tarif à l'entente | Il fixe le tarif de l'entente : quarante dollars l'heure. |
| 3 | Numéro, période et fichier de la facture du jour : 1 h facturée 60 $ | Le fichier joint | Il joint la facture du jour : une heure, facturée soixante dollars. |
| 4 | « Importer et rapprocher » | La ligne non concordante ; l'écart au tarif signalé | Il l'importe, et elle se rapproche aussitôt : l'écart au tarif est signalé. |
| 5 | « Contester », motif | La contestation, à son nom, avec son motif | Il conteste la facture, motif à l'appui. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- L'écart est signalé avant la contestation.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les factures restent ouvertes.

## Diapositive 33 — Transmission à I-CLSC (critère 2.6)

**Ce que montre la diapositive** : La transmission à I-CLSC se suit : l'écran montre l'état réel des flux (aucun destinataire réel sur la démonstration, ⛔ E-02).

- **Carton-titre** (4 s, README § 4.1) : « 2.6 — Transmission à I-CLSC » — profil pilotage clinique — DEMO-PIL-33.
- **Écran** : menu Administration → `/interfaces` — titre « Suivi des interfaces ».
- **État de départ** : Factures des prestataires.
- **Reprend** : `OVH-2.6-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Suivi des interfaces », période la plus large, « Actualiser » | Les flux et leur état | Les échanges avec I-CLSC : le suivi des interfaces. |
| 2 | Lire l'état ; puis « Reçus d'I-CLSC » | L'état réel, sans rien simuler | Aucun accès au vrai I-CLSC n'est encore fourni : l'acte treize montre la liaison complète avec un I-CLSC simulé. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucune donnée simulée n'est affichée ; la narration nomme la dépendance externe.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le suivi reste ouvert.

## Diapositive 34 — Changements de situation venant des systèmes sources (critère 5.4)

**Ce que montre la diapositive** : Les changements de situation venant des systèmes sources arrivent dans une file (aucun flux ADT réel, ⛔ E-03).

- **Carton-titre** (4 s, README § 4.1) : « 5.4 — Changements de situation venant des systèmes sources » — profil pilotage clinique — DEMO-PIL-34.
- **Écran** : menu Agenda et tournées → `/changements-de-situation` — titre « Changements de situation ».
- **État de départ** : Suivi des interfaces.
- **Reprend** : `OVH-5.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Agenda et tournées → « Changements de situation » | La file réelle | Les changements de situation : hospitalisation, congé, décès, arrivent dans cette file. |
| 2 | Lire l'état de la file | File réelle, vide ou non, telle quelle | Sur la démonstration, aucun flux réel n'est branché : la file est montrée telle quelle. |
| 3 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucune donnée simulée ; la dépendance est nommée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La file reste ouverte.

## Diapositive 35 — Outils configurables selon la profession, le service et le contexte (critère 4.9)

**Ce que montre la diapositive** : Le ciblage du type de plan revient à son état d'origine : le plan de soins est de nouveau proposé à tous.

- **Carton-titre** (4 s, README § 4.1) : « 4.9 — Outils configurables selon la profession, le service et le contexte » — profil pilotage clinique — DEMO-PIL-35.
- **Écran** : menu Administration → `/parametrage/types-de-plan` — titre « Types et gabarits de plan ».
- **État de départ** : Changements de situation.
- **Reprend** : `OVH-4.9-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Types et gabarits de plan », plan de soins → « Proposé à tous », enregistrer | « Proposé à tous. » | Le pilote rétablit le ciblage d'origine : le plan de soins est de nouveau proposé à tous. |
| 2 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- « Proposé à tous. » est visible.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message est dans le champ de vision.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les types de plan restent ouverts.

## Diapositive 36 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Ce que le profil pilotage clinique ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil pilotage clinique — DEMO-PIL-36.
- **Écran** : `/parametrage/types-de-plan`.
- **État de départ** : Types de plan.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/exploitation` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis le retour à un écran permis, avec la raison du refus | Le pilotage clinique n'administre pas la plateforme : l'adresse du registre des établissements lui est refusée. |
| 2 | Ouvrir les menus du profil | Aucune entrée ne mène à `/exploitation` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/exploitation` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/administration/roles` et `GET /api/exploitation/incidents` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour le partenaire (acte 7).

