# Cas e2e — import des dossiers de démarrage (critère 19.13, ADR-0128, US-501)

- **Spécification** : `e2e/scenarios/import-de-demarrage.spec.ts`
- **Données** : `e2e/donnees/import-de-demarrage.json` (fichier déposé, colonnes, rapport rendu, import déjà exécuté)
- **Doublure** : `e2e/librairie/import-de-demarrage-simule.ts` (la simulation n'écrit rien; l'exécution ajoute son
  rapport à la liste; une colonne « adresse » fait refuser le fichier en 422)
- **Chaque état** est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles d'au moins 24 px, aux largeurs 390, 768, 1280 et 1680.

| Cas | Compte | Gestes | Attendu |
|---|---|---|---|
| E2E-19.13-1 | administration | Ouvrir l'écran depuis la navigation | Titre « Import des dossiers de démarrage »; 9 colonnes documentées; l'import déjà exécuté listé; « Simuler » et « Exécuter l'import » inactifs |
| E2E-19.13-2 | administration | Choisir le fichier, « Simuler » | Rapport « Simulation de … — rien n'a été écrit »; comptes; 2 lignes à revoir (3 à trancher avec « nom, téléphone » et lien vers la fiche; 4 refusée avec sa raison); « Exécuter l'import » actif; pas de téléchargement |
| E2E-19.13-3 | administration | « Exécuter l'import » | Notification « Import exécuté »; rapport d'exécution téléchargeable; l'import s'ajoute en tête de la liste; « Exécuter l'import » de nouveau inactif |
| E2E-19.13-4 | administration | « Consulter » l'import déjà exécuté, puis « CSV » | Le rapport s'affiche avec sa ligne refusée; le CSV se télécharge sous le nom donné par le serveur |
| E2E-19.13-5 | administration | Déposer un fichier portant une colonne « adresse », « Simuler » | Refus lisible dans la région « Messages », sans rapport; l'exécution reste inactive |
| E2E-19.13-6 | administration | « Télécharger le gabarit » | Le fichier `gabarit-import-de-demarrage.csv` se télécharge |
