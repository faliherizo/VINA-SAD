# Cas d'essai — US-445 : analyse antivirus des fichiers reçus (application)

- **Exigences** : Devis 3.7 — « joindre au dossier des documents, photos et autres médias autorisés » (ADR-0061 :
  « analyse antivirus à l'entrepôt »); 8.4 — pièces déposées par les partenaires (ADR-0089, dépendance D-11).
- **Décision** : ADR-0094 — port `AnalyseurDeFichiers`, adaptateur ClamAV (`clamd`, `INSTREAM`), contrôle à la
  réception (`ControleAntivirus`), règle des fichiers non analysés `REFUSER` ou `ACCEPTER_EN_LE_SIGNALANT`.
- **Objets essayés** : `JoindreAuDossier` et `ControleAntivirus`, sur doubles en mémoire (entrepôt de documents,
  service de clés) et l'analyseur simulé (`AnalyseurDeFichiersSimule`, fidèle au contrat du port, exécuté aussi
  contre ClamAV réel en conteneur). Le fichier d'essai EICAR est construit à l'exécution, jamais écrit en clair.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/piecejointe/analyse-antivirus.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Dossier de Robert; antivirus disponible | L'intervenante joint un PDF sain | La pièce est listée « SAIN » | 3.7 : la pièce admise garde son verdict, affiché |
| CE-02 | Dossier de Robert; antivirus disponible | L'intervenante joint un PDF qui porte le fichier d'essai EICAR | Refus « menace »; rien à l'entrepôt; aucune pièce listée | Une menace n'entre jamais au dossier |
| CE-03 | Dossier de Robert; antivirus indisponible; règle « accepter en le signalant » | L'intervenante joint un PDF | La pièce est listée « NON_ANALYSE », avec la raison | Indisponibilité signalée, non masquée |
| CE-04 | Dossier de Robert; antivirus indisponible; règle « refuser » | L'intervenante joint un PDF | Refus « n'a pas pu analyser »; rien à l'entrepôt | La règle de configuration décide, jamais l'analyseur |
| CE-05 | Dossier de Robert; antivirus disponible; règle « refuser » | L'intervenante joint un PDF qui porte EICAR | Refus « menace » | Une menace est refusée quelle que soit la règle |
