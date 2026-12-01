# Cas d'essai — US-556 : circuit de signatures par groupes ordonnés (domaine)

- **Exigence** : addenda 1, Q18 — « Approbation configurable selon le type de plan »; Q25 — « groupes requis et
  ordre des signatures par groupe ». Devis 4.8 et 4.2.
- **Objet essayé** : `DossierDeSignature`, `ExigencesDeSignature`, `EtapeDuCircuit`, `GroupeDeSignataires`,
  `ReglesDeSignature.applicable` (ADR-0173).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/signature/circuit-de-signatures.feature`.

Situation commune : un PSI rédigé et signé par « inf.tremblay »; « sup.roy » et « sup.leblanc » tiennent « SUPERVISION »;
« chef.cote » est membre de l'équipe de soins.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Circuit : 2 cosignatures « SUPERVISION », puis l'équipe | « sup.roy » cosigne | Étape 1 ouverte, 1 sur 2; l'équipe n'a rien d'ouvert | Une étape attend toutes ses signatures |
| CE-02 | « sup.roy » a cosigné | « sup.roy » cosigne encore | Conflit | Une personne ne compte qu'une fois |
| CE-03 | Étape 1 faite | « chef.cote » approuve | Signé; actes aux rangs 0, 1, 1, 2 | Ordre des étapes, groupe équipe |
| CE-04 | Étape 1 en cours | « chef.cote » approuve | Refus : l'étape 1 d'abord | Une étape ne s'ouvre qu'après la précédente |
| CE-05 | Étape 1 faite | « chef.cote » refuse au motif « Retour » | Refusé; aucune étape ouverte | Un refus interrompt le circuit |
| CE-06 | Règle d'avant la matrice : cosignature « SUPERVISION », approbation « PILOTAGE » | Lire son circuit | 2 étapes d'une signature, dans cet ordre | Reprise en circuit équivalent |
| CE-07 | Règle propre au PSI en vigueur dans 10 jours, règle générale aujourd'hui | Choisir la règle aujourd'hui, puis dans 10 jours | Générale, puis propre | Repli sur la règle générale |
