# Cas d'essai — US-519 : un service déclaré reconnu devient le service rendu de son occurrence

- **Exigence** : Devis 8.5 (ADR-0135, après ADR-0081 et ADR-0119).
- **Objets essayés** : `ServiceDeclareReconnu` (domaine, servicerendu); `RattacherLesServicesDeclares` (application,
  servicerendu), `ServicesDeclaresParLesPartenaires.decider` (application, partenaire); `DepotServicesDeclaresJdbc.rattacher`,
  `ServicesDeclaresReconnusJdbc` (Liquibase 182).
- **Réglage** : le paramètre `facturerLesServicesDeclares` du module « facturation » (ADR-0119), **éteint par défaut**.
  Allumé, les services déclarés reconnus comptent comme services rendus : celui qu'une occurrence planifiée porte le
  devient vraiment; les autres comptent comme avant, par leur déclaration.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/servicerendu/services-declares-rattaches.feature`.
- **Autres preuves** : `ServiceDeclareReconnuTest`, `RattacherLesServicesDeclaresTest`, `PartenairesApplicationTest` ›
  rattachementAuServiceRendu, `ServicesDeclaresSurPostgresTest` › rattachement (une fois; la facturation ne compte plus
  la déclaration rattachée).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Occurrence planifiée hier à 9 h pour Louise, issue de la demande du mandat; service déclaré hier, 45 min | L'équipe le reconnaît | Service rendu « réalisé », 9 h à 9 h 45, saisi a posteriori par la personne qui reconnaît, la déclaration citée; acte `RATTACHER_UN_SERVICE_DECLARE` au journal avec l'usager | Reconnu ⇒ service rendu de l'occurrence concernée |
| CE-02 | Même situation, rattachement fait | Le rattachement est redemandé | Aucun second service rendu, aucune seconde entrée au journal | Idempotent |
| CE-03 | Aucune occurrence ce jour-là | L'équipe le reconnaît | Aucun service rendu : il reste une déclaration (comptée par la facturation si le réglage est allumé) | Pas d'occurrence inventée |
| CE-04 | Réglage éteint (défaut), ou service contesté | Décision | Aucun rattachement | Défaut inchangé |
| CE-05 | Service rattaché, réglage allumé | Rapprochement d'une facture | Le service compte une fois (par son service rendu), pas deux | Pas de double compte |
