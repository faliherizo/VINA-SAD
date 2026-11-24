# Cas d'essai — US-408 (lot A4) : signature des documents cliniques (application)

- **Exigence** : Devis 4.8 — « La SOLUTION permet la signature électronique, l'approbation et la
  cosignature selon le rôle, le type de document et les règles configurées. »
- **Objet essayé** : `SignerLesDocuments.consulter`, `signer`, `cosigner`, `approuver`, `refuser`;
  `FileDesSignatures.aTraiter`; `ConfigurerLesSignatures.regles`, `publier` (ADR-0041), sur doubles en
  mémoire (`MondeDesSignatures`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/signature-des-documents.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Version de plan de « inf.tremblay », aucune règle | L'autrice lit l'état du document | « NON_SIGNE », action « SIGNER » offerte à elle seule | Seul l'auteur se voit offrir la signature |
| CE-02 | Aucune règle | L'autrice signe | « SIGNE », nom, rôle, profession, heure de l'établissement (America/Toronto) | Signature consignée au fuseau de l'établissement |
| CE-03 | Document signé | L'autrice signe de nouveau | Conflit | Un document signé ne se signe pas deux fois |
| CE-04 | Règle publiée : cosignature « SUPERVISION », approbation « PILOTAGE » | Signer, puis lire les files | La file de « sup.roy » montre le document à cosigner; celle de « chef.cote » est vide | La file respecte le rôle exigé |
| CE-05 | Même règle, cosigné par « sup.roy » | Lire la file de « chef.cote », puis approuver | Le document y figure à approuver; après approbation, « SIGNE » et la file est vide | Approbation par le rôle exigé, file vidée |
| CE-06 | Règle : cosignature « SUPERVISION »; signé | « sup.roy » refuse au motif « Objectif imprécis » | « REFUSE », motif lu au document | Refus motivé lisible |
| CE-07 | Règle : cosignature « SUPERVISION »; signé | Le rôle de « sup.roy » lui est retiré, puis il cosigne | Refus (accès), file vide | Les rôles se relisent à chaque acte |
| CE-08 | — | « ins.lavoie » (inscription) lit l'état du document | Refus (accès) | Permission de consulter les signatures exigée |
| CE-09 | Réponse de l'usager à son questionnaire | L'autrice lit son état de signature | Introuvable | Seule une fiche destinée à l'intervenant est un document signable |
| CE-10 | Administratrice | Publier une règle exigeant le rôle désactivé « ANCIEN » | Refus (règle) | Une règle n'exige qu'un rôle actif de l'établissement |
| CE-11 | Administratrice | Publier une règle pour le type « note » | Introuvable | Un type sans source n'existe pas |
| CE-12 | « inf.tremblay » | Lire les règles | Refus (accès) | Configurer les règles est réservé à l'administration |
| CE-13 | Note d'intervention de « inf.tremblay » | Elle la signe | Signée | Critère 4.8 : la note d'intervention est un document signable |
| CE-14 | Addenda de cette note | Elle le signe; la note reste inchangée | L'addenda est signé, la note non | Critère 4.6 : un addenda se signe à part, sans changer la note signée ou non |
