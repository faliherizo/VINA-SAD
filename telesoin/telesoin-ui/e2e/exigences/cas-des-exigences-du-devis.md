# Cas d'essai bout en bout — exigences fonctionnelles du Devis (sections 1 à 12)

- **Source** : matrice `docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md` — 70 critères fonctionnels.
- **Données** : `donnees/exigences-du-devis.json` (une entrée par critère, mêmes identifiants).
- **Essais** : `exigences-du-devis.spec.ts`, projet Playwright `exigences`, sur l'API simulée.
- **Règle** : pour chaque critère, chaque **vérification** ouvre l'écran avec le compte habilité, attend son titre de
  niveau 1 — et, pour un écran devenu vue d'une page ou onglet de l'espace d'un usager (ADR-0181), sa vue marquée
  courante et le titre de niveau 2 de l'écran hébergé — et ses preuves visibles, puis contrôle l'accessibilité (axe-core, WCAG 2.2 AA); chaque **refus** vérifie
  qu'un compte non habilité n'y entre pas. Un critère ✅ ou 🟡 a au moins une vérification; le statut 🟡 est rappelé dans
  le titre de l'essai, avec ce qui reste (colonne « Reste » de la matrice).
- **Cohérence** : un essai compare la matrice et ces données — un critère ajouté à la matrice sans cas, ou un statut
  divergent, fait échouer la suite.
- **Essais fonctionnels** : ces cas ne font qu'ouvrir l'écran. Le comportement exigé lui-même (gestes, résultats,
  refus) est éprouvé par section dans `fonctionnelles/` — sections 1 à 4 :
  [`fonctionnelles/cas-sections-01-a-04.md`](fonctionnelles/cas-sections-01-a-04.md), données
  `donnees/fonctionnelles-sections-01-a-04.json`, essais `fonctionnelles/sections-01-a-04.spec.ts`.

Comptes de la simulation : `intervenant` (inf.tremblay), `pilote`, `administration`, `exploitation`, `inscription`,
`partenaire`, `usager`, `proche`. Usager de démonstration : `44444444-4444-4444-8444-444444444444` (Tremblay, Louise,
titre de niveau 1 de son espace).

