# Cas d'essai — US-476 et US-477 : ce que l'appareil garde, efface et met en file

- **Exigences** : Devis 6.8, 7.6, 16.11, 23.9, 4.2 (ADR-0118).
- **Essais** : `file-des-mesures.test.ts`, `etat-de-session.test.ts` (ce répertoire); `formulaires.test.ts`,
  `preuves.test.ts`, `coffre.test.ts` (`src/intervenant/essais`); serveur : BDD US-476 et US-477 (module application).
- **Non éprouvé** : aucun appareil réel; l'effacement par MDM est externe.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| CA-01 | Aucun réseau | L'usager saisit une mesure | Gardée chiffrée, à son heure de prise; aucun texte en clair |
| CA-02 | File laissée en clair par une version antérieure | Ouvrir l'application | Versée au coffre, puis effacée du stockage en clair |
| CA-03 | Réseau absent plusieurs heures | L'envoi échoue cent fois | La mesure attend toujours |
| CA-04 | Session échue (401 ordinaire) | L'envoi est refusé | La mesure attend; rien n'est effacé |
| CA-05 | Compte désactivé au serveur | Toute requête | Coffres, clés et session effacés; l'écran de connexion le dit |
| CA-06 | Démarrage sans réseau, session gardée | Ouvrir l'application | L'application s'ouvre hors ligne sur le paquet |
| CA-07 | Une autre personne se connecte | Ouvrir une session | Le coffre de la précédente s'efface d'abord |
| CA-08 | Formulaire simple emporté | Le remplir hors ligne | Seules les réponses aux questions posées entrent en file |
| CA-09 | Formulaire à calculs | Lire la fiche | Nommé, « à remplir en ligne » |
| CA-10 | Réseau absent, signature offerte | Signer, « Mettre en file avec sa preuve » | La preuve part avec la confirmation au retour du réseau |
| CA-11 | Serveur en panne | « Réessayer » | Les mécanismes se relisent |
| CA-12 | Refus du serveur (422) | Confirmer | Rien n'est offert à la file |
