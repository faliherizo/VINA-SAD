# Cas d'essai — US-534 : règles et accès propres à chaque type de prestataire (application)

- **Exigence** : Devis 8.3 — « gérer différents types de prestataires du continuum SAD (EÉSAD, RPA, RI, RTF et autres
  fournisseurs autorisés), avec des règles et accès propres à chaque type […] séparation stricte des données
  accessibles à chaque partenaire […] minimum nécessaire ».
- **Objets essayés** : `AdministrerLesReglesDesTypes`, `ReglesDuTypeDePartenaire` et leur application par
  `PortailDuPartenaire`, `GererLeRepertoireDesPartenaires`, `PartenairesPourLesAutresModules` (ADR-0141), sur doubles
  en mémoire (`MondeDesPartenaires`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/partenaire/regles-par-type.feature`.
- **Principe** : refus par défaut — un type que l'établissement n'a pas réglé n'ouvre rien. Aucune règle de l'organisme
  n'est inventée : les règles des scénarios sont des règles d'essai.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le type « FERME » n'a jamais été réglé | L'administration rattache un compte à un partenaire de ce type | Refus « nombre maximal de comptes de son type (0) » | Refus par défaut |
| CE-02 | L'EÉSAD ne s'ouvre qu'aux orientations; Julie y est rattachée et a un mandat | Julie écrit à l'établissement | Refus d'accès qui nomme la fonction `MESSAGES` | Fonctions ouvertes par type |
| CE-03 | L'EÉSAD ne montre aucun renseignement; une demande de Louise lui est orientée | Julie ouvre son portail | Le nom de Louise, l'objet et le motif n'y paraissent pas; le service, oui | Minimum nécessaire |
| CE-04 | L'EÉSAD ouvre toutes les fonctions; Julie n'a pas de second facteur actif | Julie ouvre son portail | Refus « exige un second facteur » | Second facteur obligatoire à tout partenaire, quel que soit le type (US-624, ADR-0234) |
| CE-05 | L'EÉSAD n'ouvre le portail que le week-end; on est mercredi | Julie ouvre son portail | Refus « à cette heure » | Plages d'accès par type |
| CE-06 | L'EÉSAD limite un mandat à 5 jours; le mandat de Julie a 6 jours | Julie écrit sur ce mandat | Refus « durée maximale » | Durée maximale d'un mandat |
| CE-07 | L'EÉSAD admet un seul compte; Julie y est rattachée | L'administration rattache un second compte | Refus « nombre maximal de comptes de son type (1) » | Nombre maximal de comptes |
| CE-08 | Le type « FERME » n'a jamais été réglé | L'administration publie ses règles, motif « Entente RI 2027 » | Version 1, signée et motivée; republier la même règle est refusé | Versionné, journalisé, sans version vide |
| CE-09 | — | Le pilotage consulte les règles par type | Refus d'accès | Administrer les règles est réservé à l'administration |