| Critère | Statut | Compte → écran | Preuve attendue | Refus |
|---|---|---|---|---|
| 1.1 Français | ✅ | intervenant → `/agenda`; administration → `/parametres` | Titres en français, `lang="fr"` | — |
| 1.2 Configuration sans développement | 🟡 | administration → `/referentiels`, `/parametres`, `/cycles-de-vie`; pilote → `/questionnaires` | Les quatre écrans d'administration s'ouvrent | intervenant → `/referentiels` |
| 1.3 Paramètres par territoire | ✅ | administration → `/parametres-locaux` | « Paramètres par territoire » | intervenant → `/parametres-locaux` |
| 2.1 File des demandes | ✅ | pilote → `/demandes` | « Demandes de services » | usager → `/demandes` |
| 2.2 Prioriser, assigner, suspendre… | ✅ | pilote → `/demandes` | File des demandes | proche → `/demandes` |
| 2.3 Délais | ✅ | pilote → `/rapports` | « Rapports » | usager → `/rapports` |
| 2.4 Orientation vers une équipe ou un partenaire | ✅ | pilote → `/mandats-partenaires` | « Mandats des partenaires » | usager → `/mandats-partenaires` |
| 2.5 Listes d'attente | ✅ | pilote → `/listes-d-attente` | « Demandes de services », vue « Listes d'attente » | usager → `/listes-d-attente` |
| 2.6 Transmission à I-CLSC | 🟡 | pilote → `/interfaces` | « Suivi des interfaces » | intervenant → `/interfaces` |
| 2.7 Continuité des suivis | ✅ | pilote → `/continuite` | « Continuité des suivis » | usager → `/continuite` |
| 3.1 Index patient et doublons | 🟡 | pilote → `/doublons-d-usagers` | « Doublons d'usagers » | usager → `/doublons-d-usagers` |
| 3.2 Fiche usager | ✅ | intervenant → `/usagers/{usager}/notes-et-formulaires` | Onglet « Notes et formulaires », « Dossier de télésuivi » | proche → `/registre-usagers` |
| 3.3 Recherche | ✅ | intervenant → `/registre-usagers` | « Usagers » | usager → `/registre-usagers` |
| 3.4 Historique des modifications | ✅ | intervenant → `/usagers/{usager}/fiche/historique` | « Historique de la fiche » | — |
| 3.5 Consignes de sécurité | ✅ | intervenant → `/agenda`; pilote → `/suivi-des-interventions` | Agenda et suivi (vue de « Services rendus ») s'ouvrent | — |
| 3.6 Vue chronologique | ✅ | intervenant → `/usagers/{usager}/chronologie` | Onglet « Chronologie », « Chronologie du dossier » | — |
| 3.7 Pièces jointes | 🟡 | intervenant → `/usagers/{usager}/documents` | Onglet « Documents » | — |
| 3.8 Export complet du dossier | 🟡 | administration → `/donnees` | « Données de l'établissement » | intervenant → `/donnees` |
| 4.1 Documentation par catégorie d'intervenants | 🟡 | intervenant → `/usagers/{usager}/sante` | Onglet « Santé » | — |
| 4.2 Plans (PTI, PSI…) | 🟡 | intervenant → `/plans-d-intervention` | « Plans d'intervention » | usager → `/plans-d-intervention` |
| 4.3 Formulaires configurables | ✅ | pilote → `/questionnaires` | « Questionnaires » | usager → `/questionnaires` |
| 4.4 Préremplissage | ✅ | pilote → `/questionnaires` | « Questionnaires » | — |
| 4.5 Saisie progressive, brouillon | 🟡 | intervenant → `/usagers/{usager}/notes-et-formulaires` | Onglet « Notes et formulaires » | — |
| 4.6 Notes tardives, addendas | ✅ | intervenant → `/usagers/{usager}/notes-et-formulaires` | Onglet « Notes et formulaires » | — |
| 4.7 Correction associée à son auteur | ✅ | intervenant → `/usagers/{usager}/historique` | Onglet « Historique », « Historique du dossier » | — |
| 4.8 Signature, approbation, cosignature | 🟡 | intervenant → `/signatures`; administration → `/signatures/regles` | « Documents à cosigner ou à approuver », « Règles de signature » | usager → `/signatures` |
| 4.9 Outils par profession | 🟡 | administration → `/regles-de-consignation` | « Règles de consignation » | intervenant → `/regles-de-consignation` |
| 4.10 Cycle de vie des formulaires | ✅ | pilote → `/questionnaires` | « Questionnaires » | — |
| 4.11 Évolution des plans | ✅ | intervenant → `/plans-d-intervention` | « Plans d'intervention » | — |
| 5.1 Horaires, disponibilités | ✅ | pilote → `/horaires`, `/disponibilites-de-l-equipe`; intervenant → `/mon-horaire` | Trois écrans | usager → `/horaires` |
| 5.2 Planification unique ou récurrente | ✅ | pilote → `/agenda` | « Agenda » | usager → `/agenda` |
| 5.3 Conflits | ✅ | pilote → `/agenda` | « Agenda » | — |
| 5.4 Changements de situation | 🟡 | pilote → `/changements-de-situation` | « Changements de situation » | usager → `/changements-de-situation` |
| 5.5 Transfert, réassignation | ✅ | pilote → `/continuite` | « Continuité des suivis » | — |
| 5.6 Suivi des tâches | ✅ | pilote → `/suivi-des-interventions`; intervenant → `/taches` | « Services rendus », vue « Suivi des interventions »; « Tâches de suivi » | usager → `/suivi-des-interventions` |
| 5.7 Tâche ponctuelle | ✅ | intervenant → `/taches` | « Tâches de suivi » | — |
| 5.8 Agenda unifié et suivi | ✅ | intervenant → `/agenda` | « Agenda » | — |
| 5.9 Charge de travail | ✅ | pilote → `/charge-de-travail` | « Charge de travail » | usager → `/charge-de-travail` |
| 5.10 Charges de cas | ✅ | pilote → `/charges-de-cas` | « Charges de cas » | usager → `/charges-de-cas` |
| 5.11 Suspendre, reprendre | ✅ | pilote → `/continuite` | « Continuité des suivis » | — |
| 5.12 Transfert en bloc | ✅ | pilote → `/continuite` | « Continuité des suivis » | — |
| 6.1 Routes optimisées | 🟡 | pilote → `/routes` | « Routes de l'équipe » | usager → `/routes` |
| 6.2 Modifier, verrouiller, relancer | 🟡 | pilote → `/routes` | « Routes de l'équipe », « Anomalies de planification » | — |
| 6.3 Carte des routes | 🟡 | pilote → `/routes` | « Routes de l'équipe » | — |
| 6.4 Horaire et route transmis à l'intervenant | 🟡 | intervenant → `/mon-horaire` | « Mon horaire » | — |
| 6.5 Réaffectation rapide | 🟡 | pilote → `/routes` | « Routes de l'équipe » | — |
| 6.6 Route exécutée | 🟡 | pilote → `/routes` | « Routes de l'équipe » | — |
| 6.7 Anomalies signalées | 🟡 | pilote → `/routes` | « Anomalies de planification » | — |
| 6.8 Hors ligne sécurisé | 🟡 | intervenant → `/mon-horaire` | « Mon horaire » (l'application mobile porte le hors-ligne) | — |
| 6.9 Synchronisation au retour du réseau | 🟡 | intervenant → `/mon-horaire` | « Mon horaire » | — |
| 7.1 Confirmation du service | ✅ | pilote → `/services-rendus` | « Services rendus » | usager → `/services-rendus` |
| 7.2 Natures de réalisation | ✅ | pilote → `/services-rendus` | « Services rendus » | — |
| 7.3 Justification | ✅ | pilote → `/services-rendus` | « Services rendus » | — |
| 7.4 Autorisé, planifié, rendu, facturé | ✅ | pilote → `/services-rendus` | « File des écarts » | — |
| 7.5 Correction journalisée et approuvée | ✅ | pilote → `/services-rendus` | « Services rendus » | — |
| 7.6 Mécanismes de confirmation | 🟡 | pilote → `/services-rendus` | « Services rendus » | — |
| 8.1 Répertoire des partenaires | ✅ | pilote → `/partenaires` | « Répertoire des partenaires » | usager → `/partenaires` |
| 8.2 Portail partenaire | 🟡 | partenaire → `/portail-partenaire` | « Portail partenaire » | intervenant → `/portail-partenaire` |
| 8.3 Types de prestataires, isolement | 🟡 | partenaire → `/portail-partenaire` | « Portail partenaire » | partenaire → `/registre-usagers` |
| 8.4 Échanges bidirectionnels | 🟡 | partenaire → `/portail-partenaire`; pilote → `/mandats-partenaires` | Deux écrans | — |
| 8.5 Confirmation par le partenaire | 🟡 | partenaire → `/portail-partenaire` | « Portail partenaire » | — |
| 8.6 Notifications aux partenaires | ✅ | pilote → `/mandats-partenaires` | « Mandats des partenaires » | — |
| 9.1 Facturation concordante | 🟡 | pilote → `/factures-des-prestataires` | « Services rendus », vue « Factures des prestataires » | intervenant → `/factures-des-prestataires` |
| 10.1 Communications protégées | ✅ | intervenant → `/messagerie` | « Messagerie et appels » | — |
| 11.1 Extraction de rapports | ✅ | pilote → `/rapports`, `/extraction` | « Rapports », « Extraction des données d'évaluation » | intervenant → `/extraction` |
| 11.2 Filtrer, trier, vues | ✅ | pilote → `/rapports` | « Rapports » | — |
| 11.3 Dictionnaire de données | 🟡 | pilote → `/dictionnaire-de-donnees` | « Dictionnaire de données » | usager → `/dictionnaire-de-donnees` |
| 11.4 Dictionnaire des interventions | ✅ | administration → `/dictionnaire-des-interventions` | « Dictionnaire des interventions et des services » | usager → `/dictionnaire-des-interventions` |
| 12.1 Professions progressives | ✅ | administration → `/regles-de-consignation`, `/roles` | « Règles de consignation », « Rôles » | — |
| 12.2 Évolution du modèle | ✅ | administration → `/referentiels`, `/cycles-de-vie`; exploitation → `/exploitation/modules` | Trois écrans | intervenant → `/roles` |

Les comptes, les écrans et les preuves sont repris tels quels dans `donnees/exigences-du-devis.json`; une
divergence entre ce tableau et les données se corrige dans les deux.
