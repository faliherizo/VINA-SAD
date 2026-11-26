# Cas d'essai — US-496 : signature personnelle du professionnel chez VinaSign (application)

- **Exigences** : Devis 4.8 — « La SOLUTION permet la signature électronique, l'approbation et la cosignature selon le
  rôle, le type de document et les règles configurées. » Point ambigu 4.8 (D-04, niveau LCCJTI) : le niveau exigé se
  configure; rien n'est tranché à la place de l'organisme.
- **Objet essayé** : `SignerEnPersonne.ouvrir`, `conclure`, `annuler`, `consulter`; `RecevoirLesEvenementsDeSignature`;
  `ScellementDesSignatures` (ADR-0126), sur doubles en mémoire (`MondeDesSignatures`) : un fournisseur de signature
  personnelle d'essai (`SignaturePersonnelleDEssai`), fidèle au contrat du port éprouvé contre le vrai VinaSign
  (`SignaturePersonnelleVinaSignContratTest`) et contre son simulateur (`SignaturePersonnelleVinaSignSimuleeTest`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/signature-personnelle.feature`.

Situation commune : un établissement qui exige la signature personnelle au niveau renforcé; une fiche d'évaluation de
plaie rédigée par « inf.tremblay », qui vient de confirmer son identité par mot de passe et code temporel.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | L'autrice ouvre sa signature personnelle | Session sur l'origine du fournisseur; seuls partent l'empreinte, le niveau « renforce » et l'identité attestée (amr `otp pwd`) | Rien de clinique ne quitte Télésoin; l'authentification réelle est attestée |
| CE-02 | Signature ouverte, signée chez le fournisseur | L'autrice conclut, puis vérifie | Fiche « SIGNE »; un sceau horodaté valide, avec la preuve personnelle (enveloppe, niveau, amr) | Acte, sceau et preuve consignés ensemble |
| CE-03 | Signature ouverte, pas encore signée | L'autrice conclut | Refus (conflit); la fiche reste « NON_SIGNE » | La conclusion relit l'état chez le fournisseur, jamais l'avis du navigateur |
| CE-04 | Signature ouverte, refusée chez le fournisseur | L'autrice conclut | Refus; la signature personnelle est close « REFUSEE » | Un refus n'est pas un acte |
| CE-05 | Signature ouverte | Le fournisseur annonce deux fois le même événement « expirée » | La signature est close « EXPIREE »; un seul événement consigné | Réception idempotente |
| CE-06 | L'établissement exige la signature personnelle | L'autrice signe directement | Refus (conflit) | L'acte direct ne contourne pas l'exigence |
| CE-07 | L'établissement n'exige rien | L'autrice ouvre une signature personnelle | Refus (conflit); elle signe directement | Défaut : comportement d'ADR-0093 |
| CE-08 | Règle : cosignature « SUPERVISION »; fiche signée en personne | « sup.roy » cosigne en personne | Fiche « SIGNE »; deux preuves personnelles | Cosignature par le rôle, en personne |
