# Cas d'essai — US-482 : un service déclaré hors plan et reconnu, dans la facturation

- **Exigence** : Devis 8.5 (ADR-0119).
- **Objets essayés** : `FaitsAvecLesServicesDeclares` (application, facturation); `ServicesDeclaresReconnusJdbc`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/facturation/services-declares-factures.feature`.
- **Autres preuves** : `FaitsAvecLesServicesDeclaresTest`; `ServicesDeclaresSurPostgresTest` (seul le reconnu compte).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un service déclaré et reconnu; réglage éteint (défaut) | Rapprocher une facture | Le service ne compte pas | Comportement d'avant |
| CE-02 | Même service; réglage « facturerLesServicesDeclares » allumé | Rapprocher | Il compte comme service rendu | 8.5 : reconnu ⇒ facturable si l'établissement le dit |
