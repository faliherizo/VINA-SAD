# Cas d'essai — US-615 : gabarits de note au cycle des formulaires (application)

- **Exigence** : Devis 4.10 — « La SOLUTION permet aux administrateurs autorisés de créer, modifier, tester,
  publier, versionner et retirer les outils cliniques sans altérer les documents déjà complétés. »
- **Objet essayé** : `DefinirLesGabaritsDeNotes` (essayer, definir), `VersionsDesGabaritsDeNotes` (lister,
  versions, retirer), `RedigerUneNote` (gabaritsProposes, ouvrir, inscrire) devant un retrait (ADR-0219).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/intervention/cycle-des-gabarits-de-note.feature`.

Banc `ConsignationDEssai` : doubles en mémoire, horloge fixe (2026-11-19 12:00 UTC), le pilotage (« pilote »,
rôle de pilotage), une infirmière (« inf.essai ») de l'établissement, l'usagère Rita avec un suivi ouvert.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun gabarit publié | Le pilotage essaie « INFIRMIERES » (ciblé infirmière) sur une infirmière d'exemple | Version 1 qui serait publiée, proposée, amorce du texte; aucun gabarit publié | L'essai n'écrit rien (4.10 « tester ») |
| CE-02 | Aucun gabarit publié | Le pilotage essaie « INFIRMIERES » sur un travailleur social d'exemple | Non proposé, motif « profession » | L'essai dit pourquoi le ciblage écarte |
| CE-03 | « VISITE » version 1 publié | Le pilotage la retire aussitôt, motif « Remplacé par le protocole 2026 » | Plus proposé à l'infirmière; ouvrir un brouillon depuis lui est refusé (« gabarit retiré »); la liste le dit `RETIREE` avec le motif | Retrait effectif (4.10 « retirer ») |
| CE-04 | « VISITE » version 1 publié | Le pilotage la retire à compter du lendemain | Encore proposé; la liste le dit `RETRAIT_PREVU` | Retrait daté, jamais avant sa date |
| CE-05 | « VISITE » version 1 retirée | Le pilotage publie la version 2 | Version 2 proposée; versions : 2 `PROPOSEE`, 1 `RETIREE` | Republier rend le gabarit (4.10 « versionner ») |
| CE-06 | L'infirmière a ouvert un brouillon depuis « VISITE » version 1 | Le pilotage retire la version 1, puis l'infirmière complète et inscrit son brouillon | Le brouillon cite « VISITE » version 1, garde son texte, et s'inscrit en note | Sans altérer les documents déjà commencés |
| CE-07 | « VISITE » version 1 retirée | Le pilotage la retire de nouveau | Refus « déjà retirée » | Un retrait ne se répète pas |
| CE-08 | « VISITE » version 1 publié | L'infirmière tente de la retirer | Accès refusé | Permission de retrait réservée |
| CE-09 | « VISITE » version 1 publié | Le pilotage retire la version 7 | Introuvable | Seule une version publiée se retire |
