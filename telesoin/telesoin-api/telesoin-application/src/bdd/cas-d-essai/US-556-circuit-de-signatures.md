# Cas d'essai — US-556 : circuit de signatures par groupes ordonnés, selon le type de plan (application)

- **Exigence** : addenda 1, Q18 — « Approbation configurable selon le type de plan » (PI, PSI, PTI); Q25 — « Une
  matrice pourra être fournie par l'établissement pour les documents à signatures multiples : groupes requis et
  ordre des signatures par groupe ». Devis 4.8 et 4.2.
- **Objet essayé** : `ConfigurerLesSignatures.publier`, `SignerLesDocuments.consulter / signer / cosigner /
  approuver / refuser`, `FileDesSignatures.aTraiter` (ADR-0173), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/circuit-de-signatures.feature`.

Situation commune : la version 1 d'un PTI rédigée par « inf.tremblay »; « sup.roy » et « sup.leblanc » tiennent le rôle
« SUPERVISION »; « chef.cote » est membre de l'équipe « Soins à domicile ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | La matrice confie le PTI à 2 superviseurs, puis à l'équipe | L'autrice lit l'état du plan | « A_SIGNER »; 2 étapes « A_VENIR » | Règle propre au type de plan |
| CE-02 | Plan signé | « sup.roy » cosigne | « EN_ATTENTE_DE_COSIGNATURE »; « sup.roy » n'a plus d'action; « sup.leblanc » peut cosigner | Toutes les signatures d'une étape; une personne compte une fois |
| CE-03 | Deux cosignatures données | « chef.cote » lit sa file, puis approuve | La file montre l'étape 2; « SIGNE » | L'étape suivante ne s'ouvre qu'ensuite; équipe |
| CE-04 | Deux cosignatures données | « inf.dube », hors de l'équipe, approuve | Refus d'accès | Le groupe de l'étape décide |
| CE-05 | Plan signé | « sup.roy » refuse la cosignature | « REFUSE »; étapes « INTERROMPUE » | Un refus (retour) interrompt le circuit |
| CE-06 | « sup.roy » a cosigné | Le plan est révisé (version 2) | v1 : circuit interrompu, aucune action; v2 : repart de l'étape 1 | Une nouvelle version remet à zéro |
| CE-07 | La matrice ne vise que le PSI; règle générale : cosignature « SUPERVISION » | L'autrice signe le PTI | Circuit d'une étape « SUPERVISION » | Repli sur la règle générale |
| CE-08 | — | Publier une étape confiée au rôle « ANCIEN », désactivé | Refus sous clé « groupe-inactif » | Groupes actifs seulement |
