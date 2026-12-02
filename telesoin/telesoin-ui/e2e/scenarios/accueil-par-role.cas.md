# Cas e2e — US-573 : accueil par rôle, « Ma journée » et tableau de coordination

- **Exigence** : Devis 5.6, 5.7, 5.9, 6.7 (et 2.1, 4.5, 4.8 en résumé); maquette E01 et E01b, question Q-E01-1
  (« mes brouillons, tous usagers »); ADR-0181, note 6.
- **Écran** : `/accueil` (rubrique « Ma journée » / « Coordination » du rail); comptes « intervenant » et « pilote ».
- **Données** : `e2e/donnees/accueil-par-role.json`; les autres cartes lisent les doublures existantes (agenda,
  tâches, signatures, charge, suivi des interventions, anomalies, demandes). Point d'entrée nouveau :
  `GET /api/interventions/brouillons/miens`, doublé par `librairie/notes-progressives-simulees.ts` et servi ici par
  les brouillons du fichier de données.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; l'état d'une intervention, le retard et la
  raison d'une anomalie sont écrits, jamais portés par la seule couleur.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-573-01 | Compte « intervenant », `/accueil` | — | `h1` « Ma journée — <date longue> »; navigation « Résumé de la journée » : quatre tuiles-liens dont le nom contient le nombre (« Tâches en retard : n »); cartes « Mes interventions du jour », « Mes tâches », « À cosigner ou approuver », « À terminer » |
| CE-573-02 | Carte « À terminer » | — | un lien par brouillon : « Note « Visite à domicile — constat et suite » — Sophie Boucher » et « Formulaire « Évaluation du risque de chute » — Sophie Boucher », chacun vers `/usagers/{usager}/notes-et-formulaires` |
| CE-573-03 | Tuile « Brouillons à terminer » | activation | l'adresse prend `#a-terminer-carte`; la carte est visible |
| CE-573-04 | En-tête | « Nouvelle tâche » | `aria-expanded="true"`; le formulaire « Ouvrir une tâche » s'insère sous l'en-tête, dans le flux; le focus est dans son premier champ |
| CE-573-05 | Formulaire ouvert | « Annuler » | formulaire retiré; le focus revient à « Nouvelle tâche » (`aria-expanded="false"`) |
| CE-573-06 | `GET /api/signatures/a-traiter` refusé (403) | — | la carte « À cosigner ou approuver » dit « Les documents à cosigner ou à approuver ne peuvent pas être lus pour le moment. », le motif du serveur et « Réessayer »; les autres cartes restent lues |
| CE-573-07 | Compte « pilote », `/accueil` | — | `h1` « Tableau de coordination »; listes « Équipe » et « Période »; navigation « Résumé de la coordination »; tableau de charge avec sa légende « Charge de travail du … au … »; groupe « Décompte par état »; anomalies; raccourcis « Urgentes », « Échues », « Incomplètes » |
| CE-573-08 | Décompte par état | un bouton d'état | `aria-pressed="true"`; « n intervention(s) « … » affichée(s) sur N. » annoncé (`aria-live="polite"`); second clic : `aria-pressed="false"` |
| CE-573-09 | « Période » | « Ce mois-ci » | la légende du tableau de charge suit la nouvelle période |
| CE-573-10 | Téléphone (390 px), coordination | — | le tableau de charge devient une carte par intervenant (en-tête répété devant chaque cellule); aucun défilement horizontal; cibles ≥ 44 px |
