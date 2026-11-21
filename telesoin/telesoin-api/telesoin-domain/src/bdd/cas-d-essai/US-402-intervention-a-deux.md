# Cas d'essai — US-402 : consigne de sécurité qui exige deux intervenants (domaine)

- **Exigence** : Devis 3.5 — « La SOLUTION met en évidence les consignes ou interventions requises pour une
  prestation sécuritaire »; la règle de planification « intervention à deux » (ADR-0055), contrôlée à
  l'assignation comme les conflits du critère 5.3 (ADR-0040).
- **Objet essayé** : `ControleDeLAssignation.controler` avec l'`Effectif` de la situation, nature
  `DEUX_INTERVENANTS_REQUIS` (`VerificationDeLEffectif`).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/intervention-a-deux.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Intervenante disponible, compétente, autorisée, libre; l'usager a la consigne « Intervention à deux : chien agressif »; elle serait seule | Contrôler selon la règle par défaut | Un seul conflit DEUX_INTERVENANTS_REQUIS, blocage, qui dit la consigne | Bloquant par défaut : c'est une consigne de sécurité |
| CE-02 | Même consigne; une autre intervenante est assignée avec elle | Contrôler | Aucun conflit | Deux intervenants satisfont la consigne |
| CE-03 | Même consigne, seule; la règle de l'établissement n'en fait qu'un avertissement | Contrôler | Un seul conflit DEUX_INTERVENANTS_REQUIS, avertissement | La gravité est un paramètre de l'établissement |
| CE-04 | Aucune consigne qui exige deux intervenants; elle serait seule | Contrôler | Aucun conflit | Un intervenant seul suffit sans consigne |
