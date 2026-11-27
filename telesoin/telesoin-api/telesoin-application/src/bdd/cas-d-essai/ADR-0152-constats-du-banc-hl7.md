# Cas d'essai — ADR-0152 : constats du banc HL7 (interfaces MLLP)

- **Exigences** : Devis 19.3 à 19.6 (moteur HL7 v2, accusés), 19.9 (index patient), 19.10 (DCI), 13.7 (chiffrement).
- **Origine** : constats 1 à 6 et 8 du banc `vina-banc-hl7` (`docs/constats-telesoin.md`); 7 et 9 documentés dans la
  fiche des interfaces (`10_gouvernance_raci_tiers_et_composantes.md` § 6).
- **Objets essayés** : `Delimiteurs`, `AccuseHl7`, `MessageHl7`, `DocumentMdm`, `MoteurHl7`, `ChiffrementMllp`,
  `EmetteurMllp`, `ConfigurationDesInterfaces`.
- **Automatisation** : essais unitaires et sur vraies prises (JUnit), nommés à chaque cas; ces décisions sont des
  règles de codage et de transport sans parcours métier nouveau, donc sans scénario Cucumber.

| Cas | Situation de départ | Geste | Résultat attendu | Essai |
|---|---|---|---|---|
| CE-01 | Un champ reçu porte `\E\F\E\` (la suite littérale `\F\`, échappée) | Lire le champ | `\F\`, et non `\E\|E\` | `MessageHl7Test.dechappementEnUnPassage` |
| CE-02 | Un champ porte une séquence inconnue (`\H\`) ou non fermée | Lire le champ | Gardée telle quelle; la suite se lit | idem |
| CE-03 | Écoute en TLS mutuel; client au certificat reconnu | Émettre un message | Accusé rendu | `ChiffrementMllpTest.mutuel` |
| CE-04 | Écoute en TLS mutuel; client au certificat inconnu, ou sans certificat | Émettre | Refus à la poignée de main; rien n'est traité | idem |
| CE-05 | Mode mutuel demandé sans magasin de confiance (écoute) ou sans certificat client (DCI, index) | Démarrer | Démarrage refusé, le réglage à corriger nommé | `ChiffrementMllpTest.mutuelIncomplet`, `ConfigurationDesInterfacesTest.magasinInvalide`, `OrdonnanceurDuVersementAuDciTest.mutuelSansMagasin` |
| CE-06 | Émetteur qui déclare sa confiance; serveur au certificat inconnu | Émettre | Échec d'envoi | `ChiffrementMllpTest.serveurInconnu` |
| CE-07 | DCI déclaré sans délai | Lire la configuration | Délai d'accusé de 30 s; 90 s si réglé | `OrdonnanceurDuVersementAuDciTest.emetteur` |
| CE-08 | Le destinataire rend un accusé plus grand que la borne | Émettre | Échec d'envoi (la note reste en erreur et sera réémise); à la borne exacte, lu | `EmetteurMllpTest.accuseDemesure` |
| CE-09 | Une note à verser au DCI | Composer le MDM | MSH, EVN, PID, PV1 (`PV1\|1\|O`), TXA, OBX, NTE | `VersementAuDciTest.visiteMinimale` |
| CE-10 | Le DCI accuse en mode amélioré CA, CE ou CR | Lire l'accusé | CA = accepté (AA); CE = AE et CR = AR, avec l'explication | `VersementAuDciTest.accusesDuModeAmeliore` |
| CE-11 | Message en version 2.2, MSH-10 = M2 | Recevoir | Rejet AR, MSA-2 = M2 | `MoteurHl7Test.rejets`, `MessageHl7Test.rejetDEnTeteCorrele` |
| CE-12 | Message sans MSH-10, ou MSH-10 de plus de 199 caractères | Recevoir | Rejet AR, MSA-2 vide | `MoteurHl7Test.rejets`, `MessageHl7Test.identifiantDeControle` |
