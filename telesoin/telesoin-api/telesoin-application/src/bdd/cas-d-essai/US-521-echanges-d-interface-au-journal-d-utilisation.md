# Cas d'essai — US-521 : échanges d'interface aussi au journal d'utilisation

- **Exigences** : Devis 16.13 et 18.13 — journaliser les transmissions (ADR-0135); le journal d'interface (19.14) reste
  la trace complète.
- **Objets essayés** : `EchangesDInterfaceAuJournal` (application, interfacage), branché devant le journal d'interface
  (`ConfigurationDesInterfaces`); paramètre `consignerAuJournalDUtilisation` du module « interfaces ».
- **Réglage** : **vrai par défaut** (le plus protecteur : un échange de renseignements avec un autre système est une
  transmission au sens de 16.13); l'établissement peut l'éteindre à l'écran des paramètres des modules.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/echanges-au-journal.feature`.
- **Autres preuves** : `EchangesDInterfaceAuJournalTest`, `EchangesDInterfaceAuJournalSurPostgresTest` (entrée relue en
  base, journal chaîné), `ParametresApplicationTest` (paramètre déclaré).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Réglage par défaut | Un message HL7 ADT est reçu et traité | Journal d'interface : le message; journal d'utilisation : `CONSIGNER_UN_ECHANGE_D_INTERFACE`, auteur « systeme », flux, direction, source, n° de contrôle, statut, identifiant — ni contenu ni usager | Transmission journalisée, références seulement |
| CE-02 | Réglage éteint | Même message | Journal d'interface seulement | Réglable par établissement |
| CE-03 | Message déjà reçu | Doublon | Aucune nouvelle entrée de journal d'utilisation pour la réception perdante; la reprise par une personne en ajoute une à son nom | Chaque traitement, à son auteur |
| CE-04 | Journal d'utilisation indisponible | Réception | L'échange reste consigné au journal d'interface | La trace d'interface ne dépend pas du second journal |
