# Cas d'essai — US-501 : l'importation initiale des dossiers de démarrage

- **Exigence** : Devis 19.13 — « Le SOUMISSIONNAIRE réalise l'importation initiale des dossiers, configurations et
  données nécessaires au démarrage avec contrôles de qualité et rapprochement »; partie logicielle de 13.13 (migration)
  (ADR-0128).
- **Objets essayés** : `ImporterLesDonneesDeDemarrage` (cas d'utilisation), `ControleDuDemarrage`,
  `FichierDeDemarrage`, `RapprochementUsager` (réutilisé), port `DepotRapportsDeDemarrage`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/demarrage/import-des-dossiers-de-demarrage.feature`.
- **Autres preuves** : `ControleDuDemarrageTest` (domaine), `ImporterLesDonneesDeDemarrageTest` (application),
  `ImportDeDemarrageControllerTest` (web), `ImportDeDemarrageSurPostgresTest` (vraie base, sécurité au niveau des
  lignes, Liquibase 170), Karma `import-de-demarrage.spec.ts`, e2e `import-de-demarrage.spec.ts` (4 largeurs).
- **Hors du logiciel (⛔)** : l'inventaire des systèmes sources de l'organisme et leur extraction vers ce format
  (Q-13.13); les données réelles et leur validation par l'organisme.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Registre vide; protocole INSUF-CARD v2 publié; équipe « Soutien à domicile » active | L'administration simule un fichier de 3 lignes | 2 nouvelles fiches et 1 suivi annoncés, 1 ligne refusée avec son numéro; rien n'est écrit | La simulation n'écrit rien |
| CE-02 | Même situation | L'administration exécute le fichier | 2 fiches créées, 1 suivi ouvert, rapport conservé | L'exécution écrit fiches, suivis et rapport |
| CE-03 | Le fichier a déjà été exécuté | L'administration l'exécute de nouveau | Aucune fiche ni aucun suivi de plus; 2 personnes retrouvées, 1 suivi déjà ouvert | L'import est idempotent |
| CE-04 | Une fiche « Tremblay-Côté » porte le NAM de la ligne « Tremblay » | L'administration exécute le fichier | La ligne est à trancher, l'écart « nom » nommé; la fiche n'est pas modifiée | Une fiche divergente n'est jamais écrasée |
| CE-05 | Registre vide | Un fichier porte deux fois le même NAM et une date de naissance illisible | La seconde occurrence est refusée et nomme la première; la date est refusée avec la valeur lue | Contrôles de qualité ligne par ligne |
| CE-06 | Une personne de l'inscription, sans la permission | Elle simule un fichier | Accès refusé; rien n'est écrit | Permission propre, refus par défaut |
