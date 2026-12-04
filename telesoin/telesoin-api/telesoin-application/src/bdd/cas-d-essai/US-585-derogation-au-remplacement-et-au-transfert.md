# Cas d'essai — US-585 : dérogation aux conflits bloquants au remplacement et au transfert (application)

- **Exigence** : Devis 5.3 — signaler une assignation incompatible; Devis 5.5 — modification d'une assignation tracée;
  Devis 2.7 et 5.12 — remplacement d'un intervenant et transfert d'une charge. Origine : réponses d'Urgences-santé
  (26-015-DO, addenda 7, Q4 et Q6) — une règle peut être levée par une personne autorisée, avec un motif, au journal.
- **Existant vérifié** : la dérogation était livrée pour l'assignation et le déplacement (CE-585-01 à CE-585-09,
  domaine). Le remplacement, le transfert de charge et l'application d'un plan de routes tranchaient encore **sans
  dérogation** : un conflit bloquant refusait le remplacement et l'application du plan, et laissait l'occurrence en
  place au transfert, même pour une personne autorisée. **Manque ajouté** : la dérogation sur ces trois gestes.
- **Objet essayé** : `RemplacerUnIntervenant.remplacer`, `TransfererLaCharge.apercu` et `transferer` (avec
  `CommandeTransfert.derogation` et `VueApercu.derogeable`); la décision reste celle du domaine,
  `ControleDeLAssignation.trancherSelon` (ADR-0184).
- **Situation commune** : une visite chez Louise mardi à 9 h assignée à inf.a; une consigne de sécurité exige deux
  intervenants chez Louise. Remplacer inf.a, seule sur la visite, par inf.b laisserait inf.b seule : conflit
  `DEUX_INTERVENANTS_REQUIS`, bloquant par défaut.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/derogation-a-la-continuite.feature`.
- **Application d'un plan de routes** : même décision, essayée par `RoutesApplicationTest.Application.derogation`
  (essai unitaire : la composition des routes n'a pas d'étapes BDD qui assignent).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-585-10 | Situation commune; le pilotage peut déroger | Remplacer inf.a par inf.b avec un motif, **sans** demander la dérogation | Refus bloqué, **dérogeable**; la visite reste à inf.a | Une dérogation n'est jamais implicite |
| CE-585-11 | Idem | Demander la dérogation **sans motif** | Refus bloqué, dérogeable; rien n'est écrit | Le motif est obligatoire |
| CE-585-12 | Idem | Demander la dérogation avec le motif « Seule infirmière de garde » | La visite passe à inf.b; le participant est une dérogation, avec le motif et le conflit en **gravité BLOCAGE** | La trace dit qu'on a dérogé à la règle |
| CE-585-13 | Situation commune; le pilotage **n'a pas** la permission de déroger | Demander la dérogation avec un motif | Refus bloqué, **non dérogeable**; rien n'est écrit | Refus par défaut : sans permission, aucune dérogation |
| CE-585-14 | Situation commune | Aperçu du transfert en bloc d'inf.a à inf.b, sans dérogation | 0 transférable, 1 laissé en place; l'aperçu **offre la dérogation** | Sans dérogation, l'occurrence bloquée reste en place (inchangé) |
| CE-585-15 | Idem | Aperçu du même transfert **par dérogation** | 1 transférable, 0 laissé en place; rien n'est écrit | L'aperçu montre ce que la dérogation ferait passer |
| CE-585-16 | Idem | Transférer par dérogation **sans motif** | Refus bloqué, dérogeable; la visite reste à inf.a | Le motif est obligatoire, au transfert aussi |
| CE-585-17 | Idem | Transférer par dérogation avec un motif | Le rapport compte 1 élément transféré; le participant inf.b est une dérogation, conflit en gravité BLOCAGE | Le transfert consigne la dérogation comme l'assignation |
| CE-585-18 | Situation commune; sans permission de déroger | Aperçu du transfert | L'aperçu **n'offre pas** la dérogation | L'écran n'offre que ce que le serveur permettrait |
